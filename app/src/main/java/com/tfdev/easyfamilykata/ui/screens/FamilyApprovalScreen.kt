package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tfdev.easyfamilykata.network.ApiClient
import com.tfdev.easyfamilykata.network.JoinRequest
import kotlinx.coroutines.launch

@Composable
fun FamilyApprovalScreen(onNavigateBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val auth = "Bearer ${UserSession.token}"
    val api = ApiClient.authApi
    var pending by remember { mutableStateOf(emptyList<JoinRequest>()) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) {
        busy = true
        val result = api.pendingRequests(auth)
        pending = result.body().orEmpty()
        error = result.message()
        busy = false
    }
    fun decide(request: JoinRequest, accept: Boolean) {
        busy = true
        scope.launch {
            val result = api.decideRequest(auth, request.id, accept)
            if (result.isSuccessful) pending = pending - request
            error = result.message()
            busy = false
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            TextButton(onClick = onNavigateBack) { Text("Back to family") }
            Text("Join requests", style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, color = Color(0xFF004E7A))
            Spacer(Modifier.height(12.dp))
            Text("Check the name and email before giving a member access to their allowance and spending history.")
        }
        if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (error.isNotEmpty()) item {
            Text(error, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { refresh++ }) { Text("Refresh") }
        } else if (!busy && pending.isEmpty()) item { Text("No pending requests") }
        items(pending, key = { it.id }) { request ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(request.name, fontWeight = FontWeight.Bold)
                    Text(request.email)
                    Text(if (request.existingMember) "Approval links the existing allowance for ${request.name}."
                         else "Approval creates a new family member.", style = MaterialTheme.typography.bodyMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { decide(request, false) }, enabled = !busy) { Text("Reject") }
                        Spacer(Modifier.width(12.dp))
                        Button(onClick = { decide(request, true) }, enabled = !busy) { Text("Approve") }
                    }
                }
            }
        }
    }
}
