package com.myhelper.app.feature.window

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.R
import com.myhelper.app.core.data.AppDatabase
import com.myhelper.app.core.data.FirestoreCloudSync
import com.myhelper.app.core.data.SettingsDataStore
import com.myhelper.app.core.data.UserSettings
import com.myhelper.app.core.data.WebAppEntity
import com.myhelper.app.feature.myapps.MyAppsSection
import com.myhelper.app.feature.myapps.WebAppFullScreenView
import com.myhelper.app.feature.notebook.NotebookScreen
import com.myhelper.app.feature.tools.CalculatorFullScreen
import com.myhelper.app.feature.tools.DictionaryToolContent
import com.myhelper.app.ui.theme.MyHelperTheme
import kotlinx.coroutines.launch

/**
 * Independent multi-window Activity launched with FLAG_ACTIVITY_NEW_DOCUMENT so tools
 * (Calculator, Notes, Dictionary, My Apps) appear as separate cards in Android Recents
 * and work cleanly in Split-Screen or Freeform floating windows alongside other apps.
 */
class MultiWindowToolActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val toolKey = intent?.getStringExtra(EXTRA_TOOL).orEmpty().ifBlank { TOOL_CALCULATOR }
        val db = AppDatabase.getInstance(this)
        val settingsStore = SettingsDataStore(this)

        val taskLabel = when (toolKey) {
            TOOL_NOTES -> getString(R.string.nav_notebook)
            TOOL_DICTIONARY -> getString(R.string.tool_dictionary)
            TOOL_MY_APPS -> getString(R.string.nav_my_apps)
            else -> getString(R.string.tool_calculator)
        }
        runCatching {
            setTaskDescription(ActivityManager.TaskDescription("My Helper · $taskLabel"))
        }

        setContent {
            val settings by settingsStore.settingsFlow.collectAsState(initial = UserSettings())
            val notes by db.notebookNoteDao().observeAll().collectAsState(initial = emptyList())
            val webApps by db.webAppDao().observeAll().collectAsState(initial = emptyList())
            val scope = rememberCoroutineScope()
            var launchedWebApp by remember { mutableStateOf<WebAppEntity?>(null) }

            MyHelperTheme(themeMode = settings.themeMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    val activeApp = launchedWebApp
                    if (activeApp != null) {
                        WebAppFullScreenView(
                            app = activeApp,
                            onExit = { launchedWebApp = null }
                        )
                    } else {
                        when (toolKey) {
                            TOOL_NOTES -> NotebookScreen(
                                notes = notes,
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
                                onOpenMenu = { finish() }
                            )

                            TOOL_DICTIONARY -> Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 16.dp)
                                    .padding(top = 12.dp)
                            ) {
                                DictionaryToolContent(onBack = { finish() })
                            }

                            TOOL_MY_APPS -> Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 16.dp)
                                    .padding(top = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                            .clickable { finish() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = stringResource(R.string.back_label),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = stringResource(R.string.nav_my_apps),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = 32.dp)
                                ) {
                                    MyAppsSection(
                                        apps = webApps,
                                        onAddOrUpdate = { entity ->
                                            scope.launch {
                                                db.webAppDao().insert(entity)
                                                if (settings.userUid.isNotBlank() && settings.userRefreshToken.isNotBlank()) {
                                                    FirestoreCloudSync.pushWebApp(settings.userUid, settings.userRefreshToken, entity)
                                                }
                                            }
                                        },
                                        onDelete = { id ->
                                            scope.launch {
                                                db.webAppDao().deleteById(id)
                                                if (settings.userUid.isNotBlank() && settings.userRefreshToken.isNotBlank()) {
                                                    FirestoreCloudSync.deleteWebApp(settings.userUid, settings.userRefreshToken, id)
                                                }
                                            }
                                        },
                                        onLaunch = { app -> launchedWebApp = app }
                                    )
                                }
                            }

                            else -> CalculatorFullScreen(onClose = { finish() })
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_TOOL = "extra_tool"
        const val TOOL_CALCULATOR = "calculator"
        const val TOOL_NOTES = "notes"
        const val TOOL_DICTIONARY = "dictionary"
        const val TOOL_MY_APPS = "myapps"

        fun open(context: Context, toolKey: String) {
            runCatching {
                val intent = Intent(context, MultiWindowToolActivity::class.java).apply {
                    putExtra(EXTRA_TOOL, toolKey)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                }
                context.startActivity(intent)
            }
        }
    }
}
