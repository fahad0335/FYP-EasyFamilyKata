package com.tfdev.easyfamilykata

import android.os.Bundle
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.tfdev.easyfamilykata.ui.navigation.MainNavigation
import com.tfdev.easyfamilykata.ui.screens.*
import com.tfdev.easyfamilykata.ui.theme.FamFinAITheme
import com.tfdev.easyfamilykata.network.ApiClient

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setOnExitAnimationListener { provider ->
            provider.remove()
        }
        super.onCreate(savedInstanceState)

        // Restore saved session (if any) so user remains logged in across app restarts
        val prefs = getSharedPreferences("famfin_prefs", Context.MODE_PRIVATE)

        // NOTE: Previously this code cleared saved prefs on startup which disabled persistent login.
        // To enable "remember me" behavior, read stored values and populate UserSession if present.
        try {
            val savedToken = prefs.getString("token", null)
            val savedRole = prefs.getString("role", null)
            val savedUserId = prefs.getString("userId", null)
            val savedFullName = prefs.getString("fullName", null)
            val savedEmail = prefs.getString("email", null)
            val savedFamilyCode = prefs.getString("familyCode", null)

            if (!savedToken.isNullOrBlank()) {
                UserSession.token = savedToken
                UserSession.role = savedRole ?: UserSession.role
                UserSession.userId = savedUserId
                UserSession.fullName = savedFullName
                UserSession.email = savedEmail
                UserSession.familyCode = savedFamilyCode
                android.util.Log.d("MAIN_STARTUP", "Restored saved session for ${UserSession.fullName}")
            } else {
                android.util.Log.d("MAIN_STARTUP", "No saved session found")
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // For debugging: log whether any saved session existed
        try {
            val afterToken = prefs.getString("token", null)
            val afterName = prefs.getString("fullName", null)
            android.util.Log.d("MAIN_STARTUP", "prefs token=$afterToken fullName=$afterName")
        } catch (_: Exception) { }

        // Determine initial screen. If a session exists, skip splash/login and go to main.
        val initialScreen = if (!UserSession.token.isNullOrBlank()) {
            // If a member, ensure we keep member role and id
            "main"
        } else {
            "splash"
        }

        setContent {
            FamFinAITheme {
                FamFinAIApp(initialScreen)
            }
        }

        // For debugging: when the API detects a 401, just clear saved state and log it.
        // Avoid recreating the activity here because that interrupts the user flow and
        // makes it hard to capture logs when reproducing save failures.
        ApiClient.onUnauthorized = {
            try {
                val prefs2 = getSharedPreferences("famfin_prefs", Context.MODE_PRIVATE)
                prefs2.edit().clear().commit()
            } catch (_: Exception) { }
            UserSession.clear()
            android.util.Log.w("API_HTTP", "Received 401 — cleared saved session (debug mode).")
            // Note: do not recreate() automatically here during debugging.
        }
    }
}

@Composable
fun FamFinAIApp(initialScreen: String = "splash") {
    var currentScreen by remember { mutableStateOf(initialScreen) }

    // for passing email from OTP screen to reset-password screen
    var resetEmailForPassword by remember { mutableStateOf<String?>(null) }

    when (currentScreen) {

        // ✅ Splash
        "splash" -> SplashScreen(
            onNavigateToLogin = { currentScreen = "login" }
        )

        // ✅ Login
        "login" -> LoginScreen(
            onNavigateToSignup = { currentScreen = "signup" },

            // HEAD LOGIN → full dashboard mode
            onHeadLogin = {
                // make sure role is correct
                UserSession.role = "head"
                currentScreen = "main"
            },

            // ✅ MEMBER LOGIN → should land in MyExpenses via MainNavigation startDestination
            onMemberLogin = { memberId ->
                UserSession.role = "member"
                UserSession.userId = memberId   // IMPORTANT for startDestination
                currentScreen = "main"
            },

            onNavigateToForgotPassword = {
                currentScreen = "forgot_password"
            }
        )

        // ✅ Signup
        "signup" -> SignupScreen(
            onNavigateToLogin = { currentScreen = "login" },

            // HEAD signup success → go to HeadInitialSetup (so user fills family/monthly setup)
            onNavigateToDashboard = {
                currentScreen = "head_setup"
            },

            // ✅ MEMBER signup success → go to Member category budget screen
            onNavigateToMemberCategorySetup = {
                currentScreen = "member_category_budget"
            }
        )

        // ✅ Head Setup after head signup (kept for backward compatibility but not used by signup)
        "head_setup" -> HeadInitialSetupScreen(
            onFinished = { totalIncome, totalBalance, totalMembers, membersRaw ->
                currentScreen = "set_category_budget"
            }
        )

        // ✅ Head sets category budgets
        "set_category_budget" -> SetCategoryBudgetScreen(
            onFinished = {
                currentScreen = "main"
            },
            onBackToLogin = {
                currentScreen = "login"
            }
        )

        // ✅ NEW: Member sets category budgets after member signup
        "member_category_budget" -> MemberCategoryBudgetScreen(
            onFinished = {
                // after member saves budgets → go to login
                currentScreen = "login"
            },
            onBackToLogin = {
                currentScreen = "login"
            }
        )

        // ✅ Forgot Password – Email + OTP
        "forgot_password" -> ForgotPasswordEmailOtpScreen(
            onBackToLogin = { currentScreen = "login" },
            onOtpVerified = { email ->
                resetEmailForPassword = email
                currentScreen = "reset_password"
            }
        )

        // ✅ Reset Password – New password
        "reset_password" -> ResetPasswordScreen(
            email = resetEmailForPassword,
            onBackToLogin = {
                currentScreen = "login"
            }
        )

        // ✅ Main app (NavHost inside MainNavigation)
        "main" -> MainNavigation(
            onNavigateToSignup = {
                currentScreen = "signup"
            }
        )
    }
}


// ...existing code... (LoginScreen and other composables remain in their files)
