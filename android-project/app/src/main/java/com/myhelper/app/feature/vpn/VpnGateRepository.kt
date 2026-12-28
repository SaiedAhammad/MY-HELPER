package com.myhelper.app.feature.vpn

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object VpnGateRepository {
    private const val VPNGATE_API_URL = "https://www.vpngate.net/api/iphone/"
    private const val KEYSTORE_ALIAS = "myhelper_vpn_profiles_key"
    private const val CACHE_FILE = "vpn_servers_cache.enc"
    private const val IMPORTED_FILE = "vpn_imported_profiles.enc"
    private const val MAX_SERVERS = 20

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchLiveServers(context: Context): Result<List<VpnServer>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(VPNGATE_API_URL)
                .header("User-Agent", "MyHelper/1.0")
                .build()

            val body = client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("HTTP ${res.code}")
                res.body?.string().orEmpty()
            }

            val parsed = parseVpnGateCsv(body)
            if (parsed.isEmpty()) error("No public servers available right now.")
            saveEncryptedServers(context, CACHE_FILE, parsed)
            parsed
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

            val ipMatch = Regex("^\\s*remote\\s+(\\S+)", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE))
                .find(trimmed)?.groupValues?.getOrNull(1).orEmpty()

            val server = VpnServer(
                id = "imp_${UUID.randomUUID()}",
                name = name.removeSuffix(".ovpn").trim().ifBlank { "Imported Profile" }.take(60),
                countryName = "Custom Profile",
                countryCode = "UN",
                ip = ipMatch.ifBlank { "Custom" },
                pingMs = 0,
                speedMbps = 0,
                sessions = 0,
                ovpnConfig = trimmed,
                isImported = true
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

            val speedMbps = (speedBps / 1_000_000L).toInt().coerceAtLeast(1)
            candidates.add(
                VpnServer(
                    id = "vg_${ip}_${countryShort}",
                    name = "$countryLong · $hostName",
                    countryName = countryLong,
                    countryCode = countryShort,
                    ip = ip,
                    pingMs = ping.coerceIn(1, 999),
                    speedMbps = speedMbps,
                    sessions = sessions,
                    ovpnConfig = ovpn,
                    isImported = false
                )
            )
        }

        // Pick diverse countries first (top per country), then fill remaining up to 20 fastest
        val selected = LinkedHashMap<String, VpnServer>()
        val byCountry = candidates
            .sortedByDescending { it.speedMbps * 10 - it.pingMs }
            .groupBy { it.countryCode }

        for ((_, list) in byCountry) {
            if (selected.size >= MAX_SERVERS) break
            list.firstOrNull()?.let { selected[it.id] = it }
        }
        for (server in candidates.sortedByDescending { it.speedMbps * 10 - it.pingMs }) {
            if (selected.size >= MAX_SERVERS) break
            selected.putIfAbsent(server.id, server)
        }
        return selected.values.toList()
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
                        isImported = o.optBoolean("isImported", false)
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
