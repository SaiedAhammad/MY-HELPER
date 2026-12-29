package com.myhelper.app.feature.vpn

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object VpnGateRepository {
    private val VPNGATE_API_URLS = listOf(
        "https://www.vpngate.net/api/iphone/",
        "http://www.vpngate.net/api/iphone/"
    )
    private const val KEYSTORE_ALIAS = "myhelper_vpn_profiles_key"
    private const val CACHE_FILE = "vpn_servers_cache.enc"
    private const val IMPORTED_FILE = "vpn_imported_profiles.enc"
    private const val MAX_SERVERS = 40
    private const val MAX_PROBE_CANDIDATES = 48
    private const val TCP_PROBE_TIMEOUT_MS = 1600

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchLiveServers(context: Context): Result<List<VpnServer>> = withContext(Dispatchers.IO) {
        runCatching {
            var body = ""
            var lastErr: Throwable? = null
            for (url in VPNGATE_API_URLS) {
                val res = runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", "MyHelper/2.0")
                        .build()
                    client.newCall(req).execute().use { response ->
                        if (!response.isSuccessful) error("HTTP ${response.code}")
                        response.body?.string().orEmpty()
                    }
                }
                if (res.isSuccess && res.getOrNull()?.contains("*vpn_servers") == true) {
                    body = res.getOrThrow()
                    break
                } else {
                    lastErr = res.exceptionOrNull()
                }
            }
            if (body.isBlank()) {
                throw lastErr ?: IllegalStateException("Could not reach VPNGate directory.")
            }

            val candidates = parseVpnGateCsv(body)
            if (candidates.isEmpty()) error("No public servers available right now.")

            val probed = probeReachability(candidates)
            saveEncryptedServers(context, CACHE_FILE, probed)
            probed
        }
    }

    fun loadCachedServers(context: Context): List<VpnServer> =
        loadEncryptedServers(context, CACHE_FILE)

    fun loadImportedProfiles(context: Context): List<VpnServer> =
        loadEncryptedServers(context, IMPORTED_FILE)

    fun addImportedProfile(context: Context, name: String, rawOvpn: String): Result<VpnServer> =
        runCatching {
            val trimmed = rawOvpn.trim()
            require(trimmed.length in 64..(512 * 1024)) { "Invalid .ovpn file size." }
            require(trimmed.contains("remote ") && trimmed.contains("<ca>")) {
                "Profile must contain a server remote address and inline <ca> certificate."
            }
            require(!Regex("^\\s*auth-user-pass\\b", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE)).containsMatchIn(trimmed)) {
                "Username/password .ovpn profiles are not supported yet. Use certificate-based .ovpn profiles."
            }

            val info = OpenVpnProfileCompat.extractEndpointInfo(trimmed)
            val server = VpnServer(
                id = "imp_${UUID.randomUUID()}",
                name = name.removeSuffix(".ovpn").trim().ifBlank { "Imported Profile" }.take(60),
                countryName = "Custom Profile",
                countryCode = "UN",
                ip = info.host.ifBlank { "Custom" },
                pingMs = 0,
                speedMbps = 0,
                sessions = 0,
                ovpnConfig = trimmed,
                isImported = true,
                protocol = info.protocol,
                port = info.port,
                reachable = true
            )
            val existing = loadImportedProfiles(context).toMutableList()
            existing.add(0, server)
            saveEncryptedServers(context, IMPORTED_FILE, existing)
            server
        }

    fun removeImportedProfile(context: Context, id: String) {
        val updated = loadImportedProfiles(context).filterNot { it.id == id }
        saveEncryptedServers(context, IMPORTED_FILE, updated)
    }

    fun buildFailoverQueue(
        preferred: VpnServer?,
        allServers: List<VpnServer>,
        maxCount: Int = 5
    ): List<VpnServer> {
        val result = ArrayList<VpnServer>(maxCount)
        val seen = HashSet<String>()
        if (preferred != null) {
            result.add(preferred)
            seen.add(preferred.id)
        }
        // Only auto-failover onto public relays if preferred isn't an imported custom config or if user has other public servers
        if (preferred?.isImported == true) {
            return result
        }
        val rankedBackups = allServers
            .asSequence()
            .filter { !it.isImported && it.id !in seen }
            .sortedWith(
                compareByDescending<VpnServer> { it.reachable }
                    .thenByDescending { it.protocol == "TCP" } // TCP relays bypass UDP carrier drops
                    .thenBy { it.pingMs }
                    .thenByDescending { it.speedMbps }
            )
        for (candidate in rankedBackups) {
            if (result.size >= maxCount) break
            result.add(candidate)
            seen.add(candidate.id)
        }
        return result
    }

    private suspend fun probeReachability(candidates: List<VpnServer>): List<VpnServer> = coroutineScope {
        val top = candidates.take(MAX_PROBE_CANDIDATES)
        val probed = top.map { server ->
            async(Dispatchers.IO) {
                val rtt = probeTcpPort(server.ip, server.port, TCP_PROBE_TIMEOUT_MS)
                if (rtt != null) {
                    server.copy(pingMs = rtt.coerceIn(1, 999), reachable = true)
                } else if (server.protocol == "UDP") {
                    // For UDP relays, probe common OpenVPN/HTTPS port or ICMP proxy check on host:443/80 to verify host is alive
                    val hostAlive = probeTcpPort(server.ip, 443, 1100) ?: probeTcpPort(server.ip, 995, 1100)
                    server.copy(
                        pingMs = (hostAlive ?: server.pingMs).coerceIn(1, 999),
                        reachable = hostAlive != null
                    )
                } else {
                    server.copy(reachable = false)
                }
            }
        }.awaitAll()

        val sorted = probed.sortedWith(
            compareByDescending<VpnServer> { it.reachable }
                .thenBy { it.pingMs }
                .thenByDescending { it.speedMbps }
        )
        val reachableOnly = sorted.filter { it.reachable }
        // Keep diverse countries and up to MAX_SERVERS, prioritizing reachable relays
        val pool = if (reachableOnly.size >= 5) reachableOnly else sorted
        val selected = LinkedHashMap<String, VpnServer>()
        for ((_, countryGroup) in pool.groupBy { it.countryCode }) {
            for (srv in countryGroup.take(3)) {
                if (selected.size >= MAX_SERVERS) break
                selected[srv.id] = srv
            }
        }
        for (srv in pool) {
            if (selected.size >= MAX_SERVERS) break
            selected.putIfAbsent(srv.id, srv)
        }
        selected.values.toList()
    }

    private fun probeTcpPort(host: String, port: Int, timeoutMs: Int): Int? {
        if (host.isBlank() || port !in 1..65535) return null
        return runCatching {
            val start = System.currentTimeMillis()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            (System.currentTimeMillis() - start).toInt().coerceAtLeast(1)
        }.getOrNull()
    }

    private fun parseVpnGateCsv(csv: String): List<VpnServer> {
        val lines = csv.lineSequence()
            .filter { it.isNotBlank() && !it.startsWith("*") && !it.startsWith("#") }
            .toList()

        val candidates = ArrayList<VpnServer>()
        for (line in lines) {
            val parts = line.split(',')
            if (parts.size < 15) continue
            val hostName = parts[0].trim()
            val ip = parts[1].trim()
            val score = parts[2].trim().toLongOrNull() ?: 0L
            val ping = parts[3].trim().toIntOrNull() ?: 999
            val speedBps = parts[4].trim().toLongOrNull() ?: 0L
            val countryLong = parts[5].trim().ifBlank { "Global" }
            val countryShort = parts[6].trim().uppercase().ifBlank { "UN" }
            val sessions = parts[7].trim().toIntOrNull() ?: 0
            val b64 = parts[14].trim()
            if (ip.isBlank() || b64.length < 100) continue

            val ovpn = runCatching {
                String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
            }.getOrNull() ?: continue

            if (!ovpn.contains("remote ") || !ovpn.contains("<ca>")) continue
            if (Regex("^\\s*auth-user-pass\\b", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE)).containsMatchIn(ovpn)) continue

            val info = OpenVpnProfileCompat.extractEndpointInfo(ovpn)
            val speedMbps = (speedBps / 1_000_000L).toInt().coerceAtLeast(1)
            candidates.add(
                VpnServer(
                    id = "vg_${ip}_${info.port}_${countryShort}",
                    name = "$countryLong · $hostName",
                    countryName = countryLong,
                    countryCode = countryShort,
                    ip = info.host.ifBlank { ip },
                    pingMs = ping.coerceIn(1, 999),
                    speedMbps = speedMbps,
                    sessions = sessions,
                    ovpnConfig = ovpn,
                    isImported = false,
                    protocol = info.protocol,
                    port = info.port,
                    reachable = score >= 0
                )
            )
        }

        // Pre-sort diverse candidates for TCP reachability probing
        val ordered = LinkedHashMap<String, VpnServer>()
        val byRank = candidates.sortedByDescending {
            (if (it.protocol == "TCP") 250 else 0) + it.speedMbps * 8 - it.pingMs
        }
        for ((_, group) in byRank.groupBy { it.countryCode }) {
            for (item in group.take(3)) {
                if (ordered.size >= MAX_PROBE_CANDIDATES) break
                ordered[item.id] = item
            }
        }
        for (item in byRank) {
            if (ordered.size >= MAX_PROBE_CANDIDATES) break
            ordered.putIfAbsent(item.id, item)
        }
        return ordered.values.toList()
    }

    private fun saveEncryptedServers(context: Context, fileName: String, servers: List<VpnServer>) {
        runCatching {
            val array = JSONArray()
            servers.forEach { s ->
                array.put(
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
                    }
                )
            }
            val encrypted = encryptBytes(array.toString().toByteArray(Charsets.UTF_8))
            File(context.filesDir, fileName).writeBytes(encrypted)
        }
    }

    private fun loadEncryptedServers(context: Context, fileName: String): List<VpnServer> {
        val file = File(context.filesDir, fileName)
        if (!file.exists()) return emptyList()
        return runCatching {
            val decrypted = decryptBytes(file.readBytes())
            val array = JSONArray(String(decrypted, Charsets.UTF_8))
            val list = ArrayList<VpnServer>(array.length())
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                list.add(
                    VpnServer(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        countryName = o.optString("countryName"),
                        countryCode = o.optString("countryCode"),
                        ip = o.optString("ip"),
                        pingMs = o.optInt("pingMs", 0),
                        speedMbps = o.optInt("speedMbps", 0),
                        sessions = o.optInt("sessions", 0),
                        ovpnConfig = o.optString("ovpnConfig"),
                        isImported = o.optBoolean("isImported", false),
                        protocol = o.optString("protocol", "UDP"),
                        port = o.optInt("port", 1194),
                        reachable = o.optBoolean("reachable", true)
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return gen.generateKey()
    }

    private fun encryptBytes(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain)
        return ByteArray(1 + iv.size + ciphertext.size).apply {
            this[0] = iv.size.toByte()
            System.arraycopy(iv, 0, this, 1, iv.size)
            System.arraycopy(ciphertext, 0, this, 1 + iv.size, ciphertext.size)
        }
    }

    private fun decryptBytes(blob: ByteArray): ByteArray {
        val ivLen = blob[0].toInt() and 0xFF
        val iv = blob.copyOfRange(1, 1 + ivLen)
        val ciphertext = blob.copyOfRange(1 + ivLen, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }
}
