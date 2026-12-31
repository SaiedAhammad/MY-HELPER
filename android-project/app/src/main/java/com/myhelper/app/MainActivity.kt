package com.myhelper.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import coil.compose.AsyncImage
import com.myhelper.app.core.data.AppDatabase
import com.myhelper.app.core.data.FirestoreCloudSync
import com.myhelper.app.core.data.SettingsDataStore
import com.myhelper.app.core.data.UserSettings
import com.myhelper.app.core.data.WebAppEntity
import com.myhelper.app.core.util.FormatUtils
import com.myhelper.app.feature.aihub.AiHubScreen
import com.myhelper.app.feature.downloads.DownloadForegroundService
import com.myhelper.app.feature.downloads.DownloadsScreen
import com.myhelper.app.feature.downloads.VideoMetadata
import com.myhelper.app.feature.downloads.YtDlpEngine
import com.myhelper.app.feature.home.HomeScreen
import com.myhelper.app.feature.keyboard.KeyboardSettingsScreen
import com.myhelper.app.feature.myapps.WebAppFullScreenView
import com.myhelper.app.feature.notebook.NotebookScreen
import com.myhelper.app.feature.settings.AppUpdateChecker
import com.myhelper.app.feature.settings.ReleaseUpdateInfo
import com.myhelper.app.feature.settings.SettingsScreen
import com.myhelper.app.feature.tools.AppLockMonitorService
import com.myhelper.app.feature.tools.AppLockPrefs
import com.myhelper.app.feature.tools.CalculatorFullScreen
import com.myhelper.app.feature.tools.DictionaryToolContent
import com.myhelper.app.feature.vpn.VpnScreen
import com.myhelper.app.ui.components.FloatingPillBottomBar
import com.myhelper.app.ui.components.HelperTab
import com.myhelper.app.ui.theme.AccentCyan
import com.myhelper.app.ui.theme.BrandNavy
import com.myhelper.app.ui.theme.BrandPurple
import com.myhelper.app.ui.theme.BrandTeal
import com.myhelper.app.ui.theme.MyHelperTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainActivity : AppCompatActivity() {
    private val sharedUrlState = mutableStateOf<String?>(null)
    private val pinnedAppState = mutableStateOf<WebAppEntity?>(null)
    private val openUpdateSignal = mutableStateOf(false)
    private val openTabSignal = mutableStateOf<String?>(null)
    private val openKeyboardSettingsSignal = mutableStateOf(false)

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val db = AppDatabase.getInstance(this)
        val settingsStore = SettingsDataStore(this)

        setContent {
            val settings by settingsStore.settingsFlow.collectAsState(initial = UserSettings())
            val downloads by db.downloadDao().observeAll().collectAsState(initial = emptyList())
            val webApps by db.webAppDao().observeAll().collectAsState(initial = emptyList())
            val customAis by db.customAiDao().observeAll().collectAsState(initial = emptyList())
            val notebookNotes by db.notebookNoteDao().observeAll().collectAsState(initial = emptyList())
            val scope = rememberCoroutineScope()
            val drawerState = rememberDrawerState(DrawerValue.Closed)

            var showAnimatedSplash by rememberSaveable { mutableStateOf(savedInstanceState == null) }
            var currentRoute by rememberSaveable { mutableStateOf(HelperTab.Home.name) }
            var urlInput by rememberSaveable { mutableStateOf(sharedUrlState.value.orEmpty()) }
            var selectedQuality by rememberSaveable { mutableStateOf(settings.defaultQuality) }
            var inputError by remember { mutableStateOf<String?>(null) }
            var launchedWebApp by remember { mutableStateOf(pinnedAppState.value) }
            var showCalculator by rememberSaveable { mutableStateOf(false) }
            var showKeyboardSettings by rememberSaveable { mutableStateOf(false) }
            var showDictionary by rememberSaveable { mutableStateOf(false) }

            var probingInfo by remember { mutableStateOf(false) }
            var videoInfo by remember { mutableStateOf<VideoMetadata?>(null) }
            var probeError by remember { mutableStateOf<String?>(null) }

            var updateDialogInfo by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
            var downloadingUpdateApk by remember { mutableStateOf(false) }
            var updateApkProgress by remember { mutableIntStateOf(0) }

            fun triggerUpdateCheck(manualFeedback: Boolean) {
                scope.launch {
                    if (manualFeedback) {
                        Toast.makeText(this@MainActivity, R.string.update_checking, Toast.LENGTH_SHORT).show()
                    }
                    val res = AppUpdateChecker.check(settings.githubRepo, settings.githubToken)
                    res.onSuccess { info ->
                        if (info.isUpdateAvailable) {
                            updateDialogInfo = info
                            AppUpdateChecker.clearUpdateNotification(this@MainActivity)
                        } else if (info.isPrivateRepoError && manualFeedback) {
                            updateDialogInfo = info
                        } else if (manualFeedback) {
                            Toast.makeText(
                                this@MainActivity,
                                "${getString(R.string.update_up_to_date)} (v${BuildConfig.VERSION_NAME})",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }.onFailure { err ->
                        if (manualFeedback) {
                            Toast.makeText(
                                this@MainActivity,
                                err.message ?: getString(R.string.update_check_failed),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }

            // Ensure App Lock background guard stays synced and active on launch if configured
            LaunchedEffect(settings.appLockEnabled, settings.appLockPinHash, settings.appLockUseBiometric, settings.lockedAppPackages) {
                AppLockPrefs.syncState(
                    context = this@MainActivity,
                    enabled = settings.appLockEnabled,
                    pinHash = settings.appLockPinHash,
                    useBiometric = settings.appLockUseBiometric,
                    lockedPackages = settings.lockedAppPackages
                )
                if (settings.appLockEnabled &&
                    settings.lockedAppPackages.isNotEmpty() &&
                    AppLockPrefs.hasUsageStatsPermission(this@MainActivity) &&
                    AppLockPrefs.hasOverlayPermission(this@MainActivity)
                ) {
                    AppLockMonitorService.start(this@MainActivity)
                }
            }

            // Auto-sync Notes, My Apps, Downloads history & Custom AI with Cloud Firestore on launch/sign-in
            LaunchedEffect(settings.userUid, settings.userRefreshToken) {
                if (settings.userUid.isNotBlank() && settings.userRefreshToken.isNotBlank()) {
                    withContext(Dispatchers.IO) {
                        FirestoreCloudSync.syncAll(db, settings.userUid, settings.userRefreshToken)
                    }
                }
            }

            var lastAutoUpdateCheckMs by remember { mutableLongStateOf(0L) }
            val lifecycleOwner = LocalLifecycleOwner.current

            // Startup auto-check immediately when opening the app (popup only, no status bar notification)
            LaunchedEffect(settings.githubRepo, settings.githubToken) {
                delay(300L)
                lastAutoUpdateCheckMs = System.currentTimeMillis()
                val res = AppUpdateChecker.check(settings.githubRepo, settings.githubToken)
                res.onSuccess { info ->
                    if (info.isUpdateAvailable) {
                        updateDialogInfo = info
                        AppUpdateChecker.clearUpdateNotification(this@MainActivity)
                    }
                }
            }

            // Also re-check when returning to the app (throttled to every 60s)
            DisposableEffect(lifecycleOwner, settings.githubRepo, settings.githubToken) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        val now = System.currentTimeMillis()
                        if (now - lastAutoUpdateCheckMs > 60_000L) {
                            lastAutoUpdateCheckMs = now
                            scope.launch {
                                val res = AppUpdateChecker.check(settings.githubRepo, settings.githubToken)
                                res.onSuccess { info ->
                                    if (info.isUpdateAvailable) {
                                        updateDialogInfo = info
                                        AppUpdateChecker.clearUpdateNotification(this@MainActivity)
                                    }
                                }
                            }
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(openUpdateSignal.value) {
                if (openUpdateSignal.value) {
                    openUpdateSignal.value = false
                    triggerUpdateCheck(manualFeedback = true)
                }
            }

            LaunchedEffect(settings.defaultQuality) {
                if (videoInfo == null) {
                    selectedQuality = settings.defaultQuality
                }
            }

            // Auto-probe real title, source platform, thumbnail & supported resolutions when a video link is pasted!
            LaunchedEffect(urlInput) {
                val trimmed = urlInput.trim()
                if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                    videoInfo = null
                    probeError = null
                    probingInfo = false
                    return@LaunchedEffect
                }
                if (!FormatUtils.isUnsupportedVideoPageUrl(trimmed)) {
                    videoInfo = null
                    probeError = null
                    probingInfo = false
                    return@LaunchedEffect
                }
                if (videoInfo?.url == trimmed) return@LaunchedEffect

                delay(650L)
                probingInfo = true
                probeError = null
                videoInfo = null
                val res = withContext(Dispatchers.IO) {
                    runCatching { YtDlpEngine.fetchVideoInfo(this@MainActivity, trimmed) }
                }
                probingInfo = false
                res.onSuccess { info ->
                    videoInfo = info
                    val firstVideo = info.qualities.firstOrNull { it.key != "audio" && it.key != "thumbnail" }
                    if (info.qualities.none { it.key == selectedQuality } && firstVideo != null) {
                        selectedQuality = firstVideo.key
                    }
                }.onFailure {
                    probeError = getString(R.string.probe_fallback_hint)
                }
            }

            LaunchedEffect(showAnimatedSplash) {
                if (showAnimatedSplash) {
                    delay(850L)
                    showAnimatedSplash = false
                }
            }

            openTabSignal.value?.let { targetTab ->
                currentRoute = targetTab
                openTabSignal.value = null
            }

            if (openKeyboardSettingsSignal.value) {
                showKeyboardSettings = true
                showDictionary = false
                showCalculator = false
                openKeyboardSettingsSignal.value = false
            }

            sharedUrlState.value?.let { incoming ->
                urlInput = incoming
                currentRoute = HelperTab.Downloads.name
                sharedUrlState.value = null
            }

            pinnedAppState.value?.let { pinned ->
                launchedWebApp = pinned
                pinnedAppState.value = null
            }

            // Hierarchical Back handling for drawer & bottom tabs (overlay BackHandlers live inside each overlay so they always win priority over HomeScreen)
            BackHandler(enabled = drawerState.isOpen) {
                scope.launch { drawerState.close() }
            }
            BackHandler(
                enabled = !drawerState.isOpen && launchedWebApp == null && !showDictionary && !showKeyboardSettings && !showCalculator && currentRoute != HelperTab.Home.name
            ) {
                currentRoute = HelperTab.Home.name
            }

            val tabStateHolder = rememberSaveableStateHolder()

            MyHelperTheme(themeMode = settings.themeMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    ModalNavigationDrawer(
                            drawerState = drawerState,
                            gesturesEnabled = launchedWebApp == null && !showDictionary && !showKeyboardSettings && !showCalculator,
                            drawerContent = {
                                ModalDrawerSheet(
                                    modifier = Modifier.width(290.dp),
                                    drawerContainerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    Column(modifier = Modifier.padding(20.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Image(
                                                painter = painterResource(R.drawable.app_icon_m),
                                                contentDescription = stringResource(R.string.app_name),
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    text = stringResource(R.string.app_name),
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                                Text(
                                                    text = "v${BuildConfig.VERSION_NAME}",
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }

                                        if (settings.userEmail.isNotBlank()) {
                                            Spacer(Modifier.height(14.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (settings.userPhotoUrl.isNotBlank()) {
                                                    AsyncImage(
                                                        model = settings.userPhotoUrl,
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.size(32.dp).clip(CircleShape)
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                }
                                                Column {
                                                    Text(settings.userName.ifBlank { settings.userEmail }, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                    Text(settings.userEmail, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        } else {
                                            Spacer(Modifier.height(10.dp))
                                            Text(
                                                text = stringResource(R.string.sign_in_google),
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.clickable {
                                                    currentRoute = "Settings"
                                                    scope.launch { drawerState.close() }
                                                }
                                            )
                                        }

                                        Spacer(Modifier.height(16.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                        Spacer(Modifier.height(12.dp))

                                        val drawerItems = listOf(
                                            Triple(HelperTab.Home.name, R.string.nav_home, Icons.Rounded.Home),
                                            Triple(HelperTab.Downloads.name, R.string.nav_downloads, Icons.Rounded.Download),
                                            Triple(HelperTab.AiHub.name, R.string.nav_ai_hub, Icons.Rounded.AutoAwesome),
                                            Triple(HelperTab.Notebook.name, R.string.nav_notebook, Icons.Rounded.StickyNote2),
                                            Triple(HelperTab.Vpn.name, R.string.nav_vpn, Icons.Rounded.Shield),
                                            Triple("Settings", R.string.nav_settings, Icons.Rounded.Settings)
                                        )
                                        drawerItems.forEach { (route, labelRes, icon) ->
                                            NavigationDrawerItem(
                                                label = { Text(stringResource(labelRes), fontWeight = FontWeight.SemiBold) },
                                                icon = { Icon(icon, contentDescription = null) },
                                                selected = currentRoute == route,
                                                onClick = {
                                                    currentRoute = route
                                                    scope.launch { drawerState.close() }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            ) {
                                val featured = downloads.firstOrNull { it.status == "downloading" }
                                    ?: downloads.firstOrNull { it.status == "paused" }
                                val totalSpeed = downloads
                                    .filter { it.status == "downloading" }
                                    .sumOf { it.speedBps }
                                val activeDlCount = downloads.count { it.status == "downloading" || it.status == "queued" }

                                AnimatedContent(
                                    targetState = currentRoute,
                                    transitionSpec = {
                                        (fadeIn(tween(210, easing = FastOutSlowInEasing)) +
                                            slideInVertically(tween(210, easing = FastOutSlowInEasing)) { it / 28 })
                                            .togetherWith(fadeOut(tween(150)))
                                    },
                                    label = "screenTransition"
                                ) { route ->
                                    tabStateHolder.SaveableStateProvider(route) {
                                    when (route) {
                                        HelperTab.Home.name -> HomeScreen(
                                            webApps = webApps,
                                            activeDownloadsCount = activeDlCount,
                                            onAddOrUpdateApp = { entity ->
                                                scope.launch {
                                                    db.webAppDao().insert(entity)
                                                    if (settings.userUid.isNotBlank() && settings.userRefreshToken.isNotBlank()) {
                                                        FirestoreCloudSync.pushWebApp(settings.userUid, settings.userRefreshToken, entity)
                                                    }
                                                }
                                            },
                                            onDeleteApp = { id ->
                                                scope.launch {
                                                    db.webAppDao().deleteById(id)
                                                    if (settings.userUid.isNotBlank() && settings.userRefreshToken.isNotBlank()) {
                                                        FirestoreCloudSync.deleteWebApp(settings.userUid, settings.userRefreshToken, id)
                                                    }
                                                }
                                            },
                                            onLaunchWebApp = { app -> launchedWebApp = app },
                                            onOpenCalculator = { showCalculator = true },
                                            onOpenKeyboard = { showKeyboardSettings = true },
                                            onOpenDictionary = { showDictionary = true },
                                            onCheckUpdates = { triggerUpdateCheck(manualFeedback = true) },
                                            onOpenSettings = { currentRoute = "Settings" },
                                            onOpenMenu = { scope.launch { drawerState.open() } }
                                        )

                                        HelperTab.Downloads.name -> DownloadsScreen(
                                            items = downloads,
                                            urlInput = urlInput,
                                            onUrlChange = {
                                                urlInput = it
                                                inputError = null
                                            },
                                            selectedQuality = selectedQuality,
                                            onQualityChange = { selectedQuality = it },
                                            probingInfo = probingInfo,
                                            videoInfo = videoInfo,
                                            probeError = probeError,
                                            errorText = inputError,
                                            featuredDownload = featured,
                                            totalSpeedBps = totalSpeed,
                                            onPrimaryAction = {
                                                val trimmed = urlInput.trim()
                                                if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                                                    DownloadForegroundService.enqueue(
                                                        context = this@MainActivity,
                                                        id = UUID.randomUUID().toString(),
                                                        url = trimmed,
                                                        quality = selectedQuality,
                                                        customTitle = videoInfo?.title,
                                                        sourcePlatform = videoInfo?.sourcePlatform
                                                    )
                                                    urlInput = ""
                                                    videoInfo = null
                                                } else if (featured != null) {
                                                    val action = if (featured.status == "downloading") {
                                                        DownloadForegroundService.ACTION_PAUSE
                                                    } else {
                                                        DownloadForegroundService.ACTION_RESUME
                                                    }
                                                    DownloadForegroundService.sendAction(this@MainActivity, action, featured.id)
                                                } else {
                                                    inputError = getString(R.string.invalid_url)
                                                }
                                            },
                                            onDownloadThumbnail = {
                                                val trimmed = urlInput.trim()
                                                if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                                                    DownloadForegroundService.enqueue(
                                                        context = this@MainActivity,
                                                        id = UUID.randomUUID().toString(),
                                                        url = trimmed,
                                                        quality = "thumbnail",
                                                        customTitle = videoInfo?.title,
                                                        sourcePlatform = videoInfo?.sourcePlatform
                                                    )
                                                }
                                            },
                                            onDelete = { id ->
                                                scope.launch {
                                                    db.downloadDao().deleteById(id)
                                                    if (settings.userUid.isNotBlank() && settings.userRefreshToken.isNotBlank()) {
                                                        FirestoreCloudSync.deleteDownload(settings.userUid, settings.userRefreshToken, id)
                                                    }
                                                }
                                            },
                                            onOpenMenu = { scope.launch { drawerState.open() } }
                                        )

                                        HelperTab.AiHub.name -> AiHubScreen(
                                            customAis = customAis,
                                            chromeTabAiIds = settings.chromeTabAiIds,
                                            onToggleChromeMode = { aiId, useChrome ->
                                                scope.launch { settingsStore.toggleAiChromeMode(aiId, useChrome) }
                                            },
                                            onAddCustomAi = { entity ->
                                                scope.launch {
                                                    db.customAiDao().insert(entity)
                                                    if (settings.userUid.isNotBlank() && settings.userRefreshToken.isNotBlank()) {
                                                        FirestoreCloudSync.pushCustomAi(settings.userUid, settings.userRefreshToken, entity)
                                                    }
                                                }
                                            },
                                            onDeleteCustomAi = { id ->
                                                scope.launch {
                                                    db.customAiDao().deleteById(id)
                                                    if (settings.userUid.isNotBlank() && settings.userRefreshToken.isNotBlank()) {
                                                        FirestoreCloudSync.deleteCustomAi(settings.userUid, settings.userRefreshToken, id)
                                                    }
                                                }
                                            },
                                            onLaunchWebApp = { app -> launchedWebApp = app },
                                            onOpenMenu = { scope.launch { drawerState.open() } }
                                        )

                                        HelperTab.Notebook.name -> NotebookScreen(
                                            notes = notebookNotes,
                                            onUpsertNote = { entity ->
                                                scope.launch {
                                                    db.notebookNoteDao().upsert(entity)
                                                    if (settings.userUid.isNotBlank() && settings.userRefreshToken.isNotBlank()) {
                                                        FirestoreCloudSync.pushNote(settings.userUid, settings.userRefreshToken, entity)
                                                    }
                                                }
                                            },
                                            onDeleteNote = { id ->
                                                scope.launch {
                                                    db.notebookNoteDao().deleteById(id)
                                                    if (settings.userUid.isNotBlank() && settings.userRefreshToken.isNotBlank()) {
                                                        FirestoreCloudSync.deleteNote(settings.userUid, settings.userRefreshToken, id)
                                                    }
                                                }
                                            },
                                            onOpenMenu = { scope.launch { drawerState.open() } }
                                        )

                                        HelperTab.Vpn.name -> VpnScreen(
                                            onOpenMenu = { scope.launch { drawerState.open() } }
                                        )

                                        else -> SettingsScreen(
                                            settings = settings,
                                            store = settingsStore,
                                            onBack = { currentRoute = HelperTab.Home.name },
                                            onOpenMenu = { scope.launch { drawerState.open() } }
                                        )
                                    }
                                    }
                                }

                                if (currentRoute != "Settings") {
                                    FloatingPillBottomBar(
                                        activeRoute = currentRoute,
                                        onSelect = { currentRoute = it.name },
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                }
                            }
                        }

                    // Opaque full-screen overlays stacked ON TOP so Home, Hubs & tabs keep exact scroll positions underneath
                    if (showCalculator) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {}
                                )
                        ) {
                            BackHandler(enabled = !drawerState.isOpen && launchedWebApp == null && !showDictionary && !showKeyboardSettings) {
                                showCalculator = false
                            }
                            CalculatorFullScreen(onClose = { showCalculator = false })
                        }
                    }

                    if (showKeyboardSettings) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {}
                                )
                        ) {
                            BackHandler(enabled = !drawerState.isOpen && launchedWebApp == null && !showDictionary) {
                                showKeyboardSettings = false
                            }
                            KeyboardSettingsScreen(
                                onClose = { showKeyboardSettings = false },
                                onOpenDictionary = { showDictionary = true }
                            )
                        }
                    }

                    if (showDictionary) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {}
                                )
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp)
                                .padding(top = 12.dp)
                        ) {
                            BackHandler(enabled = !drawerState.isOpen && launchedWebApp == null) {
                                showDictionary = false
                            }
                            DictionaryToolContent(onBack = { showDictionary = false })
                        }
                    }

                    val activeWebApp = launchedWebApp
                    if (activeWebApp != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {}
                                )
                        ) {
                            BackHandler(enabled = !drawerState.isOpen) {
                                launchedWebApp = null
                            }
                            key(activeWebApp.id) {
                                WebAppFullScreenView(
                                    app = activeWebApp,
                                    onExit = { launchedWebApp = null }
                                )
                            }
                        }
                    }

                    updateDialogInfo?.let { info ->
                        AlertDialog(
                            onDismissRequest = { if (!downloadingUpdateApk) updateDialogInfo = null },
                            title = {
                                Column {
                                    Text(
                                        text = if (info.isPrivateRepoError) {
                                            "Private Repository"
                                        } else {
                                            stringResource(R.string.update_dialog_title)
                                        },
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (info.isPrivateRepoError) {
                                            "Current v${BuildConfig.VERSION_NAME} · ${info.repo}"
                                        } else {
                                            stringResource(
                                                R.string.update_current_vs_new,
                                                BuildConfig.VERSION_NAME,
                                                info.versionName
                                            )
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (info.isPrivateRepoError) {
                                        Text(
                                            text = if (settings.language == "bn") {
                                                "আপনার GitHub রিপোজিটরিটি Private হওয়ায় অটো-আপডেট চেক ব্লক হয়েছে। অটো-আপডেট পপ-আপ পেতে রিপোটি Public করুন, অথবা নিচের বাটন দিয়ে GitHub Releases খুলুন।"
                                            } else {
                                                "Your GitHub repository is Private, so automatic update checks cannot read releases without a token. Make it Public or open Releases directly below."
                                            },
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    } else {
                                        Text(
                                            text = stringResource(R.string.update_release_notes),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 220.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                                .padding(12.dp)
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            Text(
                                                text = info.releaseNotes.ifBlank { stringResource(R.string.update_no_notes) },
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (downloadingUpdateApk) {
                                            LinearProgressIndicator(
                                                progress = { (updateApkProgress / 100f).coerceIn(0f, 1f) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Text(
                                                text = "${stringResource(R.string.status_downloading)} $updateApkProgress%",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    enabled = !downloadingUpdateApk,
                                    onClick = {
                                        if (info.isPrivateRepoError) {
                                            updateDialogInfo = null
                                            runCatching {
                                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.releaseHtmlUrl)))
                                            }
                                            return@Button
                                        }
                                        downloadingUpdateApk = true
                                        updateApkProgress = 0
                                        scope.launch {
                                            val res = AppUpdateChecker.downloadApk(this@MainActivity, info.apkUrl) { pct ->
                                                updateApkProgress = pct
                                            }
                                            downloadingUpdateApk = false
                                            res.onSuccess { file ->
                                                updateDialogInfo = null
                                                AppUpdateChecker.installDownloadedApk(this@MainActivity, file)
                                            }.onFailure {
                                                runCatching {
                                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl)))
                                                }
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    it.message ?: "Opening browser download…",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    }
                                ) {
                                    Text(
                                        if (info.isPrivateRepoError) "Open Releases"
                                        else stringResource(R.string.install_update_btn)
                                    )
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    enabled = !downloadingUpdateApk,
                                    onClick = { updateDialogInfo = null }
                                ) {
                                    Text(stringResource(R.string.update_later))
                                }
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = showAnimatedSplash,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(380, easing = FastOutSlowInEasing))
                    ) {
                        AnimatedSplashOverlay()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(AppUpdateChecker.EXTRA_SHOW_UPDATE_DIALOG, false)) {
            openUpdateSignal.value = true
        }
        if (intent.getBooleanExtra("extra_open_keyboard_settings", false)) {
            openKeyboardSettingsSignal.value = true
        }
        val targetTab = intent.getStringExtra("extra_open_tab")
        if (!targetTab.isNullOrBlank()) {
            openTabSignal.value = targetTab
        }
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!shared.isNullOrBlank()) {
                val urlMatch = Regex("https?://\\S+").find(shared)?.value ?: shared.trim()
                sharedUrlState.value = urlMatch
            }
        }
        val pinnedUrl = intent.getStringExtra("open_web_app_url")
        val pinnedName = intent.getStringExtra("open_web_app_name")
        if (!pinnedUrl.isNullOrBlank() && !pinnedName.isNullOrBlank()) {
            pinnedAppState.value = WebAppEntity(
                id = "pinned_${pinnedUrl.hashCode()}",
                name = pinnedName,
                url = pinnedUrl,
                colorHex = 0xFF1B8A8FL,
                createdAt = 0L,
                updatedAt = 0L
            )
        }
    }
}

@Composable
private fun AnimatedSplashOverlay() {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }

    val scale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.80f,
        animationSpec = tween(620, easing = FastOutSlowInEasing),
        label = "splashScale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(480),
        label = "splashAlpha"
    )
    val pulse = rememberInfiniteTransition(label = "splashPulse")
    val glowAlpha by pulse.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(BrandTeal, BrandNavy, BrandPurple)))
            .clickable(enabled = false) { },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .alpha(contentAlpha)
                .scale(scale)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .alpha(glowAlpha)
                        .clip(CircleShape)
                        .background(AccentCyan.copy(alpha = 0.28f))
                )
                Image(
                    painter = painterResource(R.drawable.app_icon_m),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(124.dp)
                        .shadow(24.dp, RoundedCornerShape(34.dp))
                        .clip(RoundedCornerShape(34.dp))
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.app_name),
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
