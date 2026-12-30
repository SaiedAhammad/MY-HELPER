package com.myhelper.app.feature.tools

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

object AppLockPrefs {
    private const val PREF_NAME = "myhelper_applock_sync"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val KEY_BIOMETRIC = "use_biometric"
    private const val KEY_LOCKED_PKGS = "locked_packages"

    @Volatile
    private var tempUnlockedPackage: String = ""

    @Volatile
    private var tempUnlockedAtMs: Long = 0L

    private val _serviceRunning = MutableStateFlow(false)
    val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

    fun setServiceRunning(running: Boolean) {
        _serviceRunning.value = running
    }

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(("myhelper_lock:${pin.trim()}").toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun syncState(
        context: Context,
        enabled: Boolean,
        pinHash: String,
        useBiometric: Boolean,
        lockedPackages: Set<String>
    ) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putString(KEY_PIN_HASH, pinHash)
            .putBoolean(KEY_BIOMETRIC, useBiometric)
            .putStringSet(KEY_LOCKED_PKGS, lockedPackages.toSet())
            .apply()
    }

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    fun getPinHash(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(KEY_PIN_HASH, "").orEmpty()

    fun useBiometric(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean(KEY_BIOMETRIC, true)

    fun getLockedPackages(context: Context): Set<String> =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_LOCKED_PKGS, emptySet())?.toSet() ?: emptySet()

    fun markTemporarilyUnlocked(pkg: String) {
        tempUnlockedPackage = pkg
        tempUnlockedAtMs = System.currentTimeMillis()
    }

    fun clearTemporarilyUnlocked() {
        tempUnlockedPackage = ""
        tempUnlockedAtMs = 0L
    }

    fun isTemporarilyUnlocked(pkg: String): Boolean {
        if (pkg.isBlank() || pkg != tempUnlockedPackage) return false
        // Stay unlocked while user remains in that app session (or until another app opens / screen turns off)
        return System.currentTimeMillis() - tempUnlockedAtMs < 30 * 60_000L
    }

    fun onForegroundAppChanged(newPkg: String, ownPackageName: String) {
        if (newPkg.isBlank() || newPkg == ownPackageName || newPkg == tempUnlockedPackage) return
        // User left the unlocked app for another app or Home screen -> re-lock it immediately!
        tempUnlockedPackage = ""
        tempUnlockedAtMs = 0L
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlayPermission(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun queryForegroundPackage(context: Context): String? {
        if (!hasUsageStatsPermission(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val end = System.currentTimeMillis()
        val begin = end - 12_000L
        var latestPkg: String? = null
        var latestTs = 0L
        runCatching {
            val events = usm.queryEvents(begin, end)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isForeground = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (isForeground && event.timeStamp >= latestTs && !event.packageName.isNullOrBlank()) {
                    latestTs = event.timeStamp
                    latestPkg = event.packageName
                }
            }
        }
        if (!latestPkg.isNullOrBlank()) return latestPkg
        return runCatching {
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, end - 120_000L, end)
            stats?.maxByOrNull { it.lastTimeUsed }?.packageName
        }.getOrNull()
    }
}
