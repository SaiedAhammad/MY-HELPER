package com.myhelper.app.feature.tools

import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.myhelper.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatSec(sec: Float): String {
    val total = sec.toInt().coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}

private fun trimMediaFile(
    context: Context,
    uri: Uri,
    startSec: Float,
    endSec: Float,
    isVideo: Boolean
): File {
    val extractor = MediaExtractor()
    val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: error("Cannot open file")
    var muxer: MediaMuxer? = null
    try {
        extractor.setDataSource(pfd.fileDescriptor)
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "MyHelper"
        ).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val ext = if (isVideo) "mp4" else "m4a"
        val outFile = File(dir, "Trim_$stamp.$ext")

        muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val trackMap = mutableMapOf<Int, Int>()
        var maxBufSize = 256 * 1024
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
            val keep = if (isVideo) {
                mime.startsWith("video/") || mime.startsWith("audio/")
            } else {
                mime.startsWith("audio/")
            }
            if (keep) {
                extractor.selectTrack(i)
                trackMap[i] = muxer.addTrack(fmt)
                if (fmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    maxBufSize = maxOf(maxBufSize, fmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                }
            }
        }
        if (trackMap.isEmpty()) error("No compatible tracks found")

        muxer.start()
        val startUs = (startSec * 1_000_000L).toLong()
        val endUs = (endSec * 1_000_000L).toLong()
        extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

        val buffer = ByteBuffer.allocate(maxBufSize)
        val info = MediaCodec.BufferInfo()
        while (true) {
            val idx = extractor.sampleTrackIndex
            if (idx < 0) break
            val sampleTime = extractor.sampleTime
            if (sampleTime > endUs) break
            info.offset = 0
            info.size = extractor.readSampleData(buffer, 0)
            if (info.size < 0) break
            val outIdx = trackMap[idx]
            if (outIdx != null && sampleTime >= startUs) {
                info.presentationTimeUs = (sampleTime - startUs).coerceAtLeast(0L)
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(outIdx, buffer, info)
            }
            extractor.advance()
        }
        return outFile
    } finally {
        runCatching { muxer?.stop() }
        runCatching { muxer?.release() }
        runCatching { extractor.release() }
        runCatching { pfd.close() }
    }
}

@Composable
fun MediaTrimmerToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val scope = rememberCoroutineScope()

    var uri by remember { mutableStateOf<Uri?>(null) }
    var isVideo by remember { mutableStateOf(false) }
    var durationSec by remember { mutableFloatStateOf(0f) }
    var startSec by remember { mutableFloatStateOf(0f) }
    var endSec by remember { mutableFloatStateOf(0f) }
    var busy by remember { mutableStateOf(false) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked == null) return@rememberLauncherForActivityResult
        uri = picked
        outputFile = null
        errorMsg = null
        val mime = context.contentResolver.getType(picked).orEmpty()
        isVideo = mime.startsWith("video/")
        scope.launch {
            val dur = withContext(Dispatchers.IO) {
                val mmr = MediaMetadataRetriever()
                runCatching {
                    mmr.setDataSource(context, picked)
                    val ms = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    ms / 1000f
                }.getOrDefault(0f).also { runCatching { mmr.release() } }
            }
            durationSec = dur
            startSec = 0f
            endSec = dur.coerceAtMost(30f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isBn) "রিংটোন বা ছোট ক্লিপ বানাতে যেকোনো অডিও/ভিডিও ফাইল অফলাইনে কেটে নিন।"
            else "Trim any audio or video clip offline to create ringtones or short clips.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
            onClick = { picker.launch(arrayOf("audio/*", "video/*")) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.FileOpen, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isBn) "অডিও / ভিডিও বাছুন" else "Choose Audio or Video")
        }

        if (uri != null && durationSec > 1f) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isBn) "মোট সময়: ${formatSec(durationSec)} · নির্বাচিত: ${formatSec(startSec)} – ${formatSec(endSec)}"
                    else "Duration: ${formatSec(durationSec)} · Range: ${formatSec(startSec)} – ${formatSec(endSec)}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                RangeSlider(
                    value = startSec..endSec,
                    onValueChange = { range ->
                        startSec = range.start
                        endSec = maxOf(range.start + 1f, range.endInclusive)
                    },
                    valueRange = 0f..durationSec
                )
                Button(
                    enabled = !busy,
                    onClick = {
                        val u = uri ?: return@Button
                        busy = true
                        errorMsg = null
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                runCatching { trimMediaFile(context, u, startSec, endSec, isVideo) }
                            }
                            busy = false
                            res.onSuccess { f ->
                                outputFile = f
                                Toast.makeText(
                                    context,
                                    if (isBn) "সেভ হয়েছে: Downloads/MyHelper/${f.name}" else "Saved: Downloads/MyHelper/${f.name}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure { err ->
                                errorMsg = err.message ?: "Trim failed"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.ContentCut, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "ট্রিম ও সেভ করুন" else "Trim & Save Clip")
                }
            }
        }

        errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }

        outputFile?.let { f ->
            OutlinedButton(
                onClick = {
                    val u = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                    val i = Intent(Intent.ACTION_SEND).apply {
                        type = if (isVideo) "video/mp4" else "audio/mp4"
                        putExtra(Intent.EXTRA_STREAM, u)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(i, f.name))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isBn) "ক্লিপ শেয়ার করুন" else "Share Trimmed Clip")
            }
        }
    }
}
