package com.myhelper.app.feature.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.R
import com.myhelper.app.feature.window.MultiWindowToolActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

private enum class DictMode { EN_BN, AR_BN, BN_BN }

private data class DictCatDef(val id: String, val bn: String, val en: String)

private val DICT_CATEGORIES = listOf(
    DictCatDef("all", "সব", "All"),
    DictCatDef("military", "সামরিক ও নিরাপত্তা", "Military"),
    DictCatDef("work", "কাজ ও অফিস", "Work"),
    DictCatDef("personal", "ব্যক্তিগত ও দৈনন্দিন", "Personal"),
    DictCatDef("travel", "ভ্রমণ ও যাতায়াত", "Travel"),
    DictCatDef("medical", "চিকিৎসা ও স্বাস্থ্য", "Medical"),
    DictCatDef("food", "খাবার ও বাজার", "Food"),
    DictCatDef("time", "সময় ও সংখ্যা", "Time"),
    DictCatDef("religion", "সালাম ও ধর্মীয়", "Religion"),
    DictCatDef("general", "সাধারণ", "General")
)

private fun dictCategoryLabel(catId: String, isBn: Boolean): String {
    val d = DICT_CATEGORIES.firstOrNull { it.id == catId } ?: return catId
    return if (isBn) d.bn else d.en
}

private data class DictItem(
    val id: String,
    val mode: DictMode,
    val headword: String,
    val subhead: String,
    val posOrType: String,
    val meaning: String,
    val extra: String,
    val example: String,
    val category: String = "general"
)

private object DictionaryRepository {
    @Volatile
    private var cached: Triple<List<DictItem>, List<DictItem>, List<DictItem>>? = null

    fun loadAll(context: Context): Triple<List<DictItem>, List<DictItem>, List<DictItem>> {
        cached?.let { return it }
        val raw = context.assets.open("dictionary_data.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(raw)

        val enList = buildList {
            val arr = root.optJSONArray("en_bn") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val w = o.optString("w")
                add(
                    DictItem(
                        id = "en:$i:$w",
                        mode = DictMode.EN_BN,
                        headword = w,
                        subhead = o.optString("pr"),
                        posOrType = o.optString("pos"),
                        meaning = o.optString("bn"),
                        extra = "",
                        example = o.optString("ex"),
                        category = o.optString("cat", "general").ifBlank { "general" }
                    )
                )
            }
        }
        val arList = buildList {
            val arr = root.optJSONArray("ar_bn") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val ar = o.optString("ar")
                add(
                    DictItem(
                        id = "ar:$i:$ar",
                        mode = DictMode.AR_BN,
                        headword = ar,
                        subhead = o.optString("tr"),
                        posOrType = o.optString("pos"),
                        meaning = o.optString("bn"),
                        extra = "",
                        example = o.optString("ex"),
                        category = o.optString("cat", "general").ifBlank { "general" }
                    )
                )
            }
        }
        val bnList = buildList {
            val arr = root.optJSONArray("bn_bn") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val w = o.optString("w")
                add(
                    DictItem(
                        id = "bn:$i:$w",
                        mode = DictMode.BN_BN,
                        headword = w,
                        subhead = "",
                        posOrType = o.optString("type"),
                        meaning = o.optString("m"),
                        extra = o.optString("syn"),
                        example = o.optString("ex"),
                        category = o.optString("cat", "general").ifBlank { "general" }
                    )
                )
            }
        }
        return Triple(enList, arList, bnList).also { cached = it }
    }

    suspend fun onlineLookup(query: String, mode: DictMode): DictItem? = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext null
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()

        val hasNonAscii = q.any { it.code > 127 }
        val encoded = URLEncoder.encode(q, "UTF-8")

        if (mode == DictMode.EN_BN) {
            val src = if (hasNonAscii) "bn" else "en"
            val dst = if (hasNonAscii) "en" else "bn"
            val trMeaning = fetchGoogleTranslate(client, src, dst, q)
            var phonetic = ""
            var pos = ""
            var example = ""
            var extraDef = ""
            if (!hasNonAscii) {
                runCatching {
                    val req = Request.Builder()
                        .url("https://api.dictionaryapi.dev/api/v2/entries/en/$encoded")
                        .build()
                    client.newCall(req).execute().use { res ->
                        if (res.isSuccessful) {
                            val arr = JSONArray(res.body?.string().orEmpty())
                            val entry = arr.optJSONObject(0)
                            phonetic = entry?.optString("phonetic").orEmpty()
                            val meanings = entry?.optJSONArray("meanings")
                            val firstMeaning = meanings?.optJSONObject(0)
                            pos = firstMeaning?.optString("partOfSpeech").orEmpty()
                            val defs = firstMeaning?.optJSONArray("definitions")
                            val firstDef = defs?.optJSONObject(0)
                            extraDef = firstDef?.optString("definition").orEmpty()
                            example = firstDef?.optString("example").orEmpty()
                        }
                    }
                }
            }
            if (trMeaning.isNotBlank() || extraDef.isNotBlank()) {
                return@withContext DictItem(
                    id = "online:${mode.name}:$q",
                    mode = mode,
                    headword = q,
                    subhead = phonetic,
                    posOrType = pos.ifBlank { "Online" },
                    meaning = trMeaning.ifBlank { extraDef },
                    extra = if (trMeaning.isNotBlank() && extraDef.isNotBlank()) extraDef else "",
                    example = example
                )
            }
        } else if (mode == DictMode.AR_BN) {
            val isArabic = q.any { it.code in 0x0600..0x06FF }
            val src = if (isArabic) "ar" else if (hasNonAscii) "bn" else "en"
            val dst = if (isArabic) "bn" else "ar"
            val tr = fetchGoogleTranslate(client, src, dst, q)
            if (tr.isNotBlank()) {
                return@withContext DictItem(
                    id = "online:ar:$q",
                    mode = mode,
                    headword = q,
                    subhead = "অনলাইন অনুবাদ",
                    posOrType = if (isArabic) "العربية → বাংলা" else "বাংলা → العربية",
                    meaning = tr,
                    extra = "",
                    example = ""
                )
            }
        } else {
            val enTr = fetchGoogleTranslate(client, "bn", "en", q)
            if (enTr.isNotBlank()) {
                return@withContext DictItem(
                    id = "online:bn:$q",
                    mode = mode,
                    headword = q,
                    subhead = "English: $enTr",
                    posOrType = "অনলাইন অর্থ",
                    meaning = fetchGoogleTranslate(client, "en", "bn", enTr).ifBlank { enTr },
                    extra = "",
                    example = ""
                )
            }
        }
        null
    }

    private fun fetchGoogleTranslate(client: OkHttpClient, sl: String, tl: String, text: String): String {
        return runCatching {
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sl&tl=$tl&dt=t&q=" +
                URLEncoder.encode(text, "UTF-8")
            client.newCall(Request.Builder().url(url).build()).execute().use { res ->
                if (!res.isSuccessful) return@use ""
                val arr = JSONArray(res.body?.string().orEmpty())
                val sentences = arr.optJSONArray(0) ?: return@use ""
                buildString {
                    for (i in 0 until sentences.length()) {
                        append(sentences.optJSONArray(i)?.optString(0).orEmpty())
                    }
                }.trim()
            }
        }.getOrDefault("")
    }
}

private fun loadDictFavs(context: Context): Set<String> {
    val file = File(context.filesDir, "dict_favorites.json")
    if (!file.exists()) return emptySet()
    return runCatching {
        val arr = JSONArray(file.readText())
        (0 until arr.length()).mapNotNull { arr.optString(it) }.toSet()
    }.getOrDefault(emptySet())
}

private fun saveDictFavs(context: Context, ids: Set<String>) {
    val arr = JSONArray().apply { ids.forEach { put(it) } }
    File(context.filesDir, "dict_favorites.json").writeText(arr.toString())
}

@Composable
fun DictionaryToolContent(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val isBn = stringResource(R.string.nav_home) == "হোম"
    val scope = rememberCoroutineScope()

    var modeName by rememberSaveable { mutableStateOf(DictMode.EN_BN.name) }
    val mode = remember(modeName) { runCatching { DictMode.valueOf(modeName) }.getOrDefault(DictMode.EN_BN) }
    var selectedCategory by rememberSaveable { mutableStateOf("all") }
    var visibleLimit by rememberSaveable { mutableIntStateOf(150) }
    var query by rememberSaveable { mutableStateOf("") }
    var showFavOnly by rememberSaveable { mutableStateOf(false) }
    var showModeMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var lastScrollResetKey by remember { mutableStateOf("$modeName:$selectedCategory") }
    LaunchedEffect(modeName, selectedCategory) {
        val nextKey = "$modeName:$selectedCategory"
        if (nextKey != lastScrollResetKey) {
            lastScrollResetKey = nextKey
            listState.scrollToItem(0)
        }
    }
    var favIds by remember { mutableStateOf(loadDictFavs(context)) }
    var dataset by remember { mutableStateOf<Triple<List<DictItem>, List<DictItem>, List<DictItem>>?>(null) }
    var onlineItem by remember { mutableStateOf<DictItem?>(null) }
    var onlineBusy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        dataset = withContext(Dispatchers.IO) { DictionaryRepository.loadAll(context) }
    }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { }
        tts = engine
        onDispose { engine?.shutdown() }
    }

    fun speakWord(item: DictItem) {
        val locale = when (item.mode) {
            DictMode.EN_BN -> Locale.US
            DictMode.AR_BN -> Locale("ar")
            DictMode.BN_BN -> Locale("bn", "BD")
        }
        tts?.language = locale
        tts?.speak(item.headword, TextToSpeech.QUEUE_FLUSH, null, item.id)
    }

    fun runOnlineLookup() {
        val q = query.trim()
        if (q.isBlank()) return
        onlineBusy = true
        onlineItem = null
        scope.launch {
            val found = DictionaryRepository.onlineLookup(q, mode)
            onlineBusy = false
            onlineItem = found
            if (found == null) {
                Toast.makeText(
                    context,
                    if (isBn) "অনলাইনে অর্থ পাওয়া যায়নি" else "No online result found",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val activeList = remember(dataset, mode) {
        val d = dataset ?: return@remember emptyList()
        when (mode) {
            DictMode.EN_BN -> d.first
            DictMode.AR_BN -> d.second
            DictMode.BN_BN -> d.third
        }
    }

    val favFilteredBase = remember(activeList, showFavOnly, favIds) {
        if (showFavOnly) activeList.filter { it.id in favIds } else activeList
    }

    val categoryCounts = remember(favFilteredBase) {
        val m = mutableMapOf<String, Int>()
        m["all"] = favFilteredBase.size
        favFilteredBase.forEach { item -> m[item.category] = (m[item.category] ?: 0) + 1 }
        m
    }

    val allFiltered = remember(activeList, selectedCategory, query, showFavOnly, favIds) {
        val q = query.trim().lowercase()
        var base = if (showFavOnly) activeList.filter { it.id in favIds } else activeList
        if (selectedCategory != "all") {
            base = base.filter { it.category == selectedCategory }
        }
        if (q.isEmpty()) base
        else {
            base.filter { item ->
                item.headword.lowercase().contains(q) ||
                    item.subhead.lowercase().contains(q) ||
                    item.meaning.lowercase().contains(q) ||
                    item.extra.lowercase().contains(q) ||
                    item.posOrType.lowercase().contains(q) ||
                    item.category.lowercase().contains(q)
            }.sortedWith(
                compareByDescending<DictItem> {
                    it.headword.lowercase() == q
                }.thenByDescending {
                    it.headword.lowercase().startsWith(q)
                }
            )
        }
    }

    val displayed = remember(allFiltered, visibleLimit) {
        allFiltered.take(visibleLimit)
    }

    val activeModeLabel = when (mode) {
        DictMode.EN_BN -> "EN → বাংলা (${dataset?.first?.size ?: 0})"
        DictMode.AR_BN -> "عربي → বাংলা (${dataset?.second?.size ?: 0})"
        DictMode.BN_BN -> if (isBn) "বাংলা → বাংলা (${dataset?.third?.size ?: 0})" else "BN → BN (${dataset?.third?.size ?: 0})"
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact header with active language subtitle & 3-dot language switcher menu
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (onBack != null) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_label),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tool_dictionary),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (showFavOnly) {
                            "${if (isBn) "সংরক্ষিত" else "Saved"} (${favIds.size}) · $activeModeLabel"
                        } else activeModeLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .clickable { showModeMenu = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        androidx.compose.material.icons.Icons.Rounded.MoreVert,
                        contentDescription = "Language menu",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = showModeMenu,
                    onDismissRequest = { showModeMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("EN → বাংলা (${dataset?.first?.size ?: 0})") },
                        trailingIcon = {
                            if (mode == DictMode.EN_BN && !showFavOnly) {
                                Icon(androidx.compose.material.icons.Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        },
                        onClick = {
                            modeName = DictMode.EN_BN.name
                            showFavOnly = false
                            selectedCategory = "all"
                            visibleLimit = 150
                            onlineItem = null
                            showModeMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("عربي → বাংলা (${dataset?.second?.size ?: 0})") },
                        trailingIcon = {
                            if (mode == DictMode.AR_BN && !showFavOnly) {
                                Icon(androidx.compose.material.icons.Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        },
                        onClick = {
                            modeName = DictMode.AR_BN.name
                            showFavOnly = false
                            selectedCategory = "all"
                            visibleLimit = 150
                            onlineItem = null
                            showModeMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isBn) "বাংলা → বাংলা (${dataset?.third?.size ?: 0})" else "BN → BN (${dataset?.third?.size ?: 0})") },
                        trailingIcon = {
                            if (mode == DictMode.BN_BN && !showFavOnly) {
                                Icon(androidx.compose.material.icons.Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        },
                        onClick = {
                            modeName = DictMode.BN_BN.name
                            showFavOnly = false
                            selectedCategory = "all"
                            visibleLimit = 150
                            onlineItem = null
                            showModeMenu = false
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(if (isBn) "সংরক্ষিত শব্দ (${favIds.size})" else "Saved words (${favIds.size})") },
                        trailingIcon = {
                            if (showFavOnly) {
                                Icon(androidx.compose.material.icons.Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        },
                        onClick = {
                            showFavOnly = !showFavOnly
                            visibleLimit = 150
                            showModeMenu = false
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(if (isBn) "আলাদা উইন্ডোতে খুলুন" else "Open in separate window") },
                        leadingIcon = { Icon(androidx.compose.material.icons.Icons.Rounded.OpenInNew, null) },
                        onClick = {
                            showModeMenu = false
                            MultiWindowToolActivity.open(context, MultiWindowToolActivity.TOOL_DICTIONARY)
                        }
                    )
                }
            }
        }

        // Category Filter Chips (Personal, Work, Military, Travel, Medical, Food, Time, Religion)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DICT_CATEGORIES.forEach { cat ->
                val count = categoryCounts[cat.id] ?: 0
                if (cat.id == "all" || count > 0) {
                    FilterChip(
                        selected = selectedCategory == cat.id,
                        onClick = { selectedCategory = cat.id; visibleLimit = 150 },
                        label = {
                            Text(
                                text = "${if (isBn) cat.bn else cat.en} ($count)",
                                fontSize = 11.sp
                            )
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                visibleLimit = 150
                onlineItem = null
            },
            placeholder = {
                Text(
                    when (mode) {
                        DictMode.EN_BN -> if (isBn) "ইংরেজি বা বাংলা শব্দ লিখুন..." else "Search English or Bengali word..."
                        DictMode.AR_BN -> if (isBn) "আরবি, উচ্চারণ বা বাংলা অর্থ লিখুন..." else "Search Arabic, transliteration or Bengali..."
                        DictMode.BN_BN -> if (isBn) "বাংলা শব্দ, সন্ধি, সমাস বা প্রতিশব্দ লিখুন..." else "Search Bangla word or grammar term..."
                    }
                )
            },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = ""; onlineItem = null }) {
                        Icon(Icons.Rounded.Clear, null)
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { runOnlineLookup() }),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (query.isNotBlank()) {
            OutlinedButton(
                enabled = !onlineBusy,
                onClick = { runOnlineLookup() },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (onlineBusy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Public, null, Modifier.size(16.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isBn) "অফলাইনে না পেলে অনলাইনে '${query.trim()}' খুঁজুন"
                    else "Lookup '${query.trim()}' online",
                    fontSize = 12.sp
                )
            }
        }

        if (dataset == null) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(if (isBn) "অভিধান লোড হচ্ছে..." else "Loading dictionary...")
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBn) {
                        "মোট ${allFiltered.size}টি শব্দ · দেখানো হচ্ছে ${displayed.size}টি"
                    } else {
                        "Showing ${displayed.size} of ${allFiltered.size} words"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (displayed.size < allFiltered.size) {
                    TextButton(
                        onClick = { visibleLimit = allFiltered.size },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isBn) "সব দেখুন (${allFiltered.size})" else "Show all",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (displayed.isEmpty() && onlineItem == null) {
                    item(key = "empty_state") {
                        Text(
                            text = if (showFavOnly) {
                                if (isBn) "এই ক্যাটাগরিতে কোনো সংরক্ষিত শব্দ নেই।" else "No saved words in this category."
                            } else {
                                if (isBn) "কোনো শব্দ পাওয়া যায়নি। অন্য শব্দ লিখে খুঁজুন।" else "No matching words found."
                            },
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                        )
                    }
                }
                onlineItem?.let { net ->
                    item(key = net.id) {
                        DictionaryCard(
                            item = net,
                            isBn = isBn,
                            isFav = false,
                            showFavToggle = false,
                            isOnline = true,
                            onSpeak = { speakWord(net) },
                            onCopy = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Dictionary", "${net.headword}: ${net.meaning}"))
                                Toast.makeText(context, if (isBn) "কপি হয়েছে" else "Copied", Toast.LENGTH_SHORT).show()
                            },
                            onToggleFav = {}
                        )
                    }
                }

                items(displayed, key = { it.id }) { item ->
                    val isFav = item.id in favIds
                    DictionaryCard(
                        item = item,
                        isBn = isBn,
                        isFav = isFav,
                        showFavToggle = true,
                        isOnline = false,
                        onSpeak = { speakWord(item) },
                        onCopy = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Dictionary", "${item.headword} — ${item.meaning}"))
                            Toast.makeText(context, if (isBn) "কপি হয়েছে" else "Copied", Toast.LENGTH_SHORT).show()
                        },
                        onToggleFav = {
                            val next = favIds.toMutableSet().apply {
                                if (isFav) remove(item.id) else add(item.id)
                            }
                            favIds = next
                            saveDictFavs(context, next)
                        }
                    )
                }

                if (displayed.size < allFiltered.size) {
                    item(key = "load_more") {
                        OutlinedButton(
                            onClick = { visibleLimit += 200 },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            val remaining = allFiltered.size - displayed.size
                            Text(
                                text = if (isBn) "আরও শব্দ দেখুন (বাকি $remaining টি)" else "Load more ($remaining left)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DictionaryCard(
    item: DictItem,
    isBn: Boolean,
    isFav: Boolean,
    showFavToggle: Boolean,
    isOnline: Boolean,
    onSpeak: () -> Unit,
    onCopy: () -> Unit,
    onToggleFav: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (isOnline) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.surface
            )
            .border(
                1.dp,
                if (isOnline) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(18.dp)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.headword,
                    fontSize = if (item.mode == DictMode.AR_BN) 21.sp else 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (item.subhead.isNotBlank() || item.posOrType.isNotBlank() || item.category.isNotBlank()) {
                    Text(
                        text = listOf(
                            item.subhead,
                            item.posOrType,
                            if (!isOnline && item.category != "general") dictCategoryLabel(item.category, isBn) else ""
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onSpeak, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.VolumeUp, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.ContentCopy, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                }
                if (showFavToggle) {
                    IconButton(onClick = onToggleFav, modifier = Modifier.size(32.dp)) {
                        Icon(
                            if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            null,
                            tint = if (isFav) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = item.meaning,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (item.extra.isNotBlank()) {
            Text(
                text = (if (item.mode == DictMode.BN_BN) (if (isBn) "প্রতিশব্দ/তথ্য: " else "Related: ") else "") + item.extra,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (item.example.isNotBlank()) {
            Text(
                text = "\"${item.example}\"",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
