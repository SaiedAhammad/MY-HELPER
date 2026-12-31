package com.myhelper.app.feature.notebook

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.myhelper.app.R
import com.myhelper.app.core.data.NotebookNoteEntity
import com.myhelper.app.feature.window.MultiWindowToolActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

data class KeepChecklistItem(
    val id: String,
    val text: String,
    val checked: Boolean,
    val qty: String = "",
    val price: Double = 0.0
)

private data class KeepColorSpec(
    val id: String,
    val lightBg: Color,
    val lightBorder: Color,
    val darkBg: Color,
    val darkBorder: Color,
    val swatchLight: Color
)

private val KEEP_COLORS = listOf(
    KeepColorSpec("default", Color.Unspecified, Color.Unspecified, Color.Unspecified, Color.Unspecified, Color.White),
    KeepColorSpec("coral", Color(0xFFFDE7E4), Color(0xFFF4B4AC), Color(0xFF5E1627), Color(0xFF8C2B42), Color(0xFFFAAFA8)),
    KeepColorSpec("peach", Color(0xFFFCEAD9), Color(0xFFF3C5A2), Color(0xFF5A2616), Color(0xFF883E28), Color(0xFFF39F76)),
    KeepColorSpec("sand", Color(0xFFFFF7D1), Color(0xFFEEDB8B), Color(0xFF524113), Color(0xFF7B6422), Color(0xFFFFF8B8)),
    KeepColorSpec("mint", Color(0xFFE6F6DB), Color(0xFFC1E4AC), Color(0xFF19422E), Color(0xFF2C684B), Color(0xFFE2F6D3)),
    KeepColorSpec("sage", Color(0xFFD9F2EC), Color(0xFFA7DDD1), Color(0xFF0E423B), Color(0xFF1E6A60), Color(0xFFB4DDD3)),
    KeepColorSpec("fog", Color(0xFFDFECF4), Color(0xFFB6D0DF), Color(0xFF1B3354), Color(0xFF2F5282), Color(0xFFD4E4ED)),
    KeepColorSpec("storm", Color(0xFFE3EAFA), Color(0xFFBCCBE8), Color(0xFF222B54), Color(0xFF394880), Color(0xFFAECCDC)),
    KeepColorSpec("dusk", Color(0xFFEFE4FA), Color(0xFFD5BEEB), Color(0xFF372254), Color(0xFF583984), Color(0xFFD3BFDB)),
    KeepColorSpec("blossom", Color(0xFFFCE3F0), Color(0xFFF0BBD7), Color(0xFF521F3F), Color(0xFF7B3360), Color(0xFFF6E2DD)),
    KeepColorSpec("clay", Color(0xFFEFEAE1), Color(0xFFD5CCBC), Color(0xFF36302B), Color(0xFF574D45), Color(0xFFE9E3D4))
)

private val HIGHLIGHT_SWATCHES = listOf("" to Color.Transparent, "#FEF08A" to Color(0xFFFEF08A), "#BBF7D0" to Color(0xFFBBF7D0), "#FBCFE8" to Color(0xFFFBCFE8), "#BAE6FD" to Color(0xFFBAE6FD))
private val TEXT_COLOR_SWATCHES = listOf("" to Color.Unspecified, "#0284C7" to Color(0xFF0284C7), "#059669" to Color(0xFF059669), "#DC2626" to Color(0xFFDC2626), "#7C3AED" to Color(0xFF7C3AED), "#D97706" to Color(0xFFD97706))

private enum class KeepFilter {
    Notes, Pinned, Checklists, Bazar, Archive, Trash, Locked
}

private fun parseColorHex(hex: String): Color? {
    if (hex.isBlank()) return null
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
}

private fun parseChecklist(json: String): List<KeepChecklistItem> {
    if (json.isBlank()) return emptyList()
    return try {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val text = obj.optString("text")
                val checked = obj.optBoolean("checked", false)
                val qty = obj.optString("qty", "")
                val price = obj.optDouble("price", 0.0)
                add(KeepChecklistItem(id = id, text = text, checked = checked, qty = qty, price = price))
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun serializeChecklist(items: List<KeepChecklistItem>): String {
    val arr = JSONArray()
    items.forEach { item ->
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("text", item.text)
        obj.put("checked", item.checked)
        if (item.qty.isNotBlank()) obj.put("qty", item.qty)
        if (item.price > 0.0) obj.put("price", item.price)
        arr.put(obj)
    }
    return arr.toString()
}

private fun parseLabels(csv: String): List<String> =
    csv.split("|").map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10)

private fun serializeLabels(labels: List<String>): String =
    labels.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10).joinToString("|")

@Composable
private fun resolveCardColors(colorId: String): Pair<Color, Color> {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val spec = KEEP_COLORS.firstOrNull { it.id == colorId } ?: KEEP_COLORS.first()
    if (spec.id == "default") {
        return MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.outline
    }
    return if (isDark) spec.darkBg to spec.darkBorder else spec.lightBg to spec.lightBorder
}

private fun noteDateBucketLabel(updatedAt: Long, isBn: Boolean): String {
    val now = System.currentTimeMillis()
    val diffDays = ((now - updatedAt) / 86_400_000L).coerceAtLeast(0L)
    if (diffDays <= 7L) return if (isBn) "গত ৭ দিন" else "Previous 7 Days"
    if (diffDays <= 30L) return if (isBn) "গত ৩০ দিন" else "Previous 30 Days"
    return SimpleDateFormat("MMMM yyyy", if (isBn) Locale("bn") else Locale.US).format(Date(updatedAt))
}

private fun formatShortNoteDate(ts: Long): String =
    SimpleDateFormat("MM/dd", Locale.US).format(Date(ts))

private fun buildShareText(note: NotebookNoteEntity): String {
    val extras = NoteExtrasHelper.parse(note.extrasJson)
    val sb = StringBuilder()
    if (note.title.isNotBlank()) sb.append(note.title.trim())
    if (note.isChecklist || extras.noteType == "bazar") {
        val items = parseChecklist(note.itemsJson)
        if (sb.isNotEmpty() && items.isNotEmpty()) sb.append("\n\n")
        items.filter { it.text.isNotBlank() }.forEachIndexed { index, item ->
            if (index > 0) sb.append('\n')
            val mark = if (item.checked) "[✓] " else "[ ] "
            sb.append(mark).append(item.text.trim())
            if (item.qty.isNotBlank()) sb.append(" (${item.qty})")
            if (item.price > 0) sb.append(" - ৳${"%.0f".format(item.price)}")
        }
        if (extras.noteType == "bazar" && items.isNotEmpty()) {
            val total = items.sumOf { it.price }
            sb.append("\n\nTotal: ৳${"%.0f".format(total)}")
        }
    } else if (note.content.isNotBlank()) {
        if (sb.isNotEmpty()) sb.append("\n\n")
        sb.append(note.content.trim())
    }
    return sb.toString().trim()
}

private fun copyNoteToClipboard(context: Context, note: NotebookNoteEntity, copiedMsg: String) {
    val text = buildShareText(note)
    if (text.isBlank()) return
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("My Helper Note", text))
    Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun NotebookScreen(
    notes: List<NotebookNoteEntity>,
    onUpsertNote: (NotebookNoteEntity) -> Unit,
    onDeleteNote: (String) -> Unit,
    onOpenMenu: () -> Unit
) {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(KeepFilter.Notes) }
    var isGridView by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NotebookNoteEntity?>(null) }
    var deleteConfirmNote by remember { mutableStateOf<NotebookNoteEntity?>(null) }
    var vaultUnlocked by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val previousBazarNotes = remember(notes) {
        notes.filter {
            val ex = NoteExtrasHelper.parse(it.extrasJson)
            ex.noteType == "bazar" && ex.trashedAt == 0L && !ex.locked
        }.sortedByDescending { it.updatedAt }
    }

    val filteredNotes = remember(notes, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        notes.filter { note ->
            val extras = NoteExtrasHelper.parse(note.extrasJson)
            val isTrashed = extras.trashedAt > 0L
            val isBazar = extras.noteType == "bazar"
            val filterMatch = when (activeFilter) {
                KeepFilter.Notes -> !note.archived && !isTrashed && !extras.locked && !isBazar
                KeepFilter.Pinned -> !note.archived && !isTrashed && !extras.locked && note.pinned
                KeepFilter.Checklists -> !note.archived && !isTrashed && !extras.locked && note.isChecklist && !isBazar
                KeepFilter.Bazar -> !note.archived && !isTrashed && !extras.locked && isBazar
                KeepFilter.Archive -> note.archived && !isTrashed && !extras.locked
                KeepFilter.Trash -> isTrashed
                KeepFilter.Locked -> !isTrashed && extras.locked
            }
            if (!filterMatch) return@filter false
            if (q.isEmpty()) return@filter true
            val inTitle = note.title.lowercase().contains(q)
            val inBody = note.content.lowercase().contains(q)
            val inItems = parseChecklist(note.itemsJson).any { it.text.lowercase().contains(q) }
            val inLabels = parseLabels(note.labelsCsv).any { it.lowercase().contains(q) }
            inTitle || inBody || inItems || inLabels
        }.sortedByDescending { it.updatedAt }
    }

    val pinnedNotes = remember(filteredNotes, activeFilter) {
        if (activeFilter == KeepFilter.Notes || activeFilter == KeepFilter.Bazar) filteredNotes.filter { it.pinned } else emptyList()
    }
    val otherNotes = remember(filteredNotes, activeFilter) {
        if (activeFilter == KeepFilter.Notes || activeFilter == KeepFilter.Bazar) filteredNotes.filter { !it.pinned } else filteredNotes
    }

    val copiedMsg = stringResource(R.string.note_copied)

    fun createNewDraft(checklist: Boolean = false, bazar: Boolean = false) {
        val now = System.currentTimeMillis()
        val weekTitle = if (bazar) {
            val dateLabel = SimpleDateFormat("dd MMM", if (isBn) Locale("bn") else Locale.US).format(Date(now))
            if (isBn) "বাজার তালিকা ($dateLabel)" else "Bazar List ($dateLabel)"
        } else ""
        val ex = NoteExtras(noteType = if (bazar) "bazar" else "note")
        val initialItems = if (checklist || bazar) listOf(KeepChecklistItem(UUID.randomUUID().toString(), "", false)) else emptyList()
        editingNote = NotebookNoteEntity(
            id = UUID.randomUUID().toString(),
            title = weekTitle,
            content = "",
            isChecklist = checklist || bazar,
            itemsJson = serializeChecklist(initialItems),
            colorId = "default",
            pinned = false,
            archived = false,
            labelsCsv = "",
            createdAt = now,
            updatedAt = now,
            extrasJson = NoteExtrasHelper.serialize(ex)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp)
                .padding(top = 12.dp)
        ) {
            // Top bar matching clean Apple Notes / Keep hybrid: Menu | Segmented Pill | Layout & 3-Dot Filter Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.size(40.dp)
                ) {
                    IconButton(onClick = onOpenMenu) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = stringResource(R.string.menu_title),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Centered segmented pill: Notes | Tasks | বাজার লিস্ট
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            Triple(KeepFilter.Notes, if (isBn) "নোট" else "Notes", Icons.Rounded.Notes),
                            Triple(KeepFilter.Checklists, if (isBn) "টাস্ক" else "Tasks", Icons.Rounded.CheckBox),
                            Triple(KeepFilter.Bazar, if (isBn) "বাজার" else "Bazar", Icons.Rounded.ShoppingCart)
                        ).forEach { (f, label, _) ->
                            val selected = activeFilter == f
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { activeFilter = f }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { isGridView = !isGridView },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                            contentDescription = stringResource(R.string.note_toggle_layout),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    // 3-dot Menu for Pinned, Archive, Trash, Locked (NO Settings inside here!)
                    Box {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.size(40.dp)
                        ) {
                            IconButton(onClick = { showCategoryMenu = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Categories", modifier = Modifier.size(20.dp))
                            }
                        }
                        DropdownMenu(expanded = showCategoryMenu, onDismissRequest = { showCategoryMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(if (isBn) "আলাদা উইন্ডোতে খুলুন" else "Open in separate window") },
                                leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) },
                                onClick = {
                                    showCategoryMenu = false
                                    MultiWindowToolActivity.open(context, MultiWindowToolActivity.TOOL_NOTES)
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.note_tab_notes)) },
                                leadingIcon = { Icon(Icons.Rounded.Notes, null) },
                                onClick = { showCategoryMenu = false; activeFilter = KeepFilter.Notes }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.note_tab_pinned)) },
                                leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                                onClick = { showCategoryMenu = false; activeFilter = KeepFilter.Pinned }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.note_tab_checklists)) },
                                leadingIcon = { Icon(Icons.Rounded.CheckBox, null) },
                                onClick = { showCategoryMenu = false; activeFilter = KeepFilter.Checklists }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isBn) "বাজার লিস্ট" else "Bazar List") },
                                leadingIcon = { Icon(Icons.Rounded.ShoppingCart, null) },
                                onClick = { showCategoryMenu = false; activeFilter = KeepFilter.Bazar }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.note_tab_archive)) },
                                leadingIcon = { Icon(Icons.Rounded.Archive, null) },
                                onClick = { showCategoryMenu = false; activeFilter = KeepFilter.Archive }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.note_tab_trash)) },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                onClick = { showCategoryMenu = false; activeFilter = KeepFilter.Trash }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.note_tab_locked)) },
                                leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                                onClick = {
                                    showCategoryMenu = false
                                    if (!vaultUnlocked) {
                                        pendingPinAction = {
                                            vaultUnlocked = true
                                            activeFilter = KeepFilter.Locked
                                        }
                                        showPinDialog = true
                                    } else {
                                        activeFilter = KeepFilter.Locked
                                    }
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Section Title + Quick indicator if viewing Archive/Trash/Pinned/Locked/Bazar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (activeFilter) {
                        KeepFilter.Notes -> if (isBn) "সকল নোট" else "All Notes"
                        KeepFilter.Pinned -> stringResource(R.string.note_tab_pinned)
                        KeepFilter.Checklists -> stringResource(R.string.note_tab_checklists)
                        KeepFilter.Bazar -> if (isBn) "বাজার লিস্ট ও হিসাব" else "Bazar List & Total"
                        KeepFilter.Archive -> stringResource(R.string.note_tab_archive)
                        KeepFilter.Trash -> stringResource(R.string.note_tab_trash)
                        KeepFilter.Locked -> stringResource(R.string.note_tab_locked)
                    },
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (activeFilter == KeepFilter.Bazar) {
                    OutlinedButton(onClick = { createNewDraft(bazar = true) }) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "নতুন বাজার লিস্ট" else "New Bazar List", fontSize = 11.sp)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = CircleShape,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = null)
                        }
                    }
                },
                placeholder = { Text(stringResource(R.string.note_search_hint), fontSize = 13.sp) }
            )

            Spacer(Modifier.height(10.dp))

            if (filteredNotes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = 110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = when (activeFilter) {
                                KeepFilter.Archive -> Icons.Rounded.Archive
                                KeepFilter.Trash -> Icons.Rounded.Delete
                                KeepFilter.Locked -> Icons.Rounded.Lock
                                KeepFilter.Bazar -> Icons.Rounded.ShoppingCart
                                else -> Icons.Rounded.StickyNote2
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = when (activeFilter) {
                                KeepFilter.Archive -> stringResource(R.string.note_archive_empty_title)
                                KeepFilter.Trash -> if (isBn) "ট্র্যাশ খালি" else "Trash is empty"
                                KeepFilter.Locked -> if (isBn) "কোনো লক করা নোট নেই" else "No locked notes"
                                KeepFilter.Bazar -> if (isBn) "কোনো বাজার লিস্ট নেই" else "No bazar lists yet"
                                else -> stringResource(R.string.note_empty_title)
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (activeFilter == KeepFilter.Bazar) {
                                if (isBn) "নিচের + বাটনে চাপ দিয়ে বাজারের তালিকা তৈরি করুন" else "Tap + below to create a bazar list with auto total"
                            } else {
                                if (isBn) "নতুন নোট লিখতে নিচের + বাটনে চাপ দিন" else "Tap + below to write a note"
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(if (isGridView) 2 else 1),
                    verticalItemSpacing = 10.dp,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 148.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (pinnedNotes.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = stringResource(R.string.note_pinned_heading),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                        items(pinnedNotes, key = { "pin_${it.id}" }) { note ->
                            KeepNoteCard(
                                note = note,
                                isBn = isBn,
                                onClick = { editingNote = note },
                                onToggleChecklistItem = { itemId ->
                                    val updated = parseChecklist(note.itemsJson).map {
                                        if (it.id == itemId) it.copy(checked = !it.checked) else it
                                    }
                                    onUpsertNote(note.copy(itemsJson = serializeChecklist(updated), updatedAt = System.currentTimeMillis()))
                                },
                                onTogglePin = {
                                    onUpsertNote(note.copy(pinned = !note.pinned, updatedAt = System.currentTimeMillis()))
                                }
                            )
                        }
                    }

                    // Group remaining notes by date bucket (Previous 7 Days, Previous 30 Days, Month Year)
                    val grouped = otherNotes.groupBy { noteDateBucketLabel(it.updatedAt, isBn) }
                    grouped.forEach { (bucketTitle, bucketNotes) ->
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = bucketTitle,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                            )
                        }
                        items(bucketNotes, key = { it.id }) { note ->
                            KeepNoteCard(
                                note = note,
                                isBn = isBn,
                                onClick = { editingNote = note },
                                onToggleChecklistItem = { itemId ->
                                    val updated = parseChecklist(note.itemsJson).map {
                                        if (it.id == itemId) it.copy(checked = !it.checked) else it
                                    }
                                    onUpsertNote(note.copy(itemsJson = serializeChecklist(updated), updatedAt = System.currentTimeMillis()))
                                },
                                onTogglePin = {
                                    onUpsertNote(
                                        note.copy(
                                            pinned = !note.pinned,
                                            archived = if (!note.pinned) false else note.archived,
                                            updatedAt = System.currentTimeMillis()
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // Bottom-right Compose FAB (+) cleanly floating above bottom bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = 104.dp)
                .size(56.dp)
                .shadow(10.dp, CircleShape)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable {
                    when (activeFilter) {
                        KeepFilter.Bazar -> createNewDraft(bazar = true)
                        KeepFilter.Checklists -> createNewDraft(checklist = true)
                        else -> createNewDraft(checklist = false)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "New Note",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(28.dp)
            )
        }
    }

    editingNote?.let { draftInitial ->
        NoteFullPageEditorDialog(
            initial = draftInitial,
            previousBazarNotes = previousBazarNotes.filter { it.id != draftInitial.id },
            onDismissAndSave = { updated ->
                val items = parseChecklist(updated.itemsJson).filter { it.text.isNotBlank() }
                val ex = NoteExtrasHelper.parse(updated.extrasJson)
                val hasBody = updated.title.isNotBlank() ||
                    (updated.isChecklist && items.isNotEmpty()) ||
                    (!updated.isChecklist && updated.content.isNotBlank()) ||
                    ex.images.isNotEmpty() || ex.drawings.isNotEmpty() || ex.audioPaths.isNotEmpty()
                if (hasBody) {
                    onUpsertNote(
                        updated.copy(
                            title = updated.title.trim().take(200),
                            content = if (updated.isChecklist) "" else updated.content.trim().take(20000),
                            itemsJson = if (updated.isChecklist) serializeChecklist(items) else "[]",
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                editingNote = null
            },
            onCancel = { editingNote = null },
            onCopy = { note -> copyNoteToClipboard(context, note, copiedMsg) },
            onRequestPinSetup = { after ->
                pendingPinAction = after
                showPinDialog = true
            },
            onRequestPermanentDelete = { note -> deleteConfirmNote = note }
        )
    }

    if (showPinDialog) {
        VaultPinDialog(
            isSetup = !NoteExtrasHelper.hasVaultPin(context),
            onDismiss = {
                showPinDialog = false
                pendingPinAction = null
            },
            onVerified = {
                showPinDialog = false
                pendingPinAction?.invoke()
                pendingPinAction = null
            }
        )
    }

    deleteConfirmNote?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmNote = null },
            title = { Text(stringResource(R.string.note_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.note_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        NoteExtrasHelper.cancelReminder(context, target.id)
                        onDeleteNote(target.id)
                        if (editingNote?.id == target.id) editingNote = null
                        deleteConfirmNote = null
                    }
                ) {
                    Text(stringResource(R.string.delete), color = Color(0xFFE11D48), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmNote = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeepNoteCard(
    note: NotebookNoteEntity,
    isBn: Boolean,
    onClick: () -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onTogglePin: () -> Unit
) {
    val (bgColor, borderColor) = resolveCardColors(note.colorId)
    val extras = remember(note.extrasJson) { NoteExtrasHelper.parse(note.extrasJson) }
    val checklist = remember(note.itemsJson) { parseChecklist(note.itemsJson) }
    val isBazar = extras.noteType == "bazar"
    val unchecked = remember(checklist) { checklist.filter { !it.checked } }
    val checked = remember(checklist) { checklist.filter { it.checked } }
    val labels = remember(note.labelsCsv) { parseLabels(note.labelsCsv) }
    val highlight = parseColorHex(extras.highlightHex)
    val textTint = parseColorHex(extras.textColorHex)
    val previewImg = extras.images.firstOrNull() ?: extras.drawings.firstOrNull()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column {
            if (!previewImg.isNullOrBlank()) {
                AsyncImage(
                    model = File(previewImg),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(110.dp)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    if (note.title.isNotBlank()) {
                        Text(
                            text = note.title,
                            fontSize = if (extras.headingLevel == 1) 18.sp else 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textTint ?: MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (isBazar) {
                        val bazarTotal = checklist.sumOf { it.price }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "৳${"%.0f".format(bazarTotal)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = if (note.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = null,
                            tint = if (note.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                if (note.isChecklist) {
                    unchecked.take(5).forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleChecklistItem(item.id) }
                                .padding(vertical = 2.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = buildString {
                                    append(item.text)
                                    if (item.qty.isNotBlank()) append(" (${item.qty})")
                                },
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isBazar && item.price > 0) {
                                Text(
                                    text = "৳${"%.0f".format(item.price)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    if (checked.isNotEmpty()) {
                        Text(
                            text = if (isBn) "+${checked.size}টি সম্পন্ন" else "+${checked.size} done",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                } else if (note.content.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = formatShortNoteDate(note.updatedAt),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = note.content,
                            fontSize = when (extras.headingLevel) {
                                1 -> 16.sp
                                2 -> 14.sp
                                else -> 13.sp
                            },
                            fontWeight = if (extras.bold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (extras.italic) FontStyle.Italic else FontStyle.Normal,
                            color = textTint ?: MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 19.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = (if (highlight != null) {
                                Modifier.background(highlight.copy(alpha = 0.65f), RoundedCornerShape(4.dp)).padding(horizontal = 3.dp, vertical = 1.dp)
                            } else Modifier).weight(1f)
                        )
                    }
                }

                if (extras.audioPaths.isNotEmpty() || extras.reminderAt > 0L || extras.locked || extras.drawings.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (extras.audioPaths.isNotEmpty()) Icon(Icons.Rounded.Mic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        if (extras.drawings.isNotEmpty()) Icon(Icons.Rounded.Brush, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        if (extras.reminderAt > 0L) Icon(Icons.Rounded.NotificationsActive, null, tint = Color(0xFFD97706), modifier = Modifier.size(14.dp))
                        if (extras.locked) Icon(Icons.Rounded.Lock, null, tint = Color(0xFF7C3AED), modifier = Modifier.size(14.dp))
                    }
                }

                if (labels.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        labels.forEach { lbl ->
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)).padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(text = lbl, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteFullPageEditorDialog(
    initial: NotebookNoteEntity,
    previousBazarNotes: List<NotebookNoteEntity>,
    onDismissAndSave: (NotebookNoteEntity) -> Unit,
    onCancel: () -> Unit,
    onCopy: (NotebookNoteEntity) -> Unit,
    onRequestPinSetup: (() -> Unit) -> Unit,
    onRequestPermanentDelete: (NotebookNoteEntity) -> Unit
) {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    var title by remember { mutableStateOf(initial.title) }
    var content by remember { mutableStateOf(initial.content) }
    var isChecklist by remember { mutableStateOf(initial.isChecklist) }
    val items = remember { mutableStateListOf<KeepChecklistItem>().apply { addAll(parseChecklist(initial.itemsJson)) } }
    var colorId by remember { mutableStateOf(initial.colorId) }
    var pinned by remember { mutableStateOf(initial.pinned) }
    var archived by remember { mutableStateOf(initial.archived) }
    val labels = remember { mutableStateListOf<String>().apply { addAll(parseLabels(initial.labelsCsv)) } }
    var extras by remember { mutableStateOf(NoteExtrasHelper.parse(initial.extrasJson)) }

    val isBazar = extras.noteType == "bazar"

    // Bazar quick entry states
    var bazarName by remember { mutableStateOf("") }
    var bazarQty by remember { mutableStateOf("") }
    var bazarPrice by remember { mutableStateOf("") }
    var showCopyWeekDialog by remember { mutableStateOf(false) }

    var showStyleSheet by remember { mutableStateOf(false) }
    var showLabelInput by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showReminderMenu by remember { mutableStateOf(false) }
    var showDrawingDialog by remember { mutableStateOf(false) }
    var newLabelText by remember { mutableStateOf("") }

    // Voice-to-Text speech recognition launcher
    var dictateLang by remember { mutableStateOf(if (isBn) "bn-BD" else "en-US") }
    val speechToTextLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotEmpty()) {
                if (isChecklist && !isBazar) {
                    items.add(KeepChecklistItem(UUID.randomUUID().toString(), spoken, false))
                } else if (!isChecklist) {
                    content = if (content.isBlank()) spoken else "${content.trimEnd()}\n$spoken"
                } else if (isBazar) {
                    bazarName = spoken
                }
            }
        }
    }

    fun launchDictation(langCode: String) {
        dictateLang = langCode
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langCode)
            putExtra(RecognizerIntent.EXTRA_PROMPT, if (langCode.startsWith("bn")) "বাংলায় বলুন…" else "Speak now…")
        }
        runCatching { speechToTextLauncher.launch(intent) }.onFailure {
            Toast.makeText(context, R.string.tool_speech_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    // Audio recorder & player
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeRecordingFile by remember { mutableStateOf<File?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
            runCatching { player?.release() }
        }
    }

    fun startRecording() {
        val outFile = File(NoteExtrasHelper.mediaDir(context), "audio_${System.currentTimeMillis()}.m4a")
        runCatching {
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setOutputFile(outFile.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            activeRecordingFile = outFile
            isRecording = true
        }.onFailure {
            Toast.makeText(context, "Could not start recording", Toast.LENGTH_SHORT).show()
        }
    }

    fun stopRecording() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        isRecording = false
        activeRecordingFile?.let { f ->
            if (f.exists() && f.length() > 0L) {
                extras = extras.copy(audioPaths = extras.audioPaths + f.absolutePath)
            }
        }
        activeRecordingFile = null
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else Toast.makeText(context, R.string.tool_mic_permission_needed, Toast.LENGTH_SHORT).show()
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val out = File(NoteExtrasHelper.mediaDir(context), "img_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            }
            if (out.exists() && out.length() > 0L) {
                extras = extras.copy(images = extras.images + out.absolutePath)
            }
        }
    }

    fun currentSnapshot(): NotebookNoteEntity = initial.copy(
        title = title,
        content = content,
        isChecklist = isChecklist,
        itemsJson = serializeChecklist(items.toList()),
        colorId = colorId,
        pinned = pinned,
        archived = archived,
        labelsCsv = serializeLabels(labels.toList()),
        extrasJson = NoteExtrasHelper.serialize(extras)
    )

    val (bgColor, _) = resolveCardColors(colorId)
    val pageBg = if (bgColor == MaterialTheme.colorScheme.surface) MaterialTheme.colorScheme.background else bgColor
    val textTint = parseColorHex(extras.textColorHex)
    val highlightTint = parseColorHex(extras.highlightHex)
    val ruleColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)

    Dialog(
        onDismissRequest = { onDismissAndSave(currentSnapshot()) },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            color = pageBg,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Clean Full-Page Top Pill Bar (matching Screenshot 2)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 3.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            IconButton(
                                onClick = { onDismissAndSave(currentSnapshot()) },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Save & Back")
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 3.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            ) {
                                IconButton(
                                    onClick = { pinned = !pinned; if (pinned) archived = false },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = "Pin",
                                        tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val txt = buildShareText(currentSnapshot())
                                        if (txt.isNotBlank()) {
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, txt)
                                            }
                                            context.startActivity(Intent.createChooser(share, title.ifBlank { "Note" }))
                                        }
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share", modifier = Modifier.size(19.dp))
                                }
                                IconButton(
                                    onClick = { showStyleSheet = !showStyleSheet },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Palette,
                                        contentDescription = "Style & Paper",
                                        tint = if (showStyleSheet || extras.ruled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { showMoreMenu = true },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "More", modifier = Modifier.size(19.dp))
                                    }
                                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text(if (extras.ruled) (if (isBn) "রুলড লাইন বন্ধ" else "Plain Paper") else (if (isBn) "রুলড পেপার (খাতার দাগ)" else "Ruled Paper")) },
                                            onClick = {
                                                showMoreMenu = false
                                                extras = extras.copy(ruled = !extras.ruled)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.note_copy)) },
                                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                            onClick = { showMoreMenu = false; onCopy(currentSnapshot()) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (isBn) "লেবেল যোগ" else "Add Label") },
                                            leadingIcon = { Icon(Icons.Rounded.Label, null) },
                                            onClick = { showMoreMenu = false; showLabelInput = !showLabelInput }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (extras.reminderAt > 0L) "Change reminder" else "Set reminder") },
                                            leadingIcon = { Icon(Icons.Rounded.NotificationsActive, null) },
                                            onClick = { showMoreMenu = false; showReminderMenu = true }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (extras.locked) "Unlock note" else "Lock with PIN") },
                                            leadingIcon = { Icon(if (extras.locked) Icons.Rounded.LockOpen else Icons.Rounded.Lock, null) },
                                            onClick = {
                                                showMoreMenu = false
                                                if (extras.locked) {
                                                    extras = extras.copy(locked = false)
                                                } else if (NoteExtrasHelper.hasVaultPin(context)) {
                                                    extras = extras.copy(locked = true)
                                                    pinned = false
                                                    Toast.makeText(context, "Note locked in vault", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    onRequestPinSetup {
                                                        extras = extras.copy(locked = true)
                                                        pinned = false
                                                        Toast.makeText(context, "Note locked in vault", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (archived) "Unarchive" else "Archive") },
                                            leadingIcon = { Icon(if (archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, null) },
                                            onClick = {
                                                showMoreMenu = false
                                                archived = !archived
                                                if (archived) pinned = false
                                                onDismissAndSave(currentSnapshot())
                                            }
                                        )
                                        if (extras.trashedAt > 0L) {
                                            DropdownMenuItem(
                                                text = { Text("Restore from Trash") },
                                                leadingIcon = { Icon(Icons.Rounded.RestoreFromTrash, null) },
                                                onClick = {
                                                    showMoreMenu = false
                                                    extras = extras.copy(trashedAt = 0L)
                                                    onDismissAndSave(currentSnapshot())
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Delete forever", color = Color(0xFFE11D48)) },
                                                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFE11D48)) },
                                                onClick = { showMoreMenu = false; onRequestPermanentDelete(initial) }
                                            )
                                        } else {
                                            DropdownMenuItem(
                                                text = { Text("Move to Trash", color = Color(0xFFE11D48)) },
                                                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFE11D48)) },
                                                onClick = {
                                                    showMoreMenu = false
                                                    extras = extras.copy(trashedAt = System.currentTimeMillis())
                                                    pinned = false
                                                    onDismissAndSave(currentSnapshot())
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.cancel)) },
                                            onClick = { showMoreMenu = false; onCancel() }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Scrollable full-page body
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Clean borderless Title input (matching Screenshot 2 headline)
                        BasicTextField(
                            value = title,
                            onValueChange = { if (it.length <= 200) title = it },
                            textStyle = TextStyle(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textTint ?: MaterialTheme.colorScheme.onBackground
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            decorationBox = { inner ->
                                if (title.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.note_title_hint),
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    )
                                }
                                inner()
                            }
                        )

                        // Style / Formatting / Color / Ruled Palette (toggled from header Palette icon)
                        if (showStyleSheet) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                    .padding(12.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    FilterChip(selected = extras.ruled, onClick = { extras = extras.copy(ruled = !extras.ruled) }, label = { Text(if (isBn) "রুলড লাইন" else "Ruled") })
                                    FilterChip(selected = extras.headingLevel == 1, onClick = { extras = extras.copy(headingLevel = if (extras.headingLevel == 1) 0 else 1) }, label = { Text("H1", fontWeight = FontWeight.ExtraBold) })
                                    FilterChip(selected = extras.headingLevel == 2, onClick = { extras = extras.copy(headingLevel = if (extras.headingLevel == 2) 0 else 2) }, label = { Text("H2", fontWeight = FontWeight.Bold) })
                                    FilterChip(selected = extras.bold, onClick = { extras = extras.copy(bold = !extras.bold) }, label = { Icon(Icons.Rounded.FormatBold, "Bold", Modifier.size(16.dp)) })
                                    FilterChip(selected = extras.italic, onClick = { extras = extras.copy(italic = !extras.italic) }, label = { Icon(Icons.Rounded.FormatItalic, "Italic", Modifier.size(16.dp)) })
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    KEEP_COLORS.forEach { spec ->
                                        val selected = colorId == spec.id
                                        Box(
                                            modifier = Modifier.size(26.dp).clip(CircleShape).background(spec.swatchLight)
                                                .border(if (selected) 2.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f), CircleShape)
                                                .clickable { colorId = spec.id },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) Icon(Icons.Rounded.Check, null, tint = Color(0xFF16224A), modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Color:", fontSize = 11.sp)
                                    TEXT_COLOR_SWATCHES.forEach { (hex, c) ->
                                        Box(
                                            modifier = Modifier.size(22.dp).clip(CircleShape).background(if (hex.isEmpty()) MaterialTheme.colorScheme.onSurface else c)
                                                .border(if (extras.textColorHex == hex) 2.dp else 1.dp, if (extras.textColorHex == hex) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                                                .clickable { extras = extras.copy(textColorHex = hex) }
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text("Bg:", fontSize = 11.sp)
                                    HIGHLIGHT_SWATCHES.forEach { (hex, c) ->
                                        Box(
                                            modifier = Modifier.size(22.dp).clip(CircleShape).background(if (hex.isEmpty()) Color.White else c)
                                                .border(if (extras.highlightHex == hex) 2.dp else 1.dp, if (extras.highlightHex == hex) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                                                .clickable { extras = extras.copy(highlightHex = hex) }
                                        )
                                    }
                                }
                            }
                        }

                        if (showLabelInput) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newLabelText,
                                    onValueChange = { newLabelText = it.take(32) },
                                    placeholder = { Text(stringResource(R.string.note_label_hint), fontSize = 12.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Button(onClick = {
                                    val clean = newLabelText.trim()
                                    if (clean.isNotEmpty() && !labels.contains(clean) && labels.size < 10) {
                                        labels.add(clean)
                                        newLabelText = ""
                                    }
                                }) { Text(stringResource(R.string.note_add_label)) }
                            }
                        }

                        if (labels.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                labels.forEach { lbl ->
                                    FilterChip(
                                        selected = true,
                                        onClick = { labels.remove(lbl) },
                                        label = { Text("$lbl ×", fontSize = 11.sp) }
                                    )
                                }
                            }
                        }

                        // Attached images & drawings preview
                        val allMedia = extras.images.map { it to "img" } + extras.drawings.map { it to "draw" }
                        if (allMedia.isNotEmpty()) {
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                allMedia.forEach { (path, kind) ->
                                    Box(modifier = Modifier.size(110.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))) {
                                        AsyncImage(model = File(path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        Box(
                                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.65f)).clickable {
                                                extras = if (kind == "img") extras.copy(images = extras.images - path) else extras.copy(drawings = extras.drawings - path)
                                            },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                            }
                        }

                        // Audio clips
                        extras.audioPaths.forEachIndexed { idx, path ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        runCatching {
                                            player?.release()
                                            player = MediaPlayer().apply {
                                                setDataSource(path)
                                                prepare()
                                                start()
                                            }
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play")
                                }
                                Text("Voice clip #${idx + 1}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                IconButton(onClick = { extras = extras.copy(audioPaths = extras.audioPaths - path) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(15.dp))
                                }
                            }
                        }

                        if (extras.reminderAt > 0L) {
                            val fmt = remember(extras.reminderAt) { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(extras.reminderAt)) }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.NotificationsActive, null, tint = Color(0xFFD97706), modifier = Modifier.size(15.dp))
                                Text("Reminder: $fmt", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    NoteExtrasHelper.cancelReminder(context, initial.id)
                                    extras = extras.copy(reminderAt = 0L)
                                }) { Text("Clear", fontSize = 11.sp) }
                            }
                        }

                        // BODY AREA: Either Bazar List (+ হিসাব), Checklist, or Full-Page Clean Writing Canvas with Exact Ruled Lines
                        if (isBazar) {
                            val totalBudget = items.sumOf { it.price }
                            val boughtTotal = items.filter { it.checked }.sumOf { it.price }
                            val remainingTotal = (totalBudget - boughtTotal).coerceAtLeast(0.0)

                            // Bazar Summary + Copy previous week
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(if (isBn) "মোট বাজার" else "Total List", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("৳ ${"%.0f".format(totalBudget)}", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Column {
                                        Text(if (isBn) "কেনা হয়েছে" else "Bought", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("৳ ${"%.0f".format(boughtTotal)}", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF10B981))
                                    }
                                    Column {
                                        Text(if (isBn) "বাকি" else "Remaining", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("৳ ${"%.0f".format(remainingTotal)}", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF59E0B))
                                    }
                                }

                                if (previousBazarNotes.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { showCopyWeekDialog = true },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isBn) "আগের সপ্তাহের তালিকা থেকে কপি করুন" else "Copy from previous week's list", fontSize = 12.sp)
                                    }
                                }
                            }

                            // Add bazar item bar
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = bazarName,
                                        onValueChange = { bazarName = it },
                                        label = { Text(if (isBn) "পণ্যের নাম (যেমন: চাল)" else "Item name") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.4f)
                                    )
                                    OutlinedTextField(
                                        value = bazarQty,
                                        onValueChange = { bazarQty = it },
                                        label = { Text(if (isBn) "পরিমাণ" else "Qty") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = bazarPrice,
                                        onValueChange = { bazarPrice = it.filter { c -> c.isDigit() || c == '.' } },
                                        label = { Text(if (isBn) "দাম (৳)" else "Price (৳)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(onClick = {
                                        val clean = bazarName.trim()
                                        if (clean.isNotEmpty()) {
                                            items.add(
                                                KeepChecklistItem(
                                                    id = UUID.randomUUID().toString(),
                                                    text = clean,
                                                    checked = false,
                                                    qty = bazarQty.trim(),
                                                    price = bazarPrice.toDoubleOrNull() ?: 0.0
                                                )
                                            )
                                            bazarName = ""
                                            bazarQty = ""
                                            bazarPrice = ""
                                        }
                                    }) {
                                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isBn) "যোগ" else "Add")
                                    }
                                }
                            }

                            items.forEachIndexed { idx, item ->
                                if (item.text.isNotBlank() || items.size == 1) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        IconButton(onClick = { items[idx] = item.copy(checked = !item.checked) }, modifier = Modifier.size(34.dp)) {
                                            Icon(
                                                if (item.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                                null,
                                                tint = if (item.checked) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = item.text.ifBlank { if (isBn) "নতুন পণ্য" else "Item" },
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                            if (item.qty.isNotBlank()) {
                                                Text(item.qty, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        OutlinedTextField(
                                            value = if (item.price > 0) item.price.toInt().toString() else "",
                                            onValueChange = { next ->
                                                val digits = next.filter { c -> c.isDigit() || c == '.' }
                                                items[idx] = item.copy(price = digits.toDoubleOrNull() ?: 0.0)
                                            },
                                            placeholder = { Text("৳0", fontSize = 12.sp) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.width(86.dp)
                                        )
                                        IconButton(onClick = { items.removeAt(idx) }, modifier = Modifier.size(30.dp)) {
                                            Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        } else if (isChecklist) {
                            items.forEachIndexed { idx, item ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    IconButton(onClick = { items[idx] = item.copy(checked = !item.checked) }, modifier = Modifier.size(34.dp)) {
                                        Icon(
                                            if (item.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                            null,
                                            tint = if (item.checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    BasicTextField(
                                        value = item.text,
                                        onValueChange = { next -> items[idx] = item.copy(text = next.take(500)) },
                                        textStyle = TextStyle(
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                                        decorationBox = { inner ->
                                            if (item.text.isEmpty()) Text(stringResource(R.string.note_list_item_hint), color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), fontSize = 14.sp)
                                            inner()
                                        }
                                    )
                                    IconButton(onClick = { items.removeAt(idx) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                            }
                            TextButton(onClick = { items.add(KeepChecklistItem(UUID.randomUUID().toString(), "", false)) }) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.note_add_list_item))
                            }
                        } else {
                            // Full-page borderless writing area with pixel-exact ruled lines!
                            val stepSp = when (extras.headingLevel) {
                                1 -> 34.sp
                                2 -> 30.sp
                                else -> 28.sp
                            }
                            val fontSizeSp = when (extras.headingLevel) {
                                1 -> 22.sp
                                2 -> 18.sp
                                else -> 15.sp
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 460.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(highlightTint?.copy(alpha = 0.18f) ?: Color.Transparent)
                                    .drawBehind {
                                        if (extras.ruled) {
                                            val lineStepPx = stepSp.toPx()
                                            val topOffsetPx = 6.dp.toPx()
                                            var y = topOffsetPx + lineStepPx - 3.dp.toPx()
                                            while (y < size.height) {
                                                drawLine(
                                                    color = ruleColor,
                                                    start = Offset(0f, y),
                                                    end = Offset(size.width, y),
                                                    strokeWidth = 1.25f
                                                )
                                                y += lineStepPx
                                            }
                                        }
                                    }
                                    .padding(top = 6.dp)
                            ) {
                                BasicTextField(
                                    value = content,
                                    onValueChange = { if (it.length <= 20000) content = it },
                                    textStyle = TextStyle(
                                        fontSize = fontSizeSp,
                                        lineHeight = stepSp,
                                        fontWeight = if (extras.bold) FontWeight.Bold else FontWeight.Normal,
                                        fontStyle = if (extras.italic) FontStyle.Italic else FontStyle.Normal,
                                        color = textTint ?: MaterialTheme.colorScheme.onBackground
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 440.dp),
                                    decorationBox = { inner ->
                                        if (content.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.note_body_hint),
                                                fontSize = fontSizeSp,
                                                lineHeight = stepSp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                            )
                                        }
                                        inner()
                                    }
                                )
                            }
                        }
                    }
                }

                // Bottom Floating Pill Toolbar (matching Screenshot 2 bottom pill + Bengali Dictation!)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp, start = 16.dp, end = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = { imagePicker.launch("image/*") }) {
                            Icon(Icons.Rounded.Image, contentDescription = "Photo", modifier = Modifier.size(21.dp))
                        }
                        // Voice-to-Text (Speech -> Bengali/English Written Text)
                        IconButton(onClick = { launchDictation(if (isBn) "bn-BD" else "en-US") }) {
                            Icon(
                                Icons.Rounded.RecordVoiceOver,
                                contentDescription = "Dictate Text",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        // Record audio clip
                        IconButton(onClick = {
                            if (isRecording) {
                                stopRecording()
                            } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                startRecording()
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }) {
                            Icon(
                                if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = "Record Audio",
                                tint = if (isRecording) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(onClick = { showDrawingDialog = true }) {
                            Icon(Icons.Rounded.Brush, contentDescription = "Draw", modifier = Modifier.size(21.dp))
                        }
                        if (!isBazar) {
                            IconButton(onClick = {
                                if (isChecklist) {
                                    content = items.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
                                    isChecklist = false
                                } else {
                                    val lines = content.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                                    items.clear()
                                    if (lines.isEmpty()) items.add(KeepChecklistItem(UUID.randomUUID().toString(), "", false))
                                    else lines.take(80).forEach { items.add(KeepChecklistItem(UUID.randomUUID().toString(), it.take(500), false)) }
                                    isChecklist = true
                                }
                            }) {
                                Icon(
                                    if (isChecklist) Icons.Rounded.Notes else Icons.Rounded.CheckBox,
                                    contentDescription = "Toggle Checklist",
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        IconButton(onClick = { onDismissAndSave(currentSnapshot()) }) {
                            Icon(Icons.Rounded.Check, contentDescription = "Save", tint = Color(0xFF10B981), modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }
    }

    if (showCopyWeekDialog) {
        AlertDialog(
            onDismissRequest = { showCopyWeekDialog = false },
            title = { Text(if (isBn) "আগের তালিকা থেকে কপি" else "Copy from Previous List", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(previousBazarNotes, key = { it.id }) { prev ->
                        val prevItems = parseChecklist(prev.itemsJson).filter { it.text.isNotBlank() }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .clickable {
                                    val existingNames = items.map { it.text.trim().lowercase() }.toSet()
                                    prevItems.forEach { p ->
                                        if (p.text.trim().lowercase() !in existingNames) {
                                            items.add(
                                                p.copy(id = UUID.randomUUID().toString(), checked = false)
                                            )
                                        }
                                    }
                                    showCopyWeekDialog = false
                                    Toast.makeText(
                                        context,
                                        if (isBn) "${prevItems.size}টি আইটেম কপি হয়েছে" else "Copied ${prevItems.size} items",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .padding(12.dp)
                        ) {
                            Text(prev.title.ifBlank { "Bazar List" }, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                "${prevItems.size} items · ৳${"%.0f".format(prevItems.sumOf { it.price })}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCopyWeekDialog = false }) { Text(stringResource(R.string.close)) }
            }
        )
    }

    if (showDrawingDialog) {
        NoteDrawingDialog(
            onDismiss = { showDrawingDialog = false },
            onSaved = { path ->
                extras = extras.copy(drawings = extras.drawings + path)
                showDrawingDialog = false
            }
        )
    }

    if (showReminderMenu) {
        AlertDialog(
            onDismissRequest = { showReminderMenu = false },
            title = { Text("Set Note Reminder", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "In 1 hour" to (System.currentTimeMillis() + 3600_000L),
                        "In 3 hours" to (System.currentTimeMillis() + 3 * 3600_000L),
                        "Tomorrow 9:00 AM" to Calendar.getInstance().apply {
                            add(Calendar.DAY_OF_YEAR, 1)
                            set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                        }.timeInMillis,
                        "Next week" to (System.currentTimeMillis() + 7L * 24 * 3600_000L)
                    ).forEach { (label, ms) ->
                        Button(
                            onClick = {
                                extras = extras.copy(reminderAt = ms)
                                NoteExtrasHelper.scheduleReminder(context, initial.id, title, content, ms)
                                Toast.makeText(context, "Reminder set: $label", Toast.LENGTH_SHORT).show()
                                showReminderMenu = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(label) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showReminderMenu = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun VaultPinDialog(
    isSetup: Boolean,
    onDismiss: () -> Unit,
    onVerified: () -> Unit
) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isSetup) "Create Notes PIN" else "Enter Notes PIN", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (isSetup) "Set a 4+ digit PIN to hide and protect private notes."
                    else "Enter your PIN to unlock hidden notes.",
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 12) pin = it; err = null },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    placeholder = { Text("••••") },
                    modifier = Modifier.fillMaxWidth()
                )
                err?.let { Text(it, fontSize = 11.sp, color = Color(0xFFDC2626)) }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (isSetup) {
                    if (pin.trim().length < 4) {
                        err = "Enter at least 4 characters."
                    } else {
                        NoteExtrasHelper.setVaultPin(context, pin)
                        onVerified()
                    }
                } else {
                    if (NoteExtrasHelper.verifyVaultPin(context, pin)) {
                        onVerified()
                    } else {
                        err = "Wrong PIN. Try again."
                    }
                }
            }) { Text(if (isSetup) "Save PIN" else "Unlock") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
