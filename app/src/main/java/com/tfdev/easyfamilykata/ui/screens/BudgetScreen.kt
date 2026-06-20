package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.tfdev.easyfamilykata.AppViewModel
import com.tfdev.easyfamilykata.utils.formatAmount
import com.tfdev.easyfamilykata.network.BudgetInsights


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    appViewModel: AppViewModel,
    onNavigateBack: () -> Unit,
    scrollToCategories: Boolean = false
) {
    // 🔹 Global state from ViewModel
    val monthlyBudget by appViewModel.monthlyBudget
    val totalExpenses = appViewModel.getTotalExpenses()
    val remainingBudget = monthlyBudget - totalExpenses

    // 🔹 Fetch the data from ViewModel (after API call)
    val budgetInsights = appViewModel.budgetInsights.value
    val isLoadingBudgetInsights = appViewModel.isLoadingBudgetInsights.value
    val budgetInsightsError = appViewModel.budgetInsightsError.value

    // 🔹 Local dialog state
    var showMonthlyBudgetDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<String?>(null) }

    // 🔹 Scroll state and position tracking
    val scrollState = rememberScrollState()
    var categoriesPosition by remember { mutableStateOf(0) }

    // 🔹 Top app bar scroll behavior and consistent primary color
    val primaryBlue = Color(0xFF004e7a)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    // 🔹 Fetching budget insights on screen load
    LaunchedEffect(Unit) {
        // Make the API call on screen load
        val token = com.tfdev.easyfamilykata.ui.screens.UserSession.token
        if (!token.isNullOrBlank()) {
            val authToken = "Bearer $token"
            appViewModel.fetchBudgetInsights(authToken)
        }
    }

    // 🔹 Auto-scroll to categories section when requested
    LaunchedEffect(scrollToCategories, categoriesPosition) {
        if (scrollToCategories && categoriesPosition > 0) {
            scrollState.animateScrollTo(categoriesPosition)
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Budget Overview",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White
                        )

                    }
                },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack() }) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = primaryBlue
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->

        // 💬 Edit Monthly Budget Dialog
        if (showMonthlyBudgetDialog) {
            EditMonthlyBudgetDialog(
                currentBudget = monthlyBudget,
                onDismiss = { showMonthlyBudgetDialog = false },
                onSave = { newBudget ->
                    appViewModel.updateMonthlyBudget(newBudget)
                    showMonthlyBudgetDialog = false
                }
            )
        }

        // 💬 Edit Single Category Budget Dialog
        val categoryToEdit = editingCategory
        if (categoryToEdit != null) {
            val currentCategoryBudget = appViewModel.categoryBudgets[categoryToEdit]?.value ?: 0.0
            EditCategoryBudgetDialog(
                category = categoryToEdit,
                currentBudget = currentCategoryBudget,
                onDismiss = { editingCategory = null },
                onSave = { newAmount ->
                    appViewModel.updateCategoryBudget(categoryToEdit, newAmount)
                    editingCategory = null
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFF8F9FA))
                .verticalScroll(scrollState)
        ) {

            Spacer(modifier = Modifier.height(20.dp))

            // 🔮 Predictive Budget Section (now uses API data)
            PredictiveBudgetSection(budgetInsights = budgetInsights)

            Spacer(modifier = Modifier.height(24.dp))

            // 📊 Monthly Budget Card (LIVE VALUES + FLOATING EDIT ICON)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Monthly Budget",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1F2937)
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Use the predicted total budget from the API response
                        if (budgetInsights != null) {
                            Text(
                                text = "₨${formatAmount(monthlyBudget)}",
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF004e7a)
                            )
                        } else {
                            Text(
                                text = "₨${formatAmount(monthlyBudget)}",
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF004e7a)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "₨${formatAmount(totalExpenses)} spent • ₨${formatAmount(remainingBudget)} remaining",
                            fontSize = 14.sp,
                            color = Color(0xFF6B7280)
                        )
                    }

                    // ✏️ Floating Edit Icon – Top Right
                    IconButton(
                        onClick = { showMonthlyBudgetDialog = true },
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Monthly Budget",
                            tint = Color(0xFF004e7a)
                        )
                    }
                }
            }

            // ---------------------------------------------------------
            // 📂 BUDGET CATEGORIES – DYNAMIC DATA FROM API
            // ---------------------------------------------------------
            Text(
                text = "Budget Categories",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F2937),
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .onGloballyPositioned { coordinates ->
                        categoriesPosition = coordinates.positionInParent().y.toInt()
                    }
            )




            Spacer(modifier = Modifier.height(16.dp))

            // Check if budget insights are loaded and display categories
            when {
                isLoadingBudgetInsights -> {
                    // Show loading state
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFF004e7a),
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                budgetInsightsError != null -> {
                    // Show error state
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "⚠️ Error loading categories",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFC62828)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = budgetInsightsError,
                                fontSize = 14.sp,
                                color = Color(0xFF6B7280)
                            )
                        }
                    }
                }
                budgetInsights?.categories != null && budgetInsights.categories.isNotEmpty() -> {
                    budgetInsights.categories.forEach { category ->
                        // Use budget and spent from API response, fallback to ViewModel if needed
                        val budget = category.budget.toDouble()
                        val spent = category.spent.toDouble()
                        
                        // Update ViewModel category budget if it exists
                        appViewModel.categoryBudgets[category.name]?.value = budget

                        // progress ratio (0.0 → 1.0+)
                        val rawProgress = if (budget > 0.0) (spent / budget).toFloat() else 0f
                        val clampedProgress = rawProgress.coerceIn(0f, 1.2f)

                        BudgetCategoryItem(
                            category = category.name,
                            budget = budget,
                            spent = spent,
                            progress = clampedProgress,
                            color = getBudgetCategoryColor(category.name),
                            onClick = { editingCategory = category.name }
                        )
                    }
                }
                else -> {
                    // Fallback: Show empty state
                    Text(
                        text = "No categories available",
                        fontSize = 14.sp,
                        color = Color(0xFF6B7280),
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(100.dp))
        }
    }
}


// -------------------------------------------------------------
// 🔮 Predictive Budget MAIN Section (NOW USES API DATA)
// -------------------------------------------------------------
@Composable
fun PredictiveBudgetSection(budgetInsights: BudgetInsights?) {
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {

        Text(
            text = "🔮 Predictive Budget",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1F2937)
        )
        Text(
            text = "AI-powered forecast for next month",
            fontSize = 14.sp,
            color = Color(0xFF6B7280)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // 🔷 Total prediction card - uses API data
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Next Month Total Budget",
                    fontSize = 16.sp,
                    color = Color(0xFF1F2937)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (budgetInsights != null) {
                        "Predicted: ₨${formatAmount(budgetInsights.predicted_total_budget.toDouble())}"
                    } else {
                        "Predicted: ₨${formatAmount(0.0)}"
                    },
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF004e7a)
                )
                Text(
                    text = "📈 Based on your current spending trends",
                    fontSize = 13.sp,
                    color = Color(0xFF6B7280)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "💡 Predictions are based on your recent spending patterns.",
            fontSize = 12.sp,
            color = Color(0xFF6B7280),
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

// -------------------------------------------------------------
// 🔹 Individual Predictive Category Card (Now supports API data)
// -------------------------------------------------------------
@Composable
fun PredictiveCategoryCard(
    icon: String,
    category: String,
    current: String,
    predicted: String,
    changeType: String,
    changeColor: Color,
    modifier: Modifier = Modifier,
    percentageChange: Int? = null
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = icon, fontSize = 22.sp)
                Text(
                    text = if (percentageChange != null) {
                        if (percentageChange < 0) "↓ ${kotlin.math.abs(percentageChange)}%" 
                        else "↑ $percentageChange%"
                    } else {
                        if (changeType == "Optimize") "↓ 74%" else "↑ 76%"
                    },
                    color = changeColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }

            Column {
                Text(
                    text = category,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1F2937)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Current: $current",
                    fontSize = 13.sp,
                    color = Color(0xFF6B7280)
                )
                Text(
                    text = "Predicted: $predicted",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (changeType == "Optimize") Color(0xFF10B981) else Color(0xFFE11D48)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(
                        if (changeType == "Optimize") Color(0xFFD1FAE5)
                        else Color(0xFFFFF7ED),
                        RoundedCornerShape(8.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = changeType,
                    fontSize = 13.sp,
                    color = if (changeType == "Optimize") Color(0xFF047857) else Color(0xFFB45309),
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

// -------------------------------------------------------------
// 🔹 Budget Category Item (NOW REAL DATA + CLICKABLE)
// -------------------------------------------------------------
@Composable
fun BudgetCategoryItem(
    category: String,
    budget: Double,
    spent: Double,
    progress: Float,
    color: Color,
    onClick: () -> Unit
) {
    // Show % which can be above 100 if over budget
    val percent = if (budget > 0.0) (spent / budget * 100.0) else 0.0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 12.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = category,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1F2937)
                )
                Text(
                    text = "${percent.toInt()}%",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (percent > 100.0) Color(0xFFEF4444) else Color(0xFF10B981)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Budget: ₨${formatAmount(budget)}",
                    fontSize = 14.sp,
                    color = Color(0xFF6B7280)
                )
                Text(
                    text = "Spent: ₨${formatAmount(spent)}",
                    fontSize = 14.sp,
                    color = Color(0xFF6B7280)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Progress bar – clamped visually to 100%
            val visualProgress = progress.coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(Color(0xFFE5E7EB), RoundedCornerShape(4.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(visualProgress)
                        .background(
                            if (percent > 100.0) Color(0xFFEF4444) else color,
                            RoundedCornerShape(4.dp)
                        )
                )
            }
        }
    }
}

@Composable
fun EditMonthlyBudgetDialog(
    currentBudget: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var budgetText by remember { mutableStateOf(currentBudget.toInt().toString()) }
    var errorMessage by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Edit Monthly Budget",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1F2937)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Set your monthly budget limit.",
                    fontSize = 14.sp,
                    color = Color(0xFF6B7280)
                )

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = budgetText,
                    onValueChange = {
                        budgetText = it
                        errorMessage = ""
                    },
                    label = { Text("Monthly Budget (PKR)") },
                    prefix = { Text("₨ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    isError = errorMessage.isNotEmpty(),
                    supportingText = if (errorMessage.isNotEmpty()) {
                        { Text(errorMessage, color = Color(0xFFEF4444)) }
                    } else null,
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            val newBudget = budgetText.toDoubleOrNull()
                            if (newBudget != null && newBudget >= 0) {
                                onSave(newBudget)
                            } else {
                                errorMessage = "Please enter a valid amount"
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF004e7a)
                        )
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// 🔹 Edit Single Category Budget Dialog
// -------------------------------------------------------------
@Composable
fun EditCategoryBudgetDialog(
    category: String,
    currentBudget: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var budgetText by remember { mutableStateOf(currentBudget.toInt().toString()) }
    var errorMessage by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Edit $category Budget",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1F2937)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Set budget for $category.",
                    fontSize = 14.sp,
                    color = Color(0xFF6B7280)
                )

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = budgetText,
                    onValueChange = {
                        budgetText = it
                        errorMessage = ""
                    },
                    label = { Text("Budget (PKR)") },
                    prefix = { Text("₨ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    isError = errorMessage.isNotEmpty(),
                    supportingText = if (errorMessage.isNotEmpty()) {
                        { Text(errorMessage, color = Color(0xFFEF4444)) }
                    } else null,
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            val newBudget = budgetText.toDoubleOrNull()
                            if (newBudget != null && newBudget >= 0) {
                                onSave(newBudget)
                            } else {
                                errorMessage = "Please enter a valid amount"
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF004e7a)
                        )
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }

}


private fun getBudgetCategoryColor(category: String): Color {
    return when (category) {
        "Bills" -> Color(0xFFF59E0B)         // Orange
        "Education" -> Color(0xFF3B82F6)     // Blue
        "Entertainment" -> Color(0xFF8B5CF6) // Purple
        "Food" -> Color(0xFF10B981)          // Green
        "Health" -> Color(0xFFEF4444)        // Red
        "Other" -> Color(0xFF6B7280)         // Grey
        "Shopping" -> Color(0xFFEC4899)      // Pink
        "Transport" -> Color(0xFF14B8A6)     // Teal
        "Travel" -> Color(0xFF6366F1)        // Indigo
        else -> Color(0xFF6B7280)
    }
}
