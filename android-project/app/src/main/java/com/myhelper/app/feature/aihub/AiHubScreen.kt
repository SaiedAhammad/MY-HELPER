package com.myhelper.app.feature.aihub

import android.net.Uri
import android.webkit.CookieManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.myhelper.app.R
import com.myhelper.app.core.data.CustomAiEntity
import com.myhelper.app.core.data.WebAppEntity
import com.myhelper.app.feature.myapps.CustomTabsHelper
import java.util.UUID

data class AiHubItem(
    val id: String,
    val name: String,
    val url: String,
    val domain: String,
    val colorHex: Long,
    val isCustom: Boolean = false
)

val DEFAULT_AI_HUB = listOf(
    AiHubItem("chatgpt", "ChatGPT", "https://chatgpt.com", "chatgpt.com", 0xFF10A37FL),
    AiHubItem("claude", "Claude", "https://claude.ai", "claude.ai", 0xFFD97757L),
    AiHubItem("perplexity", "Perplexity", "https://www.perplexity.ai", "perplexity.ai", 0xFF20B8CDL),
    AiHubItem("gemini", "Gemini", "https://gemini.google.com", "gemini.google.com", 0xFF4E8BFFL),
    AiHubItem("notebooklm", "NotebookLM", "https://notebooklm.google.com", "notebooklm.google.com", 0xFF1B8A8FL)
)

@Composable
fun AiHubScreen(
    customAis: List<CustomAiEntity>,
    chromeTabAiIds: Set<String>,
    onToggleChromeMode: (aiId: String, useChrome: Boolean) -> Unit,
    onAddCustomAi: (CustomAiEntity) -> Unit,
    onDeleteCustomAi: (String) -> Unit,
    onLaunchWebApp: (WebAppEntity) -> Unit,
    onOpenMenu: () -> Unit
) {
    val context = LocalContext.current
    val surfaceArgb = MaterialTheme.colorScheme.surface.toArgb()
    var showAddDialog by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<AiHubItem?>(null) }

    val allItems = remember(customAis) {
        DEFAULT_AI_HUB + customAis.map {
            AiHubItem(
                id = it.id,
                name = it.name,
                url = it.url,
                domain = it.domain,
                colorHex = it.colorHex,
                isCustom = true
            )
        }
    }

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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.nav_ai_hub),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.ai_hub_subtitle),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        nameInput = ""
                        urlInput = ""
                        showAddDialog = true
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.ai_add_btn), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier
                        .size(42.dp)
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
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.webview_google_signin_tip),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 148.dp)
        ) {
            items(allItems, key = { it.id }) { item ->
                val logoUrl = "https://www.google.com/s2/favicons?domain=${Uri.encode(item.domain)}&sz=128"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .border(1.dp, Color(0x1A000000), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                SubcomposeAsyncImage(
                                    model = logoUrl,
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(7.dp),
                                    error = {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(item.colorHex)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = item.name.take(1).uppercase(),
                                                color = Color.White,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    },
                                    loading = {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(item.colorHex).copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = item.name.take(1).uppercase(),
                                                color = Color(item.colorHex),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                )
                            }
                            Column(modifier = Modifier.padding(start = 12.dp)) {
                                Text(
                                    item.name,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    item.domain,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (item.isCustom) {
                            IconButton(onClick = { deleteTarget = item }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    val useChrome = item.id in chromeTabAiIds
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (useChrome) {
                                    CustomTabsHelper.open(context, item.url, surfaceArgb)
                                } else {
                                    onLaunchWebApp(
                                        WebAppEntity(
                                            id = "ai_${item.id}",
                                            name = item.name,
                                            url = item.url,
                                            colorHex = item.colorHex,
                                            createdAt = 0L,
                                            updatedAt = 0L
                                        )
                                    )
                                }
                            }
                        ) {
                            Text(
                                text = stringResource(if (useChrome) R.string.ai_open_chrome else R.string.open),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = { onToggleChromeMode(item.id, !useChrome) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.OpenInBrowser,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(if (useChrome) R.string.ai_mode_chrome else R.string.ai_mode_app),
                                fontSize = 11.sp
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val cookieManager = CookieManager.getInstance()
                                cookieManager.setCookie("https://${item.domain}", "session=; Max-Age=0; Path=/")
                                cookieManager.flush()
                                Toast.makeText(context, R.string.ai_logged_out_toast, Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text(stringResource(R.string.ai_logout), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.ai_add_modal_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(stringResource(R.string.ai_name_label)) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text(stringResource(R.string.app_url_label)) },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cleanName = nameInput.trim()
                    val cleanUrl = urlInput.trim().let {
                        if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
                    }
                    val host = runCatching {
                        Uri.parse(cleanUrl).host?.removePrefix("www.").orEmpty()
                    }.getOrDefault("").ifBlank { cleanUrl }

                    if (cleanName.isNotEmpty() && cleanUrl.length > 8) {
                        onAddCustomAi(
                            CustomAiEntity(
                                id = "cai_${UUID.randomUUID()}",
                                name = cleanName,
                                url = cleanUrl,
                                domain = host,
                                colorHex = 0xFF1B8A8FL,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        showAddDialog = false
                    }
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.ai_remove_title)) },
            text = { Text(stringResource(R.string.ai_remove_body)) },
            confirmButton = {
                Button(onClick = {
                    onDeleteCustomAi(deleteTarget!!.id)
                    deleteTarget = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
