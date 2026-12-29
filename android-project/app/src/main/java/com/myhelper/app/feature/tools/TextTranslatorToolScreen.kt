package com.myhelper.app.feature.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

private data class TextLang(val code: String, val label: String, val ttsTag: String)

private val TEXT_TRANSLATE_LANGS = listOf(
    TextLang("auto", "Auto Detect", "en-US"),
    TextLang("bn", "বাংলা (Bengali)", "bn-BD"),
    TextLang("en", "English", "en-US"),
    TextLang("hi", "हिन्दी (Hindi)", "hi-IN"),
    TextLang("ar", "العربية (Arabic)", "ar-SA"),
    TextLang("ur", "اردو (Urdu)", "ur-PK"),
    TextLang("es", "Español (Spanish)", "es-ES"),
    TextLang("fr", "Français (French)", "fr-FR"),
    TextLang("de", "Deutsch (German)", "de-DE"),
    TextLang("it", "Italiano (Italian)", "it-IT"),
    TextLang("pt", "Português (Portuguese)", "pt-BR"),
    TextLang("ru", "Русский (Russian)", "ru-RU"),
    TextLang("tr", "Türkçe (Turkish)", "tr-TR"),
    TextLang("ja", "日本語 (Japanese)", "ja-JP"),
    TextLang("ko", "한국어 (Korean)", "ko-KR"),
    TextLang("zh-CN", "中文 (Chinese)", "zh-CN"),
    TextLang("id", "Bahasa Indonesia", "id-ID"),
    TextLang("ms", "Bahasa Melayu", "ms-MY"),
    TextLang("th", "ไทย (Thai)", "th-TH"),
    TextLang("vi", "Tiếng Việt", "vi-VN"),
    TextLang("nl", "Nederlands (Dutch)", "nl-NL"),
    TextLang("pl", "Polski (Polish)", "pl-PL"),
    TextLang("el", "Ελληνικά (Greek)", "el-GR")
)

private val TEXT_TARGET_LANGS = TEXT_TRANSLATE_LANGS.filter { it.code != "auto" }

private data class TextHistoryItem(
    val source: String,
    val target: String,
    val sourceLang: String,
    val targetLang: String
)

private const val TEXT_TR_PREFS = "myhelper_text_translator_prefs"
private const val TEXT_TR_HISTORY_KEY = "history_json"

private val textTrHttp = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(15, TimeUnit.SECONDS)
    .build()

@Composable
fun TextTranslatorToolContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBn = remember(context) {
        val lang = context.resources.configuration.locales[0]?.language.orEmpty()
        lang.equals("bn", ignoreCase = true)
    }

    var sourceLang by remember { mutableStateOf(TEXT_TRANSLATE_LANGS[0]) }
    var targetLang by remember {
        mutableStateOf(
            if (isBn) TEXT_TARGET_LANGS.first { it.code == "en" }
            else TEXT_TARGET_LANGS.first { it.code == "bn" }
        )
    }
    var detectedLangCode by remember { mutableStateOf("") }
    var showSourceMenu by remember { mutableStateOf(false) }
    var showTargetMenu by remember { mutableStateOf(false) }

    var inputText by remember { mutableStateOf("") }
    var outputText by remember { mutableStateOf("") }
    var autoTranslate by remember { mutableStateOf(true) }
    var isTranslating by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(loadTextTrHistory(context)) }
    var ttsReady by remember { mutableStateOf(false) }

    val tts = remember {
        TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    fun speak(text: String, langCode: String) {
        if (!ttsReady || text.isBlank()) return
        val tag = TEXT_TRANSLATE_LANGS.find { it.code.equals(langCode, true) }?.ttsTag ?: langCode
        runCatching {
            tts.language = Locale.forLanguageTag(tag)
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ttr_${System.currentTimeMillis()}")
        }
    }

    fun runTranslate(text: String, sl: TextLang, tl: TextLang, saveToHistory: Boolean) {
        val clean = text.trim()
        if (clean.isBlank()) {
            outputText = ""
            detectedLangCode = ""
            return
        }
        isTranslating = true
        scope.launch {
            val result = translateTextWithFallback(clean, sl.code, tl.code)
            isTranslating = false
            result.onSuccess { (translated, detected) ->
                outputText = translated
                detectedLangCode = detected
                if (saveToHistory && translated.isNotBlank()) {
                    val effectiveSource = if (sl.code == "auto") detected.ifBlank { "auto" } else sl.code
                    val item = TextHistoryItem(clean, translated, effectiveSource, tl.code)
                    val updated = (listOf(item) + history.filterNot {
                        it.source == item.source && it.targetLang == item.targetLang
                    }).take(20)
                    history = updated
                    saveTextTrHistory(context, updated)
                }
            }.onFailure {
                Toast.makeText(context, R.string.tool_translate_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Debounced live translation while typing
    LaunchedEffect(inputText, sourceLang, targetLang, autoTranslate) {
        if (!autoTranslate) return@LaunchedEffect
        val clean = inputText.trim()
        if (clean.isBlank()) {
            outputText = ""
            detectedLangCode = ""
            return@LaunchedEffect
        }
        delay(650L)
        val result = translateTextWithFallback(clean, sourceLang.code, targetLang.code)
        result.onSuccess { (translated, detected) ->
            outputText = translated
            detectedLangCode = detected
        }
    }

    val quickPhrases = remember(sourceLang, isBn) {
        when {
            sourceLang.code == "en" -> listOf(
                "How are you today?",
                "Thank you for your help!",
                "Please share the details.",
                "I will update you shortly."
            )
            sourceLang.code == "bn" || isBn -> listOf(
                "কেমন আছেন?",
                "ধন্যবাদ, খুব ভালো লাগলো।",
                "দয়া করে একটু সময় দিন।",
                "আমি কাজটি শেষ করে জানাচ্ছি।"
            )
            else -> listOf(
                "How are you today?",
                "Thank you for your help!",
                "Please share the details.",
                "I will update you shortly."
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Main Translator Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF06B6D4), Color(0xFF2563EB)))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.tool_text_translator),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.tool_text_translator_desc),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isBn) "অটো" else "Auto",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                    Switch(
                        checked = autoTranslate,
                        onCheckedChange = { autoTranslate = it }
                    )
                }
            }

            // Source <-> Target selector bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .clickable { showSourceMenu = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = sourceLang.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = showSourceMenu,
                        onDismissRequest = { showSourceMenu = false }
                    ) {
                        TEXT_TRANSLATE_LANGS.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text(lang.label, fontSize = 13.sp) },
                                onClick = {
                                    sourceLang = lang
                                    showSourceMenu = false
                                }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .clickable {
                            val resolved = if (sourceLang.code == "auto") {
                                TEXT_TARGET_LANGS.find { it.code.equals(detectedLangCode, true) }
                                    ?: if (targetLang.code == "bn") TEXT_TARGET_LANGS.first { it.code == "en" }
                                    else TEXT_TARGET_LANGS.first { it.code == "bn" }
                            } else {
                                TEXT_TARGET_LANGS.find { it.code == sourceLang.code }
                                    ?: TEXT_TARGET_LANGS.first()
                            }
                            val nextSource = TEXT_TRANSLATE_LANGS.find { it.code == targetLang.code }
                                ?: TEXT_TRANSLATE_LANGS.first()
                            val nextTarget = if (resolved.code == nextSource.code) {
                                if (nextSource.code == "bn") TEXT_TARGET_LANGS.first { it.code == "en" }
                                else TEXT_TARGET_LANGS.first { it.code == "bn" }
                            } else resolved
                            sourceLang = nextSource
                            targetLang = nextTarget
                            if (outputText.isNotBlank()) {
                                val oldIn = inputText
                                inputText = outputText
                                outputText = oldIn
                                detectedLangCode = ""
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.SwapHoriz,
                        contentDescription = "Swap languages",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .clickable { showTargetMenu = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = targetLang.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = showTargetMenu,
                        onDismissRequest = { showTargetMenu = false }
                    ) {
                        TEXT_TARGET_LANGS.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text(lang.label, fontSize = 13.sp) },
                                onClick = {
                                    targetLang = lang
                                    showTargetMenu = false
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { if (it.length <= 5000) inputText = it },
                placeholder = {
                    Text(
                        if (isBn) "যে লেখাটি অনুবাদ করবেন তা এখানে লিখুন বা পেস্ট করুন…"
                        else "Type or paste text to translate…"
                    )
                },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isNotBlank()) {
                                val clipped = clip.take(5000)
                                inputText = clipped
                                runTranslate(clipped, sourceLang, targetLang, saveToHistory = true)
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.paste), fontSize = 12.sp)
                    }
                    if (inputText.isNotBlank()) {
                        IconButton(
                            modifier = Modifier.size(32.dp),
                            onClick = {
                                val code = if (sourceLang.code == "auto") detectedLangCode.ifBlank { "en" } else sourceLang.code
                                speak(inputText, code)
                            }
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            modifier = Modifier.size(32.dp),
                            onClick = {
                                inputText = ""
                                outputText = ""
                                detectedLangCode = ""
                            }
                        ) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Text(
                    text = "${inputText.length} / 5000",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = inputText.isNotBlank() && !isTranslating,
                onClick = { runTranslate(inputText, sourceLang, targetLang, saveToHistory = true) }
            ) {
                Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.tool_translate_btn),
                    fontWeight = FontWeight.Bold
                )
            }

            if (isTranslating) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPhrases.forEach { phrase ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            inputText = phrase
                            runTranslate(phrase, sourceLang, targetLang, saveToHistory = true)
                        },
                        label = { Text(phrase, fontSize = 11.sp) }
                    )
                }
            }
        }

        // Output card
        if (outputText.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        RoundedCornerShape(24.dp)
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = targetLang.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (sourceLang.code == "auto" && detectedLangCode.isNotBlank()) {
                            val detLabel = TEXT_TRANSLATE_LANGS.find {
                                it.code.equals(detectedLangCode, true)
                            }?.label ?: detectedLangCode.uppercase()
                            Text(
                                text = "← $detLabel",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row {
                        IconButton(
                            modifier = Modifier.size(34.dp),
                            onClick = { speak(outputText, targetLang.code) }
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            modifier = Modifier.size(34.dp),
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, outputText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, targetLang.label))
                            }
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            modifier = Modifier.size(34.dp),
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("MyHelper Translation", outputText))
                                Toast.makeText(context, R.string.note_copied, Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Text(
                    text = outputText,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Recent translations history
        if (history.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isBn) "সাম্প্রতিক অনুবাদ" else "Recent Translations",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            history = emptyList()
                            saveTextTrHistory(context, emptyList())
                        }
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (isBn) "মুছুন" else "Clear",
                            fontSize = 11.sp,
                            color = Color(0xFFEF4444)
                        )
                    }
                }
                history.take(8).forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .clickable {
                                sourceLang = TEXT_TRANSLATE_LANGS.find {
                                    it.code.equals(item.sourceLang, true)
                                } ?: TEXT_TRANSLATE_LANGS[0]
                                targetLang = TEXT_TARGET_LANGS.find {
                                    it.code.equals(item.targetLang, true)
                                } ?: TEXT_TARGET_LANGS[0]
                                inputText = item.source
                                outputText = item.target
                                detectedLangCode = ""
                            }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${item.sourceLang.uppercase()} → ${item.targetLang.uppercase()}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = item.source,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.target,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private suspend fun translateTextWithFallback(
    text: String,
    sourceCode: String,
    targetCode: String
): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
    // Primary: Google Translate gtx
    val gtx = runCatching {
        val enc = URLEncoder.encode(text, "UTF-8")
        val url =
            "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sourceCode&tl=$targetCode&dt=t&q=$enc"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0")
            .build()
        textTrHttp.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("HTTP ${res.code}")
            val body = res.body?.string().orEmpty()
            val arr = JSONArray(body)
            val sentences = arr.getJSONArray(0)
            val sb = StringBuilder()
            for (i in 0 until sentences.length()) {
                sb.append(sentences.getJSONArray(i).optString(0, ""))
            }
            val detected = arr.optString(2, sourceCode)
            val out = sb.toString().trim()
            if (out.isBlank()) error("Empty")
            out to detected
        }
    }
    if (gtx.isSuccess) return@withContext gtx

    // Fallback: free MyMemory API
    runCatching {
        val enc = URLEncoder.encode(text.take(500), "UTF-8")
        val pairSl = if (sourceCode == "auto") "autodetect" else sourceCode
        val url = "https://api.mymemory.translated.net/get?q=$enc&langpair=$pairSl%7C$targetCode"
        val req = Request.Builder().url(url).header("User-Agent", "MyHelper/1.0").build()
        textTrHttp.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("HTTP ${res.code}")
            val json = JSONObject(res.body?.string().orEmpty())
            val out = json.optJSONObject("responseData")?.optString("translatedText", "").orEmpty().trim()
            if (out.isBlank()) error("Empty")
            out to sourceCode
        }
    }
}

private fun loadTextTrHistory(context: Context): List<TextHistoryItem> {
    return runCatching {
        val raw = context.getSharedPreferences(TEXT_TR_PREFS, Context.MODE_PRIVATE)
            .getString(TEXT_TR_HISTORY_KEY, null) ?: return emptyList()
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    TextHistoryItem(
                        source = o.optString("s"),
                        target = o.optString("t"),
                        sourceLang = o.optString("sl", "auto"),
                        targetLang = o.optString("tl", "en")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

private fun saveTextTrHistory(context: Context, items: List<TextHistoryItem>) {
    runCatching {
        val arr = JSONArray()
        items.take(20).forEach {
            arr.put(
                JSONObject()
                    .put("s", it.source)
                    .put("t", it.target)
                    .put("sl", it.sourceLang)
                    .put("tl", it.targetLang)
            )
        }
        context.getSharedPreferences(TEXT_TR_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(TEXT_TR_HISTORY_KEY, arr.toString())
            .apply()
    }
}
