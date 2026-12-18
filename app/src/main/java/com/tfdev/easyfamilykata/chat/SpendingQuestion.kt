package com.tfdev.easyfamilykata.chat

import com.tfdev.easyfamilykata.utils.ReportingMonth
import java.text.DateFormatSymbols
import java.util.Locale

internal enum class Topic { SPENDING, BUDGET, BALANCE, TOP, INCOME, HELP }
internal data class SpendingQuestion(val period: ReportingMonth, val topic: Topic, val category: String? = null)

internal fun interpretQuestion(text: String, selected: ReportingMonth, categories: List<String>,
                               previous: SpendingQuestion? = null): SpendingQuestion {
    val words = text.lowercase(Locale.ENGLISH).split(Regex("[^a-z0-9]+")).toSet()
    val year = words.firstOrNull { it.length == 4 && it.all(Char::isDigit) }?.toIntOrNull()
    val namedMonth = DateFormatSymbols(Locale.ENGLISH).months.take(12).indexOfFirst {
        it.lowercase(Locale.ENGLISH) in words || it.take(3).lowercase(Locale.ENGLISH) in words
    } + 1
    fun has(vararg terms: String) = terms.any { it in words }
    val followUp = has("about", "and", "it", "then", "that", "same")
    val date = when {
        namedMonth > 0 -> ReportingMonth(namedMonth, year ?: selected.year)
        has("last", "previous") && has("month") -> selected.shift(-1)
        has("next") && has("month") -> selected.shift(1)
        has("last", "previous") && has("year") -> selected.shift(-12)
        year != null -> ReportingMonth(selected.month, year)
        has("this", "current") -> selected
        followUp && previous != null -> previous.period
        else -> selected
    }
    val name = categories.firstOrNull { it.lowercase(Locale.ENGLISH) in words }
    val followDate = namedMonth > 0 || has("month", "year") || year != null
    val topic = when {
        has("highest", "biggest", "top", "most", "largest") -> Topic.TOP
        has("balance", "remaining", "left", "remain", "saved", "savings") -> Topic.BALANCE
        has("income", "salary") -> Topic.INCOME
        has("budget", "limit", "allowance") -> Topic.BUDGET
        has("spent", "spend", "spending", "expenses", "expense", "total") -> Topic.SPENDING
        (followDate || followUp) && previous != null -> previous.topic
        name != null || followDate -> Topic.SPENDING
        else -> Topic.HELP
    }
    val inherited = if (topic == previous?.topic && (followDate || followUp) &&
        !has("total", "all", "overall", "household")) previous.category else null
    return SpendingQuestion(date, topic, name ?: inherited)
}
