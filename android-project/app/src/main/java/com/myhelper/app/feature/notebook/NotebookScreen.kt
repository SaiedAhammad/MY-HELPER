package com.myhelper.app.feature.notebook

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.myhelper.app.R
import com.myhelper.app.core.data.NotebookNoteEntity
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date
import java.util.UUID

data class KeepChecklistItem(
    val id: String,
    val text: String,
    val checked: Boolean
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

private enum class KeepFilter {
    Notes, Pinned, Checklists, Archive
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
                add(KeepChecklistItem(id = id, text = text, checked = checked))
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
        arr.put(obj)
    }
    return arr.toString()
}

private fun parseLabels(csv: String): List<String> {
    return csv.split("|").map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10)
}

private fun serializeLabels(labels: List<String>): String {
    return labels.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10).joinToString("|")
}

@Composable
private fun resolveCardColors(colorId: String): Pair<Color, Color> {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val spec = KEEP_COLORS.firstOrNull { it.id == colorId } ?: KEEP_COLORS.first()
    if (spec.id == "default") {
        return MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.outline
    }
    return if (isDark) spec.darkBg to spec.darkBorder else spec.lightBg to spec.lightBorder
}

private fun copyNoteToClipboard(context: Context, note: NotebookNoteEntity, copiedMsg: String) {
    val sb = StringBuilder()
    if (note.title.isNotBlank()) sb.append(note.title.trim())
    if (note.isChecklist) {
        val items = parseChecklist(note.itemsJson)
        if (sb.isNotEmpty() && items.isNotEmpty()) sb.append("\n\n")
        items.filter { it.text.isNotBlank() }.forEachIndexed { index, item ->
            if (index > 0) sb.append('\n')
            sb.append(if (item.checked) "[x] " else "[ ] ").append(item.text.trim())
        }
    } else if (note.content.isNotBlank()) {
        if (sb.isNotEmpty()) sb.append("\n\n")
        sb.append(note.content.trim())
    }
    val text = sb.toString().trim()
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
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(KeepFilter.Notes) }
    var isGridView by remember { mutableStateOf(true) }
    var editingNote by remember { mutableStateOf<NotebookNoteEntity?>(null) }
    var deleteConfirmNote by remember { mutableStateOf<NotebookNoteEntity?>(null) }

    val filteredNotes = remember(notes, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        notes.filter { note ->
            val filterMatch = when (activeFilter) {
                KeepFilter.Notes -> !note.archived
                KeepFilter.Pinned -> !note.archived && note.pinned
                KeepFilter.Checklists -> !note.archived && note.isChecklist
                KeepFilter.Archive -> note.archived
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
        if (activeFilter == KeepFilter.Notes) filteredNotes.filter { it.pinned } else emptyList()
    }
    val otherNotes = remember(filteredNotes, activeFilter) {
        if (activeFilter == KeepFilter.Notes) filteredNotes.filter { !it.pinned } else filteredNotes
    }

    val copiedMsg = stringResource(R.string.note_copied)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.nav_notebook),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.notebook_subtitle),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { isGridView = !isGridView }) {
                Icon(
                    imageVector = if (isGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                    contentDescription = stringResource(R.string.note_toggle_layout)
                )
            }
            IconButton(onClick = onOpenMenu) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.menu_title)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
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

        // Google Keep Quick "Take a note..." bar
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val now = System.currentTimeMillis()
                        editingNote = NotebookNoteEntity(
                            id = UUID.randomUUID().toString(),
                            title = "",
                            content = "",
                            isChecklist = false,
                            itemsJson = "[]",
                            colorId = "default",
                            pinned = false,
                            archived = false,
                            labelsCsv = "",
                            createdAt = now,
                            updatedAt = now
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.note_take_placeholder),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val now = System.currentTimeMillis()
                        val initialItems = listOf(
                            KeepChecklistItem(UUID.randomUUID().toString(), "", false)
                        )
                        editingNote = NotebookNoteEntity(
                            id = UUID.randomUUID().toString(),
                            title = "",
                            content = "",
                            isChecklist = true,
                            itemsJson = serializeChecklist(initialItems),
                            colorId = "default",
                            pinned = false,
                            archived = false,
                            labelsCsv = "",
                            createdAt = now,
                            updatedAt = now
                        )
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckBox,
                        contentDescription = stringResource(R.string.note_new_checklist),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                KeepFilter.Notes to R.string.note_tab_notes,
                KeepFilter.Pinned to R.string.note_tab_pinned,
                KeepFilter.Checklists to R.string.note_tab_checklists,
                KeepFilter.Archive to R.string.note_tab_archive
            ).forEach { (filter, labelRes) ->
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { activeFilter = filter },
                    label = { Text(stringResource(labelRes), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (filteredNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (activeFilter == KeepFilter.Archive) Icons.Rounded.Archive else Icons.Rounded.StickyNote2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(
                            if (activeFilter == KeepFilter.Archive) R.string.note_archive_empty_title
                            else R.string.note_empty_title
                        ),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            if (activeFilter == KeepFilter.Archive) R.string.note_archive_empty_body
                            else R.string.note_empty_body
                        ),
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
                contentPadding = PaddingValues(top = 4.dp, bottom = 108.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (pinnedNotes.isNotEmpty()) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        Text(
                            text = stringResource(R.string.note_pinned_heading),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    items(pinnedNotes, key = { "pin_${it.id}" }) { note ->
                        KeepNoteCard(
                            note = note,
                            onClick = { editingNote = note },
                            onToggleChecklistItem = { itemId ->
                                val updated = parseChecklist(note.itemsJson).map {
                                    if (it.id == itemId) it.copy(checked = !it.checked) else it
                                }
                                onUpsertNote(
                                    note.copy(
                                        itemsJson = serializeChecklist(updated),
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                            },
                            onTogglePin = {
                                onUpsertNote(
                                    note.copy(
                                        pinned = !note.pinned,
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                            }
                        )
                    }
                    if (otherNotes.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = stringResource(R.string.note_others_heading),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                            )
                        }
                    }
                }

                items(otherNotes, key = { it.id }) { note ->
                    KeepNoteCard(
                        note = note,
                        onClick = { editingNote = note },
                        onToggleChecklistItem = { itemId ->
                            val updated = parseChecklist(note.itemsJson).map {
                                if (it.id == itemId) it.copy(checked = !it.checked) else it
                            }
                            onUpsertNote(
                                note.copy(
                                    itemsJson = serializeChecklist(updated),
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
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

    editingNote?.let { draftInitial ->
        NoteEditorDialog(
            initial = draftInitial,
            onDismissAndSave = { updated ->
                val items = parseChecklist(updated.itemsJson).filter { it.text.isNotBlank() }
                val hasBody = updated.title.isNotBlank() ||
                    (updated.isChecklist && items.isNotEmpty()) ||
                    (!updated.isChecklist && updated.content.isNotBlank())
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
            onRequestDelete = { note -> deleteConfirmNote = note }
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
    onClick: () -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onTogglePin: () -> Unit
) {
    val (bgColor, borderColor) = resolveCardColors(note.colorId)
    val checklist = remember(note.itemsJson) { parseChecklist(note.itemsJson) }
    val unchecked = remember(checklist) { checklist.filter { !it.checked } }
    val checked = remember(checklist) { checklist.filter { it.checked } }
    val labels = remember(note.labelsCsv) { parseLabels(note.labelsCsv) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                if (note.title.isNotBlank()) {
                    Text(
                        text = note.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = if (note.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = null,
                        tint = if (note.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (note.isChecklist) {
                Spacer(Modifier.height(6.dp))
                unchecked.take(6).forEach { item ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleChecklistItem(item.id) }
                            .padding(vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckBoxOutlineBlank,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp).padding(top = 1.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = item.text,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (unchecked.size > 6) {
                    Text(
                        text = "+${unchecked.size - 6}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 22.dp, top = 2.dp)
                    )
                }
                if (checked.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    checked.take(2).forEach { item ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleChecklistItem(item.id) }
                                .padding(vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckBox,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = item.text,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = TextDecoration.LineThrough,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else if (note.content.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = note.content,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 7,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (labels.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    labels.forEach { lbl ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(text = lbl, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteEditorDialog(
    initial: NotebookNoteEntity,
    onDismissAndSave: (NotebookNoteEntity) -> Unit,
    onCancel: () -> Unit,
    onCopy: (NotebookNoteEntity) -> Unit,
    onRequestDelete: (NotebookNoteEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var content by remember { mutableStateOf(initial.content) }
    var isChecklist by remember { mutableStateOf(initial.isChecklist) }
    val items = remember {
        mutableStateListOf<KeepChecklistItem>().apply {
            addAll(parseChecklist(initial.itemsJson))
        }
    }
    var colorId by remember { mutableStateOf(initial.colorId) }
    var pinned by remember { mutableStateOf(initial.pinned) }
    var archived by remember { mutableStateOf(initial.archived) }
    val labels = remember {
        mutableStateListOf<String>().apply {
            addAll(parseLabels(initial.labelsCsv))
        }
    }
    var showPalette by remember { mutableStateOf(false) }
    var showLabelInput by remember { mutableStateOf(false) }
    var newLabelText by remember { mutableStateOf("") }

    fun currentSnapshot(): NotebookNoteEntity = initial.copy(
        title = title,
        content = content,
        isChecklist = isChecklist,
        itemsJson = serializeChecklist(items.toList()),
        colorId = colorId,
        pinned = pinned,
        archived = archived,
        labelsCsv = serializeLabels(labels.toList())
    )

    val (bgColor, borderColor) = resolveCardColors(colorId)

    Dialog(
        onDismissRequest = { onDismissAndSave(currentSnapshot()) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 200) title = it },
                        placeholder = { Text(stringResource(R.string.note_title_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            pinned = !pinned
                            if (pinned) archived = false
                        }
                    ) {
                        Icon(
                            imageVector = if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(R.string.note_pin_toggle),
                            tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (isChecklist) {
                    items.forEachIndexed { idx, item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    items[idx] = item.copy(checked = !item.checked)
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = if (item.checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedTextField(
                                value = item.text,
                                onValueChange = { next ->
                                    items[idx] = item.copy(text = next.take(500))
                                },
                                placeholder = { Text(stringResource(R.string.note_list_item_hint), fontSize = 13.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { items.removeAt(idx) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            items.add(KeepChecklistItem(UUID.randomUUID().toString(), "", false))
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.note_add_list_item))
                    }
                } else {
                    OutlinedTextField(
                        value = content,
                        onValueChange = { if (it.length <= 20000) content = it },
                        placeholder = { Text(stringResource(R.string.note_body_hint)) },
                        minLines = 5,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (labels.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        labels.forEach { lbl ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                    .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(start = 4.dp)
                                        .size(14.dp)
                                        .clickable { labels.remove(lbl) }
                                )
                            }
                        }
                    }
                }

                if (showLabelInput) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newLabelText,
                            onValueChange = { newLabelText = it.take(32) },
                            placeholder = { Text(stringResource(R.string.note_label_hint), fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val clean = newLabelText.trim()
                                if (clean.isNotEmpty() && !labels.contains(clean) && labels.size < 10) {
                                    labels.add(clean)
                                    newLabelText = ""
                                }
                            }
                        ) {
                            Text(stringResource(R.string.note_add_label))
                        }
                    }
                }

                if (showPalette) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KEEP_COLORS.forEach { spec ->
                            val selected = colorId == spec.id
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(spec.swatchLight)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                                        shape = CircleShape
                                    )
                                    .clickable { colorId = spec.id },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color(0xFF16224A),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                val editedDate = remember(initial.updatedAt) {
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                        .format(Date(initial.updatedAt))
                }
                Text(
                    text = "${stringResource(R.string.note_edited_prefix)} $editedDate",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row {
                        IconButton(onClick = { showPalette = !showPalette }) {
                            Icon(Icons.Rounded.Palette, contentDescription = stringResource(R.string.note_color_label))
                        }
                        IconButton(
                            onClick = {
                                if (isChecklist) {
                                    content = items.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
                                    isChecklist = false
                                } else {
                                    val lines = content.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                                    items.clear()
                                    if (lines.isEmpty()) {
                                        items.add(KeepChecklistItem(UUID.randomUUID().toString(), "", false))
                                    } else {
                                        lines.take(80).forEach { line ->
                                            items.add(KeepChecklistItem(UUID.randomUUID().toString(), line.take(500), false))
                                        }
                                    }
                                    isChecklist = true
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (isChecklist) Icons.Rounded.Notes else Icons.Rounded.CheckBox,
                                contentDescription = stringResource(R.string.note_checklist_toggle)
                            )
                        }
                        IconButton(onClick = { showLabelInput = !showLabelInput }) {
                            Icon(Icons.Rounded.Label, contentDescription = stringResource(R.string.note_add_label))
                        }
                        IconButton(onClick = { onCopy(currentSnapshot()) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.note_copy))
                        }
                        IconButton(
                            onClick = {
                                archived = !archived
                                if (archived) pinned = false
                                onDismissAndSave(currentSnapshot())
                            }
                        ) {
                            Icon(
                                imageVector = if (archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                contentDescription = stringResource(R.string.note_archive_toggle)
                            )
                        }
                        if (initial.title.isNotBlank() || initial.content.isNotBlank() || initial.itemsJson != "[]") {
                            IconButton(onClick = { onRequestDelete(initial) }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.delete),
                                    tint = Color(0xFFE11D48)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onCancel) {
                        Text(stringResource(R.string.cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onDismissAndSave(currentSnapshot()) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text(stringResource(R.string.save), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
