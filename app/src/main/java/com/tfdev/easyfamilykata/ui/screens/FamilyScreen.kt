package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.tfdev.easyfamilykata.AppViewModel

// ---------------------------------------------------------
// FAMILY SCREEN (NOW USING AppViewModel)
// ---------------------------------------------------------

// --- Dashboard color palette (keep consistent with DashboardScreen.kt) ---
private val AppBackground = Color(0xFFF8F9FA)
private val PrimaryColor = Color(0xFF004e7a)
private val MutedText = Color(0xFF6B7280)
// Use the same color as headings for borders so borders match heading text color
private val BorderBlue = PrimaryColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyScreen(
    appViewModel: AppViewModel,                    // 👈 shared ViewModel
    onNavigateBack: () -> Unit,
    onNavigateToApproval: () -> Unit,
    onNavigateToMemberDetails: (String) -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    // Trigger fetch of user profile that contains full_name and family_code
    LaunchedEffect(appViewModel.currentMonth.value, appViewModel.currentYear.value) {
        appViewModel.fetchUserProfile()
    }

    val userProfile by remember { derivedStateOf { appViewModel.userProfile.value } }
    val familyName = userProfile?.full_name?.let { "${it}'s Family" } ?: "Your Family"
    val familyCode = userProfile?.family_code ?: "- - - - - -"

    // 🔄 Observe members from AppViewModel
    val membersMap by appViewModel.members.collectAsState()
    val members = membersMap.values.toList()

    // Edit dialog state
    var showEditDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<MemberDetails?>(null) }
    var editNameState by remember { mutableStateOf(TextFieldValue("")) }
    var editRoleState by remember { mutableStateOf("") }
    val roles = listOf("Son", "Daughter", "Wife", "Husband", "Father", "Mother", "Other")


    val primaryBlue = Color(0xFF004e7a)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        containerColor = Color.Transparent,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Family Dashboard",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White
                        )

                    }
                },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack() }) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = primaryBlue
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppBackground)
        ) {

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
            ) {

                Spacer(modifier = Modifier.height(16.dp))


                // FAMILY HEADER
                AnimatedVisibility(
                    visible = visible,
                    enter = slideInVertically(initialOffsetY = { -80 }) + fadeIn()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Text(
                            familyName,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Family Code: $familyCode",
                            fontSize = 16.sp,
                            color = MutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (com.tfdev.easyfamilykata.network.DemoMode.api == null) {
                    OutlinedButton(onClick = onNavigateToApproval,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                        Text("Join requests")
                    }
                    Text("Members sign up on this phone with your family code. Review their requests here.",
                        fontSize = 14.sp, color = MutedText, modifier = Modifier.padding(20.dp))
                }

                // STATS
                AnimatedVisibility(
                    visible = visible,
                    enter = slideInVertically(initialOffsetY = { 100 }) + fadeIn()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Use weight so cards adapt to small/large screens
                        GlassStatCard(label = "Members", value = members.size.toString(), modifier = Modifier.weight(1f))
                        GlassStatCard(label = "Allocated", value = "₨${members.sumOf { it.allocated }}", modifier = Modifier.weight(1f))
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                // MEMBERS LIST
                Text(
                    "Family Members",
                    fontSize = 22.sp,
                    color = PrimaryColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                members.forEachIndexed { index, member ->
                    AnimatedVisibility(
                        visible = visible,
                        enter = slideInHorizontally(initialOffsetX = { 100 }) +
                                fadeIn(animationSpec = tween(500, delayMillis = index * 80))
                    ) {
                        MemberGlassCard(
                            member = member,
                            onClick = { onNavigateToMemberDetails(member.id) },
                            onEdit = {
                                // open edit dialog
                                editingMember = member
                                editNameState = TextFieldValue(member.name)
                                editRoleState = member.role
                                showEditDialog = true
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Edit member dialog
                if (showEditDialog && editingMember != null) {
                    AlertDialog(
                        onDismissRequest = { showEditDialog = false; editingMember = null },
                        title = { Text("Edit Member") },
                        text = {
                            Column {
                                OutlinedTextField(
                                    value = editNameState,
                                    onValueChange = { editNameState = it },
                                    label = { Text("Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                // Role selector using Material3 exposed dropdown
                                var expanded by remember { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = expanded,
                                    onExpandedChange = { expanded = !expanded }
                                ) {
                                    OutlinedTextField(
                                        value = editRoleState,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Role") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = expanded,
                                        onDismissRequest = { expanded = false }
                                    ) {
                                        roles.forEach { r ->
                                            DropdownMenuItem(text = { Text(r) }, onClick = {
                                                editRoleState = r
                                                expanded = false
                                            })
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                // call viewmodel to update member details
                                editingMember?.let { m ->
                                    appViewModel.updateMemberDetailsRemote(m.id, editNameState.text.trim(), editRoleState.ifBlank { m.role })
                                }
                                showEditDialog = false
                                editingMember = null
                            }) { Text("Save") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showEditDialog = false; editingMember = null }) { Text("Cancel") }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }
}

// ---------------------------------------------------------
// GLASS STAT CARD
// ---------------------------------------------------------
@Composable
fun GlassStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .heightIn(min = 74.dp)
            .padding(0.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            // use pure white to remove the grey/semi-transparent background
            containerColor = Color.White
        ),
        // Make the border subtle but visible (slightly thinner than before)
        border = BorderStroke(1.dp, BorderBlue),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp) // subtle elevation to match dashboard
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.Center
        ) {
            Text(label, fontSize = 13.sp, color = MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------------------------------------------------------
// MEMBER CARD WITH CLICK + PENCIL ICON
// ---------------------------------------------------------
@Composable
fun MemberGlassCard(
    member: MemberDetails,
    onClick: () -> Unit,
    onEdit: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        // Subtle border like dashboard member cards
        border = BorderStroke(1.dp, BorderBlue),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp) // adaptive avatar size for small screens
                        .clip(CircleShape)
                        .background(PrimaryColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        member.name.first().uppercase(),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        member.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        member.role,
                        fontSize = 13.sp,
                        color = MutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Edit button to change name/role
                IconButton(onClick = { onEdit() }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = PrimaryColor)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Use chips with flexible widths so they adapt on small screens
                MiniStatChip(modifier = Modifier.weight(1f), label = "Allocated", value = "₨${member.allocated}")
                MiniStatChip(modifier = Modifier.weight(1f), label = "Spent", value = "₨${member.spent}")
                MiniStatChip(modifier = Modifier.weight(1f), label = "Remaining", value = "₨${(member.allocated - member.spent)}", highlight = true)
            }
        }
    }
}

// ---------------------------------------------------------
// MINI STAT CHIP
// ---------------------------------------------------------
// NOTE: MiniStatChip is implemented in MemberDetailsScreen.kt and is shared across screens.
// To avoid duplicate top-level declarations (which cause overload/duplicate errors),
// we intentionally do not redeclare it here. Use the MiniStatChip from MemberDetailsScreen.kt.
