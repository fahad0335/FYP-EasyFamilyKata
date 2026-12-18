package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tfdev.easyfamilykata.AppViewModel
import com.tfdev.easyfamilykata.Expense
import com.tfdev.easyfamilykata.utils.ReportingMonth
import java.text.DateFormatSymbols
import java.util.Locale

@Composable
fun ReportingPeriod(model: AppViewModel) {
    val selected = ReportingMonth.current(model.currentMonth.value, model.currentYear.value)
    var choosing by remember { mutableStateOf(false) }
    fun select(date: ReportingMonth) {
        if (date.supported && date != selected) model.setMonthYear(date.month, date.year)
        choosing = false
    }
    Surface(color = Color(0xFFE7F3F6), contentColor = Color(0xFF004E7A)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton({ select(selected.shift(-1)) }, enabled = selected.shift(-1).supported) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month")
            }
            TextButton({ choosing = true }) {
                Text(selected.label, fontWeight = FontWeight.SemiBold, color = Color(0xFF004E7A))
            }
            IconButton({ select(selected.shift(1)) }, enabled = selected.shift(1).supported) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month")
            }
        }
    }
    if (choosing) {
        var year by remember { mutableIntStateOf(selected.year) }
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text("Choose a month") },
            text = {
                Column {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        IconButton({ year-- }, enabled = year > 2000) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous year")
                        }
                        Text(year.toString(), fontWeight = FontWeight.Bold)
                        IconButton({ year++ }, enabled = year < 2100) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next year")
                        }
                    }
                    val names = DateFormatSymbols(Locale.ENGLISH).shortMonths
                    repeat(4) { row ->
                        Row(Modifier.fillMaxWidth()) {
                            repeat(3) { col ->
                                val date = ReportingMonth(row * 3 + col + 1, year)
                                TextButton({ select(date) }, modifier = Modifier.weight(1f)) {
                                    Text(names[date.month - 1], fontWeight = if (date == selected) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ select(ReportingMonth.current()) }) { Text("This month") } },
            dismissButton = { TextButton({ choosing = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun MonthlyHistory(expenses: List<Expense>, members: Map<String, MemberDetails> = emptyMap()) {
    val choices = expenses.map { it.category }.distinct().sorted()
    var category by remember(choices) { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }
    val filtered = expenses.filter { category == null || it.category == category }
    var limit by remember(filtered.size, category) { mutableIntStateOf(15) }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Expense history", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, color = Color(0xFF004E7A))
            if (expenses.isEmpty()) Text("No expenses for this month.")
            if (choices.isNotEmpty()) {
                Box {
                    OutlinedButton(onClick = { expanded = true }) { Text(category ?: "All categories") }
                    DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(text = { Text("All categories") }, onClick = { category = null; expanded = false })
                        choices.forEach { name ->
                            DropdownMenuItem(text = { Text(name) }, onClick = { category = name; expanded = false })
                        }
                    }
                }
            }
            filtered.asReversed().take(limit).forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(color = Color(0xFFE8EEF2))
                val person = row.memberId?.let { members[it]?.name }
                MemberExpenseRow(if (person == null) row else row.copy(category = "$person · ${row.category}"))
            }
            if (limit < filtered.size) TextButton({ limit += 15 }) { Text("Show more") }
        }
    }
}
