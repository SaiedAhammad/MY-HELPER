package com.myhelper.app.feature.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Base64
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private data class SavedPasswordEntry(
    val id: String,
    val title: String,
    val username: String,
    val password: String
)

private fun deriveAesKey(pass: String, salt: ByteArray): SecretKeySpec {
    val spec = PBEKeySpec(pass.toCharArray(), salt, 45_000, 256)
    val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    return SecretKeySpec(bytes, "AES")
}

private fun saveEncryptedPasswords(context: Context, master: String, list: List<SavedPasswordEntry>) {
    val arr = JSONArray()
    list.forEach {
        arr.put(JSONObject().apply {
            put("id", it.id)
            put("title", it.title)
            put("username", it.username)
            put("password", it.password)
        })
    }
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, deriveAesKey(master, salt), GCMParameterSpec(128, iv))
    val ct = cipher.doFinal(arr.toString().toByteArray(Charsets.UTF_8))
    val obj = JSONObject().apply {
        put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
        put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
        put("ct", Base64.encodeToString(ct, Base64.NO_WRAP))
    }
    File(context.filesDir, "pwd_vault_enc.json").writeText(obj.toString())
}

private fun loadEncryptedPasswords(context: Context, master: String): List<SavedPasswordEntry>? {
    val file = File(context.filesDir, "pwd_vault_enc.json")
    if (!file.exists()) return emptyList()
    return runCatching {
        val obj = JSONObject(file.readText())
        val salt = Base64.decode(obj.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(obj.getString("iv"), Base64.NO_WRAP)
        val ct = Base64.decode(obj.getString("ct"), Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveAesKey(master, salt), GCMParameterSpec(128, iv))
        val plain = String(cipher.doFinal(ct), Charsets.UTF_8)
        val arr = JSONArray(plain)
        buildList {
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                add(SavedPasswordEntry(
                    id = item.getString("id"),
                    title = item.getString("title"),
                    username = item.getString("username"),
                    password = item.getString("password")
                ))
            }
        }
    }.getOrNull()
}

private fun generateStrongPassword(len: Int, upper: Boolean, digits: Boolean, symbols: Boolean): String {
    val sb = StringBuilder("abcdefghijklmnopqrstuvwxyz")
    if (upper) sb.append("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
    if (digits) sb.append("0123456789")
    if (symbols) sb.append("!@#\$%^&*()-_=+?")
    val chars = sb.toString()
    val rng = SecureRandom()
    return buildString {
        repeat(len) { append(chars[rng.nextInt(chars.length)]) }
    }
}

@Composable
fun PasswordManagerToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val vaultExists = remember { File(context.filesDir, "pwd_vault_enc.json").exists() }

    var len by remember { mutableFloatStateOf(16f) }
    var useUpper by remember { mutableStateOf(true) }
    var useDigits by remember { mutableStateOf(true) }
    var useSymbols by remember { mutableStateOf(true) }
    var generated by remember { mutableStateOf(generateStrongPassword(16, true, true, true)) }

    var masterPin by remember { mutableStateOf("") }
    var unlockedMaster by remember { mutableStateOf<String?>(null) }
    var entries by remember { mutableStateOf<List<SavedPasswordEntry>>(emptyList()) }
    var showPwdIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var newTitle by remember { mutableStateOf("") }
    var newUser by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Generator Card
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
                text = if (isBn) "পাসওয়ার্ড জেনারেটর" else "Password Generator",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp
            )
            Text(
                text = generated,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .padding(12.dp)
            )
            Text(if (isBn) "দৈর্ঘ্য: ${len.toInt()}" else "Length: ${len.toInt()}", fontSize = 12.sp)
            Slider(value = len, onValueChange = { len = it }, valueRange = 8f..32f)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Checkbox(checked = useUpper, onCheckedChange = { useUpper = it })
                Text("A-Z", fontSize = 12.sp)
                Checkbox(checked = useDigits, onCheckedChange = { useDigits = it })
                Text("0-9", fontSize = 12.sp)
                Checkbox(checked = useSymbols, onCheckedChange = { useSymbols = it })
                Text("!@#", fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { generated = generateStrongPassword(len.toInt(), useUpper, useDigits, useSymbols) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "নতুন তৈরি" else "Generate")
                }
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Password", generated))
                        Toast.makeText(context, if (isBn) "কপি হয়েছে" else "Copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "কপি" else "Copy")
                }
            }
        }

        // Encrypted Vault Card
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
                text = if (isBn) "এনক্রিপ্টেড পাসওয়ার্ড ভল্ট (AES-256)" else "Encrypted Password Vault (AES-256)",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp
            )

            if (unlockedMaster == null) {
                OutlinedTextField(
                    value = masterPin,
                    onValueChange = { masterPin = it },
                    label = {
                        Text(
                            if (vaultExists) (if (isBn) "মাস্টার পাসওয়ার্ড দিন" else "Enter Master Password")
                            else (if (isBn) "নতুন মাস্টার পাসওয়ার্ড তৈরি করুন" else "Set New Master Password")
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Button(
                    onClick = {
                        if (masterPin.length < 4) {
                            Toast.makeText(context, if (isBn) "কমপক্ষে ৪ অক্ষর দিন" else "Use at least 4 characters", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val loaded = loadEncryptedPasswords(context, masterPin)
                        if (loaded == null) {
                            Toast.makeText(context, if (isBn) "ভুল পাসওয়ার্ড" else "Wrong password", Toast.LENGTH_SHORT).show()
                        } else {
                            entries = loaded
                            unlockedMaster = masterPin
                            if (!vaultExists) saveEncryptedPasswords(context, masterPin, loaded)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (vaultExists) (if (isBn) "আনলক করুন" else "Unlock Vault") else (if (isBn) "ভল্ট তৈরি করুন" else "Create Vault"))
                }
            } else {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text(if (isBn) "অ্যাপ / ওয়েবসাইট" else "Site / App Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = newUser,
                    onValueChange = { newUser = it },
                    label = { Text(if (isBn) "ইউজারনেম / ইমেইল" else "Username / Email") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it },
                    label = { Text(if (isBn) "পাসওয়ার্ড" else "Password") },
                    trailingIcon = {
                        OutlinedButton(onClick = { newPass = generated }) {
                            Text(if (isBn) "জেনারেট" else "Use Gen", fontSize = 10.sp)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Button(
                    onClick = {
                        if (newTitle.isBlank() || newPass.isBlank()) return@Button
                        val next = entries + SavedPasswordEntry(
                            id = "${System.currentTimeMillis()}",
                            title = newTitle.trim(),
                            username = newUser.trim(),
                            password = newPass
                        )
                        entries = next
                        saveEncryptedPasswords(context, unlockedMaster!!, next)
                        newTitle = ""
                        newUser = ""
                        newPass = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "সেভ করুন" else "Save Password")
                }

                entries.forEach { item ->
                    val visible = showPwdIds.contains(item.id)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                if (item.username.isNotBlank()) {
                                    Text(item.username, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row {
                                IconButton(onClick = {
                                    showPwdIds = if (visible) showPwdIds - item.id else showPwdIds + item.id
                                }) {
                                    Icon(if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                                }
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText(item.title, item.password))
                                    Toast.makeText(context, if (isBn) "কপি হয়েছে" else "Copied", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, null)
                                }
                                IconButton(onClick = {
                                    val next = entries.filterNot { it.id == item.id }
                                    entries = next
                                    saveEncryptedPasswords(context, unlockedMaster!!, next)
                                }) {
                                    Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        Text(
                            text = if (visible) item.password else "•".repeat(item.password.length.coerceAtMost(14)),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
