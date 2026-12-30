package com.myhelper.app.feature.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.myhelper.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

private enum class QrTab { Generate, Scan }
private enum class QrType { Text, Url, Wifi, Phone }

private fun generateQrBitmap(content: String, size: Int = 720): Bitmap? {
    if (content.isBlank()) return null
    return runCatching {
        val matrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (x in 0 until size) {
            for (y in 0 until size) {
                bmp.setPixel(x, y, if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE)
            }
        }
        bmp
    }.getOrNull()
}

private suspend fun scanBarcodes(bitmap: Bitmap): List<String> = suspendCancellableCoroutine { cont ->
    val scanner = BarcodeScanning.getClient()
    val img = InputImage.fromBitmap(bitmap, 0)
    scanner.process(img)
        .addOnSuccessListener { barcodes ->
            val values = barcodes.mapNotNull { it.rawValue?.takeIf { v -> v.isNotBlank() } }
            if (cont.isActive) cont.resume(values)
        }
        .addOnFailureListener {
            if (cont.isActive) cont.resume(emptyList())
        }
}

@Composable
fun QrBarcodeToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(QrTab.Generate) }
    var qrType by remember { mutableStateOf(QrType.Text) }
    var textValue by remember { mutableStateOf("") }
    var wifiSsid by remember { mutableStateOf("") }
    var wifiPass by remember { mutableStateOf("") }
    var scannedResults by remember { mutableStateOf<List<String>>(emptyList()) }
    var scanStatus by remember { mutableStateOf<String?>(null) }

    val payload = when (qrType) {
        QrType.Text -> textValue
        QrType.Url -> textValue.trim().let {
            if (it.isBlank()) "" else if (it.startsWith("http")) it else "https://$it"
        }
        QrType.Phone -> textValue.trim().let { if (it.isBlank()) "" else "tel:$it" }
        QrType.Wifi -> if (wifiSsid.isBlank()) "" else "WIFI:T:WPA;S:${wifiSsid.trim()};P:${wifiPass.trim()};;"
    }

    val qrBitmap = remember(payload) { generateQrBitmap(payload) }

    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            scanStatus = if (isBn) "স্ক্যান হচ্ছে..." else "Scanning..."
            val results = withContext(Dispatchers.IO) {
                val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    ?: return@withContext emptyList()
                scanBarcodes(bmp)
            }
            scannedResults = results
            scanStatus = if (results.isEmpty()) {
                if (isBn) "কোনো QR বা বারকোড পাওয়া যায়নি" else "No QR code or barcode detected"
            } else {
                if (isBn) "${results.size}টি কোড পাওয়া গেছে" else "Found ${results.size} code(s)"
            }
        }
    }

    val cameraScanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp == null) return@rememberLauncherForActivityResult
        scope.launch {
            scanStatus = if (isBn) "স্ক্যান হচ্ছে..." else "Scanning..."
            val results = scanBarcodes(bmp)
            scannedResults = results
            scanStatus = if (results.isEmpty()) {
                if (isBn) "কোনো QR বা বারকোড পাওয়া যায়নি" else "No QR code or barcode detected"
            } else {
                if (isBn) "${results.size}টি কোড পাওয়া গেছে" else "Found ${results.size} code(s)"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = tab == QrTab.Generate,
                onClick = { tab = QrTab.Generate },
                leadingIcon = { Icon(Icons.Rounded.QrCode2, null, Modifier.size(16.dp)) },
                label = { Text(if (isBn) "QR তৈরি" else "Generate") }
            )
            FilterChip(
                selected = tab == QrTab.Scan,
                onClick = { tab = QrTab.Scan },
                leadingIcon = { Icon(Icons.Rounded.QrCodeScanner, null, Modifier.size(16.dp)) },
                label = { Text(if (isBn) "স্ক্যানার" else "Scanner") }
            )
        }

        if (tab == QrTab.Generate) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    QrType.Text to (if (isBn) "টেক্সট" else "Text"),
                    QrType.Url to (if (isBn) "লিংক" else "URL"),
                    QrType.Wifi to "Wi-Fi",
                    QrType.Phone to (if (isBn) "ফোন" else "Phone")
                ).forEach { (type, label) ->
                    FilterChip(
                        selected = qrType == type,
                        onClick = { qrType = type },
                        label = { Text(label, fontSize = 11.sp) }
                    )
                }
            }

            if (qrType == QrType.Wifi) {
                OutlinedTextField(
                    value = wifiSsid,
                    onValueChange = { wifiSsid = it },
                    label = { Text(if (isBn) "Wi-Fi নাম (SSID)" else "Wi-Fi Name (SSID)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = wifiPass,
                    onValueChange = { wifiPass = it },
                    label = { Text(if (isBn) "পাসওয়ার্ড" else "Password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            } else {
                OutlinedTextField(
                    value = textValue,
                    onValueChange = { textValue = it },
                    label = {
                        Text(
                            when (qrType) {
                                QrType.Url -> if (isBn) "ওয়েবসাইট লিংক" else "Website URL"
                                QrType.Phone -> if (isBn) "ফোন নম্বর" else "Phone Number"
                                else -> if (isBn) "টেক্সট লিখুন" else "Enter text"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }

            if (qrBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "QR Code",
                        modifier = Modifier.size(220.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val dir = File(
                                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                "MyHelper"
                            ).apply { mkdirs() }
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                            val f = File(dir, "QR_$stamp.png")
                            FileOutputStream(f).use { qrBitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            Toast.makeText(
                                context,
                                if (isBn) "QR সেভ হয়েছে: Downloads/MyHelper/${f.name}" else "Saved QR: ${f.name}",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "সেভ PNG" else "Save PNG")
                    }
                    OutlinedButton(
                        onClick = {
                            val f = File(context.cacheDir, "share_qr.png")
                            FileOutputStream(f).use { qrBitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "QR Code"))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "শেয়ার" else "Share")
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { cameraScanLauncher.launch(null) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "ক্যামেরা" else "Camera")
                }
                OutlinedButton(
                    onClick = { pickImageLauncher.launch("image/*") },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Image, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "গ্যালারি" else "Gallery")
                }
            }

            scanStatus?.let {
                Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            scannedResults.forEach { value ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = value,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("QR", value))
                        Toast.makeText(context, if (isBn) "কপি হয়েছে" else "Copied", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "কপি" else "Copy", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
