package com.myhelper.app.feature.vpn

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.TrafficStats
import android.net.VpnService
import android.os.Build
import android.os.Process
import androidx.core.app.NotificationCompat
import com.myhelper.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MyHelperVpnService : VpnService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var engineHandle: Long = 0L
    @Volatile
    private var disconnectRequested: Boolean = false
    private var statsJob: Job? = null
    private var sessionStartMs: Long = 0L
    private var sessionStartRx: Long = 0L
    private var sessionStartTx: Long = 0L
    private var activeServerName: String = ""
    private var activeCountryCode: String = "UN"
    private lateinit var vpnPrefs: VpnPreferences

    override fun onCreate() {
        super.onCreate()
        vpnPrefs = VpnPreferences(this)
        vpnPrefs.syncTunnelPolicy()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                disconnectInternal()
                return START_NOT_STICKY
            }
            ACTION_CONNECT -> {
                val serverName = intent.getStringExtra(EXTRA_SERVER_NAME).orEmpty()
                val countryCode = intent.getStringExtra(EXTRA_COUNTRY_CODE).orEmpty().ifBlank { "UN" }
                val serverIp = intent.getStringExtra(EXTRA_SERVER_IP).orEmpty()
                val ovpn = intent.getStringExtra(EXTRA_OVPN_CONFIG).orEmpty()
                if (ovpn.isBlank()) {
                    _state.value = VpnRuntimeState(
                        status = VpnStatus.ERROR,
                        errorMessage = "Empty VPN configuration."
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForeground(NOTIFICATION_ID, buildNotification("Connecting to $serverName…", false))
                connectInternal(serverName, countryCode, serverIp, ovpn)
            }
        }
        return START_STICKY
    }

    private fun connectInternal(name: String, countryCode: String, ip: String, rawOvpn: String) {
        stopEngineOnly()
        disconnectRequested = false
        vpnPrefs.syncTunnelPolicy()

        if (!OpenVpn3Native.ensureLoaded()) {
            _state.value = VpnRuntimeState(
                status = VpnStatus.ERROR,
                errorMessage = "OpenVPN native engine is not packaged in this build yet. Rebuild via GitHub Actions to enable live tunneling."
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        activeServerName = name
        activeCountryCode = countryCode
        sessionStartMs = System.currentTimeMillis()
        sessionStartRx = TrafficStats.getUidRxBytes(Process.myUid()).coerceAtLeast(0L)
        sessionStartTx = TrafficStats.getUidTxBytes(Process.myUid()).coerceAtLeast(0L)

        _state.value = VpnRuntimeState(
            status = VpnStatus.CONNECTING,
            activeServerName = name,
            activeCountryCode = countryCode,
            activeIp = ip,
            statusMessage = "Connecting…"
        )

        val normalized = OpenVpnProfileCompat.normalize(rawOvpn)
        val bridge = OpenVpn3TunnelBridge(this) { eventName, info, error, fatal ->
            handleEngineEvent(eventName, info, error, fatal, name, countryCode, ip)
        }

        val handle = runCatching {
            OpenVpn3Native.nativeCreate(bridge, normalized.toByteArray(Charsets.UTF_8), false)
        }.getOrDefault(0L)

        if (handle == 0L) {
            _state.value = VpnRuntimeState(
                status = VpnStatus.ERROR,
                errorMessage = "Failed to initialize OpenVPN profile."
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        engineHandle = handle
        Thread({
            val rc = runCatching { OpenVpn3Native.nativeStart(handle) }.getOrDefault(-1)
            if (rc != 0) {
                if (engineHandle == handle) {
                    engineHandle = 0L
                }
                runCatching { OpenVpn3Native.nativeDestroy(handle) }
                if (!disconnectRequested && _state.value.status != VpnStatus.DISCONNECTED) {
                    _state.value = _state.value.copy(
                        status = VpnStatus.ERROR,
                        errorMessage = "Could not connect to this server. Try another server."
                    )
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }, "MyHelperVpnEngine").apply {
            isDaemon = true
            start()
        }
    }

    private fun handleEngineEvent(
        eventName: String,
        info: String,
        error: Boolean,
        fatal: Boolean,
        serverName: String,
        countryCode: String,
        ip: String
    ) {
        when {
            eventName == "CONNECTED" -> {
                sessionStartMs = System.currentTimeMillis()
                _state.value = VpnRuntimeState(
                    status = VpnStatus.CONNECTED,
                    activeServerName = serverName,
                    activeCountryCode = countryCode,
                    activeIp = ip,
                    statusMessage = "Connected",
                    connectedAtMs = sessionStartMs
                )
                updateNotification("Connected · $serverName", true)
                startTrafficMonitor()
            }
            eventName == "DISCONNECTED" -> {
                recordCurrentSession()
                val staleHandle = engineHandle
                if (staleHandle != 0L) {
                    engineHandle = 0L
                    serviceScope.launch {
                        runCatching { OpenVpn3Native.nativeDestroy(staleHandle) }
                    }
                }
                if (disconnectRequested || _state.value.status != VpnStatus.ERROR) {
                    _state.value = VpnRuntimeState(status = VpnStatus.DISCONNECTED)
                }
                statsJob?.cancel()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            error || fatal -> {
                val msg = info.take(140).ifBlank { "Server connection failed ($eventName)." }
                _state.value = _state.value.copy(
                    status = VpnStatus.ERROR,
                    errorMessage = msg
                )
            }
            else -> {
                val pretty = when (eventName) {
                    "RESOLVE" -> "Resolving server…"
                    "WAIT", "WAIT_PROXY" -> "Waiting for server…"
                    "CONNECTING" -> "Connecting…"
                    "GET_CONFIG" -> "Loading tunnel config…"
                    "ASSIGN_IP" -> "Assigning IP address…"
                    "RECONNECTING" -> "Reconnecting…"
                    else -> eventName
                }
                _state.value = _state.value.copy(statusMessage = pretty)
            }
        }
    }

    private fun startTrafficMonitor() {
        statsJob?.cancel()
        statsJob = serviceScope.launch {
            var prevRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
            var prevTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
            val baseRx = prevRx
            val baseTx = prevTx
            while (_state.value.status == VpnStatus.CONNECTED) {
                delay(1000L)
                val nowRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
                val nowTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
                val rxDelta = (nowRx - prevRx).coerceAtLeast(0L)
                val txDelta = (nowTx - prevTx).coerceAtLeast(0L)
                prevRx = nowRx
                prevTx = nowTx
                _state.value = _state.value.copy(
                    rxBytes = (nowRx - baseRx).coerceAtLeast(0L),
                    txBytes = (nowTx - baseTx).coerceAtLeast(0L),
                    rxBps = rxDelta,
                    txBps = txDelta
                )
            }
        }
    }

    private fun recordCurrentSession() {
        if (sessionStartMs <= 0L || activeServerName.isBlank()) return
        val duration = ((System.currentTimeMillis() - sessionStartMs) / 1000L).coerceAtLeast(0L)
        val total = _state.value.rxBytes + _state.value.txBytes
        if (duration > 1L) {
            vpnPrefs.addSessionRecord(
                VpnSessionRecord(
                    serverName = activeServerName,
                    countryCode = activeCountryCode,
                    startedAt = sessionStartMs,
                    durationSec = duration,
                    bytesUsed = total
                )
            )
        }
        sessionStartMs = 0L
    }

    private fun disconnectInternal() {
        disconnectRequested = true
        recordCurrentSession()
        stopEngineOnly()
        statsJob?.cancel()
        _state.value = VpnRuntimeState(status = VpnStatus.DISCONNECTED)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopEngineOnly() {
        val h = engineHandle
        engineHandle = 0L
        if (h != 0L) {
            Thread({
                runCatching { OpenVpn3Native.nativeStop(h) }
                runCatching { OpenVpn3Native.nativeDestroy(h) }
            }, "MyHelperVpnStop").apply {
                isDaemon = true
                start()
            }
        }
    }

    override fun onRevoke() {
        disconnectInternal()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopEngineOnly()
        statsJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "My Helper VPN",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(text: String, connected: Boolean) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(text, connected))
    }

    private fun buildNotification(text: String, connected: Boolean) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("My Helper VPN")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .apply {
                if (connected) {
                    val stopIntent = Intent(this@MyHelperVpnService, MyHelperVpnService::class.java).apply {
                        action = ACTION_DISCONNECT
                    }
                    addAction(
                        0,
                        "Disconnect",
                        PendingIntent.getService(
                            this@MyHelperVpnService,
                            1,
                            stopIntent,
                            PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                }
            }
            .build()

    companion object {
        private const val CHANNEL_ID = "myhelper_vpn_channel"
        private const val NOTIFICATION_ID = 3001
        const val ACTION_CONNECT = "com.myhelper.app.vpn.CONNECT"
        const val ACTION_DISCONNECT = "com.myhelper.app.vpn.DISCONNECT"
        const val EXTRA_SERVER_NAME = "extra_server_name"
        const val EXTRA_COUNTRY_CODE = "extra_country_code"
        const val EXTRA_SERVER_IP = "extra_server_ip"
        const val EXTRA_OVPN_CONFIG = "extra_ovpn_config"

        private val _state = MutableStateFlow(VpnRuntimeState())
        val state: StateFlow<VpnRuntimeState> = _state.asStateFlow()

        fun connect(context: Context, server: VpnServer) {
            val intent = Intent(context, MyHelperVpnService::class.java).apply {
                action = ACTION_CONNECT
                putExtra(EXTRA_SERVER_NAME, server.name)
                putExtra(EXTRA_COUNTRY_CODE, server.countryCode)
                putExtra(EXTRA_SERVER_IP, server.ip)
                putExtra(EXTRA_OVPN_CONFIG, server.ovpnConfig)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun disconnect(context: Context) {
            val intent = Intent(context, MyHelperVpnService::class.java).apply {
                action = ACTION_DISCONNECT
            }
            context.startService(intent)
        }
    }
}
