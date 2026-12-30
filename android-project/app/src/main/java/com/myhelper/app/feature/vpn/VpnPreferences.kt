package com.myhelper.app.feature.vpn

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class VpnPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("myhelper_vpn_prefs", Context.MODE_PRIVATE)

    var selectedServerId: String
        get() = prefs.getString("selected_server_id", "").orEmpty()
        set(value) = prefs.edit().putString("selected_server_id", value).apply()

    var autoFailover: Boolean
        get() = prefs.getBoolean("auto_failover", true)
        set(value) = prefs.edit().putBoolean("auto_failover", value).apply()

    var vpnSessionActive: Boolean
        get() = prefs.getBoolean("vpn_session_active", false)
        set(value) = prefs.edit().putBoolean("vpn_session_active", value).apply()

    var lastConnectedServerName: String
        get() = prefs.getString("last_connected_server_name", "").orEmpty()
        set(value) = prefs.edit().putString("last_connected_server_name", value).apply()

    var favoriteServerIds: Set<String>
        get() = prefs.getStringSet("favorite_server_ids", emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("favorite_server_ids", value).apply()

    var dnsPreset: DnsPreset
        get() {
            val raw = prefs.getString("dns_preset", DnsPreset.SYSTEM.name).orEmpty()
            return runCatching { DnsPreset.valueOf(raw) }.getOrDefault(DnsPreset.SYSTEM)
        }
        set(value) {
            prefs.edit().putString("dns_preset", value.name).apply()
            syncTunnelPolicy()
        }

    var customDns: String
        get() = prefs.getString("custom_dns", "1.1.1.1").orEmpty()
        set(value) {
            prefs.edit().putString("custom_dns", value.trim()).apply()
            syncTunnelPolicy()
        }

    var splitMode: SplitMode
        get() {
            val raw = prefs.getString("split_mode", SplitMode.ALL.name).orEmpty()
            return runCatching { SplitMode.valueOf(raw) }.getOrDefault(SplitMode.ALL)
        }
        set(value) {
            prefs.edit().putString("split_mode", value.name).apply()
            syncTunnelPolicy()
        }

    var excludedPackages: Set<String>
        get() = prefs.getStringSet("excluded_packages", emptySet())?.toSet() ?: emptySet()
        set(value) {
            prefs.edit().putStringSet("excluded_packages", value).apply()
            syncTunnelPolicy()
        }

    var totalBytesUsed: Long
        get() = prefs.getLong("total_bytes_used", 0L)
        set(value) = prefs.edit().putLong("total_bytes_used", value).apply()

    fun addSessionRecord(record: VpnSessionRecord) {
        totalBytesUsed += record.bytesUsed.coerceAtLeast(0L)
        val arr = JSONArray(prefs.getString("session_history", "[]"))
        val updated = JSONArray()
        updated.put(
            JSONObject().apply {
                put("serverName", record.serverName)
                put("countryCode", record.countryCode)
                put("startedAt", record.startedAt)
                put("durationSec", record.durationSec)
                put("bytesUsed", record.bytesUsed)
            }
        )
        for (i in 0 until arr.length().coerceAtMost(19)) {
            updated.put(arr.getJSONObject(i))
        }
        prefs.edit().putString("session_history", updated.toString()).apply()
    }

    fun getSessionHistory(): List<VpnSessionRecord> {
        val raw = prefs.getString("session_history", "[]").orEmpty()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                VpnSessionRecord(
                    serverName = o.optString("serverName"),
                    countryCode = o.optString("countryCode", "UN"),
                    startedAt = o.optLong("startedAt", 0L),
                    durationSec = o.optLong("durationSec", 0L),
                    bytesUsed = o.optLong("bytesUsed", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun clearHistory() {
        prefs.edit()
            .putLong("total_bytes_used", 0L)
            .putString("session_history", "[]")
            .apply()
    }

    fun syncTunnelPolicy() {
        TunnelPolicy.splitMode = SplitMode.ALL
        TunnelPolicy.splitPackages = emptySet()
        TunnelPolicy.dnsServers = when (dnsPreset) {
            DnsPreset.SYSTEM -> emptyList()
            DnsPreset.CUSTOM -> {
                customDns.split(',', ' ')
                    .map { it.trim() }
                    .filter { TunConfigValidation.isValidDnsServer(it) }
            }
            else -> dnsPreset.servers
        }
    }
}
