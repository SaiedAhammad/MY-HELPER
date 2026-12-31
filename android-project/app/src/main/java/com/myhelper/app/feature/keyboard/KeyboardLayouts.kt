package com.myhelper.app.feature.keyboard

enum class KeyAction {
    CHAR,
    SHIFT,
    BACKSPACE,
    ENTER,
    SPACE,
    SYMBOLS,
    SYMBOLS_2,
    NUMPAD,
    ALPHA,
    EMOJI,
    COPY,
    PASTE,
    CUT,
    SELECT_ALL,
    UNDO
}

data class KeySpec(
    val label: String,
    val output: String = label,
    val shiftLabel: String? = null,
    val shiftOutput: String? = null,
    val hint: String? = null,
    val longPressOptions: List<String> = emptyList(),
    val shortcutAction: KeyAction? = null,
    val weight: Float = 1f,
    val action: KeyAction = KeyAction.CHAR
)

object KeyboardLayouts {

    val NUMBER_ROW_EN = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
    val NUMBER_ROW_BN = listOf("১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০")
    val NUMBER_ROW_AR = listOf("١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٠")

    fun numberRowFor(lang: KeyboardLang): List<KeySpec> {
        val digits = when (lang) {
            KeyboardLang.ENGLISH -> NUMBER_ROW_EN
            KeyboardLang.BANGLA_PROBHAT -> NUMBER_ROW_BN
            KeyboardLang.ARABIC -> NUMBER_ROW_AR
        }
        return digits.mapIndexed { idx, d ->
            val alt = when (lang) {
                KeyboardLang.ENGLISH -> NUMBER_ROW_BN.getOrNull(idx)
                KeyboardLang.BANGLA_PROBHAT -> NUMBER_ROW_EN.getOrNull(idx)
                KeyboardLang.ARABIC -> NUMBER_ROW_EN.getOrNull(idx)
            }
            KeySpec(
                label = d,
                output = d,
                longPressOptions = listOfNotNull(alt)
            )
        }
    }

    /**
     * Clean Gboard-style English QWERTY (NO globe icon, NO clutter).
     * Hidden long-press shortcuts: C=Copy, V=Paste, X=Cut, A=Select All, Z=Undo.
     */
    fun englishRows(shifted: Boolean, showNumberRow: Boolean): List<List<KeySpec>> {
        val rows = mutableListOf<List<KeySpec>>()
        if (showNumberRow) rows += numberRowFor(KeyboardLang.ENGLISH)

        rows += listOf(
            charKey("q", "Q", "1", listOf("1", "%")),
            charKey("w", "W", "2", listOf("2", "\\")),
            charKey("e", "E", "3", listOf("3", "è", "é", "ê", "ë")),
            charKey("r", "R", "4", listOf("4", "=")),
            charKey("t", "T", "5", listOf("5", "[", "]")),
            charKey("y", "Y", "6", listOf("6", "]", "ý")),
            charKey("u", "U", "7", listOf("7", "ù", "ú", "û", "ü")),
            charKey("i", "I", "8", listOf("8", "ì", "í", "î", "ï")),
            charKey("o", "O", "9", listOf("9", "ò", "ó", "ô", "ö")),
            charKey("p", "P", "0", listOf("0", "{", "}"))
        )
        rows += listOf(
            charKey("a", "A", null, listOf("@", "à", "á", "Select All"), shortcut = KeyAction.SELECT_ALL),
            charKey("s", "S", null, listOf("#", "ß", "$")),
            charKey("d", "D", null, listOf("৳", "$", "€", "£")),
            charKey("f", "F", null, listOf("-", "_", "—")),
            charKey("g", "G", null, listOf("&")),
            charKey("h", "H", null, listOf("+")),
            charKey("j", "J", null, listOf("*")),
            charKey("k", "K", null, listOf("(", "<")),
            charKey("l", "L", null, listOf(")", ">"))
        )
        rows += listOf(
            KeySpec(label = "SHIFT", action = KeyAction.SHIFT, weight = 1.45f),
            charKey("z", "Z", null, listOf("Undo", "~"), shortcut = KeyAction.UNDO),
            charKey("x", "X", null, listOf("Cut", "\""), shortcut = KeyAction.CUT),
            charKey("c", "C", null, listOf("Copy", "ç", "'"), shortcut = KeyAction.COPY),
            charKey("v", "V", null, listOf("Paste", "/"), shortcut = KeyAction.PASTE),
            charKey("b", "B", null, listOf(";", ":")),
            charKey("n", "N", null, listOf("!", "ñ")),
            charKey("m", "M", null, listOf("?", "…")),
            KeySpec(label = "BACK", action = KeyAction.BACKSPACE, weight = 1.45f)
        )
        rows += bottomRow(KeyboardLang.ENGLISH, periodChar = ".", commaChar = ",")
        return if (shifted) applyShift(rows) else rows
    }

    /**
     * Authentic Ridmik Bangla Probhat layout matching the user's reference screenshot:
     * Row 1: দ(ধ) ূ(ঊ) ী(ঈ) র(ড়) ট(ঠ) এ(ঐ) ু(উ) ি(ই) ও(ঔ) প(ফ) ে(ৈ) ো(ৌ)
     * Row 2: া(অ) স(ষ) ড(ঢ) ত(থ) গ(ঘ) হ(ঃ) জ(ঝ) ক(খ) ল(ং)
     * Row 3: য়(্য) শ(ঢ়) চ(ছ) আ(ঋ) ব(ভ) ন(ণ) ম(ঙ) ৃ(ঁ) ্(ৎ)
     */
    fun banglaProbhatRows(shifted: Boolean, showNumberRow: Boolean): List<List<KeySpec>> {
        val rows = mutableListOf<List<KeySpec>>()
        if (showNumberRow) rows += numberRowFor(KeyboardLang.BANGLA_PROBHAT)

        rows += listOf(
            bnKey("দ", "ধ", listOf("ধ", "দ্ধ", "দ্ব", "১")),
            bnKey("ূ", "ঊ", listOf("ঊ", "২")),
            bnKey("ী", "ঈ", listOf("ঈ", "৩")),
            bnKey("র", "ড়", listOf("ড়", "্র", "র্", "৪")),
            bnKey("ট", "ঠ", listOf("ঠ", "ট্ট", "৫")),
            bnKey("এ", "ঐ", listOf("ঐ", "৬")),
            bnKey("ু", "উ", listOf("উ", "৭")),
            bnKey("ি", "ই", listOf("ই", "৮")),
            bnKey("ও", "ঔ", listOf("ঔ", "৯")),
            bnKey("প", "ফ", listOf("ফ", "প্ল", "০")),
            bnKey("ে", "ৈ", listOf("ৈ", "৳")),
            bnKey("ো", "ৌ", listOf("ৌ", "ঁ"))
        )
        rows += listOf(
            bnKey("া", "অ", listOf("অ", "আ", "ঃ")),
            bnKey("স", "ষ", listOf("ষ", "শ", "স্ত", "স্ব")),
            bnKey("ড", "ঢ", listOf("ঢ", "ড়")),
            bnKey("ত", "থ", listOf("থ", "ৎ", "ত্ত", "ত্র")),
            bnKey("গ", "ঘ", listOf("ঘ", "জ্ঞ", "গ্র")),
            bnKey("হ", "ঃ", listOf("ঃ", "হৃ", "হ্ন")),
            bnKey("জ", "ঝ", listOf("ঝ", "জ্ঞ", "জ্ব")),
            bnKey("ক", "খ", listOf("খ", "ক্ষ", "ক্র", "ক্ত")),
            bnKey("ল", "ং", listOf("ং", "ল্প", "ল্ল"))
        )
        rows += listOf(
            KeySpec(label = "SHIFT", action = KeyAction.SHIFT, weight = 1.35f),
            bnKey("য়", "্য", listOf("্য", "য")),
            bnKey("শ", "ঢ়", listOf("ঢ়", "শ্র", "শ্ব")),
            bnKey("চ", "ছ", listOf("ছ", "চ্ছ")),
            bnKey("আ", "ঋ", listOf("ঋ", "ৃ", "অ")),
            bnKey("ব", "ভ", listOf("ভ", "্ব", "ব্র")),
            bnKey("ন", "ণ", listOf("ণ", "ন্ত", "ন্ধ", "ন্ন")),
            bnKey("ম", "ঙ", listOf("ঙ", "্ম", "ম্প")),
            bnKey("ৃ", "ঁ", listOf("ঁ", "ঽ", "<", ">")),
            bnKey("্", "ৎ", listOf("ৎ", "্", "্য", "্র")),
            KeySpec(label = "BACK", action = KeyAction.BACKSPACE, weight = 1.35f)
        )
        rows += bottomRow(KeyboardLang.BANGLA_PROBHAT, periodChar = "।", commaChar = ",")
        return if (shifted) applyShift(rows) else rows
    }

    fun arabicRows(shifted: Boolean, showNumberRow: Boolean): List<List<KeySpec>> {
        val rows = mutableListOf<List<KeySpec>>()
        if (showNumberRow) rows += numberRowFor(KeyboardLang.ARABIC)

        rows += listOf(
            arKey("ض", "َ", listOf("َ", "ً")),
            arKey("ص", "ُ", listOf("ُ", "ٌ")),
            arKey("ث", "ِ", listOf("ِ", "ٍ")),
            arKey("ق", "ّ", listOf("ّ", "ْ")),
            arKey("ف", "إ", listOf("إ", "ڤ")),
            arKey("غ", "أ", listOf("أ", "آ")),
            arKey("ع", "÷", listOf("÷")),
            arKey("ه", "×", listOf("ة", "ھ")),
            arKey("خ", "؛", listOf("؛")),
            arKey("ح", "<", listOf("<")),
            arKey("ج", ">", listOf(">"))
        )
        rows += listOf(
            arKey("ش", "ِ", listOf("ِ")),
            arKey("س", "ٍ", listOf("ٍ")),
            arKey("ي", "]", listOf("ى", "ئ")),
            arKey("ب", "[", listOf("پ")),
            arKey("ل", "لأ", listOf("لا", "لأ", "لإ", "لآ")),
            arKey("ا", "أ", listOf("أ", "إ", "آ", "ٱ", "ء")),
            arKey("ت", "ـ", listOf("ة", "ـ")),
            arKey("ن", "،", listOf("،")),
            arKey("م", "/", listOf("/")),
            arKey("ك", ":", listOf("گ")),
            arKey("ط", "\"", listOf("ظ"))
        )
        rows += listOf(
            KeySpec(label = "SHIFT", action = KeyAction.SHIFT, weight = 1.35f),
            arKey("ئ", "~", listOf("ئ")),
            arKey("ء", "ْ", listOf("ْ")),
            arKey("ؤ", "}", listOf("ؤ")),
            arKey("ر", "{", listOf("ز", "ذ")),
            arKey("لا", "لآ", listOf("لآ", "لأ", "لإ")),
            arKey("ى", "آ", listOf("آ", "ي")),
            arKey("ة", "’", listOf("ه")),
            arKey("و", ",", listOf("ؤ")),
            arKey("ز", ".", listOf("ژ")),
            arKey("ظ", "؟", listOf("؟", "!")),
            KeySpec(label = "BACK", action = KeyAction.BACKSPACE, weight = 1.35f)
        )
        rows += bottomRow(KeyboardLang.ARABIC, periodChar = ".", commaChar = "،")
        return if (shifted) applyShift(rows) else rows
    }

    /**
     * Exact Gboard Symbols 1 layout matching Screenshot 2 (NO globe icon!).
     */
    fun symbols1Rows(lang: KeyboardLang): List<List<KeySpec>> {
        val row0 = numberRowFor(lang)
        val alphaLabel = when (lang) {
            KeyboardLang.BANGLA_PROBHAT -> "কখগ"
            KeyboardLang.ARABIC -> "أبج"
            KeyboardLang.ENGLISH -> "ABC"
        }
        return listOf(
            row0,
            listOf(
                KeySpec("@", "@"),
                KeySpec("#", "#"),
                KeySpec("$", "$", longPressOptions = listOf("৳", "€", "£", "¥", "¢")),
                KeySpec("_", "_"),
                KeySpec("&", "&"),
                KeySpec("-", "-", longPressOptions = listOf("—", "–")),
                KeySpec("+", "+"),
                KeySpec("(", "("),
                KeySpec(")", ")"),
                KeySpec("/", "/", longPressOptions = listOf("\\"))
            ),
            listOf(
                KeySpec("=\\<", action = KeyAction.SYMBOLS_2, weight = 1.45f),
                KeySpec("*", "*"),
                KeySpec("\"", "\""),
                KeySpec("'", "'"),
                KeySpec(":", ":"),
                KeySpec(";", ";"),
                KeySpec("!", "!"),
                KeySpec("?", "?"),
                KeySpec("BACK", action = KeyAction.BACKSPACE, weight = 1.45f)
            ),
            listOf(
                KeySpec(alphaLabel, action = KeyAction.ALPHA, weight = 1.4f),
                KeySpec(",", ","),
                KeySpec("12\n34", action = KeyAction.NUMPAD, weight = 0.95f),
                KeySpec(lang.displayLabel, action = KeyAction.SPACE, weight = 3.9f),
                KeySpec(if (lang == KeyboardLang.BANGLA_PROBHAT) "।" else ".", if (lang == KeyboardLang.BANGLA_PROBHAT) "।" else "."),
                KeySpec("ENTER", action = KeyAction.ENTER, weight = 1.45f)
            )
        )
    }

    fun symbols2Rows(lang: KeyboardLang): List<List<KeySpec>> {
        val alphaLabel = when (lang) {
            KeyboardLang.BANGLA_PROBHAT -> "কখগ"
            KeyboardLang.ARABIC -> "أبج"
            KeyboardLang.ENGLISH -> "ABC"
        }
        return listOf(
            listOf("~", "`", "|", "•", "√", "π", "÷", "×", "§", "Δ").map { KeySpec(it, it) },
            listOf("৳", "£", "€", "¥", "^", "°", "=", "{", "}", "\\").map { KeySpec(it, it) },
            listOf(
                KeySpec(if (lang == KeyboardLang.BANGLA_PROBHAT) "?১২৩" else "?123", action = KeyAction.SYMBOLS, weight = 1.45f),
                KeySpec("%", "%"),
                KeySpec("©", "©"),
                KeySpec("®", "®"),
                KeySpec("™", "™"),
                KeySpec("✓", "✓"),
                KeySpec("[", "["),
                KeySpec("]", "]"),
                KeySpec("BACK", action = KeyAction.BACKSPACE, weight = 1.45f)
            ),
            listOf(
                KeySpec(alphaLabel, action = KeyAction.ALPHA, weight = 1.4f),
                KeySpec("<", "<"),
                KeySpec(">", ">"),
                KeySpec(lang.displayLabel, action = KeyAction.SPACE, weight = 3.9f),
                KeySpec("…", "…"),
                KeySpec("ENTER", action = KeyAction.ENTER, weight = 1.45f)
            )
        )
    }

    fun numpadRows(lang: KeyboardLang): List<List<KeySpec>> {
        val d = when (lang) {
            KeyboardLang.BANGLA_PROBHAT -> NUMBER_ROW_BN
            KeyboardLang.ARABIC -> NUMBER_ROW_AR
            KeyboardLang.ENGLISH -> NUMBER_ROW_EN
        }
        val alphaLabel = when (lang) {
            KeyboardLang.BANGLA_PROBHAT -> "কখগ"
            KeyboardLang.ARABIC -> "أبج"
            KeyboardLang.ENGLISH -> "ABC"
        }
        return listOf(
            listOf(KeySpec("+", "+"), KeySpec(d[1], d[1], weight = 1.3f), KeySpec(d[2], d[2], weight = 1.3f), KeySpec(d[3], d[3], weight = 1.3f), KeySpec("BACK", action = KeyAction.BACKSPACE, weight = 1.1f)),
            listOf(KeySpec("-", "-"), KeySpec(d[4], d[4], weight = 1.3f), KeySpec(d[5], d[5], weight = 1.3f), KeySpec(d[6], d[6], weight = 1.3f), KeySpec("×", "×", weight = 1.1f)),
            listOf(KeySpec("৳", "৳"), KeySpec(d[7], d[7], weight = 1.3f), KeySpec(d[8], d[8], weight = 1.3f), KeySpec(d[9], d[9], weight = 1.3f), KeySpec("÷", "÷", weight = 1.1f)),
            listOf(
                KeySpec(alphaLabel, action = KeyAction.ALPHA, weight = 1.1f),
                KeySpec(",", ",", weight = 1.1f),
                KeySpec(d[0], d[0], weight = 1.3f),
                KeySpec(".", ".", weight = 1.1f),
                KeySpec("ENTER", action = KeyAction.ENTER, weight = 1.3f)
            )
        )
    }

    /**
     * Exact Gboard bottom row — NO Globe button!
     * [?123] [Emoji] [,] [   Language   ] [.] [Enter]
     */
    private fun bottomRow(lang: KeyboardLang, periodChar: String, commaChar: String): List<KeySpec> = listOf(
        KeySpec(
            label = if (lang == KeyboardLang.BANGLA_PROBHAT) "?১২৩" else "?123",
            action = KeyAction.SYMBOLS,
            weight = 1.38f
        ),
        KeySpec(
            label = "EMOJI",
            action = KeyAction.EMOJI,
            weight = 0.92f
        ),
        KeySpec(
            label = commaChar,
            output = commaChar,
            longPressOptions = listOf("!", "?", ";", ":", "৳", "@"),
            weight = 0.86f
        ),
        KeySpec(
            label = if (lang == KeyboardLang.BANGLA_PROBHAT) "◄  প্রভাত  ►" else lang.displayLabel,
            action = KeyAction.SPACE,
            weight = 3.9f
        ),
        KeySpec(
            label = periodChar,
            output = periodChar,
            longPressOptions = listOf(".", ",", "?", "!", "।", "—", "…"),
            weight = 0.86f
        ),
        KeySpec(
            label = "ENTER",
            action = KeyAction.ENTER,
            weight = 1.38f
        )
    )

    private fun charKey(
        lower: String,
        upper: String,
        hint: String?,
        longPress: List<String>,
        shortcut: KeyAction? = null
    ) = KeySpec(
        label = lower,
        output = lower,
        shiftLabel = upper,
        shiftOutput = upper,
        hint = hint,
        longPressOptions = longPress,
        shortcutAction = shortcut
    )

    private fun bnKey(base: String, shift: String, longPress: List<String>) = KeySpec(
        label = base,
        output = base,
        shiftLabel = shift,
        shiftOutput = shift,
        hint = shift,
        longPressOptions = longPress
    )

    private fun arKey(base: String, shift: String, longPress: List<String>) = KeySpec(
        label = base,
        output = base,
        shiftLabel = shift,
        shiftOutput = shift,
        hint = shift,
        longPressOptions = longPress
    )

    private fun applyShift(rows: List<List<KeySpec>>): List<List<KeySpec>> = rows.map { row ->
        row.map { key ->
            if (key.action == KeyAction.CHAR && key.shiftLabel != null) {
                key.copy(
                    label = key.shiftLabel,
                    output = key.shiftOutput ?: key.shiftLabel,
                    hint = if (key.hint != null && key.hint.length == 1 && !key.hint[0].isDigit()) key.label else key.hint
                )
            } else key
        }
    }
}
