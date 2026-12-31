package com.myhelper.app.feature.vpn

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.net.VpnService
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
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
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class MyHelperVpnService : VpnService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val attemptSeq = AtomicLong(0L)
    private val eventTrail = java.util.Collections.synchronizedList(mutableListOf<String>())
    private val diagTrail = java.util.Collections.synchronizedList(mutableListOf<String>())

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

    @Volatile
    private var lastNativeDiag: String? = null

    @Volatile
    private var reconnectCountInAttempt: Int = 0

    @Volatile
    private var pendingQueue: List<VpnServer> = emptyList()

    @Volatile
    private var queueIndex: Int = 0

    private var timeoutJob: Job? = null
    private var reconnectTimeoutJob: Job? = null
    private var statsJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var networkCallbackRegistered: Boolean = false

    @Volatile
    private var lastObservedNetwork: Network? = null

    @Volatile
    private var lastNetworkReconnectAtMs: Long = 0L

    private var sessionStartMs: Long = 0L
    private var activeServerName: String = ""
    private var activeCountryCode: String = "UN"
    private lateinit var vpnPrefs: VpnPreferences

    private val connectivityManager by lazy {
        getSystemService(ConnectivityManager::class.java)
    }

    private val physicalNetworkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            runCatching { setUnderlyingNetworks(arrayOf(network)) }
            val previous = lastObservedNetwork
            lastObservedNetwork = network
            if (previous == null || previous == network) return
            if (disconnectRequested || !hasConnectedInAttempt) return
            val h = engineHandle
            if (h == 0L) return
            val now = SystemClock.elapsedRealtime()
            if (now - lastNetworkReconnectAtMs < 4_000L) return
            lastNetworkReconnectAtMs = now
            serviceScope.launch {
                runCatching { OpenVpn3Native.nativeReconnect(h, 0) }
            }
        }

        override fun onLost(network: Network) {
            if (lastObservedNetwork == network) {
                lastObservedNetwork = null
                runCatching { setUnderlyingNetworks(null) }
            }
        }
    }

    private val ipLookupClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    override fun onCreate() {
        super.onCreate()
        vpnPrefs = VpnPreferences(this)
        vpnPrefs.syncTunnelPolicy()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            if (!vpnPrefs.vpnSessionActive || VpnService.prepare(this) != null) {
                vpnPrefs.vpnSessionActive = false
                updateState(VpnRuntimeState(status = VpnStatus.DISCONNECTED))
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            if (!safeStartForeground(buildNotification("Reconnecting VPN…", false))) {
                vpnPrefs.vpnSessionActive = false
                updateState(VpnRuntimeState(status = VpnStatus.DISCONNECTED))
                stopSelf()
                return START_NOT_STICKY
            }
            serviceScope.launch {
                val imported = VpnGateRepository.loadImportedProfiles(applicationContext)
                val cached = VpnGateRepository.loadCachedServers(applicationContext)
                val all = imported + cached
                val selected = all.firstOrNull { it.id == vpnPrefs.selectedServerId } ?: all.firstOrNull()
                if (selected == null || disconnectRequested) {
                    vpnPrefs.vpnSessionActive = false
                    updateState(VpnRuntimeState(status = VpnStatus.DISCONNECTED))
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@launch
                }
                val queue = if (vpnPrefs.autoFailover && !selected.isImported) {
                    VpnGateRepository.buildFailoverQueue(selected, all)
                } else {
                    listOf(selected)
                }
                disconnectRequested = false
                pendingQueue = queue
                queueIndex = 0
                connectServerFromQueue(0)
            }
            return START_STICKY
        }

        when (intent.action) {
            ACTION_DISCONNECT -> {
                disconnectInternal()
                return START_NOT_STICKY
            }
            ACTION_CONNECT -> {
                val queueJson = intent.getStringExtra(EXTRA_SERVER_QUEUE_JSON).orEmpty()
                val queue = parseQueueJson(queueJson).ifEmpty {
                    val serverName = intent.getStringExtra(EXTRA_SERVER_NAME).orEmpty()
                    val countryCode = intent.getStringExtra(EXTRA_COUNTRY_CODE).orEmpty().ifBlank { "UN" }
                    val serverIp = intent.getStringExtra(EXTRA_SERVER_IP).orEmpty()
                    val ovpn = intent.getStringExtra(EXTRA_OVPN_CONFIG).orEmpty()
                    val protocol = intent.getStringExtra(EXTRA_PROTOCOL).orEmpty().ifBlank {
                        OpenVpnProfileCompat.extractEndpointInfo(ovpn).protocol
                    }
                    if (ovpn.isBlank()) {
                        emptyList()
                    } else {
                        listOf(
                            VpnServer(
                                id = "intent_server",
                                name = serverName,
                                countryName = "",
                                countryCode = countryCode,
                                ip = serverIp,
                                pingMs = 0,
                                speedMbps = 0,
                                sessions = 0,
                                ovpnConfig = ovpn,
                                protocol = protocol
                            )
                        )
                    }
                }

                if (queue.isEmpty()) {
                    timeoutJob?.cancel()
                    reconnectTimeoutJob?.cancel()
                    statsJob?.cancel()
                    stopEngineOnly()
                    updateState(
                        VpnRuntimeState(
                            status = VpnStatus.ERROR,
                            errorMessage = "No valid VPN server configuration."
                        )
                    )
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }

                disconnectRequested = false
                pendingQueue = queue
                queueIndex = 0
                val first = queue.first()
                if (!safeStartForeground(buildNotification("Connecting to ${first.name}…", false))) {
                    updateState(
                        VpnRuntimeState(
                            status = VpnStatus.ERROR,
                            errorMessage = "Could not start VPN foreground service."
                        )
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }
                connectServerFromQueue(0)
            }
        }
        return START_STICKY
    }

    private fun connectServerFromQueue(index: Int) {
        val queue = pendingQueue
        val server = queue.getOrNull(index) ?: return
        queueIndex = index
        val total = queue.size

        val attemptId = attemptSeq.incrementAndGet()
        activeAttemptId = attemptId
        timeoutJob?.cancel()
        reconnectTimeoutJob?.cancel()
        statsJob?.cancel()
        stopEngineOnly()
        acquireWakeLock()
        registerNetworkCallback()
        hasConnectedInAttempt = false
        lastErrorReason = null
        lastNativeDiag = null
        reconnectCountInAttempt = 0
        eventTrail.clear()
        diagTrail.clear()
        vpnPrefs.syncTunnelPolicy()

        if (!OpenVpn3Native.ensureLoaded()) {
            updateState(
                VpnRuntimeState(
                    status = VpnStatus.ERROR,
                    activeServerName = server.name,
                    activeCountryCode = server.countryCode,
                    activeIp = server.ip,
                    activeProtocol = server.protocol,
                    errorMessage = "OpenVPN native engine is not packaged in this build."
                )
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        activeServerName = server.name
        activeCountryCode = server.countryCode
        sessionStartMs = 0L

        val statusLabel = if (total > 1 && index > 0) {
            "Switching to backup server (${index + 1}/$total)…"
        } else if (total > 1) {
            "Connecting (1/$total)…"
        } else {
            "Initializing tunnel…"
        }

        updateState(
            VpnRuntimeState(
                status = VpnStatus.CONNECTING,
                activeServerName = server.name,
                activeCountryCode = server.countryCode,
                activeIp = server.ip,
                activeProtocol = server.protocol,
                statusMessage = statusLabel,
                failoverAttempt = index + 1,
                failoverTotal = total
            )
        )
        updateNotification("$statusLabel · ${server.name}", false)

        val normalized = OpenVpnProfileCompat.normalize(server.ovpnConfig)
        val bridge = OpenVpn3TunnelBridge(
            service = this,
            onEvent = { eventName, info, error, fatal ->
                handleEngineEvent(attemptId, eventName, info, error, fatal, server)
            },
            onLog = { line ->
                if (attemptId == activeAttemptId && line.isNotBlank()) {
                    val clean = line.trim().take(200)
                    val isBenign = isBenignDiagnostic(clean)
                    if (!isBenign || lastNativeDiag.isNullOrBlank()) {
                        if (!isBenign) {
                            lastNativeDiag = clean
                        }
                    }
                    synchronized(diagTrail) {
                        if (!isBenign || diagTrail.isEmpty()) {
                            if (diagTrail.lastOrNull() != clean) {
                                if (diagTrail.size >= 6) {
                                    diagTrail.removeAt(0)
                                }
                                diagTrail.add(clean)
                            }
                        }
                    }
                }
            }
        )

        val needsAuthDirective = VpnGateRepository.requiresCredentials(normalized)
        val usernameToUse = when {
            server.username.isNotBlank() -> server.username
            server.id.startsWith("vg_") || server.id.startsWith("embed_") || needsAuthDirective -> "vpn"
            else -> ""
        }
        val passwordToUse = when {
            server.password.isNotBlank() -> server.password
            server.id.startsWith("vg_") || server.id.startsWith("embed_") || needsAuthDirective -> "vpn"
            else -> ""
        }

        val handle = runCatching {
            if (usernameToUse.isNotBlank() || passwordToUse.isNotBlank()) {
                OpenVpn3Native.nativeCreateWithCreds(
                    bridge,
                    normalized.toByteArray(Charsets.UTF_8),
                    usernameToUse,
                    passwordToUse,
                    false
                )
            } else {
                OpenVpn3Native.nativeCreate(bridge, normalized.toByteArray(Charsets.UTF_8), false)
            }
        }.getOrDefault(0L)

        if (handle == 0L) {
            advanceOrFail(
                attemptId,
                "Failed to initialize OpenVPN profile.",
                server
            )
            return
        }

        engineHandle = handle
        val timeoutMs = if (total > 1 && index < total - 1) PER_SERVER_FAILOVER_TIMEOUT_MS else SINGLE_SERVER_TIMEOUT_MS
        timeoutJob = serviceScope.launch {
            delay(timeoutMs)
            if (attemptId != activeAttemptId || disconnectRequested || hasConnectedInAttempt) return@launch
            if (_state.value.status == VpnStatus.CONNECTING) {
                val reason = lastErrorReason
                    ?: "Connection timed out — server did not respond. Try another server or tap Fastest."
                advanceOrFail(attemptId, reason, server)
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
                    advanceOrFail(
                        attemptId,
                        lastErrorReason ?: "Could not start OpenVPN engine (code $rc). Try another server.",
                        server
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
        server: VpnServer
    ) {
        if (attemptId != activeAttemptId) return
        eventTrail.add(eventName + " " + info.take(80))

        when {
            eventName == "CONNECTED" -> {
                timeoutJob?.cancel()
                reconnectTimeoutJob?.cancel()
                hasConnectedInAttempt = true
                lastErrorReason = null
                if (sessionStartMs <= 0L) {
                    sessionStartMs = System.currentTimeMillis()
                }
                vpnPrefs.selectedServerId = server.id
                updateState(
                    VpnRuntimeState(
                        status = VpnStatus.CONNECTED,
                        activeServerName = server.name,
                        activeCountryCode = server.countryCode,
                        activeIp = server.ip,
                        exitIp = server.ip,
                        activeProtocol = server.protocol,
                        statusMessage = "Connected",
                        failoverAttempt = queueIndex + 1,
                        failoverTotal = pendingQueue.size,
                        connectedAtMs = sessionStartMs
                    )
                )
                updateNotification("Connected · ${server.name}", true)
                startTrafficMonitor()
                resolveExitIp(attemptId)
            }
            eventName == "DISCONNECTED" -> {
                timeoutJob?.cancel()
                reconnectTimeoutJob?.cancel()
                statsJob?.cancel()
                unregisterNetworkCallback()
                releaseWakeLock()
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
                    updateState(VpnRuntimeState(status = VpnStatus.DISCONNECTED))
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else if (!hasConnectedInAttempt && queueIndex + 1 < pendingQueue.size) {
                    // Failover to next relay
                    serviceScope.launch {
                        connectServerFromQueue(queueIndex + 1)
                    }
                } else if (_state.value.status != VpnStatus.ERROR) {
                    val reason = lastErrorReason ?: if (hasConnectedInAttempt) {
                        "VPN connection was closed by the server."
                    } else {
                        "Could not connect to ${server.name}. All tried servers timed out — tap Refresh Servers and retry."
                    }
                    updateState(
                        VpnRuntimeState(
                            status = VpnStatus.ERROR,
                            activeServerName = server.name,
                            activeCountryCode = server.countryCode,
                            activeIp = server.ip,
                            activeProtocol = server.protocol,
                            errorMessage = reason
                        )
                    )
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
            fatal || eventName in FATAL_ERROR_EVENTS -> {
                val msg = formatVpnError(eventName, info, lastErrorReason)
                advanceOrFail(attemptId, msg, server)
            }
            error -> {
                lastErrorReason = formatVpnError(eventName, info, lastErrorReason)
                if (_state.value.status == VpnStatus.CONNECTING) {
                    updateState(_state.value.copy(statusMessage = "Retrying connection…"))
                }
            }
            else -> {
                if (eventName == "RECONNECTING" && !hasConnectedInAttempt && queueIndex + 1 < pendingQueue.size) {
                    reconnectCountInAttempt += 1
                    if (reconnectCountInAttempt >= 2) {
                        advanceOrFail(
                            attemptId,
                            lastNativeDiag ?: lastErrorReason ?: "Server handshake dropped — switching relay.",
                            server
                        )
                        return
                    }
                }
                val pretty = when (eventName) {
                    "RESOLVE" -> "Resolving server…"
                    "WAIT", "WAIT_PROXY" -> "Waiting for server…"
                    "CONNECTING" -> "Handshaking with server…"
                    "GET_CONFIG" -> "Loading tunnel config…"
                    "ASSIGN_IP", "ADD_ROUTES" -> "Configuring VPN tunnel…"
                    "AUTH" -> "Authenticating…"
                    "RECONNECTING" -> "Reconnecting…"
                    "PAUSE" -> "Connection paused…"
                    "RESUME" -> "Resuming…"
                    else -> eventName
                }
                if (eventName == "RECONNECTING" && hasConnectedInAttempt) {
                    statsJob?.cancel()
                    updateState(
                        _state.value.copy(
                            status = VpnStatus.CONNECTING,
                            statusMessage = "Reconnecting…",
                            rxBps = 0L,
                            txBps = 0L
                        )
                    )
                    updateNotification("Reconnecting… · ${server.name}", false)
                    reconnectTimeoutJob?.cancel()
                    reconnectTimeoutJob = serviceScope.launch {
                        delay(RECONNECT_TIMEOUT_MS)
                        if (attemptId == activeAttemptId && !disconnectRequested && _state.value.status == VpnStatus.CONNECTING) {
                            failAttempt(
                                attemptId,
                                lastErrorReason ?: "Connection lost — server did not respond. Try another server.",
                                server.name,
                                server.countryCode,
                                server.ip,
                                server.protocol
                            )
                        }
                    }
                } else if (_state.value.status == VpnStatus.CONNECTING) {
                    val suffix = if (pendingQueue.size > 1 && !hasConnectedInAttempt) " (${queueIndex + 1}/${pendingQueue.size})" else ""
                    updateState(_state.value.copy(statusMessage = "$pretty$suffix"))
                    updateNotification("$pretty · ${server.name}", false)
                }
            }
        }
    }

    private fun advanceOrFail(attemptId: Long, message: String, server: VpnServer) {
        if (attemptId != activeAttemptId) return
        timeoutJob?.cancel()
        if (!disconnectRequested && !hasConnectedInAttempt && queueIndex + 1 < pendingQueue.size) {
            lastErrorReason = message
            stopEngineOnly()
            serviceScope.launch {
                delay(60L)
                if (!disconnectRequested && attemptId == activeAttemptId) {
                    connectServerFromQueue(queueIndex + 1)
                }
            }
            return
        }
        failAttempt(attemptId, message, server.name, server.countryCode, server.ip, server.protocol)
    }

    private fun failAttempt(
        attemptId: Long,
        message: String,
        serverName: String,
        countryCode: String,
        ip: String,
        protocol: String
    ) {
        if (attemptId != activeAttemptId) return
        timeoutJob?.cancel()
        reconnectTimeoutJob?.cancel()
        statsJob?.cancel()
        unregisterNetworkCallback()
        releaseWakeLock()
        if (hasConnectedInAttempt) {
            recordCurrentSession()
        }
        val eventsPart = eventTrail.toList().joinToString(" > ")
        val diagPart = synchronized(diagTrail) {
            diagTrail.takeLast(2).joinToString(" ; ")
        }.let { if (it.isNotBlank()) " | $it" else "" }
        updateState(
            VpnRuntimeState(
                status = VpnStatus.ERROR,
                activeServerName = serverName,
                activeCountryCode = countryCode,
                activeIp = ip,
                activeProtocol = protocol,
                errorMessage = "$message [v${com.myhelper.app.BuildConfig.VERSION_NAME}: $eventsPart$diagPart]"
            )
        )
        stopEngineOnly()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun resolveExitIp(attemptId: Long) {
        serviceScope.launch {
            delay(800L)
            if (attemptId != activeAttemptId || _state.value.status != VpnStatus.CONNECTED) return@launch
            val fetchedIp = runCatching {
                val req = Request.Builder().url("https://api.ipify.org").build()
                ipLookupClient.newCall(req).execute().use { res ->
                    if (res.isSuccessful) res.body?.string()?.trim().orEmpty() else ""
                }
            }.getOrDefault("")
            if (fetchedIp.isNotBlank() && attemptId == activeAttemptId && _state.value.status == VpnStatus.CONNECTED) {
                updateState(_state.value.copy(exitIp = fetchedIp))
            }
        }
    }

    private fun isBenignDiagnostic(line: String): Boolean {
        return line.contains("Client terminated", ignoreCase = true) ||
            line.contains("SSL Handshake", ignoreCase = true) ||
            line.contains("VERIFY OK", ignoreCase = true) ||
            line.contains("Session is ACTIVE", ignoreCase = true)
    }

    private fun formatVpnError(eventName: String, info: String, fallback: String?): String {
        val rawDetail = info.trim().ifBlank { lastNativeDiag.orEmpty() }.take(120)
        val detail = if (isBenignDiagnostic(rawDetail)) "" else rawDetail
        val suffix = if (detail.isNotEmpty()) " ($detail)" else ""
        return when (eventName) {
            "CONNECTION_TIMEOUT", "HANDSHAKE_TIMEOUT" ->
                "Connection timed out — server did not respond$suffix. Try another server or tap Refresh."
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
        reconnectTimeoutJob?.cancel()
        statsJob?.cancel()
        unregisterNetworkCallback()
        releaseWakeLock()
        if (hasConnectedInAttempt) {
            recordCurrentSession()
        }
        stopEngineOnly()
        updateState(VpnRuntimeState(status = VpnStatus.DISCONNECTED))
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

    private fun acquireWakeLock() {
        runCatching {
            val existing = wakeLock
            if (existing?.isHeld == true) return
            val pm = getSystemService(PowerManager::class.java) ?: return
            val wl = existing ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "myhelper:vpn").apply {
                setReferenceCounted(false)
            }
            wl.acquire(WAKE_LOCK_MAX_MS)
            wakeLock = wl
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
        }
    }

    private fun registerNetworkCallback() {
        if (networkCallbackRegistered) return
        runCatching {
            lastObservedNetwork = null
            lastNetworkReconnectAtMs = 0L
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            connectivityManager?.registerNetworkCallback(request, physicalNetworkCallback)
            networkCallbackRegistered = true
        }
    }

    private fun unregisterNetworkCallback() {
        if (!networkCallbackRegistered) return
        runCatching {
            connectivityManager?.unregisterNetworkCallback(physicalNetworkCallback)
        }
        networkCallbackRegistered = false
        lastObservedNetwork = null
    }

    private fun updateState(newState: VpnRuntimeState) {
        val prev = _state.value
        _state.value = newState
        val isActive = newState.status == VpnStatus.CONNECTED || newState.status == VpnStatus.CONNECTING
        vpnPrefs.vpnSessionActive = isActive
        if (newState.status == VpnStatus.CONNECTED && newState.activeServerName.isNotBlank()) {
            vpnPrefs.lastConnectedServerName = newState.activeServerName
        } else if (!isActive) {
            vpnPrefs.lastConnectedServerName = ""
        }
        if (prev.status != newState.status ||
            prev.statusMessage != newState.statusMessage ||
            prev.activeServerName != newState.activeServerName
        ) {
            VpnQuickTileService.requestSync(this)
        }
    }

    override fun onRevoke() {
        disconnectInternal()
        super.onRevoke()
    }

    override fun onDestroy() {
        timeoutJob?.cancel()
        reconnectTimeoutJob?.cancel()
        statsJob?.cancel()
        unregisterNetworkCallback()
        releaseWakeLock()
        stopEngineOnly()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun safeStartForeground(notification: android.app.Notification): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrDefault(false)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "VPN",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live VPN connection status and quick disconnect shortcut"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(text: String, connected: Boolean) {
        runCatching {
            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(NOTIFICATION_ID, buildNotification(text, connected))
        }
    }

    private fun buildNotification(text: String, connected: Boolean): android.app.Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("extra_open_tab", "Vpn")
        }
        val openPending = PendingIntent.getActivity(
            this,
            30,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = Intent(this@MyHelperVpnService, MyHelperVpnService::class.java).apply {
            action = ACTION_DISCONNECT
        }
        val stopPending = PendingIntent.getService(
            this@MyHelperVpnService,
            31,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(com.myhelper.app.R.drawable.ic_vpn_tile)
            .setContentTitle(if (connected) "VPN · Connected" else "VPN")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setShowWhen(connected)
            .setUsesChronometer(connected && sessionStartMs > 0L)
            .apply {
                if (connected && sessionStartMs > 0L) {
                    setWhen(sessionStartMs)
                }
            }
            .setContentIntent(openPending)
            .addAction(0, if (connected) "Disconnect" else "Cancel", stopPending)
            .build()
    }

    private fun parseQueueJson(raw: String): List<VpnServer> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val ovpn = o.optString("ovpnConfig")
                if (ovpn.isBlank()) null
                else VpnServer(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    countryName = o.optString("countryName"),
                    countryCode = o.optString("countryCode", "UN"),
                    ip = o.optString("ip"),
                    pingMs = o.optInt("pingMs", 0),
                    speedMbps = o.optInt("speedMbps", 0),
                    sessions = o.optInt("sessions", 0),
                    ovpnConfig = ovpn,
                    isImported = o.optBoolean("isImported", false),
                    protocol = o.optString("protocol", "UDP"),
                    port = o.optInt("port", 1194),
                    reachable = o.optBoolean("reachable", true),
                    username = o.optString("username", ""),
                    password = o.optString("password", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val CHANNEL_ID = "myhelper_vpn_channel"
        private const val NOTIFICATION_ID = 3001
        private const val PER_SERVER_FAILOVER_TIMEOUT_MS = 20_000L
        private const val SINGLE_SERVER_TIMEOUT_MS = 30_000L
        private const val RECONNECT_TIMEOUT_MS = 35_000L
        private const val WAKE_LOCK_MAX_MS = 12L * 60L * 60L * 1000L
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
        const val EXTRA_PROTOCOL = "extra_protocol"
        const val EXTRA_SERVER_QUEUE_JSON = "extra_server_queue_json"

        private val _state = MutableStateFlow(VpnRuntimeState())
        val state: StateFlow<VpnRuntimeState> = _state.asStateFlow()

        fun connect(context: Context, server: VpnServer) {
            connectQueue(context, listOf(server))
        }

        fun connectQueue(context: Context, queue: List<VpnServer>) {
            val first = queue.firstOrNull() ?: return
            val arr = JSONArray()
            queue.take(5).forEach { s ->
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("countryName", s.countryName)
                        put("countryCode", s.countryCode)
                        put("ip", s.ip)
                        put("pingMs", s.pingMs)
                        put("speedMbps", s.speedMbps)
                        put("sessions", s.sessions)
                        put("ovpnConfig", s.ovpnConfig)
                        put("isImported", s.isImported)
                        put("protocol", s.protocol)
                        put("port", s.port)
                        put("reachable", s.reachable)
                        put("username", s.username)
                        put("password", s.password)
                    }
                )
            }
            val intent = Intent(context, MyHelperVpnService::class.java).apply {
                action = ACTION_CONNECT
                putExtra(EXTRA_SERVER_NAME, first.name)
                putExtra(EXTRA_COUNTRY_CODE, first.countryCode)
                putExtra(EXTRA_SERVER_IP, first.ip)
                putExtra(EXTRA_OVPN_CONFIG, first.ovpnConfig)
                putExtra(EXTRA_PROTOCOL, first.protocol)
                putExtra(EXTRA_SERVER_QUEUE_JSON, arr.toString())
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
            val started = runCatching {
                context.startService(intent)
                true
            }.getOrDefault(false)
            if (!started) {
                VpnPreferences(context).apply {
                    vpnSessionActive = false
                    lastConnectedServerName = ""
                }
                _state.value = VpnRuntimeState(status = VpnStatus.DISCONNECTED)
                VpnQuickTileService.requestSync(context)
            }
        }
    }
}
