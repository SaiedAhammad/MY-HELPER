package com.myhelper.app.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.R
import com.myhelper.app.core.data.DownloadEntity
import com.myhelper.app.core.util.FormatUtils
import com.myhelper.app.ui.components.CircularDownloadButton
import com.myhelper.app.ui.components.HelperTab

@Composable
fun HomeScreen(
    urlInput: String,
    onUrlChange: (String) -> Unit,
    errorText: String?,
    featuredDownload: DownloadEntity?,
    totalSpeedBps: Long,
    onPrimaryAction: () -> Unit,
    onNavigate: (HelperTab) -> Unit,
    onOpenAddApp: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val mode = when (featuredDownload?.status) {
        "downloading" -> "downloading"
        "paused" -> "paused"
        else -> "idle"
    }
    val progress = if (featuredDownload != null && featuredDownload.totalBytes > 0) {
        (featuredDownload.receivedBytes.toFloat() / featuredDownload.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val buttonLabel = when (mode) {
        "downloading" -> stringResource(R.string.pause)
        "paused" -> stringResource(R.string.resume)
        else -> stringResource(R.string.download)
    }
    val sublabel = if (mode != "idle" && featuredDownload != null && featuredDownload.totalBytes > 0) {
        "${(progress * 100).toInt()}%"
    } else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp, bottom = 124.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(R.drawable.robot_helper),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.app_name),
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(Modifier.height(24.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = onUrlChange,
                placeholder = { Text(stringResource(R.string.link_placeholder), fontSize = 14.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                ),
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                clipboard.getText()?.text?.let { onUrlChange(it.trim()) }
            }) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.paste), fontWeight = FontWeight.SemiBold)
            }
        }

        if (errorText != null) {
            Spacer(Modifier.height(8.dp))
            Text(errorText, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.fillMaxWidth())
        }

        Spacer(Modifier.height(28.dp))

        CircularDownloadButton(
            mode = mode,
            progress = progress,
            label = buttonLabel,
            sublabel = sublabel,
            onClick = onPrimaryAction
        )

        Spacer(Modifier.height(14.dp))
        Text(
            text = "${stringResource(R.string.live_speed)}: ${FormatUtils.formatSpeed(totalSpeedBps)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = featuredDownload?.fileName ?: stringResource(R.string.ready_to_download),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            maxLines = 1
        )

        Spacer(Modifier.height(28.dp))

        Text(
            text = stringResource(R.string.tools_title),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolCard(
                icon = Icons.Rounded.Download,
                title = stringResource(R.string.nav_downloads),
                subtitle = stringResource(R.string.tool_downloads_sub),
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(HelperTab.Downloads) }
            )
            ToolCard(
                icon = Icons.Rounded.GridView,
                title = stringResource(R.string.nav_my_apps),
                subtitle = stringResource(R.string.tool_my_apps_sub),
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(HelperTab.MyApps) }
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolCard(
                icon = Icons.Rounded.Add,
                title = stringResource(R.string.tool_add_app),
                subtitle = stringResource(R.string.tool_add_app_sub),
                modifier = Modifier.weight(1f),
                onClick = onOpenAddApp
            )
            ToolCard(
                icon = Icons.Rounded.Settings,
                title = stringResource(R.string.nav_settings),
                subtitle = stringResource(R.string.tool_settings_sub),
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(HelperTab.Settings) }
            )
        }
    }
}

@Composable
private fun ToolCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}
