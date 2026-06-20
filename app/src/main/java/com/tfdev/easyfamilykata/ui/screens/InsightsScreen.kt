package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.tfdev.easyfamilykata.AppViewModel
import com.tfdev.easyfamilykata.utils.formatAmount
import com.tfdev.easyfamilykata.network.ExpenseCategoryDto
import kotlin.math.roundToInt
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack

import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TileMode

// =============================================================
// DESIGN SYSTEM — MATCH HOME SCREEN
// =============================================================
private val ScreenBg = Color(0xFFF4F6F9)          // page background
private val CardBg = Color(0xFFFFFFFF)            // white cards
private val PrimaryBlue = Color(0xFF1565C0)       // accent
private val TealGreen = Color(0xFF0D9488)         // accent
private val IncomeGreen = Color(0xFF4CAF50)
private val ExpenseRed = Color(0xFFEF5350)
private val YellowGold = Color(0xFFF59E0B)
private val MainText = Color(0xFF1A1A2E)
private val SubtitleText = Color(0xFF6B7280)

// (sample predictive items removed)

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("UNUSED_PARAMETER")
@Composable
fun InsightsScreen(
    appViewModel: AppViewModel,
    onNavigateBack: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { visible = true }

    // Live data
    val totalExpenses = appViewModel.getTotalExpenses()
    val totalBudget = appViewModel.monthlyBudget.value

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Insights & Tips",
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack() }) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                // Match BudgetScreen primaryBlue: Color(0xFF004e7a)
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF004e7a)),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
        Box(modifier = Modifier.fillMaxSize().background(ScreenBg)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp + paddingValues.calculateStartPadding(layoutDirection),
                    end = 16.dp + paddingValues.calculateEndPadding(layoutDirection),
                    top = 16.dp + paddingValues.calculateTopPadding(),
                    bottom = 16.dp + paddingValues.calculateBottomPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    // Monthly Budget Overview — gradient card similar to Home's balance card
                    BudgetDonutCard(totalBudget = totalBudget, totalSpent = totalExpenses, animateOnAppear = visible)
                }

                item {
                    SpendingVsBudgetCard(totalBudget = totalBudget, totalSpent = totalExpenses, usedRatio = if (totalBudget > 0.0) totalExpenses / totalBudget else 0.0)
                }

                item {
                    Text(text = "Category Insights", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MainText)
                }

                // --- Replaced section starts here: new 4 cards per design ---
                item {
                    // Gather categories from ViewModel (assumed available)
                    val categories: List<ExpenseCategoryDto> = appViewModel.categoryBudgetsFromApi.value

                    // Computed counts and health
                    val onTrackCount = categories.count { it.spent.toFloat() / it.budget.toFloat().coerceAtLeast(1f) < 0.8f }
                    val watchOutCount = categories.count {
                        val pct = it.spent.toFloat() / it.budget.toFloat().coerceAtLeast(1f)
                        pct >= 0.8f && pct < 1.0f
                    }
                    val overCount = categories.count { it.spent >= it.budget }

                    val healthScore: Int = run {
                        if (categories.isEmpty()) return@run 0
                        val avgPct = categories.map {
                            (1f - (it.spent.toFloat() / it.budget.toFloat().coerceAtLeast(1f))).coerceIn(0f, 1f)
                        }.average()
                        (avgPct * 100).toInt().coerceIn(0, 100)
                    }

                    val healthLabel = when {
                        healthScore >= 80 -> "Excellent"
                        healthScore >= 60 -> "Good"
                        healthScore >= 40 -> "Fair"
                        else -> "Needs Attention"
                    }

                    val healthColor = when {
                        healthScore >= 80 -> Color(0xFF2E7D32)
                        healthScore >= 60 -> Color(0xFF1565C0)
                        healthScore >= 40 -> Color(0xFFE65100)
                        else -> Color(0xFFC62828)
                    }

                    // SECTION 1 — Budget Health Score Card
                    HomeStyleCard(modifier = Modifier.fillMaxWidth(), shapeRadius = 16.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            // Left — Arc gauge
                            Box(modifier = Modifier.size(90.dp)) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stroke = 8.dp.toPx()
                                    val padding = stroke / 2
                                    val diameterW = size.width - stroke
                                    val diameterH = size.height - stroke
                                    val topLeft = Offset(padding, padding)
                                    val sweepTotal = 270f

                                    // background arc
                                    drawArc(
                                        color = Color(0xFFE0E0E0),
                                        startAngle = 135f,
                                        sweepAngle = sweepTotal,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = Size(diameterW, diameterH),
                                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                                    )

                                    // foreground arc
                                    val sweep = sweepTotal * (healthScore / 100f)
                                    drawArc(
                                        color = healthColor,
                                        startAngle = 135f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = Size(diameterW, diameterH),
                                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                                    )
                                }

                                // Center text overlay
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(text = "$healthScore", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = healthColor)
                                        Text(text = "/ 100", fontSize = 10.sp, color = Color(0xFF6B7280))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            // Right — Info block
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = healthLabel, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = healthColor)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(text = "$onTrackCount of ${categories.size} categories within budget.", fontSize = 12.sp, color = Color(0xFF6B7280))
                                Spacer(modifier = Modifier.height(8.dp))

                                // Pills row (simple Row; will overflow to next line if space allows)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (onTrackCount > 0) {
                                        Box(modifier = Modifier
                                            .background(Color(0xFFE8F5E9), RoundedCornerShape(20.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)) {
                                            Text(text = "$onTrackCount on track", fontSize = 11.sp, color = Color(0xFF2E7D32))
                                        }
                                    }
                                    if (watchOutCount > 0) {
                                        Box(modifier = Modifier
                                            .background(Color(0xFFFFF3E0), RoundedCornerShape(20.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)) {
                                            Text(text = "$watchOutCount watch out", fontSize = 11.sp, color = Color(0xFFE65100))
                                        }
                                    }
                                    if (overCount > 0) {
                                        Box(modifier = Modifier
                                            .background(Color(0xFFFFEBEE), RoundedCornerShape(20.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)) {
                                            Text(text = "$overCount over budget", fontSize = 11.sp, color = Color(0xFFC62828))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(14.dp)) }

                // SECTION 2 — Category Spending Bar Chart Card
                item {
                    val categories: List<ExpenseCategoryDto> = appViewModel.categoryBudgetsFromApi.value
                     if (categories.isNotEmpty()) {
                        HomeStyleCard(modifier = Modifier.fillMaxWidth(), shapeRadius = 16.dp) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(text = "Category spending vs budget", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MainText)
                                Spacer(modifier = Modifier.height(12.dp))

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    categories.forEach { cat ->
                                        val progress = if (cat.budget > 0) (cat.spent.toFloat() / cat.budget.toFloat()).coerceIn(0f, 1f) else 1f
                                        val barColor = when {
                                            progress < 0.5f -> Color(0xFF4CAF50)
                                            progress < 0.8f -> Color(0xFF4CAF50)
                                            progress < 1.0f -> Color(0xFFFF9800)
                                            else -> Color(0xFFF44336)
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                            Text(text = cat.name, fontSize = 11.sp, color = MainText, modifier = Modifier.width(80.dp), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)

                                            Spacer(modifier = Modifier.width(8.dp))

                                            // progress bar
                                            LinearProgressIndicator(
                                                progress = progress,
                                                color = barColor,
                                                trackColor = Color(0xFFF0F0F0),
                                                modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                                            )

                                            Spacer(modifier = Modifier.width(8.dp))

                                            Text(text = "${(progress * 100).toInt()}%", fontSize = 11.sp, color = barColor, modifier = Modifier.width(30.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)

                                            Spacer(modifier = Modifier.width(8.dp))

                                            Text(text = "${formatAmount(cat.spent.toDouble())}/${formatAmount(cat.budget.toDouble())}", fontSize = 10.sp, color = Color(0xFF9E9E9E), modifier = Modifier.width(64.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                         }
                                     }
                                 }
                             }
                         }
                     }
                 }

                item { Spacer(modifier = Modifier.height(14.dp)) }

                // SECTION 3 — Next Month Forecast Card
                item {
                    val categories: List<ExpenseCategoryDto> = appViewModel.categoryBudgetsFromApi.value
                     HomeStyleCard(modifier = Modifier.fillMaxWidth(), shapeRadius = 16.dp) {
                         Column(modifier = Modifier.fillMaxWidth()) {
                             Text(text = "Next month forecast", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MainText)
                             Spacer(modifier = Modifier.height(12.dp))

                             categories.forEachIndexed { index, cat ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    // Icon box
                                    Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(
                                        // simple trend: predicted < budget -> decreasing, > budget -> increasing, else stable
                                        run {
                                            val predicted = (cat.budget * 0.95f).toInt()
                                            when {
                                                predicted < cat.budget -> Color(0xFFE8F5E9)
                                                predicted > cat.budget -> Color(0xFFFFF3E0)
                                                else -> Color(0xFFE3F2FD)
                                            }
                                        }
                                    ), contentAlignment = Alignment.Center) {
                                        Text(text = cat.icon, fontSize = 15.sp)
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = cat.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MainText)
                                        Text(text = "Current: Rs ${formatAmount(cat.budget.toDouble())}", fontSize = 11.sp, color = Color(0xFF6B7280))
                                    }

                                    // Right predicted column
                                    Column(horizontalAlignment = Alignment.End) {
                                        val predicted = (cat.budget * 0.95f).toInt()
                                        val predColor = when {
                                            predicted < cat.budget -> Color(0xFF2E7D32)
                                            predicted > cat.budget -> Color(0xFFC62828)
                                            else -> Color(0xFF1565C0)
                                        }

                                        Text(text = "Rs ${formatAmount(predicted.toDouble())}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = predColor)
                                        Spacer(modifier = Modifier.height(6.dp))

                                        // Badge
                                        val (badgeText, badgeBg, badgeTextColor) = when {
                                            predicted < cat.budget -> Triple("↓ Optimize", Color(0xFFE8F5E9), Color(0xFF2E7D32))
                                            predicted > cat.budget -> Triple("↑ Increasing", Color(0xFFFFEBEE), Color(0xFFC62828))
                                            else -> Triple("→ Stable", Color(0xFFE3F2FD), Color(0xFF1565C0))
                                        }

                                        Box(modifier = Modifier.background(badgeBg, RoundedCornerShape(10.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                            Text(text = badgeText, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = badgeTextColor)
                                        }
                                    }
                                }

                                if (index < categories.size - 1) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 0.5.dp)
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(14.dp)) }

                // SECTION 4 — Smart Tips (restyled)
                item {
                    HomeStyleCard(modifier = Modifier.fillMaxWidth(), shapeRadius = 16.dp) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(text = "Smart tips", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MainText)
                            Spacer(modifier = Modifier.height(12.dp))

                            val tips = listOf(
                                Pair("🧾", Pair("Log expenses regularly", "Consistently adding expenses helps FamFin AI give better predictions and alerts about overspending.")),
                                Pair("🎯", Pair("Prioritise essentials", "Try to keep Food, Bills, and Education within their budgets before spending on Entertainment or Shopping.")),
                                Pair("📉", Pair("Spot patterns", "If a category is overspent every month, adjust its budget or change habits in that area."))
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                tips.forEach { tip ->
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFFF8E1)), contentAlignment = Alignment.Center) {
                                            Text(text = tip.first, fontSize = 18.sp)
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = tip.second.first, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MainText)
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(text = tip.second.second, fontSize = 12.sp, color = Color(0xFF6B7280), lineHeight = 18.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }
}

// -------------------------------------------------------------
// Card helper matching Home screen (white cards)
// -------------------------------------------------------------
@Composable
fun HomeStyleCard(modifier: Modifier = Modifier, shapeRadius: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = CardBg),
        shape = RoundedCornerShape(shapeRadius),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

// -------------------------------------------------------------
// SECTION 1 — MONTHLY BUDGET OVERVIEW (gradient card like Home)
// -------------------------------------------------------------
@Composable
fun BudgetDonutCard(totalBudget: Double, totalSpent: Double, animateOnAppear: Boolean = true) {
    val budgetFloat = totalBudget.toFloat().coerceAtLeast(0f)
    val spentFloat = totalSpent.toFloat().coerceAtLeast(0f)
    val percentage = if (budgetFloat > 0f) spentFloat / budgetFloat else 0f

    val animatedPercentage = remember { Animatable(0f) }
    val animatedSpent = remember { Animatable(0f) }
    LaunchedEffect(animateOnAppear, budgetFloat, spentFloat) {
        if (animateOnAppear) {
            animatedPercentage.animateTo(targetValue = percentage.coerceIn(0f, 2f), animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing))
            animatedSpent.animateTo(targetValue = spentFloat, animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing))
        } else {
            animatedPercentage.snapTo(percentage.coerceIn(0f,2f))
            animatedSpent.snapTo(spentFloat)
        }
    }

    // Gradient card like Home (rounded 20dp)
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
        Box(modifier = Modifier
            .background(brush = Brush.linearGradient(colors = listOf(PrimaryBlue, TealGreen), tileMode = TileMode.Clamp))
            .padding(20.dp)) {

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(text = "Monthly Budget Overview", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.padding(bottom = 12.dp))

                // Donut
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val size = 200.dp
                    Canvas(modifier = Modifier.size(size)) {
                        val stroke = 16.dp.toPx()
                        val diameter = size.toPx() - stroke
                        val topLeft = Offset(stroke / 2, stroke / 2)
                        val chartSize = Size(diameter, diameter)

                        // Remaining arc
                        drawArc(color = Color.White.copy(alpha = 0.25f), startAngle = -90f, sweepAngle = 360f, useCenter = false, topLeft = topLeft, size = chartSize, style = Stroke(width = stroke, cap = StrokeCap.Round))

                        // Used arc (white)
                        drawArc(color = Color.White, startAngle = -90f, sweepAngle = 360f * animatedPercentage.value.coerceAtMost(1.0f), useCenter = false, topLeft = topLeft, size = chartSize, style = Stroke(width = stroke, cap = StrokeCap.Round))
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Rs. ${formatAmount(animatedSpent.value.toDouble())}", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(text = "spent this month", fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(text = "Budget", fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
                        Text(text = "Rs. ${formatAmount(totalBudget)}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(text = "Remaining", fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
                        val rem = totalBudget - totalSpent
                        Text(text = "Rs. ${formatAmount(rem.coerceAtLeast(0.0))}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val percentInt = (animatedPercentage.value * 100f).coerceIn(0f,100f).roundToInt()
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.25f))) {
                        Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(percentInt / 100f).background(Color.White))
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(text = "${percentInt}% used", fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
                }
            }
        }
    }
}

// -------------------------------------------------------------
// SECTION 2 — SPENDING VS BUDGET (white card)
// -------------------------------------------------------------
@Composable
fun SpendingVsBudgetCard(totalBudget: Double, totalSpent: Double, usedRatio: Double) {
    HomeStyleCard(modifier = Modifier.fillMaxWidth(), shapeRadius = 16.dp) {
        Column {
            Text(text = "Spending vs Budget", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MainText)
            Spacer(modifier = Modifier.height(12.dp))

            // Row 1
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text = "This Month", fontSize = 14.sp, color = SubtitleText, modifier = Modifier.weight(1f))
                Text(text = "Rs. ${formatAmount(totalSpent)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MainText, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Surface(color = Color(0xFFE3F2FD), shape = RoundedCornerShape(20.dp)) { Text(text = "${(usedRatio*100).roundToInt()}% of budget", fontSize = 12.sp, color = PrimaryBlue, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Row 2
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Budget", fontSize = 14.sp, color = SubtitleText, modifier = Modifier.weight(1f))
                Text(text = "Rs. ${formatAmount(totalBudget)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MainText, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Surface(color = Color(0xFFE8F5E9), shape = RoundedCornerShape(20.dp)) { Text(text = "${(100 - (usedRatio*100)).roundToInt()}% remaining", fontSize = 12.sp, color = Color(0xFF2E7D32), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
            }
        }
    }
}

// -------------------------------------------------------------
// SECTION 3 — CATEGORY INSIGHT CARD (white cards)
// -------------------------------------------------------------
@Composable
fun CategoryInsightCard(icon: String, title: String, description: String, type: String = "ontrack") {
    HomeStyleCard(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), shapeRadius = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val (bg, iconColor) = when (type) {
                "highest" -> Pair(Color(0xFFFFEBEE), ExpenseRed)
                "low" -> Pair(Color(0xFFE8F5E9), IncomeGreen)
                else -> Pair(Color(0xFFE3F2FD), PrimaryBlue)
            }

            Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) { Text(text = icon, fontSize = 20.sp, color = iconColor) }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MainText)
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = description, fontSize = 13.sp, color = SubtitleText, softWrap = true)
            }
        }
    }
}

// -------------------------------------------------------------
// SECTION 4 — HORIZONTAL CATEGORY CARDS
// -------------------------------------------------------------
@Composable
fun InsightsCategoryScrollCard(
    modifier: Modifier = Modifier,
    icon: String,
    name: String,
    current: String,
    predicted: String,
    percentChange: Int?,
    accent: Color
) {
    // Card must be fixed width 170dp, white background, radius 16dp, elevation 2dp, clip = true
    Card(
        modifier = modifier
            .width(170.dp)
            .clip(RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // ROW 1 — Icon + Category name + Percentage badge
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                    // inner icon size ~28dp
                    Text(text = icon, fontSize = 18.sp)
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MainText,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )

                val pctText = percentChange?.let { if (it < 0) "↓ ${kotlin.math.abs(it)}%" else "↑ ${it}%" } ?: "↓ 0%"
                Text(
                    text = pctText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if ((percentChange ?: 0) < 0) IncomeGreen else ExpenseRed,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }

            // ROW 2 — Current amount (single line)
            Text(text = "Current: $current", fontSize = 13.sp, color = SubtitleText, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)

            // ROW 3 — Predicted amount (single line, bold, color depends)
            val parsedCurrent = current.replace(Regex("[^\\d.]"), "").toDoubleOrNull() ?: Double.NaN
            val parsedPredicted = predicted.replace(Regex("[^\\d.]"), "").toDoubleOrNull() ?: Double.NaN
            val predictedColor = when {
                !parsedPredicted.isNaN() && !parsedCurrent.isNaN() && parsedPredicted < parsedCurrent -> IncomeGreen
                !parsedPredicted.isNaN() && !parsedCurrent.isNaN() && parsedPredicted > parsedCurrent -> ExpenseRed
                else -> MainText
            }
            Text(text = "Predicted: $predicted", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = predictedColor, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)

            // ROW 4 — Status pill button (fills width)
            val statusType = if (percentChange == null) "On Track" else if (percentChange > 0) "Increase" else if (percentChange < 0) "Optimize" else "On Track"
            val (pillBg, pillTextColor) = when (statusType) {
                "Optimize" -> Pair(Color(0xFFE8F5E9), Color(0xFF2E7D32))
                "Increase" -> Pair(Color(0xFFFFF3E0), Color(0xFFE65100))
                else -> Pair(Color(0xFFE3F2FD), PrimaryBlue)
            }

            Box(modifier = Modifier
                .fillMaxWidth()
                .background(pillBg, RoundedCornerShape(20.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp), contentAlignment = Alignment.CenterStart) {
                Text(text = statusType, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pillTextColor)
            }
        }
    }
}

// -------------------------------------------------------------
// SECTION 5 — SMART TIP CARD (white cards)
// -------------------------------------------------------------
@Composable
fun SmartTipCard(icon: String, title: String, description: String) {
    HomeStyleCard(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), shapeRadius = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFFFF8E1)), contentAlignment = Alignment.Center) { Text(text = icon, fontSize = 20.sp, color = YellowGold) }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MainText)
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = description, fontSize = 13.sp, color = SubtitleText, softWrap = true)
            }
        }
    }
}
