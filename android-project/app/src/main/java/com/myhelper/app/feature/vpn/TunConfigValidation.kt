package com.myhelper.app.feature.vpn

import java.net.Inet6Address
import java.net.InetAddress

internal object TunConfigValidation {
    private val ipv4Pattern = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    fun isIpv4(value: String): Boolean {
        if (!ipv4Pattern.matches(value)) return false
        return value.split('.').all { part ->
            part.isNotEmpty() && part.length <= 3 && part.toIntOrNull()?.let { it in 0..255 } == true
        }
    }

    fun isIpv6(value: String): Boolean {
        if (!value.contains(':')) return false
        return try {
            InetAddress.getByName(value) is Inet6Address
        } catch (_: Exception) {
            false
        }
    }

    fun isValidAddress(value: String, prefix: Int, ipv6: Boolean): Boolean {
        val max = if (ipv6) 128 else 32
        if (prefix !in 0..max) return false
        return if (ipv6) isIpv6(value) else isIpv4(value)
    }

    fun isValidMtu(mtu: Int): Boolean = mtu in 576..9000

    fun sanitizeSessionName(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "VPN"
        return trimmed.take(80)
    }

    fun isValidDnsServer(value: String): Boolean = isIpv4(value) || isIpv6(value)

    fun isPublicRoutableDns(value: String): Boolean {
        if (!isValidDnsServer(value)) return false
        return try {
            val addr = InetAddress.getByName(value)
            !addr.isAnyLocalAddress &&
                !addr.isLoopbackAddress &&
                !addr.isLinkLocalAddress &&
                !addr.isSiteLocalAddress &&
                !addr.isMulticastAddress &&
                !isCgnatOrUniqueLocal(addr)
        } catch (_: Exception) {
            false
        }
    }

    private fun isCgnatOrUniqueLocal(addr: InetAddress): Boolean {
        val bytes = addr.address
        if (bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            // RFC 6598 100.64.0.0/10 carrier-grade NAT
            if (b0 == 100 && b1 in 64..127) return true
            // 0.0.0.0/8
            if (b0 == 0) return true
        } else if (bytes.size == 16) {
            val b0 = bytes[0].toInt() and 0xFF
            // fc00::/7 unique local IPv6
            if ((b0 and 0xFE) == 0xFC) return true
        }
        return false
    }
}

