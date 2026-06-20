package com.tfdev.easyfamilykata.ui.screens

import android.util.Patterns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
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
import com.tfdev.easyfamilykata.network.SendCodeRequest
import com.tfdev.easyfamilykata.network.VerifyCodeRequest
import com.tfdev.easyfamilykata.network.ResetPasswordRequest
import kotlinx.coroutines.launch

import com.tfdev.easyfamilykata.R

// =====================================================================
// SCREEN 1: Email + OTP (same screen)
// =====================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForgotPasswordEmailOtpScreen(
    onBackToLogin: () -> Unit,
    onOtpVerified: (String) -> Unit      // we pass email forward
) {
    var email by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var infoMessage by remember { mutableStateOf("") }

    // when true → OTP area becomes visible
    var otpSent by remember { mutableStateOf(false) }

    // 6 small boxes for OTP
    val otpDigits = remember { mutableStateListOf("", "", "", "", "", "") }

    val coroutineScope = rememberCoroutineScope()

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

            Spacer(modifier = Modifier.height(80.dp))

            // Logo
            Image(
                painter = painterResource(id = R.drawable.famfin_logo1),
                contentDescription = "FamFin AI logo",
                modifier = Modifier.size(70.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Title
            Text(
                text = "Forgot Password",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF004e7a),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Enter your registered email. We’ll send you a verification code (OTP).",
                fontSize = 13.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(28.dp))

            // ----------------------------------------------------
            // EMAIL FIELD
            // ----------------------------------------------------
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                placeholder = { Text("Enter Email") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(65.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(18.dp))

            // ----------------------------------------------------
            // INFO / ERROR MESSAGES
            // ----------------------------------------------------
            if (infoMessage.isNotEmpty()) {
                Text(
                    text = infoMessage,
                    fontSize = 13.sp,
                    color = Color(0xFF059669),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (errorMessage.isNotEmpty()) {
                Text(
                    text = errorMessage,
                    fontSize = 13.sp,
                    color = Color.Red,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // ----------------------------------------------------
            // OTP SECTION (only visible after email is accepted)
            // ----------------------------------------------------
            if (otpSent) {
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Enter the 6-digit OTP sent to your email.",
                    fontSize = 13.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    otpDigits.forEachIndexed { index, value ->
                        OutlinedTextField(
                            value = value,
                            onValueChange = { input ->
                                // only digits, max 1
                                val filtered = input.filter { it.isDigit() }.take(1)
                                otpDigits[index] = filtered
                            },
                            modifier = Modifier
                                .width(44.dp)
                                .height(55.dp),
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(
                                fontSize = 20.sp,
                                textAlign = TextAlign.Center
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // ----------------------------------------------------
            // MAIN BUTTON (Send OTP / Verify OTP)
            // ----------------------------------------------------
            Button(
                onClick = {
                    val trimmedEmail = email.trim()

                    if (!otpSent) {
                        // First step: SEND OTP  → POST /auth/send-code
                        when {
                            trimmedEmail.isBlank() -> {
                                errorMessage = "Please enter your email."
                            }
                            !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() -> {
                                errorMessage = "Please enter a valid email address."
                            }
                            else -> {
                                errorMessage = ""
                                infoMessage = ""
                                isLoading = true

                                coroutineScope.launch {
                                    try {
                                        val response = ApiClient.authApi.sendCode(
                                            SendCodeRequest(email = trimmedEmail)
                                        )

                                        if (!response.isSuccessful) {
                                            errorMessage = "Failed to send code. Please try again."
                                            isLoading = false
                                            return@launch
                                        }

                                        val body = response.body()
                                        if (body == null || !body.status) {
                                            errorMessage = body?.message ?: "Failed to send code."
                                            isLoading = false
                                            return@launch
                                        }

                                        // success
                                        otpSent = true
                                        infoMessage = body.message
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                        errorMessage = "Network error. Please try again."
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            }
                        }
                    } else {
                        // Second step: VERIFY OTP → POST /auth/verify-code
                        val otp = otpDigits.joinToString("")

                        when {
                            otp.length != 6 -> {
                                errorMessage = "Please enter the full 6-digit OTP."
                            }
                            else -> {
                                errorMessage = ""
                                infoMessage = ""
                                isLoading = true

                                coroutineScope.launch {
                                    try {
                                        val response = ApiClient.authApi.verifyCode(
                                            VerifyCodeRequest(
                                                email = trimmedEmail,
                                                otp = otp
                                            )
                                        )

                                        if (!response.isSuccessful) {
                                            errorMessage = "Invalid or expired code. Please try again."
                                            isLoading = false
                                            return@launch
                                        }

                                        val body = response.body()
                                        if (body == null || !body.status) {
                                            errorMessage = body?.message
                                                ?: "Invalid or expired code. Please try again."
                                            isLoading = false
                                            return@launch
                                        }

                                        // OTP verified → go to ResetPasswordScreen
                                        onOtpVerified(trimmedEmail)
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                        errorMessage = "Network error. Please try again."
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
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
                        text = if (!otpSent) "Send OTP" else "Verify OTP",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(onClick = onBackToLogin) {
                Text(
                    text = "Back to Login",
                    fontSize = 14.sp,
                    color = Color(0xFF004e7a),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

// =====================================================================
// SCREEN 2: New Password
// =====================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResetPasswordScreen(
    email: String?,                // email from previous screen
    onBackToLogin: () -> Unit
) {
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var newPasswordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var infoMessage by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()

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
            Spacer(modifier = Modifier.height(80.dp))

            Image(
                painter = painterResource(id = R.drawable.famfin_logo1),
                contentDescription = "FamFin AI logo",
                modifier = Modifier.size(70.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "Reset Password",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF004e7a),
                textAlign = TextAlign.Center
            )

            if (!email.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "For account: $email",
                    fontSize = 13.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // New password
            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = { Text("New Password") },
                placeholder = { Text("Enter new password") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(65.dp),
                visualTransformation = if (newPasswordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                        Icon(
                            imageVector = if (newPasswordVisible) {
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

            Spacer(modifier = Modifier.height(16.dp))

            // Confirm password
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text("Confirm Password") },
                placeholder = { Text("Re-enter new password") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(65.dp),
                visualTransformation = if (confirmPasswordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                        Icon(
                            imageVector = if (confirmPasswordVisible) {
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

            Spacer(modifier = Modifier.height(20.dp))

            if (infoMessage.isNotEmpty()) {
                Text(
                    text = infoMessage,
                    fontSize = 13.sp,
                    color = Color(0xFF059669),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (errorMessage.isNotEmpty()) {
                Text(
                    text = errorMessage,
                    fontSize = 13.sp,
                    color = Color.Red,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Button(
                onClick = {
                    when {
                        newPassword.isBlank() || confirmPassword.isBlank() -> {
                            errorMessage = "Please fill in both password fields."
                        }
                        newPassword.length < 6 -> {
                            errorMessage = "Password must be at least 6 characters."
                        }
                        newPassword != confirmPassword -> {
                            errorMessage = "Passwords do not match."
                        }
                        email.isNullOrBlank() -> {
                            errorMessage = "Email missing. Please restart the reset process."
                        }
                        else -> {
                            errorMessage = ""
                            infoMessage = ""
                            isLoading = true

                            val trimmedEmail = email.trim()

                            coroutineScope.launch {
                                try {
                                    val response = ApiClient.authApi.resetPassword(
                                        ResetPasswordRequest(
                                            email = trimmedEmail,
                                            new_password = newPassword
                                        )
                                    )

                                    if (!response.isSuccessful) {
                                        errorMessage = "Failed to reset password. Please try again."
                                        isLoading = false
                                        return@launch
                                    }

                                    val body = response.body()
                                    if (body == null || !body.status) {
                                        errorMessage = body?.message ?: "Failed to reset password."
                                        isLoading = false
                                        return@launch
                                    }

                                    infoMessage = body.message
                                    // Optionally, go back to login immediately:
                                    // onBackToLogin()
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    errorMessage = "Network error. Please try again."
                                } finally {
                                    isLoading = false
                                }
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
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
                        text = "Save New Password",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(onClick = onBackToLogin) {
                Text(
                    text = "Back to Login",
                    fontSize = 14.sp,
                    color = Color(0xFF004e7a),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
