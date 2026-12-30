package com.myhelper.app.feature.tools

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

private data class ZipListEntry(
    val name: String,
    val isDirectory: Boolean,
    val isEncrypted: Boolean,
    val sizeBytes: Long
)

private fun queryZipName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) return c.getString(0) ?: "archive.zip"
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "archive.zip"
}

private fun formatZipSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}

private fun copyUriToTemp(context: Context, uri: Uri, dest: File) {
    context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(dest).use { out -> input.copyTo(out) }
    } ?: error("Cannot read file")
}

private fun openExtractedFile(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val ext = file.extension.lowercase(Locale.US)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, file.name))
    }.onFailure {
        Toast.makeText(context, "Saved: ${file.absolutePath}", Toast.LENGTH_LONG).show()
    }
}

@Composable
fun ZipToolContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBn = Locale.getDefault().language == "bn"

    var tab by remember { mutableStateOf("unzip") }
    var busy by remember { mutableStateOf(false) }

    // Unzip state
    var pickedZipFile by remember { mutableStateOf<File?>(null) }
    var pickedZipName by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<ZipListEntry>>(emptyList()) }
    var hasEncrypted by remember { mutableStateOf(false) }
    var unzipPassword by remember { mutableStateOf("") }
    var showUnzipPwd by remember { mutableStateOf(false) }
    var unzipError by remember { mutableStateOf<String?>(null) }
    var extractedFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var extractedFolderPath by remember { mutableStateOf("") }

    // Create ZIP state
    var filesToPack by remember { mutableStateOf<List<Pair<Uri, String>>>(emptyList()) }
    var archiveName by remember { mutableStateOf("my-archive") }
    var packPassword by remember { mutableStateOf("") }
    var showPackPwd by remember { mutableStateOf(false) }
    var createdZip by remember { mutableStateOf<File?>(null) }

    val zipPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        unzipError = null
        extractedFiles = emptyList()
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val name = queryZipName(context, uri)
                    val tempDir = File(context.cacheDir, "zip_work").apply { mkdirs() }
                    val tempZip = File(tempDir, "picked_${System.currentTimeMillis()}.zip")
                    copyUriToTemp(context, uri, tempZip)
                    val zf = ZipFile(tempZip)
                    val list = zf.fileHeaders.map { h ->
                        ZipListEntry(
                            name = h.fileName,
                            isDirectory = h.isDirectory,
                            isEncrypted = h.isEncrypted,
                            sizeBytes = h.uncompressedSize
                        )
                    }
                    Triple(tempZip, name, list)
                }
            }
            busy = false
            result.onSuccess { (tempZip, name, list) ->
                pickedZipFile = tempZip
                pickedZipName = name
                entries = list
                hasEncrypted = list.any { it.isEncrypted }
                if (hasEncrypted) {
                    Toast.makeText(
                        context,
                        if (isBn) "পাসওয়ার্ডযুক্ত ZIP — নিচে পাসওয়ার্ড লিখুন" else "Password-protected ZIP detected",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }.onFailure {
                unzipError = if (isBn) "ফাইলটি সঠিক ZIP আর্কাইভ নয়" else "Invalid or unreadable ZIP file"
            }
        }
    }

    val packPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val added = uris.map { it to queryZipName(context, it) }
        filesToPack = filesToPack + added
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Mode switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("unzip" to (if (isBn) "আনজিপ (Unzip)" else "Unzip"), "zip" to (if (isBn) "জিপ তৈরি (ZIP)" else "Create ZIP")).forEach { (id, label) ->
                val selected = tab == id
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { tab = id },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (tab == "unzip") {
            Button(
                onClick = { zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.Unarchive, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = pickedZipName.ifBlank {
                        if (isBn) "ZIP ফাইল বাছাই করুন" else "Choose a ZIP file"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Bold
                )
            }

            if (busy) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            if (entries.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "$pickedZipName · ${entries.count { !it.isDirectory }} ${if (isBn) "টি ফাইল" else "files"}" +
                            if (hasEncrypted) if (isBn) " · পাসওয়ার্ড সুরক্ষিত" else " · Protected" else "",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (hasEncrypted) {
                        OutlinedTextField(
                            value = unzipPassword,
                            onValueChange = {
                                unzipPassword = it
                                unzipError = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(if (isBn) "ZIP পাসওয়ার্ড" else "ZIP Password") },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                            visualTransformation = if (showUnzipPwd) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { showUnzipPwd = !showUnzipPwd }) {
                                    Icon(
                                        if (showUnzipPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null
                                    )
                                }
                            }
                        )
                    }

                    if (unzipError != null) {
                        Text(
                            text = unzipError.orEmpty(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = {
                            val zipFile = pickedZipFile ?: return@Button
                            if (hasEncrypted && unzipPassword.isEmpty()) {
                                unzipError = if (isBn) "পাসওয়ার্ড দিন" else "Please enter password"
                                return@Button
                            }
                            busy = true
                            unzipError = null
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val folderName = pickedZipName.removeSuffix(".zip").replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                            .ifBlank { "extracted" }
                                        val outDir = File(
                                            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                            "MyHelper/Unzipped/$folderName"
                                        ).apply { mkdirs() }
                                        val canonicalBase = outDir.canonicalPath + File.separator
                                        val zf = if (hasEncrypted) ZipFile(zipFile, unzipPassword.toCharArray()) else ZipFile(zipFile)

                                        val outList = mutableListOf<File>()
                                        for (hdr in zf.fileHeaders) {
                                            val cleanName = hdr.fileName.replace('\\', '/').trimStart('/')
                                            val target = File(outDir, cleanName)
                                            // Zip Slip protection
                                            if (!target.canonicalPath.startsWith(canonicalBase)) continue
                                            if (hdr.isDirectory) {
                                                target.mkdirs()
                                            } else {
                                                target.parentFile?.mkdirs()
                                                zf.extractFile(hdr, outDir.absolutePath, cleanName)
                                                if (target.exists()) outList.add(target)
                                            }
                                        }
                                        outDir.absolutePath to outList
                                    }
                                }
                                busy = false
                                res.onSuccess { (path, list) ->
                                    extractedFolderPath = path
                                    extractedFiles = list
                                    Toast.makeText(
                                        context,
                                        if (isBn) "${list.size}টি ফাইল আনজিপ হয়েছে: Downloads/MyHelper/Unzipped" else "Extracted ${list.size} files!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }.onFailure { err ->
                                    unzipError = if (err is ZipException && (err.type == ZipException.Type.WRONG_PASSWORD || err.message?.contains("password", true) == true)) {
                                        if (isBn) "ভুল পাসওয়ার্ড! সঠিক পাসওয়ার্ড দিন।" else "Wrong password. Please try again."
                                    } else {
                                        if (isBn) "আনজিপ করা যায়নি: ${err.message}" else "Extraction failed: ${err.message}"
                                    }
                                }
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Unarchive, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "সবগুলো আনজিপ করুন" else "Extract All Files", fontWeight = FontWeight.Bold)
                    }

                    entries.take(40).forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when {
                                    entry.isDirectory -> Icons.Rounded.Folder
                                    entry.isEncrypted -> Icons.Rounded.Lock
                                    else -> Icons.Rounded.InsertDriveFile
                                },
                                contentDescription = null,
                                tint = if (entry.isEncrypted) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = entry.name,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (!entry.isDirectory) {
                                Text(
                                    text = formatZipSize(entry.sizeBytes),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (extractedFiles.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isBn) "আনজিপ করা ফাইল (${extractedFiles.size})" else "Extracted Files (${extractedFiles.size})",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = extractedFolderPath,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    extractedFiles.take(30).forEach { file ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .clickable { openExtractedFile(context, file) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.InsertDriveFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = file.name,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        } else {
            // Create ZIP tab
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
                    onClick = { packPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "জিপ করতে ফাইল যোগ করুন" else "Add Files to ZIP")
                }

                filesToPack.forEachIndexed { index, (_, name) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.InsertDriveFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = name,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { filesToPack = filesToPack.filterIndexed { i, _ -> i != index } }) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                OutlinedTextField(
                    value = archiveName,
                    onValueChange = { archiveName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(if (isBn) "ZIP ফাইলের নাম" else "Archive name") }
                )

                OutlinedTextField(
                    value = packPassword,
                    onValueChange = { packPassword = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(if (isBn) "পাসওয়ার্ড (ঐচ্ছিক - AES-256)" else "Password (optional - AES-256)") },
                    visualTransformation = if (showPackPwd) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPackPwd = !showPackPwd }) {
                            Icon(
                                if (showPackPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    }
                )

                Button(
                    onClick = {
                        if (filesToPack.isEmpty()) return@Button
                        busy = true
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                runCatching {
                                    val tempDir = File(context.cacheDir, "zip_pack").apply {
                                        deleteRecursively()
                                        mkdirs()
                                    }
                                    val copiedFiles = filesToPack.mapNotNull { (uri, name) ->
                                        runCatching {
                                            val safe = name.replace(Regex("[/\\\\]"), "_")
                                            val dst = File(tempDir, safe)
                                            copyUriToTemp(context, uri, dst)
                                            dst
                                        }.getOrNull()
                                    }
                                    val outDir = File(
                                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                        "MyHelper"
                                    ).apply { mkdirs() }
                                    val cleanArchive = archiveName.trim().removeSuffix(".zip").ifBlank { "my-archive" }
                                    val outZip = File(outDir, "$cleanArchive.zip")
                                    if (outZip.exists()) outZip.delete()

                                    val pwd = packPassword.trim()
                                    val zf = if (pwd.isNotEmpty()) ZipFile(outZip, pwd.toCharArray()) else ZipFile(outZip)
                                    val params = ZipParameters().apply {
                                        compressionMethod = CompressionMethod.DEFLATE
                                        compressionLevel = CompressionLevel.NORMAL
                                        if (pwd.isNotEmpty()) {
                                            isEncryptFiles = true
                                            encryptionMethod = EncryptionMethod.AES
                                            aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                                        }
                                    }
                                    zf.addFiles(copiedFiles, params)
                                    tempDir.deleteRecursively()
                                    outZip
                                }
                            }
                            busy = false
                            res.onSuccess { file ->
                                createdZip = file
                                Toast.makeText(
                                    context,
                                    "Saved: Downloads/MyHelper/${file.name}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    if (isBn) "ZIP তৈরি করা যায়নি" else "Could not create ZIP",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    enabled = !busy && filesToPack.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "ZIP তৈরি করুন" else "Create ZIP", fontWeight = FontWeight.Bold)
                }

                createdZip?.let { file ->
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/zip"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, file.name))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Share ${file.name}")
                    }
                }
            }
        }
    }
}
