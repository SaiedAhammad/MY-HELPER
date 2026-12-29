package com.myhelper.app.feature.notebook

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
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
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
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
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.DateFormat
import java.util.Calendar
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

private val HIGHLIGHT_SWATCHES = listOf("" to Color.Transparent, "#FEF08A" to Color(0xFFFEF08A), "#BBF7D0" to Color(0xFFBBF7D0), "#FBCFE8" to Color(0xFFFBCFE8), "#BAE6FD" to Color(0xFFBAE6FD))
private val TEXT_COLOR_SWATCHES = listOf("" to Color.Unspecified, "#0284C7" to Color(0xFF0284C7), "#059669" to Color(0xFF059669), "#DC2626" to Color(0xFFDC2626), "#7C3AED" to Color(0xFF7C3AED), "#D97706" to Color(0xFFD97706))

private enum class KeepFilter {
    Notes, Pinned, Checklists, Archive, Trash, Locked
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
    var vaultUnlocked by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val filteredNotes = remember(notes, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        notes.filter { note ->
            val extras = NoteExtrasHelper.parse(note.extrasJson)
            val isTrashed = extras.trashedAt > 0L
            val filterMatch = when (activeFilter) {
                KeepFilter.Notes -> !note.archived && !isTrashed && !extras.locked
                KeepFilter.Pinned -> !note.archived && !isTrashed && !extras.locked && note.pinned
                KeepFilter.Checklists -> !note.archived && !isTrashed && !extras.locked && note.isChecklist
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

        // Search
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

        // Quick composer bar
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
                        val initialItems = listOf(KeepChecklistItem(UUID.randomUUID().toString(), "", false))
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

        // Filter chips incl. Trash & Locked
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                KeepFilter.Notes to R.string.note_tab_notes,
                KeepFilter.Pinned to R.string.note_tab_pinned,
                KeepFilter.Checklists to R.string.note_tab_checklists,
                KeepFilter.Archive to R.string.note_tab_archive,
                KeepFilter.Trash to R.string.note_tab_trash,
                KeepFilter.Locked to R.string.note_tab_locked
            ).forEach { (filter, labelRes) ->
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = {
                        if (filter == KeepFilter.Locked && !vaultUnlocked) {
                            pendingPinAction = {
                                vaultUnlocked = true
                                activeFilter = KeepFilter.Locked
                            }
                            showPinDialog = true
                        } else {
                            activeFilter = filter
                        }
                    },
                    leadingIcon = if (filter == KeepFilter.Locked) {
                        { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp)) }
                    } else if (filter == KeepFilter.Trash) {
                        { Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(14.dp)) }
                    } else null,
                    label = { Text(stringResource(labelRes), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (filteredNotes.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = when (activeFilter) {
                            KeepFilter.Archive -> Icons.Rounded.Archive
                            KeepFilter.Trash -> Icons.Rounded.Delete
                            KeepFilter.Locked -> Icons.Rounded.Lock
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
                            KeepFilter.Trash -> "Trash is empty"
                            KeepFilter.Locked -> "No locked notes"
                            else -> stringResource(R.string.note_empty_title)
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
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
                                onUpsertNote(note.copy(itemsJson = serializeChecklist(updated), updatedAt = System.currentTimeMillis()))
                            },
                            onTogglePin = {
                                onUpsertNote(note.copy(pinned = !note.pinned, updatedAt = System.currentTimeMillis()))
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

    editingNote?.let { draftInitial ->
        NoteEditorDialog(
            initial = draftInitial,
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
    onClick: () -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onTogglePin: () -> Unit
) {
    val (bgColor, borderColor) = resolveCardColors(note.colorId)
    val extras = remember(note.extrasJson) { NoteExtrasHelper.parse(note.extrasJson) }
    val checklist = remember(note.itemsJson) { parseChecklist(note.itemsJson) }
    val unchecked = remember(checklist) { checklist.filter { !it.checked } }
    val checked = remember(checklist) { checklist.filter { it.checked } }
    val labels = remember(note.labelsCsv) { parseLabels(note.labelsCsv) }
    val highlight = parseColorHex(extras.highlightHex)
    val textTint = parseColorHex(extras.textColorHex)
    val ruleColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)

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
                    .drawBehind {
                        if (extras.ruled) {
                            val step = 20.dp.toPx()
                            var y = step
                            while (y < size.height) {
                                drawLine(ruleColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                y += step
                            }
                        }
                    }
                    .padding(14.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    if (note.title.isNotBlank()) {
                        Text(
                            text = note.title,
                            fontSize = if (extras.headingLevel == 1) 18.sp else 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = textTint ?: MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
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

                if (note.isChecklist) {
                    Spacer(Modifier.height(6.dp))
                    unchecked.take(5).forEach { item ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth().clickable { onToggleChecklistItem(item.id) }.padding(vertical = 2.dp)
                        ) {
                            Icon(Icons.Rounded.CheckBoxOutlineBlank, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(item.text, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (checked.isNotEmpty()) {
                        Text("+${checked.size} done", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                    }
                } else if (note.content.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = note.content,
                        fontSize = when (extras.headingLevel) {
                            1 -> 17.sp
                            2 -> 15.sp
                            else -> 13.sp
                        },
                        fontWeight = if (extras.bold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (extras.italic) FontStyle.Italic else FontStyle.Normal,
                        color = textTint ?: MaterialTheme.colorScheme.onSurface,
                        lineHeight = 19.sp,
                        maxLines = 7,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (highlight != null) {
                            Modifier.background(highlight.copy(alpha = 0.65f), RoundedCornerShape(4.dp)).padding(horizontal = 3.dp, vertical = 1.dp)
                        } else Modifier
                    )
                }

                if (extras.audioPaths.isNotEmpty() || extras.reminderAt > 0L || extras.locked || extras.trashedAt > 0L) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (extras.audioPaths.isNotEmpty()) {
                            Icon(Icons.Rounded.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        }
                        if (extras.drawings.isNotEmpty()) {
                            Icon(Icons.Rounded.Brush, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        }
                        if (extras.reminderAt > 0L) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(14.dp))
                        }
                        if (extras.locked) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFF7C3AED), modifier = Modifier.size(14.dp))
                        }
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
private fun NoteEditorDialog(
    initial: NotebookNoteEntity,
    onDismissAndSave: (NotebookNoteEntity) -> Unit,
    onCancel: () -> Unit,
    onCopy: (NotebookNoteEntity) -> Unit,
    onRequestPinSetup: (() -> Unit) -> Unit,
    onRequestPermanentDelete: (NotebookNoteEntity) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial.title) }
    var content by remember { mutableStateOf(initial.content) }
    var isChecklist by remember { mutableStateOf(initial.isChecklist) }
    val items = remember { mutableStateListOf<KeepChecklistItem>().apply { addAll(parseChecklist(initial.itemsJson)) } }
    var colorId by remember { mutableStateOf(initial.colorId) }
    var pinned by remember { mutableStateOf(initial.pinned) }
    var archived by remember { mutableStateOf(initial.archived) }
    val labels = remember { mutableStateListOf<String>().apply { addAll(parseLabels(initial.labelsCsv)) } }
    var extras by remember { mutableStateOf(NoteExtrasHelper.parse(initial.extrasJson)) }

    var showPalette by remember { mutableStateOf(false) }
    var showFormatBar by remember { mutableStateOf(false) }
    var showLabelInput by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showReminderMenu by remember { mutableStateOf(false) }
    var showDrawingDialog by remember { mutableStateOf(false) }
    var newLabelText by remember { mutableStateOf("") }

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

    val (bgColor, borderColor) = resolveCardColors(colorId)
    val textTint = parseColorHex(extras.textColorHex)
    val highlightTint = parseColorHex(extras.highlightHex)
    val ruleColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)

    Dialog(
        onDismissRequest = { onDismissAndSave(currentSnapshot()) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.fillMaxWidth(0.95f).padding(vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header row: Title + Pin + 3-dot Menu
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 200) title = it },
                        placeholder = { Text(stringResource(R.string.note_title_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { pinned = !pinned; if (pinned) archived = false }) {
                        Icon(
                            if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(R.string.note_pin_toggle),
                            tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(if (extras.reminderAt > 0L) "Change reminder" else "Set reminder") },
                                leadingIcon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showReminderMenu = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (extras.locked) "Unlock note" else "Lock with PIN") },
                                leadingIcon = { Icon(if (extras.locked) Icons.Rounded.LockOpen else Icons.Rounded.Lock, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    if (extras.locked) {
                                        extras = extras.copy(locked = false)
                                    } else if (NoteExtrasHelper.hasVaultPin(context)) {
                                        extras = extras.copy(locked = true, pinned = false)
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
                                leadingIcon = { Icon(if (archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, contentDescription = null) },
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
                                    leadingIcon = { Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        extras = extras.copy(trashedAt = 0L)
                                        onDismissAndSave(currentSnapshot())
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete forever", color = Color(0xFFE11D48)) },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFE11D48)) },
                                    onClick = {
                                        showMoreMenu = false
                                        onRequestPermanentDelete(initial)
                                    }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Move to Trash", color = Color(0xFFE11D48)) },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFE11D48)) },
                                    onClick = {
                                        showMoreMenu = false
                                        extras = extras.copy(trashedAt = System.currentTimeMillis())
                                        pinned = false
                                        onDismissAndSave(currentSnapshot())
                                    }
                                )
                            }
                        }
                    }
                }

                // Inline attached images & drawings preview
                val allMedia = extras.images.map { it to "img" } + extras.drawings.map { it to "draw" }
                if (allMedia.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        allMedia.forEach { (path, kind) ->
                            Box(modifier = Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))) {
                                AsyncImage(model = File(path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                Box(
                                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.65f)).clickable {
                                        extras = if (kind == "img") extras.copy(images = extras.images - path) else extras.copy(drawings = extras.drawings - path)
                                    },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }

                // Audio clip chips
                extras.audioPaths.forEachIndexed { idx, path ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)).padding(horizontal = 10.dp, vertical = 6.dp)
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
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play")
                        }
                        Text("Voice clip #${idx + 1}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { extras = extras.copy(audioPaths = extras.audioPaths - path) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(15.dp))
                        }
                    }
                }

                // Body / Checklist with optional Ruled Lines + rich text styling
                if (isChecklist) {
                    items.forEachIndexed { idx, item ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = { items[idx] = item.copy(checked = !item.checked) }, modifier = Modifier.size(34.dp)) {
                                Icon(if (item.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, contentDescription = null)
                            }
                            OutlinedTextField(
                                value = item.text,
                                onValueChange = { next -> items[idx] = item.copy(text = next.take(500)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { items.removeAt(idx) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    TextButton(onClick = { items.add(KeepChecklistItem(UUID.randomUUID().toString(), "", false)) }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.note_add_list_item))
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(highlightTint?.copy(alpha = 0.25f) ?: Color.Transparent)
                            .drawBehind {
                                if (extras.ruled) {
                                    val step = 26.dp.toPx()
                                    var y = step
                                    while (y < size.height) {
                                        drawLine(ruleColor, Offset(12f, y), Offset(size.width - 12f, y), strokeWidth = 1.2f)
                                        y += step
                                    }
                                }
                            }
                    ) {
                        OutlinedTextField(
                            value = content,
                            onValueChange = { if (it.length <= 20000) content = it },
                            placeholder = { Text(stringResource(R.string.note_body_hint)) },
                            minLines = 5,
                            maxLines = 12,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = when (extras.headingLevel) {
                                    1 -> 20.sp
                                    2 -> 17.sp
                                    else -> 14.sp
                                },
                                fontWeight = if (extras.bold) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (extras.italic) FontStyle.Italic else FontStyle.Normal,
                                color = textTint ?: MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Formatting toolbar (H1 / H2 / B / I / Highlight / Text Color / Ruled Lines)
                if (showFormatBar) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)).padding(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            FilterChip(selected = extras.headingLevel == 1, onClick = { extras = extras.copy(headingLevel = if (extras.headingLevel == 1) 0 else 1) }, label = { Text("H1", fontWeight = FontWeight.ExtraBold) })
                            FilterChip(selected = extras.headingLevel == 2, onClick = { extras = extras.copy(headingLevel = if (extras.headingLevel == 2) 0 else 2) }, label = { Text("H2", fontWeight = FontWeight.Bold) })
                            FilterChip(selected = extras.bold, onClick = { extras = extras.copy(bold = !extras.bold) }, label = { Icon(Icons.Rounded.FormatBold, contentDescription = "Bold", modifier = Modifier.size(16.dp)) })
                            FilterChip(selected = extras.italic, onClick = { extras = extras.copy(italic = !extras.italic) }, label = { Icon(Icons.Rounded.FormatItalic, contentDescription = "Italic", modifier = Modifier.size(16.dp)) })
                            FilterChip(selected = extras.ruled, onClick = { extras = extras.copy(ruled = !extras.ruled) }, label = { Text("Ruled") })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Highlight:", fontSize = 11.sp)
                            HIGHLIGHT_SWATCHES.forEach { (hex, c) ->
                                Box(
                                    modifier = Modifier.size(22.dp).clip(CircleShape).background(if (hex.isEmpty()) Color.White else c)
                                        .border(if (extras.highlightHex == hex) 2.dp else 1.dp, if (extras.highlightHex == hex) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                                        .clickable { extras = extras.copy(highlightHex = hex) }
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Color:", fontSize = 11.sp)
                            TEXT_COLOR_SWATCHES.forEach { (hex, c) ->
                                Box(
                                    modifier = Modifier.size(22.dp).clip(CircleShape).background(if (hex.isEmpty()) MaterialTheme.colorScheme.onSurface else c)
                                        .border(if (extras.textColorHex == hex) 2.dp else 1.dp, if (extras.textColorHex == hex) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                                        .clickable { extras = extras.copy(textColorHex = hex) }
                                )
                            }
                        }
                    }
                }

                // Active reminder badge
                if (extras.reminderAt > 0L) {
                    val fmt = remember(extras.reminderAt) { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(extras.reminderAt)) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(14.dp))
                        Text("Reminder: $fmt", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            NoteExtrasHelper.cancelReminder(context, initial.id)
                            extras = extras.copy(reminderAt = 0L)
                        }) { Text("Clear", fontSize = 11.sp) }
                    }
                }

                if (showPalette) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        KEEP_COLORS.forEach { spec ->
                            val selected = colorId == spec.id
                            Box(
                                modifier = Modifier.size(28.dp).clip(CircleShape).background(spec.swatchLight)
                                    .border(if (selected) 2.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f), CircleShape)
                                    .clickable { colorId = spec.id },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF16224A), modifier = Modifier.size(14.dp))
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // Attachment & Format bar
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = { imagePicker.launch("image/*") }) { Icon(Icons.Rounded.Image, contentDescription = "Add Image") }
                    IconButton(onClick = {
                        if (isRecording) {
                            stopRecording()
                        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            startRecording()
                        } else {
                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }) {
                        Icon(if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic, contentDescription = "Record Audio", tint = if (isRecording) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { showDrawingDialog = true }) { Icon(Icons.Rounded.Brush, contentDescription = "Draw") }
                    IconButton(onClick = { showFormatBar = !showFormatBar }) { Icon(Icons.Rounded.FormatBold, contentDescription = "Format") }
                    IconButton(onClick = { showPalette = !showPalette }) { Icon(Icons.Rounded.Palette, contentDescription = "Color") }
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
                    }) { Icon(if (isChecklist) Icons.Rounded.Notes else Icons.Rounded.CheckBox, contentDescription = "Checklist") }
                    IconButton(onClick = { showLabelInput = !showLabelInput }) { Icon(Icons.Rounded.Label, contentDescription = "Label") }
                    IconButton(onClick = { onCopy(currentSnapshot()) }) { Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy") }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onDismissAndSave(currentSnapshot()) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) { Text(stringResource(R.string.save), fontWeight = FontWeight.Bold) }
                }
            }
        }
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
