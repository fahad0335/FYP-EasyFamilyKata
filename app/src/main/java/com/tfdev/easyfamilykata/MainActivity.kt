package com.tfdev.easyfamilykata

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.ui.navigation.MainNavigation
import com.tfdev.easyfamilykata.ui.screens.*
import com.tfdev.easyfamilykata.ui.theme.FamFinAITheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        ApiClient.initialize(applicationContext)
        setContent {
            var ready by remember { mutableStateOf(UserSession.token != null) }
            LaunchedEffect(Unit) {
                if (!ready) UserSession.restore(applicationContext)
                ready = true
            }
            FamFinAITheme { if (ready) FamFinAIApp() }
        }
    }
}

@Composable
fun FamFinAIApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val model: AppViewModel = viewModel()
    var screen by rememberSaveable {
        mutableStateOf(if (UserSession.token.isNullOrBlank()) "splash" else "main")
    }
    val logout: () -> Unit = {
        model.clearAllData()
        UserSession.signOut(context)
        screen = "login"
    }

    DisposableEffect(Unit) {
        ApiClient.onUnauthorized = { header ->
            scope.launch {
                if (header == "Bearer ${UserSession.token}") logout()
            }
        }
        onDispose { ApiClient.onUnauthorized = null }
    }

    // Android may restore a previous screen after a temporary demo or setup session was lost.
    val needsSession = screen in listOf("main", "head_setup", "set_category_budget", "member_category_budget")
    val current = if (needsSession && UserSession.token.isNullOrBlank()) "login" else screen
    val finishSetup: () -> Unit = {
        UserSession.persist(context)
        screen = "main"
    }
    BackHandler(current == "signup" || current == "forgot_password") { screen = "login" }
    BackHandler(current in listOf("head_setup", "member_category_budget", "set_category_budget")) { finishSetup() }
    when (current) {
        "splash" -> SplashScreen(onNavigateToLogin = { screen = "login" })
        "login" -> LoginScreen(
            onNavigateToSignup = { screen = "signup" },
            onLogin = { screen = "main" },
            onNavigateToForgotPassword = { screen = "forgot_password" }
        )
        "signup" -> SignupScreen(
            onNavigateToLogin = { screen = "login" },
            onNavigateToDashboard = { screen = "head_setup" },
            onNavigateToMemberCategorySetup = { screen = "member_category_budget" }
        )
        "head_setup" -> HeadInitialSetupScreen(
            onFinished = { _, _, _, _ -> screen = "set_category_budget" },
            onBack = finishSetup,
            onSkip = finishSetup
        )
        "set_category_budget" -> SetCategoryBudgetScreen(
            onFinished = finishSetup,
            onBack = finishSetup,
            onBackToLogin = logout
        )
        "member_category_budget" -> MemberCategoryBudgetScreen(onFinished = finishSetup, onBackToLogin = logout)
        "forgot_password" -> ForgotPasswordScreen(onBackToLogin = { screen = "login" })
        "main" -> MainNavigation(onLogout = logout, appViewModel = model)
    }
}
