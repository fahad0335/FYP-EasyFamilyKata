@file:Suppress("DEPRECATION")

package com.tfdev.easyfamilykata.ui.screens

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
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
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.network.FamilySetupRequest
import com.tfdev.easyfamilykata.network.MonthlySetupRequest
import kotlinx.coroutines.launch
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.navigation.NavController
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import com.google.gson.Gson
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tfdev.easyfamilykata.AppViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeadInitialSetupScreen(
    onFinished: (Int, Int, Int, String) -> Unit,
    showFamilyInputs: Boolean = true,
    navController: NavController? = null,
    navReturnRoute: String = "dashboard"
) {
    var totalIncomeText by remember { mutableStateOf("") }
    var totalBalanceText by remember { mutableStateOf("") }
    var totalMembersText by remember { mutableStateOf("") }

    var monthlyBudgetText by remember { mutableStateOf("") }
    var yearText by remember { mutableStateOf("") }
    var monthText by remember { mutableStateOf("") }

    var membersRaw by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var infoMessage by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()
    val appViewModel: AppViewModel = viewModel()
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(vertical = 12.dp, horizontal = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        navController?.let { nav ->
                            try {
                                nav.navigate(navReturnRoute) {
                                    popUpTo(nav.graph.startDestinationId) { inclusive = false }
                                }
                            } catch (_: Exception) {
                                try { nav.popBackStack() } catch (_: Exception) { }
                            }
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF059669)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = "Family Setup",
                        color = Color(0xFF004e7a),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.White)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                val isMonthlyOnly = !showFamilyInputs

                Text(
                    text = if (isMonthlyOnly) "Update monthly budget and income for the selected month." else "Tell FamFin a bit about your family so we can personalise your dashboard.",
                    fontSize = 13.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(28.dp))

                // MONTHLY-ONLY: show Opening Balance, Monthly Income, Monthly Budget, Year, Month
                if (isMonthlyOnly) {
                    // Opening Balance
                    OutlinedTextField(
                        value = totalBalanceText,
                        onValueChange = { input -> totalBalanceText = input.filter { it.isDigit() } },
                        label = { Text("Opening Balance (₨)") },
                        placeholder = { Text("e.g. 100000") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(65.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Monthly income
                    OutlinedTextField(
                        value = totalIncomeText,
                        onValueChange = { input -> totalIncomeText = input.filter { it.isDigit() } },
                        label = { Text("Monthly Income (₨)") },
                        placeholder = { Text("e.g. 500000") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(65.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Monthly budget
                    OutlinedTextField(
                        value = monthlyBudgetText,
                        onValueChange = { input -> monthlyBudgetText = input.filter { it.isDigit() } },
                        label = { Text("Monthly Budget (₨)") },
                        placeholder = { Text("e.g. 40000") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(65.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Year
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { input -> yearText = input.filter { it.isDigit() } },
                        label = { Text("Year") },
                        placeholder = { Text("e.g. 2025") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(65.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Month
                    OutlinedTextField(
                        value = monthText,
                        onValueChange = { input -> monthText = input.filter { it.isDigit() } },
                        label = { Text("Month (1–12)") },
                        placeholder = { Text("e.g. 12") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(65.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                } else {
                    // Full family setup (preserve fields but reorder to: Starting Balance, Monthly Income, Monthly Budget, Year, Month, Members)

                    // Starting / Current total balance (Starting Balance first as requested)
                    OutlinedTextField(
                        value = totalBalanceText,
                        onValueChange = { input -> totalBalanceText = input.filter { it.isDigit() } },
                        label = { Text("Starting Balance (₨)") },
                        placeholder = { Text("e.g. 100000") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(65.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Monthly income
                    OutlinedTextField(
                        value = totalIncomeText,
                        onValueChange = { input -> totalIncomeText = input.filter { it.isDigit() } },
                        label = { Text("Monthly Income (₨)") },
                        placeholder = { Text("e.g. 500000") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(65.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Monthly budget
                    OutlinedTextField(
                        value = monthlyBudgetText,
                        onValueChange = { input -> monthlyBudgetText = input.filter { it.isDigit() } },
                        label = { Text("Monthly Budget (₨)") },
                        placeholder = { Text("e.g. 40000") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(65.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Year
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { input -> yearText = input.filter { it.isDigit() } },
                        label = { Text("Year") },
                        placeholder = { Text("e.g. 2025") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(65.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Month
                    OutlinedTextField(
                        value = monthText,
                        onValueChange = { input -> monthText = input.filter { it.isDigit() } },
                        label = { Text("Month (1–12)") },
                        placeholder = { Text("e.g. 12") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(65.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                }

                if (showFamilyInputs) {
                    OutlinedTextField(
                        value = totalMembersText,
                        onValueChange = { input -> totalMembersText = input.filter { it.isDigit() } },
                        label = { Text("Number of Family Members") },
                        placeholder = { Text("e.g. 4") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(65.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (showFamilyInputs) {
                    OutlinedTextField(
                        value = membersRaw,
                        onValueChange = { membersRaw = it },
                        label = { Text("Member Names") },
                        placeholder = { Text("e.g. Ali, Sara, Ahmad") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(90.dp),
                        keyboardOptions = KeyboardOptions.Default,
                        singleLine = false,
                        maxLines = 3
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (infoMessage.isNotEmpty()) {
                    Text(
                        text = infoMessage,
                        fontSize = 13.sp,
                        color = Color(0xFF059669),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (errorMessage.isNotEmpty()) {
                    Text(
                        text = errorMessage,
                        fontSize = 13.sp,
                        color = Color.Red,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        val incomeInt = totalIncomeText.toIntOrNull() ?: -1
                        val balanceInt = totalBalanceText.toIntOrNull() ?: -1
                        val membersCount = totalMembersText.toIntOrNull() ?: -1
                        val monthlyBudgetInt = monthlyBudgetText.toIntOrNull() ?: -1
                        val yearInt = yearText.toIntOrNull() ?: -1
                        val monthInt = monthText.toIntOrNull() ?: -1

                        // Validation
                        if (isMonthlyOnly) {
                            when {
                                incomeInt < 0 -> { errorMessage = "Please enter a valid monthly income."; return@Button }
                                monthlyBudgetInt <= 0 -> { errorMessage = "Please enter a valid monthly budget."; return@Button }
                                yearInt !in 2000..2100 -> { errorMessage = "Please enter a valid year (e.g. 2025)."; return@Button }
                                monthInt !in 1..12 -> { errorMessage = "Please enter a valid month between 1 and 12."; return@Button }
                                else -> { errorMessage = ""; infoMessage = ""; isLoading = true }
                            }
                        } else {
                            when {
                                incomeInt < 0 -> { errorMessage = "Please enter a valid total income."; return@Button }
                                balanceInt < 0 -> { errorMessage = "Please enter a valid total balance."; return@Button }
                                monthlyBudgetInt <= 0 -> { errorMessage = "Please enter a valid monthly budget."; return@Button }
                                showFamilyInputs && membersCount <= 0 -> { errorMessage = "Please enter a valid number of family members."; return@Button }
                                yearInt !in 2000..2100 -> { errorMessage = "Please enter a valid year (e.g. 2025)."; return@Button }
                                monthInt !in 1..12 -> { errorMessage = "Please enter a valid month between 1 and 12."; return@Button }
                                showFamilyInputs && membersRaw.isBlank() -> { errorMessage = "Please enter at least one member name."; return@Button }
                                else -> { errorMessage = ""; infoMessage = ""; isLoading = true }
                            }
                        }

                        coroutineScope.launch {
                            try {
                                val token = UserSession.token
                                if (token.isNullOrBlank()) {
                                    errorMessage = "Session expired or invalid. Please log in again."
                                    isLoading = false
                                    snackbarHostState.showSnackbar(errorMessage)
                                    return@launch
                                }

                                if (showFamilyInputs) {
                                    val membersList = membersRaw
                                        .split(",")
                                        .map { it.trim() }
                                        .filter { it.isNotEmpty() }

                                    val requestObj = FamilySetupRequest(
                                        starting_balance = balanceInt.coerceAtLeast(0),
                                        monthly_income = incomeInt.coerceAtLeast(0),
                                        monthly_budget = monthlyBudgetInt.coerceAtLeast(0),
                                        year = yearInt,
                                        month = monthInt,
                                        members = membersList
                                    )

                                    val requestJson = Gson().toJson(requestObj)
                                    Log.d("FAM_SETUP", "Request JSON -> $requestJson")

                                    val response = ApiClient.authApi.familySetup(authHeader = "Bearer $token", request = requestObj)

                                    if (!response.isSuccessful) {
                                        val code = response.code()
                                        val errBody = try { response.errorBody()?.string() ?: "" } catch (_: Exception) { "" }
                                        Log.e("FAM_SETUP", "familySetup failed HTTP $code body=$errBody")
                                        val msg = "Failed to save family info. HTTP $code. ${if (errBody.isNotBlank()) errBody else ""}"
                                        errorMessage = msg
                                        isLoading = false
                                        snackbarHostState.showSnackbar(msg)
                                        return@launch
                                    }

                                    val body = response.body()
                                    if (body == null || !body.status) {
                                        val serverMsg = body?.message ?: "Unknown server error"
                                        val msg = "Failed to save family info: $serverMsg"
                                        errorMessage = msg
                                        isLoading = false
                                        snackbarHostState.showSnackbar(msg)
                                        return@launch
                                    }

                                    isLoading = false

                                    // Save month/year centrally so other screens reuse it
                                    try {
                                        appViewModel.setMonthYear(monthInt, yearInt)
                                    } catch (_: Exception) { }

                                    onFinished(
                                        incomeInt,
                                        balanceInt,
                                        membersList.size,
                                        membersList.joinToString(", ")
                                    )

                                    navController?.let { nav ->
                                        try {
                                            nav.navigate(navReturnRoute) {
                                                popUpTo(nav.graph.startDestinationId) { inclusive = false }
                                            }
                                        } catch (_: Exception) { }
                                    }

                                    snackbarHostState.showSnackbar("Family info saved")

                                } else {
                                    // MONTHLY SETUP flow for existing families
                                    val openingBalanceToSend = if (balanceInt >= 0) balanceInt else 0
                                    val monthlyReq = MonthlySetupRequest(
                                        year = yearInt,
                                        month = monthInt,
                                        opening_balance = openingBalanceToSend.coerceAtLeast(0),
                                        monthly_income = incomeInt.coerceAtLeast(0),
                                        monthly_budget = monthlyBudgetInt.coerceAtLeast(0)
                                    )

                                    val reqJson = Gson().toJson(monthlyReq)
                                    Log.d("FAM_SETUP", "Monthly Request -> $reqJson")

                                    val response = ApiClient.authApi.monthlySetup(authHeader = "Bearer $token", request = monthlyReq)

                                    if (!response.isSuccessful) {
                                        val code = response.code()
                                        val errBody = try { response.errorBody()?.string() ?: "" } catch (_: Exception) { "" }
                                        Log.e("FAM_SETUP", "monthlySetup failed HTTP $code body=$errBody")
                                        val msg = "Failed to save monthly setup. HTTP $code. ${if (errBody.isNotBlank()) errBody else ""}"
                                        errorMessage = msg
                                        isLoading = false
                                        snackbarHostState.showSnackbar(msg)
                                        return@launch
                                    }

                                    val body2 = response.body()
                                    if (body2 == null || !body2.status) {
                                        val serverMsg = body2?.message ?: "Unknown server error"
                                        val msg = "Failed to save monthly setup: $serverMsg"
                                        errorMessage = msg
                                        isLoading = false
                                        snackbarHostState.showSnackbar(msg)
                                        return@launch
                                    }

                                    isLoading = false

                                    // For monthly-only flow save month/year centrally as well
                                    try {
                                        appViewModel.setMonthYear(monthInt, yearInt)
                                    } catch (_: Exception) { }

                                    onFinished(
                                        incomeInt,
                                        openingBalanceToSend,
                                        -1,
                                        ""
                                    )

                                    navController?.let { nav ->
                                        try {
                                            nav.navigate(navReturnRoute) {
                                                popUpTo(nav.graph.startDestinationId) { inclusive = false }
                                            }
                                        } catch (_: Exception) { }
                                    }

                                    snackbarHostState.showSnackbar("Monthly setup saved")
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                                errorMessage = "Network error. Please try again."
                                isLoading = false
                                snackbarHostState.showSnackbar(errorMessage)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5eb090)),
                    enabled = !isLoading
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = "Save & Continue",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
