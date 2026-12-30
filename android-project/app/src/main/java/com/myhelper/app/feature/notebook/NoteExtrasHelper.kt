package com.myhelper.app.feature.notebook

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

data class NoteExtras(
    val images: List<String> = emptyList(),
    val audioPaths: List<String> = emptyList(),
    val drawings: List<String> = emptyList(),
    val ruled: Boolean = false,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val headingLevel: Int = 0, // 0 = normal, 1 = H1, 2 = H2
    val highlightHex: String = "",
    val textColorHex: String = "",
    val reminderAt: Long = 0L,
    val trashedAt: Long = 0L,
    val locked: Boolean = false,
    val noteType: String = "note" // "note" or "bazar"
)

object NoteExtrasHelper {
    private const val VAULT_PREFS = "myhelper_note_vault"
    private const val KEY_PIN_HASH = "pin_hash"

    fun parse(json: String): NoteExtras {
        if (json.isBlank() || json == "{}") return NoteExtras()
        return runCatching {
            val o = JSONObject(json)
            NoteExtras(
                images = o.optJSONArray("images").toStringList(),
                audioPaths = o.optJSONArray("audioPaths").toStringList(),
                drawings = o.optJSONArray("drawings").toStringList(),
                ruled = o.optBoolean("ruled", false),
                bold = o.optBoolean("bold", false),
                italic = o.optBoolean("italic", false),
                headingLevel = o.optInt("headingLevel", 0),
                highlightHex = o.optString("highlightHex", ""),
                textColorHex = o.optString("textColorHex", ""),
                reminderAt = o.optLong("reminderAt", 0L),
                trashedAt = o.optLong("trashedAt", 0L),
                locked = o.optBoolean("locked", false),
                noteType = o.optString("noteType", "note")
            )
        }.getOrDefault(NoteExtras())
    }

    fun serialize(e: NoteExtras): String {
        val o = JSONObject()
        o.put("images", JSONArray(e.images))
        o.put("audioPaths", JSONArray(e.audioPaths))
        o.put("drawings", JSONArray(e.drawings))
        o.put("ruled", e.ruled)
        o.put("bold", e.bold)
        o.put("italic", e.italic)
        o.put("headingLevel", e.headingLevel)
        o.put("highlightHex", e.highlightHex)
        o.put("textColorHex", e.textColorHex)
        o.put("reminderAt", e.reminderAt)
        o.put("trashedAt", e.trashedAt)
        o.put("locked", e.locked)
        o.put("noteType", e.noteType)
        return o.toString()
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val s = optString(i)
                if (s.isNotBlank()) add(s)
            }
        }
    }

    fun mediaDir(context: Context): File = File(context.filesDir, "note_media").apply { mkdirs() }

    private fun sha256(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hasVaultPin(context: Context): Boolean {
        return !context.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PIN_HASH, null)
            .isNullOrBlank()
    }

    fun setVaultPin(context: Context, pin: String) {
        context.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PIN_HASH, sha256(pin.trim()))
            .apply()
    }

    fun verifyVaultPin(context: Context, pin: String): Boolean {
        val stored = context.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PIN_HASH, null)
            ?: return false
        return stored == sha256(pin.trim())
    }

    fun scheduleReminder(context: Context, noteId: String, title: String, body: String, triggerAtMs: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NoteReminderReceiver::class.java).apply {
            putExtra(NoteReminderReceiver.EXTRA_NOTE_ID, noteId)
            putExtra(NoteReminderReceiver.EXTRA_NOTE_TITLE, title)
            putExtra(NoteReminderReceiver.EXTRA_NOTE_BODY, body.take(120))
        }
        val pi = PendingIntent.getBroadcast(
            context,
            noteId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
    }

    fun cancelReminder(context: Context, noteId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NoteReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            noteId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }
}
