package com.myhelper.app.core.data

import com.myhelper.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Syncs local Room data (Notes, My Apps, Downloads history, Custom AI) with the user's
 * Cloud Firestore database using Firebase Auth refresh tokens over REST so data survives
 * uninstall/reinstall and stays in sync across Android and Web.
 */
object FirestoreCloudSync {
    private const val PROJECT_ID = "gen-lang-client-0312841821"
    private const val DATABASE_ID = "ai-studio-myhelper-ea8abc9b-4fab-4d3e-915c-556bb6adef79"
    private const val BASE_DOCS_PATH = "projects/$PROJECT_ID/databases/$DATABASE_ID/documents"
    private const val BASE_URL = "https://firestore.googleapis.com/v1/$BASE_DOCS_PATH"
    private const val COMMIT_URL = "https://firestore.googleapis.com/v1/$BASE_DOCS_PATH:commit"

    private val VALID_NOTE_COLORS = setOf(
        "default", "coral", "peach", "sand", "mint", "sage",
        "fog", "storm", "dusk", "blossom", "clay"
    )
    private val VALID_FILE_TYPES = setOf("image", "media", "document", "other")
    private val VALID_QUALITIES = setOf("best", "8k", "4k", "1080p", "720p", "480p", "audio")
    private val VALID_STATUSES = setOf("queued", "downloading", "paused", "completed", "failed", "cancelled")
    private val ID_REGEX = Regex("[^a-zA-Z0-9_\\-]")
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedToken: String = ""

    @Volatile
    private var cachedTokenRefreshKey: String = ""

    @Volatile
    private var cachedTokenExpiresAtMs: Long = 0L

    data class SyncSummary(
        val pulledNotes: Int = 0,
        val pulledWebApps: Int = 0,
        val pulledDownloads: Int = 0,
        val pulledCustomAis: Int = 0,
        val pushedCount: Int = 0
    )

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(ID_REGEX, "_").take(128)
        return cleaned.ifBlank { "item_${System.currentTimeMillis()}" }
    }

    private fun toHexColor(colorHex: Long): String {
        val rgb = (colorHex and 0xFFFFFFL).toInt()
        return String.format("#%06X", rgb)
    }

    private fun parseHexColor(hex: String, fallback: Long): Long {
        val clean = hex.trim().removePrefix("#")
        return runCatching {
            when (clean.length) {
                6 -> 0xFF000000L or clean.toLong(16)
                8 -> clean.toLong(16)
                else -> fallback
            }
        }.getOrDefault(fallback)
    }

    private fun getFreshIdToken(refreshToken: String): String? {
        if (refreshToken.isBlank()) return null
        val now = System.currentTimeMillis()
        if (cachedToken.isNotBlank() && cachedTokenRefreshKey == refreshToken && now < cachedTokenExpiresAtMs - 60_000L) {
            return cachedToken
        }
        val body = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .build()
        val req = Request.Builder()
            .url("https://securetoken.googleapis.com/v1/token?key=${BuildConfig.FIREBASE_API_KEY}")
            .post(body)
            .build()
        return runCatching {
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val json = JSONObject(res.body?.string().orEmpty())
                val idToken = json.optString("id_token")
                val expiresSec = json.optString("expires_in").toLongOrNull() ?: 3600L
                if (idToken.isBlank()) return@use null
                cachedToken = idToken
                cachedTokenRefreshKey = refreshToken
                cachedTokenExpiresAtMs = now + expiresSec * 1000L
                idToken
            }
        }.getOrNull()
    }

    private fun fsString(value: String): JSONObject = JSONObject().put("stringValue", value)
    private fun fsBool(value: Boolean): JSONObject = JSONObject().put("booleanValue", value)
    private fun fsInt(value: Long): JSONObject = JSONObject().put("integerValue", value.toString())
    private fun fsTimestamp(iso: String): JSONObject = JSONObject().put("timestampValue", iso)

    private fun readString(fields: JSONObject, key: String, fallback: String = ""): String {
        return fields.optJSONObject(key)?.optString("stringValue", fallback) ?: fallback
    }

    private fun readBool(fields: JSONObject, key: String, fallback: Boolean = false): Boolean {
        return fields.optJSONObject(key)?.optBoolean("booleanValue", fallback) ?: fallback
    }

    private fun readLong(fields: JSONObject, key: String, fallback: Long = 0L): Long {
        val obj = fields.optJSONObject(key) ?: return fallback
        return obj.optString("integerValue").toLongOrNull()
            ?: obj.optDouble("doubleValue", fallback.toDouble()).toLong()
    }

    private fun readTimestampMs(fields: JSONObject, key: String, fallback: Long = System.currentTimeMillis()): Long {
        val iso = fields.optJSONObject(key)?.optString("timestampValue").orEmpty()
        if (iso.isBlank()) return fallback
        return runCatching { Instant.parse(iso).toEpochMilli() }.getOrDefault(fallback)
    }

    private fun fetchExistingCreatedAt(docPath: String, idToken: String): String? {
        val req = Request.Builder()
            .url("https://firestore.googleapis.com/v1/$docPath")
            .header("Authorization", "Bearer $idToken")
            .get()
            .build()
        return runCatching {
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val json = JSONObject(res.body?.string().orEmpty())
                json.optJSONObject("fields")
                    ?.optJSONObject("createdAt")
                    ?.optString("timestampValue")
                    ?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    private fun commitUpsert(
        docPath: String,
        fields: JSONObject,
        idToken: String,
        preserveCreatedAt: String?
    ): Boolean {
        val isCreate = preserveCreatedAt.isNullOrBlank()
        if (!preserveCreatedAt.isNullOrBlank()) {
            fields.put("createdAt", fsTimestamp(preserveCreatedAt))
        }
        val transforms = JSONArray().apply {
            if (isCreate) {
                put(JSONObject().put("fieldPath", "createdAt").put("setToServerValue", "REQUEST_TIME"))
            }
            put(JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME"))
        }
        val write = JSONObject()
            .put("update", JSONObject().put("name", docPath).put("fields", fields))
            .put("updateTransforms", transforms)
        val payload = JSONObject().put("writes", JSONArray().put(write))
        val req = Request.Builder()
            .url(COMMIT_URL)
            .header("Authorization", "Bearer $idToken")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()
        return runCatching {
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private fun deleteDoc(docPath: String, idToken: String): Boolean {
        val req = Request.Builder()
            .url("https://firestore.googleapis.com/v1/$docPath")
            .header("Authorization", "Bearer $idToken")
            .delete()
            .build()
        return runCatching {
            client.newCall(req).execute().use { it.isSuccessful || it.code == 404 }
        }.getOrDefault(false)
    }

    private fun runOwnerQuery(uid: String, collectionId: String, idToken: String, limit: Int = 500): List<Pair<String, JSONObject>> {
        val body = JSONObject().put(
            "structuredQuery",
            JSONObject()
                .put("from", JSONArray().put(JSONObject().put("collectionId", collectionId)))
                .put(
                    "where",
                    JSONObject().put(
                        "fieldFilter",
                        JSONObject()
                            .put("field", JSONObject().put("fieldPath", "ownerId"))
                            .put("op", "EQUAL")
                            .put("value", fsString(uid))
                    )
                )
                .put("limit", limit)
        )
        val req = Request.Builder()
            .url("$BASE_URL/users/$uid:runQuery")
            .header("Authorization", "Bearer $idToken")
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .build()
        return runCatching {
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use emptyList()
                val arr = JSONArray(res.body?.string().orEmpty())
                buildList {
                    for (i in 0 until arr.length()) {
                        val doc = arr.optJSONObject(i)?.optJSONObject("document") ?: continue
                        val name = doc.optString("name")
                        val docId = name.substringAfterLast('/')
                        val fields = doc.optJSONObject("fields") ?: continue
                        if (docId.isNotBlank()) add(docId to fields)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun buildNoteFields(uid: String, note: NotebookNoteEntity): JSONObject {
        val safeColor = note.colorId.takeIf { it in VALID_NOTE_COLORS } ?: "default"
        val itemsValues = JSONArray()
        runCatching {
            val rawArr = JSONArray(note.itemsJson)
            val maxItems = minOf(rawArr.length(), 80)
            for (i in 0 until maxItems) {
                val o = rawArr.optJSONObject(i) ?: continue
                val id = sanitizeId(o.optString("id").ifBlank { "i_$i" }).take(64)
                val text = o.optString("text").take(500)
                val checked = o.optBoolean("checked", false)
                val mapFields = JSONObject()
                    .put("id", fsString(id))
                    .put("text", fsString(text))
                    .put("checked", fsBool(checked))
                itemsValues.put(JSONObject().put("mapValue", JSONObject().put("fields", mapFields)))
            }
        }
        val labelsValues = JSONArray()
        note.labelsCsv
            .split(",")
            .map { it.trim().take(40) }
            .filter { it.isNotEmpty() }
            .take(10)
            .forEach { labelsValues.put(fsString(it)) }

        return JSONObject()
            .put("ownerId", fsString(uid))
            .put("title", fsString(note.title.take(200)))
            .put("content", fsString(note.content.take(20_000)))
            .put("isChecklist", fsBool(note.isChecklist))
            .put("items", JSONObject().put("arrayValue", JSONObject().put("values", itemsValues)))
            .put("color", fsString(safeColor))
            .put("pinned", fsBool(note.pinned))
            .put("archived", fsBool(note.archived))
            .put("labels", JSONObject().put("arrayValue", JSONObject().put("values", labelsValues)))
    }

    private fun buildWebAppFields(uid: String, app: WebAppEntity): JSONObject? {
        val cleanUrl = app.url.trim().take(2048)
        if (cleanUrl.length < 8) return null
        return JSONObject()
            .put("ownerId", fsString(uid))
            .put("name", fsString(app.name.trim().ifBlank { "App" }.take(80)))
            .put("url", fsString(cleanUrl))
            .put("color", fsString(toHexColor(app.colorHex)))
    }

    private fun buildCustomAiFields(uid: String, ai: CustomAiEntity): JSONObject? {
        val cleanUrl = ai.url.trim().take(2048)
        if (cleanUrl.length < 8) return null
        return JSONObject()
            .put("ownerId", fsString(uid))
            .put("name", fsString(ai.name.trim().ifBlank { "AI" }.take(80)))
            .put("url", fsString(cleanUrl))
            .put("accentHex", fsString(toHexColor(ai.colorHex)))
    }

    private fun buildDownloadFields(uid: String, dl: DownloadEntity): JSONObject? {
        val cleanUrl = dl.url.trim().take(2048)
        if (cleanUrl.length < 8) return null
        val fileType = dl.fileType.takeIf { it in VALID_FILE_TYPES } ?: "other"
        val status = dl.status.takeIf { it in VALID_STATUSES } ?: "completed"
        val quality = "best".takeIf { it in VALID_QUALITIES } ?: "best"
        return JSONObject()
            .put("ownerId", fsString(uid))
            .put("url", fsString(cleanUrl))
            .put("fileName", fsString(dl.fileName.trim().ifBlank { "download" }.take(255)))
            .put("mimeType", fsString(dl.mimeType.take(128)))
            .put("fileType", fsString(fileType))
            .put("quality", fsString(quality))
            .put("status", fsString(status))
            .put("totalBytes", fsInt(dl.totalBytes.coerceAtLeast(0L)))
            .put("folder", fsString(dl.folder.trim().ifBlank { "Downloads/MyHelper" }.take(120)))
    }

    suspend fun pushNote(uid: String, refreshToken: String, note: NotebookNoteEntity) = withContext(Dispatchers.IO) {
        val safeUid = sanitizeId(uid)
        val idToken = getFreshIdToken(refreshToken) ?: return@withContext
        val docPath = "$BASE_DOCS_PATH/users/$safeUid/notes/${sanitizeId(note.id)}"
        val existingCreated = fetchExistingCreatedAt(docPath, idToken)
        commitUpsert(docPath, buildNoteFields(safeUid, note), idToken, existingCreated)
    }

    suspend fun deleteNote(uid: String, refreshToken: String, noteId: String) = withContext(Dispatchers.IO) {
        val idToken = getFreshIdToken(refreshToken) ?: return@withContext
        deleteDoc("$BASE_DOCS_PATH/users/${sanitizeId(uid)}/notes/${sanitizeId(noteId)}", idToken)
    }

    suspend fun pushWebApp(uid: String, refreshToken: String, app: WebAppEntity) = withContext(Dispatchers.IO) {
        val safeUid = sanitizeId(uid)
        val idToken = getFreshIdToken(refreshToken) ?: return@withContext
        val fields = buildWebAppFields(safeUid, app) ?: return@withContext
        val docPath = "$BASE_DOCS_PATH/users/$safeUid/webapps/${sanitizeId(app.id)}"
        val existingCreated = fetchExistingCreatedAt(docPath, idToken)
        commitUpsert(docPath, fields, idToken, existingCreated)
    }

    suspend fun deleteWebApp(uid: String, refreshToken: String, appId: String) = withContext(Dispatchers.IO) {
        val idToken = getFreshIdToken(refreshToken) ?: return@withContext
        deleteDoc("$BASE_DOCS_PATH/users/${sanitizeId(uid)}/webapps/${sanitizeId(appId)}", idToken)
    }

    suspend fun pushCustomAi(uid: String, refreshToken: String, ai: CustomAiEntity) = withContext(Dispatchers.IO) {
        val safeUid = sanitizeId(uid)
        val idToken = getFreshIdToken(refreshToken) ?: return@withContext
        val fields = buildCustomAiFields(safeUid, ai) ?: return@withContext
        val docPath = "$BASE_DOCS_PATH/users/$safeUid/custom_ai/${sanitizeId(ai.id)}"
        val existingCreated = fetchExistingCreatedAt(docPath, idToken)
        commitUpsert(docPath, fields, idToken, existingCreated)
    }

    suspend fun deleteCustomAi(uid: String, refreshToken: String, aiId: String) = withContext(Dispatchers.IO) {
        val idToken = getFreshIdToken(refreshToken) ?: return@withContext
        deleteDoc("$BASE_DOCS_PATH/users/${sanitizeId(uid)}/custom_ai/${sanitizeId(aiId)}", idToken)
    }

    suspend fun deleteDownload(uid: String, refreshToken: String, downloadId: String) = withContext(Dispatchers.IO) {
        val idToken = getFreshIdToken(refreshToken) ?: return@withContext
        deleteDoc("$BASE_DOCS_PATH/users/${sanitizeId(uid)}/downloads/${sanitizeId(downloadId)}", idToken)
    }

    /**
     * Two-way sync:
     * 1) Pulls remote Notes, My Apps, Downloads history, and Custom AI into Room (merging by newest timestamp).
     * 2) Uploads any local-only records to Cloud Firestore so nothing is ever lost on reinstall.
     */
    suspend fun syncAll(
        db: AppDatabase,
        uid: String,
        refreshToken: String
    ): Result<SyncSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val safeUid = sanitizeId(uid)
            val idToken = getFreshIdToken(refreshToken)
                ?: throw IllegalStateException("Session expired — please sign in again.")

            var pulledNotes = 0
            var pulledWebApps = 0
            var pulledDownloads = 0
            var pulledCustomAis = 0
            var pushed = 0

            // 1. Notes
            val remoteNotes = runOwnerQuery(safeUid, "notes", idToken)
            val localNotes = db.notebookNoteDao().observeAll().first().associateBy { sanitizeId(it.id) }
            val remoteNoteIds = mutableSetOf<String>()
            for ((docId, f) in remoteNotes) {
                remoteNoteIds.add(docId)
                val remoteUpdated = readTimestampMs(f, "updatedAt")
                val local = localNotes[docId]
                if (local == null || remoteUpdated > local.updatedAt) {
                    val itemsArr = f.optJSONObject("items")?.optJSONObject("arrayValue")?.optJSONArray("values") ?: JSONArray()
                    val checklistJson = JSONArray()
                    for (i in 0 until itemsArr.length()) {
                        val mf = itemsArr.optJSONObject(i)?.optJSONObject("mapValue")?.optJSONObject("fields") ?: continue
                        checklistJson.put(
                            JSONObject()
                                .put("id", readString(mf, "id", "i_$i"))
                                .put("text", readString(mf, "text"))
                                .put("checked", readBool(mf, "checked"))
                        )
                    }
                    val labelsArr = f.optJSONObject("labels")?.optJSONObject("arrayValue")?.optJSONArray("values") ?: JSONArray()
                    val labelsList = buildList {
                        for (i in 0 until labelsArr.length()) {
                            val s = labelsArr.optJSONObject(i)?.optString("stringValue").orEmpty().trim()
                            if (s.isNotEmpty()) add(s)
                        }
                    }
                    db.notebookNoteDao().upsert(
                        NotebookNoteEntity(
                            id = local?.id ?: docId,
                            title = readString(f, "title"),
                            content = readString(f, "content"),
                            isChecklist = readBool(f, "isChecklist"),
                            itemsJson = checklistJson.toString(),
                            colorId = readString(f, "color", "default"),
                            pinned = readBool(f, "pinned"),
                            archived = readBool(f, "archived"),
                            labelsCsv = labelsList.joinToString(","),
                            createdAt = readTimestampMs(f, "createdAt", remoteUpdated),
                            updatedAt = remoteUpdated,
                            extrasJson = local?.extrasJson ?: "{}"
                        )
                    )
                    pulledNotes++
                }
            }
            for ((safeId, note) in localNotes) {
                if (safeId !in remoteNoteIds) {
                    val docPath = "$BASE_DOCS_PATH/users/$safeUid/notes/$safeId"
                    if (commitUpsert(docPath, buildNoteFields(safeUid, note), idToken, null)) pushed++
                }
            }

            // 2. Web Apps (My Apps)
            val remoteApps = runOwnerQuery(safeUid, "webapps", idToken)
            val localApps = db.webAppDao().observeAll().first().associateBy { sanitizeId(it.id) }
            val remoteAppIds = mutableSetOf<String>()
            for ((docId, f) in remoteApps) {
                remoteAppIds.add(docId)
                val remoteUpdated = readTimestampMs(f, "updatedAt")
                val local = localApps[docId]
                if (local == null || remoteUpdated > local.updatedAt) {
                    val hex = readString(f, "color", "#0F766E")
                    db.webAppDao().insert(
                        WebAppEntity(
                            id = local?.id ?: docId,
                            name = readString(f, "name", "App"),
                            url = readString(f, "url"),
                            colorHex = parseHexColor(hex, 0xFF0F766EL),
                            createdAt = readTimestampMs(f, "createdAt", remoteUpdated),
                            updatedAt = remoteUpdated
                        )
                    )
                    pulledWebApps++
                }
            }
            for ((safeId, app) in localApps) {
                if (safeId !in remoteAppIds) {
                    val fields = buildWebAppFields(safeUid, app) ?: continue
                    val docPath = "$BASE_DOCS_PATH/users/$safeUid/webapps/$safeId"
                    if (commitUpsert(docPath, fields, idToken, null)) pushed++
                }
            }

            // 3. Downloads history
            val remoteDownloads = runOwnerQuery(safeUid, "downloads", idToken)
            val localDownloads = db.downloadDao().observeAll().first().associateBy { sanitizeId(it.id) }
            val remoteDlIds = mutableSetOf<String>()
            for ((docId, f) in remoteDownloads) {
                remoteDlIds.add(docId)
                if (docId !in localDownloads) {
                    val createdMs = readTimestampMs(f, "createdAt")
                    val totalBytes = readLong(f, "totalBytes", 0L)
                    val status = readString(f, "status", "completed")
                    db.downloadDao().upsert(
                        DownloadEntity(
                            id = docId,
                            url = readString(f, "url"),
                            fileName = readString(f, "fileName", "download"),
                            mimeType = readString(f, "mimeType", "application/octet-stream"),
                            fileType = readString(f, "fileType", "other"),
                            status = status,
                            receivedBytes = if (status == "completed") totalBytes else 0L,
                            totalBytes = totalBytes,
                            speedBps = 0L,
                            localUri = null,
                            folder = readString(f, "folder", "Downloads/MyHelper"),
                            errorMessage = null,
                            createdAt = createdMs,
                            completedAt = if (status == "completed") readTimestampMs(f, "updatedAt", createdMs) else null
                        )
                    )
                    pulledDownloads++
                }
            }
            for ((safeId, dl) in localDownloads) {
                if (safeId !in remoteDlIds && dl.status in VALID_STATUSES) {
                    val fields = buildDownloadFields(safeUid, dl) ?: continue
                    val docPath = "$BASE_DOCS_PATH/users/$safeUid/downloads/$safeId"
                    if (commitUpsert(docPath, fields, idToken, null)) pushed++
                }
            }

            // 4. Custom AI shortcuts
            val remoteAis = runOwnerQuery(safeUid, "custom_ai", idToken)
            val localAis = db.customAiDao().observeAll().first().associateBy { sanitizeId(it.id) }
            val remoteAiIds = mutableSetOf<String>()
            for ((docId, f) in remoteAis) {
                remoteAiIds.add(docId)
                if (docId !in localAis) {
                    val url = readString(f, "url")
                    val domain = runCatching { android.net.Uri.parse(url).host.orEmpty() }.getOrDefault("")
                    val accent = readString(f, "accentHex", "#0F766E")
                    db.customAiDao().insert(
                        CustomAiEntity(
                            id = docId,
                            name = readString(f, "name", "AI"),
                            url = url,
                            domain = domain,
                            colorHex = parseHexColor(accent, 0xFF0F766EL),
                            createdAt = readTimestampMs(f, "createdAt")
                        )
                    )
                    pulledCustomAis++
                }
            }
            for ((safeId, ai) in localAis) {
                if (safeId !in remoteAiIds) {
                    val fields = buildCustomAiFields(safeUid, ai) ?: continue
                    val docPath = "$BASE_DOCS_PATH/users/$safeUid/custom_ai/$safeId"
                    if (commitUpsert(docPath, fields, idToken, null)) pushed++
                }
            }

            SyncSummary(
                pulledNotes = pulledNotes,
                pulledWebApps = pulledWebApps,
                pulledDownloads = pulledDownloads,
                pulledCustomAis = pulledCustomAis,
                pushedCount = pushed
            )
        }
    }
}
