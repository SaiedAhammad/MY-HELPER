package com.myhelper.app.feature.vpn

internal data class OvpnEndpointInfo(
    val host: String,
    val port: Int,
    val protocol: String
)

internal object OpenVpnProfileCompat {
    private const val TLS_CIPHERSUITES = "tls-ciphersuites"
    private const val TLS_CIPHER = "tls-cipher"
    private const val DATA_CIPHERS = "data-ciphers"
    private const val DATA_CIPHERS_FALLBACK = "data-ciphers-fallback"
    private const val SERVER_POLL_TIMEOUT = "server-poll-timeout"
    private const val CONNECT_RETRY_MAX = "connect-retry-max"
    private const val DEFAULT_DATA_CIPHERS =
        "AES-256-GCM:AES-128-GCM:CHACHA20-POLY1305:AES-128-CBC:AES-256-CBC:BF-CBC"

    private val TLS_1_3_SUITE_NAMES = mapOf(
        "TLS_AES_256_GCM_SHA384" to "TLS1-3-AES-256-GCM-SHA384",
        "TLS_AES_128_GCM_SHA256" to "TLS1-3-AES-128-GCM-SHA256",
        "TLS_CHACHA20_POLY1305_SHA256" to "TLS1-3-CHACHA20-POLY1305-SHA256",
        "TLS_AES_128_CCM_SHA256" to "TLS1-3-AES-128-CCM-SHA256",
        "TLS_AES_128_CCM_8_SHA256" to "TLS1-3-AES-128-CCM-8-SHA256",
    )

    private val DESKTOP_ONLY_DIRECTIVES = setOf(
        "block-outside-dns",
        "register-dns",
        "route-method",
        "route-delay",
        "script-security",
        "up",
        "down",
        "ip-win32",
        "dhcp-option-windows",
        "windows-driver",
        "fast-io",
        "setenv"
    )

    private val WHITESPACE = Regex("\\s+")

    fun extractEndpointInfo(profile: String): OvpnEndpointInfo {
        var host = ""
        var port = 1194
        var protocol = "UDP"
        val lines = topLevelLines(profile)
        for ((dir, trimmed) in lines) {
            if (dir == "proto") {
                val p = trimmed.substringAfter(' ', "").trim().uppercase()
                if (p.startsWith("TCP")) protocol = "TCP"
                else if (p.startsWith("UDP")) protocol = "UDP"
            } else if (dir == "remote" && host.isEmpty()) {
                val parts = trimmed.split(WHITESPACE)
                host = parts.getOrNull(1).orEmpty()
                port = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it in 1..65535 } ?: port
                val inlineProto = parts.getOrNull(3)?.uppercase()
                if (inlineProto?.startsWith("TCP") == true) protocol = "TCP"
                else if (inlineProto?.startsWith("UDP") == true) protocol = "UDP"
            }
        }
        return OvpnEndpointInfo(host = host, port = port, protocol = protocol)
    }

    fun normalize(profile: String): String {
        if (profile.isEmpty()) return profile
        val lines = profile.split("\n")
        val directives = topLevelDirectives(lines)
        val suites = LinkedHashSet<String>()
        var hasDataCiphers = false
        var hasDataCiphersFallback = false
        var hasServerPollTimeout = false
        var hasConnectRetryMax = false
        var legacyCipher: String? = null

        lines.forEachIndexed { index, line ->
            val dir = directives[index]
            when (dir) {
                TLS_CIPHERSUITES -> suites.addAll(parseSuites(line.trim().substringAfter(' ', "")))
                DATA_CIPHERS -> hasDataCiphers = true
                DATA_CIPHERS_FALLBACK -> hasDataCiphersFallback = true
                SERVER_POLL_TIMEOUT -> hasServerPollTimeout = true
                CONNECT_RETRY_MAX -> hasConnectRetryMax = true
                "cipher" -> legacyCipher = line.trim().substringAfter(' ', "").trim().takeIf { it.isNotEmpty() }
            }
        }

        val lineEnding = if (profile.contains("\r\n")) "\r" else ""
        var mergedIntoExisting = false
        val kept = ArrayList<String>(lines.size + 6)

        lines.forEachIndexed { index, line ->
            val dir = directives[index]
            when {
                dir == TLS_CIPHERSUITES -> Unit
                dir in DESKTOP_ONLY_DIRECTIVES -> Unit
                dir == "dev" && line.trim().lowercase().startsWith("dev tun") -> {
                    kept.add("dev tun$lineEnding")
                }
                dir == "resolv-retry" && line.trim().lowercase().endsWith("infinite") -> {
                    kept.add("resolv-retry 1$lineEnding")
                }
                dir == "connect-retry" -> {
                    kept.add("connect-retry 1 2$lineEnding")
                }
                dir == "redirect-gateway" && line.trim().equals("redirect-gateway", ignoreCase = true) -> {
                    kept.add("redirect-gateway def1$lineEnding")
                }
                dir == TLS_CIPHER && suites.isNotEmpty() && !mergedIntoExisting -> {
                    mergedIntoExisting = true
                    val existing = line.trim().substringAfter(' ', "").trim()
                    val merged = (suites + existing.split(':'))
                        .map(String::trim)
                        .filter { it.isNotEmpty() }
                        .distinct()
                    kept.add("$TLS_CIPHER ${merged.joinToString(":")}$lineEnding")
                }
                else -> kept.add(line)
            }
        }

        if (suites.isNotEmpty() && !mergedIntoExisting) {
            kept.add("$TLS_CIPHER ${suites.joinToString(":")}$lineEnding")
        }
        if (!hasDataCiphers) {
            val combined = if (legacyCipher != null && !DEFAULT_DATA_CIPHERS.contains(legacyCipher!!, ignoreCase = true)) {
                "$legacyCipher:$DEFAULT_DATA_CIPHERS"
            } else {
                DEFAULT_DATA_CIPHERS
            }
            kept.add("$DATA_CIPHERS $combined$lineEnding")
        }
        if (!hasDataCiphersFallback) {
            kept.add("$DATA_CIPHERS_FALLBACK ${legacyCipher ?: "AES-128-CBC"}$lineEnding")
        }
        if (!hasServerPollTimeout) {
            kept.add("$SERVER_POLL_TIMEOUT 15$lineEnding")
        }
        if (!hasConnectRetryMax) {
            kept.add("$CONNECT_RETRY_MAX 1$lineEnding")
        }

        return kept.joinToString("\n")
    }

    private fun topLevelLines(profile: String): List<Pair<String, String>> {
        val lines = profile.split("\n")
        val directives = topLevelDirectives(lines)
        val out = ArrayList<Pair<String, String>>()
        lines.forEachIndexed { index, line ->
            val dir = directives[index] ?: return@forEachIndexed
            out.add(dir to line.trim())
        }
        return out
    }

    private fun topLevelDirectives(lines: List<String>): Array<String?> {
        val directives = arrayOfNulls<String>(lines.size)
        var block: String? = null
        lines.forEachIndexed { index, line ->
            val trimmed = line.trim()
            val lower = trimmed.lowercase()
            if (block != null) {
                if (lower == "</$block>") block = null
                return@forEachIndexed
            }
            if (lower.startsWith("<") && lower.endsWith(">") && !lower.startsWith("</")) {
                block = lower.removePrefix("<").removeSuffix(">")
                return@forEachIndexed
            }
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith(";")) {
                return@forEachIndexed
            }
            directives[index] = lower.split(WHITESPACE, limit = 2).first()
        }
        return directives
    }

    private fun parseSuites(value: String): List<String> =
        value.split(':')
            .map(String::trim)
            .filter { it.isNotEmpty() }
            .map { TLS_1_3_SUITE_NAMES[it] ?: it }
}
