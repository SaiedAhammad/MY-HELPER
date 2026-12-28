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
) {
    private var builder: VpnService.Builder? = null
    private var hasIpv4 = false
    private var hasIpv6 = false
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
        hasIpv4 = false
        hasIpv6 = false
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

    fun tunBuilderSetRemoteAddress(address: String, ipv6: Boolean): Boolean =
        if (ipv6) TunConfigValidation.isIpv6(address) else TunConfigValidation.isIpv4(address)

    fun tunBuilderAddAddress(
        address: String,
        prefix: Int,
        @Suppress("UNUSED_PARAMETER") gateway: String,
        ipv6: Boolean,
        net30: Boolean,
    ): Boolean {
        if (net30) return false
        if (!TunConfigValidation.isValidAddress(address, prefix, ipv6)) return false
        val current = builder ?: return false
        return runCatching {
            current.addAddress(address, prefix)
            if (ipv6) hasIpv6 = true else hasIpv4 = true
            true
        }.getOrDefault(false)
    }

    fun tunBuilderSetRouteMetricDefault(@Suppress("UNUSED_PARAMETER") metric: Int): Boolean = true

    fun tunBuilderAddRoute(address: String, prefix: Int, @Suppress("UNUSED_PARAMETER") metric: Int, ipv6: Boolean): Boolean {
        if (!TunConfigValidation.isValidAddress(address, prefix, ipv6)) return false
        val current = builder ?: return false
        return runCatching {
            current.addRoute(address, prefix)
            if (ipv6) hasIpv6 = true else hasIpv4 = true
            true
        }.getOrDefault(false)
    }

    fun tunBuilderRerouteGateway(ipv4: Boolean, ipv6: Boolean, @Suppress("UNUSED_PARAMETER") flags: Int): Boolean {
        val current = builder ?: return false
        if (!ipv4 && !ipv6) return true
        return runCatching {
            if (ipv4) {
                current.addRoute("0.0.0.0", 0)
                hasIpv4 = true
            }
            if (ipv6) {
                current.addRoute("::", 0)
                hasIpv6 = true
            }
            true
        }.getOrDefault(false)
    }

    fun tunBuilderExcludeRoute(address: String, prefix: Int, @Suppress("UNUSED_PARAMETER") metric: Int, ipv6: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (!TunConfigValidation.isValidAddress(address, prefix, ipv6)) return false
        val current = builder ?: return false
        return runCatching {
            current.excludeRoute(IpPrefix(InetAddress.getByName(address), prefix))
            true
        }.getOrDefault(false)
    }

    fun tunBuilderSetDnsOptions(servers: Array<String>, searchDomains: Array<String>): Boolean {
        val current = builder ?: return false
        val override = TunnelPolicy.dnsServers
        // Many public VPNGate configs omit pushed DNS; default to Cloudflare if none provided
        val effective = when {
            override.isNotEmpty() -> override
            servers.isNotEmpty() -> servers.toList()
            else -> listOf("1.1.1.1", "8.8.8.8")
        }
        val valid = effective.filter { server ->
            TunConfigValidation.isValidDnsServer(server) &&
                if (TunConfigValidation.isIpv6(server)) hasIpv6 else hasIpv4
        }
        if (valid.isEmpty()) return false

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
        if (!TunConfigValidation.isValidMtu(mtu)) return false
        val current = builder ?: return false
        return runCatching {
            current.setMtu(mtu)
            true
        }.getOrDefault(false)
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
        val current = builder ?: return -1
        if (!hasDns && hasIpv4) {
            runCatching {
                current.addDnsServer("1.1.1.1")
                hasDns = true
            }
        }
        if (!hasDns) return -1
        return runCatching {
            val pfd = current.establish() ?: return -1
            try {
                pfd.detachFd()
            } catch (_: Throwable) {
                runCatching { pfd.close() }
                -1
            }
        }.getOrDefault(-1)
    }

    fun tunBuilderPersist(): Boolean = false
    fun tunBuilderGetLocalNetworks(@Suppress("UNUSED_PARAMETER") ipv6: Boolean): Array<String> = emptyArray()
    fun tunBuilderEstablishLite() = Unit

    fun tunBuilderTeardown(@Suppress("UNUSED_PARAMETER") disconnect: Boolean) {
        builder = null
        hasIpv4 = false
        hasIpv6 = false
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
    }

    private companion object {
        const val AF_INET = 2
        const val AF_INET6 = 10
    }
}
