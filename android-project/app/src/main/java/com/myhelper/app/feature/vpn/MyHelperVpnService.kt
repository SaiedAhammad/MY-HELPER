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
import java.util.concurrent.atomic.AtomicLong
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
    private val attemptSeq = AtomicLong(0L)
    @Volatile
    private var activeAttemptId: Long = 0L
    @Volatile
    private var engineHandle: Long = 0L
    @Volatile
    private var disconnectRequested: Boolean = false
    @Volatile
    private var hasConnectedInAttempt: Boolean = false
    @Volatile
    private var lastErrorReason: String? = null
    private var timeoutJob: Job? = null
    private var statsJob: Job? = null
    private var sessionStartMs: Long = 0L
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
                    timeoutJob?.cancel()
                    statsJob?.cancel()
                    stopEngineOnly()
                    _state.value = VpnRuntimeState(
                        status = VpnStatus.ERROR,
                        activeServerName = serverName,
                        activeCountryCode = countryCode,
                        activeIp = serverIp,
                        errorMessage = "Empty VPN configuration."
                    )
                    stopForeground(STOP_FOREGROUND_REMOVE)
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
        val attemptId = attemptSeq.incrementAndGet()
        activeAttemptId = attemptId
        timeoutJob?.cancel()
        statsJob?.cancel()
        stopEngineOnly()
        disconnectRequested = false
        hasConnectedInAttempt = false
        lastErrorReason = null
        vpnPrefs.syncTunnelPolicy()

        if (!OpenVpn3Native.ensureLoaded()) {
            _state.value = VpnRuntimeState(
                status = VpnStatus.ERROR,
                activeServerName = name,
                activeCountryCode = countryCode,
                activeIp = ip,
                errorMessage = "OpenVPN native engine is not packaged in this build."
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        activeServerName = name
        activeCountryCode = countryCode
        sessionStartMs = 0L

        _state.value = VpnRuntimeState(
            status = VpnStatus.CONNECTING,
            activeServerName = name,
            activeCountryCode = countryCode,
            activeIp = ip,
            statusMessage = "Initializing tunnel…"
        )

        val normalized = OpenVpnProfileCompat.normalize(rawOvpn)
        val bridge = OpenVpn3TunnelBridge(this) { eventName, info, error, fatal ->
            handleEngineEvent(attemptId, eventName, info, error, fatal, name, countryCode, ip)
        }

        val handle = runCatching {
            OpenVpn3Native.nativeCreate(bridge, normalized.toByteArray(Charsets.UTF_8), false)
        }.getOrDefault(0L)

        if (handle == 0L) {
            _state.value = VpnRuntimeState(
                status = VpnStatus.ERROR,
                activeServerName = name,
                activeCountryCode = countryCode,
                activeIp = ip,
                errorMessage = "Failed to initialize OpenVPN profile."
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        engineHandle = handle
        timeoutJob = serviceScope.launch {
            delay(CONNECT_TIMEOUT_MS)
            if (attemptId != activeAttemptId || disconnectRequested || hasConnectedInAttempt) return@launch
            if (_state.value.status == VpnStatus.CONNECTING) {
                val reason = lastErrorReason
                    ?: "Connection timed out — server did not respond. Try another server or tap Fastest."
                failAttempt(attemptId, reason, name, countryCode, ip)
            }
        }

        Thread({
            val rc = runCatching { OpenVpn3Native.nativeStart(handle) }.getOrDefault(-1)
            if (rc != 0 && attemptId == activeAttemptId) {
                if (engineHandle == handle) {
                    engineHandle = 0L
                }
                runCatching { OpenVpn3Native.nativeDestroy(handle) }
                if (!disconnectRequested && _state.value.status == VpnStatus.CONNECTING) {
                    failAttempt(
                        attemptId,
                        lastErrorReason ?: "Could not start OpenVPN engine (code $rc). Try another server.",
                        name,
                        countryCode,
                        ip
                    )
                }
            }
        }, "MyHelperVpnEngine").apply {
            isDaemon = true
            start()
        }
    }

    private fun handleEngineEvent(
        attemptId: Long,
        eventName: String,
        info: String,
        error: Boolean,
        fatal: Boolean,
        serverName: String,
        countryCode: String,
        ip: String
    ) {
        if (attemptId != activeAttemptId) return

        when {
            eventName == "CONNECTED" -> {
                timeoutJob?.cancel()
                hasConnectedInAttempt = true
                lastErrorReason = null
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
                timeoutJob?.cancel()
                statsJob?.cancel()
                if (hasConnectedInAttempt) {
                    recordCurrentSession()
                }
                val staleHandle = engineHandle
                if (staleHandle != 0L) {
                    engineHandle = 0L
                    serviceScope.launch {
                        runCatching { OpenVpn3Native.nativeDestroy(staleHandle) }
                    }
                }
                if (disconnectRequested) {
                    _state.value = VpnRuntimeState(status = VpnStatus.DISCONNECTED)
                } else if (_state.value.status != VpnStatus.ERROR) {
                    val reason = lastErrorReason ?: if (hasConnectedInAttempt) {
                        "VPN connection was closed by the server."
                    } else {
                        "Could not connect to $serverName. Try another server or tap Fastest."
                    }
                    _state.value = VpnRuntimeState(
                        status = VpnStatus.ERROR,
                        activeServerName = serverName,
                        activeCountryCode = countryCode,
                        activeIp = ip,
                        errorMessage = reason
                    )
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            fatal || eventName in FATAL_ERROR_EVENTS -> {
                val msg = formatVpnError(eventName, info, lastErrorReason)
                failAttempt(attemptId, msg, serverName, countryCode, ip)
            }
            error -> {
                lastErrorReason = formatVpnError(eventName, info, lastErrorReason)
                if (_state.value.status == VpnStatus.CONNECTING) {
                    _state.value = _state.value.copy(statusMessage = "Retrying connection…")
                }
            }
            else -> {
                val pretty = when (eventName) {
                    "RESOLVE" -> "Resolving server…"
                    "WAIT", "WAIT_PROXY" -> "Waiting for server…"
                    "CONNECTING" -> "Handshaking with server…"
                    "GET_CONFIG" -> "Loading tunnel config…"
                    "ASSIGN_IP", "ADD_ROUTES" -> "Configuring VPN tunnel…"
                    "AUTH" -> "Authenticating…"
                    "RECONNECTING" -> "Retrying connection…"
                    "PAUSE" -> "Connection paused…"
                    "RESUME" -> "Resuming…"
                    else -> eventName
                }
                if (_state.value.status == VpnStatus.CONNECTING) {
                    _state.value = _state.value.copy(statusMessage = pretty)
                    updateNotification("$pretty · $serverName", false)
                }
            }
        }
    }

    private fun failAttempt(
        attemptId: Long,
        message: String,
        serverName: String,
        countryCode: String,
        ip: String
    ) {
        if (attemptId != activeAttemptId) return
        timeoutJob?.cancel()
        statsJob?.cancel()
        if (hasConnectedInAttempt) {
            recordCurrentSession()
        }
        _state.value = VpnRuntimeState(
            status = VpnStatus.ERROR,
            activeServerName = serverName,
            activeCountryCode = countryCode,
            activeIp = ip,
            errorMessage = message
        )
        stopEngineOnly()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun formatVpnError(eventName: String, info: String, fallback: String?): String {
        val detail = info.trim().take(120)
        val suffix = if (detail.isNotEmpty()) " ($detail)" else ""
        return when (eventName) {
            "CONNECTION_TIMEOUT", "HANDSHAKE_TIMEOUT" ->
                "Connection timed out — server did not respond. Try another server or tap Fastest."
            "TUN_ERROR" ->
                detail.ifBlank { "Failed to create Android VPN tunnel." }
            "TUN_SETUP_FAILED", "TUN_IFACE_CREATE", "TUN_IFACE_DISABLED" ->
                "Could not set up the Android VPN interface$suffix."
            "CERT_VERIFY_FAIL" ->
                "Server certificate verification failed$suffix."
            "TLS_VERSION_MIN" ->
                "Server uses an unsupported TLS version$suffix."
            "AUTH_FAILED" ->
                "Authentication failed for this VPN server."
            "CONFIG_ERROR" ->
                "Unsupported or invalid VPN profile$suffix."
            "CONNECT_ERROR" ->
                detail.ifBlank { fallback ?: "Could not connect to server." }
            "TRANSPORT_ERROR" ->
                "Server unreachable or blocked on this network$suffix."
            "RESOLVE_ERROR", "DNS_LOOKUP_FAILED" ->
                "Could not resolve server address$suffix."
            else ->
                detail.ifBlank { fallback ?: "Connection failed ($eventName). Try another server." }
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
        activeAttemptId = attemptSeq.incrementAndGet()
        timeoutJob?.cancel()
        statsJob?.cancel()
        if (hasConnectedInAttempt) {
            recordCurrentSession()
        }
        stopEngineOnly()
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
        timeoutJob?.cancel()
        statsJob?.cancel()
        stopEngineOnly()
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
        runCatching {
            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(NOTIFICATION_ID, buildNotification(text, connected))
        }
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
        private const val CONNECT_TIMEOUT_MS = 25_000L
        private val FATAL_ERROR_EVENTS = setOf(
            "CONNECTION_TIMEOUT",
            "HANDSHAKE_TIMEOUT",
            "CERT_VERIFY_FAIL",
            "TLS_VERSION_MIN",
            "AUTH_FAILED",
            "CONFIG_ERROR",
            "CONNECT_ERROR",
            "TUN_SETUP_FAILED",
            "TUN_IFACE_CREATE",
            "TUN_IFACE_DISABLED",
            "TUN_ERROR",
            "CLIENT_HALT",
            "CLIENT_RESTART",
            "UNSUPPORTED_FEATURE",
            "CRYPTO_ERROR"
        )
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
