package com.tfdev.easyfamilykata.storage

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Base64
import android.util.Patterns
import androidx.core.database.sqlite.transaction
import com.tfdev.easyfamilykata.network.*
import kotlinx.coroutines.*
import java.security.MessageDigest
import java.util.Calendar
import java.util.Locale

private class AccountError(val code: Int, val reason: String) : Exception(reason)
private fun verify(condition: Boolean, message: String, code: Int = 400) {
    if (!condition) throw AccountError(code, message)
}

private fun tokenKey(token: String) = Base64.encodeToString(AccountSecurity.digest(token), Base64.NO_WRAP)
private fun String.emailKey() = trim().lowercase(Locale.ROOT)
private fun String.recoveryKey() = filterNot { it.isWhitespace() || it == '-' }.uppercase(Locale.ROOT)
private fun String.displayCode() = chunked(5).joinToString("-")
private fun period(month: Int?, year: Int?): Int {
    val now = Calendar.getInstance()
    val m = month ?: (now[Calendar.MONTH] + 1)
    val y = year ?: now[Calendar.YEAR]
    verify(m in 1..12 && y in 2000..2100, "Choose a valid month and year.")
    return 100 * y + m
}

private val icons = linkedMapOf(
    "Groceries" to "🛒", "Food" to "🍽", "Transport" to "🚌", "Health" to "⚕",
    "Gifts" to "🎁", "Rent" to "🏠", "Utilities" to "💡", "Entertainment" to "🎬",
    "Education" to "📚", "Insurance" to "🛡"
)

private data class Identity(val user: UserDto, val family: Int, val member: Int?) {
    val id get() = user.id
    val head get() = user.role == "head"
    fun requireHead() = verify(head, "Only the family head can change this.", 403)
}

/** Each operation authorizes the session and reads or writes inside one SQLite transaction. */
internal class PhoneStore(
    context: Context,
    name: String = "easyfamilykata.db",
    private val unauthorized: (String) -> Unit = {}
) : AuthApi, java.io.Closeable {
    private val database = HouseholdDatabase(context.applicationContext, name)
    private val cleanup = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    override fun close() {
        cleanup.cancel()
        database.close()
    }

    private suspend fun <T> operation(block: SQLiteDatabase.() -> T): StoreResult<T> =
        withContext(Dispatchers.IO) {
            try {
                StoreResult.success(database.writableDatabase.transaction { block() })
            } catch (failure: AccountError) {
                StoreResult.failure(failure.code, failure.reason)
            } catch (failure: SQLiteException) {
                StoreResult.failure(503, "Could not access local storage. Check free space and retry.")
            }
        }

    private fun SQLiteDatabase.identity(key: String): Identity? =
        rows("""SELECT a.id,a.name,a.email,a.role,a.family,f.invite,m.id FROM accounts a
                JOIN families f ON f.id=a.family
                LEFT JOIN members m ON m.account=a.id AND m.family=a.family
                WHERE a.session_hash=? AND a.approval='approved'""", key) {
            val role = it.getString(3)
            val user = UserDto(it.getInt(0), it.getString(1), it.getString(2), role,
                if (role == "head") it.getString(5) else null)
            Identity(user, it.getInt(4), it.intOrNull(6))
        }.singleOrNull()

    private suspend fun <T> authorized(header: String, action: SQLiteDatabase.(Identity) -> T): StoreResult<T> {
        val result = operation {
            val token = header.removePrefix("Bearer ")
            val who = if (token != header) identity(tokenKey(token)) else null
            if (who == null) throw AccountError(401, "Please log in again.")
            action(who)
        }
        if (result.code() == 401) unauthorized(header)
        return result
    }

    private fun SQLiteDatabase.openSession(id: Int, recovery: String? = null): LoginResponse {
        val token = AccountSecurity.code(48)
        val key = tokenKey(token)
        execSQL("UPDATE accounts SET session_hash=? WHERE id=?", arrayOf(key, id))
        return LoginResponse(true, "Signed in", token, checkNotNull(identity(key)).user, recovery?.displayCode())
    }

    fun signOut(token: String) {
        cleanup.launch {
            operation {
                execSQL("UPDATE accounts SET session_hash=NULL WHERE session_hash=?", arrayOf(tokenKey(token)))
            }
        }
    }

    override suspend fun signupHead(request: SignupHeadRequest) =
        register(request.full_name, request.email, request.password, null)

    override suspend fun signupMember(request: SignupMemberRequest) =
        register(request.full_name, request.email, request.password, request.family_code.trim().uppercase(Locale.ROOT))

    private suspend fun register(fullName: String, email: String, password: String, invite: String?) = operation {
        val name = fullName.trim()
        val address = email.emailKey()
        verify(name.length in 1..100, "Enter your full name (up to 100 characters).")
        verify(address.length <= 254 && Patterns.EMAIL_ADDRESS.matcher(address).matches(), "Enter a valid email address.")
        verify(password.length in 6..256 && password.isNotBlank(), "Use a password with 6 to 256 characters.")
        val retry = rows("SELECT id,approval,salt,algorithm,password_hash FROM accounts WHERE email=?", address) {
            verify(invite != null && it.getString(1) == "rejected",
                "This email already has an account on this phone. Log in instead.", 409)
            verify(MessageDigest.isEqual(it.getBlob(4), AccountSecurity.derive(password, it.getBlob(2), it.getString(3))),
                "Use your existing password to request access again.", 403)
            it.getInt(0)
        }.singleOrNull()

        val family = if (invite == null) {
            insertRow("INSERT INTO families(invite) VALUES (?)", AccountSecurity.code(10))
        } else {
            rows("SELECT id FROM families WHERE invite=?", invite) { it.getInt(0) }.singleOrNull()
                ?: throw AccountError(404, "No family on this phone has that code. Check the Family tab on the head account.")
        }
        val salt = AccountSecurity.salt()
        val method = AccountSecurity.method()
        val recovery = AccountSecurity.code(20)
        val id = if (retry != null) {
            execSQL("UPDATE accounts SET family=?,name=?,recovery_hash=? WHERE id=?",
                arrayOf(family, name, AccountSecurity.digest(recovery), retry))
            retry
        } else insertRow("""INSERT INTO accounts(family,name,email,role,salt,algorithm,password_hash,recovery_hash)
                              VALUES (?,?,?,?,?,?,?,?)""", family, name, address,
            if (invite == null) "head" else "member", salt, method,
            AccountSecurity.derive(password, salt, method), AccountSecurity.digest(recovery))
        if (invite != null) {
            execSQL("UPDATE accounts SET approval='pending' WHERE id=?", arrayOf(id))
            LoginResponse(true, "Request sent", "", UserDto(id, name, address, "member"),
                recovery.displayCode(), pendingApproval = true)
        } else openSession(id, recovery)
    }

    private fun SQLiteDatabase.unclaimed(family: Int, name: String) =
        rows("""SELECT id FROM members WHERE family=? AND account IS NULL
                AND name=? COLLATE NOCASE""", family, name) { it.getInt(0) }.singleOrNull()

    override suspend fun pendingRequests(authHeader: String) = authorized(authHeader) { who ->
        who.requireHead()
        rows("SELECT id,name,email FROM accounts WHERE family=? AND approval='pending' ORDER BY id", who.family) {
            JoinRequest(it.getInt(0), it.getString(1), it.getString(2), unclaimed(who.family, it.getString(1)) != null)
        }
    }

    override suspend fun decideRequest(authHeader: String, account: Int, approve: Boolean) =
        authorized(authHeader) { who ->
            who.requireHead()
            val name = rows("""SELECT name FROM accounts WHERE family=? AND id=?
                               AND role='member' AND approval='pending'""", who.family, account) {
                it.getString(0)
            }.singleOrNull() ?: throw AccountError(404, "Request unavailable.")
            if (approve) {
                val placeholder = unclaimed(who.family, name)
                if (placeholder == null) {
                    insertRow("INSERT INTO members(family,account,name) VALUES (?,?,?)", who.family, account, name)
                } else {
                    execSQL("UPDATE members SET account=? WHERE id=? AND account IS NULL", arrayOf(account, placeholder))
                }
            }
            execSQL("UPDATE accounts SET approval=? WHERE id=?", arrayOf(if (approve) "approved" else "rejected", account))
            BasicStatusResponse(true, "Request updated")
        }

    override suspend fun login(request: LoginRequest) = operation {
        val invalid = "Email or password is incorrect for this phone."
        verify(request.password.length in 6..256, invalid, 401)
        val id = rows("SELECT id,salt,algorithm,password_hash,approval FROM accounts WHERE email=?", request.email.emailKey()) {
            val candidate = AccountSecurity.derive(request.password, it.getBlob(1), it.getString(2))
            verify(MessageDigest.isEqual(it.getBlob(3), candidate), invalid, 401)
            when (it.getString(4)) {
                "pending" -> throw AccountError(403, "Waiting for the family head to approve your request in Family on this phone.")
                "rejected" -> throw AccountError(403, "Request declined. Sign up again with your existing password to resend it.")
            }
            it.getInt(0)
        }.singleOrNull() ?: throw AccountError(401, invalid)
        openSession(id)
    }

    override suspend fun resetPassword(request: ResetPasswordRequest) = operation {
        val invalid = "Check the email and recovery code for this phone."
        val code = request.recoveryCode.recoveryKey()
        verify(code.length == 20, invalid)
        verify(request.newPassword.length in 6..256 && request.newPassword.isNotBlank(), "Use 6 to 256 characters.")
        val id = rows("SELECT id,recovery_hash FROM accounts WHERE email=?", request.email.emailKey()) {
            verify(MessageDigest.isEqual(it.getBlob(1), AccountSecurity.digest(code)), invalid)
            it.getInt(0)
        }.singleOrNull() ?: throw AccountError(400, invalid)
        val next = AccountSecurity.code(20)
        val salt = AccountSecurity.salt()
        val method = AccountSecurity.method()
        execSQL("""UPDATE accounts SET salt=?,algorithm=?,password_hash=?,recovery_hash=?,session_hash=NULL
                   WHERE id=?""", arrayOf(salt, method, AccountSecurity.derive(request.newPassword, salt, method),
            AccountSecurity.digest(next), id))
        RecoveryResponse(next.displayCode())
    }

    override suspend fun getCurrentUser(authHeader: String) =
        authorized(authHeader) { who -> UserProfileResponse(true, "", who.user) }

    private fun SQLiteDatabase.saveMonth(who: Identity, request: MonthlySetupRequest) {
        who.requireHead()
        verify(request.opening_balance >= 0 && request.monthly_income >= 0 && request.monthly_budget > 0,
            "Enter a positive monthly budget and non-negative income and balance.")
        execSQL("INSERT OR REPLACE INTO months(family,period,opening,income,budget) VALUES(?,?,?,?,?)",
            arrayOf(who.family, period(request.month, request.year), request.opening_balance,
                request.monthly_income, request.monthly_budget))
    }

    override suspend fun monthlySetup(authHeader: String, request: MonthlySetupRequest) =
        authorized(authHeader) { who ->
            saveMonth(who, request)
            BasicStatusResponse(true, "Month saved")
        }

    override suspend fun familySetup(authHeader: String, request: FamilySetupRequest) =
        authorized(authHeader) { who ->
            saveMonth(who, MonthlySetupRequest(request.year, request.month, request.starting_balance,
                request.monthly_income, request.monthly_budget))
            request.members.map(String::trim).filter(String::isNotEmpty).forEach { name ->
                verify(name.length <= 100, "Member names must be at most 100 characters.")
                execSQL("""INSERT INTO members(family,name) SELECT ?,?
                    WHERE NOT EXISTS (SELECT 1 FROM members WHERE family=? AND name=? COLLATE NOCASE)""",
                    arrayOf(who.family, name, who.family, name))
            }
            BasicStatusResponse(true, "Family saved")
        }

    private fun SQLiteDatabase.roster(who: Identity, key: Int): List<FamilyMemberDto> =
        rows("""SELECT m.id,m.account,m.name,m.relation,COALESCE(a.amount,0),COALESCE(SUM(e.amount),0)
            FROM members m
            LEFT JOIN allowances a ON a.member=m.id AND a.period=?
            LEFT JOIN expenses e ON e.member=m.id AND e.period=? AND e.family=m.family
            WHERE m.family=? AND (?='1' OR m.account=?) GROUP BY m.id ORDER BY m.id""",
            key, key, who.family, if (who.head) 1 else 0, who.id) {
            val allowance = it.getInt(4)
            val spent = it.getInt(5)
            FamilyMemberDto(it.getInt(0), it.intOrNull(1), it.getString(2), it.getString(3),
                allowance, spent, allowance - spent)
        }

    private fun SQLiteDatabase.entries(who: Identity, key: Int, member: Int? = null): List<ExpenseItemDto> {
        val filter = when {
            member != null -> "member=?"
            who.head -> "family=?"
            else -> "account=?"
        }
        val id = member ?: if (who.head) who.family else who.id
        return rows("""SELECT id,name,category,amount,member FROM expenses
            WHERE family=? AND period=? AND $filter ORDER BY id""", who.family, key, id) {
            ExpenseItemDto(it.getInt(0), it.getString(1), it.getString(2), it.getDouble(3), it.intOrNull(4))
        }
    }

    override suspend fun getFamilySummary(authHeader: String, month: Int?, year: Int?) =
        authorized(authHeader) { who ->
            val key = period(month, year)
            val people = roster(who, key)
            val values = if (who.head) rows("SELECT opening,income,budget FROM months WHERE family=? AND period=?",
                who.family, key) { Triple(it.getDouble(0), it.getDouble(1), it.getDouble(2)) }.singleOrNull()
                else null
            val opening = values?.first ?: 0.0
            val income = values?.second ?: 0.0
            val budget = if (who.head) values?.third ?: 0.0 else people.single().allocated.toDouble()
            val spent = entries(who, key).sumOf { it.amount }
            FamilySummaryResponse(true, "", opening, opening + income - spent, opening, income,
                spent, budget - spent, budget, people, who.head && values == null, income)
        }

    override suspend fun getMemberDetails(authHeader: String, memberId: Int, month: Int?, year: Int?) =
        authorized(authHeader) { who ->
            val key = period(month, year)
            val member = roster(who, key).singleOrNull { it.member_id == memberId }
                ?: throw AccountError(404, "Member unavailable.")
            MemberDetailsResponse(true, MemberDetailsDto(memberId, member.name, member.role,
                member.allocated, member.spent, member.remaining), entries(who, key, memberId))
        }

    override suspend fun updateMember(authHeader: String, request: UpdateMemberRequest) =
        authorized(authHeader) { who ->
            who.requireHead()
            val key = period(request.month, request.year)
            val member = roster(who, key).singleOrNull { it.member_id == request.member_id }
                ?: throw AccountError(404, "Member unavailable.")
            val amount = request.allocated_budget
            val name = request.name.trim()
            val role = request.role.trim().ifBlank { "Member" }
            verify(amount >= 0 && name.length in 1..100 && role.length <= 50, "Check member name and allowance.")
            // Relationship labels never grant account permissions.
            execSQL("UPDATE members SET name=?,relation=? WHERE id=? AND family=?",
                arrayOf(name, role, member.member_id, who.family))
            execSQL("INSERT OR REPLACE INTO allowances(member,period,amount) VALUES(?,?,?)",
                arrayOf(member.member_id, key, amount))
            UpdateMemberResponse(true, "Saved", UpdateMemberDto(member.member_id, name, role,
                amount, member.spent, amount - member.spent))
        }

    override suspend fun getExpenseCategories(authHeader: String, month: Int, year: Int) =
        authorized(authHeader) { who ->
            val key = period(month, year)
            val limits = rows("SELECT name,amount FROM categories WHERE account=? AND period=?", who.id, key) {
                it.getString(0) to it.getInt(1)
            }.toMap()
            val ownerFilter = if (who.head) "family" else "account"
            val spent = rows("SELECT category,SUM(amount) FROM expenses WHERE $ownerFilter=? AND period=? GROUP BY category",
                if (who.head) who.family else who.id, key) { it.getString(0) to it.getInt(1) }.toMap()
            ExpenseCategoriesWithBudgetResponse(true, who.user.role, icons.map { (name, icon) ->
                val limit = limits[name] ?: 0
                val used = spent[name] ?: 0
                ExpenseCategoryDto(name, icon, limit, used, limit - used)
            })
        }

    override suspend fun setCategoryBudgets(authHeader: String, request: CategoryBudgetRequest) =
        authorized(authHeader) { who ->
            val key = period(request.month, request.year)
            for (item in request.budgets) {
                verify(item.category in icons && item.budget >= 0 && item.budget.toInt().toDouble() == item.budget,
                    "Use a whole, non-negative amount for every category.")
                execSQL("INSERT OR REPLACE INTO categories(account,period,name,amount) VALUES(?,?,?,?)",
                    arrayOf(who.id, key, item.category, item.budget.toInt()))
            }
            BasicStatusResponse(true, "Budgets saved")
        }

    override suspend fun addExpense(authHeader: String, request: AddExpenseRequest) =
        authorized(authHeader) { who ->
            verify(request.member_id == who.member, "You can only add your own expenses.", 403)
            verify(request.amount > 0 && request.category in icons && request.name.trim().length in 1..200,
                "Check your expense name, category and amount.")
            val key = period(request.month, request.year)
            val total = rows("SELECT COALESCE(SUM(amount),0) FROM expenses WHERE family=? AND period=?",
                who.family, key) { it.getLong(0) }.single()
            verify(total + request.amount <= Int.MAX_VALUE, "This exceeds the supported monthly total.")
            execSQL("""INSERT INTO expenses(family,account,member,period,name,category,amount)
                       VALUES(?,?,?,?,?,?,?)""", arrayOf(who.family, who.id, who.member, key,
                request.name.trim(), request.category, request.amount))
            BasicStatusResponse(true, "Expense saved")
        }

    override suspend fun getExpenses(authHeader: String, month: Int?, year: Int?) =
        authorized(authHeader) { who ->
            ExpenseListResponse(true, "", entries(who, period(month, year)))
        }
}
