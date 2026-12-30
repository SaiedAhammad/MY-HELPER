package com.myhelper.app.feature.keyboard

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class KeyboardLang(val code: String, val displayLabel: String, val shortLabel: String, val speechTag: String, val isRtl: Boolean) {
    ENGLISH("en", "English", "EN", "en-US", false),
    BANGLA_PROBHAT("bn", "প্রভাত", "বাংলা", "bn-BD", false),
    ARABIC("ar", "العربية", "عربي", "ar-SA", true)
}

enum class KeyboardLayoutMode {
    NORMAL,
    FLOATING,
    SPLIT,
    ONE_HANDED_LEFT,
    ONE_HANDED_RIGHT
}

data class KeyboardThemeSpec(
    val id: String,
    val label: String,
    val bg: Int,
    val keyBg: Int,
    val keySpecialBg: Int,
    val keyPressedBg: Int,
    val keyText: Int,
    val keyHintText: Int,
    val toolbarBg: Int,
    val toolbarIcon: Int,
    val accent: Int,
    val accentText: Int,
    val borderColor: Int
)

object KeyboardThemes {
    val ALL: List<KeyboardThemeSpec> = listOf(
        KeyboardThemeSpec(
            id = "DARK",
            label = "Gboard Dark",
            bg = Color.parseColor("#111318"),
            keyBg = Color.parseColor("#232730"),
            keySpecialBg = Color.parseColor("#1A1D24"),
            keyPressedBg = Color.parseColor("#3B4252"),
            keyText = Color.parseColor("#F8FAFC"),
            keyHintText = Color.parseColor("#94A3B8"),
            toolbarBg = Color.parseColor("#151820"),
            toolbarIcon = Color.parseColor("#CBD5E1"),
            accent = Color.parseColor("#5EEAD4"),
            accentText = Color.parseColor("#042F2E"),
            borderColor = Color.parseColor("#2A2F3A")
        ),
        KeyboardThemeSpec(
            id = "LIGHT",
            label = "Gboard Light",
            bg = Color.parseColor("#ECEFF4"),
            keyBg = Color.parseColor("#FFFFFF"),
            keySpecialBg = Color.parseColor("#DCE2EA"),
            keyPressedBg = Color.parseColor("#CBD5E1"),
            keyText = Color.parseColor("#0F172A"),
            keyHintText = Color.parseColor("#64748B"),
            toolbarBg = Color.parseColor("#E5E9F0"),
            toolbarIcon = Color.parseColor("#334155"),
            accent = Color.parseColor("#2563EB"),
            accentText = Color.WHITE,
            borderColor = Color.parseColor("#D1D5DB")
        ),
        KeyboardThemeSpec(
            id = "AMOLED",
            label = "AMOLED Black",
            bg = Color.parseColor("#000000"),
            keyBg = Color.parseColor("#16181D"),
            keySpecialBg = Color.parseColor("#0D0F12"),
            keyPressedBg = Color.parseColor("#2C3038"),
            keyText = Color.WHITE,
            keyHintText = Color.parseColor("#7E8696"),
            toolbarBg = Color.parseColor("#050608"),
            toolbarIcon = Color.parseColor("#CBD5E1"),
            accent = Color.parseColor("#38BDF8"),
            accentText = Color.parseColor("#082F49"),
            borderColor = Color.parseColor("#1F232A")
        ),
        KeyboardThemeSpec(
            id = "TEAL",
            label = "Teal Floating",
            bg = Color.parseColor("#0B1B20"),
            keyBg = Color.parseColor("#152E36"),
            keySpecialBg = Color.parseColor("#0F242B"),
            keyPressedBg = Color.parseColor("#1E4552"),
            keyText = Color.parseColor("#F0FDFA"),
            keyHintText = Color.parseColor("#5EEAD4"),
            toolbarBg = Color.parseColor("#09161A"),
            toolbarIcon = Color.parseColor("#99F6E4"),
            accent = Color.parseColor("#2DD4BF"),
            accentText = Color.parseColor("#042F2E"),
            borderColor = Color.parseColor("#1C4550")
        ),
        KeyboardThemeSpec(
            id = "OCEAN",
            label = "Ocean Blue",
            bg = Color.parseColor("#0F172A"),
            keyBg = Color.parseColor("#1E293B"),
            keySpecialBg = Color.parseColor("#172033"),
            keyPressedBg = Color.parseColor("#334155"),
            keyText = Color.parseColor("#E0F2FE"),
            keyHintText = Color.parseColor("#7DD3FC"),
            toolbarBg = Color.parseColor("#0C1322"),
            toolbarIcon = Color.parseColor("#BAE6FD"),
            accent = Color.parseColor("#3B82F6"),
            accentText = Color.WHITE,
            borderColor = Color.parseColor("#253449")
        ),
        KeyboardThemeSpec(
            id = "FOREST",
            label = "Emerald Forest",
            bg = Color.parseColor("#0A1A14"),
            keyBg = Color.parseColor("#132E24"),
            keySpecialBg = Color.parseColor("#0E231B"),
            keyPressedBg = Color.parseColor("#1E4738"),
            keyText = Color.parseColor("#ECFDF5"),
            keyHintText = Color.parseColor("#6EE7B7"),
            toolbarBg = Color.parseColor("#07140F"),
            toolbarIcon = Color.parseColor("#A7F3D0"),
            accent = Color.parseColor("#10B981"),
            accentText = Color.parseColor("#022C22"),
            borderColor = Color.parseColor("#1B4332")
        ),
        KeyboardThemeSpec(
            id = "SUNSET",
            label = "Warm Sunset",
            bg = Color.parseColor("#1F1218"),
            keyBg = Color.parseColor("#321D27"),
            keySpecialBg = Color.parseColor("#28161F"),
            keyPressedBg = Color.parseColor("#4A2A39"),
            keyText = Color.parseColor("#FFF1F2"),
            keyHintText = Color.parseColor("#FDBA74"),
            toolbarBg = Color.parseColor("#180D12"),
            toolbarIcon = Color.parseColor("#FECDD3"),
            accent = Color.parseColor("#F97316"),
            accentText = Color.WHITE,
            borderColor = Color.parseColor("#442533")
        ),
        KeyboardThemeSpec(
            id = "SOFT_PINK",
            label = "Sakura Pink",
            bg = Color.parseColor("#FCE7F3"),
            keyBg = Color.parseColor("#FFFFFF"),
            keySpecialBg = Color.parseColor("#FBCFE8"),
            keyPressedBg = Color.parseColor("#F9A8D4"),
            keyText = Color.parseColor("#500724"),
            keyHintText = Color.parseColor("#BE185D"),
            toolbarBg = Color.parseColor("#F9D8EB"),
            toolbarIcon = Color.parseColor("#9D174D"),
            accent = Color.parseColor("#EC4899"),
            accentText = Color.WHITE,
            borderColor = Color.parseColor("#F472B6")
        ),
        KeyboardThemeSpec(
            id = "GOLD",
            label = "Midnight Gold",
            bg = Color.parseColor("#12110E"),
            keyBg = Color.parseColor("#211F18"),
            keySpecialBg = Color.parseColor("#191712"),
            keyPressedBg = Color.parseColor("#363125"),
            keyText = Color.parseColor("#FEF9C3"),
            keyHintText = Color.parseColor("#EAB308"),
            toolbarBg = Color.parseColor("#0D0C0A"),
            toolbarIcon = Color.parseColor("#FDE047"),
            accent = Color.parseColor("#F59E0B"),
            accentText = Color.parseColor("#1C1917"),
            borderColor = Color.parseColor("#3A3321")
        )
    )

    fun byId(id: String): KeyboardThemeSpec = ALL.firstOrNull { it.id == id } ?: ALL.first()
}

data class ClipItem(
    val text: String,
    val timestampMs: Long,
    val pinned: Boolean = false
)

class KeyboardPrefs(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var enabledLanguages: List<KeyboardLang>
        get() {
            val raw = prefs.getString("enabled_langs", "en,bn,ar").orEmpty()
            val list = raw.split(",")
                .mapNotNull { code -> KeyboardLang.entries.firstOrNull { it.code == code.trim() } }
                .distinct()
            return if (list.isEmpty()) listOf(KeyboardLang.ENGLISH, KeyboardLang.BANGLA_PROBHAT, KeyboardLang.ARABIC) else list
        }
        set(value) {
            val clean = if (value.isEmpty()) listOf(KeyboardLang.ENGLISH) else value.distinct()
            prefs.edit().putString("enabled_langs", clean.joinToString(",") { it.code }).apply()
        }

    var currentLanguage: KeyboardLang
        get() {
            val code = prefs.getString("current_lang", KeyboardLang.BANGLA_PROBHAT.code).orEmpty()
            return enabledLanguages.firstOrNull { it.code == code } ?: enabledLanguages.first()
        }
        set(value) {
            prefs.edit().putString("current_lang", value.code).apply()
        }

    var themeId: String
        get() = prefs.getString("theme_id", "DARK").orEmpty().ifBlank { "DARK" }
        set(value) = prefs.edit().putString("theme_id", value).apply()

    var customBgPath: String
        get() = prefs.getString("custom_bg_path", "").orEmpty()
        set(value) = prefs.edit().putString("custom_bg_path", value).apply()

    var customBgOpacity: Float
        get() = prefs.getFloat("custom_bg_opacity", 0.55f).coerceIn(0f, 0.92f)
        set(value) = prefs.edit().putFloat("custom_bg_opacity", value.coerceIn(0f, 0.92f)).apply()

    var layoutMode: KeyboardLayoutMode
        get() {
            val raw = prefs.getString("layout_mode", KeyboardLayoutMode.NORMAL.name).orEmpty()
            return runCatching { KeyboardLayoutMode.valueOf(raw) }.getOrDefault(KeyboardLayoutMode.NORMAL)
        }
        set(value) = prefs.edit().putString("layout_mode", value.name).apply()

    var heightScale: Float
        get() = prefs.getFloat("height_scale", 1.0f).coerceIn(0.75f, 1.35f)
        set(value) = prefs.edit().putFloat("height_scale", value.coerceIn(0.75f, 1.35f)).apply()

    var fontScale: Float
        get() = prefs.getFloat("font_scale", 1.0f).coerceIn(0.8f, 1.35f)
        set(value) = prefs.edit().putFloat("font_scale", value.coerceIn(0.8f, 1.35f)).apply()

    var emojiScale: Float
        get() = prefs.getFloat("emoji_scale", 1.0f).coerceIn(0.8f, 1.35f)
        set(value) = prefs.edit().putFloat("emoji_scale", value.coerceIn(0.8f, 1.35f)).apply()

    var floatingWidthRatio: Float
        get() = prefs.getFloat("floating_width_ratio", 0.84f).coerceIn(0.62f, 0.98f)
        set(value) = prefs.edit().putFloat("floating_width_ratio", value.coerceIn(0.62f, 0.98f)).apply()

    var floatingOffsetX: Int
        get() = prefs.getInt("floating_offset_x", 0)
        set(value) = prefs.edit().putInt("floating_offset_x", value).apply()

    var floatingOffsetY: Int
        get() = prefs.getInt("floating_offset_y", 80)
        set(value) = prefs.edit().putInt("floating_offset_y", value).apply()

    var showNumberRow: Boolean
        get() = prefs.getBoolean("show_number_row", true)
        set(value) = prefs.edit().putBoolean("show_number_row", value).apply()

    var showSecondaryHints: Boolean
        get() = prefs.getBoolean("show_secondary_hints", true)
        set(value) = prefs.edit().putBoolean("show_secondary_hints", value).apply()

    var autocorrect: Boolean
        get() = prefs.getBoolean("autocorrect", false)
        set(value) = prefs.edit().putBoolean("autocorrect", value).apply()

    var multilingualSuggestions: Boolean
        get() = prefs.getBoolean("multilingual_suggestions", true)
        set(value) = prefs.edit().putBoolean("multilingual_suggestions", value).apply()

    var hapticFeedback: Boolean
        get() = prefs.getBoolean("haptic_feedback", true)
        set(value) = prefs.edit().putBoolean("haptic_feedback", value).apply()

    var soundOnKeypress: Boolean
        get() = prefs.getBoolean("sound_on_keypress", false)
        set(value) = prefs.edit().putBoolean("sound_on_keypress", value).apply()

    var keyPopup: Boolean
        get() = prefs.getBoolean("key_popup", true)
        set(value) = prefs.edit().putBoolean("key_popup", value).apply()

    var spacebarSwipeSwitchesLang: Boolean
        get() = prefs.getBoolean("spacebar_swipe_lang", true)
        set(value) = prefs.edit().putBoolean("spacebar_swipe_lang", value).apply()

    var translateTargetLang: String
        get() = prefs.getString("translate_target_lang", "en").orEmpty().ifBlank { "en" }
        set(value) = prefs.edit().putString("translate_target_lang", value).apply()

    var versionBump: Int
        get() = prefs.getInt("prefs_version_bump", 0)
        set(value) = prefs.edit().putInt("prefs_version_bump", value).apply()

    fun bumpVersion() {
        versionBump += 1
    }

    fun getClipboardItems(): List<ClipItem> {
        val raw = prefs.getString("clipboard_items", "[]").orEmpty()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                val txt = o.optString("text")
                if (txt.isEmpty()) null
                else ClipItem(
                    text = txt,
                    timestampMs = o.optLong("ts", 0L),
                    pinned = o.optBoolean("pinned", false)
                )
            }.sortedByDescending { if (it.pinned) Long.MAX_VALUE else it.timestampMs }
        }.getOrDefault(emptyList())
    }

    fun addClipboardItem(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || clean.length > 1500) return
        val existing = getClipboardItems().toMutableList()
        val prev = existing.firstOrNull { it.text == clean }
        val wasPinned = prev?.pinned == true
        existing.removeAll { it.text == clean }
        existing.add(0, ClipItem(clean, System.currentTimeMillis(), wasPinned))
        val pinned = existing.filter { it.pinned }
        val unpinned = existing.filter { !it.pinned }.take(25)
        saveClipboardItems(pinned + unpinned)
    }

    fun togglePinClipboard(text: String) {
        val updated = getClipboardItems().map {
            if (it.text == text) it.copy(pinned = !it.pinned) else it
        }
        saveClipboardItems(updated)
    }

    fun deleteClipboard(text: String) {
        saveClipboardItems(getClipboardItems().filter { it.text != text })
    }

    fun clearUnpinnedClipboard() {
        saveClipboardItems(getClipboardItems().filter { it.pinned })
    }

    private fun saveClipboardItems(items: List<ClipItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("text", item.text)
                    put("ts", item.timestampMs)
                    put("pinned", item.pinned)
                }
            )
        }
        prefs.edit().putString("clipboard_items", arr.toString()).apply()
    }

    fun getLearnedWords(): MutableMap<String, Int> {
        val raw = prefs.getString("learned_words", "{}").orEmpty()
        val map = mutableMapOf<String, Int>()
        runCatching {
            val obj = JSONObject(raw)
            obj.keys().forEach { k -> map[k] = obj.optInt(k, 1) }
        }
        return map
    }

    fun learnWord(word: String) {
        val clean = word.trim()
        if (clean.length !in 2..28 || clean.contains(' ') || clean.all { it.isDigit() }) return
        val map = getLearnedWords()
        map[clean] = (map[clean] ?: 0) + 1
        // Cap learned words at 1200 entries
        val trimmed = if (map.size > 1200) {
            map.entries.sortedByDescending { it.value }.take(1000).associate { it.key to it.value }
        } else {
            map
        }
        val obj = JSONObject()
        trimmed.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("learned_words", obj.toString()).apply()
    }

    fun resetLearnedWords() {
        prefs.edit().remove("learned_words").apply()
    }

    fun cycleNextLanguage(direction: Int = 1): KeyboardLang {
        val list = enabledLanguages
        if (list.size <= 1) return currentLanguage
        val idx = list.indexOf(currentLanguage).coerceAtLeast(0)
        val next = list[(idx + direction + list.size) % list.size]
        currentLanguage = next
        return next
    }

    companion object {
        const val PREFS_NAME = "myhelper_keyboard_prefs"
    }
}
