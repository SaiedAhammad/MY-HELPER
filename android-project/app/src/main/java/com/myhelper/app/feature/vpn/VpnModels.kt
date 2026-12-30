package com.myhelper.app.feature.vpn

enum class VpnStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

enum class SplitMode {
    ALL,
    EXCLUDE
}

enum class DnsPreset(val label: String, val servers: List<String>) {
    SYSTEM("System DNS", emptyList()),
    CLOUDFLARE("Cloudflare (1.1.1.1)", listOf("1.1.1.1", "1.0.0.1")),
    GOOGLE("Google (8.8.8.8)", listOf("8.8.8.8", "8.8.4.4")),
    ADGUARD("AdGuard Ad-Block", listOf("94.140.14.14", "94.140.15.15")),
    CUSTOM("Custom DNS", emptyList())
}

data class VpnServer(
    val id: String,
    val name: String,
    val countryName: String,
    val countryCode: String,
    val ip: String,
    val pingMs: Int,
    val speedMbps: Int,
    val sessions: Int,
    val ovpnConfig: String,
    val isImported: Boolean = false,
    val protocol: String = "UDP",
    val port: Int = 1194,
    val reachable: Boolean = true,
    val username: String = "",
    val password: String = ""
)

data class VpnSessionRecord(
    val serverName: String,
    val countryCode: String,
    val startedAt: Long,
    val durationSec: Long,
    val bytesUsed: Long
)

data class SpeedTestResult(
    val pingMs: Int,
    val downloadMbps: Double,
    val testedAt: Long
)

data class VpnRuntimeState(
    val status: VpnStatus = VpnStatus.DISCONNECTED,
    val activeServerName: String = "",
    val activeCountryCode: String = "",
    val activeIp: String = "",
    val exitIp: String = "",
    val activeProtocol: String = "UDP",
    val statusMessage: String = "",
    val failoverAttempt: Int = 0,
    val failoverTotal: Int = 0,
    val connectedAtMs: Long = 0L,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val rxBps: Long = 0L,
    val txBps: Long = 0L,
    val errorMessage: String? = null
)

object TunnelPolicy {
    @Volatile
    var splitMode: SplitMode = SplitMode.ALL

    @Volatile
    var splitPackages: Set<String> = emptySet()

    @Volatile
    var dnsServers: List<String> = emptyList()
}

fun countryCodeToFlag(code: String): String {
    val clean = code.uppercase().filter { it in 'A'..'Z' }.take(2)
    if (clean.length != 2) return "🌐"
    val first = Character.codePointAt(clean, 0) - 'A'.code + 0x1F1E6
    val second = Character.codePointAt(clean, 1) - 'A'.code + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}
