package com.myhelper.app.feature.vpn

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.myhelper.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VpnQuickTileService : TileService() {
    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var stateObserveJob: Job? = null
    private var connectJob: Job? = null

    @Volatile
    private var optimisticStatus: String? = null

    @Volatile
    private var optimisticActive: Boolean? = null

    override fun onTileAdded() {
        super.onTileAdded()
        syncTileUi()
    }

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
        stateObserveJob?.cancel()
        stateObserveJob = tileScope.launch {
            MyHelperVpnService.state.collectLatest { runtime ->
                val pendingActive = optimisticActive
                if (pendingActive == true && runtime.status != VpnStatus.DISCONNECTED) {
                    optimisticStatus = null
                    optimisticActive = null
                } else if (pendingActive == false &&
                    (runtime.status == VpnStatus.DISCONNECTED || runtime.status == VpnStatus.ERROR)
                ) {
                    optimisticStatus = null
                    optimisticActive = null
                }
                withContext(Dispatchers.Main.immediate) {
                    syncTileUi(runtime)
                }
            }
        }
    }

    override fun onStopListening() {
        stateObserveJob?.cancel()
        stateObserveJob = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val current = MyHelperVpnService.state.value
        val activeNow = isEffectivelyActive(current)

        if (activeNow) {
            connectJob?.cancel()
            optimisticActive = false
            optimisticStatus = "Stopping…"
            applyTile(active = false, subtitle = "Stopping…")
            MyHelperVpnService.disconnect(applicationContext)
            return
        }

        val prepareIntent = VpnService.prepare(applicationContext)
        if (prepareIntent != null) {
            optimisticActive = null
            optimisticStatus = null
            applyTile(active = false, subtitle = "Tap to allow")
            val activityIntent = Intent(applicationContext, VpnTilePrepareActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(
                    android.app.PendingIntent.getActivity(
                        this,
                        4102,
                        activityIntent,
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(activityIntent)
            }
            return
        }

        optimisticActive = true
        optimisticStatus = "Connecting…"
        applyTile(active = true, subtitle = "Connecting…")

        connectJob?.cancel()
        connectJob = tileScope.launch {
            val prefs = VpnPreferences(applicationContext)
            val imported = VpnGateRepository.loadImportedProfiles(applicationContext)
            var live = VpnGateRepository.loadCachedServers(applicationContext)
            if (imported.isEmpty() && live.isEmpty()) {
                live = VpnGateRepository.fetchLiveServers(applicationContext).getOrDefault(emptyList())
            }
            val all = imported + live
            if (all.isEmpty()) {
                optimisticActive = null
                optimisticStatus = null
                withContext(Dispatchers.Main.immediate) {
                    applyTile(active = false, subtitle = "No servers")
                }
                return@launch
            }
            val selected = all.firstOrNull { it.id == prefs.selectedServerId } ?: all.first()
            val queue = if (prefs.autoFailover && !selected.isImported) {
                VpnGateRepository.buildFailoverQueue(selected, all)
            } else {
                listOf(selected)
            }
            val started = runCatching {
                MyHelperVpnService.connectQueue(applicationContext, queue)
                true
            }.getOrDefault(false)
            if (!started) {
                optimisticActive = null
                optimisticStatus = null
                withContext(Dispatchers.Main.immediate) {
                    applyTile(active = false, subtitle = "Tap to retry")
                }
            }
        }
    }

    private fun isEffectivelyActive(runtime: VpnRuntimeState): Boolean {
        if (runtime.status == VpnStatus.CONNECTED || runtime.status == VpnStatus.CONNECTING) {
            return true
        }
        val prefs = VpnPreferences(applicationContext)
        return prefs.vpnSessionActive && hasActiveVpnTransport()
    }

    private fun hasActiveVpnTransport(): Boolean {
        return runCatching {
            val cm = getSystemService(ConnectivityManager::class.java) ?: return false
            @Suppress("DEPRECATION")
            val networks = cm.allNetworks
            networks.any { network ->
                cm.getNetworkCapabilities(network)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        }.getOrDefault(false)
    }

    private fun syncTileUi(runtime: VpnRuntimeState = MyHelperVpnService.state.value) {
        val pendingActive = optimisticActive
        val pendingText = optimisticStatus
        if (pendingActive != null && pendingText != null) {
            val stillWaiting = (pendingActive && runtime.status == VpnStatus.DISCONNECTED) ||
                (!pendingActive && runtime.status != VpnStatus.DISCONNECTED && runtime.status != VpnStatus.ERROR)
            if (stillWaiting) {
                applyTile(active = pendingActive, subtitle = pendingText)
                return
            }
        }

        val prefs = VpnPreferences(applicationContext)
        when (runtime.status) {
            VpnStatus.CONNECTED -> {
                applyTile(
                    active = true,
                    subtitle = runtime.activeServerName.ifBlank { "Connected" }
                )
            }
            VpnStatus.CONNECTING -> {
                applyTile(
                    active = true,
                    subtitle = runtime.statusMessage.ifBlank { "Connecting…" }
                )
            }
            VpnStatus.ERROR -> {
                applyTile(active = false, subtitle = "Failed")
            }
            VpnStatus.DISCONNECTED -> {
                if (prefs.vpnSessionActive && hasActiveVpnTransport()) {
                    applyTile(
                        active = true,
                        subtitle = prefs.lastConnectedServerName.ifBlank { "Connected" }
                    )
                } else {
                    if (prefs.vpnSessionActive) {
                        prefs.vpnSessionActive = false
                        prefs.lastConnectedServerName = ""
                    }
                    applyTile(active = false, subtitle = "Off")
                }
            }
        }
    }

    private fun applyTile(active: Boolean, subtitle: String) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.app_name) + " VPN"
        tile.icon = Icon.createWithResource(this, R.drawable.ic_vpn_tile)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            tile.stateDescription = subtitle
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        stateObserveJob?.cancel()
        connectJob?.cancel()
        tileScope.cancel()
        super.onDestroy()
    }

    companion object {
        fun requestSync(context: Context) {
            runCatching {
                requestListeningState(
                    context,
                    ComponentName(context, VpnQuickTileService::class.java)
                )
            }
        }
    }
}
