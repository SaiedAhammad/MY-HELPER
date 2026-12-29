package com.myhelper.app.feature.tools

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ScreenTranslatorToolContent() {
    val context = LocalContext.current
    val isRunning by ScreenTranslatorService.running.collectAsState()
    var targetLang by remember { mutableStateOf("bn") }
    val hasOverlayPerm = Settings.canDrawOverlays(context)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "যেকোনো অ্যাপে থাকা লেখা অনুবাদ করতে ফ্লোটিং বাবল চালু করুন। বাবলে ট্যাপ করে যেকোনো কোণা থেকে ড্র্যাগ করে সিলেক্ট করলেই সাথে সাথে অনুবাদ দেখাবে।",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("Target language", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TRANSLATE_LANGUAGES.take(10).forEach { lang ->
                    FilterChip(
                        selected = targetLang == lang.code,
                        onClick = {
                            targetLang = lang.code
                            if (isRunning) {
                                context.startService(
                                    Intent(context, ScreenTranslatorService::class.java).apply {
                                        action = ScreenTranslatorService.ACTION_UPDATE_LANG
                                        putExtra(ScreenTranslatorService.EXTRA_TARGET_LANG, lang.code)
                                    }
                                )
                            }
                        },
                        label = { Text(lang.label, fontSize = 11.sp) }
                    )
                }
            }

            if (!hasOverlayPerm) {
                Button(
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("1. Allow Display Over Other Apps", fontWeight = FontWeight.Bold)
                }
            }

            Button(
                onClick = {
                    if (isRunning) {
                        ScreenTranslatorService.stop(context)
                    } else if (!Settings.canDrawOverlays(context)) {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    } else {
                        ScreenTranslatorPermissionActivity.launch(context, targetLang)
                    }
                },
                colors = if (isRunning) {
                    ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    if (isRunning) Icons.Rounded.Stop else Icons.Rounded.Crop,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isRunning) "Stop Floating Bubble" else "Start Screen Translator",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
