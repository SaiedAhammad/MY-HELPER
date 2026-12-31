package com.myhelper.app.feature.settings

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.core.os.LocaleListCompat
import coil.compose.AsyncImage
import com.myhelper.app.BuildConfig
import com.myhelper.app.R
import com.myhelper.app.core.data.AppDatabase
import com.myhelper.app.core.data.FirestoreCloudSync
import com.myhelper.app.core.data.SettingsDataStore
import com.myhelper.app.core.data.UserSettings
import com.myhelper.app.feature.auth.GoogleAuthManager
import com.myhelper.app.feature.downloads.YtDlpEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var syncingCloud by remember { mutableStateOf(false) }
    var cloudSyncMessage by remember { mutableStateOf<String?>(null) }

    var repoDraft by remember(settings.githubRepo) { mutableStateOf(AppUpdateChecker.resolveRepo(settings.githubRepo)) }
    var releaseInfo by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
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
    val checkFailedLabel = stringResource(R.string.update_check_failed)

    LaunchedEffect(settings.githubRepo) {
        repoDraft = AppUpdateChecker.resolveRepo(settings.githubRepo)
    }

    val effectiveApkUrl = releaseInfo?.apkUrl
        ?: "https://github.com/${AppUpdateChecker.resolveRepo(repoDraft)}/releases/latest/download/MyHelper-latest.apk"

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
                Spacer(Modifier.height(4.dp))
                val isBn = stringResource(R.string.nav_home) == "হোম"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = cloudSyncMessage ?: if (isBn) "নোট, মাই অ্যাপস ও হিস্ট্রি ক্লাউডে সিঙ্ক হয়" else "Notes, My Apps & history sync to cloud",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        enabled = !syncingCloud && settings.userRefreshToken.isNotBlank(),
                        onClick = {
                            syncingCloud = true
                            cloudSyncMessage = if (isBn) "সিঙ্ক হচ্ছে..." else "Syncing..."
                            scope.launch {
                                val db = AppDatabase.getInstance(context)
                                val res = FirestoreCloudSync.syncAll(db, settings.userUid, settings.userRefreshToken)
                                syncingCloud = false
                                res.onSuccess { s ->
                                    cloudSyncMessage = if (isBn) {
                                        "সিঙ্ক সম্পন্ন (নোট: +${s.pulledNotes}, অ্যাপ: +${s.pulledWebApps}, আপলোড: ${s.pushedCount})"
                                    } else {
                                        "Synced (+${s.pulledNotes} notes, +${s.pulledWebApps} apps, ↑${s.pushedCount})"
                                    }
                                }.onFailure { err ->
                                    cloudSyncMessage = err.message ?: if (isBn) "সিঙ্ক ব্যর্থ হয়েছে" else "Sync failed"
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "সিঙ্ক" else "Sync", fontSize = 11.sp)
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
            Text("v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.local_only_note), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Text(stringResource(R.string.vpn_attribution_note), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)

            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.github_updates_title), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(stringResource(R.string.github_updates_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Text(stringResource(R.string.update_keystore_note), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)

            OutlinedTextField(
                value = repoDraft,
                onValueChange = { repoDraft = it },
                label = { Text(stringResource(R.string.github_repo_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (updateStatus != null) {
                Text(updateStatus!!, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            releaseInfo?.let { info ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.update_current_vs_new, BuildConfig.VERSION_NAME, info.versionName),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.update_release_notes),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = info.releaseNotes.ifBlank { stringResource(R.string.update_no_notes) },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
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
                        val normalized = AppUpdateChecker.resolveRepo(repoDraft)
                        repoDraft = normalized
                        checkingUpdate = true
                        updateStatus = checkingLabel
                        scope.launch {
                            store.setGithubRepo(normalized)
                            val result = AppUpdateChecker.check(normalized)
                            checkingUpdate = false
                            result.onSuccess { info ->
                                releaseInfo = info
                                updateStatus = if (info.isUpdateAvailable) {
                                    "$updateAvailableLabel (v${info.versionName})"
                                } else {
                                    "$upToDateLabel (v${info.versionName})"
                                }
                            }.onFailure { err ->
                                updateStatus = err.message ?: checkFailedLabel
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.check_updates))
                }

                OutlinedButton(
                    enabled = !downloadingApk,
                    onClick = {
                        downloadingApk = true
                        apkProgress = 0
                        scope.launch {
                            val res = AppUpdateChecker.downloadApk(context, effectiveApkUrl) { pct ->
                                apkProgress = pct
                            }
                            downloadingApk = false
                            res.onSuccess { file ->
                                AppUpdateChecker.installDownloadedApk(context, file)
                            }.onFailure {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(effectiveApkUrl)))
                                }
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
