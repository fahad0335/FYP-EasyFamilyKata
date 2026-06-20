package com.tfdev.easyfamilykata.ui.screens

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tfdev.easyfamilykata.AppViewModel
import com.tfdev.easyfamilykata.Expense
import com.tfdev.easyfamilykata.network.AddExpenseRequest
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.network.ExpenseCategoryDto
import com.tfdev.easyfamilykata.utils.formatAmount



import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap




@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyExpensesScreen(
    memberId: String,
    appViewModel: AppViewModel,
    onNavigateBack: () -> Unit = {}   // used as Logout
) {
    val scrollState = rememberScrollState()

    // Member details from backend (authoritative)
    val memberDetails by appViewModel.memberDetails.collectAsState()

    // Categories for Add Expense dropdown
    var categoriesFromBackend by remember { mutableStateOf<List<ExpenseCategoryDto>>(emptyList()) }
    var categoriesError by remember { mutableStateOf<String?>(null) }
    var isLoadingCategories by remember { mutableStateOf(false) }

    // Determine effective member id to show — prefer the parameter passed to the screen, otherwise
    // fall back to the loaded `memberDetails` member_id. Use remember so recomposition occurs when memberDetails changes.
    val memberIdForExpenses = remember(memberId, memberDetails) {
        if (memberId.isNotBlank()) memberId else memberDetails?.member_id?.toString().orEmpty()
    }

    // Robust matcher for member ids (handles numeric vs string forms)
    fun matchesMemberId(expMemberId: String?, target: String): Boolean {
        val a = expMemberId?.trim() ?: return false
        val t = target.trim()
        if (a == t) return true
        val aNum = a.toIntOrNull()
        val tNum = t.toIntOrNull()
        if (aNum != null && tNum != null && aNum == tNum) return true
        return false
    }

    // Authoritative API-provided member expenses (from GET /family/member/{id})
    val apiExpenses by appViewModel.loadedMemberExpenses.collectAsState()

    // Local optimistic expenses for this member
    val localForMember = appViewModel.expenses.filter { matchesMemberId(it.memberId, memberIdForExpenses) }

    // Merge API items + local extras (avoid duplicates by id)
    val apiIds = apiExpenses.map { it.id }.toSet()
    val extras = localForMember.filter { it.id !in apiIds }
    val mergedMemberExpenses = (apiExpenses + extras).sortedBy { it.id }

    // Compute totals: prefer API's authoritative total_spent, but fall back to merged local sum.
    val localSum = mergedMemberExpenses.sumOf { it.amount }
    val apiSpent = memberDetails?.total_spent?.toDouble() ?: 0.0
    val totalSpent = maxOf(apiSpent, localSum)
    val allocated = memberDetails?.allocated_budget?.toDouble() ?: 0.0
    val remaining = (allocated - totalSpent).coerceAtLeast(0.0)

    var categorySummaries = calculateCategorySummaries(
        expenses = mergedMemberExpenses,
        totalExpenses = if (totalSpent <= 0.0) 0.0 else totalSpent
    )

    // Fallback: if backend did not provide per-expense breakdown but did provide a total_spent,
    // show a single slice so the donut and legend are visible.
    if (categorySummaries.isEmpty() && totalSpent > 0.0) {
        categorySummaries = listOf(
            CategorySummary(
                name = "Other",
                totalAmount = totalSpent,
                percentage = 1.0f,
                color = getCategoryColor("Other")
            )
        )
    }

    // /expense/insights categories list (budget/spent/remaining/%)
    val categoryBudgets = categoriesFromBackend


    var showAddExpenseDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val token = UserSession.token

        if (token.isNullOrBlank()) {
            categoriesError = "Session expired. Please log in again."
            return@LaunchedEffect
        }

        // 1) Fetch categories for dropdown (same as Dashboard)
        isLoadingCategories = true
        try {
            // Use AppViewModel-provided month/year if available
            val monthToUse = appViewModel.currentMonth.value ?: (java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1)
            val yearToUse = appViewModel.currentYear.value ?: (java.util.Calendar.getInstance().get(java.util.Calendar.YEAR))

            val catResponse = ApiClient.authApi.getExpenseCategories("Bearer $token", monthToUse, yearToUse)
            if (!catResponse.isSuccessful) {
                categoriesError = "Failed to load categories."
            } else {
                val catBody = catResponse.body()
                if (catBody == null || !catBody.status) {
                    categoriesError = "Failed to load categories."
                } else {
                    categoriesFromBackend = catBody.categories
                    categoriesError = null
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            categoriesError = "Network error while loading categories."
        } finally {
            isLoadingCategories = false
        }


        // 3) Fetch expenses once (sync local list)
        appViewModel.fetchExpenses()

        // 4) Fetch member details based on logged in user_id
        val currentUserId = UserSession.userId
        if (!currentUserId.isNullOrBlank()) {
            val userIdInt = currentUserId.toIntOrNull()
            if (userIdInt != null) {
                Log.d("MyExpensesScreen", "✅ Fetching member details for user_id from session: $userIdInt")
                appViewModel.fetchMemberDetailsByUserId(userIdInt)
            } else {
                Log.e("MyExpensesScreen", "❌ Invalid userId from session: $currentUserId")
            }
        } else {
            Log.e("MyExpensesScreen", "❌ userId is null/blank in UserSession.")
        }
    }

    Scaffold(
        containerColor = Color(0xFFF8F9FA),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "My Expenses",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111827)
                        )
                        Text(
                            text = memberDetails?.name?.let { "Logged in as $it" } ?: "Member",
                            fontSize = 13.sp,
                            color = Color(0xFF6B7280)
                        )
                    }
                },
                actions = {
                    TextButton(onClick = {
                        appViewModel.clearAllData()
                        UserSession.clear()
                        onNavigateBack()
                    }) {
                        Text("Logout", color = Color.Red)
                    }


                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddExpenseDialog = true },
                containerColor = Color(0xFF004e7a),
                contentColor = Color.White
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "Add Expense")
            }
        }
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Budget Summary (member allocated/spent/remaining)
            // Use the computed totals (allocated from backend memberDetails, spent computed locally)
            MemberBudgetSummaryCard(
                allocated = allocated,
                spent = totalSpent,
                remaining = remaining
            )

            // Monthly Budget Donut Card (from insights.monthly_budget)
            Spacer(modifier = Modifier.height(16.dp))
            SectionHeader(title = "Spending Overview", actionText = "")

            if (categorySummaries.isEmpty()) {
                TipCard(
                    icon = "📊",
                    title = "No spending yet",
                    description = "Add expenses to see category-wise spending."
                )
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(20.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        // 🔵 DONUT (fixed, clean, left-aligned)
                        Box(
                            modifier = Modifier.size(140.dp),
                            contentAlignment = Alignment.Center
                        ) {

                            // 🎯 Donut ring (background)
                            DonutChart(
                                categorySummaries = categorySummaries,
                                totalExpenses = totalSpent,
                                size = 140.dp,
                                strokeWidth = 20.dp
                            )

                            // 🧾 Text inside donut
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Total",
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                                Text(
                                    text = "Rs${totalSpent.toInt()}",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                            }
                        }


                        Spacer(modifier = Modifier.width(24.dp))

                        // 📄 LEGEND (RIGHT)
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            categorySummaries.forEach { category ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(category.color, RoundedCornerShape(50))
                                    )

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Text(
                                        text = category.name,
                                        modifier = Modifier.weight(1f),
                                        fontSize = 13.sp
                                    )


                                }
                            }
                        }
                    }
                }

            }


            Spacer(modifier = Modifier.height(24.dp))

            // Category budgets list (from /expense/insights)
            SectionHeader(title = "My Category Budgets", actionText = "")

            if (isLoadingCategories) {
                TipCard(
                    icon = "⏳",
                    title = "Loading budgets...",
                    description = "Fetching your category budgets..."
                )
            } else if (!categoriesError.isNullOrBlank()) {
                TipCard(
                    icon = "⚠️",
                    title = "Could not load budgets",
                    description = categoriesError ?: "Something went wrong."
                )
            } else if (categoryBudgets.isEmpty()) {
                TipCard(
                    icon = "🧾",
                    title = "No category budgets yet",
                    description = "No category budgets assigned yet."
                )
            }
            else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        categoryBudgets.forEachIndexed { index, cat ->
                            val percentUsed =
                                if (cat.budget <= 0) 0
                                else ((cat.spent.toDouble() / cat.budget.toDouble()) * 100).toInt()
                            CategoryBudgetRow(
                                name = cat.name,
                                icon = cat.icon,
                                budget = cat.budget.toDouble(),
                                spent = cat.spent.toDouble(),
                                remaining = cat.remaining.toDouble(),
                                percentUsed = percentUsed.toDouble()
                            )

                            if (index != categoryBudgets.lastIndex) {
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))


            Spacer(modifier = Modifier.height(100.dp))
        }

        // ✅ Member Add Expense Dialog (backend + re-sync)
        if (showAddExpenseDialog) {
            val memberIdInt = memberDetails?.member_id
            if (memberIdInt == null) {
                // No member id yet; don't crash
                LaunchedEffect(Unit) {
                    showAddExpenseDialog = false
                }
            } else {
                AddMemberExpenseDialog(
                    categories = categoriesFromBackend,
                    categoriesError = categoriesError,
                    isLoadingCategories = isLoadingCategories,
                    appViewModel = appViewModel,
                    memberId = memberIdInt,
                    onDismiss = { showAddExpenseDialog = false },
                    onExpenseAdded = { exp ->
                        // optimistic local add — updates UI immediately
                        appViewModel.addExpense(exp.copy(memberId = memberIdInt.toString()))

                        // Re-fetch the global expense list so other screens (head views) update promptly
                        appViewModel.fetchExpenses()

                        // ✅ Re-sync member details (keeps backend authoritative data updated)
                        appViewModel.fetchMemberDetails(memberIdInt)
                        UserSession.token?.let { token ->
                            appViewModel.fetchBudgetInsights("Bearer $token")
                        }

                        showAddExpenseDialog = false
                    }
                )
            }
        }
    }
}

@Composable
fun DonutChart(
    categorySummaries: List<CategorySummary>,
    totalExpenses: Double,
    size: Dp = 120.dp,
    strokeWidth: Dp = 20.dp
) {
    if (totalExpenses <= 0) return

    Canvas(modifier = Modifier.size(size)) {
        var startAngle = -90f

        categorySummaries.forEach { category ->
            val sweepAngle =
                (category.totalAmount / totalExpenses * 360f).toFloat()

            drawArc(
                color = category.color,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                style = Stroke(
                    width = strokeWidth.toPx(),
                    cap = StrokeCap.Round
                )
            )

            startAngle += sweepAngle
        }
    }
}




@Composable
fun MemberBudgetSummaryCard(
    allocated: Double,
    spent: Double,
    remaining: Double
) {
    val remainingSafe = remaining.coerceAtLeast(0.0)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .shadow(8.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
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
                .padding(24.dp)
        ) {
            Column {
                Text(
                    text = "My Budget",
                    fontSize = 14.sp,
                    color = Color(0xFFBFDBFE)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "₨${formatAmount(allocated)}",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Color.White.copy(alpha = 0.18f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Spent",
                            fontSize = 13.sp,
                            color = Color(0xFFE5E7EB)
                        )
                        Text(
                            text = "₨${formatAmount(spent)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFF9FAFB)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Remaining",
                            fontSize = 13.sp,
                            color = Color(0xFFE5E7EB)
                        )
                        Text(
                            text = "₨${formatAmount(remainingSafe)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFBBF7D0)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("unused")
private fun MemberMonthlyBudgetCard(
     isLoading: Boolean,
     error: String?,
     budget: Double?,
     spent: Double?,
     remaining: Double?
 ) {
    val b = budget ?: 0.0
    val s = spent ?: 0.0
    val r = remaining ?: (b - s)

    if (isLoading) {
        TipCard(icon = "⏳", title = "Loading budget...", description = "Please wait...")
        return
    }

    if (!error.isNullOrBlank()) {
        TipCard(icon = "⚠️", title = "Budget unavailable", description = error)
        return
    }

    val usedPercent = if (b <= 0.0) 0f else (s / b).toFloat().coerceIn(0f, 1f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { usedPercent },
                    modifier = Modifier
                        .size(72.dp)
                        .progressSemantics(usedPercent),
                    strokeWidth = 8.dp,
                    color = progressColorForUsage((usedPercent * 100).toInt()),
                    trackColor = Color(0xFFE5E7EB)
                )
                Text(
                    text = "${(usedPercent * 100).toInt()}%",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text("Monthly Budget", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Budget: ₨${formatAmount(b)}", fontSize = 13.sp, color = Color(0xFF4B5563))
                Text("Spent: ₨${formatAmount(s)}", fontSize = 13.sp, color = Color(0xFF4B5563))
                Text("Remaining: ₨${formatAmount(r)}", fontSize = 13.sp, color = Color(0xFF4B5563))
            }
        }
    }
}

@Composable
private fun CategoryBudgetRow(
    name: String,
    icon: String,
    budget: Double,
    spent: Double,
    remaining: Double,
    percentUsed: Double
) {
    val safePercent = percentUsed.coerceIn(0.0, 100.0)
    val p = (safePercent / 100.0).toFloat()
    val safePercentInt = safePercent.toInt()

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = icon.ifBlank { "📁" }, fontSize = 18.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(text = name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        text = "₨${formatAmount(spent)} / ₨${formatAmount(budget)}",
                        fontSize = 12.sp,
                        color = Color(0xFF6B7280)
                    )
                }
            }

            Text(

                text = "${safePercentInt}%",
                fontSize = 12.sp,
                color = progressColorForUsage(safePercent.toInt()),
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { p },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            color = progressColorForUsage(safePercentInt),
            trackColor = Color(0xFFE5E7EB)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Remaining: ₨${formatAmount(remaining.coerceAtLeast(0.0))}",
            fontSize = 12.sp,
            color = Color(0xFF374151)
        )
    }
}

private fun progressColorForUsage(percent: Int): Color {
    return when {
        percent >= 90 -> Color(0xFFDC2626) // red
        percent >= 70 -> Color(0xFFF59E0B) // amber
        else -> Color(0xFF16A34A) // green
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("DEPRECATION")
@Composable
private fun AddMemberExpenseDialog(
     categories: List<ExpenseCategoryDto>,
     categoriesError: String?,
     isLoadingCategories: Boolean,
     appViewModel: AppViewModel,
     memberId: Int,
     onDismiss: () -> Unit,
     onExpenseAdded: (Expense) -> Unit
 ) {
     var name by remember { mutableStateOf("") }
     var amountText by remember { mutableStateOf("") }

     var expanded by remember { mutableStateOf(false) }
     var selectedCategory by remember { mutableStateOf(categories.firstOrNull()?.name ?: "") }

     var isSubmitting by remember { mutableStateOf(false) }
     var submitError by remember { mutableStateOf<String?>(null) }

     LaunchedEffect(categories) {
         if (selectedCategory.isBlank()) {
             selectedCategory = categories.firstOrNull()?.name ?: ""
         }
     }

     // when submit toggles true, call API
     LaunchedEffect(isSubmitting) {
         if (!isSubmitting) return@LaunchedEffect

         val token = UserSession.token
         if (token.isNullOrBlank()) {
             submitError = "Session expired. Please log in again."
             isSubmitting = false
             return@LaunchedEffect
         }

         val amount = amountText.toIntOrNull()
         if (name.isBlank() || amount == null || amount <= 0 || selectedCategory.isBlank()) {
             submitError = "Please enter valid name, category and amount."
             isSubmitting = false
             return@LaunchedEffect
         }

         try {
             val res = ApiClient.authApi.addExpense(
                 authHeader = "Bearer $token",
                 request = AddExpenseRequest(
                     name = name.trim(),
                     category = selectedCategory,
                     amount = amount,
                     member_id = memberId,
                     month = appViewModel.currentMonth.value ?: (java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1),
                     year = appViewModel.currentYear.value ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                 )
             )

             if (res.isSuccessful && res.body()?.status == true) {
                 isSubmitting = false
                 onExpenseAdded(
                     Expense(
                         id = System.currentTimeMillis().toString(),
                         memberId = memberId.toString(),
                         name = name.trim(),
                         category = selectedCategory,
                         amount = amount.toDouble(),
                         date = null
                     )
                 )
             } else {
                 submitError = "Failed to add expense. Code=${res.code()}"
                 isSubmitting = false
             }
         } catch (e: Exception) {
             e.printStackTrace()
             submitError = "Network error while adding expense."
             isSubmitting = false
         }
     }

     AlertDialog(
         onDismissRequest = { if (!isSubmitting) onDismiss() },
         title = { Text("Add Expense") },
         text = {
             Column {
                 if (!categoriesError.isNullOrBlank()) {
                     Text(
                         text = categoriesError,
                         color = Color(0xFFDC2626),
                         fontSize = 12.sp
                     )
                     Spacer(modifier = Modifier.height(8.dp))
                 }

                 if (isLoadingCategories) {
                     Text("Loading categories...")
                     Spacer(modifier = Modifier.height(8.dp))
                 }

                 OutlinedTextField(
                     value = name,
                     onValueChange = { name = it },
                     label = { Text("Expense name") },
                     singleLine = true,
                     enabled = !isSubmitting,
                     modifier = Modifier.fillMaxWidth()
                 )

                 Spacer(modifier = Modifier.height(10.dp))

                 // Category dropdown
                 ExposedDropdownMenuBox(
                     expanded = expanded,
                     onExpandedChange = { if (!isSubmitting) expanded = !expanded }
                 ) {
                     OutlinedTextField(
                         value = selectedCategory,
                         onValueChange = {},
                         readOnly = true,
                         enabled = !isSubmitting,
                         label = { Text("Category") },
                         trailingIcon = {
                             Icon(
                                 imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                 contentDescription = null
                             )
                         },
                         modifier = Modifier
                             .menuAnchor()
                             .fillMaxWidth()
                     )

                     ExposedDropdownMenu(
                         expanded = expanded,
                         onDismissRequest = { expanded = false }
                     ) {
                         categories.forEach { cat ->
                             DropdownMenuItem(
                                 text = { Text("${cat.icon}  ${cat.name}") },
                                 onClick = {
                                     selectedCategory = cat.name
                                     expanded = false
                                 }
                             )
                         }
                     }
                 }

                 Spacer(modifier = Modifier.height(10.dp))

                 OutlinedTextField(
                     value = amountText,
                     onValueChange = { amountText = it },
                     label = { Text("Amount") },
                     singleLine = true,
                     enabled = !isSubmitting,
                     keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                     modifier = Modifier.fillMaxWidth()
                 )

                 if (!submitError.isNullOrBlank()) {
                     Spacer(modifier = Modifier.height(8.dp))
                     Text(
                         text = submitError!!,
                         color = Color(0xFFDC2626),
                         fontSize = 12.sp
                     )
                 }
             }
         },
         confirmButton = {
             Button(
                 enabled = !isSubmitting && selectedCategory.isNotBlank(),
                 onClick = {
                     submitError = null
                     isSubmitting = true
                 }
             ) {
                 Text(if (isSubmitting) "Saving..." else "Add")
             }
         },
         dismissButton = {
             TextButton(
                 enabled = !isSubmitting,
                 onClick = onDismiss
             ) { Text("Cancel") }
         }
     )
 }
