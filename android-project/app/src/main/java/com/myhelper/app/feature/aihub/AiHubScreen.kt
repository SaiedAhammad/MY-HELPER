package com.myhelper.app.feature.aihub

import android.webkit.CookieManager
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.core.data.WebAppEntity

data class AiHubItem(
    val id: String,
    val name: String,
    val url: String,
    val domain: String,
    val colorHex: Long
)

val DEFAULT_AI_HUB = listOf(
    AiHubItem("chatgpt", "ChatGPT", "https://chatgpt.com", "chatgpt.com", 0xFF10A37FL),
    AiHubItem("claude", "Claude", "https://claude.ai", "claude.ai", 0xFFD97757L),
    AiHubItem("perplexity", "Perplexity", "https://www.perplexity.ai", "perplexity.ai", 0xFF20B8CDL),
    AiHubItem("gemini", "Gemini", "https://gemini.google.com", "gemini.google.com", 0xFF4E8BFFL),
    AiHubItem("notebooklm", "NotebookLM", "https://notebooklm.google.com", "notebooklm.google.com", 0xFF7FF0E8L)
)

@Composable
fun AiHubScreen(
    onLaunchWebApp: (WebAppEntity) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp)
    ) {
        Text(
            text = "AI Hub",
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(16.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 124.dp)
        ) {
            items(DEFAULT_AI_HUB, key = { it.id }) { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(item.colorHex)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = item.name.take(1),
                                color = if (item.id == "notebooklm") Color.Black else Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            Text(item.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(item.domain, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            modifier = Modifier.weight(1f),
                            onClick = {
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
                        ) {
                            Text("Open")
                        }
                        OutlinedButton(
                            onClick = {
                                val cookieManager = CookieManager.getInstance()
                                cookieManager.setCookie("https://${item.domain}", "")
                                cookieManager.flush()
                            }
                        ) {
                            Text("Log out")
                        }
                    }
                }
            }
        }
    }
}
