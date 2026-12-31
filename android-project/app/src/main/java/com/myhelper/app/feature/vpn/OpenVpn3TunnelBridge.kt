package com.myhelper.app.feature.vpn

import android.app.PendingIntent
import android.content.Intent
import android.net.IpPrefix
import android.net.VpnService
import android.os.Build
import android.util.Log
import com.myhelper.app.BuildConfig
import com.myhelper.app.MainActivity
import java.net.InetAddress

internal class OpenVpn3TunnelBridge(
    private val service: VpnService,
    private val onEvent: (name: String, info: String, error: Boolean, fatal: Boolean) -> Unit,
    private val onLog: (line: String) -> Unit = {},
) {
    private var builder: VpnService.Builder? = null
    private var hasIpv4Addr = false
    private var hasIpv6Addr = false
    private var hasDns = false

    fun tunBuilderNew(): Boolean = runCatching {
        builder = service.Builder().apply {
            val configureIntent = Intent(service, MainActivity::class.java)
            setConfigureIntent(
                PendingIntent.getActivity(
                    service,
                    0,
                    configureIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            applySplitTunnel(this)
        }
        hasIpv4Addr = false
        hasIpv6Addr = false
        hasDns = false
        true
    }.getOrDefault(false)

    private fun applySplitTunnel(target: VpnService.Builder) {
        if (TunnelPolicy.splitMode == SplitMode.ALL) return
        val packages = TunnelPolicy.splitPackages
        if (packages.isEmpty()) return
        val expanded = linkedSetOf<String>()
        packages.forEach { pkg ->
            expanded += pkg
            runCatching {
                val uid = service.packageManager.getApplicationInfo(pkg, 0).uid
                service.packageManager.getPackagesForUid(uid)?.let { expanded += it }
            }
        }
        expanded.forEach { pkg ->
            if (pkg == service.packageName) return@forEach
            runCatching { target.addDisallowedApplication(pkg) }
        }
    }

    fun tunBuilderSetLayer(layer: Int): Boolean = layer == 3

    fun tunBuilderSetRemoteAddress(@Suppress("UNUSED_PARAMETER") address: String, @Suppress("UNUSED_PARAMETER") ipv6: Boolean): Boolean = true

    fun tunBuilderAddAddress(
        address: String,
        prefix: Int,
        @Suppress("UNUSED_PARAMETER") gateway: String,
        ipv6: Boolean,
        @Suppress("UNUSED_PARAMETER") net30: Boolean,
    ): Boolean {
        if (!TunConfigValidation.isValidAddress(address, prefix, ipv6)) return false
        val current = builder ?: return false
        return runCatching {
            current.addAddress(address, prefix)
            if (ipv6) hasIpv6Addr = true else hasIpv4Addr = true
            true
        }.getOrDefault(false)
    }

    fun tunBuilderSetRouteMetricDefault(@Suppress("UNUSED_PARAMETER") metric: Int): Boolean = true

    private fun maskIpv4(address: String, prefix: Int): String {
        return try {
            val parts = address.split('.').map { it.toInt() }
            if (parts.size != 4) return address
            var ip = 0L
            for (p in parts) {
                ip = (ip shl 8) or (p.toLong() and 0xFF)
            }
            val mask = if (prefix <= 0) 0L else (-1L shl (32 - prefix)) and 0xFFFFFFFFL
            val net = ip and mask
            "${(net shr 24) and 0xFF}.${(net shr 16) and 0xFF}.${(net shr 8) and 0xFF}.${net and 0xFF}"
        } catch (_: Throwable) {
            address
        }
    }

    fun tunBuilderAddRoute(address: String, prefix: Int, @Suppress("UNUSED_PARAMETER") metric: Int, ipv6: Boolean): Boolean {
        if (!TunConfigValidation.isValidAddress(address, prefix, ipv6)) return true
        val current = builder ?: return false
        if (ipv6 && !hasIpv6Addr) return true
        val targetAddress = if (!ipv6) maskIpv4(address, prefix) else address
        runCatching {
            current.addRoute(targetAddress, prefix)
        }
        return true
    }

    fun tunBuilderRerouteGateway(ipv4: Boolean, ipv6: Boolean, @Suppress("UNUSED_PARAMETER") flags: Int): Boolean {
        val current = builder ?: return false
        if (!ipv4 && !ipv6) return true
        var addedAny = false
        if (ipv4) {
            addedAny = runCatching {
                current.addRoute("0.0.0.0", 0)
                true
            }.getOrDefault(false) || addedAny
        }
        if (ipv6 && hasIpv6Addr) {
            addedAny = runCatching {
                current.addRoute("::", 0)
                true
            }.getOrDefault(false) || addedAny
        }
        return addedAny || ipv6
    }

    fun tunBuilderExcludeRoute(address: String, prefix: Int, @Suppress("UNUSED_PARAMETER") metric: Int, ipv6: Boolean): Boolean {
        // Older Android versions rely on protectSocket() for loop avoidance; don't abort tunnel setup
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        if (!TunConfigValidation.isValidAddress(address, prefix, ipv6)) return true
        val current = builder ?: return false
        runCatching {
            current.excludeRoute(IpPrefix(InetAddress.getByName(address), prefix))
        }
        return true
    }

    fun tunBuilderSetDnsOptions(servers: Array<String>, searchDomains: Array<String>): Boolean {
        val current = builder ?: return false
        val override = TunnelPolicy.dnsServers
        // Keep server-pushed DNS (including tunnel-internal 10.x relays like VPNGate) first,
        // and add reliable public fallbacks so DNS works even if one resolver drops queries.
        val validPushed = servers.filter {
            TunConfigValidation.isValidDnsServer(it) &&
                if (TunConfigValidation.isIpv6(it)) hasIpv6Addr else hasIpv4Addr
        }
        val requested = when {
            override.isNotEmpty() -> override
            validPushed.isNotEmpty() -> {
                val fallbacks = if (hasIpv4Addr) listOf("8.8.8.8", "1.1.1.1") else listOf("2001:4860:4860::8888", "2606:4700:4700::1111")
                (validPushed + fallbacks).distinct().take(3)
            }
            else -> listOf("8.8.8.8", "1.1.1.1")
        }
        var valid = requested.filter { server ->
            TunConfigValidation.isValidDnsServer(server) &&
                if (TunConfigValidation.isIpv6(server)) hasIpv6Addr else hasIpv4Addr
        }
        if (valid.isEmpty()) {
            valid = when {
                hasIpv4Addr -> listOf("8.8.8.8", "1.1.1.1")
                hasIpv6Addr -> listOf("2001:4860:4860::8888", "2606:4700:4700::1111")
                else -> return true
            }
        }

        return runCatching {
            valid.forEach { current.addDnsServer(it) }
            searchDomains.forEach { domain ->
                if (domain.isNotBlank()) current.addSearchDomain(domain)
            }
            hasDns = true
            true
        }.getOrDefault(false)
    }

    fun tunBuilderSetMtu(mtu: Int): Boolean {
        val current = builder ?: return false
        // Clamp to 1320 to prevent PMTUD blackholes over mobile 4G/LTE GTP-U/CGNAT links
        val clamped = mtu.coerceIn(1280, 1320)
        return runCatching {
            current.setMtu(clamped)
            true
        }.getOrDefault(true)
    }

    fun tunBuilderSetSessionName(name: String): Boolean {
        val current = builder ?: return false
        return runCatching {
            current.setSession(TunConfigValidation.sanitizeSessionName(name))
            true
        }.getOrDefault(false)
    }

    fun tunBuilderSetAllowFamily(family: Int, @Suppress("UNUSED_PARAMETER") allow: Boolean): Boolean =
        family == AF_INET || family == AF_INET6

    fun tunBuilderSetAllowLocalDns(@Suppress("UNUSED_PARAMETER") allow: Boolean): Boolean = true

    fun tunBuilderEstablish(): Int {
        val current = builder ?: run {
            onEvent("TUN_ERROR", "VPN tunnel builder is not initialized.", true, true)
            return -1
        }
        if (!hasIpv4Addr && !hasIpv6Addr) {
            onEvent("TUN_ERROR", "Server did not assign a valid IP address.", true, true)
            return -1
        }
        if (!hasDns) {
            runCatching {
                when {
                    hasIpv4Addr -> {
                        current.addDnsServer("1.1.1.1")
                        hasDns = true
                    }
                    hasIpv6Addr -> {
                        current.addDnsServer("2606:4700:4700::1111")
                        hasDns = true
                    }
                }
            }
        }
        return try {
            val pfd = current.establish()
            if (pfd == null) {
                onEvent(
                    "TUN_ERROR",
                    "Android did not allow creating the VPN interface. Grant VPN permission or disable other active VPNs.",
                    true,
                    true,
                )
                return -1
            }
            try {
                pfd.detachFd()
            } catch (t: Throwable) {
                runCatching { pfd.close() }
                onEvent("TUN_ERROR", t.message ?: "Failed to attach VPN tunnel descriptor.", true, true)
                -1
            }
        } catch (t: Throwable) {
            onEvent("TUN_ERROR", t.message ?: "Failed to establish VPN tunnel.", true, true)
            -1
        }
    }

    fun tunBuilderPersist(): Boolean = false
    fun tunBuilderGetLocalNetworks(@Suppress("UNUSED_PARAMETER") ipv6: Boolean): Array<String> = emptyArray()
    fun tunBuilderEstablishLite() = Unit

    fun tunBuilderTeardown(@Suppress("UNUSED_PARAMETER") disconnect: Boolean) {
        builder = null
        hasIpv4Addr = false
        hasIpv6Addr = false
        hasDns = false
    }

    fun protectSocket(fd: Int): Boolean = runCatching { service.protect(fd) }.getOrDefault(false)

    fun onNativeEvent(name: String, info: String, error: Boolean, fatal: Boolean) {
        if (BuildConfig.DEBUG) {
            Log.i("MyHelperVpnEngine", "event=$name error=$error fatal=$fatal")
        }
        onEvent(name, info, error, fatal)
    }

    fun onNativeLog(line: String) {
        if (BuildConfig.DEBUG) {
            Log.i("MyHelperVpnEngineLog", line)
        }
        onLog(line)
    }

    private companion object {
        const val AF_INET = 2
        const val AF_INET6 = 10
    }
}
