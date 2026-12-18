package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.tfdev.easyfamilykata.network.DemoMode
import androidx.compose.ui.platform.testTag
import android.util.Patterns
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
    onLogin: () -> Unit,
    onNavigateToForgotPassword: () -> Unit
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
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(28.dp))

            Image(
                painter = painterResource(id = R.drawable.app_splash),
                contentDescription = "EasyFamilyKata logo",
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

            Spacer(modifier = Modifier.height(8.dp))
            Text("Accounts on this phone only", fontSize = 14.sp, color = Color(0xFF526573))
            Spacer(modifier = Modifier.height(20.dp))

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
                TextButton(onClick = onNavigateToForgotPassword, enabled = !isLoading) {
                    Text(
                        text = "Forgot password?",
                        fontSize = 13.sp,
                        color = Color(0xFF004e7a),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Login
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

                        password.length < 6 -> {
                            errorMessage = "Password must be at least 6 characters."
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
                                        errorMessage = response.message()
                                        isLoading = false
                                        return@launch
                                    }

                                    val body = response.body()
                                    if (body == null || !body.status) {
                                        errorMessage = body?.message ?: "Login failed. Please try again."
                                        isLoading = false
                                        return@launch
                                    }

                                    if (!UserSession.start(body.user, body.token)) {
                                        errorMessage = "This local account could not be opened."
                                        isLoading = false
                                        return@launch
                                    }
                                    UserSession.persist(context)
                                    isLoading = false
                                    onLogin()
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    errorMessage = "Could not read the local account. Please try again."
                                    isLoading = false
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("sign-in")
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
                TextButton(onClick = onNavigateToSignup, enabled = !isLoading) {
                    Text(
                        "Sign up",
                        fontSize = 14.sp,
                        color = Color(0xFF004e7a),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (DemoMode.available) {
                Text("Offline demo · Sample data resets on exit", fontSize = 13.sp, color = Color.DarkGray)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("head" to "Family head", "member" to "Member").forEach { (role, label) ->
                        OutlinedButton(
                            enabled = !isLoading,
                            onClick = {
                                val user = DemoMode.start(role)
                                if (UserSession.start(user, "offline-demo")) onLogin()
                            }
                        ) { Text(label) }
                    }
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

