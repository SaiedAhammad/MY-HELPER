package com.myhelper.app.feature.tools

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.TextButton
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
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ScanFilterMode { Original, MagicColor, Grayscale, HighContrast }

private data class ScannedPage(
    val id: String,
    val rawBitmap: Bitmap,
    val rotationDeg: Int = 0
)

private fun applyScanFilter(
    source: Bitmap,
    rotationDeg: Int,
    filter: ScanFilterMode,
    brightness: Float,
    contrast: Float
): Bitmap {
    val rotated = if (rotationDeg % 360 != 0) {
        val m = Matrix().apply { postRotate(rotationDeg.toFloat()) }
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
    } else {
        source
    }

    val out = Bitmap.createBitmap(rotated.width, rotated.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    val cm = ColorMatrix()
    when (filter) {
        ScanFilterMode.Original -> Unit
        ScanFilterMode.MagicColor -> {
            cm.setSaturation(1.18f)
        }
        ScanFilterMode.Grayscale -> {
            cm.setSaturation(0f)
        }
        ScanFilterMode.HighContrast -> {
            cm.setSaturation(0f)
        }
    }

    val c = if (filter == ScanFilterMode.HighContrast) contrast * 1.45f else if (filter == ScanFilterMode.MagicColor) contrast * 1.15f else contrast
    val b = if (filter == ScanFilterMode.MagicColor) brightness + 16f else brightness
    val t = (-0.5f * c + 0.5f) * 255f + b
    val adjust = ColorMatrix(
        floatArrayOf(
            c, 0f, 0f, 0f, t,
            0f, c, 0f, 0f, t,
            0f, 0f, c, 0f, t,
            0f, 0f, 0f, 1f, 0f
        )
    )
    cm.postConcat(adjust)
    paint.colorFilter = ColorMatrixColorFilter(cm)
    canvas.drawBitmap(rotated, 0f, 0f, paint)
    return out
}

private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1800): Bitmap? {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
    var sample = 1
    while (boundsOpts.outWidth / sample > maxDim || boundsOpts.outHeight / sample > maxDim) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}

private fun saveScannedPdf(
    context: Context,
    pages: List<ScannedPage>,
    filter: ScanFilterMode,
    brightness: Float,
    contrast: Float
): File {
    val pdf = PdfDocument()
    pages.forEachIndexed { idx, page ->
        val enhanced = applyScanFilter(page.rawBitmap, page.rotationDeg, filter, brightness, contrast)
        val a4W = 1240
        val a4H = 1754
        val pageInfo = PdfDocument.PageInfo.Builder(a4W, a4H, idx + 1).create()
        val p = pdf.startPage(pageInfo)
        p.canvas.drawColor(AndroidColor.WHITE)

        val scale = minOf((a4W - 48f) / enhanced.width, (a4H - 48f) / enhanced.height)
        val drawW = enhanced.width * scale
        val drawH = enhanced.height * scale
        val left = (a4W - drawW) / 2f
        val top = (a4H - drawH) / 2f
        val dest = android.graphics.RectF(left, top, left + drawW, top + drawH)
        p.canvas.drawBitmap(enhanced, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
        pdf.finishPage(p)
    }

    val dir = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        "MyHelper"
    ).apply { mkdirs() }
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val outFile = File(dir, "Scan_$stamp.pdf")
    FileOutputStream(outFile).use { pdf.writeTo(it) }
    pdf.close()
    return outFile
}

@Composable
fun DocumentScannerToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val scope = rememberCoroutineScope()

    var pages by remember { mutableStateOf<List<ScannedPage>>(emptyList()) }
    var selectedIdx by remember { mutableIntStateOf(0) }
    var filterMode by remember { mutableStateOf(ScanFilterMode.MagicColor) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1.05f) }
    var busy by remember { mutableStateOf(false) }
    var savedFile by remember { mutableStateOf<File?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                uris.mapNotNull { u ->
                    decodeScaledBitmap(context, u)?.let { bmp ->
                        ScannedPage(id = "${System.nanoTime()}", rawBitmap = bmp)
                    }
                }
            }
            if (loaded.isNotEmpty()) {
                pages = pages + loaded
                selectedIdx = (pages.size - 1).coerceAtLeast(0)
                savedFile = null
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            pages = pages + ScannedPage(id = "${System.nanoTime()}", rawBitmap = bmp)
            selectedIdx = pages.size - 1
            savedFile = null
        }
    }

    val currentPage = pages.getOrNull(selectedIdx.coerceIn(0, (pages.size - 1).coerceAtLeast(0)))
    val previewBitmap = remember(currentPage, filterMode, brightness, contrast) {
        currentPage?.let { applyScanFilter(it.rawBitmap, it.rotationDeg, filterMode, brightness, contrast) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isBn) "খাতা, আইডি কার্ড বা ডকুমেন্টের ছবি তুলে পরিষ্কার PDF তৈরি করুন।"
            else "Scan documents or ID cards with enhancement filters and export a multi-page PDF.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { cameraLauncher.launch(null) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "ক্যামেরা" else "Camera")
            }
            OutlinedButton(
                onClick = { galleryLauncher.launch("image/*") },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "গ্যালারি" else "Gallery")
            }
        }

        if (previewBitmap != null && currentPage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Fit
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBn) "পেজ ${selectedIdx + 1} / ${pages.size}" else "Page ${selectedIdx + 1} of ${pages.size}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = {
                        pages = pages.mapIndexed { i, p ->
                            if (i == selectedIdx) p.copy(rotationDeg = (p.rotationDeg + 90) % 360) else p
                        }
                    }) {
                        Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate")
                    }
                    IconButton(onClick = {
                        pages = pages.filterIndexed { i, _ -> i != selectedIdx }
                        selectedIdx = (selectedIdx - 1).coerceAtLeast(0)
                    }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (pages.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pages.forEachIndexed { idx, _ ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (idx == selectedIdx) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                .clickable { selectedIdx = idx }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${idx + 1}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (idx == selectedIdx) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isBn) "ফিল্টার" else "Filter",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        ScanFilterMode.Original to (if (isBn) "আসল" else "Original"),
                        ScanFilterMode.MagicColor to (if (isBn) "ম্যাজিক" else "Magic"),
                        ScanFilterMode.Grayscale to (if (isBn) "গ্রে" else "Gray"),
                        ScanFilterMode.HighContrast to (if (isBn) "B&W" else "B&W")
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = filterMode == mode,
                            onClick = { filterMode = mode },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }

                Text(
                    text = if (isBn) "ব্রাইটনেস: ${brightness.toInt()}" else "Brightness: ${brightness.toInt()}",
                    fontSize = 12.sp
                )
                Slider(value = brightness, onValueChange = { brightness = it }, valueRange = -60f..60f)

                Text(
                    text = if (isBn) "কনট্রাস্ট: ${"%.2f".format(contrast)}" else "Contrast: ${"%.2f".format(contrast)}",
                    fontSize = 12.sp
                )
                Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.6f..1.8f)

                TextButton(onClick = {
                    brightness = 0f
                    contrast = 1.05f
                    filterMode = ScanFilterMode.MagicColor
                }) {
                    Text(if (isBn) "রিসেট" else "Reset")
                }
            }

            Button(
                enabled = !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runCatching { saveScannedPdf(context, pages, filterMode, brightness, contrast) }
                        }
                        busy = false
                        res.onSuccess { file ->
                            savedFile = file
                            Toast.makeText(
                                context,
                                if (isBn) "PDF সেভ হয়েছে: Downloads/MyHelper/${file.name}" else "Saved PDF: Downloads/MyHelper/${file.name}",
                                Toast.LENGTH_LONG
                            ).show()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Error", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(if (isBn) "PDF এক্সপোর্ট করুন (${pages.size} পেজ)" else "Export PDF (${pages.size} pages)")
            }

            savedFile?.let { file ->
                OutlinedButton(
                    onClick = {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, file.name))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "PDF শেয়ার করুন" else "Share PDF")
                }
            }
        }
    }
}
