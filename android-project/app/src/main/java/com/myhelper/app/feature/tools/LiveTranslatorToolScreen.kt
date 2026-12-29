package com.myhelper.app.feature.tools

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.myhelper.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

private data class LangChoice(val code: String, val localeTag: String, val label: String)

private val TRANSLATION_LANGUAGES = listOf(
    LangChoice("bn", "bn-BD", "Bengali (বাংলা)"),
    LangChoice("en", "en-US", "English"),
    LangChoice("ar", "ar-SA", "Arabic (العربية)"),
    LangChoice("hi", "hi-IN", "Hindi (हिन्दी)"),
    LangChoice("es", "es-ES", "Spanish"),
    LangChoice("fr", "fr-FR", "French"),
    LangChoice("de", "de-DE", "German"),
    LangChoice("ja", "ja-JP", "Japanese"),
    LangChoice("ur", "ur-PK", "Urdu"),
)

private val translateClient = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(15, TimeUnit.SECONDS)
    .build()

@Composable
fun LiveTranslatorToolContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var pendingMicAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPerm = granted
        if (granted) {
            pendingMicAction?.invoke()
        } else {
            Toast.makeText(context, R.string.tool_mic_permission_needed, Toast.LENGTH_SHORT).show()
        }
        pendingMicAction = null
    }

    fun withMicPermission(block: () -> Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            hasAudioPerm = true
            block()
        } else {
            pendingMicAction = block
            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Live Translation state
    var targetLang by remember { mutableStateOf(TRANSLATION_LANGUAGES[0]) }
    var spokenInput by remember { mutableStateOf("") }
    var translatedOutput by remember { mutableStateOf("") }
    var translating by remember { mutableStateOf(false) }
    var listeningTranslate by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }

    // Transcribe Audio state (stacked directly below Live Translation)
    var transcribeLang by remember { mutableStateOf(TRANSLATION_LANGUAGES[1]) }
    var listeningTranscribe by remember { mutableStateOf(false) }
    var transcriptOutput by remember { mutableStateOf("") }
    var partialTranscript by remember { mutableStateOf("") }
    var recordingClip by remember { mutableStateOf(false) }
    var recordedClipFile by remember { mutableStateOf<File?>(null) }
    var selectedAudioLabel by remember { mutableStateOf<String?>(null) }

    var activeRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }

    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
            }
        }
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecognizer?.destroy() }
            runCatching {
                activeRecorder?.stop()
                activeRecorder?.release()
            }
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    fun performTranslation(source: String, speakResult: Boolean) {
        val clean = source.trim()
        if (clean.isBlank()) return
        translating = true
        scope.launch {
            val result = translateTextPublic(clean, targetLang.code)
            translating = false
            result.onSuccess { out ->
                translatedOutput = out
                if (speakResult && ttsReady && out.isNotBlank()) {
                    tts.language = Locale.forLanguageTag(targetLang.localeTag)
                    tts.speak(out, TextToSpeech.QUEUE_FLUSH, null, "tr_${System.currentTimeMillis()}")
                }
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    err.message ?: context.getString(R.string.tool_translate_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun stopSpeechRecognizer() {
        runCatching {
            activeRecognizer?.stopListening()
            activeRecognizer?.destroy()
        }
        activeRecognizer = null
        listeningTranslate = false
        listeningTranscribe = false
        partialTranscript = ""
    }

    fun startSpeechCapture(mode: String, localeTag: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Toast.makeText(context, R.string.tool_speech_unavailable, Toast.LENGTH_LONG).show()
            return
        }
        stopSpeechRecognizer()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        activeRecognizer = recognizer
        if (mode == "translate") listeningTranslate = true else listeningTranscribe = true

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                listeningTranslate = false
                listeningTranscribe = false
            }

            override fun onError(error: Int) {
                listeningTranslate = false
                listeningTranscribe = false
                partialTranscript = ""
                if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_CLIENT) {
                    Toast.makeText(context, R.string.tool_speech_retry, Toast.LENGTH_SHORT).show()
                }
            }

            override fun onResults(results: Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                partialTranscript = ""
                listeningTranslate = false
                listeningTranscribe = false
                if (spoken.isNotBlank()) {
                    if (mode == "translate") {
                        spokenInput = spoken
                        performTranslation(spoken, speakResult = true)
                    } else {
                        transcriptOutput = if (transcriptOutput.isBlank()) {
                            spoken
                        } else {
                            "$transcriptOutput\n$spoken"
                        }
                    }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val chunk = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (chunk.isNotBlank()) {
                    if (mode == "translate") {
                        spokenInput = chunk
                    } else {
                        partialTranscript = chunk
                    }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.startListening(intent)
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedAudioLabel = queryDisplayName(context, uri)
            Toast.makeText(
                context,
                context.getString(R.string.tool_audio_loaded_hint, selectedAudioLabel ?: "audio"),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1) Top Tool: Live Translation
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tool_live_translator),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.tool_live_translator_desc),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = stringResource(R.string.tool_target_language),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TRANSLATION_LANGUAGES.forEach { lang ->
                    FilterChip(
                        selected = targetLang.code == lang.code,
                        onClick = { targetLang = lang },
                        label = { Text(lang.label, fontSize = 12.sp) }
                    )
                }
            }

            OutlinedTextField(
                value = spokenInput,
                onValueChange = { spokenInput = it },
                label = { Text(stringResource(R.string.tool_spoken_or_text)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (listeningTranslate) {
                            stopSpeechRecognizer()
                        } else {
                            withMicPermission { startSpeechCapture("translate", Locale.getDefault().toLanguageTag()) }
                        }
                    }
                ) {
                    Icon(
                        if (listeningTranslate) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (listeningTranslate) R.string.tool_stop_listening else R.string.tool_speak_translate
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    enabled = spokenInput.isNotBlank() && !translating,
                    onClick = { performTranslation(spokenInput, speakResult = true) }
                ) {
                    Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.tool_translate_btn), fontSize = 12.sp)
                }
            }

            if (translating) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (translatedOutput.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = targetLang.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row {
                            IconButton(
                                modifier = Modifier.size(28.dp),
                                onClick = {
                                    if (ttsReady) {
                                        tts.language = Locale.forLanguageTag(targetLang.localeTag)
                                        tts.speak(translatedOutput, TextToSpeech.QUEUE_FLUSH, null, "tr_replay")
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(17.dp))
                            }
                            IconButton(
                                modifier = Modifier.size(28.dp),
                                onClick = { copyText(context, translatedOutput) }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Text(
                        text = translatedOutput,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // 2) Bottom Tool (stacked right below): Transcribe Audio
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tool_transcribe_audio),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.tool_transcribe_audio_desc),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TRANSLATION_LANGUAGES.forEach { lang ->
                    FilterChip(
                        selected = transcribeLang.code == lang.code,
                        onClick = { transcribeLang = lang },
                        label = { Text(lang.label, fontSize = 12.sp) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (listeningTranscribe) {
                            stopSpeechRecognizer()
                        } else {
                            withMicPermission { startSpeechCapture("transcribe", transcribeLang.localeTag) }
                        }
                    }
                ) {
                    Icon(
                        if (listeningTranscribe) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (listeningTranscribe) R.string.tool_stop_listening else R.string.tool_live_transcribe_btn
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (recordingClip) {
                            runCatching {
                                activeRecorder?.stop()
                                activeRecorder?.release()
                            }
                            activeRecorder = null
                            recordingClip = false
                            recordedClipFile?.let {
                                selectedAudioLabel = "${it.name} (${it.length() / 1024} KB)"
                            }
                        } else {
                            withMicPermission {
                                runCatching {
                                    val outFile = File(context.cacheDir, "clip_${System.currentTimeMillis()}.m4a")
                                    val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        MediaRecorder(context)
                                    } else {
                                        @Suppress("DEPRECATION")
                                        MediaRecorder()
                                    }
                                    rec.setAudioSource(MediaRecorder.AudioSource.MIC)
                                    rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                                    rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                    rec.setOutputFile(outFile.absolutePath)
                                    rec.prepare()
                                    rec.start()
                                    activeRecorder = rec
                                    recordedClipFile = outFile
                                    recordingClip = true
                                }.onFailure {
                                    Toast.makeText(context, it.message ?: "Recorder error", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                ) {
                    Text(
                        stringResource(if (recordingClip) R.string.tool_stop_listening else R.string.tool_record_clip),
                        fontSize = 12.sp
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .clickable { audioPickerLauncher.launch(arrayOf("audio/*")) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = selectedAudioLabel ?: stringResource(R.string.tool_pick_audio_file),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            val combinedTranscript = listOf(transcriptOutput, partialTranscript)
                .filter { it.isNotBlank() }
                .joinToString("\n")
            if (combinedTranscript.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.tool_transcript_label),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row {
                            IconButton(
                                modifier = Modifier.size(28.dp),
                                onClick = { copyText(context, combinedTranscript) }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                modifier = Modifier.size(28.dp),
                                onClick = {
                                    transcriptOutput = ""
                                    partialTranscript = ""
                                }
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Text(
                        text = combinedTranscript,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

private suspend fun translateTextPublic(text: String, targetCode: String): Result<String> =
    withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(text, "UTF-8")
            val url =
                "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetCode&dt=t&q=$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()
            translateClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("HTTP ${res.code}")
                val body = res.body?.string().orEmpty()
                val arr = JSONArray(body)
                val sentences = arr.getJSONArray(0)
                val out = StringBuilder()
                for (i in 0 until sentences.length()) {
                    val seg = sentences.getJSONArray(i).optString(0, "")
                    out.append(seg)
                }
                out.toString().trim()
            }
        }
    }

private fun copyText(context: Context, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("MyHelper", value))
    Toast.makeText(context, R.string.note_copied, Toast.LENGTH_SHORT).show()
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx) ?: "audio"
        }
    }
    return uri.lastPathSegment ?: "audio"
}
