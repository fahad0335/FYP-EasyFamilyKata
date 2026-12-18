package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.network.CategoryBudget
import com.tfdev.easyfamilykata.network.CategoryBudgetRequest
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tfdev.easyfamilykata.AppViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetCategoryBudgetScreen(
    onFinished: () -> Unit, // This will be used to navigate to the Dashboard
    onBackToLogin: () -> Unit, // In case the user wants to go back to login
    onBack: () -> Unit = onBackToLogin,
    appViewModel: AppViewModel = viewModel()
) {
    fun initialBudget(name: String) = appViewModel.categoryBudgetsFromApi.value
        .firstOrNull { it.name.equals(name, ignoreCase = true) }?.budget?.toString() ?: "0"
    var groceriesBudget by remember { mutableStateOf(initialBudget("Groceries")) }
    var foodBudget by remember { mutableStateOf(initialBudget("Food")) }
    var transportBudget by remember { mutableStateOf(initialBudget("Transport")) }
    var healthBudget by remember { mutableStateOf(initialBudget("Health")) }
    var giftsBudget by remember { mutableStateOf(initialBudget("Gifts")) }
    var rentBudget by remember { mutableStateOf(initialBudget("Rent")) }
    var utilitiesBudget by remember { mutableStateOf(initialBudget("Utilities")) }
    var entertainmentBudget by remember { mutableStateOf(initialBudget("Entertainment")) }
    var educationBudget by remember { mutableStateOf(initialBudget("Education")) }
    var insuranceBudget by remember { mutableStateOf(initialBudget("Insurance")) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var infoMessage by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            // Top bar similar to HeadInitialSetupScreen: white background and green back arrow
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(vertical = 12.dp, horizontal = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF059669) // green
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = "Set Category Budgets",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF004e7a)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .padding(innerPadding)
        ) {
            // Wrap the entire Column in a Scrollable Column
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Spacer(modifier = Modifier.height(40.dp))

                Text(
                    text = "Set Family Category Budgets",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF004e7a),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Category Budget Inputs
                CategoryBudgetInput(
                    categoryName = "Groceries",
                    budget = groceriesBudget,
                    onValueChange = { groceriesBudget = it }
                )

                CategoryBudgetInput(
                    categoryName = "Food",
                    budget = foodBudget,
                    onValueChange = { foodBudget = it }
                )

                CategoryBudgetInput(
                    categoryName = "Transport",
                    budget = transportBudget,
                    onValueChange = { transportBudget = it }
                )

                CategoryBudgetInput(
                    categoryName = "Health",
                    budget = healthBudget,
                    onValueChange = { healthBudget = it }
                )

                CategoryBudgetInput(
                    categoryName = "Gifts",
                    budget = giftsBudget,
                    onValueChange = { giftsBudget = it }
                )

                CategoryBudgetInput(
                    categoryName = "Rent",
                    budget = rentBudget,
                    onValueChange = { rentBudget = it }
                )

                CategoryBudgetInput(
                    categoryName = "Utilities",
                    budget = utilitiesBudget,
                    onValueChange = { utilitiesBudget = it }
                )

                CategoryBudgetInput(
                    categoryName = "Entertainment",
                    budget = entertainmentBudget,
                    onValueChange = { entertainmentBudget = it }
                )

                CategoryBudgetInput(
                    categoryName = "Education",
                    budget = educationBudget,
                    onValueChange = { educationBudget = it }
                )

                CategoryBudgetInput(
                    categoryName = "Insurance",
                    budget = insuranceBudget,
                    onValueChange = { insuranceBudget = it }
                )

                // Error and Info messages
                if (infoMessage.isNotEmpty()) {
                    Text(
                        text = infoMessage,
                        color = Color(0xFF059669),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (errorMessage.isNotEmpty()) {
                    Text(
                        text = errorMessage,
                        color = Color.Red,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Save button to submit the budget data
                Button(
                    onClick = {
                        // Validate input before sending
                        val groceriesBudgetValue = groceriesBudget.toIntOrNull()?.takeIf { it >= 0 }?.toDouble()
                        val foodBudgetValue = foodBudget.toIntOrNull()?.takeIf { it >= 0 }?.toDouble()
                        val transportBudgetValue = transportBudget.toIntOrNull()?.takeIf { it >= 0 }?.toDouble()
                        val healthBudgetValue = healthBudget.toIntOrNull()?.takeIf { it >= 0 }?.toDouble()
                        val giftsBudgetValue = giftsBudget.toIntOrNull()?.takeIf { it >= 0 }?.toDouble()
                        val rentBudgetValue = rentBudget.toIntOrNull()?.takeIf { it >= 0 }?.toDouble()
                        val utilitiesBudgetValue = utilitiesBudget.toIntOrNull()?.takeIf { it >= 0 }?.toDouble()
                        val entertainmentBudgetValue = entertainmentBudget.toIntOrNull()?.takeIf { it >= 0 }?.toDouble()
                        val educationBudgetValue = educationBudget.toIntOrNull()?.takeIf { it >= 0 }?.toDouble()
                        val insuranceBudgetValue = insuranceBudget.toIntOrNull()?.takeIf { it >= 0 }?.toDouble()

                        when {
                            groceriesBudgetValue == null || foodBudgetValue == null || transportBudgetValue == null ||
                                    healthBudgetValue == null || giftsBudgetValue == null || rentBudgetValue == null ||
                                    utilitiesBudgetValue == null || entertainmentBudgetValue == null || educationBudgetValue == null || insuranceBudgetValue == null -> {
                                errorMessage = "Enter a non-negative whole rupee amount for every category."
                            }
                            else -> {
                                errorMessage = ""
                                infoMessage = ""
                                isLoading = true

                                val token = UserSession.token
                                if (token.isNullOrBlank()) {
                                    errorMessage = "Session expired. Please log in again."
                                    isLoading = false
                                    onBackToLogin()
                                    return@Button
                                }

                                coroutineScope.launch {
                                    try {
                                        // Create a list of CategoryBudget objects with the correct structure
                                        val categories = listOf(
                                            CategoryBudget("Groceries", groceriesBudgetValue),
                                            CategoryBudget("Food", foodBudgetValue),
                                            CategoryBudget("Transport", transportBudgetValue),
                                            CategoryBudget("Health", healthBudgetValue),
                                            CategoryBudget("Gifts", giftsBudgetValue),
                                            CategoryBudget("Rent", rentBudgetValue),
                                            CategoryBudget("Utilities", utilitiesBudgetValue),
                                            CategoryBudget("Entertainment", entertainmentBudgetValue),
                                            CategoryBudget("Education", educationBudgetValue),
                                            CategoryBudget("Insurance", insuranceBudgetValue)
                                        )

                                        // Determine month/year from shared AppViewModel (set on family setup) or fallback to current date
                                        val monthToUse = appViewModel.currentMonth.value ?: (java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1)
                                        val yearToUse = appViewModel.currentYear.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

                                        // Create the request body for the API call (include month/year)
                                        val categoryBudgetRequest = CategoryBudgetRequest(budgets = categories, month = monthToUse, year = yearToUse)

                                        // Make the API call to update category budgets
                                        val response = ApiClient.authApi.setCategoryBudgets(
                                            authHeader = "Bearer $token",
                                            request = categoryBudgetRequest
                                        )

                                        if (!response.isSuccessful) {
                                            val code = response.code()
                                            val errBody = response.message()

                                            if (code == 401) {
                                                errorMessage = "Session expired. Please log in again."
                                                isLoading = false
                                                onBackToLogin()
                                                return@launch
                                            }

                                            // Other HTTP errors: show server message if available
                                            errorMessage = if (errBody.isNotBlank()) errBody else "Failed to save category budgets. HTTP $code"
                                            isLoading = false
                                            return@launch
                                        }

                                        val body = response.body()
                                        if (body == null || !body.status) {
                                            // Server returned a structured failure
                                            val serverMsg = body?.message ?: "Failed to save category budgets."
                                            errorMessage = serverMsg
                                            isLoading = false
                                            return@launch
                                        }

                                        // Successfully saved category budgets
                                        isLoading = false
                                        infoMessage = "Category budgets saved successfully."
                                        onFinished() // Notify caller

                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                        errorMessage = "Could not save on this phone. Please try again."
                                        isLoading = false
                                    }
                                }

                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    enabled = !isLoading
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text("Save & Continue", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

            }
        }
    }
}

@Composable
fun CategoryBudgetInput(
    categoryName: String,
    budget: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = budget,
        onValueChange = onValueChange,
        label = { Text("$categoryName Budget (₨)") },
        placeholder = { Text("e.g. 5000") },
        modifier = Modifier
            .fillMaxWidth()
            .height(65.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true
    )

    Spacer(modifier = Modifier.height(16.dp))
}
