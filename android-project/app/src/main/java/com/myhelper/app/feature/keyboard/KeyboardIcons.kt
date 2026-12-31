package com.myhelper.app.feature.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable

/**
 * Crisp Gboard-style monochrome vector icons drawn on Android Canvas.
 * Replaces ugly Unicode emojis across the entire keyboard chrome, toolbar,
 * more-tools grid, text-editing pad, clipboard, and one-handed rail.
 */
enum class KbdIcon {
    GRID_MENU,
    CLOSE,
    BACK,
    MIC,
    EMOJI,
    STICKER,
    GIF,
    CLIPBOARD,
    SETTINGS,
    TRANSLATE,
    THEME,
    TEXT_EDIT,
    RESIZE,
    ONE_HANDED,
    FLOATING,
    SPLIT,
    KITCHEN,
    SHIFT,
    SHIFT_FILLED,
    BACKSPACE,
    ENTER,
    PIN,
    PIN_FILLED,
    DELETE,
    CHECK,
    UNDO,
    COPY,
    PASTE,
    CUT,
    ARROW_LEFT,
    ARROW_RIGHT,
    ARROW_UP,
    ARROW_DOWN,
    LINE_START,
    LINE_END,
    DRAG_MOVE,
    EXPAND,
    FLIP_SIDE,
    KEYBOARD_DOWN,
    ADD_PLUS
}

object KeyboardIcons {
    fun get(context: Context, icon: KbdIcon, color: Int, sizeDp: Float = 22f): Drawable {
        val density = context.resources.displayMetrics.density
        val px = (sizeDp * density).toInt().coerceAtLeast(16)
        return VectorKbdDrawable(icon, color, px)
    }

    private class VectorKbdDrawable(
        private val icon: KbdIcon,
        private val color: Int,
        private val sizePx: Int
    ) : Drawable() {
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = this@VectorKbdDrawable.color
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = this@VectorKbdDrawable.color
            style = Paint.Style.FILL
        }

        override fun getIntrinsicWidth(): Int = sizePx
        override fun getIntrinsicHeight(): Int = sizePx

        override fun draw(canvas: Canvas) {
            val b = bounds
            val s = minOf(b.width(), b.height()).toFloat().coerceAtLeast(1f)
            val ox = b.left + (b.width() - s) / 2f
            val oy = b.top + (b.height() - s) / 2f
            val u = s / 24f
            stroke.strokeWidth = 1.9f * u

            canvas.save()
            canvas.translate(ox, oy)
            when (icon) {
                KbdIcon.GRID_MENU -> {
                    val r = 2.2f * u
                    canvas.drawRoundRect(RectF(4f * u, 4f * u, 10.5f * u, 10.5f * u), r, r, fill)
                    canvas.drawRoundRect(RectF(13.5f * u, 4f * u, 20f * u, 10.5f * u), r, r, fill)
                    canvas.drawRoundRect(RectF(4f * u, 13.5f * u, 10.5f * u, 20f * u), r, r, fill)
                    canvas.drawRoundRect(RectF(13.5f * u, 13.5f * u, 20f * u, 20f * u), r, r, fill)
                }
                KbdIcon.CLOSE -> {
                    canvas.drawLine(6f * u, 6f * u, 18f * u, 18f * u, stroke)
                    canvas.drawLine(18f * u, 6f * u, 6f * u, 18f * u, stroke)
                }
                KbdIcon.BACK -> {
                    canvas.drawLine(19f * u, 12f * u, 5f * u, 12f * u, stroke)
                    val p = Path().apply {
                        moveTo(11f * u, 6f * u)
                        lineTo(5f * u, 12f * u)
                        lineTo(11f * u, 18f * u)
                    }
                    canvas.drawPath(p, stroke)
                }
                KbdIcon.MIC -> {
                    canvas.drawRoundRect(RectF(9f * u, 3.5f * u, 15f * u, 13.5f * u), 3f * u, 3f * u, fill)
                    val arc = RectF(6f * u, 6.5f * u, 18f * u, 16.5f * u)
                    canvas.drawArc(arc, 0f, 180f, false, stroke)
                    canvas.drawLine(12f * u, 16.5f * u, 12f * u, 20.5f * u, stroke)
                    canvas.drawLine(8.5f * u, 20.5f * u, 15.5f * u, 20.5f * u, stroke)
                }
                KbdIcon.EMOJI -> {
                    canvas.drawCircle(12f * u, 12f * u, 8.5f * u, stroke)
                    canvas.drawCircle(9.2f * u, 10f * u, 1.15f * u, fill)
                    canvas.drawCircle(14.8f * u, 10f * u, 1.15f * u, fill)
                    canvas.drawArc(RectF(8f * u, 9f * u, 16f * u, 16.5f * u), 20f, 140f, false, stroke)
                }
                KbdIcon.STICKER -> {
                    canvas.drawRoundRect(RectF(4f * u, 4f * u, 20f * u, 20f * u), 3.5f * u, 3.5f * u, stroke)
                    canvas.drawCircle(9.2f * u, 10f * u, 1.1f * u, fill)
                    canvas.drawCircle(14.8f * u, 10f * u, 1.1f * u, fill)
                    canvas.drawArc(RectF(8.5f * u, 10.5f * u, 15.5f * u, 15.5f * u), 15f, 150f, false, stroke)
                    val fold = Path().apply {
                        moveTo(20f * u, 14f * u)
                        lineTo(14f * u, 20f * u)
                    }
                    canvas.drawPath(fold, stroke)
                }
                KbdIcon.GIF -> {
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = this@VectorKbdDrawable.color
                        textSize = 9.5f * u
                        isFakeBoldText = true
                        textAlign = Paint.Align.CENTER
                    }
                    val fm = tp.fontMetrics
                    canvas.drawText("GIF", 12f * u, 12f * u - (fm.ascent + fm.descent) / 2f, tp)
                }
                KbdIcon.CLIPBOARD -> {
                    canvas.drawRoundRect(RectF(5.5f * u, 5.5f * u, 18.5f * u, 20f * u), 2.4f * u, 2.4f * u, stroke)
                    canvas.drawRoundRect(RectF(9f * u, 3.2f * u, 15f * u, 6.8f * u), 1.4f * u, 1.4f * u, fill)
                    canvas.drawLine(8.5f * u, 10.5f * u, 15.5f * u, 10.5f * u, stroke)
                    canvas.drawLine(8.5f * u, 14f * u, 15.5f * u, 14f * u, stroke)
                    canvas.drawLine(8.5f * u, 17.2f * u, 13f * u, 17.2f * u, stroke)
                }
                KbdIcon.SETTINGS -> {
                    canvas.drawCircle(12f * u, 12f * u, 3.1f * u, stroke)
                    canvas.drawCircle(12f * u, 12f * u, 6.6f * u, stroke)
                    for (i in 0 until 8) {
                        val a = Math.toRadians(i * 45.0)
                        val x1 = 12f * u + (6.6f * u * kotlin.math.cos(a)).toFloat()
                        val y1 = 12f * u + (6.6f * u * kotlin.math.sin(a)).toFloat()
                        val x2 = 12f * u + (9.2f * u * kotlin.math.cos(a)).toFloat()
                        val y2 = 12f * u + (9.2f * u * kotlin.math.sin(a)).toFloat()
                        canvas.drawLine(x1, y1, x2, y2, stroke.apply { strokeWidth = 2.4f * u })
                    }
                    stroke.strokeWidth = 1.9f * u
                }
                KbdIcon.TRANSLATE -> {
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = this@VectorKbdDrawable.color
                        textSize = 9.5f * u
                        isFakeBoldText = true
                    }
                    canvas.drawRoundRect(RectF(3.5f * u, 3.5f * u, 14.5f * u, 14.5f * u), 2f * u, 2f * u, stroke)
                    canvas.drawText("A", 5.8f * u, 12.5f * u, tp)
                    canvas.drawRoundRect(RectF(9.5f * u, 9.5f * u, 20.5f * u, 20.5f * u), 2f * u, 2f * u, fill)
                    val whiteTp = Paint(tp).apply { this.color = 0xFFFFFFFF.toInt() }
                    if (color == 0xFFFFFFFF.toInt()) whiteTp.color = 0xFF0F172A.toInt()
                    canvas.drawText("অ", 11.4f * u, 18.2f * u, whiteTp)
                }
                KbdIcon.THEME -> {
                    canvas.drawCircle(12f * u, 12f * u, 8.5f * u, stroke)
                    canvas.drawCircle(8.5f * u, 11f * u, 1.4f * u, fill)
                    canvas.drawCircle(12f * u, 8f * u, 1.4f * u, fill)
                    canvas.drawCircle(15.5f * u, 11f * u, 1.4f * u, fill)
                    canvas.drawCircle(14.5f * u, 15.5f * u, 1.8f * u, fill)
                }
                KbdIcon.TEXT_EDIT -> {
                    canvas.drawLine(12f * u, 4.5f * u, 12f * u, 19.5f * u, stroke)
                    canvas.drawLine(9.5f * u, 4.5f * u, 14.5f * u, 4.5f * u, stroke)
                    canvas.drawLine(9.5f * u, 19.5f * u, 14.5f * u, 19.5f * u, stroke)
                    val lp = Path().apply { moveTo(7.5f * u, 9f * u); lineTo(4f * u, 12f * u); lineTo(7.5f * u, 15f * u) }
                    val rp = Path().apply { moveTo(16.5f * u, 9f * u); lineTo(20f * u, 12f * u); lineTo(16.5f * u, 15f * u) }
                    canvas.drawPath(lp, stroke)
                    canvas.drawPath(rp, stroke)
                }
                KbdIcon.RESIZE -> {
                    canvas.drawRoundRect(RectF(4f * u, 6f * u, 20f * u, 18f * u), 2.2f * u, 2.2f * u, stroke)
                    val p1 = Path().apply { moveTo(7f * u, 12f * u); lineTo(10f * u, 9.5f * u); lineTo(10f * u, 14.5f * u); close() }
                    val p2 = Path().apply { moveTo(17f * u, 12f * u); lineTo(14f * u, 9.5f * u); lineTo(14f * u, 14.5f * u); close() }
                    canvas.drawPath(p1, fill)
                    canvas.drawPath(p2, fill)
                }
                KbdIcon.ONE_HANDED -> {
                    canvas.drawRoundRect(RectF(6f * u, 3.5f * u, 18f * u, 20.5f * u), 2.4f * u, 2.4f * u, stroke)
                    canvas.drawRect(RectF(8.5f * u, 12f * u, 15.5f * u, 17.5f * u), fill)
                }
                KbdIcon.FLOATING -> {
                    canvas.drawRoundRect(RectF(3.5f * u, 5f * u, 20.5f * u, 16.5f * u), 2.2f * u, 2.2f * u, stroke)
                    canvas.drawLine(7f * u, 9f * u, 9f * u, 9f * u, stroke)
                    canvas.drawLine(11f * u, 9f * u, 13f * u, 9f * u, stroke)
                    canvas.drawLine(15f * u, 9f * u, 17f * u, 9f * u, stroke)
                    canvas.drawLine(8f * u, 13f * u, 16f * u, 13f * u, stroke)
                    canvas.drawLine(8f * u, 20f * u, 16f * u, 20f * u, stroke)
                }
                KbdIcon.SPLIT -> {
                    canvas.drawRoundRect(RectF(3f * u, 6.5f * u, 10.5f * u, 17.5f * u), 2f * u, 2f * u, stroke)
                    canvas.drawRoundRect(RectF(13.5f * u, 6.5f * u, 21f * u, 17.5f * u), 2f * u, 2f * u, stroke)
                }
                KbdIcon.KITCHEN -> {
                    val star = Path().apply {
                        moveTo(12f * u, 3f * u)
                        lineTo(14.3f * u, 9.7f * u)
                        lineTo(21f * u, 12f * u)
                        lineTo(14.3f * u, 14.3f * u)
                        lineTo(12f * u, 21f * u)
                        lineTo(9.7f * u, 14.3f * u)
                        lineTo(3f * u, 12f * u)
                        lineTo(9.7f * u, 9.7f * u)
                        close()
                    }
                    canvas.drawPath(star, fill)
                }
                KbdIcon.SHIFT, KbdIcon.SHIFT_FILLED -> {
                    val p = Path().apply {
                        moveTo(12f * u, 4.5f * u)
                        lineTo(20f * u, 13f * u)
                        lineTo(15.3f * u, 13f * u)
                        lineTo(15.3f * u, 19.2f * u)
                        lineTo(8.7f * u, 19.2f * u)
                        lineTo(8.7f * u, 13f * u)
                        lineTo(4f * u, 13f * u)
                        close()
                    }
                    canvas.drawPath(p, if (icon == KbdIcon.SHIFT_FILLED) fill else stroke)
                }
                KbdIcon.BACKSPACE -> {
                    val p = Path().apply {
                        moveTo(8f * u, 5.5f * u)
                        lineTo(20.5f * u, 5.5f * u)
                        lineTo(20.5f * u, 18.5f * u)
                        lineTo(8f * u, 18.5f * u)
                        lineTo(3.5f * u, 12f * u)
                        close()
                    }
                    canvas.drawPath(p, stroke)
                    canvas.drawLine(11.2f * u, 9.5f * u, 16.5f * u, 14.5f * u, stroke)
                    canvas.drawLine(16.5f * u, 9.5f * u, 11.2f * u, 14.5f * u, stroke)
                }
                KbdIcon.ENTER -> {
                    val p = Path().apply {
                        moveTo(19f * u, 6.5f * u)
                        lineTo(19f * u, 13.5f * u)
                        lineTo(5.5f * u, 13.5f * u)
                    }
                    canvas.drawPath(p, stroke)
                    val tip = Path().apply {
                        moveTo(9.8f * u, 9.2f * u)
                        lineTo(5.2f * u, 13.5f * u)
                        lineTo(9.8f * u, 17.8f * u)
                    }
                    canvas.drawPath(tip, stroke)
                }
                KbdIcon.PIN, KbdIcon.PIN_FILLED -> {
                    val p = Path().apply {
                        moveTo(9f * u, 4f * u)
                        lineTo(15f * u, 4f * u)
                        lineTo(14.3f * u, 10f * u)
                        lineTo(17.5f * u, 13f * u)
                        lineTo(6.5f * u, 13f * u)
                        lineTo(9.7f * u, 10f * u)
                        close()
                    }
                    canvas.drawPath(p, if (icon == KbdIcon.PIN_FILLED) fill else stroke)
                    canvas.drawLine(12f * u, 13f * u, 12f * u, 20.5f * u, stroke)
                }
                KbdIcon.DELETE -> {
                    canvas.drawLine(5f * u, 7f * u, 19f * u, 7f * u, stroke)
                    canvas.drawLine(9.5f * u, 4.5f * u, 14.5f * u, 4.5f * u, stroke)
                    canvas.drawRoundRect(RectF(7f * u, 7f * u, 17f * u, 19.5f * u), 1.8f * u, 1.8f * u, stroke)
                    canvas.drawLine(10.3f * u, 10.5f * u, 10.3f * u, 16.2f * u, stroke)
                    canvas.drawLine(13.7f * u, 10.5f * u, 13.7f * u, 16.2f * u, stroke)
                }
                KbdIcon.CHECK -> {
                    val p = Path().apply {
                        moveTo(5f * u, 12.5f * u)
                        lineTo(10f * u, 17.5f * u)
                        lineTo(19f * u, 6.8f * u)
                    }
                    canvas.drawPath(p, stroke)
                }
                KbdIcon.UNDO -> {
                    canvas.drawArc(RectF(7f * u, 9f * u, 19f * u, 19f * u), 180f, 180f, false, stroke)
                    canvas.drawLine(7f * u, 9f * u, 11f * u, 9f * u, stroke)
                    val tip = Path().apply {
                        moveTo(8f * u, 5.5f * u)
                        lineTo(4.5f * u, 9f * u)
                        lineTo(8f * u, 12.5f * u)
                    }
                    canvas.drawPath(tip, stroke)
                }
                KbdIcon.COPY -> {
                    canvas.drawRoundRect(RectF(8.5f * u, 8.5f * u, 19f * u, 20f * u), 2f * u, 2f * u, stroke)
                    canvas.drawRoundRect(RectF(5f * u, 4f * u, 15.5f * u, 15.5f * u), 2f * u, 2f * u, stroke)
                }
                KbdIcon.PASTE -> {
                    canvas.drawRoundRect(RectF(5.5f * u, 6f * u, 18.5f * u, 20f * u), 2f * u, 2f * u, stroke)
                    canvas.drawRoundRect(RectF(9f * u, 3.5f * u, 15f * u, 7f * u), 1.5f * u, 1.5f * u, fill)
                }
                KbdIcon.CUT -> {
                    canvas.drawCircle(7.5f * u, 16.5f * u, 2.7f * u, stroke)
                    canvas.drawCircle(16.5f * u, 16.5f * u, 2.7f * u, stroke)
                    canvas.drawLine(9.5f * u, 14.5f * u, 16.5f * u, 5f * u, stroke)
                    canvas.drawLine(14.5f * u, 14.5f * u, 7.5f * u, 5f * u, stroke)
                }
                KbdIcon.ARROW_LEFT -> {
                    val p = Path().apply { moveTo(15f * u, 6f * u); lineTo(9f * u, 12f * u); lineTo(15f * u, 18f * u) }
                    canvas.drawPath(p, stroke)
                }
                KbdIcon.ARROW_RIGHT -> {
                    val p = Path().apply { moveTo(9f * u, 6f * u); lineTo(15f * u, 12f * u); lineTo(9f * u, 18f * u) }
                    canvas.drawPath(p, stroke)
                }
                KbdIcon.ARROW_UP -> {
                    val p = Path().apply { moveTo(6f * u, 15f * u); lineTo(12f * u, 9f * u); lineTo(18f * u, 15f * u) }
                    canvas.drawPath(p, stroke)
                }
                KbdIcon.ARROW_DOWN -> {
                    val p = Path().apply { moveTo(6f * u, 9f * u); lineTo(12f * u, 15f * u); lineTo(18f * u, 9f * u) }
                    canvas.drawPath(p, stroke)
                }
                KbdIcon.LINE_START -> {
                    canvas.drawLine(6f * u, 6f * u, 6f * u, 18f * u, stroke)
                    val p = Path().apply { moveTo(17f * u, 6.5f * u); lineTo(11f * u, 12f * u); lineTo(17f * u, 17.5f * u) }
                    canvas.drawPath(p, stroke)
                }
                KbdIcon.LINE_END -> {
                    canvas.drawLine(18f * u, 6f * u, 18f * u, 18f * u, stroke)
                    val p = Path().apply { moveTo(7f * u, 6.5f * u); lineTo(13f * u, 12f * u); lineTo(7f * u, 17.5f * u) }
                    canvas.drawPath(p, stroke)
                }
                KbdIcon.DRAG_MOVE -> {
                    canvas.drawCircle(12f * u, 12f * u, 2.5f * u, stroke)
                    val l = Path().apply { moveTo(7.5f * u, 9.5f * u); lineTo(4.5f * u, 12f * u); lineTo(7.5f * u, 14.5f * u) }
                    val r = Path().apply { moveTo(16.5f * u, 9.5f * u); lineTo(19.5f * u, 12f * u); lineTo(16.5f * u, 14.5f * u) }
                    val t = Path().apply { moveTo(9.5f * u, 7.5f * u); lineTo(12f * u, 4.5f * u); lineTo(14.5f * u, 7.5f * u) }
                    val bt = Path().apply { moveTo(9.5f * u, 16.5f * u); lineTo(12f * u, 19.5f * u); lineTo(14.5f * u, 16.5f * u) }
                    canvas.drawPath(l, stroke); canvas.drawPath(r, stroke); canvas.drawPath(t, stroke); canvas.drawPath(bt, stroke)
                }
                KbdIcon.EXPAND -> {
                    val p1 = Path().apply { moveTo(4f * u, 10f * u); lineTo(4f * u, 4f * u); lineTo(10f * u, 4f * u) }
                    val p2 = Path().apply { moveTo(20f * u, 14f * u); lineTo(20f * u, 20f * u); lineTo(14f * u, 20f * u) }
                    canvas.drawPath(p1, stroke); canvas.drawPath(p2, stroke)
                    canvas.drawLine(4f * u, 4f * u, 10f * u, 10f * u, stroke)
                    canvas.drawLine(20f * u, 20f * u, 14f * u, 14f * u, stroke)
                }
                KbdIcon.FLIP_SIDE -> {
                    canvas.drawLine(4f * u, 12f * u, 20f * u, 12f * u, stroke)
                    val l = Path().apply { moveTo(8.5f * u, 7.5f * u); lineTo(4f * u, 12f * u); lineTo(8.5f * u, 16.5f * u) }
                    val r = Path().apply { moveTo(15.5f * u, 7.5f * u); lineTo(20f * u, 12f * u); lineTo(15.5f * u, 16.5f * u) }
                    canvas.drawPath(l, stroke); canvas.drawPath(r, stroke)
                }
                KbdIcon.KEYBOARD_DOWN -> {
                    val p = Path().apply { moveTo(6f * u, 9f * u); lineTo(12f * u, 15f * u); lineTo(18f * u, 9f * u) }
                    canvas.drawPath(p, stroke)
                }
                KbdIcon.ADD_PLUS -> {
                    canvas.drawLine(12f * u, 5f * u, 12f * u, 19f * u, stroke)
                    canvas.drawLine(5f * u, 12f * u, 19f * u, 12f * u, stroke)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            stroke.alpha = alpha
            fill.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            stroke.colorFilter = colorFilter
            fill.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
