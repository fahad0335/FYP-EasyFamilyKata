package com.tfdev.easyfamilykata.ui.screens

import android.util.Patterns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.tfdev.easyfamilykata.network.SignupHeadRequest
import com.tfdev.easyfamilykata.network.SignupMemberRequest
import kotlinx.coroutines.launch

import com.tfdev.easyfamilykata.R



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignupScreen(
    onNavigateToLogin: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToMemberCategorySetup: () -> Unit   // 👈 add this

) {
    var fullName by remember { mutableStateOf("") }      // full_name for API
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var retypePassword by remember { mutableStateOf("") }

    var passwordVisible by remember { mutableStateOf(false) }
    var retypePasswordVisible by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var infoMessage by remember { mutableStateOf("") }

    // 🔵 Role selection: "head" or "member"
    var selectedRole by remember { mutableStateOf<String?>(null) }

    // 🧩 Only used if role == "member"
    var familyCodeInput by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()

    // 🔹 Scroll state for the whole screen
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)   // 👈 make content scrollable
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(100.dp))

            // Logo
            Image(
                painter = painterResource(id = R.drawable.app_splash),
                contentDescription = "FamFin AI logo",
                modifier = Modifier.size(80.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Title
            Text(
                text = "Sign Up",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF004e7a),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            // ====================================
            // 🔵 ROLE SELECTOR (Head / Member)
            // ====================================
            Text(
                text = "Select Role",
                fontSize = 16.sp,
                color = Color.Gray,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Start
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Family Head button
                SignupRoleButton(
                    title = "Family Head",
                    selected = selectedRole == "head",
                    onClick = { selectedRole = "head" }
                )

                // Family Member button
                SignupRoleButton(
                    title = "Family Member",
                    selected = selectedRole == "member",
                    onClick = { selectedRole = "member" }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 🔹 Full Name Field
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full Name") },
                placeholder = { Text("Enter Full Name") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(65.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Email Field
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

            Spacer(modifier = Modifier.height(16.dp))

            // Password Field
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                placeholder = { Text("Enter Password") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(65.dp),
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
                            contentDescription = if (passwordVisible) {
                                "Hide password"
                            } else {
                                "Show password"
                            }
                        )
                    }
                },
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Retype Password Field
            OutlinedTextField(
                value = retypePassword,
                onValueChange = { retypePassword = it },
                label = { Text("Retype Password") },
                placeholder = { Text("Re-enter Password") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(65.dp),
                visualTransformation = if (retypePasswordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { retypePasswordVisible = !retypePasswordVisible }) {
                        Icon(
                            imageVector = if (retypePasswordVisible) {
                                Icons.Filled.Visibility
                            } else {
                                Icons.Filled.VisibilityOff
                            },
                            contentDescription = if (retypePasswordVisible) {
                                "Hide password"
                            } else {
                                "Show password"
                            }
                        )
                    }
                },
                singleLine = true
            )

            // 🧩 Family Code for members
            if (selectedRole == "member") {
                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = familyCodeInput,
                    onValueChange = { familyCodeInput = it.uppercase() },
                    label = { Text("Family Code") },
                    placeholder = { Text("Enter code from your Family Head") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(65.dp),
                    singleLine = true
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Terms and Conditions
            Text(
                text = "By continuing, you agree to FamFin AI's Terms and Conditions & Privacy Policy.",
                fontSize = 12.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Info message (success / info)
            if (infoMessage.isNotEmpty()) {
                Text(
                    text = infoMessage,
                    color = Color(0xFF059669),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Error Message
            if (errorMessage.isNotEmpty()) {
                Text(
                    text = errorMessage,
                    color = Color.Red,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Sign Up Button
            Button(
                onClick = {
                    val trimmedEmail = email.trim()
                    val trimmedName = fullName.trim()

                    // Basic validation
                    when {
                        selectedRole == null -> {
                            errorMessage = "Please select a role"
                        }
                        trimmedName.isBlank() -> {
                            errorMessage = "Please enter your full name"
                        }
                        trimmedEmail.isBlank() || password.isBlank() || retypePassword.isBlank() -> {
                            errorMessage = "Please fill in all fields"
                        }
                        !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() -> {
                            errorMessage = "Please enter a valid email address"
                        }
                        password != retypePassword -> {
                            errorMessage = "Passwords do not match"
                        }
                        password.length < 6 -> {
                            errorMessage = "Password must be at least 6 characters"
                        }
                        selectedRole == "member" && familyCodeInput.isBlank() -> {
                            errorMessage = "Please enter the family code"
                        }
                        else -> {
                            errorMessage = ""
                            infoMessage = ""
                            isLoading = true

                            val codeForMember = familyCodeInput.trim().uppercase()
                            val trimmedName = trimmedName
                            val trimmedEmailFinal = trimmedEmail

                            coroutineScope.launch {
                                try {
                                    val response = if (selectedRole == "head") {
                                        // 👨‍👩‍👧 Head signup: POST /auth/signup/head
                                        ApiClient.authApi.signupHead(
                                            SignupHeadRequest(
                                                full_name = trimmedName,
                                                email = trimmedEmailFinal,
                                                password = password
                                            )
                                        )
                                    } else {
                                        // 👤 Member signup: POST /auth/signup/member
                                        ApiClient.authApi.signupMember(
                                            SignupMemberRequest(
                                                full_name = trimmedName,
                                                email = trimmedEmailFinal,
                                                password = password,
                                                family_code = codeForMember
                                            )
                                        )
                                    }

                                    if (!response.isSuccessful) {
                                        errorMessage = "Signup failed. Please try again."
                                        isLoading = false
                                        return@launch
                                    }

                                    val body = response.body()
                                    if (body == null || !body.status) {
                                        errorMessage = body?.message ?: "Signup failed. Please try again."
                                        isLoading = false
                                        return@launch
                                    }

                                    // ✅ Success — save user + token in session
                                    val user = body.user
                                    val backendRole = user.role.lowercase()

                                    UserSession.role = backendRole
                                    UserSession.userId = user.id.toString()
                                    UserSession.email = user.email
                                    UserSession.fullName = trimmedName
                                    UserSession.familyCode = user.family_code
                                    UserSession.token = body.token

                                    isLoading = false

                                    if (backendRole == "head") {
                                        // Optional: show family code somewhere later
                                        // user.family_code contains real code from backend
                                        onNavigateToDashboard()
                                    } else {
                                        // For member: go back to login after successful signup
                                        infoMessage = "Signup successful. Please log in."
                                        //onNavigateToLogin()
                                        onNavigateToMemberCategorySetup()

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
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF5eb090)
                ),
                enabled = !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = "Sign Up",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Login Link
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Already have an account? ",
                    fontSize = 14.sp,
                    color = Color.Gray
                )
                TextButton(onClick = onNavigateToLogin) {
                    Text(
                        text = "Log in",
                        fontSize = 14.sp,
                        color = Color(0xFF004e7a),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Extra space at bottom so last button is not stuck on edge
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

// ===========================================================
// ROLE BUTTON COMPOSABLE (same as Login style)
// ===========================================================
@Composable
fun SignupRoleButton(title: String, selected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .height(50.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Color(0xFF004e7a) else Color(0xFFE5E7EB),
            contentColor = if (selected) Color.White else Color.Black
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ===========================================================
// SMALL HELPER FOR FAMILY CODE
// ===========================================================
fun generateFamilyCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..6)
        .map { chars.random() }
        .joinToString("")
}
