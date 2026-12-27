package com.myhelper.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.myhelper.app.core.data.AppDatabase
import com.myhelper.app.core.data.SettingsDataStore
import com.myhelper.app.core.data.UserSettings
import com.myhelper.app.core.data.WebAppEntity
import com.myhelper.app.feature.downloads.DownloadForegroundService
import com.myhelper.app.feature.downloads.DownloadsScreen
import com.myhelper.app.feature.home.HomeScreen
import com.myhelper.app.feature.myapps.MyAppsScreen
import com.myhelper.app.feature.myapps.WebAppFullScreenView
import com.myhelper.app.feature.settings.SettingsScreen
import com.myhelper.app.ui.components.FloatingPillBottomBar
import com.myhelper.app.ui.components.HelperTab
import com.myhelper.app.ui.theme.MyHelperTheme
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : AppCompatActivity() {
    private val sharedUrlState = mutableStateOf<String?>(null)
    private val pinnedAppState = mutableStateOf<WebAppEntity?>(null)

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
            val scope = rememberCoroutineScope()

            var selectedTab by remember { mutableStateOf(HelperTab.Home) }
            var urlInput by remember { mutableStateOf(sharedUrlState.value.orEmpty()) }
            var inputError by remember { mutableStateOf<String?>(null) }
            var openAddAppInitially by remember { mutableStateOf(false) }
            var launchedWebApp by remember { mutableStateOf(pinnedAppState.value) }

            sharedUrlState.value?.let { incoming ->
                urlInput = incoming
                selectedTab = HelperTab.Home
                sharedUrlState.value = null
            }

            pinnedAppState.value?.let { pinned ->
                launchedWebApp = pinned
                pinnedAppState.value = null
            }

            MyHelperTheme(themeMode = settings.themeMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    if (launchedWebApp != null) {
                        WebAppFullScreenView(
                            app = launchedWebApp!!,
                            onExit = { launchedWebApp = null }
                        )
                    } else {
                        val featured = downloads.firstOrNull { it.status == "downloading" }
                            ?: downloads.firstOrNull { it.status == "paused" }
                        val totalSpeed = downloads.filter { it.status == "downloading" }.sumOf { it.speedBps }

                        when (selectedTab) {
                            HelperTab.Home -> HomeScreen(
                                urlInput = urlInput,
                                onUrlChange = {
                                    urlInput = it
                                    inputError = null
                                },
                                errorText = inputError,
                                featuredDownload = featured,
                                totalSpeedBps = totalSpeed,
                                onPrimaryAction = {
                                    val trimmed = urlInput.trim()
                                    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                                        DownloadForegroundService.enqueue(this@MainActivity, UUID.randomUUID().toString(), trimmed)
                                        urlInput = ""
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
                                onNavigate = { selectedTab = it },
                                onOpenAddApp = {
                                    openAddAppInitially = true
                                    selectedTab = HelperTab.MyApps
                                }
                            )

                            HelperTab.Downloads -> DownloadsScreen(
                                items = downloads,
                                onDelete = { id -> scope.launch { db.downloadDao().deleteById(id) } }
                            )

                            HelperTab.MyApps -> MyAppsScreen(
                                apps = webApps,
                                openAddDialogInitially = openAddAppInitially,
                                onAddOrUpdate = { entity -> scope.launch { db.webAppDao().insert(entity) } },
                                onDelete = { id -> scope.launch { db.webAppDao().deleteById(id) } },
                                onLaunch = { app -> launchedWebApp = app }
                            )

                            HelperTab.Settings -> SettingsScreen(
                                settings = settings,
                                store = settingsStore
                            )
                        }

                        FloatingPillBottomBar(
                            selectedTab = selectedTab,
                            onSelect = {
                                openAddAppInitially = false
                                selectedTab = it
                            },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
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
