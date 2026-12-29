package com.myhelper.app.feature.vpn

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.myhelper.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class VpnQuickTileService : TileService() {
    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()
        val current = MyHelperVpnService.state.value
        if (current.status == VpnStatus.CONNECTED || current.status == VpnStatus.CONNECTING) {
            MyHelperVpnService.disconnect(applicationContext)
            syncTileUi()
            return
        }

        val prepareIntent = VpnService.prepare(applicationContext)
        if (prepareIntent != null) {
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

        tileScope.launch {
            val prefs = VpnPreferences(applicationContext)
            val imported = VpnGateRepository.loadImportedProfiles(applicationContext)
            var live = VpnGateRepository.loadCachedServers(applicationContext)
            if (imported.isEmpty() && live.isEmpty()) {
                live = VpnGateRepository.fetchLiveServers(applicationContext).getOrDefault(emptyList())
            }
            val all = imported + live
            if (all.isEmpty()) return@launch
            val selected = all.firstOrNull { it.id == prefs.selectedServerId } ?: all.first()
            val queue = if (prefs.autoFailover) {
                VpnGateRepository.buildFailoverQueue(selected, all)
            } else {
                listOf(selected)
            }
            MyHelperVpnService.connectQueue(applicationContext, queue)
        }
    }

    private fun syncTileUi() {
        val tile = qsTile ?: return
        val runtime = MyHelperVpnService.state.value
        tile.label = getString(R.string.app_name) + " VPN"
        when (runtime.status) {
            VpnStatus.CONNECTED -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = runtime.activeServerName.ifBlank { "Connected" }
                }
            }
            VpnStatus.CONNECTING -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = runtime.statusMessage.ifBlank { "Connecting…" }
                }
            }
            VpnStatus.DISCONNECTED, VpnStatus.ERROR -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Off"
                }
            }
        }
        tile.updateTile()
    }

    override fun onDestroy() {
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
