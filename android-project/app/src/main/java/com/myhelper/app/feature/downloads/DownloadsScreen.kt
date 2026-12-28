package com.myhelper.app.feature.downloads

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.R
import com.myhelper.app.core.data.DownloadEntity
import com.myhelper.app.core.util.FormatUtils

@Composable
fun DownloadsScreen(
    items: List<DownloadEntity>,
    onDelete: (String) -> Unit,
    onOpenMenu: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }

    val filtered = items.filter { item ->
        val matchesType = filter == "all" || item.fileType == filter
        val q = query.trim().lowercase()
        val matchesQuery = q.isEmpty() || item.fileName.lowercase().contains(q) || item.url.lowercase().contains(q)
        matchesType && matchesQuery
    }

    val active = filtered.filter { it.status in listOf("queued", "downloading", "paused") }
    val finished = filtered.filter { it.status in listOf("completed", "failed", "cancelled") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.nav_downloads),
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            IconButton(
                onClick = onOpenMenu,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            ) {
                Icon(
                    Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.menu_title),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp)
        )
        Spacer(Modifier.height(8.dp))

        val filterChips = listOf(
            "all" to R.string.filter_all,
            "image" to R.string.filter_images,
            "media" to R.string.filter_media,
            "document" to R.string.filter_docs,
            "other" to R.string.filter_other
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filterChips.forEach { (key, res) ->
                FilterChip(
                    selected = filter == key,
                    onClick = { filter = key },
                    label = { Text(stringResource(res)) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 148.dp)
        ) {
            item {
                Text(
                    stringResource(R.string.section_active),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            if (active.isEmpty()) {
                item { Text(stringResource(R.string.empty_active), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp) }
            } else {
                items(active, key = { it.id }) { item ->
                    DownloadItemCard(item, context, onDelete)
                }
            }

            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.section_finished),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            if (finished.isEmpty()) {
                item { Text(stringResource(R.string.empty_finished), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp) }
            } else {
                items(finished, key = { it.id }) { item ->
                    DownloadItemCard(item, context, onDelete)
                }
            }
        }
    }
}

@Composable
private fun DownloadItemCard(
    item: DownloadEntity,
    context: android.content.Context,
    onDelete: (String) -> Unit
) {
    val statusText = when (item.status) {
        "queued" -> stringResource(R.string.status_queued)
        "downloading" -> stringResource(R.string.status_downloading)
        "paused" -> stringResource(R.string.status_paused)
        "completed" -> stringResource(R.string.status_completed)
        "failed" -> stringResource(R.string.status_failed)
        "cancelled" -> stringResource(R.string.status_cancelled)
        else -> item.status
    }
    val progressMeta = if (item.status == "downloading" && item.totalBytes == 100L) {
        "${item.receivedBytes.coerceIn(0, 100)}%"
    } else {
        FormatUtils.formatBytes(item.receivedBytes)
    }

    val sourcePlatform = remember(item.url) { YtDlpEngine.detectSourcePlatform(item.url) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
            .padding(14.dp)
    ) {
        Text(
            item.fileName,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 2
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "$sourcePlatform · $statusText · $progressMeta" +
                if (item.speedBps > 0) " · ${FormatUtils.formatSpeed(item.speedBps)}" else "",
            fontSize = 12.sp,
            color = if (item.status == "failed") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!item.errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = item.errorMessage,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (item.status in listOf("downloading", "paused") && item.totalBytes > 0) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (item.receivedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (item.status == "downloading") {
                TextButton(onClick = { DownloadForegroundService.sendAction(context, DownloadForegroundService.ACTION_PAUSE, item.id) }) {
                    Text(stringResource(R.string.pause))
                }
            }
            if (item.status == "paused") {
                TextButton(onClick = { DownloadForegroundService.sendAction(context, DownloadForegroundService.ACTION_RESUME, item.id) }) {
                    Text(stringResource(R.string.resume))
                }
            }
            if (item.status == "failed" || item.status == "cancelled") {
                TextButton(onClick = { DownloadForegroundService.sendAction(context, DownloadForegroundService.ACTION_RETRY, item.id) }) {
                    Text(stringResource(R.string.retry))
                }
            }
            if (item.status == "completed" && item.localUri != null) {
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(Uri.parse(item.localUri), item.mimeType)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, item.fileName))
                }) {
                    Text(stringResource(R.string.open))
                }
                TextButton(onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = item.mimeType
                        putExtra(Intent.EXTRA_STREAM, Uri.parse(item.localUri))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(share, item.fileName))
                }) {
                    Text(stringResource(R.string.share))
                }
            }
            TextButton(onClick = { onDelete(item.id) }) {
                Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
