package com.tfdev.easyfamilykata.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

// ---------- REQUEST DTOs ----------

data class LoginRequest(
    val email: String,
    val password: String
)

data class SignupHeadRequest(
    val full_name: String,
    val email: String,
    val password: String
)

data class SignupMemberRequest(
    val full_name: String,
    val email: String,
    val password: String,
    val family_code: String
)

// 🔹 Updated: request body for /family/setup (use starting_balance etc)
data class FamilySetupRequest(
    val starting_balance: Int,
    val monthly_income: Int,
    val monthly_budget: Int,
    val year: Int,
    val month: Int,
    val members: List<String>
)

// 🔹 Updated: monthly setup request body for existing families (includes opening_balance)
data class MonthlySetupRequest(
    val year: Int,
    val month: Int,
    val opening_balance: Int,
    val monthly_income: Int,
    val monthly_budget: Int
)

// 🔹 New: simple “status + message” response for /family/setup
data class BasicStatusResponse(
    val status: Boolean,
    val message: String
)




// ---------- RESPONSE DTOS ----------
// Shape matches your login + signup responses

data class UserDto(
    val id: Int,
    val full_name: String? = null,      // sometimes missing in response
    val email: String,
    val role: String,
    val family_code: String? = null
)

data class LoginResponse(
    val status: Boolean,
    val message: String,
    val token: String,
    val user: UserDto
)

// ---------- RESET PASSWORD FLOW MODELS ----------

// 1) Send code
data class SendCodeRequest(
    val email: String
)

// 2) Verify code
data class VerifyCodeRequest(
    val email: String,
    val otp: String
)

// 3) Reset password
data class ResetPasswordRequest(
    val email: String,
    val new_password: String
)

// Generic simple response: { "status": true/false, "message": "..." }
data class SimpleApiResponse(
    val status: Boolean,
    val message: String
)

// =========================
// FAMILY SUMMARY MODELS
// =========================

data class FamilyMemberDto(
    val member_id: Int,
    val user_id: Int?,
    val name: String,
    val role: String,
    val allocated: Int,
    val spent: Int,
    val remaining: Int
)

// Added `needs_monthly_setup` boolean to reflect new API flag
data class FamilySummaryResponse(
    val status: Boolean,
    val message: String,
    // NEW: opening and closing balances returned by backend
    val opening_balance: Double? = null,
    val closing_balance: Double? = null,
    // Legacy fields (kept for backward compatibility)
    val total_balance: Double,
    val total_income: Double,
    val total_expenses: Double,
    val remaining_budget: Double,
    val monthly_budget: Double,
    val family_members: List<FamilyMemberDto>,
    val needs_monthly_setup: Boolean = false,
    // NEW: backend also returns monthly_income in some responses — prefer this for dashboard income
    val monthly_income: Double? = null
)


// --- Update member budget/name ---

data class UpdateMemberRequest(
    val member_id: Int,
    val name: String,
    val allocated_budget: Int,
    val role: String     // "member"
)

data class UpdateMemberDto(
    val id: Int,
    val name: String,
    val role: String,
    val allocated: Int,
    val spent: Int,
    val remaining: Int
)

data class UpdateMemberResponse(
    val status: Boolean,
    val message: String,
    val member: UpdateMemberDto
)

// Below your other response/request models
//data class ExpenseCategoryDto{
//    val name: String,
//    val icon: String
//}
//
//data class ExpenseCategoriesResponse(
//    val status: Boolean,
//    val categories: List<ExpenseCategoryDto>
//)
//get categoires dto's

data class ExpenseCategoryDto(
    val name: String,
    val icon: String,
    val budget: Int,
    val spent: Int,
    val remaining: Int
)

data class ExpenseCategoriesWithBudgetResponse(
    val status: Boolean,
    val role: String,
    val categories: List<ExpenseCategoryDto>
)


// Under your other DTOs(expense and categories)
// 🔹 Updated: include month and year in expense request body to satisfy backend validation
data class AddExpenseRequest(
    val name: String,
    val category: String,
    val amount: Int,
    val member_id: Int? = null,    // null = general family expense
    val month: Int,
    val year: Int
)

// 🔹 One expense item from backend
data class ExpenseItemDto(
    val id: Int,
    val name: String,
    val category: String,
    val amount: Double,
    val member_id: Int? = null
)

// 🔹 Wrapper for GET /expense/list
data class ExpenseListResponse(
    val status: Boolean,
    val message: String,
    val expenses: List<ExpenseItemDto>
)

data class CategoryBudgetRequest(
    val budgets: List<CategoryBudget>,
    val month: Int,
    val year: Int
)

data class CategoryBudget(
    val category: String,
    val budget: Double
)

// budget screen api

// Data class for the response from the /expense/insights API
data class BudgetInsights(
    val status: Boolean,
    val message: String,
    val predicted_total_budget: Int,
    val category_predictions: List<CategoryPrediction>,
    val monthly_budget: MonthlyBudget,
    val categories: List<Category>
)

// Data class for predicted categories (category-wise predictions)
data class CategoryPrediction(
    val name: String,
    val current: Int,
    val predicted: Int,
    val percentage_change: Int,
    val icon: String
)

// Data class for the monthly budget summary
data class MonthlyBudget(
    val budget: Int,
    val spent: Int,
    val remaining: Int
)

// Data class for individual budget categories (e.g. Groceries, Food, etc.)
data class Category(
    val name: String,
    val icon: String,
    val budget: Int,
    val spent: Int,
    val remaining: Int,
    // API can return fractional percentage values like 33.33 — use Double to avoid NumberFormatException
    val percentage_used: Double
)




// =========================
// MEMBER DETAILS(myexpense_screen) API MODELS
// =========================

data class MemberDetailsResponse(
    val status: Boolean,
    val member: MemberDetailsDto,
    val expenses: List<ExpenseItemDto>
)

data class MemberDetailsDto(
    val member_id: Int,
    val name: String,
    val role: String,
    val allocated_budget: Int,
    val total_spent: Int,
    val remaining: Int
)



// ---------- API INTERFACE ----------

interface AuthApi {

    @POST("auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<LoginResponse>

    @POST("auth/signup/head")
    suspend fun signupHead(
        @Body request: SignupHeadRequest
    ): Response<LoginResponse>

    @POST("auth/signup/member")
    suspend fun signupMember(
        @Body request: SignupMemberRequest
    ): Response<LoginResponse>

    @POST("auth/send-code")
    suspend fun sendCode(
        @Body request: SendCodeRequest
    ): Response<SimpleApiResponse>

    @POST("auth/verify-code")
    suspend fun verifyCode(
        @Body request: VerifyCodeRequest
    ): Response<SimpleApiResponse>

    @POST("auth/reset-password")
    suspend fun resetPassword(
        @Body request: ResetPasswordRequest
    ): Response<SimpleApiResponse>

    @POST("family/setup")
    suspend fun familySetup(
        @Header("Authorization") authHeader: String,
        @Body request: FamilySetupRequest
    ): Response<BasicStatusResponse>


    @GET("family/summary")
    suspend fun getFamilySummary(
        @Header("Authorization") authHeader: String
    ): Response<FamilySummaryResponse>


    @POST("/family/update-member")
    suspend fun updateMember(
        @Header("Authorization") authHeader: String,
        @Body request: UpdateMemberRequest
    ): Response<UpdateMemberResponse>

//    @GET("expense/categories")
//    suspend fun getExpenseCategories(): Response<ExpenseCategoriesResponse>

    @GET("expense/categories")
    suspend fun getExpenseCategories(
        @Header("Authorization") authHeader: String,
        @Query("month") month: Int,
        @Query("year") year: Int
    ): Response<ExpenseCategoriesWithBudgetResponse>


    @POST("/expense/add")
    suspend fun addExpense(
        @Header("Authorization") authHeader: String,
        @Body request: AddExpenseRequest
    ): Response<BasicStatusResponse>

    @GET("expense/list")
    suspend fun getExpenses(
        @Header("Authorization") authHeader: String,
        @Query("month") month: Int? = null,
        @Query("year") year: Int? = null
    ): Response<ExpenseListResponse>

    @POST("/categories/update-budget")
    suspend fun setCategoryBudgets(
        @Header("Authorization") authHeader: String,
        @Body request: CategoryBudgetRequest
    ): Response<BasicStatusResponse>


    // Endpoint to fetch expense insights
    @GET("/expense/insights")
    suspend fun getExpenseInsights(
        @Header("Authorization") authHeader: String
    ): Response<BudgetInsights>


    @GET("family/member/{member_id}")
    suspend fun getMemberDetails(
        @Header("Authorization") authHeader: String,
        @retrofit2.http.Path("member_id") memberId: Int
    ): Response<MemberDetailsResponse>

    // NEW: get current logged-in user profile
    @GET("users/me")
    suspend fun getCurrentUser(
        @Header("Authorization") authHeader: String
    ): Response<UserProfileResponse>

    // NEW: monthly setup for existing families
    @POST("/family/monthly-setup")
    suspend fun monthlySetup(
        @Header("Authorization") authHeader: String,
        @Body request: MonthlySetupRequest
    ): Response<BasicStatusResponse>

}

// Response wrapper for users/me
data class UserProfileResponse(
    val status: Boolean,
    val message: String,
    val user: UserDto
)
