package com.myhelper.app.feature.tools

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private data class VaultCategoryOption(
    val id: String,
    val label: String,
    val isCustom: Boolean = false
)

private data class VaultFileRecord(
    val id: String,
    val name: String,
    val mimeType: String,
    val size: Long,
    val category: String,
    val addedAt: Long,
    val ivBase64: String
)

private object LocalVaultCrypto {
    private const val PREFS_NAME = "myhelper_vault_prefs"
    private const val KEY_SALT = "salt_hex"
    private const val KEY_VERIFIER = "verifier_hex"
    private const val KEY_CUSTOM_CATS = "custom_categories"
    private const val KEY_ITEMS = "vault_items_json"
    private const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    fun vaultDir(context: Context): File = File(context.filesDir, "private_vault").apply { mkdirs() }
    fun previewCacheDir(context: Context): File = File(context.cacheDir, "vault_preview").apply { mkdirs() }

    fun clearPreviewCache(context: Context) {
        runCatching { previewCacheDir(context).deleteRecursively() }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasPassword(context: Context): Boolean {
        val p = prefs(context)
        return !p.getString(KEY_SALT, null).isNullOrBlank() && !p.getString(KEY_VERIFIER, null).isNullOrBlank()
    }

    private fun toHex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    private fun fromHex(hex: String): ByteArray {
        val clean = if (hex.length % 2 == 0) hex else "0$hex"
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    private fun computeVerifier(password: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(password.toByteArray(Charsets.UTF_8))
        return toHex(digest.digest())
    }

    fun deriveKey(password: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(password.toCharArray(), salt, 30_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    fun setupPassword(context: Context, password: String): SecretKey {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val verifier = computeVerifier(password, salt)
        prefs(context).edit()
            .putString(KEY_SALT, toHex(salt))
            .putString(KEY_VERIFIER, verifier)
            .apply()
        return deriveKey(password, salt)
    }

    fun verifyAndDerive(context: Context, password: String): SecretKey? {
        val p = prefs(context)
        val saltHex = p.getString(KEY_SALT, null) ?: return null
        val storedVerifier = p.getString(KEY_VERIFIER, null) ?: return null
        val salt = fromHex(saltHex)
        val candidate = computeVerifier(password, salt)
        if (!MessageDigest.isEqual(candidate.toByteArray(), storedVerifier.toByteArray())) return null
        return deriveKey(password, salt)
    }

    fun loadCustomCategories(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_CUSTOM_CATS, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun saveCustomCategories(context: Context, cats: List<String>) {
        val arr = JSONArray()
        cats.forEach { arr.put(it) }
        prefs(context).edit().putString(KEY_CUSTOM_CATS, arr.toString()).apply()
    }

    fun loadItems(context: Context): List<VaultFileRecord> {
        val raw = prefs(context).getString(KEY_ITEMS, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        VaultFileRecord(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            mimeType = o.optString("mimeType", "application/octet-stream"),
                            size = o.optLong("size", 0L),
                            category = o.optString("category", "files"),
                            addedAt = o.optLong("addedAt", System.currentTimeMillis()),
                            ivBase64 = o.optString("iv", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveItems(context: Context, items: List<VaultFileRecord>) {
        val arr = JSONArray()
        items.forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("name", r.name)
                    .put("mimeType", r.mimeType)
                    .put("size", r.size)
                    .put("category", r.category)
                    .put("addedAt", r.addedAt)
                    .put("iv", r.ivBase64)
            )
        }
        prefs(context).edit().putString(KEY_ITEMS, arr.toString()).apply()
    }

    fun encryptFromUri(context: Context, uri: Uri, key: SecretKey, targetFile: File): Pair<String, Long> {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(AES_TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        var total = 0L
        context.contentResolver.openInputStream(uri)?.use { input ->
            CipherOutputStream(FileOutputStream(targetFile), cipher).use { cos ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    cos.write(buf, 0, read)
                    total += read
                }
            }
        } ?: error("Cannot read selected file")
        return android.util.Base64.encodeToString(iv, android.util.Base64.NO_WRAP) to total
    }

    fun decryptToFile(encryptedFile: File, ivBase64: String, key: SecretKey, destFile: File) {
        val iv = android.util.Base64.decode(ivBase64, android.util.Base64.NO_WRAP)
        val cipher = Cipher.getInstance(AES_TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        destFile.parentFile?.mkdirs()
        CipherInputStream(FileInputStream(encryptedFile), cipher).use { cis ->
            FileOutputStream(destFile).use { out ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = cis.read(buf)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                }
            }
        }
    }

    fun reencryptAll(
        context: Context,
        items: List<VaultFileRecord>,
        oldKey: SecretKey,
        newPassword: String
    ): Pair<SecretKey, List<VaultFileRecord>> {
        val newSalt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val newKey = deriveKey(newPassword, newSalt)
        val updated = items.map { record ->
            val src = File(vaultDir(context), "${record.id}.enc")
            if (!src.exists()) return@map record
            val tempDec = File(previewCacheDir(context), "${record.id}.tmp")
            val tempEnc = File(vaultDir(context), "${record.id}.new")
            runCatching {
                decryptToFile(src, record.ivBase64, oldKey, tempDec)
                val newIv = ByteArray(12).also { SecureRandom().nextBytes(it) }
                val cipher = Cipher.getInstance(AES_TRANSFORMATION).apply {
                    init(Cipher.ENCRYPT_MODE, newKey, GCMParameterSpec(GCM_TAG_BITS, newIv))
                }
                FileInputStream(tempDec).use { fis ->
                    CipherOutputStream(FileOutputStream(tempEnc), cipher).use { cos ->
                        fis.copyTo(cos)
                    }
                }
                src.delete()
                tempEnc.renameTo(src)
                tempDec.delete()
                record.copy(ivBase64 = android.util.Base64.encodeToString(newIv, android.util.Base64.NO_WRAP))
            }.getOrElse {
                tempDec.delete()
                tempEnc.delete()
                record
            }
        }
        prefs(context).edit()
            .putString(KEY_SALT, toHex(newSalt))
            .putString(KEY_VERIFIER, computeVerifier(newPassword, newSalt))
            .apply()
        saveItems(context, updated)
        return newKey to updated
    }

    fun guessCategory(mimeType: String, name: String): String {
        val m = mimeType.lowercase(Locale.US)
        val n = name.lowercase(Locale.US)
        return when {
            m.startsWith("image/") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp") || n.endsWith(".gif") -> "photos"
            m.startsWith("video/") || n.endsWith(".mp4") || n.endsWith(".mkv") || n.endsWith(".mov") || n.endsWith(".webm") || n.endsWith(".3gp") -> "videos"
            m.startsWith("audio/") || n.endsWith(".mp3") || n.endsWith(".m4a") || n.endsWith(".wav") || n.endsWith(".ogg") || n.endsWith(".aac") -> "audio"
            m.contains("pdf") || m.contains("word") || m.contains("sheet") || m.contains("text") || n.endsWith(".pdf") || n.endsWith(".docx") || n.endsWith(".txt") || n.endsWith(".xlsx") -> "documents"
            else -> "files"
        }
    }
}

private fun formatVaultSize(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}

private fun vaultIconFor(category: String): ImageVector = when (category) {
    "photos" -> Icons.Rounded.Image
    "videos" -> Icons.Rounded.VideoFile
    "audio" -> Icons.Rounded.AudioFile
    "documents" -> Icons.Rounded.Description
    else -> Icons.Rounded.InsertDriveFile
}

private fun queryVaultFileName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) return c.getString(0) ?: "file"
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "file"
}

@Composable
fun LockerToolContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBn = Locale.getDefault().language == "bn"

    var hasPassword by remember { mutableStateOf(LocalVaultCrypto.hasPassword(context)) }
    var secretKey by remember { mutableStateOf<SecretKey?>(null) }
    var items by remember { mutableStateOf(LocalVaultCrypto.loadItems(context)) }
    var customCategories by remember { mutableStateOf(LocalVaultCrypto.loadCustomCategories(context)) }

    var passwordInput by remember { mutableStateOf("") }
    var confirmInput by remember { mutableStateOf("") }
    var showPwd by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    var selectedCategory by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var showChangePwdDialog by remember { mutableStateOf(false) }
    var newPwd by remember { mutableStateOf("") }
    var newPwdConfirm by remember { mutableStateOf("") }

    val builtInCategories = remember(isBn) {
        listOf(
            VaultCategoryOption("photos", if (isBn) "ছবি" else "Photos"),
            VaultCategoryOption("videos", if (isBn) "ভিডিও" else "Videos"),
            VaultCategoryOption("audio", if (isBn) "অডিও" else "Audio"),
            VaultCategoryOption("documents", if (isBn) "ডকুমেন্ট" else "Documents"),
            VaultCategoryOption("files", if (isBn) "অন্যান্য ফাইল" else "Other Files")
        )
    }

    val allCategories = remember(builtInCategories, customCategories) {
        builtInCategories + customCategories.map { VaultCategoryOption("custom:$it", it, isCustom = true) }
    }

    fun categoryLabel(id: String): String =
        allCategories.find { it.id == id }?.label ?: if (id.startsWith("custom:")) id.removePrefix("custom:") else id

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val key = secretKey ?: return@rememberLauncherForActivityResult
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val added = withContext(Dispatchers.IO) {
                val list = mutableListOf<VaultFileRecord>()
                uris.forEachIndexed { idx, uri ->
                    runCatching {
                        val name = queryVaultFileName(context, uri)
                        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                        val id = UUID.randomUUID().toString()
                        val target = File(LocalVaultCrypto.vaultDir(context), "$id.enc")
                        val (ivBase64, size) = LocalVaultCrypto.encryptFromUri(context, uri, key, target)
                        val cat = if (selectedCategory != "all") selectedCategory else LocalVaultCrypto.guessCategory(mime, name)
                        list.add(
                            VaultFileRecord(
                                id = id,
                                name = name,
                                mimeType = mime,
                                size = size,
                                category = cat,
                                addedAt = System.currentTimeMillis() + idx,
                                ivBase64 = ivBase64
                            )
                        )
                    }
                }
                list
            }
            if (added.isNotEmpty()) {
                val next = added + items
                items = next
                LocalVaultCrypto.saveItems(context, next)
                Toast.makeText(
                    context,
                    if (isBn) "${added.size}টি ফাইল লকারে এনক্রিপ্ট করে রাখা হয়েছে" else "${added.size} file(s) encrypted & locked",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    context,
                    if (isBn) "ফাইল যোগ করা যায়নি" else "Could not import files",
                    Toast.LENGTH_SHORT
                ).show()
            }
            busy = false
        }
    }

    if (secretKey == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 148.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(20.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(26.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFB91C1C)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (!hasPassword) {
                        if (isBn) "প্রাইভেট লকার তৈরি করুন" else "Set Up Private Locker"
                    } else {
                        if (isBn) "লকার আনলক করুন" else "Unlock Private Locker"
                    },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isBn) {
                        "ছবি, ভিডিও, অডিও ও যেকোনো ফাইল AES-256 এনক্রিপশনে এই ফোনেই গোপন থাকবে।"
                    } else {
                        "Photos, videos, audio, and any file stay encrypted inside private app storage."
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = {
                        passwordInput = it
                        authError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(if (isBn) "পাসওয়ার্ড বা পিন" else "Password or PIN") },
                    visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPwd = !showPwd }) {
                            Icon(
                                if (showPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    }
                )

                if (!hasPassword) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = {
                            confirmInput = it
                            authError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(if (isBn) "পাসওয়ার্ড নিশ্চিত করুন" else "Confirm password") },
                        visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                }

                if (authError != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = authError.orEmpty(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (!hasPassword) {
                            if (passwordInput.length < 4) {
                                authError = if (isBn) "কমপক্ষে ৪ অক্ষরের পাসওয়ার্ড দিন" else "Minimum 4 characters required"
                                return@Button
                            }
                            if (passwordInput != confirmInput) {
                                authError = if (isBn) "পাসওয়ার্ড দুটি মেলেনি" else "Passwords do not match"
                                return@Button
                            }
                            busy = true
                            scope.launch {
                                val key = withContext(Dispatchers.IO) {
                                    LocalVaultCrypto.setupPassword(context, passwordInput)
                                }
                                hasPassword = true
                                secretKey = key
                                passwordInput = ""
                                confirmInput = ""
                                busy = false
                            }
                        } else {
                            busy = true
                            scope.launch {
                                val key = withContext(Dispatchers.IO) {
                                    LocalVaultCrypto.verifyAndDerive(context, passwordInput)
                                }
                                if (key == null) {
                                    authError = if (isBn) "ভুল পাসওয়ার্ড! আবার চেষ্টা করুন" else "Wrong password. Try again."
                                } else {
                                    secretKey = key
                                    passwordInput = ""
                                }
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(if (!hasPassword) Icons.Rounded.Lock else Icons.Rounded.LockOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (!hasPassword) {
                                if (isBn) "লকার তৈরি করুন" else "Create Locker"
                            } else {
                                if (isBn) "আনলক করুন" else "Unlock"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        return
    }

    val filtered = remember(items, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        items.filter { rec ->
            (selectedCategory == "all" || rec.category == selectedCategory) &&
                (q.isEmpty() || rec.name.lowercase(Locale.US).contains(q))
        }.sortedByDescending { it.addedAt }
    }
    val totalSize = remember(items) { items.sumOf { it.size } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary + actions card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isBn) "গোপন এনক্রিপ্টেড লকার" else "Private Encrypted Vault",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${items.size} ${if (isBn) "টি ফাইল" else "files"} · ${formatVaultSize(totalSize)} · AES-256",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBn) "ফাইল যোগ" else "Add Files", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { showChangePwdDialog = true },
                    modifier = Modifier.height(44.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                OutlinedButton(
                    onClick = {
                        LocalVaultCrypto.clearPreviewCache(context)
                        secretKey = null
                    },
                    modifier = Modifier.height(44.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Search
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            placeholder = { Text(if (isBn) "লকারে ফাইল খুঁজুন..." else "Search locked files...") }
        )

        // Category strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VaultFilterButton(
                label = "${if (isBn) "সব" else "All"} (${items.size})",
                selected = selectedCategory == "all",
                onClick = { selectedCategory = "all" }
            )
            allCategories.forEach { cat ->
                val count = items.count { it.category == cat.id }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VaultFilterButton(
                        label = "${cat.label} ($count)",
                        selected = selectedCategory == cat.id,
                        onClick = { selectedCategory = cat.id }
                    )
                    if (cat.isCustom) {
                        IconButton(
                            onClick = {
                                val nextCats = customCategories.filter { it != cat.label }
                                val nextItems = items.map {
                                    if (it.category == cat.id) it.copy(category = "files") else it
                                }
                                customCategories = nextCats
                                items = nextItems
                                LocalVaultCrypto.saveCustomCategories(context, nextCats)
                                LocalVaultCrypto.saveItems(context, nextItems)
                                if (selectedCategory == cat.id) selectedCategory = "all"
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = { showAddCategoryDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(38.dp)
            ) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isBn) "ক্যাটাগরি" else "New", fontSize = 12.sp)
            }
        }

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (isBn) "এই ক্যাটাগরিতে কোনো ফাইল নেই" else "No locked files here yet",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isBn) "উপরের 'ফাইল যোগ' বাটনে চাপুন।" else "Tap Add Files above to lock photos, videos, audio, or docs.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            filtered.forEach { rec ->
                var moveMenuOpen by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                        .clickable {
                            val key = secretKey ?: return@clickable
                            scope.launch {
                                busy = true
                                val outFile = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val src = File(LocalVaultCrypto.vaultDir(context), "${rec.id}.enc")
                                        val safeName = rec.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                        val dst = File(LocalVaultCrypto.previewCacheDir(context), safeName)
                                        LocalVaultCrypto.decryptToFile(src, rec.ivBase64, key, dst)
                                        dst
                                    }.getOrNull()
                                }
                                busy = false
                                if (outFile != null) {
                                    runCatching {
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(uri, rec.mimeType)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, rec.name))
                                    }.onFailure {
                                        Toast.makeText(context, if (isBn) "খোলার জন্য উপযুক্ত অ্যাপ নেই" else "No app found to open this file", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    Toast.makeText(context, if (isBn) "ডিক্রিপ্ট করা যায়নি" else "Failed to decrypt", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            vaultIconFor(rec.category),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rec.name,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${categoryLabel(rec.category)} · ${formatVaultSize(rec.size)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(onClick = { moveMenuOpen = true }) {
                            Icon(Icons.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(
                            expanded = moveMenuOpen,
                            onDismissRequest = { moveMenuOpen = false }
                        ) {
                            allCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.label) },
                                    onClick = {
                                        val next = items.map { if (it.id == rec.id) it.copy(category = cat.id) else it }
                                        items = next
                                        LocalVaultCrypto.saveItems(context, next)
                                        moveMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = {
                        val key = secretKey ?: return@IconButton
                        scope.launch {
                            busy = true
                            val saved = withContext(Dispatchers.IO) {
                                runCatching {
                                    val src = File(LocalVaultCrypto.vaultDir(context), "${rec.id}.enc")
                                    val exportDir = File(
                                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                        "MyHelper/VaultExport"
                                    ).apply { mkdirs() }
                                    val dst = File(exportDir, rec.name.replace(Regex("[/\\\\]"), "_"))
                                    LocalVaultCrypto.decryptToFile(src, rec.ivBase64, key, dst)
                                    dst
                                }.getOrNull()
                            }
                            busy = false
                            Toast.makeText(
                                context,
                                if (saved != null) "Saved: Downloads/MyHelper/VaultExport/${saved.name}"
                                else if (isBn) "এক্সপোর্ট ব্যর্থ হয়েছে" else "Export failed",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = {
                        File(LocalVaultCrypto.vaultDir(context), "${rec.id}.enc").delete()
                        val next = items.filter { it.id != rec.id }
                        items = next
                        LocalVaultCrypto.saveItems(context, next)
                    }) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAddCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text(if (isBn) "নতুন ক্যাটাগরি যোগ করুন" else "New Category") },
            text = {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { newCategoryName = it },
                    singleLine = true,
                    placeholder = { Text(if (isBn) "যেমন: NID, ব্যক্তিগত" else "e.g., IDs, Personal") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = newCategoryName.trim()
                    if (trimmed.isNotEmpty() && customCategories.none { it.equals(trimmed, ignoreCase = true) }) {
                        val next = customCategories + trimmed
                        customCategories = next
                        LocalVaultCrypto.saveCustomCategories(context, next)
                        selectedCategory = "custom:$trimmed"
                    }
                    newCategoryName = ""
                    showAddCategoryDialog = false
                }) { Text(if (isBn) "যোগ করুন" else "Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) { Text(if (isBn) "বাতিল" else "Cancel") }
            }
        )
    }

    if (showChangePwdDialog) {
        AlertDialog(
            onDismissRequest = { showChangePwdDialog = false },
            title = { Text(if (isBn) "পাসওয়ার্ড পরিবর্তন" else "Change Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPwd,
                        onValueChange = { newPwd = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text(if (isBn) "নতুন পাসওয়ার্ড" else "New password") }
                    )
                    OutlinedTextField(
                        value = newPwdConfirm,
                        onValueChange = { newPwdConfirm = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text(if (isBn) "নিশ্চিত করুন" else "Confirm password") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val oldKey = secretKey ?: return@TextButton
                    if (newPwd.length < 4 || newPwd != newPwdConfirm) {
                        Toast.makeText(context, if (isBn) "সঠিক পাসওয়ার্ড দিন (৪+ অক্ষর)" else "Enter matching 4+ char passwords", Toast.LENGTH_SHORT).show()
                        return@TextButton
                    }
                    showChangePwdDialog = false
                    busy = true
                    scope.launch {
                        val (nextKey, nextItems) = withContext(Dispatchers.IO) {
                            LocalVaultCrypto.reencryptAll(context, items, oldKey, newPwd)
                        }
                        secretKey = nextKey
                        items = nextItems
                        newPwd = ""
                        newPwdConfirm = ""
                        busy = false
                        Toast.makeText(context, if (isBn) "পাসওয়ার্ড বদলানো হয়েছে" else "Password updated", Toast.LENGTH_SHORT).show()
                    }
                }) { Text(if (isBn) "আপডেট" else "Update") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePwdDialog = false }) { Text(if (isBn) "বাতিল" else "Cancel") }
            }
        )
    }
}

@Composable
private fun VaultFilterButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surface
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        )
    }
}
