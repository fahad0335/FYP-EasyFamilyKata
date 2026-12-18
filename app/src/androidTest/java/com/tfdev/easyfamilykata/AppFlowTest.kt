package com.tfdev.easyfamilykata

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tfdev.easyfamilykata.ui.screens.UserSession
import com.tfdev.easyfamilykata.utils.formatAmount
import org.junit.Assert.*
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private val address = "test${System.nanoTime()}@example.com"
    private val memberAddress = "member$address"

    @After fun closeSampleSession() {
        if (UserSession.email in setOf(address, memberAddress)) {
            ui.runOnIdle { UserSession.signOut(ui.activity) }
        }
        if (com.tfdev.easyfamilykata.network.DemoMode.api != null) {
            com.tfdev.easyfamilykata.network.DemoMode.stop()
            UserSession.clear()
        }
    }

    private fun openLogin() {
        ui.onNodeWithText("Get Started").performClick()
        ui.onNodeWithText("Sign up").assertExists()
    }

    private fun startDemo(label: String) {
        ui.onNodeWithText(label).performScrollTo().performClick()
        ui.onNodeWithText("Offline demo").assertExists()
    }

    private fun waitFor(label: String) {
        ui.waitUntil(60_000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun createLocalAccountSignOutAndLogBackIn() {
        val email = address
        val password = java.util.UUID.randomUUID().toString()
        fun input(label: String, value: String) {
            ui.onNodeWithText(label).performScrollTo().performTextInput(value)
        }
        fun logout() {
            waitFor("Welcome back!")
            ui.onNodeWithContentDescription("Account").performClick()
            ui.onNodeWithText("Logout").performClick()
            waitFor("Forgot password?")
            ui.runOnIdle { assertNull(UserSession.token) }
        }
        openLogin()
        ui.onNodeWithText("Sign up").performScrollTo().performClick()
        ui.onNodeWithText("Family Head").performScrollTo().performClick()
        input("Full Name", "Offline Tester")
        input("Email", email)
        input("Password", password)
        input("Retype Password", password)
        ui.onNodeWithTag("create-account").performScrollTo().performClick()
        waitFor("I saved my code")
        ui.onNodeWithText("I saved my code").performClick()
        ui.onNodeWithText("Skip for now").performScrollTo().performClick()
        waitFor("Welcome back!")
        val familyCode = ui.runOnIdle { checkNotNull(UserSession.familyCode) }
        ui.onNodeWithContentDescription("Add Expense").performClick()
        ui.onNodeWithText("Expense Name").performTextInput("Offline groceries")
        ui.onNodeWithText("Amount").performTextInput("321")
        ui.onNodeWithText("Save").performClick()
        waitFor("Offline groceries")
        ui.onNodeWithContentDescription("Previous month").performClick()
        waitFor("No expenses for this month.")
        ui.onNodeWithText("Offline groceries").assertDoesNotExist()
        ui.onNodeWithContentDescription("Next month").performClick()
        waitFor("Offline groceries")
        logout()
        ui.onNodeWithText("Sign up").performScrollTo().performClick()
        ui.onNodeWithText("Family Member").performScrollTo().performClick()
        input("Full Name", "Test Member")
        input("Email", memberAddress)
        input("Password", password)
        input("Retype Password", password)
        input("Family Code", familyCode)
        ui.onNodeWithTag("create-account").performScrollTo().performClick()
        waitFor("I saved my code")
        ui.onNodeWithText("I saved my code").performClick()
        waitFor("Forgot password?")
        ui.runOnIdle { assertNull(UserSession.token) }
        input("Email", email)
        input("Password", password)
        ui.onNodeWithTag("sign-in").performScrollTo().performClick()
        waitFor("Welcome back!")
        ui.runOnIdle { assertEquals(email, UserSession.email) }
        waitFor("Offline groceries")
        ui.onNodeWithContentDescription("Family", useUnmergedTree = true).performClick()
        ui.onNodeWithText("Join requests").performScrollTo().performClick()
        waitFor(memberAddress)
        ui.onNodeWithText("Approve").performScrollTo().performClick()
        waitFor("No pending requests")
        ui.onNodeWithText("Back to family").performClick()
        waitFor("Test Member")
        ui.onNodeWithContentDescription("Home", useUnmergedTree = true).performClick()
        logout()
        input("Email", memberAddress)
        input("Password", password)
        ui.onNodeWithTag("sign-in").performScrollTo().performClick()
        waitFor("Logged in as Test Member")
        ui.onNodeWithText("Offline groceries").assertDoesNotExist()
        ui.onNodeWithText("Insights").performScrollTo().performClick()
        waitFor("Insights & Tips")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Logout").performClick()
        waitFor("Forgot password?")
    }

    @Test fun headCanSaveAndRefreshWithoutCountingAnExpenseTwice() {
        openLogin()
        startDemo("Family head")
        ui.onNodeWithContentDescription("Add Expense").performClick()
        ui.onNodeWithText("Expense Name").performTextInput("Bus ticket")
        ui.onNodeWithText("Amount").performTextInput("250")
        ui.onNodeWithText("Save").performClick()
        val total = "₨${formatAmount(13100.0)}"
        ui.onAllNodesWithText(total).onFirst().assertExists()
        ui.onNodeWithContentDescription("Budget", useUnmergedTree = true).performClick()
        ui.onNodeWithText("Budget Overview").assertExists()
        ui.onNodeWithContentDescription("Insights", useUnmergedTree = true).performClick()
        ui.onNodeWithText("Insights & Tips").assertExists()
        ui.onNodeWithContentDescription("Family", useUnmergedTree = true).performClick()
        ui.onNodeWithText("Ayesha's Family").assertExists()
        ui.onNodeWithContentDescription("Helper", useUnmergedTree = true).performClick()
        ui.onNodeWithText("Offline budget helper").assertExists()
        ui.onNodeWithContentDescription("Home", useUnmergedTree = true).performClick()
        ui.onAllNodesWithText(total).onFirst().assertExists()
        ui.onNodeWithText("Exit demo").performClick()
        ui.onNodeWithText("Forgot password?").assertExists()
        ui.runOnIdle { assertNull(UserSession.token) }
    }

    @Test fun budgetEditsSurviveNavigation() {
        openLogin()
        startDemo("Family head")
        ui.onNodeWithContentDescription("Budget", useUnmergedTree = true).performClick()
        ui.onAllNodesWithText("Groceries").onLast().performScrollTo().performClick()
        ui.onNodeWithText("Budget (PKR)").performTextReplacement("19000")
        ui.onNodeWithText("Save").performClick()
        ui.onNodeWithText("Budget: ₨${formatAmount(19000.0)}").assertExists()
        ui.onNodeWithContentDescription("Edit Monthly Budget").performScrollTo().performClick()
        ui.onNodeWithText("Monthly Budget (₨)").performTextReplacement("81000")
        ui.onNodeWithText("Save & Continue").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Add Expense").assertExists()
        ui.onNodeWithContentDescription("Budget", useUnmergedTree = true).performClick()
        ui.onNodeWithText("₨${formatAmount(81000.0)}").assertExists()
        ui.onNodeWithText("Budget: ₨${formatAmount(19000.0)}").assertExists()
        ui.onNodeWithText("Exit demo").performClick()
    }

    @Test fun memberCanLogAnExpenseAndSignOut() {
        openLogin()
        startDemo("Member")
        ui.onNodeWithText("My Expenses").assertExists()
        ui.onNodeWithText("Logged in as Hamza").assertExists()
        ui.onNodeWithContentDescription("Add Expense").performClick()
        ui.onNodeWithText("Expense name").performTextInput("Bread")
        ui.onNodeWithText("Amount").performTextInput("250")
        ui.onNodeWithText("Add").performClick()
        ui.onNodeWithText("₨${formatAmount(1750.0)}").assertExists()
        ui.onNodeWithText("Logout").performClick()
        ui.onNodeWithText("Forgot password?").performScrollTo().performClick()
        ui.onNodeWithText("Forgot Password").assertExists()
        ui.runOnIdle { assertNull(UserSession.token) }
    }
}
