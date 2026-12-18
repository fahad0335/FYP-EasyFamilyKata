package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FAQScreen(onNavigateBack: () -> Unit) {
    val scroll = rememberScrollState()
    Scaffold(topBar = {
        CenterAlignedTopAppBar(
            title = { Text(text = "FAQ", color = Color(0xFF004e7a), fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onNavigateBack) {
                    Icon(imageVector = Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF004e7a))
                }
            },
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.White)
        )
    }) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(scroll),
            horizontalAlignment = Alignment.Start
        ) {
            Text("Using EasyFamilyKata offline", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF004e7a))
            val topics = listOf(
                "Where is my information?" to "Accounts, budgets and expenses stay on this phone. Clearing app data or uninstalling deletes them. An old online account needs a new local signup.",
                "How do we share a family?" to "Find your code in Family. Log out through the account icon. On this phone, sign up as a Family Member with a different email and the code. The head can approve the request in Family → Join requests.",
                "How do I give an allowance?" to "Choose a month, open Family and tap a member to edit their allowance. Matching an existing member by name keeps their allowance.",
                "How do I switch months?" to "Use the arrows at the top or tap the month to select a year. Enter a budget in Monthly Setup. Set category limits in Budget.",
                "What do the totals include?" to "The household total includes everyone’s expenses. Members only see their own spending and allowance.",
                "What does the helper know?" to "It calculates answers from this phone. Ask about spending by month or category, your budget or how much is left.",
                "What if I forget my password?" to "Use Forgot password on the login screen with the private code you saved at signup. Save the new code after a reset. There is no email recovery."
            )
            topics.forEach { (question, answer) ->
                Spacer(Modifier.height(16.dp))
                Text(question, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(answer)
            }
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}
