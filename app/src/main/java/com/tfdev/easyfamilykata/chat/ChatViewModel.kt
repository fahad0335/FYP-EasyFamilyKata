package com.tfdev.easyfamilykata.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.ui.screens.UserSession
import com.tfdev.easyfamilykata.utils.ReportingMonth
import com.tfdev.easyfamilykata.utils.formatAmount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Session history and deterministic calculations stay on this phone. */
class ChatViewModel : ViewModel() {
    var month: Int? = null
    var year: Int? = null
    private var last: SpendingQuestion? = null
    private val history = MutableStateFlow<List<ChatMessage>>(emptyList())
    private val calculating = MutableStateFlow(false)
    val messages = history.asStateFlow()
    val isTyping = calculating.asStateFlow()

    fun sendUserMessage(text: String) {
        if (text.isBlank() || calculating.value) return
        val token = UserSession.token ?: return
        history.value += ChatMessage(text = text.trim(), sender = Sender.USER)
        calculating.value = true
        viewModelScope.launch {
            try {
                val answer = calculate("Bearer $token", text, ReportingMonth.current(month, year))
                history.value += ChatMessage(text = answer, sender = Sender.AI)
            } finally {
                calculating.value = false
            }
        }
    }

    private suspend fun calculate(auth: String, text: String, selected: ReportingMonth): String {
        val api = ApiClient.authApi
        val available = api.getExpenseCategories(auth, selected.month, selected.year)
        val names = available.body()?.categories?.map { it.name } ?: return available.message()
        val question = interpretQuestion(text, selected, names, last)
        val date = question.period
        if (!date.supported) return "Choose a year between 2000 and 2100."
        if (question.topic == Topic.HELP) {
            return "Try “How much is left?”, “What did I spend on Food last month?” or “Which category cost the most?”"
        }
        last = question
        val result = api.getFamilySummary(auth, date.month, date.year)
        val summary = result.body() ?: return result.message()
        val data = if (date == selected) available else api.getExpenseCategories(auth, date.month, date.year)
        val categories = data.body()?.categories ?: return data.message()
        val category = categories.find { it.name == question.category }
        val member = UserSession.role == "member"
        val scope = category?.name ?: if (member) "Your allowance" else "Household"
        val budget = category?.budget?.toDouble() ?: summary.monthly_budget
        val spent = category?.spent?.toDouble() ?: summary.total_expenses
        val balance = budget - spent
        val status = when {
            budget <= 0 -> "No limit is set for this period."
            balance < 0 -> "Over budget by ₨${formatAmount(-balance)}."
            else -> "₨${formatAmount(balance)} left."
        }
        return date.label + " · " + when (question.topic) {
            Topic.TOP -> categories.maxByOrNull { it.spent }?.takeIf { it.spent > 0 }?.let {
                "${it.name} has the highest spending at ₨${formatAmount(it.spent.toDouble())}."
            } ?: "No expenses recorded."
            Topic.INCOME -> if (member) "Your allowance is ₨${formatAmount(summary.monthly_budget)}."
                else "Recorded income is ₨${formatAmount(summary.total_income)}."
            Topic.SPENDING -> "$scope spent ₨${formatAmount(spent)}."
            else -> "$scope budget ₨${formatAmount(budget)}. Spent ₨${formatAmount(spent)}. $status"
        }
    }
}
