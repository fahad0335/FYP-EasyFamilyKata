package com.tfdev.easyfamilykata.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tfdev.easyfamilykata.network.DemoMode
import com.tfdev.easyfamilykata.AppViewModel
import com.tfdev.easyfamilykata.ui.screens.*


// single composable import kept above; removed duplicate
object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val BUDGET = "budget"
    const val INSIGHTS = "insights"
    const val FAMILY = "family"

    const val FAMILY_APPROVAL = "family_approval"
    const val AI_ASSISTANT = "ai_assistant"
    const val ACCOUNT = "account"

    const val MEMBER_DETAILS = "member_details"
    const val FAQ = "faq"

    // Member-only expenses screen
    const val MY_EXPENSES = "my_expenses"

    // New routes for setup flow accessible from Dashboard
    const val MONTHLY_SETUP = "monthly_setup"
    const val SET_CATEGORY_BUDGET = "set_category_budget"

    // New: separate menu screen (hamburger)
    const val MENU = "menu"

}

@Composable
fun MainNavigation(onLogout: () -> Unit, appViewModel: AppViewModel) {

    val navController = rememberNavController()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route

    val memberMode = UserSession.role == "member"
    val startDestination = if (memberMode) AppRoutes.MY_EXPENSES else AppRoutes.DASHBOARD
    val demo = DemoMode.api != null
    val editMonthlySetup: () -> Unit = {
        navController.navigate("${AppRoutes.MONTHLY_SETUP}?monthlyOnly=true")
    }

    // Use startsWith checks to handle routes that include query parameters
    val selectedTab = when {
        currentRoute?.startsWith(AppRoutes.DASHBOARD) == true -> 0
        currentRoute?.startsWith(AppRoutes.BUDGET) == true -> 1
        currentRoute?.startsWith(AppRoutes.INSIGHTS) == true -> 2
        currentRoute?.startsWith(AppRoutes.FAMILY) == true -> 3
        currentRoute?.startsWith(AppRoutes.AI_ASSISTANT) == true -> 4
        else -> 0
    }

    val page = currentRoute?.substringBefore('?')
    val monthlyPage = page in listOf(AppRoutes.DASHBOARD, AppRoutes.MY_EXPENSES, AppRoutes.FAMILY,
        AppRoutes.BUDGET, AppRoutes.INSIGHTS, AppRoutes.AI_ASSISTANT)
    LaunchedEffect(page, appViewModel.currentMonth.value, appViewModel.currentYear.value) {
        if (monthlyPage && (!memberMode || page == AppRoutes.INSIGHTS)) {
            UserSession.token?.let { appViewModel.fetchFamilySummary("Bearer $it") }
        }
    }

    Scaffold(
        topBar = {
            if (demo) {
                Surface(color = Color(0xFFE0F2ED)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Text("Offline demo", modifier = Modifier.weight(1f), color = Color(0xFF004E7A))
                        TextButton(onClick = onLogout) { Text("Exit demo") }
                    }
                }
            } else if (monthlyPage) {
                ReportingPeriod(appViewModel)
            }
        },
        bottomBar = {
            if (!memberMode && currentRoute != AppRoutes.ACCOUNT) {
                NavigationBar(
                    modifier = Modifier
                        .height(90.dp)
                        // ✅ This pushes the bottom bar above the system nav buttons
                        .navigationBarsPadding(),
                    containerColor = Color.White,
                    tonalElevation = 8.dp
                ) {

                    val tabs = listOf(
                        TabItem("Home", Icons.Default.Home, AppRoutes.DASHBOARD),
                        TabItem("Budget", Icons.Default.AccountBalanceWallet, AppRoutes.BUDGET),
                        TabItem("Insights", Icons.Default.Lightbulb, AppRoutes.INSIGHTS),
                        TabItem("Family", Icons.Default.FamilyRestroom, AppRoutes.FAMILY),
                        TabItem("Helper", Icons.AutoMirrored.Filled.Chat, AppRoutes.AI_ASSISTANT)
                    )

                    tabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(AppRoutes.DASHBOARD) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.title,
                                    tint = if (selectedTab == index) Color(0xFF004e7a) else Color(
                                        0xFF6B7280
                                    )
                                )
                            },
                            label = {
                                Text(
                                    text = tab.title,
                                    fontSize = 12.sp,
                                    fontWeight = if (selectedTab == index) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selectedTab == index) Color(0xFF004e7a) else Color(
                                        0xFF6B7280
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { paddingValues ->

        Box(modifier = Modifier.padding(paddingValues).consumeWindowInsets(paddingValues)) {

            NavHost(
                navController = navController,
                startDestination = startDestination
            ) {

                // DASHBOARD (HEAD view)
                composable(AppRoutes.DASHBOARD) {
                    DashboardScreen(
                        onEditMonthlySetup = editMonthlySetup,
                        appViewModel = appViewModel,
                        onNavigateToBudget = { scrollToCategories ->
                            navController.navigate(
                                "${AppRoutes.BUDGET}?scrollToCategories=$scrollToCategories"
                            )
                        },

                        onNavigateToInsights = { navController.navigate(AppRoutes.INSIGHTS) },
                        onNavigateToFamily = { navController.navigate(AppRoutes.FAMILY) },
                        onNavigateToAIAssistant = { navController.navigate(AppRoutes.AI_ASSISTANT) },
                        onNavigateToAccount = { navController.navigate(AppRoutes.ACCOUNT) },

                        // NEW: menu actions
                        onOpenMonthlySetup = { navController.navigate(AppRoutes.MONTHLY_SETUP) },

                        // NEW: open separate menu screen
                        onOpenMenu = { navController.navigate(AppRoutes.MENU) },

                        // ✅ THIS IS THE KEY LINE
                        onNavigateToMemberDetails = { memberId ->
                            navController.navigate("${AppRoutes.MEMBER_DETAILS}/$memberId")
                        }
                    )
                }

                // BUDGET
                composable("${AppRoutes.BUDGET}?scrollToCategories={scrollToCategories}") { backStackEntry ->

                    val scrollToCategories =
                        backStackEntry.arguments
                            ?.getString("scrollToCategories")
                            ?.toBoolean() ?: false

                    BudgetScreen(
                        onEditMonthlySetup = editMonthlySetup,
                        appViewModel = appViewModel,
                        onNavigateBack = { navController.popBackStack() },
                        scrollToCategories = scrollToCategories
                    )
                }



                // INSIGHTS
                composable(AppRoutes.INSIGHTS) {
                    InsightsScreen(
                        appViewModel = appViewModel,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                // FAMILY
                composable(AppRoutes.FAMILY) {
                    FamilyScreen(
                        appViewModel = appViewModel,
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToApproval = {
                            navController.navigate(AppRoutes.FAMILY_APPROVAL)
                        },
                        onNavigateToMemberDetails = { memberId ->
                            navController.navigate("${AppRoutes.MEMBER_DETAILS}/$memberId")
                        }
                    )
                }

                // FAMILY APPROVAL
                composable(AppRoutes.FAMILY_APPROVAL) {
                    FamilyApprovalScreen(onNavigateBack = { navController.popBackStack() })
                }

                // MEMBER DETAILS (HEAD view)
                composable("${AppRoutes.MEMBER_DETAILS}/{memberId}") { backStack ->
                    val memberId = backStack.arguments?.getString("memberId") ?: ""
                    MemberDetailsScreen(
                        memberId = memberId,
                        appViewModel = appViewModel,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                // MY EXPENSES (MEMBER view only)
                composable(AppRoutes.MY_EXPENSES) {
                    MyExpensesScreen(appViewModel = appViewModel, onLogout = onLogout,
                        onEditCategories = { navController.navigate("member_categories") },
                        onInsights = { navController.navigate(AppRoutes.INSIGHTS) },
                        onHelper = { navController.navigate(AppRoutes.AI_ASSISTANT) })
                }
                composable("member_categories") {
                    MemberCategoryBudgetScreen(onFinished = { navController.popBackStack() },
                        onBackToLogin = onLogout, appViewModel = appViewModel)
                }

                // AI ASSISTANT
                composable(AppRoutes.AI_ASSISTANT) {
                    val chatViewModel: com.tfdev.easyfamilykata.chat.ChatViewModel = viewModel()
                    chatViewModel.month = appViewModel.currentMonth.value
                    chatViewModel.year = appViewModel.currentYear.value
                    AIAssistantScreen(
                        onNavigateBack = { navController.popBackStack() },
                        chatViewModel = chatViewModel
                    )
                }

                // ACCOUNT
                composable(AppRoutes.ACCOUNT) {
                    AccountScreen(
                        onNavigateBack = { navController.popBackStack() },
                        onLogout = onLogout
                    )
                }

                // NEW: Monthly setup (reusing HeadInitialSetupScreen UI)
                composable("${AppRoutes.MONTHLY_SETUP}?monthlyOnly={monthlyOnly}") { backStackEntry ->
                    // If the caller passed monthlyOnly=true we force monthly-only mode (hide family inputs)
                    val monthlyOnly = backStackEntry.arguments?.getString("monthlyOnly")?.toBoolean() ?: false

                    // Decide whether to show family input fields: show only when there are no members
                    val membersMap by appViewModel.members.collectAsState()
                    val showFamilyInputs = if (monthlyOnly) false else membersMap.isEmpty()

                    HeadInitialSetupScreen(
                        onFinished = { totalIncome, totalBalance, totalMembers, membersRaw ->
                            // Update ViewModel with new totals
                            appViewModel.updateIncome(totalIncome.toDouble())
                            appViewModel.updateTotalBalance(totalBalance.toDouble())

                            // Force a fresh Dashboard recreation so it will re-fetch family summary
                            navController.navigate(AppRoutes.DASHBOARD) {
                                popUpTo(AppRoutes.DASHBOARD) { inclusive = true }
                            }
                        },
                        showFamilyInputs = showFamilyInputs,
                        appViewModel = appViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                // NEW: Set category budgets (reuse existing screen)
                composable(AppRoutes.SET_CATEGORY_BUDGET) {
                    SetCategoryBudgetScreen(
                        onFinished = {
                            navController.navigate(AppRoutes.DASHBOARD) {
                                popUpTo(AppRoutes.DASHBOARD) { inclusive = true }
                            }
                        },
                        onBackToLogin = onLogout,
                        onBack = { navController.popBackStack() },
                        appViewModel = appViewModel
                    )
                }

                // NEW: Menu screen (separate screen shown when hamburger clicked)
                composable(AppRoutes.MENU) {
                    MenuScreen(
                        onMonthlySetup = {
                            // When opening Monthly Setup from the hamburger menu we force monthly-only mode
                            navController.navigate("${AppRoutes.MONTHLY_SETUP}?monthlyOnly=true")
                        },
                        onSetCategoryBudgets = {
                            navController.navigate(AppRoutes.SET_CATEGORY_BUDGET)
                        },
                        onFaq = {
                            navController.navigate(AppRoutes.FAQ)
                        },
                        onLogout = onLogout,
                        onBack = { navController.popBackStack() }
                    )
                }

                // FAQ screen
                composable(AppRoutes.FAQ) {
                    FAQScreen(onNavigateBack = { navController.popBackStack() })
                }
            }
        }
    }
}

data class TabItem(
    val title: String,
    val icon: ImageVector,
    val route: String
)
