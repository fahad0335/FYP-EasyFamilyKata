package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------
// Models
// ---------------------------------------------------------
data class JoinRequest(
    val id: String,
    val name: String,
    val email: String
)

data class FamilyMember(
    val id: String,
    val name: String,
    val role: String,
    val active: Boolean
)

// ---------------------------------------------------------
// Main Screen
// ---------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyApprovalScreen(
    onNavigateBack: () -> Unit   // <<< ADDED HERE
) {

    // Dummy pending requests (UI only)
    val pendingRequests = remember {
        mutableStateListOf(
            JoinRequest("1", "Fatima", "fatima@test.com"),
            JoinRequest("2", "Ali", "ali@test.com"),
        )
    }

    // Dummy approved members
    val approvedMembers = remember {
        mutableStateListOf(
            FamilyMember("0", "Ahmed", "Head", true),
            FamilyMember("3", "Aisha", "Member", true)
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Family Approvals",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF004e7a)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(20.dp)
        ) {

            Spacer(modifier = Modifier.height(10.dp))

            // ---------------------------------------------------------
            // Pending Requests
            // ---------------------------------------------------------
            if (pendingRequests.isNotEmpty()) {
                Text(
                    text = "Pending Requests",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF4B5563)
                )

                Spacer(modifier = Modifier.height(12.dp))

                pendingRequests.forEach { request ->
                    PendingRequestCard(
                        request = request,
                        onApprove = {
                            pendingRequests.remove(request)
                            approvedMembers.add(
                                FamilyMember(
                                    id = request.id,
                                    name = request.name,
                                    role = "Member",
                                    active = true
                                )
                            )
                        },
                        onReject = {
                            pendingRequests.remove(request)
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ---------------------------------------------------------
            // Approved Members
            // ---------------------------------------------------------
            Text(
                text = "Approved Members",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF4B5563)
            )

            Spacer(modifier = Modifier.height(12.dp))

            approvedMembers.forEach { member ->
                ApprovedMemberCard(member)
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

// ---------------------------------------------------------
// Pending Request Card UI
// ---------------------------------------------------------
@Composable
fun PendingRequestCard(
    request: JoinRequest,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {

            Text(request.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(request.email, fontSize = 13.sp, color = Color.Gray)

            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {

                Button(
                    onClick = onApprove,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF10B981) // green
                    )
                ) {
                    Text("Approve")
                }

                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color(0xFFEF4444)
                    )
                ) {
                    Text("Reject")
                }
            }
        }
    }
}

// ---------------------------------------------------------
// Approved Member Card UI
// ---------------------------------------------------------
@Composable
fun ApprovedMemberCard(member: FamilyMember) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {

            Column {
                Text(member.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(member.role, fontSize = 13.sp, color = Color.Gray)
            }

            Text(
                text = if (member.active) "Active" else "Inactive",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (member.active) Color(0xFF10B981) else Color.Red
            )
        }
    }
}
