package com.myhelper.app.feature.tools

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private data class DebtEntry(
    val id: String,
    val person: String,
    val phone: String,
    val type: String, // "receivable" (পাওনা) or "payable" (দেনা)
    val amount: Double,
    val paidAmount: Double,
    val note: String,
    val createdAt: Long,
    val settled: Boolean
) {
    val remaining: Double get() = (amount - paidAmount).coerceAtLeast(0.0)
}

private object DebtLedgerStorage {
    private const val FILE_NAME = "debt_ledger.json"

    fun load(context: Context): List<DebtEntry> {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                DebtEntry(
                    id = o.optString("id"),
                    person = o.optString("person"),
                    phone = o.optString("phone"),
                    type = o.optString("type", "receivable"),
                    amount = o.optDouble("amount", 0.0),
                    paidAmount = o.optDouble("paidAmount", 0.0),
                    note = o.optString("note"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    settled = o.optBoolean("settled", false)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, list: List<DebtEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("person", e.person)
                put("phone", e.phone)
                put("type", e.type)
                put("amount", e.amount)
                put("paidAmount", e.paidAmount)
                put("note", e.note)
                put("createdAt", e.createdAt)
                put("settled", e.settled)
            })
        }
        File(context.filesDir, FILE_NAME).writeText(arr.toString())
    }
}

@Composable
fun DebtLedgerToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"

    var entries by remember { mutableStateOf(DebtLedgerStorage.load(context)) }
    var filterTab by remember { mutableStateOf(0) } // 0=All, 1=Receivable, 2=Payable, 3=Settled
    var searchQuery by remember { mutableStateOf("") }

    var showAddDialog by remember { mutableStateOf(false) }
    var partialTarget by remember { mutableStateOf<DebtEntry?>(null) }
    var partialAmountText by remember { mutableStateOf("") }

    fun updateEntries(next: List<DebtEntry>) {
        entries = next
        DebtLedgerStorage.save(context, next)
    }

    val totalReceivable = remember(entries) {
        entries.filter { !it.settled && it.type == "receivable" }.sumOf { it.remaining }
    }
    val totalPayable = remember(entries) {
        entries.filter { !it.settled && it.type == "payable" }.sumOf { it.remaining }
    }
    val netBalance = totalReceivable - totalPayable

    val filtered = remember(entries, filterTab, searchQuery) {
        val q = searchQuery.trim().lowercase()
        entries.filter { e ->
            val matchTab = when (filterTab) {
                1 -> !e.settled && e.type == "receivable"
                2 -> !e.settled && e.type == "payable"
                3 -> e.settled
                else -> true
            }
            val matchSearch = q.isEmpty() ||
                e.person.lowercase().contains(q) ||
                e.phone.lowercase().contains(q) ||
                e.note.lowercase().contains(q)
            matchTab && matchSearch
        }.sortedWith(compareBy<DebtEntry> { it.settled }.thenByDescending { it.createdAt })
    }

    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary Row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF10B981).copy(alpha = 0.12f))
                    .border(1.dp, Color(0xFF10B981).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
                Text(if (isBn) "মোট পাওনা (পাবো)" else "Receivable", fontSize = 11.sp, color = Color(0xFF047857), fontWeight = FontWeight.Bold)
                Text("৳%.0f".format(totalReceivable), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF065F46))
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFEF4444).copy(alpha = 0.12f))
                    .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
                Text(if (isBn) "মোট দেনা (দিবো)" else "Payable", fontSize = 11.sp, color = Color(0xFFB91C1C), fontWeight = FontWeight.Bold)
                Text("৳%.0f".format(totalPayable), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF991B1B))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (isBn) "নিট হিসাব (পাওনা - দেনা)" else "Net Balance", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "${if (netBalance >= 0) "+" else "-"}৳%.0f".format(kotlin.math.abs(netBalance)),
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (netBalance >= 0) Color(0xFF10B981) else MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = { showAddDialog = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isBn) "নতুন ধার-দেনা যোগ করুন" else "Add Receivable / Debt")
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(if (isBn) "নাম বা ফোন নম্বর দিয়ে খুঁজুন..." else "Search by name or phone...") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val labels = if (isBn) listOf("সব", "পাবো", "দিবো", "পরিশোধিত") else listOf("All", "Get", "Owe", "Settled")
            labels.forEachIndexed { idx, label ->
                FilterChip(
                    selected = filterTab == idx,
                    onClick = { filterTab = idx },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        if (filtered.isEmpty()) {
            Text(
                text = if (isBn) "এখনো কোনো ধার-দেনার হিসাব লেখা হয়নি।" else "No debt records yet.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 20.dp)
            )
        } else {
            filtered.forEach { entry ->
                val isRec = entry.type == "receivable"
                val accent = if (entry.settled) MaterialTheme.colorScheme.onSurfaceVariant
                else if (isRec) Color(0xFF10B981) else Color(0xFFEF4444)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.person,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                textDecoration = if (entry.settled) TextDecoration.LineThrough else TextDecoration.None
                            )
                            Text(
                                text = "${if (isRec) (if (isBn) "পাওনা" else "Receivable") else (if (isBn) "দেনা" else "Payable")} · ${dateFmt.format(Date(entry.createdAt))}",
                                fontSize = 11.sp,
                                color = accent
                            )
                        }
                        Text(
                            text = "৳%.0f".format(entry.remaining),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent
                        )
                    }

                    if (entry.paidAmount > 0 && !entry.settled) {
                        Text(
                            text = if (isBn) "মোট: ৳${entry.amount.toInt()} · জমা: ৳${entry.paidAmount.toInt()}" else "Total: ৳${entry.amount.toInt()} · Paid: ৳${entry.paidAmount.toInt()}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (entry.phone.isNotBlank() || entry.note.isNotBlank()) {
                        Text(
                            text = listOf(entry.phone, entry.note).filter { it.isNotBlank() }.joinToString(" · "),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!entry.settled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        partialTarget = entry
                                        partialAmountText = ""
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Payments, null, Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "আংশিক জমা" else "Partial", fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        updateEntries(entries.map {
                                            if (it.id == entry.id) it.copy(paidAmount = it.amount, settled = true) else it
                                        })
                                        Toast.makeText(context, if (isBn) "পরিশোধ হিসেবে চিহ্নিত" else "Marked settled", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, null, Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "পরিশোধ" else "Settle", fontSize = 11.sp)
                                }
                            }
                        } else {
                            Text(
                                text = if (isBn) "✓ সম্পূর্ণ পরিশোধিত" else "✓ Settled",
                                fontSize = 12.sp,
                                color = Color(0xFF10B981),
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row {
                            IconButton(
                                onClick = {
                                    val msg = if (isBn) {
                                        if (isRec) "আসসালামু আলাইকুম ${entry.person}, আপনার সাথে আমার ৳${entry.remaining.toInt()} পাওনা হিসাব রয়েছে (${dateFmt.format(Date(entry.createdAt))})।"
                                        else "আসসালামু আলাইকুম ${entry.person}, আপনার কাছে আমার ৳${entry.remaining.toInt()} দেনা রয়েছে (${dateFmt.format(Date(entry.createdAt))})।"
                                    } else {
                                        "Hi ${entry.person}, reminder regarding ৳${entry.remaining.toInt()} (${if (isRec) "Receivable" else "Payable"})."
                                    }
                                    context.startActivity(
                                        Intent.createChooser(
                                            Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, msg)
                                            },
                                            "Share Reminder"
                                        )
                                    )
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { updateEntries(entries.filterNot { it.id == entry.id }) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var person by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var amountStr by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("receivable") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (isBn) "নতুন ধার-দেনা হিসাব" else "New Ledger Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = type == "receivable",
                            onClick = { type = "receivable" },
                            label = { Text(if (isBn) "পাবো (পাওনা)" else "Receivable") }
                        )
                        FilterChip(
                            selected = type == "payable",
                            onClick = { type = "payable" },
                            label = { Text(if (isBn) "দিবো (দেনা)" else "Payable") }
                        )
                    }
                    OutlinedTextField(
                        value = person,
                        onValueChange = { person = it },
                        label = { Text(if (isBn) "ব্যক্তির নাম *" else "Person Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text(if (isBn) "টাকার পরিমাণ (৳) *" else "Amount (৳) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(if (isBn) "ফোন (ঐচ্ছিক)" else "Phone (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(if (isBn) "বিবরণ (যেমন: বাজারের বাকি)" else "Note (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.trim().toDoubleOrNull() ?: 0.0
                    if (person.isBlank() || amt <= 0.0) {
                        Toast.makeText(context, if (isBn) "নাম এবং সঠিক টাকা লিখুন" else "Enter valid name & amount", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val item = DebtEntry(
                        id = UUID.randomUUID().toString(),
                        person = person.trim(),
                        phone = phone.trim(),
                        type = type,
                        amount = amt,
                        paidAmount = 0.0,
                        note = note.trim(),
                        createdAt = System.currentTimeMillis(),
                        settled = false
                    )
                    updateEntries(listOf(item) + entries)
                    showAddDialog = false
                }) { Text(if (isBn) "সংরক্ষণ করুন" else "Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    val target = partialTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { partialTarget = null },
            title = { Text(if (isBn) "আংশিক জমা (${target.person})" else "Partial Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isBn) "বাকি আছে: ৳%.0f".format(target.remaining) else "Remaining: ৳%.0f".format(target.remaining))
                    OutlinedTextField(
                        value = partialAmountText,
                        onValueChange = { partialAmountText = it },
                        label = { Text(if (isBn) "কত টাকা জমা হলো?" else "Amount paid") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val addPaid = partialAmountText.trim().toDoubleOrNull() ?: 0.0
                    if (addPaid <= 0.0) return@Button
                    updateEntries(entries.map {
                        if (it.id == target.id) {
                            val totalPaid = (it.paidAmount + addPaid).coerceAtMost(it.amount)
                            it.copy(paidAmount = totalPaid, settled = (it.amount - totalPaid) <= 0.01)
                        } else it
                    })
                    partialTarget = null
                }) { Text(if (isBn) "হিসাব আপডেট" else "Update") }
            },
            dismissButton = {
                TextButton(onClick = { partialTarget = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
