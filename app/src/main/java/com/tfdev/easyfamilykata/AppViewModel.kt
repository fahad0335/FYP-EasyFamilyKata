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
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.Job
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


    // All writes are confirmed by the server before addExpense. A refresh replaces
    // temporary display IDs with server IDs instead of appending a second copy.
    fun setExpensesFromBackend(backendExpenses: List<ExpenseItemDto>) {
        val snapshot = backendExpenses.distinctBy { it.id }.map { it.toExpense() }
        expenses.clear()
        expenses.addAll(snapshot)
    }

    private fun ExpenseItemDto.toExpense() = Expense(
        id = id.toString(), memberId = member_id?.toString(), name = name,
        category = category, amount = amount
    )

    fun clearAllData() {
        viewModelScope.coroutineContext.cancelChildren()
        categoryBudgetsFromApi.value = emptyList()
        categoryBudgets.clear()
        isLoadingFamilySummary.value = false
        familySummaryError.value = null
        isLoadingBudgetInsights.value = false
        isLoadingUserProfile.value = false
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

    val categoryBudgets = androidx.compose.runtime.mutableStateMapOf<String, androidx.compose.runtime.MutableState<Double>>()

    // -------------------------------------------------------------------------
    // NEW: BUDGET INSIGHTS
    // -------------------------------------------------------------------------

    // State to hold budget insights
    val budgetInsights = mutableStateOf<BudgetInsights?>(null)
    
    // Loading and error states for budget insights
    val isLoadingBudgetInsights = mutableStateOf(false)
    val budgetInsightsError = mutableStateOf<String?>(null)

    // Function to fetch budget insights from storage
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
                val errorMsg = "Unable to load saved information."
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
        if (month == currentMonth.value && year == currentYear.value) return
        // Stop outstanding reads from populating the new period with last month's rows.
        clearAllData()
        currentMonth.value = month
        currentYear.value = year
    }

    private var summaryRequest: Job? = null
    fun fetchFamilySummary(authToken: String) {
        summaryRequest?.cancel()
        summaryRequest = viewModelScope.launch {
            isLoadingFamilySummary.value = true
            familySummaryError.value = null

            try {
                val response = ApiClient.authApi.getFamilySummary(authToken, currentMonth.value, currentYear.value)
                if (!response.isSuccessful) {
                    familySummaryError.value = com.tfdev.easyfamilykata.network.serviceError(
                        response.code(), "Unable to load the family summary."
                    )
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

                                val categories = catDeferred.await().body()?.takeIf { it.status }?.categories
                                val rows = expDeferred.await().body()?.takeIf { it.status }?.expenses
                                if (categories != null) {
                                    categoryBudgetsFromApi.value = categories
                                    categoryBudgets.clear()
                                    categories.forEach { c -> categoryBudgets[c.name] = mutableStateOf(c.budget.toDouble()) }
                                }
                                if (rows != null) setExpensesFromBackend(rows)
                                if (categories == null || rows == null) {
                                    familySummaryError.value = "Some monthly details could not be refreshed."
                                }
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            familySummaryError.value = "Could not refresh categories and expenses."
                        }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                familySummaryError.value = "Could not load this month’s summary."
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

        // ✅ If this expense belongs to a member, keep their "spent" in sync
        val memberId = expense.memberId
        if (memberId != null) {
            val delta = expense.amount.toInt()
            if (delta != 0) {
                updateMemberSpentDelta(memberId, delta)

                // Also update the currently selected / loaded member details so UI updates immediately
                val memberIdInt = memberId.toIntOrNull()
                val current = _memberDetails.value
                if (memberIdInt != null && current != null && current.member_id == memberIdInt) {
                    val newTotalSpent = current.total_spent + delta
                    val newRemaining = current.allocated_budget - newTotalSpent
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
                        month = currentMonth.value, year = currentYear.value,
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
                        month = currentMonth.value, year = currentYear.value,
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

    private var memberRequest: Job? = null

    fun fetchMemberDetails(memberId: Int) {
        memberRequest?.cancel()
        if (_memberDetails.value?.member_id != memberId) {
            _memberDetails.value = null
            _loadedMemberExpenses.value = emptyList()
        }
        memberRequest = viewModelScope.launch {
            val token = UserSession.token
            if (token.isNullOrBlank()) {
                _memberDetails.value = null
                return@launch
            }

            try {
                val response = ApiClient.authApi.getMemberDetails(
                    authHeader = "Bearer $token",
                    memberId = memberId, month = currentMonth.value, year = currentYear.value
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

                    // A single member response must never replace the household's monthly list.
                    _loadedMemberExpenses.value = body.expenses.map { it.toExpense() }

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
                        month = currentMonth.value, year = currentYear.value,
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
                     response.body()?.takeIf { it.status }?.expenses?.let { backendExpenses ->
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
                val summaryResponse = ApiClient.authApi.getFamilySummary("Bearer $token", currentMonth.value, currentYear.value)
                if (!summaryResponse.isSuccessful) {
                    Log.e("MEMBER_API", "Failed to get family summary: ${summaryResponse.code()}")
                    return@launch
                }

                val summaryBody = summaryResponse.body()
                if (summaryBody == null || !summaryBody.status) {
                    Log.e("MEMBER_API", "Invalid family summary response")
                    return@launch
                }

                // Account IDs and family member IDs are different. Names are not unique.
                val memberIdToUse = summaryBody.family_members.singleOrNull { it.user_id == userId }?.member_id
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
                userProfileError.value = "Unable to load saved information."
                Log.e("USER_API", "Exception fetching user profile", e)
            } finally {
                isLoadingUserProfile.value = false
            }
        }
    }

}
