package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
// ...unused imports removed...
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tfdev.easyfamilykata.AppViewModel
import com.tfdev.easyfamilykata.Expense
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.network.AddExpenseRequest
import com.tfdev.easyfamilykata.utils.formatAmount
import com.tfdev.easyfamilykata.network.ExpenseCategoryDto
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import androidx.core.content.edit

// ==================== DATA MODELS ====================

data class CategorySummary(
    val name: String,
    val totalAmount: Double,
    val percentage: Float,
    val color: Color
)

// ==================== MAIN DASHBOARD SCREEN ====================

@Composable
fun DashboardScreen(
    appViewModel: AppViewModel,
    onNavigateToBudget: (Boolean) -> Unit = {},
    onNavigateToInsights: () -> Unit = {},
    onNavigateToFamily: () -> Unit = {},
    onNavigateToAIAssistant: () -> Unit = {},
    onNavigateToAccount: () -> Unit = {},
    onNavigateToMemberDetails: (String) -> Unit = {},   // ✅ ADD THIS
    // NEW menu callbacks
    onOpenMonthlySetup: () -> Unit = {},
    onOpenMenu: () -> Unit = {} // NEW: open separate menu screen
) {
    // Responsive scaling: compute scale based on screen width so small phones shrink paddings/fonts
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp
    // baseWidth chosen as typical reference (360dp) — scale relative to it
    val scale = (screenWidthDp / 360f).coerceIn(0.75f, 1.0f)

    // Keep only the scaled values we actually use in this file
    val fabPadding = (16.dp * scale)
    val fabBottomPadding = (80.dp * scale)


    // 🔹 Local state to hold values fetched from backend (optional override)
   // var backendTotalExpenses by remember { mutableStateOf<Double?>(null) }
    // var backendRemainingBudget by remember { mutableStateOf<Double?>(null) }

    // 🔹 Read state from ViewModel
    val totalBalance by appViewModel.totalBalance
    val totalIncome by appViewModel.totalIncome
    val allExpenses = appViewModel.expenses

// ✅ Head dashboard should show only "general" expenses (memberId == null)
    // Do not use remember(allExpenses) because the MutableStateList keeps the same instance
    // when items are added/removed; using remember prevents recomputation and UI won't update.
    val headExpenses = allExpenses.filter { it.memberId == null }

    val monthlyBudget by appViewModel.monthlyBudget


    // 🔹 Use backend values if available, otherwise fallback to local calculations
//    val totalExpenses = backendTotalExpenses ?: appViewModel.getTotalExpenses()
//    val remainingBalance = backendRemainingBudget ?: appViewModel.getRemainingBalance()
//    val remainingPercentage =
//        if (totalBalance > 0) (remainingBalance / totalBalance * 100.0) else 0.0

    // Always calculate from local expenses so UI updates instantly
    val totalExpenses = headExpenses.sumOf { it.amount }

    val budgetBase = monthlyBudget
    val remainingBudget = budgetBase - totalExpenses

    val remainingPercentage =
        if (budgetBase > 0.0) (remainingBudget / budgetBase * 100.0) else 0.0



    // 🔹 Category summaries (used for donut + list)
    val categorySummaries = calculateCategorySummaries(headExpenses, totalExpenses)

    // 🔹 Member allowances data from AppViewModel (keeps in sync with Family + MemberDetails)
    val membersMap by appViewModel.members.collectAsState()
    val members = membersMap.values.toList()

    // aggregated member totals are computed inline where needed to avoid stale/unused vars

    val scrollState = rememberScrollState()

    // Local UI dialog states
    var showBalanceDialog by remember { mutableStateOf(false) }
    var showIncomeDialog by remember { mutableStateOf(false) }
    var showExpenseDialog by remember { mutableStateOf(false) }

    // NEW: When true, indicates backend has no family setup yet → prompt user to run setup
    var showSetupPrompt by remember { mutableStateOf(false) }

    // 🔹 Loading flag for the family summary network call — used to avoid showing transient errors
    var isSummaryLoading by remember { mutableStateOf(true) }

    // 🔹 Optional: error text for summary fetch (show only when loading finished)
    var summaryError by remember { mutableStateOf<String?>(null) }

    // under summaryError
    // Read categories reactively from ViewModel so dialog always sees the latest list
    val categoriesFromBackendState = appViewModel.categoryBudgetsFromApi.value

    // ==================== CALL BACKEND: /family/summary ====================

    // Use ViewModel-provided fetch to avoid performing network work directly inside the composable
    LaunchedEffect(UserSession.token, UserSession.role) {
        val token = UserSession.token
        val role = UserSession.role
        if (token.isNullOrBlank() || role != "head") return@LaunchedEffect

        // Delegate to ViewModel which will fetch summary, categories, and expenses in background
        appViewModel.fetchFamilySummary("Bearer $token")
    }

    // Mirror ViewModel loading/error state into local vars for UI decisions
    val isSummaryLoadingVm = appViewModel.isLoadingFamilySummary.value
    val familyErrorVm = appViewModel.familySummaryError.value

    // categoriesFromBackendState is used directly when opening dialogs

    // Decide whether to show setup prompt: rely on backend flag from ViewModel
    showSetupPrompt = !isSummaryLoadingVm && appViewModel.needsMonthlySetup.value
    // Only surface a network error after loading completes and when there is an explicit error
    summaryError = if (!isSummaryLoadingVm) familyErrorVm else null


    // ==================== DIALOGS ====================

    if (showBalanceDialog) {
        BalanceDialog(
            currentBalance = totalBalance,
            onDismiss = { showBalanceDialog = false },
            onSave = { newBalance ->
                appViewModel.updateTotalBalance(newBalance)
                showBalanceDialog = false
            }
        )
    }

    if (showIncomeDialog) {
        IncomeDialog(
            currentIncome = totalIncome,
            onDismiss = { showIncomeDialog = false },
            onSave = { newIncome ->
                appViewModel.updateIncome(newIncome)
                showIncomeDialog = false
            }
        )
    }

    if (showExpenseDialog) {
        AddExpenseDialog(
            appViewModel = appViewModel,
            categoriesFromBackend = categoriesFromBackendState,
            onDismiss = { showExpenseDialog = false },
            onAddExpense = { expense ->
                appViewModel.addExpense(expense)
                showExpenseDialog = false
            }
        )
    }


    // ==================== MAIN UI ====================

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8F9FA))
                .verticalScroll(scrollState)
        ) {
            // Header
            DashboardHeader(
                onNavigateToAccount = onNavigateToAccount,
                onOpenMenu = onOpenMenu
            )

            // If the backend indicates family is not setup yet, show a friendly prompt
            if (showSetupPrompt) {
                SetupPromptCard(onOpenMonthlySetup = onOpenMonthlySetup)
                Spacer(modifier = Modifier.height(24.dp))

                // Optional: still show quick actions to navigate/help
                QuickActionsRow(
                    onNavigateToAIAssistant = onNavigateToAIAssistant,
                    onNavigateToBudget = { onNavigateToBudget(false) },
                    onNavigateToInsights = onNavigateToInsights,
                    onNavigateToFamily = onNavigateToFamily
                )

                Spacer(modifier = Modifier.height(100.dp))

            } else {

                // Optional: show summary load error under header, but only after loading completes
                if (!isSummaryLoading) {
                    summaryError?.let { err ->
                        Text(
                            text = err,
                            color = Color.Red,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // Balance Card (Editable)
                EditableBalanceCard(
                    totalBalance = totalBalance,
                    totalIncome = totalIncome,
                    totalExpenses = totalExpenses,
                    onEditBalance = { showBalanceDialog = true },
                    onEditIncome = { showIncomeDialog = true },
                    onExpensesClick = { onNavigateToBudget  (true) }   // ✅ CONNECTED
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Remaining Budget Card
                RemainingBudgetCard(
                    remaining = remainingBudget,
                    percentage = remainingPercentage
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Quick Actions
                QuickActionsRow(
                    onNavigateToAIAssistant = onNavigateToAIAssistant,
                    onNavigateToBudget = { onNavigateToBudget(false) },  // ✅ wrap it like this
                    onNavigateToInsights = onNavigateToInsights,
                    onNavigateToFamily = onNavigateToFamily
                )

                Spacer(modifier = Modifier.height(32.dp))

                // ✅ Compact Family Member Allowances section (horizontal scroll)
                if (members.isNotEmpty()) {
                    FamilyAllowancesHeader()

                    MemberAllowancesSummaryCard(
                        totalAllocated = members.sumOf { it.allocated },
                        totalSpent = members.sumOf { it.spent },
                        totalRemaining = members.sumOf { it.allocated } - members.sumOf { it.spent }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    MemberAllowancesList(
                        members = members,
                        onMemberClick = { memberId ->
                            onNavigateToMemberDetails(memberId)
                        }
                    )


                    Spacer(modifier = Modifier.height(28.dp))
                }

                // ✅ Donut chart + category list (still based on local expenses list for now)
                if (categorySummaries.isNotEmpty()) {
                    SectionHeader(title = "Spending Overview", actionText = "")
                    DonutChartWithLegend(
                        categorySummaries = categorySummaries,
                        totalExpenses = totalExpenses
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                }

                // Smart Tips
                SectionHeader(title = "Smart Tips", actionText = "See All")
                TipCard(
                    icon = "💡",
                    title = "Track Your Spending",
                    description = "Add expenses regularly to get accurate insights and better budget management"
                )

                Spacer(modifier = Modifier.height(100.dp))
            }
        }

        // Floating Add Expense Button
        FloatingActionButton(
            onClick = { showExpenseDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(fabPadding)
                .padding(bottom = fabBottomPadding),
            containerColor = Color(0xFF004e7a),
            contentColor = Color.White
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Add Expense",
                modifier = Modifier.size(28.dp)
            )
        }
    }
}


// ==================== DASHBOARD COMPONENTS ====================

@Composable
fun DashboardHeader(
    onNavigateToAccount: () -> Unit,
    onOpenMenu: () -> Unit // open separate menu screen
) {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    val outer = 20.dp * s
    val iconSize = 44.dp * s
    val innerIconSize = 20.dp * s

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(outer),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "Welcome back!",
                fontSize = (14.sp * s),
                color = Color(0xFF6B7280)
            )
            val displayName = (UserSession.fullName ?: "your").trim()
            val firstName = displayName.substringBefore(" ")

            Text(
                text = " $firstName's Family",
                fontSize = (20.sp * s),
                fontWeight = FontWeight.Bold,
                color = Color(0xFF004e7a),
            )

        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp * s)) {
            IconButton(
                onClick = { onNavigateToAccount() },
                modifier = Modifier
                    .size(iconSize)
                    .clip(CircleShape)
                    .background(Color.White)
                    .shadow(2.dp * s, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = "Notifications",
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(innerIconSize)
                )
            }

            IconButton(
                onClick = onOpenMenu,
                modifier = Modifier
                    .size(iconSize)
                    .clip(CircleShape)
                    .background(Color.White)
                    .shadow(2.dp * s, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Menu",
                    tint = Color(0xFF004e7a),
                    modifier = Modifier.size(innerIconSize)
                )
            }
        }
    }
}

@Composable
fun EditableBalanceCard(
    totalBalance: Double,
    totalIncome: Double,
    totalExpenses: Double,
    onEditBalance: () -> Unit,
    onEditIncome: () -> Unit,
    onExpensesClick: (Boolean) -> Unit
) {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    val horizPad = 20.dp * s
    val innerPad = 24.dp * s
    val bigNumberFont = 40.sp * s

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizPad)
            .shadow(8.dp * s, RoundedCornerShape(20.dp * s)),
        shape = RoundedCornerShape(20.dp * s),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF004e7a),
                            Color(0xFF4a9bb5)
                        )
                    )
                )
                .padding(innerPad)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Balance",
                        fontSize = 14.sp * s,
                        color = Color(0xFFBFDBFE),
                        fontWeight = FontWeight.Medium
                    )
                    IconButton(
                        onClick = onEditBalance,
                        modifier = Modifier.size(32.dp * s)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Balance",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp * s)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp * s))

                Text(
                    text = "₨${formatAmount(totalBalance)}",
                    fontSize = bigNumberFont,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(12.dp * s))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Color.White.copy(alpha = 0.15f),
                            RoundedCornerShape(12.dp * s)
                        )
                        .padding(16.dp * s),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Income
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp * s),
                        modifier = Modifier.clickable { onEditIncome() }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                            contentDescription = "Income",
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(16.dp * s)
                        )
                        Column {
                            Text(
                                text = "Income",
                                fontSize = 12.sp * s,
                                color = Color(0xFFE0F2FE)
                            )
                            Text(
                                text = "₨${formatAmount(totalIncome)}",
                                fontSize = 16.sp * s,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(40.dp * s)
                            .background(Color.White.copy(alpha = 0.2f))
                    )

                    // Expenses
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp * s),
                        modifier = Modifier.clickable { onExpensesClick(true) }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                            contentDescription = "Expenses",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(16.dp * s)
                        )
                        Column {
                            Text(
                                text = "Expenses",
                                fontSize = 12.sp * s,
                                color = Color(0xFFE0F2FE)
                            )
                            Text(
                                text = "₨${formatAmount(totalExpenses)}",
                                fontSize = 16.sp * s,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RemainingBudgetCard(remaining: Double, percentage: Double) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (remaining >= 0) Color(0xFFDEF7EC) else Color(0xFFFEE2E2)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (remaining >= 0) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (remaining >= 0) Color(0xFF065F46) else Color(0xFF991B1B),
                    modifier = Modifier.size(32.dp)
                )
                Column {
                    Text(
                        text = if (remaining >= 0) "Remaining Budget" else "Over Budget!",
                        fontSize = 14.sp,
                        color = if (remaining >= 0) Color(0xFF065F46) else Color(0xFF991B1B),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "₨${formatAmount(kotlin.math.abs(remaining))}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (remaining >= 0) Color(0xFF065F46) else Color(0xFF991B1B)
                    )
                }
            }
            Text(
                text = "${String.format(java.util.Locale.US, "%.1f", kotlin.math.abs(percentage))}%",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = if (remaining >= 0) Color(0xFF065F46) else Color(0xFF991B1B)
            )
        }
    }
}

// ==================== DONUT CHART + CATEGORY LIST ====================

@Composable
fun DonutChartWithLegend(
    categorySummaries: List<CategorySummary>,
    totalExpenses: Double
) {
    if (categorySummaries.isEmpty() || totalExpenses == 0.0) return

    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    val horizPad = 20.dp * s
    val internalPad = 20.dp * s
    val donutSize = 180.dp * s
    val centerBox = 95.dp * s

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizPad),
        shape = RoundedCornerShape(16.dp * s),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(internalPad),
            horizontalArrangement = Arrangement.spacedBy(16.dp * s),
            verticalAlignment = Alignment.CenterVertically) {


            // Donut Chart (LEFT)
            Box(
                modifier = Modifier.size(donutSize),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = (28.dp * s).toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset(strokeWidth / 2, strokeWidth / 2)
                    val chartSize = Size(diameter, diameter)

                    // Background base arc
                    drawArc(
                        color = Color(0xFFE5E7EB),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = chartSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    // Colored category slices
                    var startAngle = -90f
                    categorySummaries.forEach { category ->
                        val sweep = category.percentage * 360f
                        if (sweep > 0f) {
                            drawArc(
                                color = category.color,
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = chartSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            startAngle += sweep
                        }
                    }
                }

                // Center text
                Box(
                    modifier = Modifier
                        .size(centerBox),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Total",
                            fontSize = 12.sp * s,
                            color = Color(0xFF6B7280)
                        )
                        Text(
                            text = "₨${formatAmount(totalExpenses)}",
                            fontSize = 18.sp * s,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111827)
                        )
                    }
                }
            }

            // Legend (RIGHT)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp * s)
            ) {
                categorySummaries.forEach { category ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp * s)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp * s)
                                    .clip(CircleShape)
                                    .background(category.color)
                            )
                            Text(
                                text = category.name,
                                fontSize = 14.sp * s,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF111827)
                            )
                        }

                        Text(
                            text = "${String.format(java.util.Locale.US, "%.1f", category.percentage * 100)}%",
                            fontSize = 13.sp * s,
                            color = Color(0xFF4B5563)
                        )
                    }
                }
            }
        }
    }
}

// Re-add missing helper composables that the dashboard references.
@Composable
fun QuickActionsRow(
    onNavigateToAIAssistant: () -> Unit,
    onNavigateToBudget: () -> Unit,
    onNavigateToInsights: () -> Unit,
    onNavigateToFamily: () -> Unit
) {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp * s),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        QuickActionButton(
            icon = "🤖",
            label = "AI Assistant",
            backgroundColor = Color(0xFF3B82F6),
            onClick = onNavigateToAIAssistant
        )
        QuickActionButton(
            icon = "🎯",
            label = "Budget",
            backgroundColor = Color(0xFF10B981),
            onClick = onNavigateToBudget
        )
        QuickActionButton(
            icon = "💡",
            label = "Insights",
            backgroundColor = Color(0xFF8B5CF6),
            onClick = onNavigateToInsights
        )
        QuickActionButton(
            icon = "👨‍👩‍👧‍👦",
            label = "Family",
            backgroundColor = Color(0xFFF59E0B),
            onClick = onNavigateToFamily
        )
    }
}

@Composable
fun SectionHeader(title: String, actionText: String) {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    val horiz = 20.dp * s
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horiz),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 20.sp * s,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1F2937)
        )
        if (actionText.isNotEmpty()) {
            TextButton(onClick = {}) {
                Text(
                    text = actionText,
                    fontSize = 14.sp * s,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF4a9bb5)
                )
            }
        }
    }
    Spacer(modifier = Modifier.height(16.dp * s))
}

@Composable
fun TipCard(icon: String, title: String, description: String) {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp * s),
        shape = RoundedCornerShape(16.dp * s),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7))
    ) {
        Column(modifier = Modifier.padding(16.dp * s)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp * s)
            ) {
                Text(text = icon, fontSize = 24.sp * s)
                Box(
                    modifier = Modifier
                        .background(Color(0xFFFDE68A), RoundedCornerShape(6.dp * s))
                        .padding(horizontal = 8.dp * s, vertical = 2.dp * s)
                ) {
                    Text(
                        text = "Tip",
                        fontSize = 11.sp * s,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF92400E)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp * s))

            Text(
                text = title,
                fontSize = 16.sp * s,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF92400E)
            )

            Spacer(modifier = Modifier.height(4.dp * s))

            Text(
                text = description,
                fontSize = 14.sp * s,
                color = Color(0xFF78350F),
                lineHeight = 20.sp * s
            )
        }
    }
}

@Composable
fun FamilyAllowancesHeader() {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp * s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(4.dp * s)
                .height(32.dp * s)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF004e7a),
                            Color(0xFF4a9bb5)
                        )
                    ),
                    RoundedCornerShape(12.dp * s)
                )
        )
        Spacer(modifier = Modifier.width(12.dp * s))
        Column {
            Text(
                text = "Family Member Allowances",
                fontSize = 20.sp * s,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF004e7a)
            )
        }
    }
    Spacer(modifier = Modifier.height(16.dp * s))
}

@Composable
fun MemberAllowancesSummaryCard(
    totalAllocated: Int,
    totalSpent: Int,
    totalRemaining: Int
) {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp * s),
        shape = RoundedCornerShape(16.dp * s),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F2FE))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp * s),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(text = "Total Allocated", fontSize = 13.sp * s, color = Color(0xFF6B7280))
                Text(text = "₨${formatAmount(totalAllocated.toDouble())}", fontSize = 18.sp * s, fontWeight = FontWeight.Bold, color = Color(0xFF004e7a))
            }
            Column {
                Text(text = "Total Spent", fontSize = 13.sp * s, color = Color(0xFF6B7280))
                Text(text = "₨${formatAmount(totalSpent.toDouble())}", fontSize = 18.sp * s, fontWeight = FontWeight.Bold, color = Color(0xFF004e7a))
            }
            Column {
                Text(text = "Remaining", fontSize = 13.sp * s, color = Color(0xFF6B7280))
                Text(text = "₨${formatAmount(totalRemaining.toDouble())}", fontSize = 18.sp * s, fontWeight = FontWeight.Bold, color = Color(0xFF004e7a))
            }
        }
    }
}

@Composable
fun MemberAllowancesList(members: List<MemberDetails>, onMemberClick: (String) -> Unit) {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp * s)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp * s)
    ) {
        members.forEach { member ->
            MemberAllowanceCard(member = member, onClick = { onMemberClick(member.id) })
        }
    }
}

@Composable
fun MemberAllowanceCard(member: MemberDetails, onClick: () -> Unit) {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    Card(
        modifier = Modifier
            .width(220.dp * s)
            .heightIn(min = 130.dp * s)
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp * s),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp * s)
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.linearGradient(listOf(Color(0xFF004e7a), Color(0xFF4a9bb5)))
                )
                .padding(14.dp * s)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp * s)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(text = member.name, fontSize = 16.sp * s, fontWeight = FontWeight.SemiBold, color = Color.White)
                        Text(text = member.role, fontSize = 12.sp * s, color = Color(0xFFBFDBFE))
                    }
                    Box(modifier = Modifier.size(32.dp * s).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                        Text(text = member.name.first().uppercase(), fontSize = 16.sp * s, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp * s))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp * s)) {
                    Text(text = "Allocated: ₨${formatAmount(member.allocated.toDouble())}", fontSize = 13.sp * s, color = Color(0xFFE5E7EB))
                    Text(text = "Spent: ₨${formatAmount(member.spent.toDouble())}", fontSize = 13.sp * s, color = Color(0xFFE5E7EB))
                    Text(text = "Remaining: ₨${formatAmount((member.allocated - member.spent).toDouble())}", fontSize = 13.sp * s, fontWeight = FontWeight.SemiBold, color = Color(0xFFFFF59D))
                }
            }
        }
    }
}

@Composable
fun EmptyExpensesCard() {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp * s), shape = RoundedCornerShape(16.dp * s), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(modifier = Modifier.fillMaxWidth().padding(32.dp * s), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = Icons.Default.Receipt, contentDescription = null, tint = Color(0xFF9CA3AF), modifier = Modifier.size(64.dp * s))
            Spacer(modifier = Modifier.height(16.dp * s))
            Text(text = "No Expenses Yet", fontSize = 18.sp * s, fontWeight = FontWeight.Bold, color = Color(0xFF6B7280))
            Spacer(modifier = Modifier.height(8.dp * s))
            Text(text = "Tap the + button to add your first expense", fontSize = 14.sp * s, color = Color(0xFF9CA3AF), textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun CategoryBreakdownCard(categorySummaries: List<CategorySummary>) {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp * s).shadow(2.dp * s, RoundedCornerShape(16.dp * s)), shape = RoundedCornerShape(16.dp * s), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(modifier = Modifier.padding(20.dp * s)) {
            categorySummaries.forEach { category ->
                CategoryItem(category = category)
                if (category != categorySummaries.last()) Spacer(modifier = Modifier.height(16.dp * s))
            }
        }
    }
}

@Composable
fun CategoryItem(category: CategorySummary) {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp * s)) {
                Box(modifier = Modifier.size(12.dp * s).clip(CircleShape).background(category.color))
                Text(text = category.name, fontSize = 15.sp * s, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F2937))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(text = "₨${formatAmount(category.totalAmount)}", fontSize = 15.sp * s, fontWeight = FontWeight.Bold, color = Color(0xFF1F2937))
                Text(text = "${String.format(java.util.Locale.US, "%.1f", category.percentage * 100)}%", fontSize = 13.sp * s, color = Color(0xFF6B7280))
            }
        }
        Spacer(modifier = Modifier.height(8.dp * s))
        Box(modifier = Modifier.fillMaxWidth().height(8.dp * s).background(Color(0xFFE5E7EB), RoundedCornerShape(4.dp * s))) {
            Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(category.percentage).background(category.color, RoundedCornerShape(4.dp * s)))
        }
    }
}

@Composable
fun ExpensesList(expenses: List<Expense>, onDeleteExpense: (Expense) -> Unit) {
    val s = (LocalConfiguration.current.screenWidthDp / 360f).coerceIn(0.75f, 1.0f)
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp * s), shape = RoundedCornerShape(16.dp * s), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(modifier = Modifier.padding(16.dp * s)) {
            expenses.forEach { expense ->
                ExpenseItem(expense = expense, onDelete = { onDeleteExpense(expense) })
                if (expense != expenses.last()) HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp * s))
            }
        }
    }
}

@Composable
fun ExpenseItem(expense: Expense, onDelete: () -> Unit) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    if (showDeleteDialog) {
        AlertDialog(onDismissRequest = { showDeleteDialog = false }, title = { Text("Delete Expense") }, text = { Text("Are you sure you want to delete this expense?") }, confirmButton = {
            TextButton(onClick = { onDelete(); showDeleteDialog = false }) { Text("Delete", color = Color(0xFFEF4444)) }
        }, dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } })
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(getCategoryColor(expense.category).copy(alpha = 0.1f)), contentAlignment = Alignment.Center) { Text(text = getCategoryIcon(expense.category), fontSize = 20.sp) }
            Column {
                Text(text = expense.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F2937))
                Text(text = expense.category, fontSize = 13.sp, color = Color(0xFF6B7280))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "₨${formatAmount(expense.amount)}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1F2937))
            IconButton(onClick = { showDeleteDialog = true }, modifier = Modifier.size(32.dp)) { Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp)) }
        }
    }
}

// ==================== HELPER COMPONENTS ====================

@Composable
fun QuickActionButton(
    icon: String,
    label: String,
    backgroundColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onClick,
            modifier = Modifier.size(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = backgroundColor),
            contentPadding = PaddingValues(0.dp)
        ) {
            Text(text = icon, fontSize = 24.sp)
        }
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF1F2937)
        )
    }
}

// ==================== DIALOGS ====================

@Composable
fun BalanceDialog(
    currentBalance: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var balanceText by remember { mutableStateOf(currentBalance.toInt().toString()) }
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
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = null,
                    tint = Color(0xFF004e7a),
                    modifier = Modifier.size(48.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Update Total Balance",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1F2937)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Enter your current total balance",
                    fontSize = 14.sp,
                    color = Color(0xFF6B7280),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = balanceText,
                    onValueChange = {
                        balanceText = it
                        errorMessage = ""
                    },
                    label = { Text("Total Balance (PKR)") },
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
                            val newBalance = balanceText.toDoubleOrNull()
                            if (newBalance != null && newBalance >= 0) {
                                onSave(newBalance)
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

@Composable
fun IncomeDialog(
    currentIncome: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var incomeText by remember { mutableStateOf(currentIncome.toInt().toString()) }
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
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                    contentDescription = null,
                    tint = Color(0xFF10B981),
                    modifier = Modifier.size(48.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Update Income",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1F2937)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Enter your total monthly income",
                    fontSize = 14.sp,
                    color = Color(0xFF6B7280),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = incomeText,
                    onValueChange = {
                        incomeText = it
                        errorMessage = ""
                    },
                    label = { Text("Monthly Income (PKR)") },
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
                            val newIncome = incomeText.toDoubleOrNull()
                            if (newIncome != null && newIncome >= 0) {
                                onSave(newIncome)
                            } else {
                                errorMessage = "Please enter a valid amount"
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10B981)
                        )
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseDialog(
    appViewModel: AppViewModel,
    categoriesFromBackend: List<ExpenseCategoryDto>,
    onDismiss: () -> Unit,
    onAddExpense: (Expense) -> Unit
) {
    var expenseName by remember { mutableStateOf("") }
    val categoryNames = if (categoriesFromBackend.isNotEmpty()) categoriesFromBackend.map { it.name } else listOf(
        "Groceries", "Food", "Transport", "Health", "Gifts", "Rent", "Utilities", "Entertainment",
        "Education", "Insurance"
    )
    var selectedCategory by remember { mutableStateOf(categoryNames.first()) }
    var amountText by remember { mutableStateOf("") }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Receipt,
                    contentDescription = null,
                    tint = Color(0xFF004e7a),
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Add New Expense", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = expenseName,
                    onValueChange = { expenseName = it; errorMessage = "" },
                    label = { Text("Expense Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Category selector
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCategoryPicker = !showCategoryPicker },
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color(0xFFd1d5db))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = selectedCategory, color = Color(0xFF111827))
                        Icon(
                            imageVector = if (showCategoryPicker) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color(0xFF6B7280)
                        )
                    }
                }

                if (showCategoryPicker) {
                    Card(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
                        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(8.dp)) {
                            categoryNames.forEach { cat ->
                                Row(modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedCategory = cat
                                        showCategoryPicker = false
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(getCategoryIcon(cat))
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(cat)
                                }
                                Divider(color = Color(0xFFE5E7EB))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMessage = "" },
                    label = { Text("Amount") },
                    prefix = { Text("₨ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                if (errorMessage.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = errorMessage, color = Color(0xFFEF4444), fontSize = 13.sp)
                }

                if (isLoading) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    expenseName.isBlank() -> errorMessage = "Please enter expense name"
                    amountText.isBlank() -> errorMessage = "Please enter amount"
                    else -> {
                        val amount = amountText.toDoubleOrNull()
                        if (amount == null || amount <= 0.0) {
                            errorMessage = "Please enter a valid amount"
                            return@Button
                        }

                        val token = UserSession.token
                        if (token.isNullOrBlank()) {
                            errorMessage = "Session expired. Please log in again."
                            return@Button
                        }

                        isLoading = true
                        coroutineScope.launch {
                            try {
                                // Determine month/year from AppViewModel (set on family setup) or fallback to current date
                                val monthToUse = appViewModel.currentMonth.value ?: (java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1)
                                val yearToUse = appViewModel.currentYear.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

                                val response = ApiClient.authApi.addExpense(
                                    authHeader = "Bearer $token",
                                    request = AddExpenseRequest(
                                        name = expenseName.trim(),
                                        category = selectedCategory,
                                        amount = amount.toInt(),
                                        member_id = null,
                                        month = monthToUse,
                                        year = yearToUse
                                    )
                                )

                                if (!response.isSuccessful) {
                                    val code = response.code()
                                    val errBody = try { response.errorBody()?.string() ?: "" } catch (_: Exception) { "" }
                                    if (code == 401) {
                                        // Session expired - clear prefs and in-memory session
                                        try {
                                            val prefs = context.getSharedPreferences("famfin_prefs", Context.MODE_PRIVATE)
                                            prefs.edit { clear() }
                                        } catch (_: Exception) { }
                                        UserSession.clear()
                                        errorMessage = "Session expired. Please log in again."
                                    } else {
                                        errorMessage = if (errBody.isNotBlank()) errBody else "Failed to save expense. HTTP $code"
                                    }
                                    isLoading = false
                                    return@launch
                                }

                                 val body = response.body()
                                 if (body == null || !body.status) {
                                     errorMessage = body?.message ?: "Failed to save expense."
                                     isLoading = false
                                     return@launch
                                 }

                                 onAddExpense(Expense(name = expenseName.trim(), category = selectedCategory, amount = amount))
                                 // Refresh dashboard data so charts use authoritative backend state
                                 appViewModel.fetchExpenses()
                                 isLoading = false
                                 onDismiss()
                            } catch (e: Exception) {
                                e.printStackTrace()
                                errorMessage = "Network error. Please try again."
                                isLoading = false
                            }
                        }
                    }
                }
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = { onDismiss() }) { Text("Cancel") }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = Color.White
    )
}

// Utility helpers required by the dashboard (re-added)
private val CATEGORY_COLOR_PALETTE = listOf(
    Color(0xFF4CAF50), // green
    Color(0xFF2196F3), // blue
    Color(0xFF9C27B0), // purple
    Color(0xFFFF9800), // orange
    Color(0xFFF44336), // red
    Color(0xFFE91E63), // pink
    Color(0xFF00BCD4), // cyan
    Color(0xFF8BC34A), // light green
    Color(0xFFFFC107), // amber
    Color(0xFF795548), // brown
    Color(0xFF607D8B), // blue grey
    Color(0xFF3F51B5), // indigo
    Color(0xFFCDDC39), // lime
    Color(0xFF009688), // teal
    Color(0xFF673AB7)  // deep purple
)

fun getDeterministicCategoryColor(category: String): Color {
    if (category.isBlank()) return Color(0xFF6B7280)
    val idx = kotlin.math.abs(category.hashCode()) % CATEGORY_COLOR_PALETTE.size
    return CATEGORY_COLOR_PALETTE[idx]
}

fun getCategoryColor(category: String): Color {
    // Return a deterministic, category-based color from a palette so each category has a distinct color.
    return getDeterministicCategoryColor(category)
}

fun getCategoryIcon(category: String): String {
    return when (category) {
        "Groceries" -> "🛒"
        "Transportation" -> "🚗"
        "Shopping" -> "🛍️"
        "Utilities" -> "💡"
        "Education" -> "📚"
        "Healthcare" -> "🏥"
        "Entertainment" -> "🎬"
        "Dining" -> "🍽️"
        else -> "📋"
    }
}

fun calculateCategorySummaries(expenses: List<Expense>, totalExpenses: Double): List<CategorySummary> {
    if (expenses.isEmpty() || totalExpenses == 0.0) return emptyList()
    val categoryMap = expenses.groupBy { it.category }
    // Assign colors from the palette in index order so each category gets a distinct color
    val sortedEntries = categoryMap.map { (category, list) ->
        val sum = list.sumOf { it.amount }
        category to sum
    }.sortedByDescending { it.second }

    return sortedEntries.mapIndexed { idx, (category, sum) ->
        val pct = (sum / totalExpenses).toFloat()
        val color = CATEGORY_COLOR_PALETTE[idx % CATEGORY_COLOR_PALETTE.size]
        CategorySummary(category, sum, pct, color)
    }
}

@Composable
fun SetupPromptCard(onOpenMonthlySetup: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Welcome! Let's get your family set up",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F2937)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Your dashboard will show budgets and spending once you complete the monthly setup.",
                fontSize = 14.sp,
                color = Color(0xFF6B7280)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onOpenMonthlySetup,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF004e7a))
            ) {
                Text(text = "Open Monthly Setup", color = Color.White)
            }
        }
    }
}
