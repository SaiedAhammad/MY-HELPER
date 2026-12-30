package com.myhelper.app.feature.tools

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.myhelper.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tanh

private data class VoiceClip(
    val file: File,
    val name: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val modifiedAt: Long
)

private fun recordingsDir(context: Context): File =
    File(context.filesDir, "voice_recordings").apply { mkdirs() }

private fun listRecordings(context: Context): List<VoiceClip> {
    val files = recordingsDir(context).listFiles { f ->
        f.isFile && (f.extension.equals("m4a", true) || f.extension.equals("mp3", true) || f.extension.equals("wav", true))
    } ?: return emptyList()
    return files.sortedByDescending { it.lastModified() }.map { f ->
        val dur = runCatching {
            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(f.absolutePath)
            val d = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            mmr.release()
            d
        }.getOrDefault(0L)
        VoiceClip(
            file = f,
            name = f.nameWithoutExtension,
            sizeBytes = f.length(),
            durationMs = dur,
            modifiedAt = f.lastModified()
        )
    }
}

private fun formatTimer(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
}

private fun formatClipSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}

@Composable
fun VoiceRecorderToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"

    var clips by remember { mutableStateOf(listRecordings(context)) }
    var status by remember { mutableStateOf("idle") } // idle | recording | paused
    var elapsedSec by remember { mutableIntStateOf(0) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeFile by remember { mutableStateOf<File?>(null) }
    val bars = remember { mutableStateListOf<Float>().apply { repeat(28) { add(0.12f) } } }

    var playingPath by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var renameTarget by remember { mutableStateOf<VoiceClip?>(null) }
    var renameText by remember { mutableStateOf("") }
    var editTarget by remember { mutableStateOf<VoiceClip?>(null) }

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        playingPath = null
    }

    fun startRecordingInternal() {
        stopPlayback()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(recordingsDir(context), "Voice_$stamp.m4a")
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        runCatching {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(128_000)
            recorder.setAudioSamplingRate(44_100)
            recorder.setOutputFile(outFile.absolutePath)
            recorder.prepare()
            recorder.start()
            activeRecorder = recorder
            activeFile = outFile
            elapsedSec = 0
            status = "recording"
        }.onFailure {
            runCatching { recorder.release() }
            Toast.makeText(
                context,
                if (isBn) "রেকর্ডিং শুরু করা যায়নি" else "Could not start recording",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecordingInternal()
        else Toast.makeText(
            context,
            if (isBn) "মাইক্রোফোনের অনুমতি দিন" else "Microphone permission required",
            Toast.LENGTH_SHORT
        ).show()
    }

    LaunchedEffect(status) {
        if (status == "recording") {
            var tick = 0
            while (status == "recording") {
                delay(120L)
                val amp = runCatching { activeRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val norm = (amp / 18_000f).coerceIn(0.10f, 1f)
                bars.removeAt(0)
                bars.add(norm)
                tick++
                if (tick % 8 == 0) elapsedSec++
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                activeRecorder?.stop()
                activeRecorder?.release()
            }
            activeRecorder = null
            stopPlayback()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Recorder card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(26.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = formatTimer(elapsedSec),
                fontSize = 44.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = when (status) {
                    "recording" -> if (isBn) "রেকর্ডিং চলছে..." else "Recording..."
                    "paused" -> if (isBn) "বিরতি দেওয়া হয়েছে" else "Paused"
                    else -> if (isBn) "রেকর্ড করতে নিচের মাইকে চাপুন" else "Tap the mic to start recording"
                },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                bars.forEach { level ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height((level * 38f).dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE11D48).copy(alpha = 0.45f + level * 0.55f))
                    )
                }
            }

            Spacer(Modifier.height(22.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (status == "idle") {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFFFB7185), Color(0xFFE11D48))))
                            .clickable {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) startRecordingInternal()
                                else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Mic,
                            contentDescription = "Record",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable {
                                val rec = activeRecorder ?: return@clickable
                                runCatching {
                                    if (status == "recording") {
                                        rec.pause()
                                        status = "paused"
                                    } else {
                                        rec.resume()
                                        status = "recording"
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (status == "paused") Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = "Pause or Resume",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFFFB7185), Color(0xFFBE123C))))
                            .clickable {
                                runCatching {
                                    activeRecorder?.stop()
                                    activeRecorder?.release()
                                }
                                activeRecorder = null
                                activeFile = null
                                status = "idle"
                                elapsedSec = 0
                                for (i in bars.indices) bars[i] = 0.12f
                                clips = listRecordings(context)
                                Toast.makeText(
                                    context,
                                    if (isBn) "ভয়েস রেকর্ডিং সেভ হয়েছে!" else "Recording saved!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Stop,
                            contentDescription = "Stop",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }

        // Speed selector + list header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${if (isBn) "সংরক্ষিত রেকর্ডিং" else "Saved Recordings"} (${clips.size})",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(1f, 1.25f, 1.5f, 2f).forEach { speed ->
                    val label = if (speed == 1f) "1x" else "${speed}x"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (playbackSpeed == speed) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface
                            )
                            .clickable {
                                playbackSpeed = speed
                                runCatching {
                                    mediaPlayer?.let { mp ->
                                        mp.playbackParams = PlaybackParams().setSpeed(speed)
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (playbackSpeed == speed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (clips.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isBn) "এখনো কোনো রেকর্ডিং নেই" else "No recordings yet",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            clips.forEach { clip ->
                val isPlaying = playingPath == clip.file.absolutePath
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable {
                                    if (isPlaying) {
                                        stopPlayback()
                                    } else {
                                        stopPlayback()
                                        runCatching {
                                            val mp = MediaPlayer().apply {
                                                setDataSource(clip.file.absolutePath)
                                                prepare()
                                                playbackParams = PlaybackParams().setSpeed(playbackSpeed)
                                                setOnCompletionListener { stopPlayback() }
                                                start()
                                            }
                                            mediaPlayer = mp
                                            playingPath = clip.file.absolutePath
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = clip.name,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatTimer((clip.durationMs / 1000L).toInt())} · ${formatClipSize(clip.sizeBytes)}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            stopPlayback()
                            editTarget = clip
                        }) {
                            Icon(
                                Icons.Rounded.AutoFixHigh,
                                contentDescription = if (isBn) "ভয়েস এডিটর" else "Enhance",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = {
                            renameTarget = clip
                            renameText = clip.name
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            runCatching {
                                val dir = File(
                                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                    "MyHelper/Recordings"
                                ).apply { mkdirs() }
                                val dst = File(dir, clip.file.name)
                                clip.file.copyTo(dst, overwrite = true)
                                Toast.makeText(context, "Saved: Downloads/MyHelper/Recordings/${dst.name}", Toast.LENGTH_LONG).show()
                            }
                        }) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            runCatching {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", clip.file)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "audio/*"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, clip.name))
                            }
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            if (isPlaying) stopPlayback()
                            clip.file.delete()
                            clips = listRecordings(context)
                        }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (isPlaying) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBn) "এখন চলছে — লাইভ নয়েজ রিমুভ ও ভয়েস এডিট করতে পারেন" else "Playing — edit & remove noise live",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(onClick = {
                                stopPlayback()
                                editTarget = clip
                            }) {
                                Text(if (isBn) "এডিট করুন" else "Edit Now", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    editTarget?.let { clip ->
        VoiceEditorDialog(
            clip = clip,
            isBn = isBn,
            onDismiss = { editTarget = null },
            onSaved = {
                clips = listRecordings(context)
                editTarget = null
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(if (isBn) "নাম পরিবর্তন" else "Rename Recording") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val safe = renameText.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
                    if (safe.isNotEmpty()) {
                        val dest = File(target.file.parentFile, "$safe.${target.file.extension}")
                        target.file.renameTo(dest)
                        clips = listRecordings(context)
                    }
                    renameTarget = null
                }) { Text(if (isBn) "সেভ" else "Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(if (isBn) "বাতিল" else "Cancel") }
            }
        )
    }
}

@Composable
private fun VoiceEditorDialog(
    clip: VoiceClip,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var decoded by remember { mutableStateOf<DecodedPcmAudio?>(null) }

    var noiseReduction by remember { mutableFloatStateOf(0.70f) }
    var voiceClarity by remember { mutableFloatStateOf(0.50f) }
    var gain by remember { mutableFloatStateOf(1.25f) }
    var trimRange by remember { mutableStateOf(0f..1f) }
    var bypassEffects by remember { mutableStateOf(false) }

    var isPlaying by remember { mutableStateOf(false) }
    var playbackPosFrac by remember { mutableFloatStateOf(0f) }

    // Keep latest live parameters readable inside the real-time audio streaming thread
    val liveNoiseRef = remember { java.util.concurrent.atomic.AtomicReference(0.70f) }
    val liveClarityRef = remember { java.util.concurrent.atomic.AtomicReference(0.50f) }
    val liveGainRef = remember { java.util.concurrent.atomic.AtomicReference(1.25f) }
    val liveBypassRef = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    val playingFlagRef = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    LaunchedEffect(noiseReduction) { liveNoiseRef.set(noiseReduction) }
    LaunchedEffect(voiceClarity) { liveClarityRef.set(voiceClarity) }
    LaunchedEffect(gain) { liveGainRef.set(gain) }
    LaunchedEffect(bypassEffects) { liveBypassRef.set(bypassEffects) }

    LaunchedEffect(clip.file.absolutePath) {
        loading = true
        decoded = withContext(Dispatchers.IO) { VoiceAudioProcessor.decodeToMonoPcm(clip.file) }
        loading = false
    }

    fun stopLivePreview() {
        playingFlagRef.set(false)
        isPlaying = false
    }

    fun startLivePreview() {
        val pcm = decoded ?: return
        if (pcm.samples.isEmpty()) return
        stopLivePreview()
        playingFlagRef.set(true)
        isPlaying = true

        thread(start = true, isDaemon = true, name = "voice-live-preview") {
            val track = VoiceAudioProcessor.buildAudioTrack(pcm.sampleRate)
            runCatching {
                val startIdx = (trimRange.start.coerceIn(0f, 0.95f) * pcm.samples.size).toInt()
                val endIdx = (trimRange.endInclusive.coerceIn(0.05f, 1f) * pcm.samples.size).toInt()
                    .coerceAtLeast(startIdx + 1)
                val chunkLen = (pcm.sampleRate / 25).coerceAtLeast(1024) // 40ms live chunks!
                val buf = ShortArray(chunkLen)

                var prevX = 0f
                var prevHpY = 0f
                var prevPreEmph = 0f
                var env = 0f
                var gateGain = 1f

                track.play()
                var pos = startIdx
                while (playingFlagRef.get() && pos < endIdx) {
                    val nr = liveNoiseRef.get()
                    val cl = liveClarityRef.get()
                    val g = liveGainRef.get()
                    val bypass = liveBypassRef.get()

                    val n = min(chunkLen, endIdx - pos)
                    val rc = 1.0f / (2.0f * PI.toFloat() * (70f + nr * 60f))
                    val dt = 1.0f / pcm.sampleRate.toFloat()
                    val hpAlpha = rc / (rc + dt)
                    val gateThresh = (0.012f + nr * 0.032f)

                    for (i in 0 until n) {
                        val raw = pcm.samples[pos + i] / 32768f
                        if (bypass) {
                            buf[i] = pcm.samples[pos + i]
                        } else {
                            val hp = if (nr > 0.02f) hpAlpha * (prevHpY + raw - prevX) else raw
                            prevX = raw
                            prevHpY = hp

                            val absHp = abs(hp)
                            env += (if (absHp > env) 0.08f else 0.004f) * (absHp - env)
                            val targetGate = if (nr <= 0.02f || env >= gateThresh) 1f else {
                                val r = (env / gateThresh).coerceIn(0f, 1f)
                                val floor = (1f - nr * 0.90f).coerceIn(0.08f, 1f)
                                floor + (1f - floor) * (r * r)
                            }
                            gateGain += (if (targetGate > gateGain) 0.04f else 0.008f) * (targetGate - gateGain)
                            var clean = hp * gateGain
                            if (cl > 0.02f) {
                                val high = clean - 0.65f * prevPreEmph
                                prevPreEmph = clean
                                clean += high * (cl * 0.55f)
                            }
                            val amp = clean * g
                            val limited = if (abs(amp) > 0.78f) tanh((amp * 0.95).toDouble()).toFloat() else amp
                            buf[i] = (limited * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                        }
                    }
                    track.write(buf, 0, n)
                    pos += n
                    playbackPosFrac = ((pos - startIdx).toFloat() / (endIdx - startIdx).coerceAtLeast(1))
                }
            }
            runCatching {
                track.stop()
                track.release()
            }
            playingFlagRef.set(false)
            isPlaying = false
            playbackPosFrac = 0f
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopLivePreview() }
    }

    Dialog(
        onDismissRequest = {
            stopLivePreview()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(0.94f).padding(vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "ভয়েস এডিটর ও নয়েজ রিমুভার" else "Voice Enhancer & Noise Remover",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = clip.name,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = {
                        stopLivePreview()
                        onDismiss()
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                if (loading) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(if (isBn) "অডিও লোড হচ্ছে..." else "Decoding audio...")
                    }
                } else if (decoded == null) {
                    Text(
                        text = if (isBn) "এই অডিও ফাইলটি ডিকোড করা যায়নি।" else "Could not decode this audio file.",
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    val pcm = decoded!!
                    // Presets
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                noiseReduction = 0.78f; voiceClarity = 0.55f; gain = 1.35f; bypassEffects = false
                            },
                            label = { Text(if (isBn) "স্টুডিও ভয়েস" else "Studio Voice", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                noiseReduction = 0.92f; voiceClarity = 0.60f; gain = 1.45f; bypassEffects = false
                            },
                            label = { Text(if (isBn) "বাতাস/ফ্যান বাদ" else "Heavy Noise Cut", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                noiseReduction = 0.0f; voiceClarity = 0.0f; gain = 1.0f; bypassEffects = false
                            },
                            label = { Text(if (isBn) "রিসেট" else "Reset", fontSize = 11.sp) }
                        )
                    }

                    // Live listen + A/B toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Button(onClick = {
                            if (isPlaying) stopLivePreview() else startLivePreview()
                        }) {
                            Icon(if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (isPlaying) (if (isBn) "থামান" else "Stop")
                                else (if (isBn) "শুনুন ও লাইভ এডিট" else "Listen & Edit Live"),
                                fontSize = 12.sp
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (bypassEffects) (if (isBn) "আসল" else "Original") else (if (isBn) "এনহ্যান্সড" else "Enhanced"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(6.dp))
                            Switch(
                                checked = !bypassEffects,
                                onCheckedChange = { bypassEffects = !it }
                            )
                        }
                    }

                    // Sliders editable in real time while listening
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${if (isBn) "ব্যাকগ্রাউন্ড নয়েজ রিমুভ" else "Background Noise Removal"}: ${(noiseReduction * 100).toInt()}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Slider(value = noiseReduction, onValueChange = { noiseReduction = it })

                        Text(
                            "${if (isBn) "ভয়েস ক্লিয়ারিটি / স্পষ্টতা" else "Voice Clarity"}: ${(voiceClarity * 100).toInt()}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Slider(value = voiceClarity, onValueChange = { voiceClarity = it })

                        Text(
                            "${if (isBn) "ভলিউম বুস্ট" else "Voice Gain"}: ${"%.2f".format(gain)}x",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Slider(value = gain, onValueChange = { gain = it }, valueRange = 0.5f..2.5f)

                        val totalSec = pcm.samples.size.toFloat() / pcm.sampleRate.coerceAtLeast(1)
                        Text(
                            "${if (isBn) "ট্রিম (শুরু - শেষ)" else "Trim Range"}: ${"%.1f".format(trimRange.start * totalSec)}s – ${"%.1f".format(trimRange.endInclusive * totalSec)}s",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        RangeSlider(
                            value = trimRange,
                            onValueChange = { range ->
                                val s = range.start.coerceIn(0f, 0.92f)
                                val e = max(s + 0.05f, range.endInclusive).coerceIn(0.05f, 1f)
                                trimRange = s..e
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                stopLivePreview()
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isBn) "বাতিল" else "Cancel")
                        }
                        Button(
                            enabled = !saving,
                            onClick = {
                                stopLivePreview()
                                saving = true
                                scope.launch {
                                    val savedFile = withContext(Dispatchers.IO) {
                                        val processed = VoiceAudioProcessor.processSamples(
                                            source = pcm.samples,
                                            sampleRate = pcm.sampleRate,
                                            params = VoiceEnhancementParams(
                                                noiseReduction = noiseReduction,
                                                voiceClarity = voiceClarity,
                                                gain = gain,
                                                trimStartFrac = trimRange.start,
                                                trimEndFrac = trimRange.endInclusive
                                            )
                                        )
                                        val dest = File(recordingsDir(context), "${clip.name}_enhanced.m4a")
                                        VoiceAudioProcessor.saveProcessedClip(processed, pcm.sampleRate, dest)
                                    }
                                    saving = false
                                    Toast.makeText(
                                        context,
                                        if (isBn) "এনহ্যান্সড ভয়েস সেভ হয়েছে: ${savedFile.name}" else "Saved enhanced clip: ${savedFile.name}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onSaved()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            if (saving) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Save, null, Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "সেভ করুন" else "Save Clean")
                        }
                    }
                }
            }
        }
    }
}
