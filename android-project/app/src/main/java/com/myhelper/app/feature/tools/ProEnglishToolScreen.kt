package com.myhelper.app.feature.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private enum class ProTone(val label: String) {
    Formal("Formal Client"),
    Friendly("Friendly Pro"),
    Proposal("Proposal"),
    Update("Update / Delay"),
    Short("Short"),
    Grammar("Grammar Fix")
}

private val PRO_QUICK_TEMPLATES = listOf(
    "কাজ শুরু" to "আমি এখনই কাজটা শুরু করছি এবং আপডেট জানাবো।",
    "ফাইল পাঠিয়েছি" to "আমি কাজ শেষ করে ফাইলগুলো পাঠিয়েছি। কোনো পরিবর্তন লাগলে জানাবেন।",
    "সময় লাগবে" to "ভালো কোয়ালিটির জন্য আরও একটু সময় লাগবে। কালকের মধ্যে দিয়ে দিবো।",
    "বিস্তারিত চাই" to "অনুগ্রহ করে কাজের বিস্তারিত রিকোয়ারমেন্ট ও ডেডলাইন শেয়ার করবেন?"
)

private fun polishClientEnglish(raw: String, tone: ProTone): String {
    var clean = raw.trim()
        .replace(Regex("\\s+"), " ")
        .replace(Regex("\\bi\\b"), "I")
        .replace(Regex("\\bim\\b", RegexOption.IGNORE_CASE), "I'm")
        .replace(Regex("\\bdont\\b", RegexOption.IGNORE_CASE), "don't")
        .replace(Regex("\\bcant\\b", RegexOption.IGNORE_CASE), "can't")
        .replace(Regex("\\bwont\\b", RegexOption.IGNORE_CASE), "won't")
        .replace(Regex("\\b(plz|pls)\\b", RegexOption.IGNORE_CASE), "please")
        .replace(Regex("\\bu\\b", RegexOption.IGNORE_CASE), "you")
        .replace(Regex("\\bur\\b", RegexOption.IGNORE_CASE), "your")
        .replace(Regex("\\b(thx|ty)\\b", RegexOption.IGNORE_CASE), "thank you")
        .replace(Regex("\\basap\\b", RegexOption.IGNORE_CASE), "as soon as possible")
        .replace(Regex("\\s+([,.!?])"), "$1")

    if (clean.isNotEmpty() && !clean.last().toString().matches(Regex("[.!?]"))) {
        clean += "."
    }
    if (clean.isNotEmpty()) {
        clean = clean.replaceFirstChar { it.uppercaseChar() }
    }

    return when (tone) {
        ProTone.Formal -> "Hello,\n\nI hope you are doing well. $clean Please let me know if you have any questions or need further clarification.\n\nBest regards,"
        ProTone.Friendly -> "Hi there,\n\nThanks for reaching out! $clean Feel free to message me anytime if you need anything else.\n\nBest,"
        ProTone.Proposal -> "Hello,\n\nI carefully reviewed your requirements and would be glad to help with this project. $clean I focus on clear communication, clean results, and on-time delivery.\n\nLooking forward to working with you!\n\nBest regards,"
        ProTone.Update -> "Hi,\n\nQuick update regarding your project: $clean Thank you for your patience and understanding—I will keep you posted.\n\nBest regards,"
        ProTone.Short, ProTone.Grammar -> clean
    }
}

@Composable
fun ProEnglishToolContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    var tone by remember { mutableStateOf(ProTone.Formal) }
    var baseEnglish by remember { mutableStateOf("") }
    var outputText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun runGenerate(sourceOverride: String? = null, toneOverride: ProTone? = null) {
        val src = (sourceOverride ?: inputText).trim()
        val chosenTone = toneOverride ?: tone
        if (src.isEmpty()) return
        scope.launch {
            busy = true
            val hasNonAscii = src.any { it.code > 127 }
            val result = if (hasNonAscii) {
                runCatching { googleTranslateViaHttp(src, "en", "auto") }
            } else {
                Result.success(src)
            }
            result.onSuccess { en ->
                baseEnglish = en
                outputText = polishClientEnglish(en, chosenTone)
            }.onFailure {
                Toast.makeText(context, "Could not translate. Check connection.", Toast.LENGTH_SHORT).show()
            }
            busy = false
        }
    }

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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "বাংলা বা সাধারণ ইংরেজিতে লিখুন — ক্লায়েন্টের জন্য সুন্দর ইংরেজি তৈরি হবে।",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PRO_QUICK_TEMPLATES.forEach { (label, text) ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            inputText = text
                            runGenerate(text, tone)
                        },
                        label = { Text(label, fontSize = 11.sp) }
                    )
                }
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("যেমন: আমি কাজটা কালকে শেষ করে পাঠাবো…") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 104.dp),
                shape = RoundedCornerShape(16.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProTone.entries.forEach { t ->
                    FilterChip(
                        selected = tone == t,
                        onClick = {
                            tone = t
                            if (baseEnglish.isNotBlank()) {
                                outputText = polishClientEnglish(baseEnglish, t)
                            }
                        },
                        label = { Text(t.label, fontSize = 11.sp) }
                    )
                }
            }

            Button(
                onClick = { runGenerate() },
                enabled = !busy && inputText.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text("Generate Professional English", fontWeight = FontWeight.Bold)
            }
        }

        if (outputText.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ready to Send", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Professional English", outputText))
                        Toast.makeText(context, "Message copied", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                    }
                }
                Text(outputText, fontSize = 14.sp, lineHeight = 22.sp)
            }
        }
    }
}
