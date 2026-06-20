package com.tfdev.easyfamilykata.ui.screens

import android.util.Patterns
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.network.LoginRequest
import kotlinx.coroutines.launch

import com.tfdev.easyfamilykata.R


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onNavigateToSignup: () -> Unit,
    onHeadLogin: () -> Unit,
    onMemberLogin: (String) -> Unit,
    onNavigateToForgotPassword: () -> Unit,
    onBeforeLoginSuccess: (() -> Unit)? = null
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(120.dp))

            Image(
                painter = painterResource(id = R.drawable.app_splash),
                contentDescription = "FamFin AI logo",
                modifier = Modifier.size(80.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "Log In",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF004e7a),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(40.dp))

            // 🔹 Email field
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                placeholder = { Text("Enter Email") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 🔹 Password field
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                placeholder = { Text("Enter Password") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp),
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) {
                                Icons.Filled.Visibility
                            } else {
                                Icons.Filled.VisibilityOff
                            },
                            contentDescription = null
                        )
                    }
                },
                singleLine = true
            )

            // 🔹 "Forgot password?" → navigate to dedicated flow
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onNavigateToForgotPassword) {
                    Text(
                        text = "Forgot password?",
                        fontSize = 13.sp,
                        color = Color(0xFF004e7a),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 🔹 LOGIN BUTTON
            Button(
                onClick = {
                    val trimmedEmail = email.trim()

                    when {
                        trimmedEmail.isBlank() || password.isBlank() -> {
                            errorMessage = "Please fill in all fields."
                        }

                        !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() -> {
                            errorMessage = "Please enter a valid email address."
                        }

                        password.length < 5 -> {
                            errorMessage = "Password must be at least 5 characters."
                        }

                        else -> {
                            errorMessage = ""
                            isLoading = true

                            coroutineScope.launch {
                                try {
                                    val response = ApiClient.authApi.login(
                                        LoginRequest(
                                            email = trimmedEmail,
                                            password = password
                                        )
                                    )

                                    if (!response.isSuccessful) {
                                        // Could parse error body here, but keep it simple for now
                                        errorMessage = "Login failed. Please check your email or password."
                                        isLoading = false
                                        return@launch
                                    }

                                    val body = response.body()
                                    if (body == null || !body.status) {
                                        errorMessage = body?.message ?: "Login failed. Please try again."
                                        isLoading = false
                                        return@launch
                                    }

                                    val user = body.user
                                    val backendRole = user.role.lowercase()

                                    // Save in session
                                    UserSession.role = backendRole
                                    UserSession.userId = user.id.toString()
                                    UserSession.fullName = user.full_name
                                    UserSession.email = user.email
                                    UserSession.familyCode = user.family_code
                                    UserSession.token = body.token

                                    // Persist session to SharedPreferences so the user stays logged in
                                    try {
                                        val prefs = context.getSharedPreferences("famfin_prefs", Context.MODE_PRIVATE)
                                        prefs.edit()
                                            .putString("token", body.token)
                                            .putString("role", backendRole)
                                            .putString("userId", user.id.toString())
                                            .putString("fullName", user.full_name)
                                            .putString("email", user.email)
                                            .putString("familyCode", user.family_code)
                                            .apply()
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }

                                    isLoading = false

                                    // Inform caller so shared ViewModel can clear previous-session state
                                    onBeforeLoginSuccess?.invoke()

                                    // Navigate based on backend role
                                    when (backendRole) {
                                        "head" -> onHeadLogin()
                                        "member" -> onMemberLogin(user.id.toString())
                                        else -> {
                                            errorMessage = "Unknown role: ${user.role}"
                                        }
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    errorMessage = "Network error. Please try again."
                                    isLoading = false
                                }
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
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
                        text = "Log In",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            if (errorMessage.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorMessage,
                    color = Color.Red,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // 🔹 Signup link
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Don't have an account? ", fontSize = 14.sp, color = Color.Gray)
                TextButton(onClick = onNavigateToSignup) {
                    Text(
                        "Sign up",
                        fontSize = 14.sp,
                        color = Color(0xFF004e7a),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// (RoleButton unchanged – you can still reuse if needed)
@Composable
fun RoleButton(title: String, selected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.height(50.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Color(0xFF004e7a) else Color(0xFFE5E7EB),
            contentColor = if (selected) Color.White else Color.Black
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

object UserSession {
    var role: String = "head"
    var userId: String? = null
    var fullName: String? = null
    var email: String? = null
    var familyCode: String? = null
    var token: String? = null

    // Helper to reset session on logout
    fun clear() {
        role = "head"
        userId = null
        fullName = null
        email = null
        familyCode = null
        token = null

        // Clear stored prefs
        try {
            // Note: LocalContext cannot be used here; prefer to clear at logout caller.
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
