package com.myhelper.app.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.os.LocaleListCompat
import coil.compose.AsyncImage
import com.myhelper.app.BuildConfig
import com.myhelper.app.R
import com.myhelper.app.core.data.SettingsDataStore
import com.myhelper.app.core.data.UserSettings
import com.myhelper.app.feature.auth.GoogleAuthManager
import com.myhelper.app.feature.downloads.YtDlpEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

@Composable
fun SettingsScreen(
    settings: UserSettings,
    store: SettingsDataStore,
    onBack: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showClearConfirm by remember { mutableStateOf(false) }

    var signingIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    var updateStatus by remember { mutableStateOf<String?>(null) }
    var latestApkUrl by remember {
        mutableStateOf(
            if (BuildConfig.GITHUB_REPO.isNotBlank()) {
                "https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest/download/MyHelper-latest.apk"
            } else ""
        )
    }
    var checkingUpdate by remember { mutableStateOf(false) }
    var downloadingApk by remember { mutableStateOf(false) }
    var apkProgress by remember { mutableIntStateOf(0) }

    var updatingEngine by remember { mutableStateOf(false) }
    var engineStatus by remember { mutableStateOf<String?>(null) }

    val engineUpdatedLabel = stringResource(R.string.engine_updated)
    val engineUpdateFailedLabel = stringResource(R.string.engine_update_failed)
    val checkingLabel = stringResource(R.string.update_checking)
    val upToDateLabel = stringResource(R.string.update_up_to_date)
    val updateAvailableLabel = stringResource(R.string.update_available)
    val repoMissingLabel = stringResource(R.string.update_repo_missing)
    val checkFailedLabel = stringResource(R.string.update_check_failed)

    fun installDownloadedApk(apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
            runCatching { context.startActivity(permIntent) }
            Toast.makeText(context, R.string.update_allow_install_perm, Toast.LENGTH_LONG).show()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(installIntent) }
            .onFailure {
                Toast.makeText(context, R.string.update_install_failed, Toast.LENGTH_LONG).show()
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 52.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back_label),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.nav_settings),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            IconButton(
                onClick = onOpenMenu,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            ) {
                Icon(
                    Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.menu_title),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Google Account Sign-In Card
        SectionCard(title = stringResource(R.string.account_section)) {
            if (settings.userEmail.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        if (settings.userPhotoUrl.isNotBlank()) {
                            AsyncImage(
                                model = settings.userPhotoUrl,
                                contentDescription = settings.userName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = settings.userName.ifBlank { settings.userEmail },
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = settings.userEmail,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(onClick = {
                        scope.launch {
                            GoogleAuthManager.signOut(context)
                            store.clearUserAccount()
                        }
                    }) {
                        Text(stringResource(R.string.sign_out))
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.google_signin_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                if (authError != null) {
                    Text(authError!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
                Button(
                    enabled = !signingIn,
                    onClick = {
                        signingIn = true
                        authError = null
                        scope.launch {
                            val res = GoogleAuthManager.signInWithGoogle(context)
                            signingIn = false
                            res.onSuccess { account ->
                                store.saveUserAccount(
                                    uid = account.uid,
                                    email = account.email,
                                    name = account.displayName,
                                    photoUrl = account.photoUrl,
                                    refreshToken = account.refreshToken
                                )
                            }.onFailure { err ->
                                authError = err.message
                            }
                        }
                    }
                ) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (signingIn) R.string.signing_in else R.string.sign_in_google))
                }
            }
        }

        SectionCard(title = stringResource(R.string.section_general)) {
            Text(stringResource(R.string.language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.language == "en",
                    onClick = {
                        scope.launch { store.setLanguage("en") }
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
                    },
                    label = { Text("English") }
                )
                FilterChip(
                    selected = settings.language == "bn",
                    onClick = {
                        scope.launch { store.setLanguage("bn") }
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("bn"))
                    },
                    label = { Text("বাংলা") }
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.theme), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "system" to R.string.theme_system,
                    "light" to R.string.theme_light,
                    "dark" to R.string.theme_dark
                ).forEach { (key, res) ->
                    FilterChip(
                        selected = settings.themeMode == key,
                        onClick = { scope.launch { store.setThemeMode(key) } },
                        label = { Text(stringResource(res)) }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.default_quality), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "best" to R.string.quality_auto_best,
                    "1080p" to R.string.quality_1080p,
                    "720p" to R.string.quality_720p,
                    "480p" to R.string.quality_480p,
                    "audio" to R.string.quality_audio
                ).forEach { (key, res) ->
                    FilterChip(
                        selected = settings.defaultQuality == key,
                        onClick = { scope.launch { store.setDefaultQuality(key) } },
                        label = { Text(stringResource(res)) }
                    )
                }
            }
        }

        SectionCard(title = stringResource(R.string.section_downloads)) {
            Text(stringResource(R.string.download_folder), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("Movies/MyHelper · Pictures/MyHelper · Music/MyHelper", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.wifi_only), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Switch(
                    checked = settings.wifiOnly,
                    onCheckedChange = { scope.launch { store.setWifiOnly(it) } }
                )
            }

            Text(stringResource(R.string.simultaneous_downloads), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 3).forEach { count ->
                    FilterChip(
                        selected = settings.maxSimultaneous == count,
                        onClick = { scope.launch { store.setMaxSimultaneous(count) } },
                        label = { Text("$count") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.notifications), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Switch(
                    checked = settings.notificationsEnabled,
                    onCheckedChange = { scope.launch { store.setNotificationsEnabled(it) } }
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.video_engine_title), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(stringResource(R.string.video_engine_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            if (engineStatus != null) {
                Text(engineStatus!!, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(
                enabled = !updatingEngine,
                onClick = {
                    updatingEngine = true
                    engineStatus = null
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runCatching { YtDlpEngine.update(context) }
                        }
                        updatingEngine = false
                        engineStatus = if (res.isSuccess) {
                            "$engineUpdatedLabel (${res.getOrNull().orEmpty()})"
                        } else {
                            engineUpdateFailedLabel
                        }
                    }
                }
            ) {
                Text(stringResource(if (updatingEngine) R.string.engine_updating else R.string.engine_update_btn))
            }
        }

        SectionCard(title = stringResource(R.string.section_data)) {
            TextButton(onClick = { showClearConfirm = true }) {
                Text(stringResource(R.string.clear_web_data), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        }

        SectionCard(title = stringResource(R.string.section_about)) {
            Text(stringResource(R.string.app_name), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            Text("v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
            Text(stringResource(R.string.local_only_note), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Text(stringResource(R.string.vpn_attribution_note), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)

            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.github_updates_title), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(stringResource(R.string.github_updates_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Text(stringResource(R.string.update_keystore_note), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)

            if (updateStatus != null) {
                Text(updateStatus!!, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            if (downloadingApk) {
                LinearProgressIndicator(
                    progress = { (apkProgress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("${stringResource(R.string.status_downloading)} $apkProgress%", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !checkingUpdate && !downloadingApk,
                    onClick = {
                        val repo = BuildConfig.GITHUB_REPO.trim()
                        if (repo.isBlank()) {
                            updateStatus = repoMissingLabel
                            return@Button
                        }
                        checkingUpdate = true
                        updateStatus = checkingLabel
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val client = OkHttpClient()
                                    val req = Request.Builder()
                                        .url("https://api.github.com/repos/$repo/releases/latest")
                                        .header("Accept", "application/vnd.github+json")
                                        .build()
                                    client.newCall(req).execute().use { res ->
                                        if (!res.isSuccessful) error("HTTP ${res.code}")
                                        val body = res.body?.string().orEmpty()
                                        val json = JSONObject(body)
                                        val tag = json.optString("tag_name", "").removePrefix("v")
                                        val assets = json.optJSONArray("assets")
                                        var apkUrl = "https://github.com/$repo/releases/latest/download/MyHelper-latest.apk"
                                        if (assets != null) {
                                            for (i in 0 until assets.length()) {
                                                val asset = assets.getJSONObject(i)
                                                val name = asset.optString("name", "")
                                                val url = asset.optString("browser_download_url", "")
                                                if (name.endsWith(".apk") && url.startsWith("https://")) {
                                                    apkUrl = url
                                                    if (name == "MyHelper-latest.apk") break
                                                }
                                            }
                                        }
                                        tag to apkUrl
                                    }
                                }
                            }
                            checkingUpdate = false
                            result.onSuccess { (tag, url) ->
                                latestApkUrl = url
                                updateStatus = if (tag.isNotBlank() && tag != BuildConfig.VERSION_NAME) {
                                    "$updateAvailableLabel (v$tag)"
                                } else {
                                    "$upToDateLabel (v${BuildConfig.VERSION_NAME})"
                                }
                            }.onFailure {
                                updateStatus = checkFailedLabel
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.check_updates))
                }

                if (latestApkUrl.isNotBlank()) {
                    OutlinedButton(
                        enabled = !downloadingApk,
                        onClick = {
                            downloadingApk = true
                            apkProgress = 0
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val client = OkHttpClient.Builder()
                                            .connectTimeout(20, TimeUnit.SECONDS)
                                            .readTimeout(60, TimeUnit.SECONDS)
                                            .followRedirects(true)
                                            .build()
                                        val req = Request.Builder().url(latestApkUrl).build()
                                        val apkFile = File(context.cacheDir, "updates/MyHelper-update.apk").apply {
                                            parentFile?.mkdirs()
                                        }
                                        client.newCall(req).execute().use { resp ->
                                            if (!resp.isSuccessful) error("HTTP ${resp.code}")
                                            val body = resp.body ?: error("Empty APK")
                                            val contentType = body.contentType()?.toString().orEmpty()
                                            if (contentType.contains("text/html")) error("Sign in to GitHub in browser to download from a private repo.")
                                            val total = body.contentLength()
                                            var received = 0L
                                            body.byteStream().use { input ->
                                                FileOutputStream(apkFile).use { out ->
                                                    val buf = ByteArray(16 * 1024)
                                                    while (true) {
                                                        val read = input.read(buf)
                                                        if (read == -1) break
                                                        out.write(buf, 0, read)
                                                        received += read
                                                        if (total > 0L) {
                                                            apkProgress = ((received * 100L) / total).toInt().coerceIn(0, 100)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        apkFile
                                    }
                                }
                                downloadingApk = false
                                res.onSuccess { file ->
                                    installDownloadedApk(file)
                                }.onFailure {
                                    // Private repo fallback: open direct release link in browser
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(latestApkUrl))) }
                                    Toast.makeText(context, it.message ?: "Opening browser download…", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    ) {
                        Text(stringResource(R.string.install_update_btn), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.clear_web_data)) },
            text = { Text(stringResource(R.string.clear_web_data_confirm)) },
            confirmButton = {
                Button(onClick = {
                    CookieManager.getInstance().removeAllCookies(null)
                    CookieManager.getInstance().flush()
                    WebStorage.getInstance().deleteAllData()
                    showClearConfirm = false
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}
