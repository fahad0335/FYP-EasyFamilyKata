package com.tfdev.easyfamilykata.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val PRIVACY_POLICY_URL = "https://talhanoor12.github.io/EasyFamilyKata-Legal/privacy-policy.html"
private const val TERMS_URL = "https://talhanoor12.github.io/EasyFamilyKata-Legal/terms-and-conditions.html"

fun openUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    context.startActivity(intent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuScreen(
    onMonthlySetup: () -> Unit,
    onSetCategoryBudgets: () -> Unit,
    onFaq: () -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(topBar = {
        CenterAlignedTopAppBar(
            title = { Text(text = "Menu", fontWeight = FontWeight.Bold, color = Color(0xFF004e7a)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.Filled.ChevronLeft, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                containerColor = Color.White
            )
        )
    }) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                val context = LocalContext.current

                Column(modifier = Modifier.padding(16.dp)) {
                    Button(
                        onClick = onMonthlySetup,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF004e7a))
                    ) {
                        Text(text = "✏️ Monthly Setup & Family Settings", color = Color.White)
                    }

                    Button(
                        onClick = onSetCategoryBudgets,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF004e7a))
                    ) {
                        Text(text = "📊 Set Category Budgets", color = Color.White)
                    }

                    Button(
                        onClick = onFaq,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF004e7a))
                    ) {
                        Text(text = "❓ FAQ", color = Color.White)
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // Legal section
                    Text(
                        text = "Legal",
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF6B7280),
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openUrl(context, PRIVACY_POLICY_URL) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = Color(0xFF1565C0)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(text = "Privacy Policy", modifier = Modifier.weight(1f))
                        Icon(imageVector = Icons.Filled.ChevronRight, contentDescription = null, tint = Color(0xFF9E9E9E))
                    }

                    HorizontalDivider(modifier = Modifier.fillMaxWidth(), thickness = 0.5.dp, color = Color(0xFFE0E0E0))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openUrl(context, TERMS_URL) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = Color(0xFF1565C0)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(text = "Terms & Conditions", modifier = Modifier.weight(1f))
                        Icon(imageVector = Icons.Filled.ChevronRight, contentDescription = null, tint = Color(0xFF9E9E9E))
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Button(
                        onClick = onLogout,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336))
                    ) {
                        Text(text = "Logout", color = Color.White)
                    }
                }
            }
        }
    }
}
