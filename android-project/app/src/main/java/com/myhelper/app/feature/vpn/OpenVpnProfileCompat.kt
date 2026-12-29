package com.myhelper.app.feature.vpn

internal object OpenVpnProfileCompat {
    private const val TLS_CIPHERSUITES = "tls-ciphersuites"
    private const val TLS_CIPHER = "tls-cipher"

    private val TLS_1_3_SUITE_NAMES = mapOf(
        "TLS_AES_256_GCM_SHA384" to "TLS1-3-AES-256-GCM-SHA384",
        "TLS_AES_128_GCM_SHA256" to "TLS1-3-AES-128-GCM-SHA256",
        "TLS_CHACHA20_POLY1305_SHA256" to "TLS1-3-CHACHA20-POLY1305-SHA256",
        "TLS_AES_128_CCM_SHA256" to "TLS1-3-AES-128-CCM-SHA256",
        "TLS_AES_128_CCM_8_SHA256" to "TLS1-3-AES-128-CCM-8-SHA256",
    )
    private val WHITESPACE = Regex("\\s+")

    fun normalize(profile: String): String {
        if (profile.isEmpty()) return profile
        val lines = profile.split("\n")
        val directives = topLevelDirectives(lines)
        val suites = LinkedHashSet<String>()
        lines.forEachIndexed { index, line ->
            if (directives[index] == TLS_CIPHERSUITES) {
                suites.addAll(parseSuites(line.trim().substringAfter(' ', "")))
            }
        }

        // Remove unsupported/no-op legacy warnings for mbed TLS OpenVPN 3 compatibility
        val lineEnding = if (profile.contains("\r\n")) "\r" else ""
        var mergedIntoExisting = false
        val kept = ArrayList<String>(lines.size)

        lines.forEachIndexed { index, line ->
            val dir = directives[index]
            when {
                dir == TLS_CIPHERSUITES -> Unit
                dir == "resolv-retry" && line.trim().lowercase().endsWith("infinite") -> {
                    kept.add("resolv-retry 3$lineEnding")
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
        return kept.joinToString("\n")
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
