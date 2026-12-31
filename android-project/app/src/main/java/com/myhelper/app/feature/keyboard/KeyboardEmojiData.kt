package com.myhelper.app.feature.keyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class EmojiCategory(
    val title: String,
    val emojis: List<String>
)

data class StickerSpec(
    val id: String,
    val label: String,
    val sub: String,
    val startColor: Int,
    val endColor: Int,
    val emoji: String
)

data class GifAssetSpec(
    val id: String,
    val title: String,
    val assetPath: String
)

object KeyboardEmojiData {
    /**
     * Full Gboard-scale emoji collection (~620+ emojis across 9 categories).
     */
    val CATEGORIES: List<EmojiCategory> = listOf(
        EmojiCategory(
            title = "Smileys",
            emojis = listOf(
                "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂", "🙂", "🙃", "🫠", "😉",
                "😊", "😇", "🥰", "😍", "🤩", "😘", "😗", "☺️", "😚", "😙", "🥲", "😋",
                "😛", "😜", "🤪", "😝", "🤑", "🤗", "🤭", "🫢", "🫣", "🤫", "🤔", "🫡",
                "🤐", "🤨", "😐", "😑", "😶", "🫥", "😏", "😒", "🙄", "😬", "🤥", "😌",
                "😔", "😪", "🤤", "😴", "😷", "🤒", "🤕", "🤢", "🤮", "🤧", "🥵", "🥶",
                "🥴", "😵", "😵‍💫", "🤯", "🤠", "🥳", "🥸", "😎", "🤓", "🧐", "😕", "🫤",
                "😟", "🙁", "☹️", "😮", "😯", "😲", "😳", "🥺", "🥹", "😦", "😧", "😨",
                "😰", "😥", "😢", "😭", "😱", "😖", "😣", "😞", "😓", "😩", "😫", "🥱",
                "😤", "😡", "😠", "🤬", "😈", "👿", "💀", "☠️", "💩", "🤡", "👹", "👺",
                "👻", "👽", "👾", "🤖", "😺", "😸", "😹", "😻", "😼", "😽", "🙀", "😿",
                "😾", "🙈", "🙉", "🙊", "💋", "💌", "💘", "💝", "💖", "💗", "💓", "💞"
            )
        ),
        EmojiCategory(
            title = "People",
            emojis = listOf(
                "👋", "🤚", "🖐️", "✋", "🖖", "🫱", "🫲", "🫳", "🫴", "👌", "🤌", "🤏",
                "✌️", "🤞", "🫰", "🤟", "🤘", "🤙", "👈", "👉", "👆", "🖕", "👇", "☝️",
                "🫵", "👍", "👎", "✊", "👊", "🤛", "🤜", "👏", "🙌", "🫶", "👐", "🤲",
                "🤝", "🙏", "✍️", "💅", "🤳", "💪", "🦾", "🦵", "🦶", "👂", "🦻", "👃",
                "🧠", "🫀", "🫁", "🦷", "🦴", "👀", "👁️", "👅", "👄", "🫦", "👶", "🧒",
                "👦", "👧", "🧑", "👱", "👨", "🧔", "👩", "🧓", "👴", "👵", "🙍", "🙎",
                "🙅", "🙆", "💁", "🙋", "🧏", "🙇", "🤦", "🤷", "👮", "🕵️", "💂", "👷",
                "🤴", "👸", "👳", "👲", "🧕", "🤵", "👰", "🤰", "🤱", "👼", "🎅", "🤶",
                "🦸", "🦹", "🧙", "🧚", "🧛", "🧜", "🧝", "🧞", "🧟", "💆", "💇", "🚶",
                "🧍", "🧎", "🏃", "💃", "🕺", "👯", "🫂", "🗣️", "👤", "👥", "👫", "👬"
            )
        ),
        EmojiCategory(
            title = "Hearts",
            emojis = listOf(
                "❤️", "🧡", "💛", "💚", "💙", "💜", "🤎", "🖤", "🩶", "🤍", "🩷", "🩵",
                "💔", "❤️‍🔥", "❤️‍🩹", "❣️", "💕", "💞", "💓", "💗", "💖", "💘", "💝", "💟",
                "☮️", "✝️", "☪️", "🕉️", "☸️", "✡️", "🔯", "🕎", "☯️", "☦️", "🛐", "⛎",
                "🔥", "✨", "🌟", "⭐", "💫", "⚡", "💥", "💢", "💯", "🎉", "🎊", "🎈",
                "🎁", "🎀", "🏆", "🥇", "🥈", "🥉", "👑", "💎", "💍", "🌹", "🥀", "🌺",
                "🌸", "🌼", "🌻", "🌷", "🪻", "💐", "💮", "🪷", "🍀", "🌈", "☀️", "🌙"
            )
        ),
        EmojiCategory(
            title = "Animals",
            emojis = listOf(
                "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼", "🐻‍❄️", "🐨", "🐯", "🦁",
                "🐮", "🐷", "🐽", "🐸", "🐵", "🙈", "🙉", "🙊", "🐒", "🐔", "🐧", "🐦",
                "🐤", "🐣", "🐥", "🦆", "🦅", "🦉", "🦇", "🐺", "🐗", "🐴", "🦄", "🐝",
                "🪱", "🐛", "🦋", "🐌", "🐞", "🐜", "🪰", "🪲", "🪳", "🦟", "🦗", "🕷️",
                "🦂", "🐢", "🐍", "🦎", "🦖", "🦕", "🐙", "🦑", "🦐", "🦞", "🦀", "🐡",
                "🐠", "🐟", "🐬", "🐳", "🐋", "🦈", "🐊", "🐅", "🐆", "🦓", "🦍", "🦧",
                "🦣", "🐘", "🦛", "🦏", "🐪", "🐫", "🦒", "🦘", "🦬", "🐃", "🐂", "🐄",
                "🐎", "🐖", "🐏", "🐑", "🦙", "🐐", "🦌", "🐕", "🐩", "🦮", "🐈", "🐓",
                "🦃", "🦤", "🦚", "🦜", "🦢", "🦩", "🕊️", "🐇", "🦝", "🦨", "🦡", "🦫",
                "🌳", "🌲", "🌴", "🌵", "🌾", "🌿", "☘️", "🍁", "🍂", "🍃", "🌊", "❄️"
            )
        ),
        EmojiCategory(
            title = "Food",
            emojis = listOf(
                "🍏", "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🫐", "🍈", "🍒",
                "🍑", "🥭", "🍍", "🥥", "🥝", "🍅", "🍆", "🥑", "🥦", "🥬", "🥒", "🌶️",
                "🫑", "🌽", "🥕", "🫒", "🧄", "🧅", "🥔", "🍠", "🥐", "🥯", "🍞", "🥖",
                "🥨", "🧀", "🥚", "🍳", "🧈", "🥞", "🧇", "🥓", "🥩", "🍗", "🍖", "🦴",
                "🌭", "🍔", "🍟", "🍕", "🫓", "🥪", "🥙", "🧆", "🌮", "🌯", "TAM", "🥗",
                "🥘", "🫕", "🥫", "🍝", "🍜", "🍲", "🍛", "🍣", "🍱", "🥟", "🦪", "🍤",
                "🍙", "🍚", "🍘", "🍥", "🥠", "🥮", "🍢", "🍡", "🍧", "🍨", "🍦", "🥧",
                "🧁", "🍰", "🎂", "🍮", "🍭", "🍬", "🍫", "🍿", "🍩", "🍪", "🌰", "🥜",
                "🍯", "🥛", "🍼", "🫖", "☕", "🍵", "🧃", "🥤", "🧋", "🍶", "🍾", "🥂"
            ).filter { it != "TAM" }
        ),
        EmojiCategory(
            title = "Travel",
            emojis = listOf(
                "🚗", "🚕", "🚙", "🚌", "🚎", "🏎️", "🚓", "🚑", "🚒", "🚐", "🛻", "🚚",
                "🚛", "🚜", "🏍️", "🛵", "🚲", "🛴", "🚂", "🚃", "🚄", "🚅", "🚆", "🚇",
                "✈️", "🛫", "🛬", "🛩️", "🚀", "🛸", "🚁", "🛶", "⛵", "🚤", "🛳️", "🚢",
                "🏠", "🏡", "🏢", "🏣", "🏤", "🏥", "🏦", "🏨", "🏩", "🏪", "🏫", "🏬",
                "🏭", "🏯", "🏰", "💒", "🗼", "🗽", "⛪", "🕌", "🛕", "🕍", "⛩️", "🕋",
                "⛲", "⛺", "🌁", "🌃", "🏙️", "🌄", "🌅", "🌆", "🌇", "🌉", "🗺️", "🧭",
                "🏔️", "⛰️", "🌋", "🗻", "🏕️", "🏖️", "🏜️", "🏝️", "🏞️", "🏟️", "⛽", "🚦"
            )
        ),
        EmojiCategory(
            title = "Objects",
            emojis = listOf(
                "⌚", "📱", "📲", "💻", "⌨️", "🖥️", "🖨️", "🖱️", "TRACK", "💾", "💿", "📀",
                "📷", "📸", "📹", "🎥", "📽️", "📞", "☎️", "📟", "📠", "📺", "📻", "🎙️",
                "⏱️", "⏲️", "⏰", "🕰️", "⌛", "⏳", "📡", "🔋", "🔌", "💡", "🔦", "🕯️",
                "💰", "🪙", "💴", "💵", "💶", "💷", "💸", "💳", "🧾", "💎", "⚖️", "🧰",
                "🔧", "🔨", "⚒️", "🛠️", "⛏️", "🔩", "⚙️", "🔗", "⛓️", "🧲", "🔫", "💣",
                "🔒", "🔓", "🔏", "🔐", "🔑", "🗝️", "📌", "📍", "📎", "🖇️", "✂️", "📏",
                "📐", "📝", "✏️", "✒️", "🖊️", "🖌️", "🖍️", "📁", "📂", "📄", "📃", "📚",
                "📖", "📓", "📔", "📒", "📕", "📗", "📘", "📙", "🔍", "🔎", "📧", "📦"
            ).filter { it != "TRACK" }
        ),
        EmojiCategory(
            title = "Activities",
            emojis = listOf(
                "⚽", "🏀", "🏈", "⚾", "🥎", "🎾", "🏐", "🏉", "🥏", "🎱", "🪀", "🏓",
                "🏸", "🏒", "🏑", "🥍", "🏏", "🪃", "🥅", "⛳", "🪁", "🏹", "🎣", "🤿",
                "🥊", "🥋", "🎽", "🛹", "🛼", "🛷", "⛸️", "🎿", "🎮", "🕹️", "🎲", "🧩",
                "♟️", "🎯", "🎳", "🎵", "🎶", "🎼", "🎤", "🎧", "🎷", "🎸", "🎹", "🎺",
                "🎻", "🥁", "🎬", "🎨", "🎭", "🎪", "🎟️", "🎫", "🏅", "🎖️", "🏆", "📿"
            )
        ),
        EmojiCategory(
            title = "Flags",
            emojis = listOf(
                "🇧🇩", "🇸🇦", "🇵🇰", "🇮🇳", "🇦🇪", "🇶🇦", "🇰🇼", "🇴🇲", "🇧🇭", "🇯🇴", "🇪🇬", "🇹🇷",
                "🇲🇾", "🇮🇩", "🇸🇬", "🇬🇧", "🇺🇸", "🇨🇦", "🇦🇺", "🇩🇪", "🇫🇷", "🇮🇹", "🇪🇸", "🇵🇹",
                "🇳🇱", "🇧🇪", "🇨🇭", "🇸🇪", "🇳🇴", "🇩🇰", "🇯🇵", "🇰🇷", "🇨🇳", "🇹🇭", "🇻🇳", "🇵🇭",
                "🇳🇵", "🇱🇰", "🇦🇫", "🇮🇷", "🇮🇶", "🇵🇸", "🇲🇦", "🇩🇿", "🇹🇳", "🇳🇬", "🇿🇦", "🇧🇷",
                "✅", "❌", "⭕", "❗", "❓", "‼️", "⁉️", "⚠️", "🚫", "♻️", "✔️", "➕"
            )
        )
    )

    val KITCHEN_BASE = listOf(
        "😀", "😂", "🤣", "😍", "🥰", "😘", "🥺", "😎", "😭", "😡",
        "🤔", "😴", "🤯", "🥳", "😇", "😱", "🤗", "🙏", "🔥", "❤️",
        "💔", "⭐", "🌙", "👑", "🎉", "🌹", "☕", "🐱", "🐶", "👻"
    )

    // Official Google Emoji Kitchen CDN release dates (newest popular sets first)
    private val KITCHEN_DATES = listOf(
        "20231113", "20230818", "20230418", "20220815", "20211115", "20201001"
    )

    val GIF_ASSETS: List<GifAssetSpec> = listOf(
        GifAssetSpec("hello", "Hello", "gifs/hello.gif"),
        GifAssetSpec("love", "Love U", "gifs/love.gif"),
        GifAssetSpec("thanks", "Thanks", "gifs/thanks.gif"),
        GifAssetSpec("haha", "Haha", "gifs/haha.gif"),
        GifAssetSpec("wow", "Wow", "gifs/wow.gif"),
        GifAssetSpec("ok", "OK", "gifs/ok.gif"),
        GifAssetSpec("sorry", "Sorry", "gifs/sorry.gif"),
        GifAssetSpec("bye", "Bye", "gifs/bye.gif"),
        GifAssetSpec("fire", "Fire", "gifs/fire.gif"),
        GifAssetSpec("cool", "Cool", "gifs/cool.gif"),
        GifAssetSpec("yes", "Yes", "gifs/yes.gif"),
        GifAssetSpec("no", "Nope", "gifs/no.gif"),
        GifAssetSpec("good", "Nice", "gifs/good.gif"),
        GifAssetSpec("wait", "Wait", "gifs/wait.gif"),
        GifAssetSpec("congrats", "Bravo", "gifs/congrats.gif"),
        GifAssetSpec("miss", "Miss U", "gifs/miss.gif")
    )

    val STICKERS: List<StickerSpec> = listOf(
        StickerSpec("salaam", "আসসালামু", "আলাইকুম", Color.parseColor("#0F766E"), Color.parseColor("#14B8A6"), "🤲"),
        StickerSpec("dhonnobad", "ধন্যবাদ!", "Thank You", Color.parseColor("#2563EB"), Color.parseColor("#38BDF8"), "🙏"),
        StickerSpec("bhalo", "খুব ভালো!", "Awesome", Color.parseColor("#059669"), Color.parseColor("#34D399"), "🔥"),
        StickerSpec("mashallah", "ما شاء الله", "MashAllah", Color.parseColor("#B45309"), Color.parseColor("#FBBF24"), "✨"),
        StickerSpec("jajakallah", "জাজাকাল্লাহ", "খায়ের", Color.parseColor("#7C3AED"), Color.parseColor("#C084FC"), "🌙"),
        StickerSpec("haha", "হাহাহা", "LOL", Color.parseColor("#DB2777"), Color.parseColor("#FB7185"), "🤣"),
        StickerSpec("ok", "ঠিক আছে", "OK!", Color.parseColor("#0284C7"), Color.parseColor("#22D3EE"), "👌"),
        StickerSpec("love", "ভালোবাসা", "Love You", Color.parseColor("#E11D48"), Color.parseColor("#FB7185"), "❤️"),
        StickerSpec("gm", "শুভ সকাল", "Good Morning", Color.parseColor("#D97706"), Color.parseColor("#FDE047"), "☀️"),
        StickerSpec("gn", "শুভ রাত্রি", "Good Night", Color.parseColor("#1E3A8A"), Color.parseColor("#6366F1"), "🌌"),
        StickerSpec("wait", "একটু দাঁড়াও", "Wait a sec", Color.parseColor("#475569"), Color.parseColor("#94A3B8"), "⏳"),
        StickerSpec("inshallah", "إن شاء الله", "InshaAllah", Color.parseColor("#065F46"), Color.parseColor("#10B981"), "🕋")
    )

    fun copyGifAssetToCache(context: Context, spec: GifAssetSpec): File? {
        val dir = File(context.cacheDir, "kbd_stickers").apply { mkdirs() }
        val file = File(dir, "gif_${spec.id}.gif")
        if (file.exists() && file.length() > 500L) return file
        return runCatching {
            context.assets.open(spec.assetPath).use { input ->
                FileOutputStream(file).use { out -> input.copyTo(out) }
            }
            file
        }.getOrNull()
    }

    /**
     * Fetches the REAL Google Emoji Kitchen fused PNG from Google's official gstatic CDN
     * (trying both orders A_B and B_A), caching locally for instant repeat use.
     * Falls back seamlessly to a crisp blended fusion PNG if offline or pair unavailable.
     */
    fun fetchOrRenderKitchenCombo(context: Context, first: String, second: String): File {
        val dir = File(context.cacheDir, "kbd_stickers").apply { mkdirs() }
        val hex1 = toCodepointHex(first)
        val hex2 = toCodepointHex(second)
        val cacheFile = File(dir, "ek_${hex1}_${hex2}.png")
        if (cacheFile.exists() && cacheFile.length() > 1500L) return cacheFile

        val urlCandidates = buildList {
            for (date in KITCHEN_DATES) {
                add("https://www.gstatic.com/android/keyboard/emojikitchen/$date/u$hex1/u${hex1}_u$hex2.png")
                add("https://www.gstatic.com/android/keyboard/emojikitchen/$date/u$hex2/u${hex2}_u$hex1.png")
            }
        }
        for (urlStr in urlCandidates) {
            val ok = downloadPng(urlStr, cacheFile)
            if (ok) return cacheFile
        }
        return renderLocalKitchenFallback(cacheFile, first, second)
    }

    private fun toCodepointHex(emoji: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < emoji.length) {
            val cp = emoji.codePointAt(i)
            i += Character.charCount(cp)
            if (cp == 0xFE0F) continue
            if (sb.isNotEmpty()) sb.append("-u")
            sb.append(Integer.toHexString(cp).lowercase())
        }
        return sb.toString()
    }

    private fun downloadPng(urlStr: String, outFile: File): Boolean {
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 4500
                instanceFollowRedirects = true
            }
            if (conn.responseCode == 200) {
                val bytes = conn.inputStream.use { it.readBytes() }
                conn.disconnect()
                if (bytes.size > 1500 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte()) {
                    FileOutputStream(outFile).use { it.write(bytes) }
                    return@runCatching true
                }
            }
            conn.disconnect()
            false
        }.getOrDefault(false)
    }

    private fun renderLocalKitchenFallback(file: File, first: String, second: String): File {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size / 2f, size / 2f, size * 0.48f,
                intArrayOf(Color.parseColor("#FFFFFF"), Color.parseColor("#E0F2FE"), Color.parseColor("#BAE6FD")),
                floatArrayOf(0f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(size / 2f, size / 2f, size * 0.46f, bg)

        val tpMain = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 270f
            textAlign = Paint.Align.CENTER
        }
        c.drawText(first, size * 0.47f, size * 0.65f, tpMain)

        val tpBadge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 148f
            textAlign = Paint.Align.CENTER
        }
        c.drawText(second, size * 0.70f, size * 0.41f, tpBadge)

        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        return file
    }

    fun renderStickerPng(context: Context, spec: StickerSpec): File {
        val dir = File(context.cacheDir, "kbd_stickers").apply { mkdirs() }
        val file = File(dir, "stk_${spec.id}.png")
        if (file.exists() && file.length() > 500L) return file

        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), spec.startColor, spec.endColor, Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(RectF(24f, 24f, size - 24f, size - 24f), 96f, 96f, bg)

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 8f
        }
        c.drawRoundRect(RectF(36f, 36f, size - 36f, size - 36f), 84f, 84f, stroke)

        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 145f
            textAlign = Paint.Align.CENTER
        }
        c.drawText(spec.emoji, size / 2f, 210f, emojiPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 72f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText(spec.label, size / 2f, 345f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText(spec.sub, size / 2f, 415f, subPaint)

        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 92, it) }
        return file
    }
}
