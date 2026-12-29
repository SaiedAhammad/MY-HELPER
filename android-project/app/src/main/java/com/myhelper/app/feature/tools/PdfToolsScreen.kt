package com.myhelper.app.feature.tools

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material.icons.rounded.PictureAsPdf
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun queryDisplayName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) return c.getString(0) ?: "file"
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "file"
}

private fun queryFileSize(context: Context, uri: Uri): Long {
    return runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
    }.getOrDefault(0L)
}

private fun outputPdfFile(context: Context, prefix: String): File {
    val dir = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        "MyHelper"
    )
    if (!dir.exists()) dir.mkdirs()
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    return File(dir, "${prefix}_$stamp.pdf")
}

private fun sharePdf(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share PDF"))
    }.onFailure {
        Toast.makeText(context, "Saved: ${file.absolutePath}", Toast.LENGTH_LONG).show()
    }
}

@Composable
fun PdfToolsContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) } // 0=Img->PDF, 1=Merge, 2=Compress
    var imageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pdfUrisToMerge by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var compressPdfUri by remember { mutableStateOf<Uri?>(null) }

    var pageSizeMode by remember { mutableIntStateOf(0) } // 0=A4, 1=Fit Image
    var quality by remember { mutableFloatStateOf(78f) }
    var busy by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var resultNote by remember { mutableStateOf("") }

    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            imageUris = imageUris + uris
            resultFile = null
        }
    }
    val pickMergePdfs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            pdfUrisToMerge = pdfUrisToMerge + uris
            resultFile = null
        }
    }
    val pickCompressPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            compressPdfUri = uri
            resultFile = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Tab selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = activeTab == 0,
                onClick = { activeTab = 0; resultFile = null },
                label = { Text("Img → PDF", fontSize = 12.sp) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = activeTab == 1,
                onClick = { activeTab = 1; resultFile = null },
                label = { Text("Merge", fontSize = 12.sp) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = activeTab == 2,
                onClick = { activeTab = 2; resultFile = null },
                label = { Text("Compress", fontSize = 12.sp) },
                modifier = Modifier.weight(1f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                0 -> {
                    OutlinedButton(
                        onClick = { pickImages.launch("image/*") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Images (${imageUris.size})")
                    }

                    imageUris.forEachIndexed { idx, uri ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${idx + 1}. ${queryDisplayName(context, uri)}",
                                modifier = Modifier.weight(1f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val m = imageUris.toMutableList()
                                        val t = m[idx]; m[idx] = m[idx - 1]; m[idx - 1] = t
                                        imageUris = m
                                    }
                                },
                                modifier = Modifier.size(30.dp)
                            ) { Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            IconButton(
                                onClick = {
                                    if (idx < imageUris.lastIndex) {
                                        val m = imageUris.toMutableList()
                                        val t = m[idx]; m[idx] = m[idx + 1]; m[idx + 1] = t
                                        imageUris = m
                                    }
                                },
                                modifier = Modifier.size(30.dp)
                            ) { Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            IconButton(
                                onClick = { imageUris = imageUris.filterIndexed { i, _ -> i != idx } },
                                modifier = Modifier.size(30.dp)
                            ) { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp)) }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = pageSizeMode == 0, onClick = { pageSizeMode = 0 }, label = { Text("A4") })
                        FilterChip(selected = pageSizeMode == 1, onClick = { pageSizeMode = 1 }, label = { Text("Fit Image") })
                    }

                    Text("Quality: ${quality.toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Slider(value = quality, onValueChange = { quality = it }, valueRange = 35f..95f)

                    Button(
                        enabled = !busy && imageUris.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            busy = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val doc = PdfDocument()
                                        imageUris.forEachIndexed { idx, uri ->
                                            val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                                                ?: return@forEachIndexed
                                            val maxDim = if (quality < 55f) 1200 else 1800
                                            val scale = if (maxOf(raw.width, raw.height) > maxDim) {
                                                maxDim.toFloat() / maxOf(raw.width, raw.height)
                                            } else 1f
                                            val scaled = if (scale < 1f) {
                                                Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
                                            } else raw
                                            val pageW = if (pageSizeMode == 0) 595 else scaled.width
                                            val pageH = if (pageSizeMode == 0) 842 else scaled.height
                                            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create())
                                            val canvas = page.canvas
                                            canvas.drawColor(AndroidColor.WHITE)
                                            val margin = if (pageSizeMode == 0) 20 else 0
                                            val availW = pageW - margin * 2
                                            val availH = pageH - margin * 2
                                            val fit = minOf(availW.toFloat() / scaled.width, availH.toFloat() / scaled.height)
                                            val dw = (scaled.width * fit).toInt()
                                            val dh = (scaled.height * fit).toInt()
                                            val left = (pageW - dw) / 2
                                            val top = (pageH - dh) / 2
                                            canvas.drawBitmap(scaled, null, Rect(left, top, left + dw, top + dh), Paint(Paint.FILTER_BITMAP_FLAG))
                                            doc.finishPage(page)
                                            if (scaled !== raw) scaled.recycle()
                                            raw.recycle()
                                        }
                                        val out = outputPdfFile(context, "MyHelper_PDF")
                                        FileOutputStream(out).use { doc.writeTo(it) }
                                        doc.close()
                                        out
                                    }
                                }
                                busy = false
                                res.onSuccess { f ->
                                    resultFile = f
                                    resultNote = "${f.length() / 1024} KB · ${imageUris.size} pages · Downloads/MyHelper/"
                                }.onFailure {
                                    Toast.makeText(context, it.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    ) {
                        if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        else {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Create PDF")
                        }
                    }
                }

                1 -> {
                    OutlinedButton(
                        onClick = { pickMergePdfs.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Merge, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pick PDFs to Merge (${pdfUrisToMerge.size})")
                    }

                    pdfUrisToMerge.forEachIndexed { idx, uri ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${idx + 1}. ${queryDisplayName(context, uri)}",
                                modifier = Modifier.weight(1f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { pdfUrisToMerge = pdfUrisToMerge.filterIndexed { i, _ -> i != idx } },
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp)) }
                        }
                    }

                    Button(
                        enabled = !busy && pdfUrisToMerge.size >= 2,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            busy = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val doc = PdfDocument()
                                        var outIdx = 1
                                        pdfUrisToMerge.forEach { uri ->
                                            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                                                PdfRenderer(pfd).use { renderer ->
                                                    for (p in 0 until renderer.pageCount) {
                                                        renderer.openPage(p).use { src ->
                                                            val scale = 2
                                                            val bmp = Bitmap.createBitmap(src.width * scale, src.height * scale, Bitmap.Config.ARGB_8888)
                                                            bmp.eraseColor(AndroidColor.WHITE)
                                                            src.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                                            val page = doc.startPage(PdfDocument.PageInfo.Builder(src.width, src.height, outIdx++).create())
                                                            page.canvas.drawBitmap(bmp, null, Rect(0, 0, src.width, src.height), Paint(Paint.FILTER_BITMAP_FLAG))
                                                            doc.finishPage(page)
                                                            bmp.recycle()
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        val out = outputPdfFile(context, "Merged_PDF")
                                        FileOutputStream(out).use { doc.writeTo(it) }
                                        doc.close()
                                        out to (outIdx - 1)
                                    }
                                }
                                busy = false
                                res.onSuccess { (f, count) ->
                                    resultFile = f
                                    resultNote = "${f.length() / 1024} KB · $count pages merged · Downloads/MyHelper/"
                                }.onFailure {
                                    Toast.makeText(context, it.message ?: "Merge failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    ) {
                        if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        else Text("Merge ${pdfUrisToMerge.size} PDFs")
                    }
                }

                else -> {
                    OutlinedButton(
                        onClick = { pickCompressPdf.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Compress, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(compressPdfUri?.let { queryDisplayName(context, it) } ?: "Choose PDF to Compress")
                    }

                    Text("Compression quality: ${quality.toInt()}% (lower = smaller)", fontSize = 12.sp)
                    Slider(value = quality, onValueChange = { quality = it }, valueRange = 25f..85f)

                    Button(
                        enabled = !busy && compressPdfUri != null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val uri = compressPdfUri ?: return@Button
                            busy = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val origBytes = queryFileSize(context, uri)
                                        val doc = PdfDocument()
                                        var pagesCount = 0
                                        val renderScale = when {
                                            quality < 45f -> 1.0f
                                            quality < 70f -> 1.35f
                                            else -> 1.7f
                                        }
                                        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                                            PdfRenderer(pfd).use { renderer ->
                                                pagesCount = renderer.pageCount
                                                for (p in 0 until renderer.pageCount) {
                                                    renderer.openPage(p).use { src ->
                                                        val rw = (src.width * renderScale).toInt().coerceAtLeast(100)
                                                        val rh = (src.height * renderScale).toInt().coerceAtLeast(100)
                                                        val bmp = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
                                                        bmp.eraseColor(AndroidColor.WHITE)
                                                        src.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                                        val baos = ByteArrayOutputStream()
                                                        bmp.compress(Bitmap.CompressFormat.JPEG, quality.toInt(), baos)
                                                        bmp.recycle()
                                                        val jpg = baos.toByteArray()
                                                        val compressedBmp = BitmapFactory.decodeByteArray(jpg, 0, jpg.size)
                                                        val page = doc.startPage(PdfDocument.PageInfo.Builder(src.width, src.height, p + 1).create())
                                                        page.canvas.drawBitmap(compressedBmp, null, Rect(0, 0, src.width, src.height), Paint(Paint.FILTER_BITMAP_FLAG))
                                                        doc.finishPage(page)
                                                        compressedBmp.recycle()
                                                    }
                                                }
                                            }
                                        }
                                        val out = outputPdfFile(context, "Compressed_PDF")
                                        FileOutputStream(out).use { doc.writeTo(it) }
                                        doc.close()
                                        Triple(out, origBytes, pagesCount)
                                    }
                                }
                                busy = false
                                res.onSuccess { (f, origB, pages) ->
                                    resultFile = f
                                    val origKb = (origB / 1024L).coerceAtLeast(1L)
                                    val newKb = (f.length() / 1024L).coerceAtLeast(1L)
                                    resultNote = "$origKb KB → $newKb KB ($pages pages) · Downloads/MyHelper/"
                                }.onFailure {
                                    Toast.makeText(context, it.message ?: "Compress failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    ) {
                        if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        else Text("Compress PDF")
                    }
                }
            }
        }

        resultFile?.let { file ->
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
                    Text(file.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(resultNote, fontSize = 11.sp, color = Color(0xFF059669))
                }
                IconButton(onClick = { sharePdf(context, file) }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color(0xFF059669))
                }
            }
        }
    }
}
