package com.tfdev.easyfamilykata

import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfdev.easyfamilykata.network.FamilyMemberDto
import com.tfdev.easyfamilykata.network.ExpenseItemDto
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.network.UpdateMemberRequest
import com.tfdev.easyfamilykata.ui.screens.MemberDetails
import com.tfdev.easyfamilykata.ui.screens.UserSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import com.tfdev.easyfamilykata.network.BudgetInsights
import com.tfdev.easyfamilykata.network.ExpenseCategoryDto


// -----------------------------------------------------------------------------
// Expense Model
// -----------------------------------------------------------------------------
data class Expense(
    val id: String = System.currentTimeMillis().toString(),
    val memberId: String? = null,   // null = general family expense; set to memberId for member-specific
    val name: String,
    val category: String,
    val amount: Double,
    val date: String? = null        // e.g. "2025-11-26" or formatted date string
)

// -----------------------------------------------------------------------------
// CENTRAL SHARED VIEWMODEL
// -----------------------------------------------------------------------------
class AppViewModel : ViewModel() {




    // -------------------------------------------------------------------------
// MEMBER DETAILS (for MyExpensesScreen - backend authoritative)
// -------------------------------------------------------------------------

    private val _memberDetails = MutableStateFlow<com.tfdev.easyfamilykata.network.MemberDetailsDto?>(null)
    val memberDetails: StateFlow<com.tfdev.easyfamilykata.network.MemberDetailsDto?> =
        _memberDetails.asStateFlow()


    val categoryBudgetsFromApi = mutableStateOf<List<ExpenseCategoryDto>>(emptyList())

    // -------------------------------------------------------------------------
    // 1) EXPENSES + BUDGET
    // -------------------------------------------------------------------------

    // All expenses shared across Dashboard + Budget + Insights
    val expenses = mutableStateListOf<Expense>()



    // ✅ NEW: Fill expenses from backend (/expense/list)
    fun setExpensesFromBackend(backendExpenses: List<ExpenseItemDto>) {
        Log.d("EXPENSE_API", "setExpensesFromBackend called: backendCount=${backendExpenses.size} currentLocal=${expenses.size}")

        // Snapshot optimistic local items to re-append after backend sync
        val localSnapshot = expenses.toList()

        // Offload heavy mapping/grouping to background dispatcher
        viewModelScope.launch {
            val backendList = withContext(Dispatchers.Default) {
                backendExpenses.map { dto ->
                    Expense(
                        id = dto.id.toString(),
                        memberId = dto.member_id?.toString(),
                        name = dto.name,
                        category = dto.category,
                        amount = dto.amount,
                        date = null
                    )
                }
            }

            // Update UI-state on main thread
            expenses.clear()
            // Always insert backend list freshly so no previous-session data lingers
            backendList.forEach { expenses.add(it) }

            val backendIds = backendList.map { it.id }.toSet()
            // Re-add local items that aren't present in backend (optimistic items)
            localSnapshot.filter { it.id !in backendIds }.forEach { expenses.add(it) }

            // Reconcile per-member spent totals from the authoritative expenses list
            try {
                val perMemberSums: Map<String, Int> = withContext(Dispatchers.Default) {
                    expenses
                        .groupBy { it.memberId ?: "" }
                        .mapValues { entry -> entry.value.sumOf { it.amount }.toInt() }
                }

                Log.d("EXPENSE_API", "perMemberSums: ${perMemberSums}")

                // Update existing _members entries with recalculated spent amounts
                _members.update { current ->
                    var updated = current
                    perMemberSums.forEach { (memberIdKey, sum) ->
                        if (memberIdKey.isBlank()) return@forEach
                        val existing = updated[memberIdKey]
                        if (existing != null && existing.spent != sum) {
                            updated = updated + (memberIdKey to existing.copy(spent = sum))
                        }
                    }
                    updated
                }
            } catch (e: Exception) {
                // Don't crash reconciliation — logging only
                Log.e("RECONCILE", "Error reconciling member spent totals", e)
            }
        }
    }

    fun clearAllData() {
        // Clear expenses (mutableStateListOf)
        expenses.clear()

        // Clear member-specific state
        _memberDetails.value = null
        _members.value = emptyMap()
        _loadedMemberExpenses.value = emptyList()

        // Clear budget insights
        budgetInsights.value = null
        budgetInsightsError.value = null

        // Reset the needsMonthlySetup flag
        needsMonthlySetup.value = false

        // Reset total income, balance, and monthly budget
        totalIncome.value = 0.0
        totalBalance.value = 0.0
        monthlyBudget.value = 0.0

        // Clear user profile state
        userProfile.value = null
        userProfileError.value = null

        // Reset stored month/year state
        currentMonth.value = null
        currentYear.value = null
    }


    // Total income and balance (will be overridden by backend summary)
    // Start with zero values so new users (no setup yet) don't hide the setup prompt
    val totalIncome = mutableStateOf(0.0)
    val totalBalance = mutableStateOf(0.0)

    // Monthly budget (only used in summary card)
    // Default to 0.0 so the dashboard can detect "no monthly budget yet" for new users
    val monthlyBudget = mutableStateOf(0.0)

    // Default category budgets
    val categoryBudgets = mutableMapOf(
        "Food" to mutableStateOf(12000.0),
        "Groceries" to mutableStateOf(7000.0),
        "Transport" to mutableStateOf(5000.0),
        "Shopping" to mutableStateOf(8000.0),
        "Health" to mutableStateOf(3000.0),
        "Education" to mutableStateOf(6000.0),
        "Bills" to mutableStateOf(10000.0),
        "Travel" to mutableStateOf(4000.0),
        "Entertainment" to mutableStateOf(5000.0),
        "Other" to mutableStateOf(2000.0)
    )

    // -------------------------------------------------------------------------
    // NEW: BUDGET INSIGHTS
    // -------------------------------------------------------------------------

    // State to hold budget insights
    val budgetInsights = mutableStateOf<BudgetInsights?>(null)
    
    // Loading and error states for budget insights
    val isLoadingBudgetInsights = mutableStateOf(false)
    val budgetInsightsError = mutableStateOf<String?>(null)

    // Function to fetch budget insights using Retrofit
    fun fetchBudgetInsights(authToken: String) {
        viewModelScope.launch {
            isLoadingBudgetInsights.value = true
            budgetInsightsError.value = null

            try {
                // Use the /expense/categories endpoint (returns categories with budget/spent)
                // Use AppViewModel currentMonth/currentYear if available, otherwise fall back to current date
                val monthToUse = currentMonth.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1
                val yearToUse = currentYear.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

                val response = ApiClient.authApi.getExpenseCategories(authToken, monthToUse, yearToUse)
                if (response.isSuccessful) {
                    val body = response.body()
                    if (body != null && body.status) {
                        // Map ExpenseCategoryDto -> Category (network model)
                        val mappedCategories = body.categories.map { c ->
                            com.tfdev.easyfamilykata.network.Category(
                                name = c.name,
                                icon = c.icon,
                                budget = c.budget,
                                spent = c.spent,
                                remaining = c.remaining,
                                percentage_used = if (c.budget > 0) (c.spent.toDouble() / c.budget * 100.0) else 0.0
                            )
                        }

                        // Build a minimal MonthlyBudget using ViewModel monthlyBudget + computed spent
                        val monthlyBudgetInt = monthlyBudget.value.toInt()
                        val totalSpentInt = getTotalExpenses().toInt()
                        val monthly = com.tfdev.easyfamilykata.network.MonthlyBudget(
                            budget = monthlyBudgetInt,
                            spent = totalSpentInt,
                            remaining = (monthlyBudgetInt - totalSpentInt).coerceAtLeast(0)
                        )

                        val insights = BudgetInsights(
                             status = true,
                             message = "Categories loaded",
                             predicted_total_budget = 0,
                             category_predictions = emptyList(),
                             monthly_budget = monthly,
                             categories = mappedCategories
                         )

                         // Update ViewModel state
                         budgetInsights.value = insights

                        // Ensure categoryBudgets map also reflects backend values
                        mappedCategories.forEach { cat ->
                            if (!categoryBudgets.containsKey(cat.name)) {
                                categoryBudgets[cat.name] = mutableStateOf(cat.budget.toDouble())
                            } else {
                                categoryBudgets[cat.name]?.value = cat.budget.toDouble()
                            }
                        }

                        // Also keep a raw copy for screens that read the API list directly
                        categoryBudgetsFromApi.value = body.categories

                        budgetInsightsError.value = null
                    } else {
                        // ExpenseCategoriesWithBudgetResponse does not include a `message` field.
                        // Use the HTTP response message or a simple default error text instead.
                        budgetInsightsError.value = response.message().takeIf { it.isNotBlank() } ?: "Failed to load categories"
                        Log.e("API_ERROR", "Error loading categories: ${response.message()}")
                    }
                } else {
                    val errorMsg = "Failed to fetch categories: ${response.code()}"
                    budgetInsightsError.value = errorMsg
                    Log.e("API_ERROR", errorMsg)
                }
            } catch (e: Exception) {
                val errorMsg = "Network error: ${e.localizedMessage ?: e.message}"
                budgetInsightsError.value = errorMsg
                Log.e("API_ERROR", "Exception: $errorMsg", e)
            } finally {
                isLoadingBudgetInsights.value = false
            }
        }
    }



    // -------------------------------------------------------------------------
    // FAMILY SUMMARY (moved network logic here so composable isn't doing heavy work)
    // -------------------------------------------------------------------------

    val isLoadingFamilySummary = mutableStateOf(false)
    val familySummaryError = mutableStateOf<String?>(null)

    // NEW: flag from backend telling UI to prompt monthly setup
    val needsMonthlySetup = mutableStateOf(false)

    // Store the current month/year set by family setup so other API calls reuse it
    val currentMonth = mutableStateOf<Int?>(null)
    val currentYear = mutableStateOf<Int?>(null)

    fun setMonthYear(month: Int, year: Int) {
        currentMonth.value = month
        currentYear.value = year
    }

    fun fetchFamilySummary(authToken: String) {
        viewModelScope.launch {
            isLoadingFamilySummary.value = true
            familySummaryError.value = null

            try {
                val response = ApiClient.authApi.getFamilySummary(authHeader = authToken)
                if (!response.isSuccessful) {
                    val errText = try { response.errorBody()?.string() } catch (_: Exception) { null }
                    Log.e("FAMILY_SUMMARY", "getFamilySummary failed code=${response.code()} body=$errText")
                    familySummaryError.value = "Failed to load dashboard summary. Code=${response.code()}"
                } else {
                    val body = response.body()
                    if (body == null || !body.status) {
                        // Use response message as a safe fallback when backend body doesn't include a message field
                        val serverMsg = body?.message ?: response.message().takeIf { it.isNotBlank() }
                        Log.e("FAMILY_SUMMARY", "getFamilySummary returned invalid body: ${serverMsg}")
                        familySummaryError.value = serverMsg ?: "Failed to load dashboard summary"
                     } else {
                        // Update ViewModel state from authoritative backend values
                        // Prefer opening_balance if backend provides it (new API), otherwise fall back to total_balance
                        val opening = body.opening_balance ?: body.total_balance
                        updateTotalBalance(opening)

                        // Prefer monthly_income if backend returned it; otherwise fall back to total_income
                        val backendIncome = body.monthly_income ?: body.total_income
                        updateIncome(backendIncome)

                        updateMonthlyBudget(body.monthly_budget)

                        // Set the new flag from backend
                        needsMonthlySetup.value = body.needs_monthly_setup

                        setMembersFromBackend(body.family_members)

                        // Fetch categories and expenses in parallel using coroutineScope + async
                        try {
                            // Clear any previously loaded expenses so the dashboard will show only the active month
                            expenses.clear()
                            coroutineScope {
                                val monthToUse = currentMonth.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1
                                val yearToUse = currentYear.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

                                val catDeferred = async { ApiClient.authApi.getExpenseCategories(authHeader = authToken, month = monthToUse, year = yearToUse) }
                                val expDeferred = async {
                                    ApiClient.authApi.getExpenses(
                                        authHeader = authToken,
                                        month = monthToUse,
                                        year = yearToUse
                                    )
                                }

                                val catResponse = catDeferred.await()
                                if (catResponse.isSuccessful) {
                                    val catBody = catResponse.body()
                                    if (catBody != null && catBody.status) {
                                        categoryBudgetsFromApi.value = catBody.categories
                                        catBody.categories.forEach { c ->
                                            if (!categoryBudgets.containsKey(c.name)) {
                                                categoryBudgets[c.name] = mutableStateOf(c.budget.toDouble())
                                            } else {
                                                categoryBudgets[c.name]?.value = c.budget.toDouble()
                                            }
                                        }
                                    }
                                } else {
                                    Log.e("FAMILY_SUMMARY", "getExpenseCategories failed code=${catResponse.code()}")
                                }

                                val expResponse = expDeferred.await()
                                if (expResponse.isSuccessful) {
                                    val expBody = expResponse.body()
                                    if (expBody != null && expBody.status) {
                                        setExpensesFromBackend(expBody.expenses)
                                    }
                                } else {
                                    Log.e("FAMILY_SUMMARY", "getExpenses failed code=${expResponse.code()}")
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("FAMILY_SUMMARY", "Error fetching categories/expenses", e)
                        }

                        familySummaryError.value = null
                    }
                }
            } catch (e: Exception) {
                familySummaryError.value = "Network error while loading summary."
                Log.e("FAMILY_SUMMARY", "Exception fetching family summary: ${e.message}", e)
            } finally {
                isLoadingFamilySummary.value = false
            }
        }
    }

    // -------------------------------------------------------------------------
    // CRUD FOR EXPENSES / INCOME / BUDGETS
    // -------------------------------------------------------------------------

    fun addExpense(expense: Expense) {
        expenses.add(expense)
        Log.d("EXPENSE_API", "addExpense called: id=${expense.id} memberId=${expense.memberId} amount=${expense.amount}")

        // ✅ If this expense belongs to a member, keep their "spent" in sync
        val memberId = expense.memberId
        if (memberId != null) {
            val delta = expense.amount.toInt()
            if (delta != 0) {
                // Synchronously update members map so UI reacts immediately
                _members.update { current ->
                    val m = current[memberId]
                    if (m != null) {
                        current + (memberId to m.copy(spent = (m.spent + delta)))
                    } else current
                }

                updateMemberSpentDelta(memberId, delta)

                // Also update the currently selected / loaded member details so UI updates immediately
                val memberIdInt = memberId.toIntOrNull()
                val current = _memberDetails.value
                if (memberIdInt != null && current != null && current.member_id == memberIdInt) {
                    val newTotalSpent = current.total_spent + delta
                    val newRemaining = (current.allocated_budget - newTotalSpent).coerceAtLeast(0)
                    // create a new copy of the DTO with updated totals
                    _memberDetails.value = current.copy(
                        total_spent = newTotalSpent,
                        remaining = newRemaining
                    )

                    // Also push the optimistic expense into loadedMemberExpenses so MemberDetailsScreen shows it immediately
                    try {
                        _loadedMemberExpenses.update { currentList ->
                            val added = expense
                            // avoid duplicates by id
                            if (currentList.any { it.id == added.id }) currentList
                            else listOf(added) + currentList
                        }
                    } catch (e: Exception) {
                        Log.e("MEMBER_API", "Error updating loadedMemberExpenses on addExpense", e)
                    }
                }
            }
        }
    }

    @Suppress("unused")
    fun deleteExpense(expenseId: String) {
        // Find the expense before removing it so we can adjust member's spent
        val existing = expenses.find { it.id == expenseId }

        if (existing != null && existing.memberId != null) {
            val delta = -existing.amount.toInt()
            if (delta != 0) {
                updateMemberSpentDelta(existing.memberId, delta)
            }
        }

        expenses.removeAll { it.id == expenseId }
    }

    fun updateTotalBalance(value: Double) {
        totalBalance.value = value
    }

    fun updateIncome(value: Double) {
        totalIncome.value = value
    }

    fun updateMonthlyBudget(value: Double) {
        monthlyBudget.value = value
    }

    fun updateCategoryBudget(category: String, amount: Double) {
        categoryBudgets[category]?.value = amount
    }

    // -------------------------------------------------------------------------
    // COMPUTED VALUES
    // -------------------------------------------------------------------------

    fun getTotalExpenses(): Double {
        return expenses.sumOf { it.amount }
    }

    @Suppress("unused")
    fun getRemainingBalance(): Double {
        return totalBalance.value - getTotalExpenses()
    }

    @Suppress("unused")
    fun getTotalBudget(): Double {
        return categoryBudgets.values.sumOf { it.value }
    }

    @Suppress("unused")
    fun getCategorySpent(category: String): Double {
        return expenses.filter { it.category == category }
            .sumOf { it.amount }
    }

    @Suppress("unused")
    fun getRecentExpenses(): List<Expense> {
        return expenses.takeLast(5).reversed()
    }

    @Suppress("unused")
    fun getCategorySummary(): Map<String, Double> {
        return expenses.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
    }

    // -------------------------------------------------------------------------
    // MEMBER-SPECIFIC EXPENSES HELPER
    // -------------------------------------------------------------------------

    @Suppress("unused")
    fun getExpensesForMember(memberId: String): List<Expense> {
        val target = memberId.trim()
        return expenses.filter { it.memberId?.trim() == target }
    }

    // -------------------------------------------------------------------------
    // FAMILY MEMBERS + MEMBER BUDGETS (for FamilyScreen + MemberDetailsScreen)
    // -------------------------------------------------------------------------

    private val _members = MutableStateFlow<Map<String, MemberDetails>>(emptyMap())
    val members: StateFlow<Map<String, MemberDetails>> = _members.asStateFlow()

    // NEW: loaded member-specific expenses returned by GET /family/member/{id}
    private val _loadedMemberExpenses = MutableStateFlow<List<Expense>>(emptyList())
    val loadedMemberExpenses: StateFlow<List<Expense>> = _loadedMemberExpenses.asStateFlow()

    // User profile state (from GET /users/me)
    val userProfile = mutableStateOf<com.tfdev.easyfamilykata.network.UserDto?>(null)
    val isLoadingUserProfile = mutableStateOf(false)
    val userProfileError = mutableStateOf<String?>(null)

    init {
        _members.value = emptyMap()
    }

    @Suppress("unused")
    fun getMembersList(): List<MemberDetails> {
        return _members.value.values.toList()
    }

    @Suppress("unused")
    fun loadMember(memberId: String) {
        viewModelScope.launch {
            if (_members.value.containsKey(memberId)) return@launch
        }
    }

    fun setMembersFromBackend(dtoList: List<FamilyMemberDto>) {
        val newMap: Map<String, MemberDetails> = dtoList.associate { dto ->
            val id = dto.member_id.toString()
            id to MemberDetails(
                id = id,
                name = dto.name,
                role = dto.role,
                allocated = dto.allocated,
                spent = dto.spent
            )
        }

        _members.value = newMap
    }

    fun updateMemberBudget(memberId: String, newBudget: Int) {
        viewModelScope.launch {
            val currentMember = _members.value[memberId]
            if (currentMember == null) return@launch

            val token = UserSession.token
            if (token.isNullOrBlank()) return@launch

            try {
                val numericId = currentMember.id.toIntOrNull() ?: return@launch

                val response = ApiClient.authApi.updateMember(
                    authHeader = "Bearer $token",
                    request = UpdateMemberRequest(
                        member_id = numericId,
                        name = currentMember.name,
                        allocated_budget = newBudget,
                        role = currentMember.role.lowercase()
                    )
                )

                if (!response.isSuccessful) return@launch

                val body = response.body()
                if (body == null || !body.status) return@launch

                val updated = body.member
                _members.update { current ->
                    current + (
                            memberId to currentMember.copy(
                                name = updated.name,
                                role = updated.role,
                                allocated = updated.allocated,
                                spent = updated.spent
                            )
                            )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // -------------------------------------------------------------------------
    // UPDATE MEMBER ROLE/NAME (called from FamilyScreen when user edits a member)
    // -------------------------------------------------------------------------
    fun updateMemberDetailsRemote(memberId: String, newName: String, newRole: String) {
        viewModelScope.launch {
            val token = UserSession.token
            if (token.isNullOrBlank()) return@launch

            val current = _members.value[memberId]
            if (current == null) return@launch

            try {
                val numericId = memberId.toIntOrNull() ?: return@launch

                val response = ApiClient.authApi.updateMember(
                    authHeader = "Bearer $token",
                    request = UpdateMemberRequest(
                        member_id = numericId,
                        name = newName.ifBlank { current.name },
                        allocated_budget = current.allocated,
                        role = newRole.lowercase()
                    )
                )

                if (!response.isSuccessful) {
                    Log.e("MEMBER_API", "updateMember failed code=${response.code()}")
                    return@launch
                }

                val body = response.body()
                if (body == null || !body.status) {
                    val serverMsg = body?.message ?: response.message().takeIf { it.isNotBlank() }
                    Log.e("MEMBER_API", "updateMember returned failure: ${serverMsg}")
                    return@launch
                }

                // Update local members map with returned values
                _members.update { currentMap ->
                    val existing = currentMap[memberId]
                    if (existing != null) {
                        currentMap + (memberId to existing.copy(
                            name = body.member.name,
                            role = body.member.role,
                            allocated = body.member.allocated,
                            spent = body.member.spent
                        ))
                    } else currentMap
                }

                // If this member is currently loaded in _memberDetails, update that too
                val loaded = _memberDetails.value
                if (loaded != null && loaded.member_id.toString() == memberId) {
                    _memberDetails.value = loaded.copy(
                        name = body.member.name,
                        role = body.member.role,
                        allocated_budget = body.member.allocated,
                        total_spent = body.member.spent,
                        remaining = body.member.remaining
                    )
                }

            } catch (e: Exception) {
                Log.e("MEMBER_API", "Exception updating member details", e)
            }
        }
    }

    private fun updateMemberSpentDelta(memberId: String, delta: Int) {
        viewModelScope.launch {
            _members.update { current ->
                val member = current[memberId]
                // Use safe-let to avoid nullable smart-cast issues inside lambda
                member?.let { m ->
                    val newSpent = (m.spent + delta).coerceAtLeast(0)
                    current + (memberId to m.copy(spent = newSpent))
                } ?: current
            }
        }
    }

    fun fetchMemberDetails(memberId: Int) {
        viewModelScope.launch {
            val token = UserSession.token
            if (token.isNullOrBlank()) {
                _memberDetails.value = null
                return@launch
            }

            try {
                val response = ApiClient.authApi.getMemberDetails(
                    authHeader = "Bearer $token",
                    memberId = memberId
                )

                if (response.isSuccessful && response.body()?.status == true) {
                    val body = response.body()!!

                    // ✅ 1) Update member details (budget card)
                    _memberDetails.value = body.member

                    // Also reconcile the _members map entry for this member so lists reflect
                    // the authoritative allocated/spent values returned by member endpoint.
                    try {
                        val memberKey = body.member.member_id.toString()
                        val existing = _members.value[memberKey]

                        if (existing != null) {
                            _members.update { current ->
                                current + (memberKey to existing.copy(
                                    name = body.member.name,
                                    role = body.member.role,
                                    allocated = body.member.allocated_budget,
                                    spent = body.member.total_spent
                                ))
                            }
                        } else {
                            // If member wasn't present, add them to the map
                            _members.update { current ->
                                current + (memberKey to MemberDetails(
                                    id = memberKey,
                                    name = body.member.name,
                                    role = body.member.role,
                                    allocated = body.member.allocated_budget,
                                    spent = body.member.total_spent
                                ))
                            }
                        }
                    } catch (ex: Exception) {
                        Log.e("MEMBER_API", "Error updating members map from member details", ex)
                    }

                    // Also populate loadedMemberExpenses with converted Expense models from this API
                    try {
                        val mapped = body.expenses.map { dto ->
                            Expense(
                                id = dto.id.toString(),
                                memberId = dto.member_id?.toString(),
                                name = dto.name,
                                category = dto.category,
                                amount = dto.amount,
                                date = null
                            )
                        }
                        _loadedMemberExpenses.value = mapped
                    } catch (ex: Exception) {
                        Log.e("MEMBER_API", "Could not map loaded member expenses", ex)
                    }

                    // ✅ 2) Update expenses list FROM BACKEND
                    setExpensesFromBackend(body.expenses)

                } else {
                    Log.e("MEMBER_API", "Failed: ${response.code()}")
                    _memberDetails.value = null
                }
            } catch (ex: Exception) {
                Log.e("MEMBER_API", "Exception", ex)
                _memberDetails.value = null
            }
        }
    }

    // Update the loaded member's allocated budget (used from MemberDetails screen)
    fun updateLoadedMemberBudget(memberId: Int, newBudget: Int) {
        viewModelScope.launch {
            val token = UserSession.token
            if (token.isNullOrBlank()) return@launch

            val current = _memberDetails.value
            if (current == null) return@launch

            try {
                val response = ApiClient.authApi.updateMember(
                    authHeader = "Bearer $token",
                    request = UpdateMemberRequest(
                        member_id = memberId,
                        name = current.name,
                        allocated_budget = newBudget,
                        role = current.role
                    )
                )

                if (!response.isSuccessful) return@launch
                val body = response.body()
                if (body == null || !body.status) return@launch

                // Map UpdateMemberDto (body.member) -> MemberDetailsDto expected by _memberDetails
                val updatedMemberDto = com.tfdev.easyfamilykata.network.MemberDetailsDto(
                    member_id = body.member.id,
                    name = body.member.name,
                    role = body.member.role,
                    allocated_budget = body.member.allocated,
                    total_spent = body.member.spent,
                    remaining = body.member.remaining
                )

                // Update the loaded member details with server response (converted DTO)
                _memberDetails.value = updatedMemberDto

                // Also update members map entry if present (local MemberDetails expects allocated/spent)
                val memberKey = memberId.toString()
                val existing = _members.value[memberKey]
                if (existing != null) {
                    _members.update { currentMap ->
                        currentMap + (memberKey to existing.copy(
                            name = body.member.name,
                            role = body.member.role,
                            allocated = body.member.allocated,
                            spent = body.member.spent
                        ))
                    }
                }

            } catch (e: Exception) {
                Log.e("MEMBER_API", "Exception updating member budget", e)
            }
        }
    }

    fun fetchExpenses() {
        viewModelScope.launch {
            val token = UserSession.token
            if (token.isNullOrBlank()) {
                Log.e("EXPENSE_API", "Token is blank")
                return@launch
            }

            try {
                val monthToUse = currentMonth.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1
                val yearToUse = currentYear.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

                val response = ApiClient.authApi.getExpenses(
                    authHeader = "Bearer $token",
                    month = monthToUse,
                    year = yearToUse
                )
                 if (response.isSuccessful) {
                     response.body()?.expenses?.let { backendExpenses ->
                         setExpensesFromBackend(backendExpenses)
                         Log.d("EXPENSE_API", "Expenses synced. Count=${backendExpenses.size}")
                     }
                 } else {
                     Log.e("EXPENSE_API", "Failed: ${response.code()}")
                 }
             } catch (e: Exception) {
                 Log.e("EXPENSE_API", "Exception fetching expenses", e)
             }
         }
     }


    @Suppress("unused")
    fun fetchCategoryBudgets() {
        viewModelScope.launch {
            val token = UserSession.token ?: return@launch

            try {
                val monthToUse = currentMonth.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1
                val yearToUse = currentYear.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

                val response = ApiClient.authApi.getExpenseCategories("Bearer $token", monthToUse, yearToUse)
                if (response.isSuccessful && response.body()?.status == true) {
                    categoryBudgetsFromApi.value = response.body()!!.categories
                } else {
                    Log.e("CATEGORY_API", "Failed to load categories")
                }
            } catch (e: Exception) {
                Log.e("CATEGORY_API", "Exception", e)
            }
        }
    }

    fun fetchMemberDetailsByUserId(userId: Int) {
        viewModelScope.launch {
            val token = UserSession.token
            if (token.isNullOrBlank()) {
                Log.e("MEMBER_API", "Token blank in fetchMemberDetailsByUserId")
                _memberDetails.value = null
                return@launch
            }

            try {
                val summaryResponse = ApiClient.authApi.getFamilySummary(authHeader = "Bearer $token")
                if (!summaryResponse.isSuccessful) {
                    Log.e("MEMBER_API", "Failed to get family summary: ${summaryResponse.code()}")
                    return@launch
                }

                val summaryBody = summaryResponse.body()
                if (summaryBody == null || !summaryBody.status) {
                    Log.e("MEMBER_API", "Invalid family summary response")
                    return@launch
                }

                // Find member with matching user_id
                val found = summaryBody.family_members.find { it.user_id == userId }
                var memberIdToUse: Int? = null
                if (found != null) {
                    memberIdToUse = found.member_id
                    Log.d("MEMBER_API", "Found member_id=$memberIdToUse for user_id=$userId")
                } else {
                    // fallback: match by name if available in session
                    val loggedInName = UserSession.fullName
                    if (!loggedInName.isNullOrBlank()) {
                        val byName = summaryBody.family_members.find { it.name.equals(loggedInName, ignoreCase = true) }
                        if (byName != null) {
                            memberIdToUse = byName.member_id
                            Log.d("MEMBER_API", "Found member_id by name=$memberIdToUse for name=$loggedInName")
                        }
                    }
                }

                if (memberIdToUse != null) {
                    fetchMemberDetails(memberIdToUse)
                } else {
                    Log.e("MEMBER_API", "Could not determine member id for user_id=$userId")
                }

            } catch (e: Exception) {
                Log.e("MEMBER_API", "Exception in fetchMemberDetailsByUserId", e)
            }
        }
    }

    // User profile functions

    fun fetchUserProfile() {
        viewModelScope.launch {
            isLoadingUserProfile.value = true
            userProfileError.value = null

            val token = UserSession.token
            if (token.isNullOrBlank()) {
                userProfileError.value = "Not authenticated"
                isLoadingUserProfile.value = false
                return@launch
            }

            try {
                val response = ApiClient.authApi.getCurrentUser("Bearer $token")
                if (response.isSuccessful) {
                    val body = response.body()
                    if (body != null && body.status) {
                        userProfile.value = body.user
                        userProfileError.value = null
                    } else {
                        userProfileError.value = body?.message ?: response.message().takeIf { it.isNotBlank() } ?: "Failed to load user profile"
                    }
                } else {
                    userProfileError.value = "Failed to load user profile: ${response.code()}"
                }
            } catch (e: Exception) {
                userProfileError.value = "Network error: ${e.localizedMessage ?: e.message}"
                Log.e("USER_API", "Exception fetching user profile", e)
            } finally {
                isLoadingUserProfile.value = false
            }
        }
    }

    /**
     * Call whenever a new login succeeds to avoid sharing prior session state.
     */
    fun onNewUserSession() {
        clearAllData()
    }



}
