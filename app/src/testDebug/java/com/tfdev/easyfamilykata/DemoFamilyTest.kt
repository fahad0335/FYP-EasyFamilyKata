package com.tfdev.easyfamilykata

import com.tfdev.easyfamilykata.network.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class DemoFamilyTest {
    @After fun exitDemo() = DemoMode.stop()

    @Test fun differentMonthsHaveSeparateExpensesAndLimits() = runBlocking {
        DemoMode.start("head")
        val api = ApiClient.authApi
        api.addExpense("", AddExpenseRequest("Bus", "Transport", 75, null, 2, 2025))
        api.setCategoryBudgets("", CategoryBudgetRequest(listOf(CategoryBudget("Transport", 500.0)), 2, 2025))
        val category = api.getExpenseCategories("", 2, 2025).body()!!.categories.single { it.name == "Transport" }
        assertEquals(425, category.remaining)
        assertEquals(1, api.getExpenses("", 2, 2025).body()!!.expenses.size)
        assertTrue(api.getExpenses("", 3, 2025).body()!!.expenses.isEmpty())
    }

    @Test fun allowanceAndExpensesStayWithTheCorrectMember() = runBlocking {
        val user = DemoMode.start("member")
        val api = ApiClient.authApi
        val member = api.getFamilySummary("").body()!!.family_members.single { it.user_id == user.id }
        assertNotEquals(user.id, member.member_id)
        val other = api.getMemberDetails("", 12).body()!!
        val response = api.updateMember("", UpdateMemberRequest(member.member_id, member.name, 5000, member.role))
        assertEquals(3500, response.body()!!.member.remaining)
        assertEquals(other, api.getMemberDetails("", 12).body())
        DemoMode.stop()
        assertNull(DemoMode.api)
    }
}
