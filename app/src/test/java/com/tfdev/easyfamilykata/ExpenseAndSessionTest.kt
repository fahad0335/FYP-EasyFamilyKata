package com.tfdev.easyfamilykata

import com.tfdev.easyfamilykata.network.ExpenseItemDto
import com.tfdev.easyfamilykata.network.UserDto
import com.tfdev.easyfamilykata.network.serviceError
import com.tfdev.easyfamilykata.ui.screens.UserSession
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class ExpenseAndSessionTest {
    @After fun forgetSession() = UserSession.clear()

    @Test fun confirmedExpenseReplacesTemporaryRowAndOldMonthsAreDropped() {
        val model = AppViewModel()
        model.addExpense(Expense("temp", null, "Fruit", "Food", 300.0))
        val row = ExpenseItemDto(7, "Fruit", "Food", 300.0)
        model.setExpensesFromBackend(listOf(row))
        model.setExpensesFromBackend(listOf(row, row))
        assertEquals(listOf("7"), model.expenses.map { it.id })
        assertEquals(300.0, model.getTotalExpenses(), 0.0)
        model.setExpensesFromBackend(emptyList())
        assertEquals(0.0, model.getTotalExpenses(), 0.0)
    }

    @Test fun identicalPurchasesWithDifferentIdsAreBothIncluded() {
        val model = AppViewModel()
        val row = ExpenseItemDto(3, "Ticket", "Transport", 100.0, 11)
        model.setExpensesFromBackend(listOf(row, row.copy(id = 4)))
        assertEquals(200.0, model.getTotalExpenses(), 0.0)
        assertEquals(2, model.getExpensesForMember("11").size)
        assertTrue(model.getExpensesForMember("12").isEmpty())
    }

    @Test fun malformedLoginsDoNotCreateHeadSessions() {
        val user = UserDto(12, "Sample", "person@example.invalid", "MEMBER")
        assertFalse(UserSession.start(null, "test"))
        assertFalse(UserSession.start(user, ""))
        assertFalse(UserSession.start(user.copy(role = "other"), "test"))
        assertFalse(UserSession.start(user.copy(id = 0), "test"))
        assertTrue(UserSession.start(user, "test"))
        assertEquals("member", UserSession.role)
        UserSession.clear()
        assertNull(UserSession.token)
        assertNull(UserSession.userId)
    }

    @Test fun storageErrorsAreDistinctFromLoggedOutSessions() {
        assertTrue(serviceError(503, "").contains("storage"))
        assertTrue(serviceError(401, "").contains("log in"))
    }
}
