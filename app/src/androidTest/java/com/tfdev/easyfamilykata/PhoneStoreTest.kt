package com.tfdev.easyfamilykata

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tfdev.easyfamilykata.network.*
import com.tfdev.easyfamilykata.storage.PhoneStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PhoneStoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "test-${UUID.randomUUID()}.db"
    private var db = PhoneStore(context, name)
    private val password = UUID.randomUUID().toString()
    private val owner = SignupHeadRequest("Local Head", "Head@example.com", password)
    private val LoginResponse.header get() = "Bearer $token"
    private fun <T> StoreResult<T>.ok() = checkNotNull(body()) { message() }

    @After fun removeTestDatabase() {
        db.close()
        context.deleteDatabase(name)
    }

    @Test fun credentialsPersistAndRecoveryIsSingleUse() = runBlocking {
        val signup = db.signupHead(owner).ok()
        assertEquals(409, db.signupHead(owner.copy(email = " head@example.com ")).code())
        db.close()
        db = PhoneStore(context, name)
        assertEquals("head", db.getCurrentUser(signup.header).ok().user.role)
        assertEquals(401, db.login(LoginRequest(owner.email, "incorrect")).code())
        val login = db.login(LoginRequest(" HEAD@example.com ", password)).ok()
        assertEquals(401, db.getCurrentUser(signup.header).code())
        val reset = ResetPasswordRequest(owner.email, signup.recoveryCode!!, password + "new")
        assertFalse(db.resetPassword(reset.copy(recoveryCode = "X".repeat(20))).isSuccessful)
        val next = db.resetPassword(reset).ok()
        assertNotEquals(signup.recoveryCode, next.recoveryCode)
        assertFalse(db.resetPassword(reset).isSuccessful)
        assertEquals(401, db.getCurrentUser(login.header).code())
        assertEquals(401, db.login(LoginRequest(owner.email, password)).code())
        assertEquals(login.user, db.login(LoginRequest(owner.email, reset.newPassword)).ok().user)
    }

    @Test fun requestsAllowancesPermissionsAndMonthBoundaries() = runBlocking {
        val head = db.signupHead(owner).ok()
        val other = db.signupHead(owner.copy(email = "other@example.com")).ok()
        val setup = FamilySetupRequest(1000, 6000, 5000, 2026, 12, listOf("Sam", "Ali"))
        db.familySetup(head.header, setup).ok()
        val members = db.getFamilySummary(head.header, 12, 2026).ok().family_members
        val sam = members.first().member_id
        val update = UpdateMemberRequest(sam, "Sam", 800, "Son", 12, 2026)
        db.updateMember(head.header, update).ok()
        val join = SignupMemberRequest("Sam", "sam@example.com", password, head.user.family_code!!.lowercase())
        assertEquals(404, db.signupMember(join.copy(family_code = "wrong")).code())
        val pending = db.signupMember(join).ok()
        assertTrue(pending.pendingApproval && pending.token.isEmpty())
        val credentials = LoginRequest(join.email, password)
        assertEquals(403, db.login(credentials).code())
        val request = db.pendingRequests(head.header).ok().single()
        assertTrue(request.existingMember)
        assertEquals(404, db.decideRequest(other.header, request.id, true).code())
        db.decideRequest(head.header, request.id, false).ok()
        assertEquals(403, db.login(credentials).code())
        db.signupMember(join).ok()
        db.decideRequest(head.header, request.id, true).ok()
        assertEquals(404, db.decideRequest(head.header, request.id, false).code())
        val member = db.login(credentials).ok()
        assertEquals(403, db.pendingRequests(member.header).code())
        assertEquals(403, db.familySetup(member.header, setup).code())
        assertEquals(403, db.updateMember(member.header, update).code())
        assertEquals(404, db.getMemberDetails(member.header, members.last().member_id).code())
        assertEquals(404, db.getMemberDetails(other.header, sam).code())
        val expense = AddExpenseRequest("Lunch", "Food", 300, sam, 12, 2026)
        assertEquals(403, db.addExpense(member.header, expense.copy(member_id = null)).code())
        db.addExpense(member.header, expense).ok()
        db.addExpense(head.header, expense.copy(member_id = null, amount = 200)).ok()
        db.addExpense(member.header, expense.copy(month = 1, year = 2027, amount = 50)).ok()
        val summary = db.getFamilySummary(head.header, 12, 2026).ok()
        assertEquals(2, summary.family_members.size)
        assertEquals(4500.0, summary.remaining_budget, 0.0)
        assertEquals(6500.0, summary.closing_balance!!, 0.0)
        val own = db.getFamilySummary(member.header, 12, 2026).ok().family_members.single()
        assertEquals(500, own.remaining)
        assertEquals(1, db.getExpenses(member.header, 12, 2026).ok().expenses.size)
        assertEquals(0, db.getExpenses(other.header, 12, 2026).ok().expenses.size)
        assertEquals(300, db.getMemberDetails(head.header, sam, 12, 2026).ok().member.total_spent)
        assertEquals(-50, db.getMemberDetails(head.header, sam, 1, 2027).ok().member.remaining)
        val limits = CategoryBudgetRequest(listOf(CategoryBudget("Food", 600.0)), 12, 2026)
        db.setCategoryBudgets(head.header, limits).ok()
        val household = db.getExpenseCategories(head.header, 12, 2026).ok().categories.single { it.name == "Food" }
        assertEquals(500, household.spent)
        assertEquals(100, household.remaining)
        assertEquals(300, db.getExpenseCategories(member.header, 12, 2026).ok().categories.single { it.name == "Food" }.spent)
        assertEquals(600, db.getExpenseCategories(head.header, 12, 2026).ok().categories.single { it.name == "Food" }.budget)
        assertTrue(db.getExpenseCategories(head.header, 1, 2027).ok().categories.all { it.budget == 0 })
        assertTrue(db.getExpenseCategories(member.header, 12, 2026).ok().categories.all { it.budget == 0 })
    }

    @Test fun versionOneUpgradeKeepsAnExistingHousehold() = runBlocking {
        val head = db.signupHead(owner).ok()
        db.addExpense(head.header, AddExpenseRequest("Test note", "Rent", 500, null, 12, 2026)).ok()
        db.close()
        context.openOrCreateDatabase(name, 0, null).use { raw ->
            raw.execSQL("""CREATE TABLE old_accounts AS SELECT id,family,name,email,role,salt,algorithm,
                password_hash,recovery_hash,session_hash FROM accounts""")
            raw.execSQL("DROP TABLE accounts")
            raw.execSQL("ALTER TABLE old_accounts RENAME TO accounts")
            raw.version = 1
        }
        db = PhoneStore(context, name)
        assertEquals(head.user, db.getCurrentUser(head.header).ok().user)
        assertEquals("Test note", db.getExpenses(head.header, 12, 2026).ok().expenses.single().name)
    }
}
