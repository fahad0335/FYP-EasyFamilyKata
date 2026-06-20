package com.tfdev.easyfamilykata.ui.screens

import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.network.CategoryBudget
import com.tfdev.easyfamilykata.network.CategoryBudgetRequest
import com.tfdev.easyfamilykata.network.ExpenseCategoryDto
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tfdev.easyfamilykata.AppViewModel
import androidx.compose.ui.platform.LocalContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberCategoryBudgetScreen(
    onFinished: () -> Unit,
    onBackToLogin: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var infoMessage by remember { mutableStateOf("") }

    // categories from backend
    var categories by remember {
        mutableStateOf<List<ExpenseCategoryDto>>(emptyList())
    }

    // dynamic budgets map: category -> input text
    val budgetsMap = remember { mutableStateMapOf<String, String>() }

    // get shared viewmodel to read month/year
    val appViewModel: AppViewModel = viewModel()
    val context = LocalContext.current

    // ✅ Fetch categories on load
    LaunchedEffect(Unit) {
        val token = UserSession.token
        if (token.isNullOrBlank()) {
            errorMessage = "Session expired. Please log in again."
            onBackToLogin()
            return@LaunchedEffect
        }

        try {
            isLoading = true

            val monthToUse = appViewModel.currentMonth.value ?: (java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1)
            val yearToUse = appViewModel.currentYear.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

            val response = ApiClient.authApi.getExpenseCategories("Bearer $token", monthToUse, yearToUse)

            if (!response.isSuccessful) {
                errorMessage = "Failed to load categories. Code=${response.code()}"
                isLoading = false
                return@LaunchedEffect
            }

            val body = response.body()
            if (body == null || !body.status) {
                errorMessage = body?.toString() ?: "Failed to load categories."
                isLoading = false
                return@LaunchedEffect
            }

            categories = body.categories

            // init inputs
            categories.forEach { cat ->
                if (!budgetsMap.containsKey(cat.name)) {
                    budgetsMap[cat.name] = ""
                }
            }


            isLoading = false
        } catch (e: Exception) {
            isLoading = false
            errorMessage = "Network error while loading categories."
            Log.e("MEMBER_CAT_FETCH", e.toString())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(30.dp))

            Text(
                text = "Set Your Category Budgets",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF004e7a)
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (isLoading) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (infoMessage.isNotEmpty()) {
                Text(infoMessage, color = Color(0xFF059669))
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (errorMessage.isNotEmpty()) {
                Text(errorMessage, color = Color.Red)
                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ✅ Dynamic category inputs
            // ✅ Dynamic category inputs
            categories.forEach { category ->
                val name = category.name   // extract String key

                OutlinedTextField(
                    value = budgetsMap[name] ?: "",
                    onValueChange = { budgetsMap[name] = it },
                    label = { Text("$name Budget (₨)") },
                    placeholder = { Text("e.g. 5000") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Spacer(modifier = Modifier.height(14.dp))
            }


            Spacer(modifier = Modifier.height(10.dp))

            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = !isLoading && categories.isNotEmpty(),
                onClick = {
                    // validate + submit
                    val token = UserSession.token
                    if (token.isNullOrBlank()) {
                        errorMessage = "Session expired. Please log in again."
                        onBackToLogin()
                        return@Button
                    }

                    // Validate all fields
                    val budgetsList = mutableListOf<CategoryBudget>()
                    for (category in categories) {
                        val name = category.name
                        val value = budgetsMap[name]?.toDoubleOrNull()
                        if (value == null) {
                            errorMessage = "Please enter valid budgets for all categories."
                            return@Button
                        }
                        budgetsList.add(
                            CategoryBudget(category = name, budget = value)
                        )
                    }


                    coroutineScope.launch {
                        try {
                            isLoading = true
                            errorMessage = ""
                            infoMessage = ""

                            // Determine month/year from shared AppViewModel (set on family setup) or fallback to current date
                            val monthToUse = appViewModel.currentMonth.value ?: (java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1)
                            val yearToUse = appViewModel.currentYear.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                            val request = CategoryBudgetRequest(budgets = budgetsList, month = monthToUse, year = yearToUse)

                            val response = ApiClient.authApi.setCategoryBudgets(
                                authHeader = "Bearer $token",
                                request = request
                            )

                            if (!response.isSuccessful) {
                                val code = response.code()
                                val errBody = try { response.errorBody()?.string() ?: "" } catch (_: Exception) { "" }
                                Log.e("MEMBER_CATEGORY_SAVE", "Code=$code Body=$errBody")

                                if (code == 401) {
                                    // Session expired or invalid token — clear stored session and navigate to login
                                    try {
                                        val prefs = context.getSharedPreferences("famfin_prefs", Context.MODE_PRIVATE)
                                        prefs.edit().clear().apply()
                                    } catch (_: Exception) { }
                                    UserSession.clear()
                                    errorMessage = "Session expired. Please log in again."
                                    isLoading = false
                                    onBackToLogin()
                                    return@launch
                                }

                                errorMessage = "Failed to save budgets. ${if (errBody.isNotBlank()) errBody else "HTTP $code"}"
                                isLoading = false
                                return@launch
                            }

                            val body = response.body()
                            if (body == null || !body.status) {
                                val serverMsg = body?.message ?: "Unknown server error"
                                errorMessage = serverMsg
                                isLoading = false
                                return@launch
                            }

                            isLoading = false
                            infoMessage = "Budgets saved successfully."
                            onFinished()

                        } catch (e: Exception) {
                            Log.e("MEMBER_CATEGORY_SAVE", "Exception saving budgets", e)
                            isLoading = false
                            errorMessage = "Network error. Please try again."
                        }
                    }
                }
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                } else {
                    Text("Save & Continue", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(onClick = onBackToLogin) {
                Text("Back to Login", color = Color(0xFF004e7a))
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
