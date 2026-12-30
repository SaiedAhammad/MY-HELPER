package com.myhelper.app.feature.tools

import android.content.Context
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ExpenseEntry(
    val id: String,
    val type: String, // "income" or "expense"
    val amount: Double,
    val category: String,
    val note: String,
    val date: String
)

private val EXPENSE_CATS = listOf("Food", "Transport", "Bills", "Shopping", "Health", "Salary", "Other")

private fun loadLedger(context: Context): Pair<Double, List<ExpenseEntry>> {
    val file = File(context.filesDir, "expense_ledger.json")
    if (!file.exists()) return 20000.0 to emptyList()
    return runCatching {
        val obj = JSONObject(file.readText())
        val budget = obj.optDouble("budget", 20000.0)
        val arr = obj.optJSONArray("items") ?: JSONArray()
        val list = buildList {
            for (i in 0 until arr.length()) {
                val it = arr.getJSONObject(i)
                add(ExpenseEntry(
                    id = it.getString("id"),
                    type = it.getString("type"),
                    amount = it.getDouble("amount"),
                    category = it.getString("category"),
                    note = it.optString("note", ""),
                    date = it.optString("date", "")
                ))
            }
        }
        budget to list
    }.getOrDefault(20000.0 to emptyList())
}

private fun saveLedger(context: Context, budget: Double, list: List<ExpenseEntry>) {
    val arr = JSONArray()
    list.forEach {
        arr.put(JSONObject().apply {
            put("id", it.id)
            put("type", it.type)
            put("amount", it.amount)
            put("category", it.category)
            put("note", it.note)
            put("date", it.date)
        })
    }
    val obj = JSONObject().apply {
        put("budget", budget)
        put("items", arr)
    }
    File(context.filesDir, "expense_ledger.json").writeText(obj.toString())
}

@Composable
fun ExpenseTrackerToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val initial = remember { loadLedger(context) }

    var budget by remember { mutableStateOf(initial.first) }
    var budgetText by remember { mutableStateOf(initial.first.toInt().toString()) }
    var entries by remember { mutableStateOf(initial.second) }

    var type by remember { mutableStateOf("expense") }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Food") }
    var note by remember { mutableStateOf("") }

    val totalIncome = entries.filter { it.type == "income" }.sumOf { it.amount }
    val totalExpense = entries.filter { it.type == "expense" }.sumOf { it.amount }
    val balance = totalIncome - totalExpense
    val ratio = if (budget > 0) (totalExpense / budget).toFloat().coerceIn(0f, 1f) else 0f

    val categoryTotals = entries
        .filter { it.type == "expense" }
        .groupBy { it.category }
        .mapValues { (_, items) -> items.sumOf { it.amount } }
        .toList()
        .sortedByDescending { it.second }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(if (isBn) "আয়" else "Income", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("৳ ${"%.0f".format(totalIncome)}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color(0xFF10B981))
                }
                Column {
                    Text(if (isBn) "ব্যয়" else "Expense", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("৳ ${"%.0f".format(totalExpense)}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color(0xFFEF4444))
                }
                Column {
                    Text(if (isBn) "ব্যালেন্স" else "Balance", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("৳ ${"%.0f".format(balance)}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
            }
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                color = if (ratio > 0.85f) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it.filter { c -> c.isDigit() } },
                    label = { Text(if (isBn) "মাসিক বাজেট (৳)" else "Monthly Budget (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedButton(onClick = {
                    val v = budgetText.toDoubleOrNull() ?: return@OutlinedButton
                    budget = v
                    saveLedger(context, budget, entries)
                    Toast.makeText(context, if (isBn) "বাজেট আপডেট হয়েছে" else "Budget saved", Toast.LENGTH_SHORT).show()
                }) {
                    Text(if (isBn) "সেট" else "Set")
                }
            }
        }

        // Add entry card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = type == "expense",
                    onClick = { type = "expense" },
                    label = { Text(if (isBn) "ব্যয়" else "Expense") }
                )
                FilterChip(
                    selected = type == "income",
                    onClick = { type = "income" },
                    label = { Text(if (isBn) "আয়" else "Income") }
                )
            }
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text(if (isBn) "টাকার পরিমাণ" else "Amount") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(if (isBn) "বিবরণ / নোট" else "Note (optional)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EXPENSE_CATS.take(4).forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat, fontSize = 10.sp) }
                    )
                }
            }
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: return@Button
                    if (amt <= 0) return@Button
                    val dateStr = SimpleDateFormat("dd MMM", Locale.US).format(Date())
                    val next = listOf(
                        ExpenseEntry(
                            id = "${System.currentTimeMillis()}",
                            type = type,
                            amount = amt,
                            category = category,
                            note = note.trim(),
                            date = dateStr
                        )
                    ) + entries
                    entries = next
                    saveLedger(context, budget, next)
                    amountText = ""
                    note = ""
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "হিসাব যোগ করুন" else "Add Entry")
            }
        }

        if (categoryTotals.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(if (isBn) "খাত অনুযায়ী খরচ" else "Category Breakdown", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                categoryTotals.forEach { (cat, sum) ->
                    val frac = if (totalExpense > 0) (sum / totalExpense).toFloat() else 0f
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(cat, fontSize = 12.sp)
                            Text("৳ ${"%.0f".format(sum)}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac.coerceIn(0.03f, 1f))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }

        if (entries.isNotEmpty()) {
            OutlinedButton(
                onClick = {
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        "MyHelper"
                    ).apply { mkdirs() }
                    val f = File(dir, "Expenses_${System.currentTimeMillis()}.csv")
                    val csv = buildString {
                        appendLine("Date,Type,Category,Amount,Note")
                        entries.forEach {
                            val safeNote = it.note.replace("\"", "\"\"")
                            appendLine("${it.date},${it.type},${it.category},${it.amount},\"$safeNote\"")
                        }
                    }
                    f.writeText(csv)
                    Toast.makeText(context, "Saved CSV: Downloads/MyHelper/${f.name}", Toast.LENGTH_LONG).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isBn) "CSV এক্সপোর্ট" else "Export CSV")
            }

            entries.forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${entry.category} · ${entry.date}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        if (entry.note.isNotBlank()) {
                            Text(entry.note, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        text = "${if (entry.type == "income") "+" else "-"}৳${"%.0f".format(entry.amount)}",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = if (entry.type == "income") Color(0xFF10B981) else Color(0xFFEF4444)
                    )
                    IconButton(onClick = {
                        val next = entries.filterNot { it.id == entry.id }
                        entries = next
                        saveLedger(context, budget, next)
                    }) {
                        Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
