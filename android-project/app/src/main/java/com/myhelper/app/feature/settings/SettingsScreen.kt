package com.myhelper.app.feature.settings

import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.appcompat.app.AppCompatDelegate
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import com.myhelper.app.R
import com.myhelper.app.core.data.SettingsDataStore
import com.myhelper.app.core.data.UserSettings
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: UserSettings,
    store: SettingsDataStore
) {
    val scope = rememberCoroutineScope()
    var showClearConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.nav_settings),
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )

        SectionCard(title = stringResource(R.string.section_general)) {
            Text(stringResource(R.string.language), fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
            Text(stringResource(R.string.theme), fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
        }

        SectionCard(title = stringResource(R.string.section_downloads)) {
            Text(stringResource(R.string.download_folder), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(settings.downloadFolder, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.wifi_only), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Switch(
                    checked = settings.wifiOnly,
                    onCheckedChange = { scope.launch { store.setWifiOnly(it) } }
                )
            }

            Text(stringResource(R.string.simultaneous_downloads), fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
                Text(stringResource(R.string.notifications), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Switch(
                    checked = settings.notificationsEnabled,
                    onCheckedChange = { scope.launch { store.setNotificationsEnabled(it) } }
                )
            }
        }

        SectionCard(title = stringResource(R.string.section_data)) {
            TextButton(onClick = { showClearConfirm = true }) {
                Text(stringResource(R.string.clear_web_data), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        }

        SectionCard(title = stringResource(R.string.section_about)) {
            Text(stringResource(R.string.app_name), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            Text(stringResource(R.string.version_label), color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
            Text(stringResource(R.string.local_only_note), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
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
