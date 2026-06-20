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
            Text(text = "How to use FamFin", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF004e7a))
            Spacer(modifier = Modifier.height(12.dp))

            Text(text = "Q: How do I add a monthly budget?", fontWeight = FontWeight.Bold)
            Text(text = "A: Open the Menu → 'Monthly Setup & Family Settings' and fill Monthly Budget, Income, Month and Year then Save.")
            Spacer(modifier = Modifier.height(10.dp))

            Text(text = "Q: How do I set category budgets?", fontWeight = FontWeight.Bold)
            Text(text = "A: Open the Menu → 'Set Category Budgets' and assign budgets to each category.")
            Spacer(modifier = Modifier.height(10.dp))

            Text(text = "Q: How are member expenses shared?", fontWeight = FontWeight.Bold)
            Text(text = "A: Members add expenses from their MyExpenses screen. The head can see aggregated spends in the dashboard and family screens.")
            Spacer(modifier = Modifier.height(10.dp))

            Text(text = "Q: What if I can't see updated expenses immediately?", fontWeight = FontWeight.Bold)
            Text(text = "A: The app fetches fresh data when navigating between screens. If updates don't appear immediately, try returning to the dashboard or pull-to-refresh if available.")
            Spacer(modifier = Modifier.height(10.dp))

            Text(text = "Need more help?", fontWeight = FontWeight.Bold)
            Text(text = "Contact support at support@example.com")
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}
