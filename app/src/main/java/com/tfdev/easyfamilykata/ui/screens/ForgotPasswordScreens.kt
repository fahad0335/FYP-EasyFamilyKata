package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.network.ResetPasswordRequest
import kotlinx.coroutines.launch

@Composable
internal fun RecoveryCodeDialog(code: String, familyCode: String?, pending: Boolean = false, onSaved: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text("Save your recovery code") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Keep this code somewhere private. You’ll need it to reset your password on this phone. It is shown only once.")
                SelectionContainer {
                    Text(code, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                        fontSize = 18.sp, color = Color(0xFF004E7A))
                }
                if (pending) Text("Request sent. The family head must log in on this phone and approve you in Family → Join requests. Then you can log in.")
                if (familyCode != null) {
                    Text("Your family code is $familyCode. You can find it again in Family. Only share the family code with members using this phone.")
                }
            }
        },
        confirmButton = { TextButton(onClick = onSaved) { Text("I saved my code") } }
    )
}

@Composable
fun ForgotPasswordScreen(onBackToLogin: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    replacement?.let { RecoveryCodeDialog(it, null, onSaved = onBackToLogin) }
    Column(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding().imePadding()
        .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("Forgot Password", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF004E7A))
        Text("Enter the personal recovery code you saved on this phone. Your family code cannot reset a password.")
        OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Email") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Recovery code") }, visualTransformation = PasswordVisualTransformation())
        OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("New password") }, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        OutlinedTextField(confirm, { confirm = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Confirm password") }, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Button(onClick = {
            if (password != confirm) {
                error = "Passwords do not match."
                return@Button
            }
            val request = ResetPasswordRequest(email, code, password)
            saving = true
            error = ""
            scope.launch {
                try {
                    val response = ApiClient.authApi.resetPassword(request)
                    if (response.isSuccessful) {
                        replacement = response.body()?.recoveryCode
                        password = ""
                        confirm = ""
                        code = ""
                    } else error = response.message()
                } finally { saving = false }
            }
        }, modifier = Modifier.fillMaxWidth(), enabled = !saving) {
            Text(if (saving) "Saving…" else "Reset password")
        }
        TextButton(onClick = onBackToLogin, enabled = !saving) { Text("Back to login") }
    }
}
