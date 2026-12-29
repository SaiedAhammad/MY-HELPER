package com.myhelper.app.feature.tools

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ImageResizerToolContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var origW by remember { mutableIntStateOf(0) }
    var origH by remember { mutableIntStateOf(0) }
    var origBytes by remember { mutableStateOf(0L) }

    var widthText by remember { mutableStateOf("1280") }
    var heightText by remember { mutableStateOf("720") }
    var lockAspect by remember { mutableStateOf(true) }
    var formatIdx by remember { mutableIntStateOf(0) } // 0=JPG, 1=WebP, 2=PNG
    var quality by remember { mutableFloatStateOf(80f) }

    var savedFile by remember { mutableStateOf<File?>(null) }
    var savedNote by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            sourceUri = uri
            savedFile = null
            scope.launch {
                val info = withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
                    Triple(bmp, bytes.size.toLong(), bmp.width to bmp.height)
                }
                info?.let { (bmp, size, dims) ->
                    previewBitmap = bmp
                    origBytes = size
                    origW = dims.first
                    origH = dims.second
                    widthText = dims.first.toString()
                    heightText = dims.second.toString()
                }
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
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { picker.launch("image/*") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Choose Image")
            }

            previewBitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.08f))
                )
                Text(
                    "Original: ${origW}×${origH} · ${origBytes / 1024} KB",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { s ->
                            val clean = s.filter { it.isDigit() }
                            widthText = clean
                            val w = clean.toIntOrNull() ?: return@OutlinedTextField
                            if (lockAspect && origW > 0 && w > 0) {
                                heightText = ((w.toFloat() * origH) / origW).toInt().coerceAtLeast(16).toString()
                            }
                        },
                        label = { Text("Width") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { lockAspect = !lockAspect }) {
                        Icon(
                            if (lockAspect) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = "Lock ratio",
                            tint = if (lockAspect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { s ->
                            val clean = s.filter { it.isDigit() }
                            heightText = clean
                            val h = clean.toIntOrNull() ?: return@OutlinedTextField
                            if (lockAspect && origH > 0 && h > 0) {
                                widthText = ((h.toFloat() * origW) / origH).toInt().coerceAtLeast(16).toString()
                            }
                        },
                        label = { Text("Height") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(25, 50, 75, 100).forEach { pct ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                widthText = ((origW * pct) / 100).coerceAtLeast(16).toString()
                                heightText = ((origH * pct) / 100).coerceAtLeast(16).toString()
                            },
                            label = { Text("$pct%", fontSize = 11.sp) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("JPG", "WebP", "PNG").forEachIndexed { i, label ->
                        FilterChip(
                            selected = formatIdx == i,
                            onClick = { formatIdx = i },
                            label = { Text(label) }
                        )
                    }
                }

                if (formatIdx != 2) {
                    Text("Quality: ${quality.toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Slider(value = quality, onValueChange = { quality = it }, valueRange = 15f..100f)
                }

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val uri = sourceUri ?: return@Button
                        val tw = (widthText.toIntOrNull() ?: origW).coerceIn(16, 6000)
                        val th = (heightText.toIntOrNull() ?: origH).coerceIn(16, 6000)
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                runCatching {
                                    val orig = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                                        ?: error("Cannot decode image")
                                    val scaled = Bitmap.createScaledBitmap(orig, tw, th, true)
                                    val ext = when (formatIdx) {
                                        1 -> "webp"
                                        2 -> "png"
                                        else -> "jpg"
                                    }
                                    val compressFmt = when (formatIdx) {
                                        1 -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                            Bitmap.CompressFormat.WEBP_LOSSY
                                        } else {
                                            @Suppress("DEPRECATION")
                                            Bitmap.CompressFormat.WEBP
                                        }
                                        2 -> Bitmap.CompressFormat.PNG
                                        else -> Bitmap.CompressFormat.JPEG
                                    }
                                    val dir = File(
                                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                        "MyHelper"
                                    ).apply { mkdirs() }
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                                    val out = File(dir, "Resized_$stamp.$ext")
                                    FileOutputStream(out).use { scaled.compress(compressFmt, quality.toInt(), it) }
                                    if (scaled !== orig) scaled.recycle()
                                    orig.recycle()
                                    out
                                }
                            }
                            res.onSuccess { f ->
                                savedFile = f
                                val savedPct = if (origBytes > 0) (((origBytes - f.length()) * 100) / origBytes) else 0
                                savedNote = "${origBytes / 1024} KB → ${f.length() / 1024} KB" + (if (savedPct > 0) " (-$savedPct%)" else "") + " · Downloads/MyHelper/"
                                Toast.makeText(context, "Saved to Downloads/MyHelper/", Toast.LENGTH_SHORT).show()
                            }.onFailure {
                                Toast.makeText(context, it.message ?: "Failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Resize & Save")
                }
            }
        }

        savedFile?.let { file ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF10B981).copy(alpha = 0.14f))
                    .border(1.dp, Color(0xFF10B981).copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(file.name, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(savedNote, fontSize = 11.sp, color = Color(0xFF059669))
                }
                IconButton(onClick = {
                    runCatching {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/*"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Image"))
                    }
                }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color(0xFF059669))
                }
            }
        }
    }
}
