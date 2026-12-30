package com.myhelper.app.feature.keyboard

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import com.myhelper.app.MainActivity
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.math.abs

private enum class KbdPage {
    ALPHA,
    SYMBOLS_1,
    SYMBOLS_2,
    NUMPAD
}

private enum class KbdPanel {
    KEYS,
    MORE_TOOLS,
    EMOJI,
    EMOJI_KITCHEN,
    STICKERS,
    GIF,
    CLIPBOARD,
    TEXT_EDIT,
    TRANSLATE,
    SEARCH,
    THEME_PICKER
}

class MyHelperInputMethodService : InputMethodService() {
    private lateinit var prefs: KeyboardPrefs
    private lateinit var dictEngine: KeyboardDictionaryEngine
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private var rootFrame: FrameLayout? = null
    private var shellContainer: LinearLayout? = null
    private var floatingHandle: TextView? = null
    private var bodyContainer: LinearLayout? = null
    private var toolbarContainer: LinearLayout? = null
    private var keyPopup: PopupWindow? = null
    private var longPressPopup: PopupWindow? = null

    private var page: KbdPage = KbdPage.ALPHA
    private var panel: KbdPanel = KbdPanel.KEYS
    private var shifted: Boolean = false
    private var capsLock: Boolean = false
    private var lastShiftTapMs: Long = 0L
    private var lastAppliedPrefsVersion: Int = -1
    private var statusToastText: String? = null
    private var clearStatusRunnable: Runnable? = null

    private var emojiCategoryIndex: Int = 0
    private var emojiSearchQuery: String = ""
    private var kitchenLeft: String = "😀"
    private var kitchenRight: String = "❤️"
    private var kitchenPreviewBitmap: android.graphics.Bitmap? = null
    private var kitchenPreviewFile: File? = null
    private var selectingActive: Boolean = false
    private var currentWordCache: String = ""
    private var translateOutput: String = ""
    private var translateInputText: String = ""
    private var searchInputText: String = ""
    private var gifQueryText: String = ""

    private var clipboardManager: ClipboardManager? = null
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        runCatching {
            val clip = clipboardManager?.primaryClip
            val txt = clip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
            if (txt.isNotBlank()) {
                prefs.addClipboardItem(txt)
                if (panel == KbdPanel.CLIPBOARD) {
                    renderCurrentView()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instanceRef = WeakReference(this)
        prefs = KeyboardPrefs(this)
        dictEngine = KeyboardDictionaryEngine(this, prefs)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        runCatching { clipboardManager?.addPrimaryClipChangedListener(clipListener) }
    }

    override fun onDestroy() {
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        runCatching { clipboardManager?.removePrimaryClipChangedListener(clipListener) }
        dismissPopups()
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        val frame = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setBackgroundColor(Color.TRANSPARENT)
        }
        rootFrame = frame
        lastAppliedPrefsVersion = prefs.versionBump
        rebuildShell()
        return frame
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (prefs.versionBump != lastAppliedPrefsVersion) {
            lastAppliedPrefsVersion = prefs.versionBump
            dictEngine.refreshLearned()
        }
        val inputClass = (info?.inputType ?: 0) and InputType.TYPE_MASK_CLASS
        page = if (inputClass == InputType.TYPE_CLASS_NUMBER || inputClass == InputType.TYPE_CLASS_PHONE) {
            KbdPage.NUMPAD
        } else {
            KbdPage.ALPHA
        }
        panel = KbdPanel.KEYS
        shifted = false
        capsLock = false
        selectingActive = false
        updateCurrentWordFromCursor()
        rebuildShell()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        dismissPopups()
        super.onFinishInputView(finishingInput)
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val shell = shellContainer ?: return
        val mode = prefs.layoutMode
        if (mode == KeyboardLayoutMode.FLOATING) {
            outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
            val loc = IntArray(2)
            shell.getLocationInWindow(loc)
            val left = loc[0]
            val top = loc[1]
            val right = left + shell.width
            val handleExtra = floatingHandle?.height ?: 0
            val bottom = top + shell.height + handleExtra
            outInsets.touchableRegion.set(left, top, right, bottom)
            outInsets.contentTopInsets = rootFrame?.height ?: 0
            outInsets.visibleTopInsets = rootFrame?.height ?: 0
        }
    }

    private fun currentTheme(): KeyboardThemeSpec = KeyboardThemes.byId(prefs.themeId)

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun dpF(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics
    )

    private fun dismissPopups() {
        runCatching { keyPopup?.dismiss() }
        runCatching { longPressPopup?.dismiss() }
        keyPopup = null
        longPressPopup = null
    }

    private fun rebuildShell() {
        val frame = rootFrame ?: return
        frame.removeAllViews()
        val theme = currentTheme()
        val mode = prefs.layoutMode
        val screenW = resources.displayMetrics.widthPixels

        val outerHolder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val bgDrawable = buildKeyboardBackgroundDrawable(theme, mode == KeyboardLayoutMode.FLOATING)
            background = bgDrawable
            if (mode == KeyboardLayoutMode.FLOATING) {
                elevation = dpF(12f)
                clipToOutline = true
                setPadding(dp(4), dp(4), dp(4), dp(6))
            } else {
                setPadding(dp(3), dp(3), dp(3), dp(6))
            }
        }

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(42)
            )
            setPadding(dp(4), dp(2), dp(4), dp(2))
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        shell.addView(toolbar)
        shell.addView(body)

        val lp = FrameLayout.LayoutParams(
            when (mode) {
                KeyboardLayoutMode.FLOATING -> (screenW * prefs.floatingWidthRatio).toInt()
                KeyboardLayoutMode.ONE_HANDED_LEFT, KeyboardLayoutMode.ONE_HANDED_RIGHT -> (screenW * 0.80f).toInt()
                else -> FrameLayout.LayoutParams.MATCH_PARENT
            },
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = when (mode) {
                KeyboardLayoutMode.FLOATING -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                KeyboardLayoutMode.ONE_HANDED_LEFT -> Gravity.BOTTOM or Gravity.START
                KeyboardLayoutMode.ONE_HANDED_RIGHT -> Gravity.BOTTOM or Gravity.END
                else -> Gravity.BOTTOM
            }
        }

        outerHolder.addView(shell, LinearLayout.LayoutParams(lp.width, LinearLayout.LayoutParams.WRAP_CONTENT))

        if (mode == KeyboardLayoutMode.FLOATING) {
            val handle = buildFloatingDragHandle(theme, outerHolder)
            floatingHandle = handle
            outerHolder.addView(handle)
            outerHolder.translationX = prefs.floatingOffsetX.toFloat()
            outerHolder.translationY = -prefs.floatingOffsetY.toFloat().coerceAtLeast(0f)
            val holderLp = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                topMargin = dp(4)
            }
            frame.addView(outerHolder, holderLp)
        } else {
            floatingHandle = null
            if (mode == KeyboardLayoutMode.ONE_HANDED_LEFT || mode == KeyboardLayoutMode.ONE_HANDED_RIGHT) {
                val sideRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM
                    )
                    setBackgroundColor(theme.bg)
                }
                val rail = buildOneHandedRail(theme, mode == KeyboardLayoutMode.ONE_HANDED_LEFT)
                val railLp = LinearLayout.LayoutParams(dp(44), LinearLayout.LayoutParams.MATCH_PARENT)
                val shellLp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                outerHolder.removeView(shell)
                if (mode == KeyboardLayoutMode.ONE_HANDED_LEFT) {
                    sideRow.addView(shell, shellLp)
                    sideRow.addView(rail, railLp)
                } else {
                    sideRow.addView(rail, railLp)
                    sideRow.addView(shell, shellLp)
                }
                frame.addView(sideRow)
            } else {
                frame.addView(outerHolder, lp)
            }
        }

        shellContainer = shell
        toolbarContainer = toolbar
        bodyContainer = body
        renderCurrentView()
    }

    private fun buildKeyboardBackgroundDrawable(theme: KeyboardThemeSpec, isFloating: Boolean): android.graphics.drawable.Drawable {
        val radius = if (isFloating) dpF(18f) else 0f
        val base = GradientDrawable().apply {
            setColor(theme.bg)
            cornerRadius = radius
            if (isFloating) {
                setStroke(dp(2), theme.accent)
            }
        }
        val path = prefs.customBgPath
        if (path.isNotBlank() && File(path).exists()) {
            val bmp = runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
            if (bmp != null) {
                val imgDrawable = BitmapDrawable(resources, bmp)
                val scrimAlpha = (prefs.customBgOpacity * 255).toInt().coerceIn(0, 235)
                val scrim = GradientDrawable().apply {
                    setColor(Color.argb(scrimAlpha, Color.red(theme.bg), Color.green(theme.bg), Color.blue(theme.bg)))
                    cornerRadius = radius
                    if (isFloating) setStroke(dp(2), theme.accent)
                }
                return LayerDrawable(arrayOf(imgDrawable, scrim))
            }
        }
        return base
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildFloatingDragHandle(theme: KeyboardThemeSpec, target: View): TextView {
        val handle = TextView(this).apply {
            text = "‹ ○ ›"
            gravity = Gravity.CENTER
            textSize = 14f
            setTextColor(theme.accent)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(theme.bg)
                setStroke(dp(2), theme.accent)
                cornerRadius = dpF(20f)
            }
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(28)).apply {
                topMargin = dp(4)
                bottomMargin = dp(2)
            }
        }
        var downRawX = 0f
        var downRawY = 0f
        var startTx = 0f
        var startTy = 0f
        handle.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    startTx = target.translationX
                    startTy = target.translationY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val maxX = (resources.displayMetrics.widthPixels * 0.35f)
                    val newTx = (startTx + (ev.rawX - downRawX)).coerceIn(-maxX, maxX)
                    val newTy = (startTy + (ev.rawY - downRawY)).coerceIn(-dpF(340f), 0f)
                    target.translationX = newTx
                    target.translationY = newTy
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    prefs.floatingOffsetX = target.translationX.toInt()
                    prefs.floatingOffsetY = (-target.translationY).toInt().coerceAtLeast(0)
                    window?.window?.decorView?.requestLayout()
                    true
                }
                else -> false
            }
        }
        return handle
    }

    private fun buildOneHandedRail(theme: KeyboardThemeSpec, isLeft: Boolean): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(theme.toolbarBg)

            addView(railIconBtn("⤢", theme) {
                prefs.layoutMode = KeyboardLayoutMode.NORMAL
                rebuildShell()
            })
            addView(railIconBtn(if (isLeft) "→" else "←", theme) {
                prefs.layoutMode = if (isLeft) KeyboardLayoutMode.ONE_HANDED_RIGHT else KeyboardLayoutMode.ONE_HANDED_LEFT
                rebuildShell()
            })
            addView(railIconBtn("⧉", theme) {
                prefs.layoutMode = KeyboardLayoutMode.FLOATING
                rebuildShell()
            })
        }
    }

    private fun railIconBtn(label: String, theme: KeyboardThemeSpec, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(theme.toolbarIcon)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(48)).apply {
                setMargins(0, dp(4), 0, dp(4))
            }
            background = GradientDrawable().apply {
                setColor(theme.keyBg)
                cornerRadius = dpF(12f)
            }
            setOnClickListener {
                playFeedback(this)
                onClick()
            }
        }
    }

    private fun renderCurrentView() {
        renderToolbar()
        val body = bodyContainer ?: return
        body.removeAllViews()
        when (panel) {
            KbdPanel.KEYS -> renderKeysBody(body)
            KbdPanel.MORE_TOOLS -> renderMoreToolsPanel(body)
            KbdPanel.EMOJI -> renderEmojiPanel(body)
            KbdPanel.EMOJI_KITCHEN -> renderEmojiKitchenPanel(body)
            KbdPanel.STICKERS -> renderStickersPanel(body)
            KbdPanel.GIF -> renderGifPanel(body)
            KbdPanel.CLIPBOARD -> renderClipboardPanel(body)
            KbdPanel.TEXT_EDIT -> renderTextEditPanel(body)
            KbdPanel.TRANSLATE -> renderTranslatePanel(body)
            KbdPanel.SEARCH -> renderSearchPanel(body)
            KbdPanel.THEME_PICKER -> renderThemePickerPanel(body)
        }
    }

    private fun renderToolbar() {
        val bar = toolbarContainer ?: return
        bar.removeAllViews()
        val theme = currentTheme()
        bar.setBackgroundColor(if (prefs.customBgPath.isNotBlank()) Color.TRANSPARENT else theme.toolbarBg)

        // If typing a word and on KEYS panel, show Gboard-style suggestion strip!
        val toast = statusToastText
        if (toast != null) {
            val badge = TextView(this).apply {
                text = toast
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(theme.accentText)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(theme.accent)
                    cornerRadius = dpF(14f)
                }
                setPadding(dp(12), dp(4), dp(12), dp(4))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(28)
                )
            }
            bar.addView(toolbarIconBtn("‹", theme, false) {
                panel = KbdPanel.KEYS
                renderCurrentView()
            })
            bar.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            bar.addView(badge)
            bar.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            bar.addView(toolbarIconBtn("🎤", theme, false) { launchVoiceTyping() })
            return
        }

        if (panel != KbdPanel.KEYS) {
            bar.addView(toolbarIconBtn("‹", theme, true) {
                panel = KbdPanel.KEYS
                renderCurrentView()
            })
            val title = TextView(this).apply {
                text = when (panel) {
                    KbdPanel.MORE_TOOLS -> "Tools"
                    KbdPanel.EMOJI -> "Emoji"
                    KbdPanel.EMOJI_KITCHEN -> "Emoji Kitchen"
                    KbdPanel.STICKERS -> "Stickers"
                    KbdPanel.GIF -> "GIF"
                    KbdPanel.CLIPBOARD -> "Clipboard"
                    KbdPanel.TEXT_EDIT -> "Text Edit"
                    KbdPanel.TRANSLATE -> "Translate"
                    KbdPanel.SEARCH -> "Search"
                    KbdPanel.THEME_PICKER -> "Themes"
                    else -> ""
                }
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(theme.keyText)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(6), 0, dp(6), 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            }
            bar.addView(title)
            if (panel == KbdPanel.EMOJI || panel == KbdPanel.STICKERS || panel == KbdPanel.GIF || panel == KbdPanel.EMOJI_KITCHEN) {
                bar.addView(toolbarIconBtn("☺", theme, panel == KbdPanel.EMOJI) {
                    panel = KbdPanel.EMOJI; renderCurrentView()
                })
                bar.addView(toolbarIconBtn("✨", theme, panel == KbdPanel.EMOJI_KITCHEN) {
                    panel = KbdPanel.EMOJI_KITCHEN; renderCurrentView()
                })
                bar.addView(toolbarIconBtn("🎭", theme, panel == KbdPanel.STICKERS) {
                    panel = KbdPanel.STICKERS; renderCurrentView()
                })
                bar.addView(toolbarIconBtn("GIF", theme, panel == KbdPanel.GIF, smallText = true) {
                    panel = KbdPanel.GIF; renderCurrentView()
                })
            }
            bar.addView(toolbarIconBtn("🎤", theme, false) { launchVoiceTyping() })
            return
        }

        if (currentWordCache.isNotEmpty() && page == KbdPage.ALPHA) {
            // Gboard-style Suggestion Strip with left G search button + 3 predictions + mic!
            bar.addView(toolbarIconBtn("G", theme, false, accentCircle = true) {
                panel = KbdPanel.SEARCH
                renderCurrentView()
            })
            val suggestions = dictEngine.suggest(
                prefix = currentWordCache,
                activeLang = prefs.currentLanguage,
                multilingual = prefs.multilingualSuggestions,
                limit = 3
            )
            val strip = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            }
            if (suggestions.isEmpty()) {
                strip.addView(suggestionChip(currentWordCache, theme, true) {
                    commitTextWithSpace(" ")
                })
            } else {
                suggestions.forEachIndexed { idx, word ->
                    strip.addView(suggestionChip(word, theme, idx == 0) {
                        replaceCurrentWord(word)
                    })
                    if (idx < suggestions.lastIndex) {
                        strip.addView(View(this).apply {
                            setBackgroundColor(theme.borderColor)
                            layoutParams = LinearLayout.LayoutParams(dp(1), dp(18))
                        })
                    }
                }
            }
            bar.addView(strip)
            bar.addView(toolbarIconBtn("🎤", theme, false) { launchVoiceTyping() })
        } else {
            // Exact hybrid Ridmik + Gboard quick icon strip matching Images 2 & 3
            val items = listOf(
                Triple("G", false) { panel = KbdPanel.SEARCH; renderCurrentView() },
                Triple("☺", false) { panel = KbdPanel.EMOJI; renderCurrentView() },
                Triple("GIF", true) { panel = KbdPanel.GIF; renderCurrentView() },
                Triple("📋", false) { panel = KbdPanel.CLIPBOARD; renderCurrentView() },
                Triple("⟨I⟩", true) { panel = KbdPanel.TEXT_EDIT; renderCurrentView() },
                Triple("文A", true) { panel = KbdPanel.TRANSLATE; renderCurrentView() },
                Triple("123", true) {
                    page = if (page == KbdPage.NUMPAD) KbdPage.ALPHA else KbdPage.NUMPAD
                    renderCurrentView()
                },
                Triple("•••", true) { panel = KbdPanel.MORE_TOOLS; renderCurrentView() },
                Triple("🎤", false) { launchVoiceTyping() }
            )
            items.forEachIndexed { idx, (icon, small, action) ->
                val v = toolbarIconBtn(
                    text = icon,
                    theme = theme,
                    active = (icon == "123" && page == KbdPage.NUMPAD),
                    smallText = small,
                    accentCircle = (idx == 0)
                ) { action() }
                (v.layoutParams as LinearLayout.LayoutParams).apply {
                    width = 0
                    weight = 1f
                }
                bar.addView(v)
            }
        }
    }

    private fun toolbarIconBtn(
        text: String,
        theme: KeyboardThemeSpec,
        active: Boolean,
        smallText: Boolean = false,
        accentCircle: Boolean = false,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            this.text = text
            gravity = Gravity.CENTER
            textSize = when {
                accentCircle -> 13f
                smallText -> 10.5f
                else -> 16f
            }
            typeface = if (smallText || accentCircle) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setTextColor(
                when {
                    accentCircle -> theme.accentText
                    active -> theme.accent
                    else -> theme.toolbarIcon
                }
            )
            if (accentCircle) {
                background = GradientDrawable().apply {
                    setColor(theme.accent)
                    cornerRadius = dpF(16f)
                }
            } else if (active) {
                background = GradientDrawable().apply {
                    setColor(Color.argb(40, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent)))
                    cornerRadius = dpF(12f)
                }
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(30)).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            setOnClickListener {
                playFeedback(this)
                onClick()
            }
        }
    }

    private fun suggestionChip(word: String, theme: KeyboardThemeSpec, primary: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = word
            textSize = 13.5f
            maxLines = 1
            gravity = Gravity.CENTER
            typeface = if (primary) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setTextColor(if (primary) theme.accent else theme.keyText)
            setPadding(dp(6), 0, dp(6), 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            setOnClickListener {
                playFeedback(this)
                onClick()
            }
        }
    }

    private fun renderKeysBody(body: LinearLayout) {
        val lang = prefs.currentLanguage
        val theme = currentTheme()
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
        val rowHeightPx = dp(((if (prefs.showNumberRow && page == KbdPage.ALPHA) 43 else 48) * prefs.heightScale).toInt())

        rows.forEachIndexed { rowIdx, rowKeys ->
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    if (prefs.showNumberRow && page == KbdPage.ALPHA && rowIdx == 0) (rowHeightPx * 0.80f).toInt() else rowHeightPx
                ).apply {
                    setMargins(0, dp(2), 0, dp(2))
                }
            }
            val splitIndex = rowKeys.size / 2
            rowKeys.forEachIndexed { keyIdx, spec ->
                if (isSplit && keyIdx == splitIndex && rowIdx < rows.lastIndex) {
                    rowView.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(42), LinearLayout.LayoutParams.MATCH_PARENT)
                    })
                }
                val keyView = buildKeyView(spec, theme, lang, rowIdx == 0 && prefs.showNumberRow && page == KbdPage.ALPHA)
                val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, spec.weight).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                }
                rowView.addView(keyView, lp)
            }
            body.addView(rowView)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildKeyView(
        spec: KeySpec,
        theme: KeyboardThemeSpec,
        lang: KeyboardLang,
        isNumberRowKey: Boolean
    ): View {
        val isAccent = spec.action == KeyAction.ENTER
        val isSpecial = spec.action != KeyAction.CHAR && spec.action != KeyAction.SPACE && !isAccent
        val baseColor = when {
            isAccent -> theme.accent
            spec.action == KeyAction.SHIFT && (shifted || capsLock) -> theme.accent
            isSpecial -> theme.keySpecialBg
            else -> theme.keyBg
        }
        val bgAlpha = if (prefs.customBgPath.isNotBlank()) 212 else 255
        val normalBg = GradientDrawable().apply {
            setColor(Color.argb(bgAlpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)))
            cornerRadius = dpF(8f)
        }
        val pressedBg = GradientDrawable().apply {
            setColor(theme.keyPressedBg)
            cornerRadius = dpF(8f)
        }

        val container = FrameLayout(this).apply {
            background = normalBg
        }

        val labelText = TextView(this).apply {
            text = when {
                spec.action == KeyAction.SHIFT && capsLock -> "⇪"
                spec.action == KeyAction.SPACE -> "◀  ${lang.displayLabel}  ▶"
                else -> spec.label
            }
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(
                when {
                    isAccent -> theme.accentText
                    spec.action == KeyAction.SHIFT && (shifted || capsLock) -> theme.accentText
                    else -> theme.keyText
                }
            )
            val baseSp = when {
                spec.action == KeyAction.SPACE -> 12f
                spec.action == KeyAction.SYMBOLS || spec.action == KeyAction.SYMBOLS_2 || spec.action == KeyAction.ALPHA -> 12f
                isNumberRowKey -> 15.5f
                lang == KeyboardLang.ARABIC -> 20f
                lang == KeyboardLang.BANGLA_PROBHAT -> 17.5f
                else -> 18.5f
            }
            textSize = baseSp * prefs.fontScale
            typeface = if (spec.action == KeyAction.CHAR || spec.action == KeyAction.ENTER) Typeface.DEFAULT else Typeface.DEFAULT_BOLD
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        container.addView(labelText)

        if (prefs.showSecondaryHints && !spec.hint.isNullOrBlank() && spec.action == KeyAction.CHAR) {
            val hintText = TextView(this).apply {
                text = spec.hint
                textSize = 9.2f * prefs.fontScale.coerceAtMost(1.15f)
                setTextColor(theme.keyHintText)
                setPadding(0, dp(2), dp(4), 0)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                )
            }
            container.addView(hintText)
        }

        // Special handling for Spacebar (Ridmik swipe language switch + hold-drag cursor move!)
        if (spec.action == KeyAction.SPACE) {
            var downX = 0f
            var lastCursorX = 0f
            var cursorMode = false
            var longRunnable: Runnable? = null

            container.setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.background = pressedBg
                        downX = ev.rawX
                        lastCursorX = ev.rawX
                        cursorMode = false
                        longRunnable = Runnable {
                            cursorMode = true
                            playFeedback(v)
                            showStatusBadge("◀ Cursor ▶")
                        }.also { mainHandler.postDelayed(it, 260L) }
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = ev.rawX - downX
                        if (cursorMode) {
                            val step = dpF(14f)
                            val delta = ev.rawX - lastCursorX
                            if (abs(delta) >= step) {
                                val steps = (delta / step).toInt()
                                moveCursor(steps)
                                lastCursorX = ev.rawX
                            }
                        } else if (abs(dx) > dpF(20f) && !prefs.spacebarSwipeSwitchesLang) {
                            longRunnable?.let { mainHandler.removeCallbacks(it) }
                            cursorMode = true
                            lastCursorX = ev.rawX
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.background = normalBg
                        longRunnable?.let { mainHandler.removeCallbacks(it) }
                        val dx = ev.rawX - downX
                        if (!cursorMode && ev.actionMasked == MotionEvent.ACTION_UP) {
                            if (prefs.spacebarSwipeSwitchesLang && abs(dx) > dpF(42f)) {
                                val dir = if (dx < 0) 1 else -1
                                val next = prefs.cycleNextLanguage(dir)
                                shifted = false
                                capsLock = false
                                currentWordCache = ""
                                playFeedback(v)
                                showStatusBadge(next.displayLabel)
                                renderCurrentView()
                            } else {
                                playFeedback(v)
                                handleSpaceTap()
                            }
                        }
                        true
                    }
                    else -> false
                }
            }
            return container
        }

        // Backspace auto-repeat on hold
        if (spec.action == KeyAction.BACKSPACE) {
            var repeatRunnable: Runnable? = null
            container.setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.background = pressedBg
                        playFeedback(v)
                        handleBackspace()
                        repeatRunnable = object : Runnable {
                            override fun run() {
                                handleBackspace()
                                mainHandler.postDelayed(this, 65L)
                            }
                        }.also { mainHandler.postDelayed(it, 360L) }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.background = normalBg
                        repeatRunnable?.let { mainHandler.removeCallbacks(it) }
                        true
                    }
                    else -> false
                }
            }
            return container
        }

        // Normal keys with popup preview + long-press options / Copy-Paste-Cut shortcuts!
        var longTriggered = false
        var longRunnable: Runnable? = null
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop

        container.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.background = pressedBg
                    longTriggered = false
                    if (spec.action == KeyAction.CHAR && prefs.keyPopup) {
                        showKeyPreview(v, spec.label, theme)
                    }
                    if (spec.shortcutAction != null || spec.longPressOptions.isNotEmpty()) {
                        longRunnable = Runnable {
                            longTriggered = true
                            dismissKeyPreview()
                            playFeedback(v)
                            if (spec.shortcutAction != null) {
                                executeShortcutAction(spec.shortcutAction)
                            } else {
                                showLongPressPopup(v, spec.longPressOptions, theme)
                            }
                        }.also { mainHandler.postDelayed(it, 320L) }
                    }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (longTriggered && abs(ev.x) > touchSlop * 2) {
                        // popup handles its own clicks
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    v.background = normalBg
                    longRunnable?.let { mainHandler.removeCallbacks(it) }
                    dismissKeyPreview()
                    if (!longTriggered) {
                        playFeedback(v)
                        handleKeyTap(spec)
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    v.background = normalBg
                    longRunnable?.let { mainHandler.removeCallbacks(it) }
                    dismissKeyPreview()
                    true
                }
                else -> false
            }
        }
        return container
    }

    private fun handleKeyTap(spec: KeySpec) {
        when (spec.action) {
            KeyAction.CHAR -> {
                val out = spec.output
                currentInputConnection?.commitText(out, 1)
                if (out == " " || out == "." || out == "।" || out == "!" || out == "?" || out == ",") {
                    if (currentWordCache.isNotBlank()) dictEngine.recordWord(currentWordCache)
                    currentWordCache = ""
                } else {
                    currentWordCache += out
                }
                if (shifted && !capsLock) {
                    shifted = false
                }
                renderCurrentView()
            }
            KeyAction.SHIFT -> {
                val now = System.currentTimeMillis()
                if (now - lastShiftTapMs < 320L) {
                    capsLock = !capsLock
                    shifted = capsLock
                } else {
                    if (capsLock) {
                        capsLock = false
                        shifted = false
                    } else {
                        shifted = !shifted
                    }
                }
                lastShiftTapMs = now
                renderCurrentView()
            }
            KeyAction.BACKSPACE -> handleBackspace()
            KeyAction.ENTER -> handleEnter()
            KeyAction.SPACE -> handleSpaceTap()
            KeyAction.SYMBOLS -> { page = KbdPage.SYMBOLS_1; renderCurrentView() }
            KeyAction.SYMBOLS_2 -> { page = KbdPage.SYMBOLS_2; renderCurrentView() }
            KeyAction.ALPHA -> { page = KbdPage.ALPHA; renderCurrentView() }
            KeyAction.EMOJI -> { panel = KbdPanel.EMOJI; renderCurrentView() }
            KeyAction.GLOBE -> {
                val next = prefs.cycleNextLanguage(1)
                shifted = false
                capsLock = false
                currentWordCache = ""
                showStatusBadge(next.displayLabel)
                renderCurrentView()
            }
            KeyAction.COPY, KeyAction.PASTE, KeyAction.CUT, KeyAction.SELECT_ALL, KeyAction.UNDO -> {
                executeShortcutAction(spec.action)
            }
        }
    }

    private fun handleSpaceTap() {
        val ic = currentInputConnection ?: return
        if (prefs.autocorrect && currentWordCache.length >= 3 && page == KbdPage.ALPHA) {
            val top = dictEngine.suggest(currentWordCache, prefs.currentLanguage, false, 1).firstOrNull()
            if (top != null && top.equals(currentWordCache, ignoreCase = false).not() &&
                currentWordCache.length >= 4 && !top.startsWith(currentWordCache, ignoreCase = true)
            ) {
                replaceCurrentWord(top)
                return
            }
        }
        if (currentWordCache.isNotBlank()) {
            dictEngine.recordWord(currentWordCache)
            currentWordCache = ""
        }
        ic.commitText(" ", 1)
        renderCurrentView()
    }

    private fun handleBackspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            val before = ic.getTextBeforeCursor(2, 0)
            if (!before.isNullOrEmpty()) {
                val cp = Character.codePointBefore(before, before.length)
                ic.deleteSurroundingText(Character.charCount(cp), 0)
            } else {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
            }
        }
        updateCurrentWordFromCursor()
        renderToolbar()
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val actionId = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        if (currentWordCache.isNotBlank()) {
            dictEngine.recordWord(currentWordCache)
            currentWordCache = ""
        }
        if (actionId != EditorInfo.IME_ACTION_NONE && actionId != EditorInfo.IME_ACTION_UNSPECIFIED &&
            (info?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE == 0
        ) {
            ic.performEditorAction(actionId)
        } else {
            ic.commitText("\n", 1)
        }
        renderToolbar()
    }

    private fun executeShortcutAction(action: KeyAction) {
        val ic = currentInputConnection ?: return
        when (action) {
            KeyAction.COPY -> {
                val ok = ic.performContextMenuAction(android.R.id.copy)
                showStatusBadge(if (ok) "Copied ✓" else "Select text first")
            }
            KeyAction.CUT -> {
                val ok = ic.performContextMenuAction(android.R.id.cut)
                showStatusBadge(if (ok) "Cut ✓" else "Select text first")
            }
            KeyAction.PASTE -> {
                val ok = ic.performContextMenuAction(android.R.id.paste)
                if (!ok) {
                    val txt = clipboardManager?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
                    if (txt.isNotEmpty()) {
                        ic.commitText(txt, 1)
                        showStatusBadge("Pasted ✓")
                    } else {
                        showStatusBadge("Clipboard empty")
                    }
                } else {
                    showStatusBadge("Pasted ✓")
                }
            }
            KeyAction.SELECT_ALL -> {
                ic.performContextMenuAction(android.R.id.selectAll)
                showStatusBadge("Selected All")
            }
            KeyAction.UNDO -> {
                ic.sendKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_Z, 0, KeyEvent.META_CTRL_ON))
                ic.sendKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_Z, 0, KeyEvent.META_CTRL_ON))
                showStatusBadge("Undo ↶")
            }
            else -> Unit
        }
    }

    private fun replaceCurrentWord(replacement: String) {
        val ic = currentInputConnection ?: return
        val len = currentWordCache.length
        if (len > 0) {
            ic.deleteSurroundingText(len, 0)
        }
        ic.commitText("$replacement ", 1)
        dictEngine.recordWord(replacement)
        currentWordCache = ""
        renderToolbar()
    }

    private fun commitTextWithSpace(text: String) {
        currentInputConnection?.commitText(text, 1)
        currentWordCache = ""
        renderToolbar()
    }

    private fun updateCurrentWordFromCursor() {
        val before = currentInputConnection?.getTextBeforeCursor(32, 0)?.toString().orEmpty()
        val m = before.takeLastWhile { !it.isWhitespace() && it !in ",.?!।;:()[]{}\"'" }
        currentWordCache = m
    }

    private fun moveCursor(delta: Int) {
        val ic = currentInputConnection ?: return
        val keyCode = if (delta < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        val meta = if (selectingActive) KeyEvent.META_SHIFT_ON else 0
        repeat(abs(delta).coerceAtMost(6)) {
            ic.sendKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
            ic.sendKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_UP, keyCode, 0, meta))
        }
    }

    private fun showKeyPreview(anchor: View, label: String, theme: KeyboardThemeSpec) {
        dismissKeyPreview()
        val tv = TextView(this).apply {
            text = label
            textSize = 24f * prefs.fontScale
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(theme.keyText)
            background = GradientDrawable().apply {
                setColor(theme.keyBg)
                setStroke(dp(1), theme.accent)
                cornerRadius = dpF(12f)
            }
            elevation = dpF(8f)
        }
        val pw = PopupWindow(tv, dp(52), dp(54), false).apply {
            isTouchable = false
            isClippingEnabled = false
        }
        runCatching {
            pw.showAsDropDown(anchor, (anchor.width - dp(52)) / 2, -anchor.height - dp(58))
            keyPopup = pw
        }
    }

    private fun dismissKeyPreview() {
        runCatching { keyPopup?.dismiss() }
        keyPopup = null
    }

    private fun showLongPressPopup(anchor: View, options: List<String>, theme: KeyboardThemeSpec) {
        runCatching { longPressPopup?.dismiss() }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                setColor(theme.keyBg)
                setStroke(dp(2), theme.accent)
                cornerRadius = dpF(14f)
            }
            elevation = dpF(12f)
        }
        options.forEach { opt ->
            val tv = TextView(this).apply {
                text = opt
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(theme.keyText)
                setPadding(dp(11), dp(7), dp(11), dp(7))
                setOnClickListener {
                    playFeedback(this)
                    when (opt) {
                        "Copy" -> executeShortcutAction(KeyAction.COPY)
                        "Paste" -> executeShortcutAction(KeyAction.PASTE)
                        "Cut" -> executeShortcutAction(KeyAction.CUT)
                        "Select All" -> executeShortcutAction(KeyAction.SELECT_ALL)
                        "Undo" -> executeShortcutAction(KeyAction.UNDO)
                        else -> {
                            currentInputConnection?.commitText(opt, 1)
                            currentWordCache += opt
                            renderToolbar()
                        }
                    }
                    longPressPopup?.dismiss()
                }
            }
            row.addView(tv)
        }
        val pw = PopupWindow(row, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true).apply {
            isOutsideTouchable = true
        }
        runCatching {
            pw.showAsDropDown(anchor, -dp(24), -anchor.height - dp(52))
            longPressPopup = pw
        }
    }

    private fun showStatusBadge(text: String) {
        statusToastText = text
        clearStatusRunnable?.let { mainHandler.removeCallbacks(it) }
        renderToolbar()
        clearStatusRunnable = Runnable {
            statusToastText = null
            renderToolbar()
        }.also { mainHandler.postDelayed(it, 1300L) }
    }

    private fun playFeedback(v: View) {
        if (prefs.hapticFeedback) {
            runCatching { v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
        }
        if (prefs.soundOnKeypress) {
            runCatching {
                val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                am?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.35f)
            }
        }
    }

    // ==================== GBOARD-STYLE MORE TOOLS GRID (Image 3) ====================
    private fun renderMoreToolsPanel(body: LinearLayout) {
        val theme = currentTheme()
        val mode = prefs.layoutMode
        val tools = listOf(
            Triple("🎨", "Theme") { panel = KbdPanel.THEME_PICKER; renderCurrentView() },
            Triple("📋", "Clipboard") { panel = KbdPanel.CLIPBOARD; renderCurrentView() },
            Triple("⟨I⟩", "Text Edit") { panel = KbdPanel.TEXT_EDIT; renderCurrentView() },
            Triple("⇔", if (mode == KeyboardLayoutMode.SPLIT) "Normal" else "Split") {
                prefs.layoutMode = if (mode == KeyboardLayoutMode.SPLIT) KeyboardLayoutMode.NORMAL else KeyboardLayoutMode.SPLIT
                panel = KbdPanel.KEYS
                rebuildShell()
            },
            Triple("◧", if (mode == KeyboardLayoutMode.ONE_HANDED_LEFT || mode == KeyboardLayoutMode.ONE_HANDED_RIGHT) "Full Size" else "One-handed") {
                prefs.layoutMode = if (mode == KeyboardLayoutMode.ONE_HANDED_LEFT || mode == KeyboardLayoutMode.ONE_HANDED_RIGHT) {
                    KeyboardLayoutMode.NORMAL
                } else {
                    KeyboardLayoutMode.ONE_HANDED_RIGHT
                }
                panel = KbdPanel.KEYS
                rebuildShell()
            },
            Triple("⧉", if (mode == KeyboardLayoutMode.FLOATING) "Dock" else "Floating") {
                prefs.layoutMode = if (mode == KeyboardLayoutMode.FLOATING) KeyboardLayoutMode.NORMAL else KeyboardLayoutMode.FLOATING
                panel = KbdPanel.KEYS
                rebuildShell()
            },
            Triple("✨", "Kitchen") { panel = KbdPanel.EMOJI_KITCHEN; renderCurrentView() },
            Triple("文A", "Translate") { panel = KbdPanel.TRANSLATE; renderCurrentView() },
            Triple("⚙", "Settings") {
                val intent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra("extra_open_keyboard_settings", true)
                }
                startActivity(intent)
            }
        )

        val grid = GridLayout(this).apply {
            columnCount = 3
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(236)
            )
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        tools.forEach { (icon, title, onClick) ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(74)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                }
                setOnClickListener {
                    playFeedback(this)
                    onClick()
                }
            }
            val circle = TextView(this).apply {
                text = icon
                textSize = 20f
                gravity = Gravity.CENTER
                setTextColor(theme.keyText)
                background = GradientDrawable().apply {
                    setColor(theme.keyBg)
                    cornerRadius = dpF(26f)
                    setStroke(dp(1), theme.borderColor)
                }
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
            }
            val label = TextView(this).apply {
                text = title
                textSize = 11.5f
                setTextColor(theme.keyText)
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, 0)
            }
            cell.addView(circle)
            cell.addView(label)
            grid.addView(cell)
        }
        body.addView(grid)
    }

    // ==================== EMOJI PANEL ====================
    private fun renderEmojiPanel(body: LinearLayout) {
        val theme = currentTheme()
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36))
        }
        KeyboardEmojiData.CATEGORIES.forEachIndexed { idx, cat ->
            val tv = TextView(this).apply {
                text = cat.icon
                textSize = 18f
                gravity = Gravity.CENTER
                background = if (idx == emojiCategoryIndex) GradientDrawable().apply {
                    setColor(Color.argb(55, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent)))
                    cornerRadius = dpF(10f)
                } else null
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener {
                    emojiCategoryIndex = idx
                    renderCurrentView()
                }
            }
            tabs.addView(tv)
        }
        tabs.addView(toolbarIconBtn("⌫", theme, false) { handleBackspace() })
        body.addView(tabs)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(200))
        }
        val grid = GridLayout(this).apply {
            columnCount = 8
            setPadding(dp(4), dp(4), dp(4), dp(8))
        }
        val list = KeyboardEmojiData.CATEGORIES[emojiCategoryIndex].emojis
        val filtered = if (emojiSearchQuery.isBlank()) list else list
        filtered.forEach { emoji ->
            val tv = TextView(this).apply {
                text = emoji
                textSize = 24f * prefs.emojiScale
                gravity = Gravity.CENTER
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp((40 * prefs.emojiScale).toInt())
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                }
                setOnClickListener {
                    playFeedback(this)
                    currentInputConnection?.commitText(emoji, 1)
                }
            }
            grid.addView(tv)
        }
        scroll.addView(grid)
        body.addView(scroll)
    }

    // ==================== EMOJI KITCHEN (MIX 2 EMOJIS) ====================
    private fun renderEmojiKitchenPanel(body: LinearLayout) {
        val theme = currentTheme()
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val leftView = TextView(this).apply { text = kitchenLeft; textSize = 30f; setPadding(dp(12), dp(2), dp(12), dp(2)) }
        val plus = TextView(this).apply { text = "+"; textSize = 22f; setTextColor(theme.accent) }
        val rightView = TextView(this).apply { text = kitchenRight; textSize = 30f; setPadding(dp(12), dp(2), dp(12), dp(2)) }
        val sendBtn = TextView(this).apply {
            text = "Send Sticker"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(theme.accentText)
            background = GradientDrawable().apply { setColor(theme.accent); cornerRadius = dpF(14f) }
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener {
                playFeedback(this)
                sendKitchenSticker(kitchenLeft, kitchenRight)
            }
        }
        topRow.addView(leftView)
        topRow.addView(plus)
        topRow.addView(rightView)
        topRow.addView(sendBtn)
        body.addView(topRow)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(164))
        }
        val grid = GridLayout(this).apply {
            columnCount = 7
            setPadding(dp(6), dp(4), dp(6), dp(8))
        }
        var pickLeftNext = true
        KeyboardEmojiData.KITCHEN_BASE.forEach { emoji ->
            val tv = TextView(this).apply {
                text = emoji
                textSize = 25f
                gravity = Gravity.CENTER
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(42)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                }
                setOnClickListener {
                    playFeedback(this)
                    if (pickLeftNext) kitchenLeft = emoji else kitchenRight = emoji
                    pickLeftNext = !pickLeftNext
                    leftView.text = kitchenLeft
                    rightView.text = kitchenRight
                }
            }
            grid.addView(tv)
        }
        scroll.addView(grid)
        body.addView(scroll)
    }

    private fun sendKitchenSticker(left: String, right: String) {
        ioExecutor.execute {
            val file = KeyboardEmojiData.renderEmojiKitchenCombo(this, left, right)
            mainHandler.post {
                val sent = commitImageFile(file, "Emoji Kitchen $left+$right", "$left$right")
                showStatusBadge(if (sent) "Sticker sent!" else "Inserted $left$right")
            }
        }
    }

    // ==================== STICKERS PANEL ====================
    private fun renderStickersPanel(body: LinearLayout) {
        val theme = currentTheme()
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(236))
        }
        val grid = GridLayout(this).apply {
            columnCount = 3
            setPadding(dp(8), dp(6), dp(8), dp(8))
        }
        KeyboardEmojiData.STICKERS.forEach { spec ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(spec.startColor, spec.endColor)
                ).apply { cornerRadius = dpF(14f) }
                setPadding(dp(8), dp(10), dp(8), dp(10))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(78)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
                setOnClickListener {
                    playFeedback(this)
                    ioExecutor.execute {
                        val file = KeyboardEmojiData.renderStickerPng(this@MyHelperInputMethodService, spec)
                        mainHandler.post {
                            val sent = commitImageFile(file, spec.label, "${spec.emoji} ${spec.label} ${spec.sub}")
                            showStatusBadge(if (sent) "Sticker sent!" else "Inserted text")
                        }
                    }
                }
            }
            card.addView(TextView(this).apply { text = spec.emoji; textSize = 20f; gravity = Gravity.CENTER })
            card.addView(TextView(this).apply {
                text = spec.label; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE); gravity = Gravity.CENTER; maxLines = 1
            })
            grid.addView(card)
        }
        scroll.addView(grid)
        body.addView(scroll)
    }

    private fun commitImageFile(file: File, description: String, fallbackText: String): Boolean {
        val ic = currentInputConnection ?: return false
        val info = currentInputEditorInfo ?: return false
        val mimeTypes = EditorInfoCompat.getContentMimeTypes(info)
        val supportsPng = mimeTypes.any { it.equals("image/png", true) || it.equals("image/*", true) }
        if (supportsPng) {
            return runCatching {
                val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
                val contentInfo = InputContentInfoCompat(
                    uri,
                    android.content.ClipDescription(description, arrayOf("image/png")),
                    null
                )
                InputConnectionCompat.commitContent(
                    ic,
                    info,
                    contentInfo,
                    InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                    null
                )
            }.getOrDefault(false).also { ok ->
                if (!ok) ic.commitText(fallbackText, 1)
            }
        }
        ic.commitText(fallbackText, 1)
        return false
    }

    // ==================== GIF PANEL ====================
    private fun renderGifPanel(body: LinearLayout) {
        val theme = currentTheme()
        val chips = listOf("Love", "Funny", "Salaam", "Thanks", "Celebrate", "Morning", "Good Night", "Sad", "Wow")
        val row = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        chips.forEach { term ->
            val tv = TextView(this).apply {
                text = term
                textSize = 12f
                setTextColor(theme.keyText)
                background = GradientDrawable().apply {
                    setColor(theme.keyBg); cornerRadius = dpF(14f)
                    setStroke(dp(1), theme.borderColor)
                }
                setPadding(dp(12), dp(6), dp(12), dp(6))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener {
                    gifQueryText = term
                    openGifSearchInBrowser(term)
                }
            }
            chipRow.addView(tv)
        }
        row.addView(chipRow)
        body.addView(row)

        val infoText = TextView(this).apply {
            text = "Tap a mood to browse animated GIFs, or send instant reaction stickers:"
            textSize = 11f
            setTextColor(theme.keyHintText)
            setPadding(dp(10), dp(2), dp(10), dp(6))
        }
        body.addView(infoText)

        // Reuse instant crisp sticker cards below GIF search chips!
        renderStickersPanel(body)
    }

    private fun openGifSearchInBrowser(query: String) {
        runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://tenor.com/search/$encoded-gifs")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
    }

    // ==================== CLIPBOARD MANAGER (WITH PINNING) ====================
    private fun renderClipboardPanel(body: LinearLayout) {
        val theme = currentTheme()
        val items = prefs.getClipboardItems()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        header.addView(TextView(this).apply {
            text = "${items.size} saved clips"
            textSize = 11.5f
            setTextColor(theme.keyHintText)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (items.any { !it.pinned }) {
            header.addView(TextView(this).apply {
                text = "Clear unpinned"
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(theme.accent)
                setOnClickListener {
                    prefs.clearUnpinnedClipboard()
                    renderCurrentView()
                }
            })
        }
        body.addView(header)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(200))
        }
        val listCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(2), dp(8), dp(8))
        }
        if (items.isEmpty()) {
            listCol.addView(TextView(this).apply {
                text = "Copied texts will appear here. Hold C to Copy or V to Paste!"
                textSize = 12.5f
                setTextColor(theme.keyHintText)
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(28), dp(12), dp(28))
            })
        } else {
            items.forEach { clip ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        setColor(theme.keyBg)
                        cornerRadius = dpF(12f)
                        if (clip.pinned) setStroke(dp(1), theme.accent)
                    }
                    setPadding(dp(10), dp(8), dp(6), dp(8))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(6) }
                }
                row.addView(TextView(this).apply {
                    text = clip.text
                    textSize = 12.5f
                    maxLines = 2
                    setTextColor(theme.keyText)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener {
                        playFeedback(this)
                        currentInputConnection?.commitText(clip.text, 1)
                        showStatusBadge("Pasted ✓")
                    }
                })
                row.addView(toolbarIconBtn(if (clip.pinned) "📌" else "📍", theme, clip.pinned) {
                    prefs.togglePinClipboard(clip.text)
                    renderCurrentView()
                })
                row.addView(toolbarIconBtn("✕", theme, false) {
                    prefs.deleteClipboard(clip.text)
                    renderCurrentView()
                })
                listCol.addView(row)
            }
        }
        scroll.addView(listCol)
        body.addView(scroll)
    }

    // ==================== TEXT EDITING PAD ====================
    private fun renderTextEditPanel(body: LinearLayout) {
        val theme = currentTheme()
        val grid = GridLayout(this).apply {
            columnCount = 4
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(224))
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        fun btn(label: String, active: Boolean = false, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = label
                textSize = 13f
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (active) theme.accentText else theme.keyText)
                background = GradientDrawable().apply {
                    setColor(if (active) theme.accent else theme.keyBg)
                    cornerRadius = dpF(12f)
                }
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(48)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
                setOnClickListener {
                    playFeedback(this)
                    onClick()
                }
            }
        }

        grid.addView(btn("⇤ Start") { currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MOVE_HOME)) })
        grid.addView(btn("↑") { currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)) })
        grid.addView(btn("End ⇥") { currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MOVE_END)) })
        grid.addView(btn("Select All") { executeShortcutAction(KeyAction.SELECT_ALL) })

        grid.addView(btn("←") { moveCursor(-1) })
        grid.addView(btn(if (selectingActive) "Select ON" else "Select", active = selectingActive) {
            selectingActive = !selectingActive
            renderCurrentView()
        })
        grid.addView(btn("→") { moveCursor(1) })
        grid.addView(btn("⌫ Del") { handleBackspace() })

        grid.addView(btn("Copy") { executeShortcutAction(KeyAction.COPY) })
        grid.addView(btn("↓") { currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)) })
        grid.addView(btn("Cut") { executeShortcutAction(KeyAction.CUT) })
        grid.addView(btn("Paste") { executeShortcutAction(KeyAction.PASTE) })

        grid.addView(btn("Undo") { executeShortcutAction(KeyAction.UNDO) })
        grid.addView(btn("Clip") { panel = KbdPanel.CLIPBOARD; renderCurrentView() })
        grid.addView(btn("Done") { panel = KbdPanel.KEYS; renderCurrentView() })
        grid.addView(btn("↵") { handleEnter() })

        body.addView(grid)
    }

    // ==================== REAL-TIME TRANSLATE BAR ====================
    private fun renderTranslatePanel(body: LinearLayout) {
        val theme = currentTheme()
        val langBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        listOf("en" to "English", "bn" to "বাংলা", "ar" to "العربية", "hi" to "हिन्दी").forEach { (code, name) ->
            val selected = prefs.translateTargetLang == code
            val chip = TextView(this).apply {
                text = "→ $name"
                textSize = 11.5f
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (selected) theme.accentText else theme.keyText)
                background = GradientDrawable().apply {
                    setColor(if (selected) theme.accent else theme.keyBg)
                    cornerRadius = dpF(12f)
                }
                setPadding(dp(9), dp(5), dp(9), dp(5))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener {
                    prefs.translateTargetLang = code
                    if (translateInputText.isNotBlank()) runLiveTranslate(translateInputText)
                    renderCurrentView()
                }
            }
            langBar.addView(chip)
        }
        body.addView(langBar)

        val textToTranslate = currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
            .ifBlank { currentInputConnection?.getTextBeforeCursor(200, 0)?.toString().orEmpty().trim() }
        if (textToTranslate.isNotBlank()) translateInputText = textToTranslate

        val preview = TextView(this).apply {
            text = if (translateOutput.isNotBlank()) {
                translateOutput
            } else if (translateInputText.isNotBlank()) {
                "Tap Translate for:\n\"${translateInputText.take(80)}\""
            } else {
                "Type text in any app (or select it), then tap Translate!"
            }
            textSize = 13.5f
            setTextColor(theme.keyText)
            background = GradientDrawable().apply {
                setColor(theme.keyBg); cornerRadius = dpF(12f)
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(104)).apply {
                setMargins(dp(8), dp(4), dp(8), dp(6))
            }
        }
        body.addView(preview)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(2), dp(8), dp(10))
        }
        val trBtn = TextView(this).apply {
            text = "Translate"
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(theme.accentText)
            background = GradientDrawable().apply { setColor(theme.accent); cornerRadius = dpF(12f) }
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(6) }
            setOnClickListener {
                playFeedback(this)
                if (translateInputText.isNotBlank()) runLiveTranslate(translateInputText)
                else showStatusBadge("Type text first")
            }
        }
        val insertBtn = TextView(this).apply {
            text = "Insert"
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(theme.keyText)
            background = GradientDrawable().apply {
                setColor(theme.keyBg); cornerRadius = dpF(12f); setStroke(dp(1), theme.borderColor)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f)
            setOnClickListener {
                playFeedback(this)
                if (translateOutput.isNotBlank()) {
                    currentInputConnection?.commitText(translateOutput, 1)
                    panel = KbdPanel.KEYS
                    renderCurrentView()
                }
            }
        }
        btnRow.addView(trBtn)
        btnRow.addView(insertBtn)
        body.addView(btnRow)
    }

    private fun runLiveTranslate(text: String) {
        val target = prefs.translateTargetLang
        showStatusBadge("Translating…")
        ioExecutor.execute {
            val out = runCatching {
                val enc = URLEncoder.encode(text, "UTF-8")
                val conn = URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$target&dt=t&q=$enc")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 7000
                conn.readTimeout = 7000
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()
                val arr = JSONArray(body).optJSONArray(0) ?: return@runCatching ""
                buildString {
                    for (i in 0 until arr.length()) {
                        append(arr.optJSONArray(i)?.optString(0).orEmpty())
                    }
                }.trim()
            }.getOrDefault("")
            mainHandler.post {
                translateOutput = out.ifBlank { "Translation failed — check internet." }
                statusToastText = null
                renderCurrentView()
            }
        }
    }

    // ==================== QUICK GOOGLE SEARCH PANEL ====================
    private fun renderSearchPanel(body: LinearLayout) {
        val theme = currentTheme()
        val selectedOrBefore = currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
            .ifBlank { currentInputConnection?.getTextBeforeCursor(60, 0)?.toString().orEmpty().trim() }
        if (selectedOrBefore.isNotBlank()) searchInputText = selectedOrBefore

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(14))
        }
        col.addView(TextView(this).apply {
            text = if (searchInputText.isNotBlank()) "Search Google for:\n\"$searchInputText\"" else "Type or select text, then search Google directly."
            textSize = 14f
            setTextColor(theme.keyText)
            background = GradientDrawable().apply { setColor(theme.keyBg); cornerRadius = dpF(14f) }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(100)).apply {
                bottomMargin = dp(10)
            }
        })
        col.addView(TextView(this).apply {
            text = "Open Google Search"
            gravity = Gravity.CENTER
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(theme.accentText)
            background = GradientDrawable().apply { setColor(theme.accent); cornerRadius = dpF(14f) }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46))
            setOnClickListener {
                playFeedback(this)
                val q = searchInputText.ifBlank { "hello" }
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${URLEncoder.encode(q, "UTF-8")}")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(intent)
                }
            }
        })
        body.addView(col)
    }

    // ==================== QUICK THEME PICKER ====================
    private fun renderThemePickerPanel(body: LinearLayout) {
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(224))
        }
        val grid = GridLayout(this).apply {
            columnCount = 3
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        KeyboardThemes.ALL.forEach { t ->
            val selected = t.id == prefs.themeId
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(t.bg)
                    cornerRadius = dpF(12f)
                    setStroke(if (selected) dp(2) else dp(1), if (selected) t.accent else t.borderColor)
                }
                setPadding(dp(6), dp(12), dp(6), dp(12))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(64)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
                setOnClickListener {
                    playFeedback(this)
                    prefs.themeId = t.id
                    prefs.customBgPath = ""
                    rebuildShell()
                }
            }
            card.addView(TextView(this).apply {
                text = t.label
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(t.keyText)
                gravity = Gravity.CENTER
            })
            card.addView(View(this).apply {
                background = GradientDrawable().apply { setColor(t.accent); cornerRadius = dpF(4f) }
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(5)).apply { topMargin = dp(6) }
            })
            grid.addView(card)
        }
        scroll.addView(grid)
        body.addView(scroll)
    }

    private fun launchVoiceTyping() {
        val intent = Intent(this, KeyboardVoiceActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(KeyboardVoiceActivity.EXTRA_LANG_TAG, prefs.currentLanguage.speechTag)
        }
        runCatching { startActivity(intent) }
    }

    companion object {
        private var instanceRef: WeakReference<MyHelperInputMethodService>? = null

        fun commitVoiceText(text: String) {
            instanceRef?.get()?.let { ime ->
                ime.mainHandler.post {
                    ime.currentInputConnection?.commitText("$text ", 1)
                    ime.dictEngine.recordWord(text.trim())
                    ime.showStatusBadge("Voice ✓")
                }
            }
        }
    }
}
