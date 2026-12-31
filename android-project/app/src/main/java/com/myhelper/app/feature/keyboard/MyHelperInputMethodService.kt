package com.myhelper.app.feature.keyboard

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import com.myhelper.app.MainActivity
import org.json.JSONArray
import java.io.File
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.math.abs

private enum class KbdPage { ALPHA, SYMBOLS_1, SYMBOLS_2, NUMPAD }

private enum class KbdPanel {
    KEYS,
    MORE_TOOLS,
    EMOJI,
    EMOJI_KITCHEN,
    GIF,
    STICKERS,
    CLIPBOARD,
    TEXT_EDIT,
    TRANSLATE,
    RESIZE,
    THEMES
}

class MyHelperInputMethodService : InputMethodService() {
    private lateinit var prefs: KeyboardPrefs
    private lateinit var dictEngine: KeyboardDictionaryEngine
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newCachedThreadPool()

    private var rootFrame: FrameLayout? = null
    private var floatingCardView: View? = null
    private var toolbarContainer: LinearLayout? = null
    private var contentContainer: FrameLayout? = null

    private var page: KbdPage = KbdPage.ALPHA
    private var panel: KbdPanel = KbdPanel.KEYS
    private var shifted = false
    private var capsLock = false
    private var selectMode = false
    private var emojiCategoryIndex = 0
    private var kitchenFirst = "😀"
    private var kitchenSecond = "❤️"
    private var kitchenPreviewFile: File? = null
    private var kitchenLoading = false
    private var translatePreview = ""
    private var translateInputText = ""
    private var lastAppliedPrefsVersion = -1
    private var keyPopupWindow: PopupWindow? = null
    private var optionPopupWindow: PopupWindow? = null
    private var optionOptionViews: List<TextView> = emptyList()
    private var optionValues: List<String> = emptyList()
    private var optionShortcut: KeyAction? = null
    private var optionSelectedIdx = -1
    private var optionOriginX = 0f
    private var optionOriginY = 0f
    private val banglaRegular by lazy {
        runCatching { Typeface.createFromAsset(assets, "fonts/NotoSansBengali-Regular.ttf") }
            .getOrDefault(Typeface.DEFAULT)
    }
    private val banglaBold by lazy {
        runCatching { Typeface.createFromAsset(assets, "fonts/NotoSansBengali-Bold.ttf") }
            .getOrDefault(Typeface.DEFAULT_BOLD)
    }
    private fun containsBangla(s: String): Boolean = s.any { it.code in 0x0980..0x09FF }

    private var spaceDownX = 0f
    private var spaceLastCursorX = 0f
    private var spaceSwipingCursor = false
    private var backspaceRepeatRunnable: Runnable? = null

    private var currentImeAction: Int = EditorInfo.IME_ACTION_DONE
    private var lastNavBarBottomPx: Int = 0
    private var dockedPaddingTarget: View? = null
    private var lastAppliedFloatingState: Boolean? = null

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val txt = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
            if (txt.isNotBlank()) prefs.addClipboardItem(txt)
        }
    }

    override fun onCreate() {
        super.onCreate()
        instanceRef = WeakReference(this)
        prefs = KeyboardPrefs(this)
        dictEngine = KeyboardDictionaryEngine(this, prefs)
        dictEngine.preload()
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.addPrimaryClipChangedListener(clipListener)
        }
    }

    override fun onDestroy() {
        cancelRepeat()
        dismissKeyPopup()
        dismissOptionPopup()
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.removePrimaryClipChangedListener(clipListener)
        }
        ioExec.shutdownNow()
        if (instanceRef?.get() === this) instanceRef = null
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        lastAppliedPrefsVersion = runCatching { prefs.versionBump }.getOrDefault(0)
        val root = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
            clipChildren = false
            clipToPadding = false
            setBackgroundColor(Color.TRANSPARENT)
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            if (nav != lastNavBarBottomPx) {
                lastNavBarBottomPx = nav
                // Never tear down / rebuild the view tree synchronously inside onApplyWindowInsets.
                root.post { applyDockedBottomPadding() }
            }
            insets
        }
        rootFrame = root
        runCatching { rebuildShell() }.onFailure {
            // Auto-recover to safe docked mode if a saved layout/background caused a failure
            runCatching {
                prefs.layoutMode = KeyboardLayoutMode.NORMAL
                prefs.customBgPath = ""
                rebuildShell()
            }
        }
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        runCatching {
            instanceRef = WeakReference(this)
            currentImeAction = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
            if (prefs.versionBump != lastAppliedPrefsVersion) {
                lastAppliedPrefsVersion = prefs.versionBump
                dictEngine.refreshLearned()
            }
            val inputType = info?.inputType ?: 0
            if ((inputType and android.text.InputType.TYPE_MASK_CLASS) == android.text.InputType.TYPE_CLASS_NUMBER ||
                (inputType and android.text.InputType.TYPE_MASK_CLASS) == android.text.InputType.TYPE_CLASS_PHONE
            ) {
                page = KbdPage.NUMPAD
            } else if (!restarting) {
                page = KbdPage.ALPHA
            }
            panel = KbdPanel.KEYS
            selectMode = false
            rebuildShell()
            flushPendingVoiceText()
        }.onFailure {
            runCatching {
                prefs.layoutMode = KeyboardLayoutMode.NORMAL
                panel = KbdPanel.KEYS
                page = KbdPage.ALPHA
                rebuildShell()
            }
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        cancelRepeat()
        dismissKeyPopup()
        dismissOptionPopup()
        super.onFinishInputView(finishingInput)
    }

    /**
     * Critical fix for Floating Keyboard clipping & touch passthrough:
     * In FLOATING mode, the IME window spans the full screen transparently so the floating
     * card can be dragged anywhere from bottom to very top without ever disappearing, while
     * touches outside the card pass straight through to the underlying app.
     */
    override fun onComputeInsets(outInsets: Insets) {
        val root = rootFrame
        val card = floatingCardView
        if (prefs.layoutMode == KeyboardLayoutMode.FLOATING &&
            root != null && card != null &&
            root.height > 0 && card.width > 0 && card.height > 0
        ) {
            val handled = runCatching {
                val winLoc = IntArray(2)
                card.getLocationInWindow(winLoc)
                val rect = Rect(
                    winLoc[0],
                    winLoc[1],
                    winLoc[0] + card.width,
                    winLoc[1] + card.height
                )
                outInsets.contentTopInsets = root.height
                outInsets.visibleTopInsets = root.height
                outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
                outInsets.touchableRegion.set(rect)
                true
            }.getOrDefault(false)
            if (handled) return
        }
        super.onComputeInsets(outInsets)
    }

    private fun flushPendingVoiceText() {
        val text = pendingVoiceText ?: return
        val ic = currentInputConnection
        if (ic != null) {
            pendingVoiceText = null
            ic.commitText("$text ", 1)
            updateSuggestions()
        } else {
            mainHandler.postDelayed({
                val retry = pendingVoiceText ?: return@postDelayed
                val retryIc = currentInputConnection ?: return@postDelayed
                pendingVoiceText = null
                retryIc.commitText("$retry ", 1)
                updateSuggestions()
            }, 260L)
        }
    }

    private fun effectiveBottomInsetPx(): Int {
        if (lastNavBarBottomPx > 0) return lastNavBarBottomPx
        val resId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (resId > 0) {
            val h = resources.getDimensionPixelSize(resId)
            // Keep reasonable clearance on gesture-nav phones (usually 15-48dp)
            h.coerceIn(dp(16), dp(48))
        } else dp(20)
    }

    private fun currentTheme(): KeyboardThemeSpec = KeyboardThemes.byId(prefs.themeId)

    private fun applyDockedBottomPadding() {
        val target = dockedPaddingTarget ?: return
        if (prefs.layoutMode == KeyboardLayoutMode.FLOATING) return
        val navBottom = effectiveBottomInsetPx() + dp(12)
        target.setPadding(target.paddingLeft, target.paddingTop, target.paddingRight, navBottom)
    }

    private fun rebuildShell() {
        val root = rootFrame ?: return
        dismissKeyPopup()
        dismissOptionPopup()
        root.removeAllViews()
        floatingCardView = null
        dockedPaddingTarget = null

        val theme = currentTheme()
        val mode = prefs.layoutMode
        val isFloating = mode == KeyboardLayoutMode.FLOATING
        val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(320)
        val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(480)

        // Always use FrameLayout.LayoutParams because InputMethodService's mInputFrame is a FrameLayout.
        val rootH = if (isFloating) screenH else FrameLayout.LayoutParams.WRAP_CONTENT
        val existingLp = root.layoutParams
        if (existingLp is FrameLayout.LayoutParams) {
            if (existingLp.height != rootH || existingLp.width != FrameLayout.LayoutParams.MATCH_PARENT) {
                existingLp.width = FrameLayout.LayoutParams.MATCH_PARENT
                existingLp.height = rootH
                root.layoutParams = existingLp
            }
        } else {
            root.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, rootH)
        }
        if (lastAppliedFloatingState != isFloating) {
            lastAppliedFloatingState = isFloating
            if (isFloating) {
                root.post {
                    runCatching {
                        window?.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, screenH)
                    }
                }
            }
        }
        root.setBackgroundColor(if (isFloating) Color.TRANSPARENT else theme.bg)

        // Outer keyboard container
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            background = buildKeyboardBackground(theme, isFloating)
            if (isFloating) {
                elevation = dpF(16f)
            }
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(44)
            )
            setPadding(dp(6), dp(2), dp(6), dp(2))
        }
        toolbarContainer = topBar

        val content = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            clipChildren = false
            clipToPadding = false
        }
        contentContainer = content

        card.addView(topBar)
        card.addView(content)

        if (isFloating) {
            val dragBar = buildFloatingDragBar(theme, card, screenW, screenH)
            card.addView(dragBar)

            val cardW = (screenW * prefs.floatingWidthRatio).toInt().coerceIn(dp(240), screenW - dp(8))
            val lp = FrameLayout.LayoutParams(cardW, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            }
            card.translationX = prefs.floatingOffsetX.toFloat()
            card.translationY = -prefs.floatingOffsetY.toFloat().coerceAtLeast(dpF(24f))
            floatingCardView = card
            root.addView(card, lp)
            card.post {
                clampFloatingTranslation(card, screenW, screenH)
                requestRefreshInsets()
            }
        } else {
            val navBottom = effectiveBottomInsetPx() + dp(12)
            if (mode == KeyboardLayoutMode.ONE_HANDED_LEFT || mode == KeyboardLayoutMode.ONE_HANDED_RIGHT) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.BOTTOM
                    setBackgroundColor(theme.bg)
                    setPadding(dp(4), 0, dp(4), navBottom)
                }
                val isLeft = mode == KeyboardLayoutMode.ONE_HANDED_LEFT
                val rail = buildOneHandedRail(theme, isLeft)
                val kbdLp = LinearLayout.LayoutParams((screenW * 0.81f).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
                val railLp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                if (isLeft) {
                    row.addView(card, kbdLp)
                    row.addView(rail, railLp)
                } else {
                    row.addView(rail, railLp)
                    row.addView(card, kbdLp)
                }
                root.addView(row, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
                dockedPaddingTarget = row
            } else {
                card.setPadding(dp(3), dp(2), dp(3), navBottom)
                root.addView(card, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
                dockedPaddingTarget = card
            }
        }

        renderCurrentView()
    }

    private fun clampFloatingTranslation(card: View, screenW: Int, screenH: Int) {
        val maxX = ((screenW - card.width) / 2f).coerceAtLeast(0f)
        card.translationX = card.translationX.coerceIn(-maxX, maxX)
        val maxUp = (screenH - card.height - dp(48)).coerceAtLeast(0).toFloat()
        card.translationY = card.translationY.coerceIn(-maxUp, -dpF(12f))
    }

    private fun requestRefreshInsets() {
        rootFrame?.requestLayout()
    }

    private fun buildKeyboardBackground(theme: KeyboardThemeSpec, isFloating: Boolean): Drawable {
        val strokeColor = Color.parseColor("#2DD4BF")
        val baseGd = GradientDrawable().apply {
            setColor(theme.bg)
            if (isFloating) {
                cornerRadius = dpF(18f)
                setStroke(dp(3), strokeColor)
            }
        }
        val bgPath = prefs.customBgPath
        if (bgPath.isNotBlank()) {
            val file = File(bgPath)
            if (file.exists()) {
                val bmp = runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    var sample = 1
                    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                    while (maxDim / sample > 1024) sample *= 2
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(file.absolutePath, opts)
                }.getOrNull()
                if (bmp != null) {
                    val bmpDrawable = RoundedBitmapDrawableFactory.create(resources, bmp).apply {
                        gravity = Gravity.FILL
                        if (isFloating) cornerRadius = dpF(18f)
                    }
                    val scrimAlpha = ((1f - prefs.customBgOpacity.coerceIn(0.15f, 1f)) * 220f)
                        .toInt().coerceIn(30, 220)
                    val scrim = GradientDrawable().apply {
                        setColor(Color.argb(scrimAlpha, Color.red(theme.bg), Color.green(theme.bg), Color.blue(theme.bg)))
                        if (isFloating) {
                            cornerRadius = dpF(18f)
                            setStroke(dp(3), strokeColor)
                        }
                    }
                    return LayerDrawable(arrayOf(bmpDrawable, scrim))
                }
            }
        }
        return baseGd
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildFloatingDragBar(theme: KeyboardThemeSpec, card: View, screenW: Int, screenH: Int): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(4), dp(12), dp(8))
        }
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(theme.keyBg)
                cornerRadius = dpF(20f)
                setStroke(dp(1), Color.parseColor("#2DD4BF"))
            }
            setPadding(dp(14), dp(5), dp(14), dp(5))
        }
        pill.addView(ImageView(this).apply {
            setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, KbdIcon.ARROW_LEFT, theme.toolbarIcon, 16f))
        })
        pill.addView(ImageView(this).apply {
            setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, KbdIcon.DRAG_MOVE, Color.parseColor("#2DD4BF"), 18f))
            setPadding(dp(10), 0, dp(10), 0)
        })
        pill.addView(ImageView(this).apply {
            setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, KbdIcon.ARROW_RIGHT, theme.toolbarIcon, 16f))
        })

        var startX = 0f
        var startY = 0f
        var initTx = 0f
        var initTy = 0f
        pill.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = ev.rawX
                    startY = ev.rawY
                    initTx = card.translationX
                    initTy = card.translationY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    card.translationX = initTx + (ev.rawX - startX)
                    card.translationY = initTy + (ev.rawY - startY)
                    clampFloatingTranslation(card, screenW, screenH)
                    requestRefreshInsets()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    prefs.floatingOffsetX = card.translationX.toInt()
                    prefs.floatingOffsetY = (-card.translationY).toInt().coerceAtLeast(16)
                    requestRefreshInsets()
                    true
                }
                else -> false
            }
        }

        // Dock back button right beside drag handle
        val dockBtn = iconButton(KbdIcon.EXPAND, theme.toolbarIcon, 30, 18f) {
            prefs.layoutMode = KeyboardLayoutMode.NORMAL
            prefs.bumpVersion()
            rebuildShell()
        }
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        bar.addView(pill)
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        bar.addView(dockBtn)
        return bar
    }

    private fun buildOneHandedRail(theme: KeyboardThemeSpec, isLeft: Boolean): LinearLayout {
        val rail = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(theme.bg)
        }
        rail.addView(iconButton(KbdIcon.EXPAND, theme.toolbarIcon, 40, 22f) {
            prefs.layoutMode = KeyboardLayoutMode.NORMAL
            rebuildShell()
        })
        rail.addView(View(this), LinearLayout.LayoutParams(1, dp(10)))
        rail.addView(iconButton(KbdIcon.FLIP_SIDE, theme.toolbarIcon, 40, 22f) {
            prefs.layoutMode = if (isLeft) KeyboardLayoutMode.ONE_HANDED_RIGHT else KeyboardLayoutMode.ONE_HANDED_LEFT
            rebuildShell()
        })
        rail.addView(View(this), LinearLayout.LayoutParams(1, dp(10)))
        rail.addView(iconButton(KbdIcon.FLOATING, theme.toolbarIcon, 40, 20f) {
            prefs.layoutMode = KeyboardLayoutMode.FLOATING
            rebuildShell()
        })
        return rail
    }

    private fun renderCurrentView() {
        val theme = currentTheme()
        renderToolbar(theme)
        val container = contentContainer ?: return
        container.removeAllViews()
        container.setBackgroundColor(theme.bg) // Solid opaque backing so zero ghosting behind emojis/panels!

        val view = when (panel) {
            KbdPanel.KEYS -> buildKeysView(theme)
            KbdPanel.MORE_TOOLS -> buildMoreToolsGrid(theme)
            KbdPanel.EMOJI -> buildEmojiPanel(theme)
            KbdPanel.EMOJI_KITCHEN -> buildEmojiKitchenPanel(theme)
            KbdPanel.GIF -> buildGifPanel(theme)
            KbdPanel.STICKERS -> buildStickerPanel(theme)
            KbdPanel.CLIPBOARD -> buildClipboardPanel(theme)
            KbdPanel.TEXT_EDIT -> buildTextEditPad(theme)
            KbdPanel.TRANSLATE -> buildTranslatePanel(theme)
            KbdPanel.RESIZE -> buildResizePanel(theme)
            KbdPanel.THEMES -> buildThemesPanel(theme)
        }
        container.addView(view)
        floatingCardView?.post { requestRefreshInsets() }
    }

    /**
     * Gboard-exact top bar:
     * - Default (KEYS): [4-square Grid Icon]  [Suggestions / Quick Clipboard]  [Crisp Mic Icon]
     * - Tools open (MORE_TOOLS): [X] [Sticker] [GIF] [Clipboard] [Settings] [Translate] [Mic]
     * NO Google 'G' search icon! NO emoji icons!
     */
    private fun renderToolbar(theme: KeyboardThemeSpec) {
        val bar = toolbarContainer ?: return
        bar.removeAllViews()
        bar.setBackgroundColor(theme.toolbarBg)

        if (panel == KbdPanel.MORE_TOOLS) {
            bar.addView(iconButton(KbdIcon.CLOSE, theme.toolbarIcon, 38, 20f) {
                panel = KbdPanel.KEYS
                renderCurrentView()
            })
            val tools = listOf(
                KbdIcon.STICKER to { panel = KbdPanel.STICKERS; renderCurrentView() },
                KbdIcon.GIF to { panel = KbdPanel.GIF; renderCurrentView() },
                KbdIcon.CLIPBOARD to { panel = KbdPanel.CLIPBOARD; renderCurrentView() },
                KbdIcon.SETTINGS to { openKeyboardSettings() },
                KbdIcon.TRANSLATE to { panel = KbdPanel.TRANSLATE; renderCurrentView() }
            )
            tools.forEach { (ic, act) ->
                val iv = iconButton(ic, theme.toolbarIcon, 38, 21f, act)
                bar.addView(iv, LinearLayout.LayoutParams(0, dp(38), 1f))
            }
            bar.addView(iconButton(KbdIcon.MIC, theme.toolbarIcon, 38, 21f) { launchVoiceTyping() })
            return
        }

        // Standard Gboard bar: [Grid Menu] [Suggestions] [Mic]
        val leftIcon = if (panel == KbdPanel.KEYS) KbdIcon.GRID_MENU else KbdIcon.BACK
        bar.addView(iconButton(leftIcon, theme.toolbarIcon, 38, 20f) {
            panel = if (panel == KbdPanel.KEYS) KbdPanel.MORE_TOOLS else KbdPanel.KEYS
            renderCurrentView()
        })

        val centerScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), 0, dp(4), 0)
        }
        strip.tag = "suggestions_strip"
        centerScroll.addView(strip)
        bar.addView(centerScroll)

        bar.addView(iconButton(KbdIcon.MIC, theme.toolbarIcon, 38, 21f) { launchVoiceTyping() })
        populateSuggestionsInto(strip, theme)
    }

    private fun updateSuggestions() {
        val bar = toolbarContainer ?: return
        val strip = bar.findViewWithTag<LinearLayout>("suggestions_strip") ?: return
        populateSuggestionsInto(strip, currentTheme())
    }

    private fun populateSuggestionsInto(strip: LinearLayout, theme: KeyboardThemeSpec) {
        strip.removeAllViews()
        val word = currentWordBeforeCursor()
        if (word.isEmpty()) {
            // Show subtle latest clipboard chip if available (matches Screenshot 3!)
            val latest = prefs.getClipboardItems().firstOrNull()?.text.orEmpty()
            if (latest.isNotBlank()) {
                val chip = TextView(this).apply {
                    text = latest.replace("\n", " ").take(26)
                    setTextColor(theme.keyText)
                    textSize = 13f
                    maxLines = 1
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        setColor(theme.keyBg)
                        cornerRadius = dpF(16f)
                    }
                    setPadding(dp(14), dp(5), dp(14), dp(5))
                    setOnClickListener {
                        vibrateKey()
                        currentInputConnection?.commitText(latest, 1)
                    }
                }
                strip.addView(chip)
            }
            return
        }
        val suggestions = dictEngine.suggest(
            prefix = word,
            activeLang = prefs.currentLanguage,
            multilingual = prefs.multilingualSuggestions,
            limit = 4
        )
        suggestions.forEachIndexed { idx, s ->
            val tv = TextView(this).apply {
                text = s
                setTextColor(if (idx == 0) theme.accent else theme.keyText)
                textSize = 14.5f
                typeface = if (containsBangla(s)) {
                    if (idx == 0) banglaBold else banglaRegular
                } else {
                    if (idx == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                }
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(4), dp(14), dp(4))
                setOnClickListener {
                    vibrateKey()
                    replaceCurrentWord(s)
                    dictEngine.recordWord(s)
                }
            }
            strip.addView(tv)
        }
    }

    private fun buildKeysView(theme: KeyboardThemeSpec): View {
        val lang = prefs.currentLanguage
        val rows = when (page) {
            KbdPage.ALPHA -> when (lang) {
                KeyboardLang.ENGLISH -> KeyboardLayouts.englishRows(shifted || capsLock, prefs.showNumberRow)
                KeyboardLang.BANGLA_PROBHAT -> KeyboardLayouts.banglaProbhatRows(shifted || capsLock, prefs.showNumberRow)
                KeyboardLang.ARABIC -> KeyboardLayouts.arabicRows(shifted || capsLock, prefs.showNumberRow)
            }
            KbdPage.SYMBOLS_1 -> KeyboardLayouts.symbols1Rows(lang)
            KbdPage.SYMBOLS_2 -> KeyboardLayouts.symbols2Rows(lang)
            KbdPage.NUMPAD -> KeyboardLayouts.numpadRows(lang)
        }

        val isSplit = prefs.layoutMode == KeyboardLayoutMode.SPLIT && page != KbdPage.NUMPAD
        val rowHeightPx = dp(((if (prefs.showNumberRow && page == KbdPage.ALPHA) 44 else 49) * prefs.heightScale).toInt())

        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setBackgroundColor(theme.bg)
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }

        rows.forEachIndexed { rowIdx, rowKeys ->
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                clipChildren = false
                clipToPadding = false
                val h = if (prefs.showNumberRow && page == KbdPage.ALPHA && rowIdx == 0) {
                    (rowHeightPx * 0.80f).toInt()
                } else {
                    rowHeightPx
                }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h).apply {
                    topMargin = dp(5)
                }
            }

            // Slight side indent on 9-key middle row (matching Gboard & Ridmik Screenshot 8)
            val isAlphaMiddleRow = page == KbdPage.ALPHA && (
                (prefs.showNumberRow && rowIdx == 2) || (!prefs.showNumberRow && rowIdx == 1)
                ) && rowKeys.size == 9
            if (isAlphaMiddleRow) {
                rowLayout.addView(View(this), LinearLayout.LayoutParams(0, 1, 0.42f))
            }

            val splitPoint = rowKeys.size / 2
            rowKeys.forEachIndexed { colIdx, spec ->
                if (isSplit && colIdx == splitPoint && spec.action != KeyAction.SPACE) {
                    rowLayout.addView(View(this), LinearLayout.LayoutParams(dp(42), 1))
                }
                val isNumRow = prefs.showNumberRow && page == KbdPage.ALPHA && rowIdx == 0
                val keyView = buildKeyView(spec, theme, lang, isNumRow)
                rowLayout.addView(
                    keyView,
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, spec.weight).apply {
                        leftMargin = dp(2.5f)
                        rightMargin = dp(2.5f)
                    }
                )
            }

            if (isAlphaMiddleRow) {
                rowLayout.addView(View(this), LinearLayout.LayoutParams(0, 1, 0.42f))
            }
            wrapper.addView(rowLayout)
        }
        return wrapper
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildKeyView(
        spec: KeySpec,
        theme: KeyboardThemeSpec,
        lang: KeyboardLang,
        isNumberRow: Boolean
    ): View {
        val isSpecial = spec.action != KeyAction.CHAR && spec.action != KeyAction.SPACE
        val isEnter = spec.action == KeyAction.ENTER
        val normalBgColor = when {
            isEnter -> theme.accent
            spec.action == KeyAction.SHIFT && (shifted || capsLock) -> theme.accent
            spec.action == KeyAction.SPACE -> theme.keyBg
            isSpecial -> theme.keySpecialBg
            else -> theme.keyBg
        }

        val frame = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(normalBgColor)
                cornerRadius = if (isEnter) dpF(22f) else dpF(8f)
            }
            elevation = if (spec.action == KeyAction.CHAR) dpF(1f) else 0f
        }

        // Choose crisp vector icon for special keys (NO ugly emojis!)
        val specialIcon: KbdIcon? = when (spec.action) {
            KeyAction.SHIFT -> if (capsLock || shifted) KbdIcon.SHIFT_FILLED else KbdIcon.SHIFT
            KeyAction.BACKSPACE -> KbdIcon.BACKSPACE
            KeyAction.ENTER -> KbdIcon.ENTER
            KeyAction.EMOJI -> KbdIcon.EMOJI
            else -> null
        }

        if (specialIcon != null) {
            val iconColor = when {
                isEnter -> theme.accentText
                spec.action == KeyAction.SHIFT && (shifted || capsLock) -> theme.accentText
                else -> theme.keyText
            }
            val iv = ImageView(this).apply {
                setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, specialIcon, iconColor, 21f))
                scaleType = ImageView.ScaleType.CENTER
            }
            frame.addView(iv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        } else {
            val tv = TextView(this).apply {
                text = spec.label
                gravity = Gravity.CENTER
                includeFontPadding = false
                maxLines = if (spec.action == KeyAction.NUMPAD) 2 else 1
                setTextColor(theme.keyText)
                val baseSp = when {
                    spec.action == KeyAction.SPACE -> 13.5f
                    spec.action == KeyAction.NUMPAD -> 10f
                    spec.action == KeyAction.SYMBOLS || spec.action == KeyAction.SYMBOLS_2 || spec.action == KeyAction.ALPHA -> 13.5f
                    isNumberRow -> 17f
                    lang == KeyboardLang.BANGLA_PROBHAT -> 19.5f
                    lang == KeyboardLang.ARABIC -> 20f
                    else -> 21f
                }
                setTextSize(TypedValue.COMPLEX_UNIT_SP, baseSp * prefs.fontScale)
                if (lang == KeyboardLang.BANGLA_PROBHAT || containsBangla(spec.label)) {
                    typeface = banglaRegular
                }
                if (spec.action == KeyAction.SPACE) alpha = 0.85f
            }
            frame.addView(tv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }

        // Top-right subtle hint for secondary char (NEVER shortcut emojis!)
        if (prefs.showSecondaryHints && !spec.hint.isNullOrBlank() && spec.action == KeyAction.CHAR) {
            val hintTv = TextView(this).apply {
                text = spec.hint
                setTextColor(theme.keyHintText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f * prefs.fontScale.coerceAtMost(1.12f))
                if (containsBangla(spec.hint)) {
                    typeface = banglaRegular
                }
                includeFontPadding = false
                setPadding(0, dp(2), dp(3.5f), 0)
            }
            frame.addView(hintTv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END))
        }

        // Handle Spacebar swipe (language switch) + drag-cursor move
        if (spec.action == KeyAction.SPACE) {
            frame.setOnTouchListener { v, ev ->
                when (ev.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.background = GradientDrawable().apply { setColor(theme.keyPressedBg); cornerRadius = dpF(8f) }
                        spaceDownX = ev.rawX
                        spaceLastCursorX = ev.rawX
                        spaceSwipingCursor = false
                        vibrateKey()
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = ev.rawX - spaceDownX
                        if (!prefs.spacebarSwipeSwitchesLang && abs(dx) > dpF(16f)) {
                            spaceSwipingCursor = true
                            val step = ev.rawX - spaceLastCursorX
                            if (abs(step) > dpF(11f)) {
                                moveCursor(if (step > 0) 1 else -1)
                                spaceLastCursorX = ev.rawX
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        v.background = GradientDrawable().apply { setColor(normalBgColor); cornerRadius = dpF(8f) }
                        val dx = ev.rawX - spaceDownX
                        if (prefs.spacebarSwipeSwitchesLang && abs(dx) > dpF(38f)) {
                            val next = prefs.cycleNextLanguage(if (dx > 0) 1 else -1)
                            prefs.currentLanguage = next
                            shifted = false
                            capsLock = false
                            renderCurrentView()
                        } else if (!spaceSwipingCursor) {
                            handleSpacePress()
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        v.background = GradientDrawable().apply { setColor(normalBgColor); cornerRadius = dpF(8f) }
                        true
                    }
                    else -> false
                }
            }
            return frame
        }

        // Handle Backspace repeat
        if (spec.action == KeyAction.BACKSPACE) {
            frame.setOnTouchListener { v, ev ->
                when (ev.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.background = GradientDrawable().apply { setColor(theme.keyPressedBg); cornerRadius = dpF(8f) }
                        vibrateKey()
                        deleteOneChar()
                        startBackspaceRepeat()
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.background = GradientDrawable().apply { setColor(normalBgColor); cornerRadius = dpF(8f) }
                        cancelRepeat()
                        true
                    }
                    else -> false
                }
            }
            return frame
        }

        // Gboard-exact press-hold -> popup options -> SLIDE finger onto option -> RELEASE to execute immediately!
        var longPressTriggered = false
        val longPressRunnable = Runnable {
            val opts = buildList {
                if (spec.longPressOptions.isNotEmpty()) {
                    addAll(spec.longPressOptions)
                }
            }
            if (opts.isNotEmpty() || spec.shortcutAction != null) {
                longPressTriggered = true
                dismissKeyPopup()
                vibrateLong()
                showDragOptionPopup(frame, opts, spec.shortcutAction, theme)
            }
        }

        frame.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    longPressTriggered = false
                    v.background = GradientDrawable().apply {
                        setColor(theme.keyPressedBg)
                        cornerRadius = if (isEnter) dpF(22f) else dpF(8f)
                    }
                    vibrateKey()
                    if (spec.action == KeyAction.CHAR && prefs.keyPopup) {
                        showKeyPopup(v, spec.label, theme)
                    }
                    optionOriginX = ev.rawX
                    optionOriginY = ev.rawY
                    if (spec.longPressOptions.isNotEmpty() || spec.shortcutAction != null) {
                        mainHandler.postDelayed(longPressRunnable, 230L)
                    }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (longPressTriggered && optionOptionViews.isNotEmpty()) {
                        updateDragOptionSelection(ev.rawX, ev.rawY, theme)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    v.background = GradientDrawable().apply {
                        setColor(normalBgColor)
                        cornerRadius = if (isEnter) dpF(22f) else dpF(8f)
                    }
                    dismissKeyPopup()
                    if (longPressTriggered) {
                        executeSelectedDragOption()
                        dismissOptionPopup()
                    } else {
                        performKeyAction(spec)
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    v.background = GradientDrawable().apply {
                        setColor(normalBgColor)
                        cornerRadius = if (isEnter) dpF(22f) else dpF(8f)
                    }
                    dismissKeyPopup()
                    dismissOptionPopup()
                    true
                }
                else -> false
            }
        }
        return frame
    }

    private fun showKeyPopup(anchor: View, label: String, theme: KeyboardThemeSpec) {
        dismissKeyPopup()
        val tv = TextView(this).apply {
            text = label
            setTextColor(theme.keyText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(theme.keyPressedBg)
                cornerRadius = dpF(10f)
                setStroke(dp(1), theme.borderColor)
            }
            elevation = dpF(8f)
        }
        val w = (anchor.width + dp(14)).coerceAtLeast(dp(44))
        val h = dp(54)
        val pw = PopupWindow(tv, w, h, false).apply {
            isTouchable = false
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
        runCatching {
            pw.showAsDropDown(anchor, -(w - anchor.width) / 2, -(anchor.height + h + dp(4)))
            keyPopupWindow = pw
        }
    }

    private fun dismissKeyPopup() {
        runCatching { keyPopupWindow?.dismiss() }
        keyPopupWindow = null
    }

    private fun showDragOptionPopup(
        anchor: View,
        options: List<String>,
        shortcut: KeyAction?,
        theme: KeyboardThemeSpec
    ) {
        dismissOptionPopup()
        val displayItems = options.ifEmpty {
            when (shortcut) {
                KeyAction.COPY -> listOf("Copy")
                KeyAction.PASTE -> listOf("Paste")
                KeyAction.CUT -> listOf("Cut")
                KeyAction.SELECT_ALL -> listOf("Select All")
                KeyAction.UNDO -> listOf("Undo")
                else -> emptyList()
            }
        }
        if (displayItems.isEmpty()) return

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(theme.toolbarBg)
                cornerRadius = dpF(14f)
                setStroke(dp(1), theme.accent)
            }
            elevation = dpF(12f)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }

        val tvs = mutableListOf<TextView>()
        displayItems.forEachIndexed { idx, opt ->
            val tv = TextView(this).apply {
                text = opt
                textSize = if (opt.length > 2) 12.5f else 18f
                typeface = if (containsBangla(opt)) {
                    if (idx == 0) banglaBold else banglaRegular
                } else {
                    if (idx == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                }
                gravity = Gravity.CENTER
                setTextColor(if (idx == 0) theme.accentText else theme.keyText)
                background = GradientDrawable().apply {
                    setColor(if (idx == 0) theme.accent else Color.TRANSPARENT)
                    cornerRadius = dpF(10f)
                }
                val minW = if (opt.length > 2) dp(64) else dp(40)
                minimumWidth = minW
                setPadding(dp(10), dp(8), dp(10), dp(8))
            }
            tvs.add(tv)
            row.addView(tv)
        }

        optionOptionViews = tvs
        optionValues = displayItems
        optionShortcut = shortcut
        optionSelectedIdx = 0

        row.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val pwW = row.measuredWidth
        val pwH = row.measuredHeight
        val pw = PopupWindow(row, pwW, pwH, false).apply {
            isTouchable = false
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
        val loc = IntArray(2)
        anchor.getLocationInWindow(loc)
        val xOff = ((anchor.width - pwW) / 2).coerceIn(-loc[0] + dp(6), resources.displayMetrics.widthPixels - loc[0] - pwW - dp(6))
        runCatching {
            pw.showAsDropDown(anchor, xOff, -(anchor.height + pwH + dp(8)))
            optionPopupWindow = pw
        }
    }

    private fun updateDragOptionSelection(fingerRawX: Float, fingerRawY: Float, theme: KeyboardThemeSpec) {
        val count = optionOptionViews.size
        if (count <= 1) return
        val dx = fingerRawX - optionOriginX
        val dyUp = (optionOriginY - fingerRawY).coerceAtLeast(0f)
        val stepPx = dpF(40f)
        // Support both horizontal slide AND diagonal/upward drag toward the popup row
        val effectiveDelta = if (abs(dx) >= dpF(10f)) dx else dyUp * 0.75f
        val idx = (Math.round(effectiveDelta / stepPx)).coerceIn(0, count - 1)
        if (idx == optionSelectedIdx) return
        optionSelectedIdx = idx
        optionOptionViews.forEachIndexed { i, tv ->
            val sel = i == idx
            val label = tv.text?.toString().orEmpty()
            tv.setTextColor(if (sel) theme.accentText else theme.keyText)
            tv.typeface = if (containsBangla(label)) {
                if (sel) banglaBold else banglaRegular
            } else {
                if (sel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
            tv.background = GradientDrawable().apply {
                setColor(if (sel) theme.accent else Color.TRANSPARENT)
                cornerRadius = dpF(10f)
            }
        }
        vibrateKey()
    }

    private fun executeSelectedDragOption() {
        val idx = optionSelectedIdx
        if (idx < 0 || idx >= optionValues.size) return
        val chosen = optionValues[idx]
        val ic = currentInputConnection ?: return
        when (chosen) {
            "Copy" -> performShortcut(KeyAction.COPY, ic)
            "Paste" -> performShortcut(KeyAction.PASTE, ic)
            "Cut" -> performShortcut(KeyAction.CUT, ic)
            "Select All" -> performShortcut(KeyAction.SELECT_ALL, ic)
            "Undo" -> performShortcut(KeyAction.UNDO, ic)
            else -> {
                ic.commitText(chosen, 1)
                updateSuggestions()
            }
        }
    }

    private fun dismissOptionPopup() {
        runCatching { optionPopupWindow?.dismiss() }
        optionPopupWindow = null
        optionOptionViews = emptyList()
        optionValues = emptyList()
        optionShortcut = null
        optionSelectedIdx = -1
    }

    private fun performKeyAction(spec: KeySpec) {
        val ic = currentInputConnection ?: return
        when (spec.action) {
            KeyAction.CHAR -> {
                ic.commitText(spec.output, 1)
                if (shifted && !capsLock && page == KbdPage.ALPHA) {
                    shifted = false
                    renderCurrentView()
                }
                updateSuggestions()
            }
            KeyAction.SHIFT -> {
                if (shifted && !capsLock) {
                    capsLock = true
                } else if (capsLock) {
                    capsLock = false
                    shifted = false
                } else {
                    shifted = true
                }
                renderCurrentView()
            }
            KeyAction.ENTER -> handleEnter(ic)
            KeyAction.SYMBOLS -> {
                page = KbdPage.SYMBOLS_1
                renderCurrentView()
            }
            KeyAction.SYMBOLS_2 -> {
                page = KbdPage.SYMBOLS_2
                renderCurrentView()
            }
            KeyAction.NUMPAD -> {
                page = KbdPage.NUMPAD
                renderCurrentView()
            }
            KeyAction.ALPHA -> {
                page = KbdPage.ALPHA
                renderCurrentView()
            }
            KeyAction.EMOJI -> {
                panel = KbdPanel.EMOJI
                renderCurrentView()
            }
            KeyAction.COPY, KeyAction.PASTE, KeyAction.CUT, KeyAction.SELECT_ALL, KeyAction.UNDO -> {
                performShortcut(spec.action, ic)
            }
            else -> Unit
        }
    }

    private fun performShortcut(action: KeyAction, ic: InputConnection) {
        when (action) {
            KeyAction.COPY -> {
                ic.performContextMenuAction(android.R.id.copy)
                Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
            }
            KeyAction.CUT -> {
                ic.performContextMenuAction(android.R.id.cut)
                Toast.makeText(this, "Cut", Toast.LENGTH_SHORT).show()
            }
            KeyAction.PASTE -> {
                val ok = ic.performContextMenuAction(android.R.id.paste)
                if (!ok) {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val txt = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
                    if (txt.isNotEmpty()) ic.commitText(txt, 1)
                }
                Toast.makeText(this, "Pasted", Toast.LENGTH_SHORT).show()
            }
            KeyAction.SELECT_ALL -> {
                ic.performContextMenuAction(android.R.id.selectAll)
            }
            KeyAction.UNDO -> {
                val ok = ic.performContextMenuAction(android.R.id.undo)
                if (!ok) {
                    val now = SystemClock.uptimeMillis()
                    ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_Z, 0, KeyEvent.META_CTRL_ON))
                    ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_Z, 0, KeyEvent.META_CTRL_ON))
                }
            }
            else -> Unit
        }
    }

    private fun handleSpacePress() {
        val ic = currentInputConnection ?: return
        val word = currentWordBeforeCursor()
        if (word.length >= 2) {
            dictEngine.recordWord(word)
            if (prefs.autocorrect) {
                val best = dictEngine.suggest(word, prefs.currentLanguage, prefs.multilingualSuggestions, 1).firstOrNull()
                if (best != null && !best.equals(word, ignoreCase = true) && best.length <= word.length + 2) {
                    replaceCurrentWord(best)
                    return
                }
            }
        }
        ic.commitText(" ", 1)
        updateSuggestions()
    }

    private fun handleEnter(ic: InputConnection) {
        val action = currentImeAction
        if (action == EditorInfo.IME_ACTION_SEARCH ||
            action == EditorInfo.IME_ACTION_SEND ||
            action == EditorInfo.IME_ACTION_GO ||
            action == EditorInfo.IME_ACTION_DONE
        ) {
            if (!ic.performEditorAction(action)) {
                ic.commitText("\n", 1)
            }
        } else {
            ic.commitText("\n", 1)
        }
    }

    private fun deleteOneChar() {
        val ic = currentInputConnection ?: return
        val sel = ic.getSelectedText(0)
        if (!sel.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
        updateSuggestions()
    }

    private fun startBackspaceRepeat() {
        cancelRepeat()
        val r = object : Runnable {
            override fun run() {
                deleteOneChar()
                mainHandler.postDelayed(this, 60L)
            }
        }
        backspaceRepeatRunnable = r
        mainHandler.postDelayed(r, 360L)
    }

    private fun cancelRepeat() {
        backspaceRepeatRunnable?.let { mainHandler.removeCallbacks(it) }
        backspaceRepeatRunnable = null
    }

    private fun moveCursor(delta: Int) {
        val ic = currentInputConnection ?: return
        val keyCode = if (delta < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        if (selectMode) {
            ic.sendKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, keyCode, 0, KeyEvent.META_SHIFT_ON))
            ic.sendKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_UP, keyCode, 0, KeyEvent.META_SHIFT_ON))
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }

    private fun currentWordBeforeCursor(): String {
        val before = currentInputConnection?.getTextBeforeCursor(32, 0)?.toString().orEmpty()
        if (before.isEmpty()) return ""
        val sb = StringBuilder()
        for (i in before.length - 1 downTo 0) {
            val ch = before[i]
            if (ch.isWhitespace() || ch in ".,!?;:()[]{}।،\"'") break
            sb.append(ch)
        }
        return sb.reverse().toString()
    }

    private fun replaceCurrentWord(newWord: String) {
        val ic = currentInputConnection ?: return
        val cur = currentWordBeforeCursor()
        if (cur.isNotEmpty()) ic.deleteSurroundingText(cur.length, 0)
        ic.commitText("$newWord ", 1)
        updateSuggestions()
    }

    private fun launchVoiceTyping() {
        val intent = Intent(this, KeyboardVoiceActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(KeyboardVoiceActivity.EXTRA_LANG_TAG, prefs.currentLanguage.speechTag)
        }
        runCatching { startActivity(intent) }
    }

    private fun openKeyboardSettings() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("extra_open_keyboard_settings", true)
        }
        runCatching { startActivity(intent) }
    }

    // ==================== MORE TOOLS GRID (Matching Screenshots 1 & 5) ====================
    private fun buildMoreToolsGrid(theme: KeyboardThemeSpec): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bg)
            setPadding(dp(12), dp(10), dp(12), dp(12))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(228))
        }
        val items = listOf(
            Triple(KbdIcon.THEME, "Theme") { panel = KbdPanel.THEMES; renderCurrentView() },
            Triple(KbdIcon.TEXT_EDIT, "Text editing") { panel = KbdPanel.TEXT_EDIT; renderCurrentView() },
            Triple(KbdIcon.RESIZE, "Resize") { panel = KbdPanel.RESIZE; renderCurrentView() },
            Triple(KbdIcon.ONE_HANDED, "One-handed") {
                prefs.layoutMode = if (prefs.layoutMode == KeyboardLayoutMode.ONE_HANDED_RIGHT) {
                    KeyboardLayoutMode.NORMAL
                } else KeyboardLayoutMode.ONE_HANDED_RIGHT
                panel = KbdPanel.KEYS
                rebuildShell()
            },
            Triple(KbdIcon.FLOATING, "Floating") {
                prefs.layoutMode = if (prefs.layoutMode == KeyboardLayoutMode.FLOATING) {
                    KeyboardLayoutMode.NORMAL
                } else KeyboardLayoutMode.FLOATING
                panel = KbdPanel.KEYS
                rebuildShell()
            },
            Triple(KbdIcon.KITCHEN, "Emoji Kitchen") {
                panel = KbdPanel.EMOJI_KITCHEN
                renderCurrentView()
            },
            Triple(KbdIcon.SPLIT, "Split") {
                prefs.layoutMode = if (prefs.layoutMode == KeyboardLayoutMode.SPLIT) {
                    KeyboardLayoutMode.NORMAL
                } else KeyboardLayoutMode.SPLIT
                panel = KbdPanel.KEYS
                rebuildShell()
            },
            Triple(KbdIcon.CLIPBOARD, "Clipboard") { panel = KbdPanel.CLIPBOARD; renderCurrentView() }
        )

        items.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)).apply {
                    bottomMargin = dp(8)
                }
            }
            pair.forEachIndexed { i, (icon, label, action) ->
                val pill = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        setColor(theme.keyBg)
                        cornerRadius = dpF(23f)
                    }
                    setPadding(dp(16), 0, dp(14), 0)
                    setOnClickListener {
                        vibrateKey()
                        action()
                    }
                }
                pill.addView(ImageView(this).apply {
                    setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, icon, theme.keyText, 20f))
                })
                pill.addView(TextView(this).apply {
                    text = label
                    setTextColor(theme.keyText)
                    textSize = 13.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(dp(10), 0, 0, 0)
                })
                row.addView(pill, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                    if (i == 0) rightMargin = dp(6) else leftMargin = dp(6)
                })
            }
            root.addView(row)
        }
        return root
    }

    // ==================== TEXT EDITING PAD (Matching Gboard Screenshot 7) ====================
    private fun buildTextEditPad(theme: KeyboardThemeSpec): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bg)
            setPadding(dp(10), dp(6), dp(10), dp(8))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(238))
        }
        val gridRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        fun keyCard(child: View, onClick: () -> Unit, bgColor: Int = theme.keyBg): FrameLayout {
            return FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    setColor(bgColor)
                    cornerRadius = dpF(14f)
                }
                addView(child, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
                setOnClickListener { vibrateKey(); onClick() }
            }
        }

        // Left big arrow
        gridRow.addView(
            keyCard(
                ImageView(this).apply { setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, KbdIcon.ARROW_LEFT, theme.keyText, 24f)) },
                { moveCursor(-1) }
            ),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.15f).apply { rightMargin = dp(6) }
        )

        // Middle column: Up / Select / Down
        val midCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        midCol.addView(
            keyCard(
                ImageView(this).apply { setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, KbdIcon.ARROW_UP, theme.keyText, 20f)) },
                { currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)) }
            ),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { bottomMargin = dp(6) }
        )
        midCol.addView(
            keyCard(
                TextView(this).apply {
                    text = if (selectMode) "Selecting" else "Select"
                    setTextColor(if (selectMode) theme.accentText else theme.keyText)
                    textSize = 13f
                    typeface = Typeface.DEFAULT_BOLD
                },
                { selectMode = !selectMode; renderCurrentView() },
                bgColor = if (selectMode) theme.accent else theme.keyBg
            ),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { bottomMargin = dp(6) }
        )
        midCol.addView(
            keyCard(
                ImageView(this).apply { setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, KbdIcon.ARROW_DOWN, theme.keyText, 20f)) },
                { currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)) }
            ),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        gridRow.addView(midCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.1f).apply { rightMargin = dp(6) })

        // Right big arrow
        gridRow.addView(
            keyCard(
                ImageView(this).apply { setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, KbdIcon.ARROW_RIGHT, theme.keyText, 24f)) },
                { moveCursor(1) }
            ),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.15f).apply { rightMargin = dp(6) }
        )

        // Far-right column: Select all / Copy / Paste
        val actionCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listOf(
            "Select all" to KeyAction.SELECT_ALL,
            "Copy" to KeyAction.COPY,
            "Paste" to KeyAction.PASTE
        ).forEachIndexed { idx, (label, act) ->
            actionCol.addView(
                keyCard(
                    TextView(this).apply {
                        text = label
                        setTextColor(theme.keyText)
                        textSize = 13f
                        typeface = Typeface.DEFAULT_BOLD
                    },
                    { currentInputConnection?.let { performShortcut(act, it) } }
                ),
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                    if (idx < 2) bottomMargin = dp(6)
                }
            )
        }
        gridRow.addView(actionCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.15f))
        root.addView(gridRow)

        // Bottom row: |<   >|   Backspace
        val botRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)).apply { topMargin = dp(6) }
        }
        botRow.addView(
            keyCard(
                ImageView(this).apply { setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, KbdIcon.LINE_START, theme.keyText, 20f)) },
                { currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MOVE_HOME)) },
                bgColor = theme.keySpecialBg
            ),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.2f).apply { rightMargin = dp(6) }
        )
        botRow.addView(
            keyCard(
                ImageView(this).apply { setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, KbdIcon.LINE_END, theme.keyText, 20f)) },
                { currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MOVE_END)) },
                bgColor = theme.keySpecialBg
            ),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.2f).apply { rightMargin = dp(6) }
        )
        botRow.addView(
            keyCard(
                ImageView(this).apply { setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, KbdIcon.BACKSPACE, theme.keyText, 21f)) },
                { deleteOneChar() },
                bgColor = theme.keySpecialBg
            ),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.9f)
        )
        root.addView(botRow)
        return root
    }

    // ==================== EMOJI PANEL (620+ Emojis, Solid Opaque BG!) ====================
    private fun buildEmojiPanel(theme: KeyboardThemeSpec): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bg)
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(248))
        }

        // Category tab strip
        val catScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(theme.toolbarBg)
        }
        val catRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(4), dp(6), dp(4))
        }
        KeyboardEmojiData.CATEGORIES.forEachIndexed { idx, cat ->
            val sel = idx == emojiCategoryIndex
            val tab = TextView(this).apply {
                text = cat.title
                textSize = 11.5f
                typeface = if (sel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (sel) theme.accentText else theme.toolbarIcon)
                background = GradientDrawable().apply {
                    setColor(if (sel) theme.accent else Color.TRANSPARENT)
                    cornerRadius = dpF(12f)
                }
                setPadding(dp(11), dp(5), dp(11), dp(5))
                setOnClickListener {
                    emojiCategoryIndex = idx
                    renderCurrentView()
                }
            }
            catRow.addView(tab)
        }
        catScroll.addView(catRow)
        root.addView(catScroll)

        // Emoji grid
        val activeCat = KeyboardEmojiData.CATEGORIES.getOrElse(emojiCategoryIndex) { KeyboardEmojiData.CATEGORIES.first() }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(theme.bg)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val cols = 8
        val grid = GridLayout(this).apply {
            columnCount = cols
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        activeCat.emojis.forEach { em ->
            val tv = TextView(this).apply {
                text = em
                textSize = 23f * prefs.emojiScale
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(5), dp(2), dp(5))
                setOnClickListener {
                    vibrateKey()
                    currentInputConnection?.commitText(em, 1)
                }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            }
            grid.addView(tv, lp)
        }
        scroll.addView(grid)
        root.addView(scroll)

        // Bottom quick bar: [ABC] [Emoji] [Kitchen] [GIF] [Stickers] [Backspace]
        val bot = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(theme.toolbarBg)
            setPadding(dp(8), dp(3), dp(8), dp(3))
        }
        val abcBtn = TextView(this).apply {
            text = "ABC"
            setTextColor(theme.keyText)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener { panel = KbdPanel.KEYS; renderCurrentView() }
        }
        bot.addView(abcBtn)
        bot.addView(iconButton(KbdIcon.EMOJI, theme.accent, 36, 20f) { panel = KbdPanel.EMOJI; renderCurrentView() }, LinearLayout.LayoutParams(0, dp(36), 1f))
        bot.addView(iconButton(KbdIcon.KITCHEN, theme.toolbarIcon, 36, 20f) { panel = KbdPanel.EMOJI_KITCHEN; renderCurrentView() }, LinearLayout.LayoutParams(0, dp(36), 1f))
        bot.addView(iconButton(KbdIcon.GIF, theme.toolbarIcon, 36, 20f) { panel = KbdPanel.GIF; renderCurrentView() }, LinearLayout.LayoutParams(0, dp(36), 1f))
        bot.addView(iconButton(KbdIcon.STICKER, theme.toolbarIcon, 36, 20f) { panel = KbdPanel.STICKERS; renderCurrentView() }, LinearLayout.LayoutParams(0, dp(36), 1f))
        bot.addView(iconButton(KbdIcon.BACKSPACE, theme.keyText, 38, 20f) { deleteOneChar() })
        root.addView(bot)
        return root
    }

    // ==================== REAL GOOGLE EMOJI KITCHEN ====================
    private fun buildEmojiKitchenPanel(theme: KeyboardThemeSpec): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bg)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(248))
        }

        // Preview bar: [e1] + [e2] = [Real Google Kitchen PNG Preview] [SEND]
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(theme.keyBg)
                cornerRadius = dpF(16f)
            }
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val formula = TextView(this).apply {
            text = "$kitchenFirst  +  $kitchenSecond"
            textSize = 22f
            setTextColor(theme.keyText)
        }
        val previewImg = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                leftMargin = dp(12)
                rightMargin = dp(10)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            kitchenPreviewFile?.let { f ->
                if (f.exists()) runCatching { setImageURI(android.net.Uri.fromFile(f)) }
            }
        }
        val statusTv = TextView(this).apply {
            text = if (kitchenLoading) "Mixing…" else "Tap Send"
            textSize = 11f
            setTextColor(theme.keyHintText)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val sendBtn = TextView(this).apply {
            text = "Send"
            setTextColor(theme.accentText)
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(theme.accent)
                cornerRadius = dpF(14f)
            }
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener {
                vibrateKey()
                val f = kitchenPreviewFile
                if (f != null && f.exists()) {
                    commitImageFile(f, "image/png", "Emoji Kitchen")
                } else {
                    triggerKitchenMix(previewImg, statusTv, autoSend = true)
                }
            }
        }
        top.addView(formula)
        top.addView(previewImg)
        top.addView(statusTv)
        top.addView(sendBtn)
        root.addView(top)

        if (kitchenPreviewFile == null && !kitchenLoading) {
            triggerKitchenMix(previewImg, statusTv, autoSend = false)
        }

        // Picker rows for First & Second emoji
        fun pickerRow(title: String, isFirst: Boolean): LinearLayout {
            val wrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(8), 0, 0)
            }
            wrap.addView(TextView(this).apply {
                text = title
                textSize = 11f
                setTextColor(theme.keyHintText)
                setPadding(dp(4), 0, 0, dp(2))
            })
            val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            KeyboardEmojiData.KITCHEN_BASE.forEach { em ->
                val selected = (isFirst && em == kitchenFirst) || (!isFirst && em == kitchenSecond)
                val b = TextView(this).apply {
                    text = em
                    textSize = 24f
                    background = GradientDrawable().apply {
                        setColor(if (selected) theme.accent.let { Color.argb(65, Color.red(it), Color.green(it), Color.blue(it)) } else Color.TRANSPARENT)
                        cornerRadius = dpF(12f)
                    }
                    setPadding(dp(8), dp(5), dp(8), dp(5))
                    setOnClickListener {
                        vibrateKey()
                        if (isFirst) kitchenFirst = em else kitchenSecond = em
                        kitchenPreviewFile = null
                        renderCurrentView()
                    }
                }
                r.addView(b)
            }
            hs.addView(r)
            wrap.addView(hs)
            return wrap
        }

        root.addView(pickerRow("First emoji", true))
        root.addView(pickerRow("Second emoji", false))
        return root
    }

    private fun triggerKitchenMix(previewImg: ImageView, statusTv: TextView, autoSend: Boolean) {
        kitchenLoading = true
        statusTv.text = "Mixing…"
        val f1 = kitchenFirst
        val f2 = kitchenSecond
        ioExec.execute {
            val file = KeyboardEmojiData.fetchOrRenderKitchenCombo(this, f1, f2)
            mainHandler.post {
                kitchenLoading = false
                if (kitchenFirst == f1 && kitchenSecond == f2) {
                    kitchenPreviewFile = file
                    runCatching {
                        previewImg.setImageURI(null)
                        previewImg.setImageURI(android.net.Uri.fromFile(file))
                    }
                    statusTv.text = "Ready"
                    if (autoSend) commitImageFile(file, "image/png", "Emoji Kitchen")
                }
            }
        }
    }

    // ==================== REAL ANIMATED GIFS (Bundled Offline!) ====================
    private fun buildGifPanel(theme: KeyboardThemeSpec): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bg)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(248))
        }
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val grid = GridLayout(this).apply {
            columnCount = 2
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        KeyboardEmojiData.GIF_ASSETS.forEach { spec ->
            val card = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    setColor(theme.keyBg)
                    cornerRadius = dpF(12f)
                }
                setOnClickListener {
                    vibrateKey()
                    ioExec.execute {
                        val file = KeyboardEmojiData.copyGifAssetToCache(this@MyHelperInputMethodService, spec)
                        mainHandler.post {
                            if (file != null) commitImageFile(file, "image/gif", spec.title)
                        }
                    }
                }
            }
            val iv = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(76))
                // Render real animated GIF right inside the keyboard preview on API 28+!
                ioExec.execute {
                    val file = KeyboardEmojiData.copyGifAssetToCache(this@MyHelperInputMethodService, spec)
                    if (file != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            runCatching {
                                val src = ImageDecoder.createSource(file)
                                val d = ImageDecoder.decodeDrawable(src)
                                mainHandler.post {
                                    setImageDrawable(d)
                                    if (d is AnimatedImageDrawable) d.start()
                                }
                            }
                        } else {
                            mainHandler.post { setImageURI(android.net.Uri.fromFile(file)) }
                        }
                    }
                }
            }
            card.addView(iv)
            val lp = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(76)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            grid.addView(card, lp)
        }
        scroll.addView(grid)
        root.addView(scroll)
        return root
    }

    // ==================== STICKERS ====================
    private fun buildStickerPanel(theme: KeyboardThemeSpec): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bg)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(248))
        }
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val grid = GridLayout(this).apply { columnCount = 3 }
        KeyboardEmojiData.STICKERS.forEach { spec ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(spec.startColor, spec.endColor)
                ).apply { cornerRadius = dpF(16f) }
                setPadding(dp(6), dp(10), dp(6), dp(10))
                setOnClickListener {
                    vibrateKey()
                    ioExec.execute {
                        val file = KeyboardEmojiData.renderStickerPng(this@MyHelperInputMethodService, spec)
                        mainHandler.post { commitImageFile(file, "image/png", spec.label) }
                    }
                }
            }
            card.addView(TextView(this).apply { text = spec.emoji; textSize = 24f; gravity = Gravity.CENTER })
            card.addView(TextView(this).apply {
                text = spec.label
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            })
            val lp = GridLayout.LayoutParams().apply {
                width = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            grid.addView(card, lp)
        }
        scroll.addView(grid)
        root.addView(scroll)
        return root
    }

    // ==================== CLIPBOARD MANAGER (Clean Vector Icons!) ====================
    private fun buildClipboardPanel(theme: KeyboardThemeSpec): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bg)
            setPadding(dp(10), dp(6), dp(10), dp(8))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(248))
        }
        val hdr = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(6))
        }
        hdr.addView(TextView(this).apply {
            text = "Clipboard"
            setTextColor(theme.keyText)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        hdr.addView(iconButton(KbdIcon.DELETE, theme.toolbarIcon, 34, 19f) {
            prefs.clearUnpinnedClipboard()
            renderCurrentView()
        })
        root.addView(hdr)

        val items = prefs.getClipboardItems()
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (items.isEmpty()) {
            col.addView(TextView(this).apply {
                text = "Copied text will appear here."
                setTextColor(theme.keyHintText)
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(40), dp(16), dp(16))
            })
        } else {
            items.forEach { item ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        setColor(theme.keyBg)
                        cornerRadius = dpF(12f)
                        if (item.pinned) setStroke(dp(1), theme.accent)
                    }
                    setPadding(dp(12), dp(10), dp(6), dp(10))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(6)
                    }
                    setOnClickListener {
                        vibrateKey()
                        currentInputConnection?.commitText(item.text, 1)
                    }
                }
                card.addView(TextView(this).apply {
                    text = item.text
                    setTextColor(theme.keyText)
                    textSize = 13f
                    maxLines = 2
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                card.addView(iconButton(if (item.pinned) KbdIcon.PIN_FILLED else KbdIcon.PIN, if (item.pinned) theme.accent else theme.toolbarIcon, 34, 18f) {
                    prefs.togglePinClipboard(item.text)
                    renderCurrentView()
                })
                card.addView(iconButton(KbdIcon.DELETE, theme.toolbarIcon, 34, 18f) {
                    prefs.deleteClipboard(item.text)
                    renderCurrentView()
                })
                col.addView(card)
            }
        }
        scroll.addView(col)
        root.addView(scroll)
        return root
    }

    // ==================== INLINE RESIZE SLIDER ====================
    private fun buildResizePanel(theme: KeyboardThemeSpec): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(theme.bg)
            setPadding(dp(18), dp(18), dp(18), dp(18))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(200))
        }
        val pctTv = TextView(this).apply {
            text = "Keyboard height: ${(prefs.heightScale * 100).toInt()}%"
            setTextColor(theme.keyText)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        root.addView(pctTv)
        val seek = SeekBar(this).apply {
            max = 60 // 75%..135%
            progress = ((prefs.heightScale - 0.75f) * 100).toInt().coerceIn(0, 60)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(16)
                bottomMargin = dp(18)
            }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val sc = 0.75f + p / 100f
                    prefs.heightScale = sc
                    pctTv.text = "Keyboard height: ${(sc * 100).toInt()}%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) = Unit
            })
        }
        root.addView(seek)
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val resetBtn = TextView(this).apply {
            text = "Reset"
            setTextColor(theme.keyText)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply { setColor(theme.keyBg); cornerRadius = dpF(16f) }
            setPadding(dp(20), dp(10), dp(20), dp(10))
            setOnClickListener {
                prefs.heightScale = 1.0f
                seek.progress = 25
            }
        }
        val doneBtn = TextView(this).apply {
            text = "Done"
            setTextColor(theme.accentText)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply { setColor(theme.accent); cornerRadius = dpF(16f) }
            setPadding(dp(22), dp(10), dp(22), dp(10))
            setOnClickListener {
                prefs.bumpVersion()
                panel = KbdPanel.KEYS
                renderCurrentView()
            }
        }
        btnRow.addView(resetBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(12) })
        btnRow.addView(doneBtn)
        root.addView(btnRow)
        return root
    }

    // ==================== QUICK THEMES ====================
    private fun buildThemesPanel(theme: KeyboardThemeSpec): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bg)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(228))
        }
        val grid = GridLayout(this).apply { columnCount = 3 }
        KeyboardThemes.ALL.forEach { spec ->
            val sel = spec.id == prefs.themeId
            val card = TextView(this).apply {
                text = spec.label.replace("Gboard ", "")
                setTextColor(spec.keyText)
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(spec.bg)
                    cornerRadius = dpF(12f)
                    setStroke(if (sel) dp(2) else dp(1), if (sel) spec.accent else spec.borderColor)
                }
                setPadding(dp(6), dp(16), dp(6), dp(16))
                setOnClickListener {
                    vibrateKey()
                    prefs.themeId = spec.id
                    prefs.bumpVersion()
                    panel = KbdPanel.KEYS
                    rebuildShell()
                }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            grid.addView(card, lp)
        }
        root.addView(grid)
        return root
    }

    // ==================== LIVE TRANSLATE ====================
    private fun buildTranslatePanel(theme: KeyboardThemeSpec): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bg)
            setPadding(dp(10), dp(8), dp(10), dp(10))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(228))
        }
        val targets = listOf("en" to "English", "bn" to "বাংলা", "ar" to "العربية")
        val targetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        targets.forEach { (code, label) ->
            val sel = prefs.translateTargetLang == code
            targetRow.addView(
                TextView(this).apply {
                    text = label
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setTextColor(if (sel) theme.accentText else theme.keyText)
                    background = GradientDrawable().apply {
                        setColor(if (sel) theme.accent else theme.keyBg)
                        cornerRadius = dpF(12f)
                    }
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                    setOnClickListener { prefs.translateTargetLang = code; renderCurrentView() }
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(3), 0, dp(3), dp(8)) }
            )
        }
        root.addView(targetRow)

        val previewTv = TextView(this).apply {
            text = translatePreview.ifBlank { "Type below to translate instantly…" }
            setTextColor(theme.keyText)
            textSize = 13.5f
            background = GradientDrawable().apply { setColor(theme.keyBg); cornerRadius = dpF(12f) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val input = EditText(this).apply {
            hint = "Enter text…"
            setHintTextColor(theme.keyHintText)
            setTextColor(theme.keyText)
            setText(translateInputText)
            background = GradientDrawable().apply { setColor(theme.keyBg); cornerRadius = dpF(12f) }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                    translateInputText = s?.toString().orEmpty()
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        root.addView(input, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })
        root.addView(previewTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { bottomMargin = dp(8) })

        val btns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val trBtn = TextView(this).apply {
            text = "Translate"
            setTextColor(theme.accentText)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(theme.accent); cornerRadius = dpF(14f) }
            setPadding(dp(14), dp(9), dp(14), dp(9))
            setOnClickListener {
                val q = translateInputText.trim()
                if (q.isEmpty()) return@setOnClickListener
                previewTv.text = "Translating…"
                val tl = prefs.translateTargetLang
                ioExec.execute {
                    val out = fetchTranslate(q, tl)
                    mainHandler.post {
                        translatePreview = out
                        previewTv.text = out.ifBlank { "Translation failed" }
                    }
                }
            }
        }
        val insertBtn = TextView(this).apply {
            text = "Insert"
            setTextColor(theme.keyText)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(theme.keyBg); cornerRadius = dpF(14f) }
            setPadding(dp(14), dp(9), dp(14), dp(9))
            setOnClickListener {
                if (translatePreview.isNotBlank()) {
                    currentInputConnection?.commitText(translatePreview, 1)
                    panel = KbdPanel.KEYS
                    renderCurrentView()
                }
            }
        }
        btns.addView(trBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) })
        btns.addView(insertBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(6) })
        root.addView(btns)
        return root
    }

    private fun fetchTranslate(text: String, tl: String): String {
        return runCatching {
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$tl&dt=t&q=" +
                URLEncoder.encode(text, "UTF-8")
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 6000
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val arr = JSONArray(body).optJSONArray(0) ?: return@runCatching ""
            buildString {
                for (i in 0 until arr.length()) {
                    append(arr.optJSONArray(i)?.optString(0).orEmpty())
                }
            }.trim()
        }.getOrDefault("")
    }

    private fun commitImageFile(file: File, mimeType: String, label: String) {
        val ic = currentInputConnection ?: return
        val ei = currentInputEditorInfo ?: return
        val supported = EditorInfoCompat.getContentMimeTypes(ei)
        val uri = runCatching {
            FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        }.getOrNull() ?: return

        val canCommit = supported.any { it.startsWith("image/") || it == "*/*" || it == mimeType }
        if (canCommit) {
            val info = InputContentInfoCompat(
                uri,
                android.content.ClipDescription(label, arrayOf(mimeType)),
                null
            )
            val flags = InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
            val ok = InputConnectionCompat.commitContent(ic, ei, info, flags, null)
            if (ok) return
        }
        Toast.makeText(this, "This app does not accept rich stickers/GIFs here", Toast.LENGTH_SHORT).show()
    }

    private fun iconButton(icon: KbdIcon, color: Int, boxDp: Int, iconDp: Float, onClick: () -> Unit): ImageView {
        return ImageView(this).apply {
            setImageDrawable(KeyboardIcons.get(this@MyHelperInputMethodService, icon, color, iconDp))
            scaleType = ImageView.ScaleType.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(boxDp), dp(boxDp))
            setOnClickListener {
                vibrateKey()
                onClick()
            }
        }
    }

    private fun vibrateKey() {
        if (prefs.hapticFeedback) {
            rootFrame?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (prefs.soundOnKeypress) {
            runCatching {
                val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, 0.35f)
            }
        }
    }

    private fun vibrateLong() {
        if (prefs.hapticFeedback) {
            rootFrame?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private fun dp(v: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics
    ).toInt()

    private fun dpF(v: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics
    )

    companion object {
        @Volatile
        private var instanceRef: WeakReference<MyHelperInputMethodService>? = null

        @Volatile
        private var pendingVoiceText: String? = null

        fun queueVoiceText(text: String) {
            pendingVoiceText = text
            val svc = instanceRef?.get()
            svc?.mainHandler?.postDelayed({ svc.flushPendingVoiceText() }, 180L)
        }
    }
}
