package com.tfdev.easyfamilykata.utils

import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

data class ReportingMonth(val month: Int, val year: Int) {
    val label get() = DateFormatSymbols(Locale.ENGLISH).months[month - 1] + " " + year
    fun shift(delta: Int): ReportingMonth {
        val index = year * 12 + month - 1 + delta
        return ReportingMonth(index % 12 + 1, index / 12)
    }
    val supported get() = year in 2000..2100 && month in 1..12
    companion object {
        fun current(month: Int? = null, year: Int? = null): ReportingMonth {
            val today = Calendar.getInstance()
            return ReportingMonth(month ?: today[Calendar.MONTH] + 1, year ?: today[Calendar.YEAR])
        }
    }
}

data class Forecast(val average: Double, val months: Int, val categories: Map<String, Double>)

// A missing month means there is no evidence for it, not that all spending was zero.
fun spendingForecast(history: List<Map<String, Double>>): Forecast? {
    val recorded = history.filter { it.values.sum() > 0 }
    if (recorded.isEmpty()) return null
    val amounts = recorded.flatMap { it.keys }.distinct().associateWith { category ->
        recorded.sumOf { it[category] ?: 0.0 } / recorded.size
    }.toList().sortedByDescending { it.second }.toMap()
    return Forecast(amounts.values.sum(), recorded.size, amounts)
}
