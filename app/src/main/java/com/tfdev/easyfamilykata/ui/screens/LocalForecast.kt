package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tfdev.easyfamilykata.AppViewModel
import com.tfdev.easyfamilykata.Expense
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.network.DemoMode
import com.tfdev.easyfamilykata.utils.*

@Composable
fun LocalForecast(model: AppViewModel, expenses: List<Expense>, budget: Double) {
    val selected = ReportingMonth.current(model.currentMonth.value, model.currentYear.value)
    val current = expenses.groupBy { it.category }.mapValues { (_, rows) -> rows.sumOf { it.amount } }
    val spent = current.values.sum()
    val token = UserSession.token ?: return
    var previous by remember(selected, token) { mutableStateOf<List<Map<String, Double>>?>(null) }
    var failed by remember(selected, token) { mutableStateOf(false) }
    LaunchedEffect(selected, token) {
        val months = mutableListOf<Map<String, Double>>()
        if (DemoMode.api == null) {
            for (offset in 1..2) {
                val date = selected.shift(-offset)
                if (!date.supported) continue
                val rows = ApiClient.authApi.getExpenses("Bearer $token", date.month, date.year).body()?.expenses
                if (rows == null) {
                    failed = true
                    return@LaunchedEffect
                }
                months += rows.groupBy { it.category }.mapValues { (_, entries) -> entries.sumOf { it.amount } }
            }
        }
        previous = months
    }
    val forecast = spendingForecast(previous.orEmpty() + listOf(current))
    val highest = current.maxByOrNull { it.value }
    val accent = Color(0xFF004E7A)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Spending forecast · ${selected.shift(1).label}", color = accent,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            when {
                failed -> Text("Could not read previous expenses. Reopen this page to retry.")
                previous == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                forecast == null -> Text("Add an expense to this month or either of the previous two months for an estimate.")
                else -> {
                    Text("₨${formatAmount(forecast.average)}", style = MaterialTheme.typography.headlineSmall,
                        color = accent, fontWeight = FontWeight.Bold)
                    val count = forecast.months
                    Text("Average of $count recorded ${if (count == 1) "month" else "months"} in the three months through ${selected.label}. Partial months count as recorded.",
                        style = MaterialTheme.typography.bodySmall)
                    forecast.categories.forEach { (category, amount) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(category)
                            Text("₨${formatAmount(amount)}", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            HorizontalDivider()
            Text("Tips for ${selected.label}", color = accent, fontWeight = FontWeight.Bold)
            Text(when {
                budget <= 0 && UserSession.role == "member" -> "Ask the family head to set your monthly allowance so you can see what is left."
                budget <= 0 -> "Set a monthly budget to compare it with your recorded spending."
                spent > budget -> "You are ₨${formatAmount(spent - budget)} over budget. Review upcoming purchases before adding more."
                spent >= budget * 0.8 -> "Only ₨${formatAmount(budget - spent)} remains. Reserve it for essentials."
                spent == 0.0 -> "Record the first expense against your ₨${formatAmount(budget)} budget to start tracking."
                else -> "You have ₨${formatAmount(budget - spent)} left. Check upcoming bills before deciding what to save."
            })
            if (highest != null) {
                Text("${highest.key} accounts for ${(highest.value / spent * 100).toInt()}% of your spending. A 10% reduction there would save ₨${formatAmount(highest.value / 10)}.")
            }
        }
    }
}
