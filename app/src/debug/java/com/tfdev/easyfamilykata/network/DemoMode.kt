package com.tfdev.easyfamilykata.network

import java.util.Calendar

/** Explicitly entered local sandbox. No accounts, passwords or disk storage. */
internal object DemoMode {
    const val available = true
    var api: AuthApi? = null
        private set

    fun start(role: String): UserDto {
        val user = when (role) {
            "head" -> UserDto(1, "Ayesha", "head@example.invalid", role, "DEMO")
            "member" -> UserDto(2, "Hamza", "member@example.invalid", role, "DEMO")
            else -> error("Unknown demo role")
        }
        api = DemoFamily(user)
        return user
    }

    fun stop() {
        api = null
    }
}

private class DemoFamily(private val user: UserDto) : AuthApi {
    private val current = Calendar.getInstance()
    private var period = current.get(Calendar.YEAR) to (current.get(Calendar.MONTH) + 1)
    private var opening = 25000
    private var income = 120000
    private var budget = 80000
    private val members = mutableMapOf(
        11 to FamilyMemberDto(11, 2, "Hamza", "Son", 10000, 0, 10000),
        12 to FamilyMemberDto(12, 3, "Sara", "Daughter", 8000, 0, 8000)
    )
    private val defaults = mapOf(
        "Groceries" to 18000, "Food" to 9000, "Transport" to 8000, "Health" to 4000,
        "Gifts" to 2000, "Rent" to 20000, "Utilities" to 9000, "Entertainment" to 3000,
        "Education" to 5000, "Insurance" to 2000
    )
    private val limits = mutableMapOf(period to defaults.toMutableMap())
    private val entries = mutableMapOf(period to mutableListOf(
        ExpenseItemDto(1, "Weekly shop", "Groceries", 4500.0),
        ExpenseItemDto(2, "Electricity", "Utilities", 6200.0),
        ExpenseItemDto(3, "Bus pass", "Transport", 1500.0, 11),
        ExpenseItemDto(4, "Lunch", "Food", 650.0, 12)
    ))
    private var nextId = 5
    private val myMemberId get() = if (user.role == "member") 11 else null
    private fun expenses() = entries[period].orEmpty()
    private fun member(id: Int): FamilyMemberDto {
        val row = members.getValue(id)
        val spent = expenses().filter { it.member_id == id }.sumOf { it.amount }.toInt()
        return row.copy(spent = spent, remaining = row.allocated - spent)
    }

    private fun saved() = StoreResult.success(BasicStatusResponse(true, "Saved in this demo"))
    override suspend fun getCurrentUser(authHeader: String) =
        StoreResult.success(UserProfileResponse(true, "", user))

    override suspend fun getFamilySummary(authHeader: String, month: Int?, year: Int?): StoreResult<FamilySummaryResponse> {
        val spent = expenses().sumOf { it.amount }
        return StoreResult.success(FamilySummaryResponse(
            status = true, message = "", total_balance = opening.toDouble(),
            total_income = income.toDouble(), total_expenses = spent,
            remaining_budget = budget - spent, monthly_budget = budget.toDouble(),
            family_members = members.keys.map { member(it) }
        ))
    }

    override suspend fun getMemberDetails(authHeader: String, memberId: Int, month: Int?, year: Int?): StoreResult<MemberDetailsResponse> {
        val row = member(memberId)
        return StoreResult.success(MemberDetailsResponse(true,
            MemberDetailsDto(memberId, row.name, row.role, row.allocated, row.spent, row.remaining),
            expenses().filter { it.member_id == memberId }
        ))
    }

    override suspend fun updateMember(authHeader: String, request: UpdateMemberRequest): StoreResult<UpdateMemberResponse> {
        val id = request.member_id
        members[id] = member(id).copy(name = request.name, role = request.role, allocated = request.allocated_budget)
        val row = member(id)
        return StoreResult.success(UpdateMemberResponse(true, "",
            UpdateMemberDto(id, row.name, row.role, row.allocated, row.spent, row.remaining)
        ))
    }

    override suspend fun getExpenses(authHeader: String, month: Int?, year: Int?): StoreResult<ExpenseListResponse> {
        val key = (year ?: period.first) to (month ?: period.second)
        val rows = entries[key].orEmpty().filter { myMemberId == null || it.member_id == myMemberId }
        return StoreResult.success(ExpenseListResponse(true, "", rows))
    }

    override suspend fun addExpense(authHeader: String, request: AddExpenseRequest): StoreResult<BasicStatusResponse> {
        val rows = entries.getOrPut(request.year to request.month) { mutableListOf() }
        rows.add(ExpenseItemDto(nextId++, request.name, request.category, request.amount.toDouble(), request.member_id))
        return saved()
    }

    override suspend fun getExpenseCategories(authHeader: String, month: Int, year: Int): StoreResult<ExpenseCategoriesWithBudgetResponse> {
        val key = year to month
        val categories = (limits[key] ?: defaults).map { (name, limit) ->
            val spent = entries[key].orEmpty()
                .filter { it.category == name && (myMemberId == null || it.member_id == myMemberId) }
                .sumOf { it.amount }.toInt()
            ExpenseCategoryDto(name, "", limit, spent, limit - spent)
        }
        return StoreResult.success(ExpenseCategoriesWithBudgetResponse(true, user.role, categories))
    }

    override suspend fun setCategoryBudgets(authHeader: String, request: CategoryBudgetRequest): StoreResult<BasicStatusResponse> {
        val target = limits.getOrPut(request.year to request.month) { defaults.toMutableMap() }
        request.budgets.forEach { target[it.category] = it.budget.toInt() }
        return saved()
    }

    override suspend fun monthlySetup(authHeader: String, request: MonthlySetupRequest): StoreResult<BasicStatusResponse> {
        period = request.year to request.month
        opening = request.opening_balance
        income = request.monthly_income
        budget = request.monthly_budget
        return saved()
    }

    override suspend fun familySetup(authHeader: String, request: FamilySetupRequest) =
        monthlySetup(authHeader, MonthlySetupRequest(request.year, request.month,
            request.starting_balance, request.monthly_income, request.monthly_budget))

    override suspend fun login(request: LoginRequest) = StoreResult.failure<LoginResponse>(403, "Exit the demo first.")
    override suspend fun signupHead(request: SignupHeadRequest) = StoreResult.failure<LoginResponse>(403, "Exit the demo first.")
    override suspend fun signupMember(request: SignupMemberRequest) = StoreResult.failure<LoginResponse>(403, "Exit the demo first.")
    override suspend fun resetPassword(request: ResetPasswordRequest) = StoreResult.failure<RecoveryResponse>(403, "Exit the demo first.")
}
