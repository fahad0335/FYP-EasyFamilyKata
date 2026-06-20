package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import android.util.Log
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tfdev.easyfamilykata.AppViewModel   // shared AppViewModel
import com.tfdev.easyfamilykata.Expense
import com.tfdev.easyfamilykata.utils.formatAmount

//---------------------------------------------------------
// MODEL (can later be moved to a shared models file)
//---------------------------------------------------------
data class MemberDetails(
    val id: String,
    val name: String,
    val role: String,
    val allocated: Int,
    val spent: Int
)

// --- Dashboard color palette (aligned with DashboardScreen.kt) ---
private val AppBackground = Color(0xFFF8F9FA)
private val PrimaryColor = Color(0xFF004e7a)
private val AccentYellow = Color(0xFFF59E0B)
private val MutedText = Color(0xFF6B7280)
private val CardBgAlpha = 0.04f

//---------------------------------------------------------
// MAIN SCREEN – DRIVEN BY AppViewModel
//---------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("DEPRECATION")
@Composable
fun MemberDetailsScreen(
    memberId: String,
    appViewModel: AppViewModel,   // shared ViewModel from MainNavigation
    onNavigateBack: () -> Unit
) {
    // State from ViewModel
    val membersMap by appViewModel.members.collectAsState()
    val memberFromMap = membersMap[memberId]

    // Authoritative member details from API (member details endpoint)
    val loadedMemberDto by appViewModel.memberDetails.collectAsState()

    // If the route param is numeric, request authoritative member details
    LaunchedEffect(memberId) {
        val idInt = memberId.toIntOrNull()
        if (idInt != null) {
            appViewModel.fetchMemberDetails(idInt)
        }
    }

    // Build a display model preferring the API-loaded DTO when available
    val displayMemberBase: MemberDetails? = remember(memberFromMap, loadedMemberDto, memberId) {
        if (loadedMemberDto != null) {
            val dto = loadedMemberDto!!
            MemberDetails(
                id = dto.member_id.toString(),
                name = dto.name,
                role = dto.role,
                allocated = dto.allocated_budget,
                spent = dto.total_spent
            )
        } else {
            memberFromMap
        }
    }

    // Compute spent using both the server-provided total_spent and the local expense list so that
    // newly added expenses (optimistic/local) are reflected immediately. We take the max of
    // apiSpent and localSum to handle timing where backend hasn't yet included the new expense.
    val allExpenses = appViewModel.expenses
    val memberExpenses = allExpenses.filter { it.memberId?.trim() == memberId.trim() }
    val localSum = memberExpenses.sumOf { it.amount }
    val apiSpent = loadedMemberDto?.total_spent?.toDouble() ?: (memberFromMap?.spent?.toDouble() ?: 0.0)
    val totalSpent = maxOf(apiSpent, localSum)
    val allocated = loadedMemberDto?.allocated_budget ?: (memberFromMap?.allocated ?: 0)
    val remaining = (allocated.toDouble() - totalSpent).coerceAtLeast(0.0)

    // Build a final display member for name/role fallback
    val displayMember: MemberDetails? = displayMemberBase

    var showEditBudget by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = displayMember?.let { "${it.name}'s Details" } ?: "Member Details",
                        color = PrimaryColor,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = PrimaryColor
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { paddingValues ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppBackground)
                .padding(paddingValues)
        ) {

            // 🔄 Loading / not yet available state
            if (displayMember == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PrimaryColor)
                }
            } else {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    // Profile Icon (now a white card with subtle blue border to match FamilyScreen)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.5.dp, PrimaryColor),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(90.dp)
                                        .clip(CircleShape)
                                        .background(PrimaryColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = displayMember.name.first().uppercase(),
                                        fontSize = 40.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayMember.name,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryColor
                                    )
                                    Text(
                                        text = displayMember.role,
                                        fontSize = 14.sp,
                                        color = MutedText
                                    )
                                }

                                // Optional small edit icon placeholder (keeps layout consistent)
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Small stat chips row
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                MiniStatChip(label = "Allocated", value = "₨${allocated}")
                                MiniStatChip(label = "Spent", value = "₨${totalSpent.toInt()}")
                                MiniStatChip(label = "Remaining", value = "₨${remaining.toInt()}", highlight = true)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    // 🔹 NEW: Member Expenses section (enhanced visual separation only)
                    MemberExpensesSection(
                        memberId = memberId,
                        appViewModel = appViewModel
                    )

                    // DEBUG: quick raw expenses inspector (developer only)

                    var showDebug by remember { mutableStateOf(false) }
                    if (showDebug) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = CardBgAlpha))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Raw shared expenses:", color = PrimaryColor, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                appViewModel.expenses.forEach { e ->
                                    Text("id=${e.id} memberId=${e.memberId} name=${e.name} amount=${e.amount}", color = MutedText, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    TextButton(onClick = { showDebug = !showDebug }) {
                        Text(if (showDebug) "Hide debug" else "Show raw expenses", color = MutedText)
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    // Edit button
                    Button(
                        onClick = { showEditBudget = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(55.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentYellow
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            "Edit Budget",
                            color = Color.Black,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Bottom sheet
                if (showEditBudget) {
                    EditBudgetBottomSheet(
                        currentBudget = displayMember.allocated,
                        onDismiss = { showEditBudget = false },
                        onSave = { newAmount ->
                            // If we have an authoritative loaded DTO, update via that endpoint
                            val idInt = memberId.toIntOrNull()
                            if (loadedMemberDto != null && idInt != null) {
                                appViewModel.updateLoadedMemberBudget(idInt, newAmount)
                            } else {
                                // fallback to existing update path for members map
                                appViewModel.updateMemberBudget(memberId, newAmount)
                            }
                            showEditBudget = false
                        }
                    )
                }
            }
        }
    }
}

//---------------------------------------------------------
// GLASS CARD (unchanged layout but color-adapted)
//---------------------------------------------------------
@Suppress("unused")
@Composable
fun GlassInfoCard(label: String, value: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = CardBgAlpha)
        ),
        border = BorderStroke(1.5.dp, PrimaryColor)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(label, fontSize = 14.sp, color = MutedText)
            Text(
                value,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryColor
            )
        }
    }
}

//---------------------------------------------------------
// EDIT BOTTOM SHEET (unchanged behaviour)
//---------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBudgetBottomSheet(
    currentBudget: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var newBudget by remember { mutableStateOf(currentBudget.toString()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {

            Text("Edit Budget", fontSize = 22.sp, fontWeight = FontWeight.Bold)

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = newBudget,
                onValueChange = { newBudget = it },
                label = { Text("New Amount") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val amount = newBudget.toIntOrNull() ?: return@Button
                    onSave(amount)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryColor
                )
            ) {
                Text("Save", color = Color.White)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

//---------------------------------------------------------
// NEW: MEMBER EXPENSES SECTION (visual improvements only)
//---------------------------------------------------------

@Composable
fun MemberExpensesSection(
    memberId: String,
    appViewModel: AppViewModel
) {
    // Read authoritative member expenses (from GET /family/member/{id}) if available,
    // and merge with any local optimistic expenses not present in the API list.
    val targetId = memberId.trim()

    // Simpler: show all expenses from the shared snapshot state list that belong to this member.
    // Match memberId robustly: compare trimmed strings and numeric equality when possible.
    fun matchesMemberId(expMemberId: String?, target: String): Boolean {
        val a = expMemberId?.trim() ?: return false
        if (a == target) return true
        val aNum = a.toIntOrNull()
        val tNum = target.toIntOrNull()
        if (aNum != null && tNum != null && aNum == tNum) return true
        return false
    }

    // Authoritative API-provided member expenses (state flow observed in composition)
    val apiExpenses by appViewModel.loadedMemberExpenses.collectAsState()

    // Local optimistic expenses for this member
    val localForMember = appViewModel.expenses.filter { matchesMemberId(it.memberId, targetId) }

    // Merge API items + local extras (avoid duplicates by id)
    val apiIds = apiExpenses.map { it.id }.toSet()
    val extras = localForMember.filter { it.id !in apiIds }
    val memberExpenses = (apiExpenses + extras).sortedBy { it.id }

    // Debug trace to help verify runtime behavior
    LaunchedEffect(memberExpenses.size, appViewModel.expenses.size, apiExpenses.size) {
        Log.d(
            "MemberDetails",
            "MemberExpensesSection -> memberId=$memberId target=$targetId totalExpenses=${appViewModel.expenses.size} api=${apiExpenses.size} merged=${memberExpenses.size} ids=${appViewModel.expenses.map { it.memberId }}"
        )
    }

    // Header card for the section to visually separate from profile
    Card(
        modifier = Modifier
            .fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.5.dp, PrimaryColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "Member Expenses",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryColor
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Detailed list of this member’s spending",
                fontSize = 13.sp,
                color = MutedText
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Stronger divider to separate heading from list
    HorizontalDivider(
        color = MutedText.copy(alpha = 0.18f),
        thickness = 1.5.dp,
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(12.dp))

    if (memberExpenses.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = CardBgAlpha)),
            border = BorderStroke(1.5.dp, PrimaryColor)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "No expenses recorded yet",
                    fontSize = 14.sp,
                    color = MutedText
                )
                Text(
                    text = "Once this member logs expenses, they’ll appear here.",
                    fontSize = 12.sp,
                    color = MutedText.copy(alpha = 0.8f)
                )
            }
        }
        return
    }

    // 🔹 Per-expense list – card with clearer spacing
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
                .copy(alpha = CardBgAlpha)
        ),
        border = BorderStroke(1.5.dp, PrimaryColor)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Category",
                    fontSize = 12.sp,
                    color = MutedText
                )
                Text(
                    text = "Amount",
                    fontSize = 12.sp,
                    color = MutedText
                )
            }

            // Each expense row is padded and separated by a subtle divider to increase readability
            memberExpenses.forEachIndexed { index, expense ->
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    MemberExpenseRow(expense = expense)
                    if (index < memberExpenses.lastIndex) {
                        // Replace previous muted divider + accent with a full-width blue divider
                        HorizontalDivider(
                            color = PrimaryColor,
                            thickness = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    // clearer divider between list and category summary
    HorizontalDivider(
        color = MutedText.copy(alpha = 0.12f),
        thickness = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    )

    // 🔹 Simple per-category summary (kept same data logic but wrapped for visibility)
    val categoryTotals = remember(memberExpenses) {
        memberExpenses.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
    }

    if (categoryTotals.isNotEmpty()) {
        Text(
            text = "By Category",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = PrimaryColor,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.White.copy(alpha = CardBgAlpha)
            ),
            border = BorderStroke(1.5.dp, PrimaryColor)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                categoryTotals.forEach { (category, total) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = category,
                            fontSize = 14.sp,
                            color = MutedText
                        )
                        Text(
                            text = "₨${formatAmount(total)}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PrimaryColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MemberExpenseRow(expense: Expense) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = expense.category,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MutedText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = expense.name,
                fontSize = 12.sp,
                color = MutedText
            )
        }
        Text(
            text = "₨${formatAmount(expense.amount)}",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = PrimaryColor,
            modifier = Modifier.align(Alignment.CenterVertically)
        )
    }
}

@Composable
fun MiniStatChip(label: String, value: String, highlight: Boolean = false) {
    Card(
        modifier = Modifier
            .width(110.dp)
            .height(56.dp),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = CardBgAlpha)),
        // restore subtle grey/translucent border to match previous design
        border = BorderStroke(1.dp, PrimaryColor.copy(alpha = 0.08f))
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(label, fontSize = 12.sp, color = MutedText)
            Text(
                value,
                fontSize = 14.sp,
                fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Medium,
                color = if (highlight) PrimaryColor else MutedText
            )
        }
    }
}
