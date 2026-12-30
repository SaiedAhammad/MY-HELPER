package com.myhelper.app.feature.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun parsePageSpec(spec: String, maxPages: Int): List<Int> {
    if (spec.isBlank()) return (1..maxPages).toList()
    val result = linkedSetOf<Int>()
    spec.split(",").forEach { token ->
        val t = token.trim()
        if (t.contains("-")) {
            val parts = t.split("-")
            val a = parts.getOrNull(0)?.trim()?.toIntOrNull()
            val b = parts.getOrNull(1)?.trim()?.toIntOrNull()
            if (a != null && b != null) {
                val lo = minOf(a, b).coerceIn(1, maxPages)
                val hi = maxOf(a, b).coerceIn(1, maxPages)
                for (i in lo..hi) result.add(i)
            }
        } else {
            t.toIntOrNull()?.takeIf { it in 1..maxPages }?.let { result.add(it) }
        }
    }
    return result.toList()
}

private fun extractReadableTextFromPdfBytes(bytes: ByteArray): String {
    val raw = String(bytes, Charsets.ISO_8859_1)
    val found = mutableListOf<String>()
    val regex = Regex("\\(([^()\\\\]{2,180})\\)\\s*Tj")
    regex.findAll(raw).forEach { match ->
        val text = match.groupValues[1].trim()
        if (text.any { it.isLetterOrDigit() }) found.add(text)
    }
    return found.joinToString("\n")
}

@Composable
fun PdfSplitExtractToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val scope = rememberCoroutineScope()

    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageSpec by remember { mutableStateOf("1-2") }
    var busy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var lastPdfFile by remember { mutableStateOf<File?>(null) }
    var extractedText by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        pdfUri = uri
        lastPdfFile = null
        extractedText = ""
        scope.launch {
            val count = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { it.pageCount }
                    } ?: 0
                }.getOrDefault(0)
            }
            pageCount = count
            pageSpec = if (count >= 2) "1-2" else "1"
            statusMsg = if (isBn) "মোট পেজ: $count" else "Total pages: $count"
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
            text = if (isBn) "PDF থেকে নির্দিষ্ট পেজ আলাদা (Split) করুন, PNG ছবিতে রূপান্তর করুন অথবা লেখা বের করুন।"
            else "Split PDF page ranges, export pages as PNG images, or extract readable text.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
            onClick = { picker.launch(arrayOf("application/pdf")) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.FileOpen, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isBn) "PDF ফাইল বাছুন" else "Choose PDF File")
        }

        statusMsg?.let {
            Text(it, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }

        if (pdfUri != null && pageCount > 0) {
            OutlinedTextField(
                value = pageSpec,
                onValueChange = { pageSpec = it },
                label = { Text(if (isBn) "পেজ রেঞ্জ (যেমন: 1-3, 5)" else "Page Range (e.g. 1-3, 5)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    enabled = !busy,
                    onClick = {
                        val uri = pdfUri ?: return@Button
                        val pages = parsePageSpec(pageSpec, pageCount)
                        if (pages.isEmpty()) {
                            Toast.makeText(context, if (isBn) "সঠিক পেজ নম্বর লিখুন" else "Enter valid page numbers", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        busy = true
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                runCatching {
                                    val pdfDoc = PdfDocument()
                                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                                        PdfRenderer(pfd).use { renderer ->
                                            pages.forEachIndexed { outIdx, pNum ->
                                                renderer.openPage(pNum - 1).use { pg ->
                                                    val scale = 2
                                                    val bmp = Bitmap.createBitmap(pg.width * scale, pg.height * scale, Bitmap.Config.ARGB_8888)
                                                    Canvas(bmp).drawColor(AndroidColor.WHITE)
                                                    pg.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                                    val info = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, outIdx + 1).create()
                                                    val outPage = pdfDoc.startPage(info)
                                                    outPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                                                    pdfDoc.finishPage(outPage)
                                                }
                                            }
                                        }
                                    }
                                    val dir = File(
                                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                        "MyHelper"
                                    ).apply { mkdirs() }
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                                    val outFile = File(dir, "Split_$stamp.pdf")
                                    FileOutputStream(outFile).use { pdfDoc.writeTo(it) }
                                    pdfDoc.close()
                                    outFile
                                }
                            }
                            busy = false
                            res.onSuccess { f ->
                                lastPdfFile = f
                                statusMsg = if (isBn) "সেভ হয়েছে: Downloads/MyHelper/${f.name}" else "Saved: Downloads/MyHelper/${f.name}"
                            }.onFailure {
                                Toast.makeText(context, it.message ?: "Error", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "PDF স্প্লিট" else "Split PDF")
                }

                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        val uri = pdfUri ?: return@OutlinedButton
                        val pages = parsePageSpec(pageSpec, pageCount)
                        if (pages.isEmpty()) return@OutlinedButton
                        busy = true
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                runCatching {
                                    val dir = File(
                                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                        "MyHelper"
                                    ).apply { mkdirs() }
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                                    var exported = 0
                                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                                        PdfRenderer(pfd).use { renderer ->
                                            pages.forEach { pNum ->
                                                renderer.openPage(pNum - 1).use { pg ->
                                                    val bmp = Bitmap.createBitmap(pg.width * 2, pg.height * 2, Bitmap.Config.ARGB_8888)
                                                    Canvas(bmp).drawColor(AndroidColor.WHITE)
                                                    pg.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                                    val f = File(dir, "PDF_${stamp}_p$pNum.png")
                                                    FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                                                    exported++
                                                }
                                            }
                                        }
                                    }
                                    exported
                                }
                            }
                            busy = false
                            res.onSuccess { count ->
                                statusMsg = if (isBn) "${count}টি PNG ছবি Downloads/MyHelper ফোল্ডারে সেভ হয়েছে" else "Saved $count PNG image(s) to Downloads/MyHelper"
                            }.onFailure {
                                Toast.makeText(context, it.message ?: "Error", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Image, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "PNG ছবি" else "To Images")
                }
            }

            OutlinedButton(
                enabled = !busy,
                onClick = {
                    val uri = pdfUri ?: return@OutlinedButton
                    busy = true
                    scope.launch {
                        val txt = withContext(Dispatchers.IO) {
                            context.contentResolver.openInputStream(uri)?.use {
                                extractReadableTextFromPdfBytes(it.readBytes())
                            }.orEmpty()
                        }
                        busy = false
                        extractedText = txt.ifBlank {
                            if (isBn) "সরাসরি টেক্সট পাওয়া যায়নি (স্ক্যান করা PDF হলে PNG ছবি বের করে OCR স্ক্যানার ব্যবহার করুন)।"
                            else "No embedded text found (if scanned PDF, export pages as PNG and run OCR Scanner)."
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isBn) "PDF থেকে টেক্সট বের করুন" else "Extract Text from PDF")
            }

            lastPdfFile?.let { f ->
                OutlinedButton(
                    onClick = {
                        val u = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                        val i = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, u)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(i, f.name))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "স্প্লিট PDF শেয়ার করুন" else "Share Split PDF")
                }
            }

            if (extractedText.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(extractedText, fontSize = 13.sp)
                    OutlinedButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("PDF Text", extractedText))
                        Toast.makeText(context, if (isBn) "কপি হয়েছে" else "Copied", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "কপি" else "Copy")
                    }
                }
            }
        }
    }
}
