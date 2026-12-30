package com.myhelper.app.feature.keyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream

data class EmojiCategory(
    val icon: String,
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

object KeyboardEmojiData {
    val CATEGORIES: List<EmojiCategory> = listOf(
        EmojiCategory(
            icon = "😀",
            title = "Smileys",
            emojis = listOf(
                "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂", "🙂", "🙃",
                "😉", "😊", "😇", "🥰", "😍", "🤩", "😘", "😗", "😚", "😋",
                "😛", "😜", "🤪", "😝", "🤑", "🤗", "🤭", "🤫", "🤔", "🤐",
                "🤨", "😐", "😑", "😶", "😏", "😒", "🙄", "😬", "😌", "😔",
                "😪", "🤤", "😴", "😷", "🤒", "🤕", "🤢", "🤮", "🥵", "🥶",
                "😎", "🤓", "🧐", "😕", "😟", "🙁", "😮", "😯", "😲", "😳",
                "🥺", "😦", "😧", "😨", "😰", "😥", "😢", "😭", "😱", "😖",
                "😣", "😞", "😓", "😩", "😫", "😤", "😡", "😠", "🤬", "🤯"
            )
        ),
        EmojiCategory(
            icon = "👍",
            title = "Hands",
            emojis = listOf(
                "👋", "🤚", "🖐️", "✋", "🖖", "👌", "🤌", "🤏", "✌️", "🤞",
                "🤟", "🤘", "🤙", "👈", "👉", "👆", "👇", "☝️", "👍", "👎",
                "✊", "👊", "🤛", "🤜", "👏", "🙌", "👐", "🤲", "🤝", "🙏",
                "✍️", "💅", "💪", "🫶", "🫡", "🫂"
            )
        ),
        EmojiCategory(
            icon = "❤️",
            title = "Hearts",
            emojis = listOf(
                "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "💔",
                "❣️", "💕", "💞", "💓", "💗", "💖", "💘", "💝", "💟", "🔥",
                "✨", "🌟", "⭐", "💫", "🎉", "🎊", "💯", "👑", "🌹", "🌸"
            )
        ),
        EmojiCategory(
            icon = "🕌",
            title = "Culture",
            emojis = listOf(
                "🕌", "🕋", "🌙", "☪️", "🤲", "📿", "🇧🇩", "🇸🇦", "🇬🇧", "🇺🇸",
                "🏳️", "🕊️", "☀️", "🌈", "🌺", "🌼", "🌻", "🍀", "🍃", "☕",
                "🍵", "🍛", "🍚", " biryani", "🥭", "🍌", "🍎", "🍕", "🍔", "🎂"
            ).map { it.trim() }.filter { it != "biryani" }
        ),
        EmojiCategory(
            icon = "🐶",
            title = "Nature",
            emojis = listOf(
                "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼", "🐨", "🐯",
                "🦁", "🐮", "🐷", "🐸", "🐵", "🐔", "🐧", "🐦", "🦅", "🦆",
                "🦋", "🐝", "🐟", "🐬", "🐳", "🐢", "🌳", "🌴", "🌵", "🌊"
            )
        ),
        EmojiCategory(
            icon = "⚽",
            title = "Objects",
            emojis = listOf(
                "⚽", "🏏", "🎮", "🎧", "🎵", "🎸", "📱", "💻", "📷", "🎥",
                "⌚", "⏰", "💡", "🔑", "🔒", "📌", "📎", "✏️", "📝", "📚",
                "💰", "💳", "🎁", "🚗", "🏍️", "✈️", "🚀", "🏠", "❤️‍🔥", "✅"
            )
        )
    )

    val KITCHEN_BASE = listOf(
        "😀", "😂", "😍", "🥺", "😎", "😭", "😡", "🤔", "😴", "🤯",
        "❤️", "🔥", "🎉", "👑", "🌙", "⭐", "🌹", "☕", "🐱", "🙏"
    )

    val STICKERS: List<StickerSpec> = listOf(
        StickerSpec("salaam", "আসসালামু", "আলাইকুম", Color.parseColor("#0F766E"), Color.parseColor("#14B8A6"), "🤲"),
        StickerSpec("dhonnobad", "ধন্যবাদ!", "Thank You", Color.parseColor("#2563EB"), Color.parseColor("#38BDF8"), "🙏"),
        StickerSpec("bhalo", "খুব ভালো!", "Awesome", Color.parseColor("#059669"), Color.parseColor("#34D399"), "🔥"),
        StickerSpec("mashallah", "ما شاء الله", "MashAllah", Color.parseColor("#B45309"), Color.parseColor("#FBBF24"), "✨"),
        StickerSpec("jajakallah", "জাজাকাল্লাহ", "খায়ের", Color.parseColor("#7C3AED"), Color.parseColor("#C084FC"), "🌙"),
        StickerSpec("haha", "হাহাহা 😂", "LOL", Color.parseColor("#DB2777"), Color.parseColor("#FB7185"), "🤣"),
        StickerSpec("ok", "ঠিক আছে", "OK!", Color.parseColor("#0284C7"), Color.parseColor("#22D3EE"), "👌"),
        StickerSpec("love", "ভালোবাসা", "Love You", Color.parseColor("#E11D48"), Color.parseColor("#FB7185"), "❤️"),
        StickerSpec("gm", "শুভ সকাল", "Good Morning", Color.parseColor("#D97706"), Color.parseColor("#FDE047"), "☀️"),
        StickerSpec("gn", "শুভ রাত্রি", "Good Night", Color.parseColor("#1E3A8A"), Color.parseColor("#6366F1"), "🌌"),
        StickerSpec("wait", "একটু দাঁড়াও", "Wait a sec", Color.parseColor("#475569"), Color.parseColor("#94A3B8"), "⏳"),
        StickerSpec("inshallah", "إن شاء الله", "InshaAllah", Color.parseColor("#065F46"), Color.parseColor("#10B981"), "🕋")
    )

    fun renderStickerPng(context: Context, spec: StickerSpec): File {
        val dir = File(context.cacheDir, "kbd_stickers").apply { mkdirs() }
        val file = File(dir, "stk_${spec.id}.png")
        if (file.exists() && file.length() > 500L) return file

        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF(24f, 52f, size - 24f, size - 52f)
        paint.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), spec.startColor, spec.endColor, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect, 72f, 72f, paint)
        paint.shader = null

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            color = Color.argb(95, 255, 255, 255)
        }
        canvas.drawRoundRect(rect, 72f, 72f, strokePaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        textPaint.textSize = 132f
        canvas.drawText(spec.emoji, size / 2f, 222f, textPaint)
        textPaint.textSize = 62f
        canvas.drawText(spec.label, size / 2f, 322f, textPaint)
        textPaint.typeface = Typeface.DEFAULT
        textPaint.textSize = 40f
        textPaint.color = Color.argb(225, 255, 255, 255)
        canvas.drawText(spec.sub, size / 2f, 386f, textPaint)

        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
        }
        bmp.recycle()
        return file
    }

    fun renderEmojiKitchenCombo(context: Context, left: String, right: String): File {
        val dir = File(context.cacheDir, "kbd_stickers").apply { mkdirs() }
        val key = "${left.hashCode()}_${right.hashCode()}"
        val file = File(dir, "ek_$key.png")
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                Color.parseColor("#0EA5E9"),
                Color.parseColor("#8B5CF6"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(24f, 24f, size - 24f, size - 24f), 96f, 96f, bgPaint)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 176f
        }
        canvas.drawText(left, size * 0.34f, size * 0.56f, textPaint)
        canvas.drawText(right, size * 0.66f, size * 0.60f, textPaint)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 255, 255, 255) }
        canvas.drawCircle(size / 2f, size * 0.80f, 34f, badgePaint)
        val plusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4F46E5")
            textAlign = Paint.Align.CENTER
            textSize = 44f
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText("+", size / 2f, size * 0.83f, plusPaint)

        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
        }
        bmp.recycle()
        return file
    }

    /**
     * Converts emoji string to Google Emoji Kitchen gstatic filename codepoints (e.g. u1f600)
     */
    fun toKitchenCode(emoji: String): String {
        val cps = mutableListOf<String>()
        var i = 0
        while (i < emoji.length) {
            val cp = emoji.codePointAt(i)
            i += Character.charCount(cp)
            if (cp == 0xFE0F) continue
            cps += "u${cp.toString(16)}"
        }
        return cps.joinToString("-")
    }
}
