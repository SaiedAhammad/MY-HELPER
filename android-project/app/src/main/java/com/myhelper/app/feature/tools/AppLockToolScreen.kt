package com.myhelper.app.feature.tools

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.myhelper.app.R
import com.myhelper.app.core.data.SettingsDataStore
import com.myhelper.app.core.data.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class LaunchableAppItem(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?
)

@Composable
fun AppLockToolContent() {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val scope = rememberCoroutineScope()
    val store = remember { SettingsDataStore(context) }
    val settings by store.settingsFlow.collectAsState(initial = UserSettings())
    val guardRunning by AppLockPrefs.serviceRunning.collectAsState()

    var hasUsagePerm by remember { mutableStateOf(AppLockPrefs.hasUsageStatsPermission(context)) }
    var hasOverlayPerm by remember { mutableStateOf(AppLockPrefs.hasOverlayPermission(context)) }

    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var testPin by remember { mutableStateOf("") }
    var appSearch by remember { mutableStateOf("") }
    var installedApps by remember { mutableStateOf<List<LaunchableAppItem>>(emptyList()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasUsagePerm = AppLockPrefs.hasUsageStatsPermission(context)
                hasOverlayPerm = AppLockPrefs.hasOverlayPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(settings.appLockEnabled, settings.appLockPinHash, settings.appLockUseBiometric, settings.lockedAppPackages) {
        AppLockPrefs.syncState(
            context = context,
            enabled = settings.appLockEnabled,
            pinHash = settings.appLockPinHash,
            useBiometric = settings.appLockUseBiometric,
            lockedPackages = settings.lockedAppPackages
        )
        if (settings.appLockEnabled && settings.lockedAppPackages.isNotEmpty() && hasUsagePerm && hasOverlayPerm) {
            AppLockMonitorService.start(context)
        }
    }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
            resolved
                .map { it.activityInfo.packageName }
                .distinct()
                .filter { it != context.packageName }
                .mapNotNull { pkg ->
                    runCatching {
                        val ai = pm.getApplicationInfo(pkg, 0)
                        val label = pm.getApplicationLabel(ai).toString()
                        val bmp = runCatching { pm.getApplicationIcon(ai).toBitmap(64, 64).asImageBitmap() }.getOrNull()
                        LaunchableAppItem(pkg, label, bmp)
                    }.getOrNull()
                }
                .sortedBy { it.label.lowercase() }
        }
    }

    val biometricAvailable = remember {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Permission checklist card (required by Android to detect & lock other apps)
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
                text = if (isBn) "অন্য অ্যাপ লক করার অনুমতি" else "Required Android Permissions",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
            PermissionRow(
                title = if (isBn) "১. Usage Access (কোন অ্যাপ খুলছে তা দেখতে)" else "1. Usage Access (Detect opened app)",
                granted = hasUsagePerm,
                actionLabel = if (isBn) "অনুমতি দিন" else "Grant",
                onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                }
            )
            PermissionRow(
                title = if (isBn) "২. Display Over Other Apps (লক স্ক্রিন দেখাতে)" else "2. Display Over Other Apps",
                granted = hasOverlayPerm,
                actionLabel = if (isBn) "অনুমতি দিন" else "Grant",
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        )
                    }
                }
            )
            if (!hasUsagePerm || !hasOverlayPerm) {
                Text(
                    text = if (isBn) {
                        "টিপস (Android 13+): Usage Access চালু না হলে ফোনের Settings → Apps → My Helper → উপরের ⋮ (৩ ডট) → 'Allow restricted settings' চালু করে আবার চেষ্টা করুন।"
                    } else {
                        "Tip (Android 13+): If Usage Access is greyed out, open Settings → Apps → My Helper → ⋮ menu → 'Allow restricted settings', then come back."
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
            if (settings.appLockEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (guardRunning) {
                            if (isBn) "অ্যাপ লক গার্ড চালু আছে" else "App Lock Guard Active"
                        } else {
                            if (isBn) "গার্ড চালু নেই — নিচে চাপুন" else "Guard not running yet"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (guardRunning) Color(0xFF10B981) else Color(0xFFF59E0B)
                    )
                    OutlinedButton(onClick = {
                        if (!hasUsagePerm || !hasOverlayPerm) {
                            Toast.makeText(
                                context,
                                if (isBn) "আগে উপরের ২টি অনুমতি দিন" else "Grant both permissions above first",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            AppLockMonitorService.start(context)
                        }
                    }) {
                        Text(if (isBn) "গার্ড চালু" else "Start Guard", fontSize = 12.sp)
                    }
                }
            }
        }

        // PIN & Enable/Disable card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "অ্যাপ লক স্ট্যাটাস" else "App Lock Status",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (settings.appLockEnabled) {
                            if (isBn) "চালু (${settings.lockedAppPackages.size}টি অ্যাপ লক করা)" else "Enabled (${settings.lockedAppPackages.size} apps locked)"
                        } else {
                            if (isBn) "বন্ধ আছে" else "Disabled"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    if (settings.appLockEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            if (!settings.appLockEnabled) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) pin = it },
                    label = { Text(if (isBn) "৪-৮ সংখ্যার PIN দিন" else "Enter 4-8 digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) confirmPin = it },
                    label = { Text(if (isBn) "PIN নিশ্চিত করুন" else "Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isBn) "ফিঙ্গারপ্রিন্ট আনলক ব্যবহার করুন" else "Use Fingerprint Unlock",
                        fontSize = 13.sp
                    )
                    Switch(
                        checked = settings.appLockUseBiometric && biometricAvailable,
                        enabled = biometricAvailable,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                store.setAppLock(settings.appLockEnabled, settings.appLockPinHash, enabled)
                            }
                        }
                    )
                }
                Button(
                    onClick = {
                        if (pin.length < 4) {
                            Toast.makeText(context, if (isBn) "কমপক্ষে ৪ সংখ্যার PIN দিন" else "Use at least 4 digits", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (pin != confirmPin) {
                            Toast.makeText(context, if (isBn) "PIN মিলছে না" else "PINs do not match", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val hashed = AppLockPrefs.hashPin(pin)
                        scope.launch {
                            store.setAppLock(true, hashed, biometricAvailable)
                            AppLockPrefs.syncState(context, true, hashed, biometricAvailable, settings.lockedAppPackages)
                            if (hasUsagePerm && hasOverlayPerm) AppLockMonitorService.start(context)
                            pin = ""
                            confirmPin = ""
                            Toast.makeText(context, if (isBn) "অ্যাপ লক চালু হয়েছে — নিচে অ্যাপ সিলেক্ট করুন" else "App Lock enabled — pick apps below", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isBn) "অ্যাপ লক চালু করুন" else "Enable App Lock")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isBn) "ফিঙ্গারপ্রিন্ট" else "Fingerprint", fontSize = 13.sp)
                    Switch(
                        checked = settings.appLockUseBiometric && biometricAvailable,
                        enabled = biometricAvailable,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                store.setAppLock(true, settings.appLockPinHash, enabled)
                            }
                        }
                    )
                }

                OutlinedTextField(
                    value = testPin,
                    onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) testPin = it },
                    label = { Text(if (isBn) "বন্ধ করতে বর্তমান PIN দিন" else "Enter PIN to disable App Lock") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Button(
                    onClick = {
                        if (AppLockPrefs.hashPin(testPin) == settings.appLockPinHash) {
                            scope.launch {
                                store.setAppLock(false, "", false)
                                AppLockPrefs.syncState(context, false, "", false, settings.lockedAppPackages)
                                AppLockMonitorService.stop(context)
                                testPin = ""
                                Toast.makeText(context, if (isBn) "অ্যাপ লক বন্ধ হয়েছে" else "App Lock disabled", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(context, if (isBn) "ভুল PIN" else "Wrong PIN", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isBn) "লক বন্ধ করুন" else "Disable Lock")
                }
            }
        }

        // Select installed apps to lock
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
                text = if (isBn) "কোন অ্যাপগুলো লক করবেন বাছুন (${settings.lockedAppPackages.size})"
                else "Select Apps to Lock (${settings.lockedAppPackages.size})",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
            OutlinedTextField(
                value = appSearch,
                onValueChange = { appSearch = it },
                placeholder = { Text(if (isBn) "অ্যাপ খুঁজুন..." else "Search installed apps...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            val filtered = remember(installedApps, appSearch, settings.lockedAppPackages) {
                val q = appSearch.trim().lowercase()
                installedApps
                    .filter { q.isEmpty() || it.label.lowercase().contains(q) }
                    .sortedWith(
                        compareByDescending<LaunchableAppItem> { it.packageName in settings.lockedAppPackages }
                            .thenBy { it.label.lowercase() }
                    )
            }
            filtered.forEach { app ->
                val isLocked = app.packageName in settings.lockedAppPackages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isLocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                            else Color.Transparent
                        )
                        .clickable {
                            val next = settings.lockedAppPackages.toMutableSet().apply {
                                if (isLocked) remove(app.packageName) else add(app.packageName)
                            }
                            scope.launch {
                                store.setLockedAppPackages(next)
                                AppLockPrefs.syncState(
                                    context,
                                    settings.appLockEnabled,
                                    settings.appLockPinHash,
                                    settings.appLockUseBiometric,
                                    next
                                )
                                if (settings.appLockEnabled && next.isNotEmpty() && hasUsagePerm && hasOverlayPerm) {
                                    AppLockMonitorService.start(context)
                                }
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (app.icon != null) {
                        Image(
                            bitmap = app.icon,
                            contentDescription = app.label,
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.outline)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = app.label,
                        fontSize = 13.sp,
                        fontWeight = if (isLocked) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Checkbox(checked = isLocked, onCheckedChange = null)
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (granted) Color(0xFF10B981) else Color(0xFFF59E0B),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        if (!granted) {
            OutlinedButton(onClick = onClick) {
                Text(actionLabel, fontSize = 11.sp)
            }
        }
    }
}
