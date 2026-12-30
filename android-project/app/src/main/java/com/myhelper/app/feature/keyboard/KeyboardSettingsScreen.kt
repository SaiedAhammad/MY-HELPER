package com.myhelper.app.feature.keyboard

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.myhelper.app.R
import java.io.File
import kotlin.math.roundToInt

private fun isImeEnabled(context: Context): Boolean {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return false
    val target = ComponentName(context, MyHelperInputMethodService::class.java).flattenToShortString()
    return imm.enabledInputMethodList.any {
        it.packageName == context.packageName ||
            it.component?.flattenToShortString() == target
    }
}

private fun isImeSelected(context: Context): Boolean {
    val current = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
    return current.startsWith("${context.packageName}/")
}

@Composable
fun KeyboardSettingsScreen(
    onClose: () -> Unit,
    onOpenDictionary: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val prefs = remember { KeyboardPrefs(context) }

    var imeEnabled by remember { mutableStateOf(isImeEnabled(context)) }
    var imeSelected by remember { mutableStateOf(isImeSelected(context)) }
    var testInput by remember { mutableStateOf("") }

    var enabledLangs by remember { mutableStateOf(prefs.enabledLanguages) }
    var currentLang by remember { mutableStateOf(prefs.currentLanguage) }
    var themeId by remember { mutableStateOf(prefs.themeId) }
    var customBgPath by remember { mutableStateOf(prefs.customBgPath) }
    var customBgOpacity by remember { mutableFloatStateOf(prefs.customBgOpacity) }
    var layoutMode by remember { mutableStateOf(prefs.layoutMode) }
    var heightScale by remember { mutableFloatStateOf(prefs.heightScale) }
    var fontScale by remember { mutableFloatStateOf(prefs.fontScale) }
    var emojiScale by remember { mutableFloatStateOf(prefs.emojiScale) }
    var floatingWidthRatio by remember { mutableFloatStateOf(prefs.floatingWidthRatio) }

    var showNumberRow by remember { mutableStateOf(prefs.showNumberRow) }
    var showSecondaryHints by remember { mutableStateOf(prefs.showSecondaryHints) }
    var autocorrect by remember { mutableStateOf(prefs.autocorrect) }
    var multilingualSuggestions by remember { mutableStateOf(prefs.multilingualSuggestions) }
    var spacebarSwipeSwitchesLang by remember { mutableStateOf(prefs.spacebarSwipeSwitchesLang) }
    var keyPopup by remember { mutableStateOf(prefs.keyPopup) }
    var hapticFeedback by remember { mutableStateOf(prefs.hapticFeedback) }
    var soundOnKeypress by remember { mutableStateOf(prefs.soundOnKeypress) }

    var clipCount by remember { mutableIntStateOf(prefs.getClipboardItems().size) }
    var pinnedClipCount by remember { mutableIntStateOf(prefs.getClipboardItems().count { it.pinned }) }
    var learnedCount by remember { mutableIntStateOf(prefs.getLearnedWords().size) }

    val refreshStatus = {
        imeEnabled = isImeEnabled(context)
        imeSelected = isImeSelected(context)
        val clips = prefs.getClipboardItems()
        clipCount = clips.size
        pinnedClipCount = clips.count { it.pinned }
        learnedCount = prefs.getLearnedWords().size
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshStatus()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val pickBgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val dest = File(context.filesDir, "keyboard_bg.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { out -> input.copyTo(out) }
                }
                if (dest.exists() && dest.length() > 0L) {
                    prefs.customBgPath = dest.absolutePath
                    prefs.bumpVersion()
                    customBgPath = dest.absolutePath
                    Toast.makeText(
                        context,
                        if (isBn) "কিবোর্ড ব্যাকগ্রাউন্ড ছবি সেট হয়েছে" else "Keyboard background updated",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }.onFailure {
                Toast.makeText(
                    context,
                    if (isBn) "ছবি লোড করা যায়নি" else "Could not load image",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back_label),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tool_keyboard),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isBn) "বাংলা প্রভাত · আরবি · ইংরেজি · ফ্লোটিং" else "Bangla Probhat · Arabic · English · Floating",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onOpenDictionary != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenDictionary)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(
                            Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.tool_dictionary),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Setup Status Card
            KbdSettingsCard(
                title = if (isBn) "কিবোর্ড চালু ও সেটআপ" else "Enable & Select Keyboard",
                subtitle = if (imeSelected) {
                    if (isBn) "মাই কিবোর্ড এখন অ্যাক্টিভ আছে" else "My Keyboard is active now"
                } else if (imeEnabled) {
                    if (isBn) "কিবোর্ড চালু আছে — এখন ডিফল্ট হিসেবে বাছুন" else "Enabled — tap Select to use it"
                } else {
                    if (isBn) "২টি ধাপে আপনার ফোনে কিবোর্ড চালু করুন" else "Follow 2 quick steps to activate"
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (imeEnabled) Color(0xFF0F766E) else MaterialTheme.colorScheme.primary
                        ),
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (imeEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.Keyboard,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (imeEnabled) {
                                if (isBn) "১. চালু আছে" else "1. Enabled"
                            } else {
                                if (isBn) "১. চালু করুন" else "1. Enable"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    Button(
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (imeSelected) Color(0xFF059669) else Color(0xFF2563EB)
                        ),
                        onClick = {
                            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                            imm?.showInputMethodPicker()
                        }
                    ) {
                        Icon(
                            imageVector = if (imeSelected) Icons.Rounded.CheckCircle else Icons.Rounded.TouchApp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (imeSelected) {
                                if (isBn) "২. অ্যাক্টিভ" else "2. Active"
                            } else {
                                if (isBn) "২. সিলেক্ট করুন" else "2. Select"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = testInput,
                    onValueChange = { testInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    maxLines = 3,
                    label = { Text(if (isBn) "এখানে টাইপ করে পরীক্ষা করুন…" else "Tap here to test keyboard…") },
                    placeholder = {
                        Text(
                            if (isBn) "C/V/X/A/Z ধরে রাখুন · স্পেসবারে সোয়াইপ করুন"
                            else "Hold C/V/X/A/Z · Swipe spacebar to switch"
                        )
                    }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isBn) {
                        "টিপস: ইংরেজি কিবোর্ডে C=কপি, V=পেস্ট, X=কাট, A=সিলেক্ট অল, Z=আনডু (চেপে ধরে রাখুন)।"
                    } else {
                        "Tip: Long-press C=Copy, V=Paste, X=Cut, A=Select All, Z=Undo on English keys."
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Languages
            KbdSettingsCard(
                title = if (isBn) "ভাষা ও দ্রুত পরিবর্তন (৩টি ভাষা)" else "Languages (Quick Switch)",
                subtitle = if (isBn) "স্পেসবারে বামে/ডানে সোয়াইপ বা গ্লোব বাটনে বদলান" else "Swipe spacebar or tap Globe to switch"
            ) {
                enabledLangs.forEachIndexed { idx, lang ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (lang == currentLang) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                else Color.Transparent
                            )
                            .clickable {
                                currentLang = lang
                                prefs.currentLanguage = lang
                                prefs.bumpVersion()
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${lang.displayLabel} (${lang.shortLabel})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when (lang) {
                                    KeyboardLang.BANGLA_PROBHAT -> if (isBn) "রেডমি/প্রভাত বাংলা লেআউট" else "Ridmik / Probhat Bangla layout"
                                    KeyboardLang.ENGLISH -> if (isBn) "QWERTY + C/V/X/A/Z শর্টকাট" else "QWERTY + C/V/X/A/Z shortcuts"
                                    KeyboardLang.ARABIC -> if (isBn) "আরবি RTL কিবোর্ড" else "Arabic RTL layout"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                enabled = idx > 0,
                                onClick = {
                                    val m = enabledLangs.toMutableList()
                                    val item = m.removeAt(idx)
                                    m.add(idx - 1, item)
                                    enabledLangs = m
                                    prefs.enabledLanguages = m
                                    prefs.bumpVersion()
                                }
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                enabled = idx < enabledLangs.lastIndex,
                                onClick = {
                                    val m = enabledLangs.toMutableList()
                                    val item = m.removeAt(idx)
                                    m.add(idx + 1, item)
                                    enabledLangs = m
                                    prefs.enabledLanguages = m
                                    prefs.bumpVersion()
                                }
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Switch(
                                checked = true,
                                enabled = enabledLangs.size > 1,
                                onCheckedChange = { checked ->
                                    if (!checked && enabledLangs.size > 1) {
                                        val m = enabledLangs.filter { it != lang }
                                        enabledLangs = m
                                        prefs.enabledLanguages = m
                                        if (currentLang == lang) {
                                            currentLang = m.first()
                                            prefs.currentLanguage = currentLang
                                        }
                                        prefs.bumpVersion()
                                    }
                                }
                            )
                        }
                    }
                }
                val disabledLangs = KeyboardLang.entries.filter { it !in enabledLangs }
                disabledLangs.forEach { lang ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${lang.displayLabel} (${lang.shortLabel})",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Switch(
                            checked = false,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    val m = enabledLangs + lang
                                    enabledLangs = m
                                    prefs.enabledLanguages = m
                                    prefs.bumpVersion()
                                }
                            }
                        )
                    }
                }
            }

            // Themes & Custom Background Photo
            KbdSettingsCard(
                title = if (isBn) "থিম ও কাস্টম ছবি" else "Themes & Custom Background",
                subtitle = if (isBn) "৯টি রেডি থিম অথবা নিজের ছবি লাগান" else "9 built-in themes or pick your own photo"
            ) {
                KeyboardThemes.ALL.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { spec ->
                            val selected = themeId == spec.id
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(spec.bg))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color(spec.accent) else Color(spec.borderColor),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        themeId = spec.id
                                        prefs.themeId = spec.id
                                        prefs.bumpVersion()
                                    }
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    repeat(3) { i ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(14.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (i == 2) Color(spec.accent) else Color(spec.keyBg))
                                        )
                                    }
                                }
                                Text(
                                    text = spec.label.replace("Gboard ", ""),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(spec.keyText),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = { pickBgLauncher.launch(arrayOf("image/*")) }
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isBn) "ছবি বাছুন" else "Pick Photo",
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                    if (customBgPath.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                runCatching { File(customBgPath).delete() }
                                prefs.customBgPath = ""
                                customBgPath = ""
                                prefs.bumpVersion()
                            }
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "মুছুন" else "Remove", fontSize = 12.sp)
                        }
                    }
                }

                if (customBgPath.isNotBlank() && File(customBgPath).exists()) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        AsyncImage(
                            model = File(customBgPath),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = customBgOpacity))
                        )
                        Text(
                            text = if (isBn) "প্রিভিউ (${(customBgOpacity * 100).roundToInt()}% ডার্ক)" else "Preview (${(customBgOpacity * 100).roundToInt()}% dim)",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isBn) "ব্যাকগ্রাউন্ড ডার্কনেস: ${(customBgOpacity * 100).roundToInt()}%" else "Background dim: ${(customBgOpacity * 100).roundToInt()}%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = customBgOpacity,
                        onValueChange = {
                            customBgOpacity = it
                            prefs.customBgOpacity = it
                            prefs.bumpVersion()
                        },
                        valueRange = 0f..0.90f
                    )
                }
            }

            // Layout Mode
            KbdSettingsCard(
                title = if (isBn) "লেআউট মোড" else "Layout Mode",
                subtitle = if (isBn) "কিবোর্ডের ••• বাটন থেকেও সাথে সাথে বদলাতে পারবেন" else "Also switch anytime from ••• More Tools"
            ) {
                val modes = listOf(
                    KeyboardLayoutMode.NORMAL to if (isBn) "সাধারণ" else "Normal",
                    KeyboardLayoutMode.FLOATING to if (isBn) "ফ্লোটিং" else "Floating",
                    KeyboardLayoutMode.SPLIT to if (isBn) "স্প্লিট" else "Split",
                    KeyboardLayoutMode.ONE_HANDED_LEFT to if (isBn) "একহাতে বাম" else "Left 1H",
                    KeyboardLayoutMode.ONE_HANDED_RIGHT to if (isBn) "একহাতে ডান" else "Right 1H"
                )
                modes.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { (mode, label) ->
                            val selected = layoutMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) Brush.linearGradient(listOf(Color(0xFF14B8A6), Color(0xFF0F766E)))
                                        else Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            )
                                        )
                                    )
                                    .clickable {
                                        layoutMode = mode
                                        prefs.layoutMode = mode
                                        prefs.bumpVersion()
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            // Size Sliders
            KbdSettingsCard(
                title = if (isBn) "সাইজ ও ফন্ট" else "Size & Font Scaling",
                subtitle = if (isBn) "উচ্চতা, অক্ষরের সাইজ ও ইমোজি বড়-ছোট করুন" else "Adjust keyboard height, key text, emoji & width"
            ) {
                KbdSliderRow(
                    label = if (isBn) "কিবোর্ড উচ্চতা" else "Keyboard height",
                    value = heightScale,
                    range = 0.75f..1.35f,
                    onChange = {
                        heightScale = it
                        prefs.heightScale = it
                        prefs.bumpVersion()
                    }
                )
                KbdSliderRow(
                    label = if (isBn) "অক্ষরের সাইজ" else "Key font size",
                    value = fontScale,
                    range = 0.80f..1.35f,
                    onChange = {
                        fontScale = it
                        prefs.fontScale = it
                        prefs.bumpVersion()
                    }
                )
                KbdSliderRow(
                    label = if (isBn) "ইমোজির সাইজ" else "Emoji size",
                    value = emojiScale,
                    range = 0.80f..1.35f,
                    onChange = {
                        emojiScale = it
                        prefs.emojiScale = it
                        prefs.bumpVersion()
                    }
                )
                KbdSliderRow(
                    label = if (isBn) "ফ্লোটিং প্রস্থ" else "Floating width",
                    value = floatingWidthRatio,
                    range = 0.62f..0.98f,
                    onChange = {
                        floatingWidthRatio = it
                        prefs.floatingWidthRatio = it
                        prefs.bumpVersion()
                    }
                )
            }

            // Typing & Feedback Toggles
            KbdSettingsCard(
                title = if (isBn) "টাইপিং ও ফিডব্যাক" else "Typing & Feedback",
                subtitle = if (isBn) "সাজেশন, অটোকরেক্ট, সাউন্ড ও ভাইব্রেশন" else "Suggestions, autocorrect, popup, sound & haptics"
            ) {
                KbdSwitchRow(
                    title = if (isBn) "নাম্বার সারি দেখান" else "Show number row",
                    checked = showNumberRow
                ) {
                    showNumberRow = it; prefs.showNumberRow = it; prefs.bumpVersion()
                }
                KbdSwitchRow(
                    title = if (isBn) "অক্ষরের কোণে লং-প্রেস হিন্ট" else "Long-press character hints",
                    checked = showSecondaryHints
                ) {
                    showSecondaryHints = it; prefs.showSecondaryHints = it; prefs.bumpVersion()
                }
                KbdSwitchRow(
                    title = if (isBn) "অটোকরেক্ট (স্বয়ংক্রিয় ঠিক করা)" else "Autocorrect",
                    checked = autocorrect
                ) {
                    autocorrect = it; prefs.autocorrect = it; prefs.bumpVersion()
                }
                KbdSwitchRow(
                    title = if (isBn) "একাধিক ভাষায় সাজেশন" else "Multilingual suggestions",
                    checked = multilingualSuggestions
                ) {
                    multilingualSuggestions = it; prefs.multilingualSuggestions = it; prefs.bumpVersion()
                }
                KbdSwitchRow(
                    title = if (isBn) "স্পেসবার সোয়াইপে ভাষা পরিবর্তন" else "Spacebar swipe switches language",
                    checked = spacebarSwipeSwitchesLang
                ) {
                    spacebarSwipeSwitchesLang = it; prefs.spacebarSwipeSwitchesLang = it; prefs.bumpVersion()
                }
                KbdSwitchRow(
                    title = if (isBn) "কী-প্রেস পপআপ" else "Key popup on tap",
                    checked = keyPopup
                ) {
                    keyPopup = it; prefs.keyPopup = it; prefs.bumpVersion()
                }
                KbdSwitchRow(
                    title = if (isBn) "ভাইব্রেশন (হ্যাপটিক)" else "Haptic vibration",
                    checked = hapticFeedback
                ) {
                    hapticFeedback = it; prefs.hapticFeedback = it; prefs.bumpVersion()
                }
                KbdSwitchRow(
                    title = if (isBn) "কী-প্রেস সাউন্ড" else "Sound on keypress",
                    checked = soundOnKeypress
                ) {
                    soundOnKeypress = it; prefs.soundOnKeypress = it; prefs.bumpVersion()
                }
            }

            // Clipboard & Learned Words
            KbdSettingsCard(
                title = if (isBn) "ক্লিপবোর্ড ও শেখা শব্দ" else "Clipboard & Learned Words",
                subtitle = if (isBn) "ক্লিপবোর্ড: $clipCount টি (পিন $pinnedClipCount) · শেখা শব্দ: $learnedCount টি"
                else "Clipboard: $clipCount ($pinnedClipCount pinned) · Learned words: $learnedCount"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            prefs.clearUnpinnedClipboard()
                            refreshStatus()
                            Toast.makeText(
                                context,
                                if (isBn) "আনপিন করা ক্লিপ মুছে ফেলা হয়েছে" else "Cleared unpinned clips",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "ক্লিপ মুছুন" else "Clear clips", fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            prefs.resetLearnedWords()
                            prefs.bumpVersion()
                            refreshStatus()
                            Toast.makeText(
                                context,
                                if (isBn) "শেখা শব্দ রিসেট হয়েছে" else "Learned words reset",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "শব্দ রিসেট" else "Reset words", fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun KbdSettingsCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        content()
    }
}

@Composable
private fun KbdSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = "${(value * 100).roundToInt()}%",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun KbdSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
