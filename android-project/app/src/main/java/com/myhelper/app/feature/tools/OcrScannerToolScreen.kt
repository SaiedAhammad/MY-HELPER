package com.myhelper.app.feature.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.myhelper.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

private enum class OcrScript { Latin, Devanagari }

private suspend fun runMlKitOcr(bitmap: Bitmap, script: OcrScript): String =
    suspendCancellableCoroutine { cont ->
        val recognizer = when (script) {
            OcrScript.Latin -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            OcrScript.Devanagari -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        }
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result.text.orEmpty())
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume("")
            }
    }

@Composable
fun OcrScannerToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val scope = rememberCoroutineScope()

    var script by remember { mutableStateOf(OcrScript.Latin) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun processBitmap(bmp: Bitmap) {
        preview = bmp
        busy = true
        scope.launch {
            val extracted = withContext(Dispatchers.Default) { runMlKitOcr(bmp, script) }
            busy = false
            text = extracted
            if (extracted.isBlank()) {
                Toast.makeText(
                    context,
                    if (isBn) "ছবিতে কোনো লেখা পাওয়া যায়নি" else "No readable text found in image",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }
            if (bmp != null) processBitmap(bmp)
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) processBitmap(bmp)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isBn) "যেকোনো ছবি বা স্ক্রিনশট থেকে অফলাইনে লেখা বের করে কপি বা শেয়ার করুন।"
            else "Extract text offline from any photo or screenshot to copy or share.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = script == OcrScript.Latin,
                onClick = { script = OcrScript.Latin },
                label = { Text(if (isBn) "ইংরেজি / Latin" else "English / Latin") }
            )
            FilterChip(
                selected = script == OcrScript.Devanagari,
                onClick = { script = OcrScript.Devanagari },
                label = { Text(if (isBn) "বাংলা / হিন্দি স্ক্রিপ্ট" else "Devanagari / Indic") }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(onClick = { camera.launch(null) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.CameraAlt, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "ক্যামেরা" else "Camera")
            }
            OutlinedButton(onClick = { gallery.launch("image/*") }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Image, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "ছবি বাছুন" else "Pick Image")
            }
        }

        preview?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp)),
                contentScale = ContentScale.Fit
            )
        }

        if (busy) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(if (isBn) "লেখা পড়া হচ্ছে..." else "Reading text...")
            }
        }

        if (text.isNotBlank()) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(if (isBn) "পাওয়া লেখা" else "Extracted Text") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 5
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("OCR", text))
                        Toast.makeText(context, if (isBn) "কপি হয়েছে" else "Copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "কপি" else "Copy")
                }
                OutlinedButton(
                    onClick = {
                        val i = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(i, "Share Text"))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "শেয়ার" else "Share")
                }
            }
        }
    }
}
