package com.myhelper.app.feature.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume

data class ToolLanguage(val code: String, val label: String)

val TRANSLATE_LANGUAGES = listOf(
    ToolLanguage("bn", "বাংলা"),
    ToolLanguage("en", "English"),
    ToolLanguage("hi", "हिन्दी"),
    ToolLanguage("ar", "العربية"),
    ToolLanguage("ur", "اردو"),
    ToolLanguage("es", "Español"),
    ToolLanguage("fr", "Français"),
    ToolLanguage("de", "Deutsch"),
    ToolLanguage("it", "Italiano"),
    ToolLanguage("pt", "Português"),
    ToolLanguage("ru", "Русский"),
    ToolLanguage("tr", "Türkçe"),
    ToolLanguage("ja", "日本語"),
    ToolLanguage("ko", "한국어"),
    ToolLanguage("zh-CN", "中文"),
    ToolLanguage("id", "Indonesia"),
    ToolLanguage("ms", "Melayu"),
    ToolLanguage("th", "ไทย"),
    ToolLanguage("vi", "Tiếng Việt"),
    ToolLanguage("nl", "Nederlands"),
    ToolLanguage("pl", "Polski"),
    ToolLanguage("el", "Ελληνικά")
)

suspend fun runMlKitOcrOnBitmap(bitmap: Bitmap): String {
    val image = InputImage.fromBitmap(bitmap, 0)
    val latin = recognizeWith(TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS), image)
    if (latin.length >= 6) return latin
    val dev = recognizeWith(TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()), image)
    if (dev.length > latin.length) return dev
    val zh = recognizeWith(TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build()), image)
    if (zh.length > latin.length) return zh
    val ja = recognizeWith(TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()), image)
    if (ja.length > latin.length) return ja
    val ko = recognizeWith(TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()), image)
    if (ko.length > latin.length) return ko
    return latin
}

private suspend fun recognizeWith(
    recognizer: com.google.mlkit.vision.text.TextRecognizer,
    image: InputImage
): String = suspendCancellableCoroutine { cont ->
    recognizer.process(image)
        .addOnSuccessListener { result ->
            recognizer.close()
            if (cont.isActive) cont.resume(result.text.trim())
        }
        .addOnFailureListener {
            recognizer.close()
            if (cont.isActive) cont.resume("")
        }
}

suspend fun googleTranslateViaHttp(text: String, targetLang: String, sourceLang: String = "auto"): String =
    withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext ""
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val endpoint = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sourceLang&tl=$targetLang&dt=t&q=$encoded"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 10000
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        try {
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONArray(body)
            val segments = root.optJSONArray(0) ?: return@withContext ""
            val sb = StringBuilder()
            for (i in 0 until segments.length()) {
                val seg = segments.optJSONArray(i) ?: continue
                sb.append(seg.optString(0))
            }
            sb.toString().trim()
        } finally {
            conn.disconnect()
        }
    }

@Composable
fun PictureTranslatorToolContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var ocrText by remember { mutableStateOf("") }
    var translatedText by remember { mutableStateOf("") }
    var targetLang by remember { mutableStateOf("bn") }
    var ocrBusy by remember { mutableStateOf(false) }
    var translateBusy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        val engine = TextToSpeech(context) {}
        tts = engine
        onDispose { engine.shutdown() }
    }

    fun decodeSampledBitmap(uri: Uri): Bitmap? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
    }.getOrNull()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            ocrBusy = true
            statusMsg = null
            translatedText = ""
            val bmp = withContext(Dispatchers.IO) { decodeSampledBitmap(uri) }
            if (bmp == null) {
                ocrBusy = false
                statusMsg = "Could not open this image."
                return@launch
            }
            pickedBitmap = bmp
            val extracted = runMlKitOcrOnBitmap(bmp)
            ocrBusy = false
            ocrText = extracted
            if (extracted.isNotBlank()) {
                translateBusy = true
                runCatching { googleTranslateViaHttp(extracted, targetLang) }
                    .onSuccess { translatedText = it }
                    .onFailure { statusMsg = "Translation failed. Check connection." }
                translateBusy = false
            } else {
                statusMsg = "No text detected automatically. You can type or paste it below."
            }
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 230.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                    .clickable { picker.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                if (pickedBitmap != null) {
                    Image(
                        bitmap = pickedBitmap!!.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).padding(6.dp)
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            Icons.Rounded.UploadFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text("Tap to select a photo", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("JPG, PNG, WebP · On-device OCR", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (ocrBusy) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Reading text from photo…", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
            }

            statusMsg?.let { msg ->
                Text(msg, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
            }

            OutlinedTextField(
                value = ocrText,
                onValueChange = { ocrText = it },
                label = { Text("Detected / pasted text") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                shape = RoundedCornerShape(16.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TRANSLATE_LANGUAGES.forEach { lang ->
                    FilterChip(
                        selected = targetLang == lang.code,
                        onClick = { targetLang = lang.code },
                        label = { Text(lang.label, fontSize = 11.sp) }
                    )
                }
            }

            Button(
                onClick = {
                    if (ocrText.isBlank()) return@Button
                    scope.launch {
                        translateBusy = true
                        statusMsg = null
                        runCatching { googleTranslateViaHttp(ocrText, targetLang) }
                            .onSuccess { translatedText = it }
                            .onFailure { statusMsg = "Translation failed. Check connection." }
                        translateBusy = false
                    }
                },
                enabled = !translateBusy && ocrText.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (translateBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text("Translate", fontWeight = FontWeight.Bold)
            }
        }

        if (translatedText.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Translated", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                    Row {
                        IconButton(onClick = {
                            runCatching {
                                tts?.language = Locale.forLanguageTag(targetLang)
                                tts?.speak(translatedText, TextToSpeech.QUEUE_FLUSH, null, "pic_tts")
                            }
                        }) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak")
                        }
                        IconButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Translated", translatedText))
                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                        }
                    }
                }
                Text(translatedText, fontSize = 14.sp, lineHeight = 22.sp)
            }
        }
    }
}
