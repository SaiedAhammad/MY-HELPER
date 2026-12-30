package com.myhelper.app.feature.vpn

import android.app.Activity
import android.net.VpnService
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.myhelper.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VpnTilePrepareActivity : ComponentActivity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val launcher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startBestVpn()
        } else {
            Toast.makeText(this, R.string.vpn_permission_denied, Toast.LENGTH_SHORT).show()
            VpnQuickTileService.requestSync(applicationContext)
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            launcher.launch(prepareIntent)
        } else {
            startBestVpn()
        }
    }

    private fun startBestVpn() {
        scope.launch {
            runCatching {
                val prefs = VpnPreferences(applicationContext)
                val imported = VpnGateRepository.loadImportedProfiles(applicationContext)
                var live = VpnGateRepository.loadCachedServers(applicationContext)
                if (imported.isEmpty() && live.isEmpty()) {
                    live = VpnGateRepository.fetchLiveServers(applicationContext).getOrDefault(emptyList())
                }
                val all = imported + live
                val selected = all.firstOrNull { it.id == prefs.selectedServerId } ?: all.firstOrNull()
                if (selected != null) {
                    val queue = if (prefs.autoFailover && !selected.isImported) {
                        VpnGateRepository.buildFailoverQueue(selected, all)
                    } else {
                        listOf(selected)
                    }
                    MyHelperVpnService.connectQueue(applicationContext, queue)
                }
            }
            withContext(Dispatchers.Main) {
                VpnQuickTileService.requestSync(applicationContext)
                finish()
            }
        }
    }
}
