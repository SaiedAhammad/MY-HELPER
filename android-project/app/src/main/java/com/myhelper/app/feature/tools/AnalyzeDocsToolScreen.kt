package com.myhelper.app.feature.tools

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

private data class AnalyzedDocResult(
    val fileName: String,
    val wordCount: Int,
    val lineCount: Int,
    val keyNumbers: List<String>,
    val summaryLines: List<String>,
    val fullText: String
)

@Composable
fun AnalyzeDocsToolContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var docResult by remember { mutableStateOf<AnalyzedDocResult?>(null) }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true
        errorMsg = null
        answer = null
        scope.launch {
            val res = withContext(Dispatchers.IO) { extractAndAnalyzeDocument(context, uri) }
            loading = false
            res.onSuccess { docResult = it }
                .onFailure { errorMsg = it.message ?: context.getString(R.string.tool_doc_read_error) }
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
                .clickable {
                    picker.launch(
                        arrayOf(
                            "application/pdf",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                            "text/plain",
                            "text/csv"
                        )
                    )
                }
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                text = docResult?.fileName ?: stringResource(R.string.tool_doc_pick_title),
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.tool_doc_formats_hint),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        errorMsg?.let { err ->
            Text(
                text = err,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        docResult?.let { doc ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = stringResource(R.string.tool_doc_summary_heading),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = "${doc.wordCount} words · ${doc.lineCount} lines",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (doc.keyNumbers.isNotEmpty()) {
                    Text(
                        text = "${stringResource(R.string.tool_doc_metrics_label)}: ${doc.keyNumbers.joinToString(", ")}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                doc.summaryLines.forEach { line ->
                    Text(
                        text = "• $line",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.tool_doc_ask_heading),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        placeholder = { Text(stringResource(R.string.tool_doc_ask_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = question.isNotBlank(),
                        onClick = {
                            answer = answerFromDocument(doc.fullText, question)
                        }
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
                answer?.let { ans ->
                    Text(
                        text = ans,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

private fun extractAndAnalyzeDocument(context: Context, uri: Uri): Result<AnalyzedDocResult> = runCatching {
    val fileName = run {
        var name = uri.lastPathSegment ?: "document"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = c.getString(idx) ?: name
            }
        }
        name
    }

    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: error("Unable to open file")

    val ext = fileName.substringAfterLast('.', "").lowercase()
    val extractedText = when (ext) {
        "docx", "xlsx", "pptx" -> extractOfficeXmlText(bytes)
        "pdf" -> extractPdfReadableText(bytes)
        else -> bytes.toString(Charsets.UTF_8)
    }.trim()

    val cleanText = extractedText.ifBlank { error(context.getString(R.string.tool_doc_empty_text)) }
    val lines = cleanText.lines().map { it.trim() }.filter { it.isNotBlank() }
    val words = cleanText.split(Regex("\\s+")).filter { it.isNotBlank() }
    val numbers = Regex("\\b\\d+(?:[.,]\\d+)?%?\\b")
        .findAll(cleanText)
        .map { it.value }
        .distinct()
        .take(10)
        .toList()

    AnalyzedDocResult(
        fileName = fileName,
        wordCount = words.size,
        lineCount = lines.size,
        keyNumbers = numbers,
        summaryLines = lines.take(8),
        fullText = cleanText
    )
}

private fun extractOfficeXmlText(bytes: ByteArray): String {
    val sb = StringBuilder()
    val factory = XmlPullParserFactory.newInstance()
    ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
        while (true) {
            val entry = zis.nextEntry ?: break
            val name = entry.name.lowercase()
            if (name.endsWith(".xml") && (
                    name.contains("word/document") ||
                        name.contains("xl/sharedstrings") ||
                        name.contains("xl/worksheets/sheet") ||
                        name.contains("ppt/slides/slide")
                    )
            ) {
                val xmlBytes = zis.readBytes()
                val parser = factory.newPullParser()
                parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.TEXT) {
                        val t = parser.text?.trim().orEmpty()
                        if (t.isNotBlank()) {
                            sb.append(t).append(' ')
                        }
                    } else if (event == XmlPullParser.END_TAG &&
                        (parser.name == "p" || parser.name == "si" || parser.name == "row")
                    ) {
                        sb.append('\n')
                    }
                    event = parser.next()
                }
            }
        }
    }
    return sb.toString()
}

private fun extractPdfReadableText(bytes: ByteArray): String {
    val raw = bytes.toString(Charsets.ISO_8859_1)
    val chunks = ArrayList<String>()
    val regex = Regex("\\(([^()]{2,200})\\)\\s*Tj")
    for (m in regex.findAll(raw)) {
        val cleaned = m.groupValues[1]
            .replace("\\(", "(")
            .replace("\\)", ")")
            .replace("\\n", "\n")
            .trim()
        if (cleaned.any { it.isLetterOrDigit() }) chunks.add(cleaned)
    }
    return chunks.joinToString("\n")
}

private fun answerFromDocument(fullText: String, question: String): String {
    val keywords = question.lowercase()
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length >= 2 }
        .toSet()
    val lines = fullText.lines().map { it.trim() }.filter { it.isNotBlank() }
    val scored = lines.map { line ->
        val lower = line.lowercase()
        val hits = keywords.count { lower.contains(it) }
        hits to line
    }.filter { it.first > 0 }
        .sortedByDescending { it.first }
        .take(5)
        .map { it.second }

    return if (scored.isNotEmpty()) {
        scored.joinToString("\n\n")
    } else {
        lines.take(3).joinToString("\n\n")
    }
}
