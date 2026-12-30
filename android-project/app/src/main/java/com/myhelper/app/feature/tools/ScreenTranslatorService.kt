package com.myhelper.app.feature.tools

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.myhelper.app.MainActivity
import com.myhelper.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class ScreenTranslatorService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var windowManager: WindowManager

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var screenWidth = 1080
    private var screenHeight = 2400
    private var screenDensity = 320

    private var bubbleView: View? = null
    private var selectorOverlay: View? = null
    private var resultCardView: View? = null
    private var targetLang = "bn"

    private fun refreshPhysicalDisplayMetrics() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.maximumWindowMetrics
            screenWidth = metrics.bounds.width().coerceAtLeast(320)
            screenHeight = metrics.bounds.height().coerceAtLeast(480)
            screenDensity = resources.configuration.densityDpi.coerceAtLeast(160)
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            screenWidth = dm.widthPixels.coerceAtLeast(320)
            screenHeight = dm.heightPixels.coerceAtLeast(480)
            screenDensity = dm.densityDpi.coerceAtLeast(160)
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        refreshPhysicalDisplayMetrics()
        ensureChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE_LANG -> {
                targetLang = intent.getStringExtra(EXTRA_TARGET_LANG) ?: targetLang
                return START_STICKY
            }
            ACTION_START -> {
                targetLang = intent.getStringExtra(EXTRA_TARGET_LANG) ?: "bn"
                val notif = buildNotification()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
                } else {
                    startForeground(NOTIF_ID, notif)
                }
                val code = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                @Suppress("DEPRECATION")
                val data = intent.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
                if (code == Activity.RESULT_OK && data != null) {
                    setupProjection(code, data)
                    showBubble()
                    _running.value = true
                } else {
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    private fun setupProjection(resultCode: Int, data: Intent) {
        releaseProjection()
        refreshPhysicalDisplayMetrics()
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val proj = mgr.getMediaProjection(resultCode, data) ?: return
        proj.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                mainHandler.post { stopSelf() }
            }
        }, mainHandler)
        val reader = ImageReader.newInstance(screenWidth, screenHeight, PixelFormat.RGBA_8888, 2)
        val display = proj.createVirtualDisplay(
            "MyHelperScreenTranslator",
            screenWidth,
            screenHeight,
            screenDensity,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            mainHandler
        )
        mediaProjection = proj
        imageReader = reader
        virtualDisplay = display
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun showBubble() {
        removeViewSafe(bubbleView)
        val sizePx = dp(50)
        val bubble = TextView(this).apply {
            text = "译"
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0E7490"))
                setStroke(dp(2), Color.parseColor("#7FF0E8"))
            }
            elevation = 14f
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenWidth - sizePx - dp(12)
            y = screenHeight / 3
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        bubble.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downX).toInt()
                    val dy = (ev.rawY - downY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    params.x = (startX + dx).coerceIn(0, screenWidth - sizePx)
                    params.y = (startY + dy).coerceIn(dp(24), screenHeight - sizePx - dp(24))
                    runCatching { windowManager.updateViewLayout(bubble, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        openSelectionOverlay()
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(bubble, params)
            bubbleView = bubble
        }
    }

    private fun openSelectionOverlay() {
        removeViewSafe(resultCardView)
        removeViewSafe(selectorOverlay)
        refreshPhysicalDisplayMetrics()
        bubbleView?.visibility = View.INVISIBLE

        val selector = object : View(this) {
            private val dimPaint = Paint().apply { color = Color.parseColor("#55000000") }
            private val borderPaint = Paint().apply {
                color = Color.parseColor("#7FF0E8")
                style = Paint.Style.STROKE
                strokeWidth = 6f
            }
            private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = dp(14).toFloat()
                textAlign = Paint.Align.CENTER
            }
            private val rect = RectF()
            private var startX = 0f
            private var startY = 0f
            private var dragging = false

            override fun onDraw(canvas: Canvas) {
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
                if (dragging) {
                    canvas.drawRect(rect, borderPaint)
                } else {
                    canvas.drawText("Drag across text to translate · Tap to cancel", width / 2f, dp(90).toFloat(), hintPaint)
                }
            }

            override fun onTouchEvent(event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = event.x
                        startY = event.y
                        rect.set(startX, startY, startX, startY)
                        dragging = true
                        invalidate()
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        rect.set(min(startX, event.x), min(startY, event.y), max(startX, event.x), max(startY, event.y))
                        invalidate()
                        return true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        dragging = false
                        removeViewSafe(selectorOverlay)
                        selectorOverlay = null
                        bubbleView?.visibility = View.VISIBLE
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        val loc = IntArray(2)
                        getLocationOnScreen(loc)
                        // Convert view-local selection coordinates into absolute physical screen coordinates
                        val absRect = RectF(
                            rect.left + loc[0],
                            rect.top + loc[1],
                            rect.right + loc[0],
                            rect.bottom + loc[1]
                        )
                        dragging = false
                        visibility = View.GONE
                        removeViewSafe(selectorOverlay)
                        selectorOverlay = null
                        if (absRect.width() < 24f || absRect.height() < 24f) {
                            bubbleView?.visibility = View.VISIBLE
                        } else {
                            mainHandler.postDelayed({
                                captureAndTranslate(absRect, screenWidth, screenHeight)
                            }, 280L)
                        }
                        return true
                    }
                }
                return false
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching {
            windowManager.addView(selector, params)
            selectorOverlay = selector
        }
    }

    private fun captureAndTranslate(absCrop: RectF, displayW: Int, displayH: Int) {
        val reader = imageReader
        if (reader == null) {
            bubbleView?.visibility = View.VISIBLE
            return
        }
        val image = runCatching { reader.acquireLatestImage() }.getOrNull()
        if (image == null) {
            bubbleView?.visibility = View.VISIBLE
            Toast.makeText(this, "Could not capture screen. Try again.", Toast.LENGTH_SHORT).show()
            return
        }

        val imgWidth = image.width
        val imgHeight = image.height
        val fullBitmap = try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * imgWidth
            val padded = Bitmap.createBitmap(
                imgWidth + rowPadding / pixelStride,
                imgHeight,
                Bitmap.Config.ARGB_8888
            )
            padded.copyPixelsFromBuffer(buffer)
            val exact = if (padded.width != imgWidth) {
                Bitmap.createBitmap(padded, 0, 0, imgWidth, imgHeight).also { padded.recycle() }
            } else {
                padded
            }
            exact
        } finally {
            image.close()
        }

        val scaleX = imgWidth.toFloat() / displayW.coerceAtLeast(1).toFloat()
        val scaleY = imgHeight.toFloat() / displayH.coerceAtLeast(1).toFloat()
        val left = (absCrop.left * scaleX).toInt().coerceIn(0, fullBitmap.width - 1)
        val top = (absCrop.top * scaleY).toInt().coerceIn(0, fullBitmap.height - 1)
        val w = (absCrop.width() * scaleX).toInt().coerceIn(1, fullBitmap.width - left)
        val h = (absCrop.height() * scaleY).toInt().coerceIn(1, fullBitmap.height - top)
        val cropped = Bitmap.createBitmap(fullBitmap, left, top, w, h)
        if (cropped !== fullBitmap) fullBitmap.recycle()

        bubbleView?.visibility = View.VISIBLE

        serviceScope.launch {
            val extracted = runCatching { runMlKitOcrOnBitmap(cropped) }.getOrDefault("")
            cropped.recycle()
            if (extracted.isBlank()) {
                withContext(Dispatchers.Main) {
                    showResultCard("No readable text found in selected area.", "")
                }
                return@launch
            }
            val translated = runCatching { googleTranslateViaHttp(extracted, targetLang) }
                .getOrElse { "Translation error. Check your internet." }
            withContext(Dispatchers.Main) {
                showResultCard(translated, extracted)
            }
        }
    }

    private fun showResultCard(translated: String, original: String) {
        removeViewSafe(resultCardView)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#0F172A"))
                setStroke(dp(1), Color.parseColor("#334155"))
            }
            elevation = 20f
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "Translation (${targetLang.uppercase()})"
            setTextColor(Color.parseColor("#7FF0E8"))
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val langToggle = TextView(this).apply {
            text = if (targetLang == "bn") "→ EN" else "→ BN"
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener {
                targetLang = if (targetLang == "bn") "en" else "bn"
                if (original.isNotBlank()) {
                    serviceScope.launch {
                        val re = runCatching { googleTranslateViaHttp(original, targetLang) }.getOrDefault(translated)
                        withContext(Dispatchers.Main) { showResultCard(re, original) }
                    }
                }
            }
        }
        val copyBtn = TextView(this).apply {
            text = "Copy"
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Screen Translation", translated))
                Toast.makeText(this@ScreenTranslatorService, "Copied", Toast.LENGTH_SHORT).show()
            }
        }
        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#F87171"))
            textSize = 15f
            setPadding(dp(10), dp(2), dp(4), dp(2))
            setOnClickListener {
                removeViewSafe(resultCardView)
                resultCardView = null
            }
        }
        header.addView(title)
        header.addView(langToggle)
        header.addView(copyBtn)
        header.addView(closeBtn)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
        }
        val body = TextView(this).apply {
            text = translated
            setTextColor(Color.WHITE)
            textSize = 15f
            setLineSpacing(4f, 1.2f)
        }
        scroll.addView(body)
        card.addView(header)
        card.addView(scroll)

        val params = WindowManager.LayoutParams(
            screenWidth - dp(32),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(76)
        }
        runCatching {
            windowManager.addView(card, params)
            resultCardView = card
        }
    }

    private fun removeViewSafe(view: View?) {
        if (view != null) {
            runCatching { windowManager.removeView(view) }
        }
    }

    private fun releaseProjection() {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            mgr.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Screen Translator", NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                }
            )
        }
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_vpn_tile)
        .setContentTitle("Screen Translator active")
        .setContentText("Tap the floating bubble to select & translate text.")
        .setOngoing(true)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                40,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE
            )
        )
        .addAction(
            0,
            "Stop",
            PendingIntent.getService(
                this,
                41,
                Intent(this, ScreenTranslatorService::class.java).apply { action = ACTION_STOP },
                PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        _running.value = false
        removeViewSafe(bubbleView)
        removeViewSafe(selectorOverlay)
        removeViewSafe(resultCardView)
        releaseProjection()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "myhelper_screen_translator"
        private const val NOTIF_ID = 4001
        const val ACTION_START = "com.myhelper.app.screen_translate.START"
        const val ACTION_STOP = "com.myhelper.app.screen_translate.STOP"
        const val ACTION_UPDATE_LANG = "com.myhelper.app.screen_translate.LANG"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_TARGET_LANG = "extra_target_lang"

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        fun stop(context: Context) {
            context.startService(Intent(context, ScreenTranslatorService::class.java).apply { action = ACTION_STOP })
        }
    }
}
