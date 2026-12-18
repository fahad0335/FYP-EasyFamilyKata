package com.tfdev.easyfamilykata

import com.tfdev.easyfamilykata.chat.*
import com.tfdev.easyfamilykata.utils.*
import org.junit.Assert.*
import org.junit.Test

class ReportingTest {
    private val january = ReportingMonth(1, 2027)
    private val categories = listOf("Food", "Rent")

    @Test fun calendarMovesBetweenYears() {
        assertEquals(ReportingMonth(12, 2026), january.shift(-1))
        assertEquals(january, january.shift(-1).shift(1))
        assertFalse(ReportingMonth(1, 2000).shift(-1).supported)
        assertFalse(ReportingMonth(12, 2100).shift(1).supported)
    }

    @Test fun forecastDistinguishesMissingMonthsFromMissingCategories() {
        assertNull(spendingForecast(listOf(emptyMap())))
        val forecast = spendingForecast(listOf(mapOf("Food" to 300.0), emptyMap(),
            mapOf("Food" to 500.0, "Rent" to 1200.0)))!!
        assertEquals(2, forecast.months)
        assertEquals(1000.0, forecast.average, 0.0)
        assertEquals(400.0, forecast.categories.getValue("Food"), 0.0)
        assertEquals(600.0, forecast.categories.getValue("Rent"), 0.0)
    }

    @Test fun helperUnderstandsPeriodsAndKeepsTheCategoryOnFollowUp() {
        val first = interpretQuestion("What did I spend on food?", january, categories)
        val follow = interpretQuestion("What about last month?", january, categories, first)
        assertEquals(SpendingQuestion(ReportingMonth(12, 2026), Topic.SPENDING, "Food"), follow)
        val specific = interpretQuestion("Rent budget for March 2025", january, categories)
        assertEquals(SpendingQuestion(ReportingMonth(3, 2025), Topic.BUDGET, "Rent"), specific)
        val total = interpretQuestion("Total spent this month", january, categories, follow)
        assertEquals(SpendingQuestion(january, Topic.SPENDING), total)
        assertEquals(Topic.BALANCE, interpretQuestion("How much is left?", january, categories).topic)
        assertEquals(Topic.TOP, interpretQuestion("Where did I spend the most?", january, categories).topic)
        assertEquals(Topic.HELP, interpretQuestion("Hello", january, categories).topic)
    }
}
