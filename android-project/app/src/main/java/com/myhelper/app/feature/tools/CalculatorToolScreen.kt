package com.myhelper.app.feature.tools

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.feature.window.MultiWindowToolActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private enum class CalcMode { STANDARD, SCIENTIFIC, HISTORY, CURRENCY, UNIT }

private val CalcBlack = Color(0xFF000000)
private val CalcKeyDark = Color(0xFF262626)
private val CalcKeyGray = Color(0xFF616161)
private val CalcOrange = Color(0xFFFF9500)
private val CalcPillBg = Color(0xFF1E1E1E)

private data class CalcHistoryItem(val expr: String, val result: String, val ts: Long)
private data class FxCurrency(val code: String, val name: String, val flagCode: String)
private data class UnitOption(val id: String, val label: String, val symbol: String, val factor: Double)

private val ALL_CURRENCIES = listOf(
    FxCurrency("BDT", "Bangladeshi Taka", "BD"),
    FxCurrency("USD", "US Dollar", "US"),
    FxCurrency("EUR", "Euro", "EU"),
    FxCurrency("GBP", "British Pound", "GB"),
    FxCurrency("AED", "United Arab Emirates Dirham", "AE"),
    FxCurrency("AFN", "Afghani", "AF"),
    FxCurrency("ALL", "Albanian Lek", "AL"),
    FxCurrency("AMD", "Armenian Dram", "AM"),
    FxCurrency("AOA", "Angolan Kwanza", "AO"),
    FxCurrency("ARS", "Argentine Peso", "AR"),
    FxCurrency("AUD", "Australian Dollar", "AU"),
    FxCurrency("AZN", "Azerbaijani Manat", "AZ"),
    FxCurrency("BHD", "Bahraini Dinar", "BH"),
    FxCurrency("BRL", "Brazilian Real", "BR"),
    FxCurrency("BSD", "Bahamian Dollar", "BS"),
    FxCurrency("BTN", "Bhutanese Ngultrum", "BT"),
    FxCurrency("BWP", "Botswana Pula", "BW"),
    FxCurrency("BYN", "Belarusian Ruble", "BY"),
    FxCurrency("BZD", "Belize Dollar", "BZ"),
    FxCurrency("CAD", "Canadian Dollar", "CA"),
    FxCurrency("CHF", "Swiss Franc", "CH"),
    FxCurrency("CLP", "Chilean Peso", "CL"),
    FxCurrency("CNY", "Chinese Yuan", "CN"),
    FxCurrency("COP", "Colombian Peso", "CO"),
    FxCurrency("CZK", "Czech Koruna", "CZ"),
    FxCurrency("DKK", "Danish Krone", "DK"),
    FxCurrency("EGP", "Egyptian Pound", "EG"),
    FxCurrency("HKD", "Hong Kong Dollar", "HK"),
    FxCurrency("HUF", "Hungarian Forint", "HU"),
    FxCurrency("IDR", "Indonesian Rupiah", "ID"),
    FxCurrency("INR", "Indian Rupee", "IN"),
    FxCurrency("JPY", "Japanese Yen", "JP"),
    FxCurrency("KRW", "South Korean Won", "KR"),
    FxCurrency("KWD", "Kuwaiti Dinar", "KW"),
    FxCurrency("LKR", "Sri Lankan Rupee", "LK"),
    FxCurrency("MXN", "Mexican Peso", "MX"),
    FxCurrency("MYR", "Malaysian Ringgit", "MY"),
    FxCurrency("NOK", "Norwegian Krone", "NO"),
    FxCurrency("NPR", "Nepalese Rupee", "NP"),
    FxCurrency("NZD", "New Zealand Dollar", "NZ"),
    FxCurrency("OMR", "Omani Rial", "OM"),
    FxCurrency("PHP", "Philippine Peso", "PH"),
    FxCurrency("PKR", "Pakistani Rupee", "PK"),
    FxCurrency("PLN", "Polish Zloty", "PL"),
    FxCurrency("QAR", "Qatari Riyal", "QA"),
    FxCurrency("RON", "Romanian Leu", "RO"),
    FxCurrency("RUB", "Russian Ruble", "RU"),
    FxCurrency("SAR", "Saudi Riyal", "SA"),
    FxCurrency("SEK", "Swedish Krona", "SE"),
    FxCurrency("SGD", "Singapore Dollar", "SG"),
    FxCurrency("THB", "Thai Baht", "TH"),
    FxCurrency("TRY", "Turkish Lira", "TR"),
    FxCurrency("UAH", "Ukrainian Hryvnia", "UA"),
    FxCurrency("VND", "Vietnamese Dong", "VN"),
    FxCurrency("ZAR", "South African Rand", "ZA")
)

private val COMMON_CODES = listOf("BDT", "USD", "EUR", "GBP", "SAR", "AED", "INR")

private val FALLBACK_FX = mapOf(
    "USD" to 1.0, "BDT" to 121.5, "EUR" to 0.92, "GBP" to 0.79,
    "SAR" to 3.75, "AED" to 3.67, "INR" to 84.5, "PKR" to 278.5,
    "CAD" to 1.39, "AUD" to 1.54, "SGD" to 1.34, "MYR" to 4.44,
    "JPY" to 152.0, "KRW" to 1390.0, "CNY" to 7.24, "QAR" to 3.64,
    "KWD" to 0.307, "OMR" to 0.385, "BHD" to 0.376, "CHF" to 0.88
)

private val UNIT_CATEGORIES = listOf("Length", "Area", "Volume", "Time", "Temperature", "Weight", "Speed", "Data")

private val UNIT_MAP = mapOf(
    "Length" to listOf(
        UnitOption("ft", "Foot", "ft", 0.3048),
        UnitOption("cm", "Centimeter", "cm", 0.01),
        UnitOption("in", "Inch", "in", 0.0254),
        UnitOption("m", "Meter", "m", 1.0),
        UnitOption("km", "Kilometer", "km", 1000.0),
        UnitOption("mm", "Millimeter", "mm", 0.001),
        UnitOption("yd", "Yard", "yd", 0.9144),
        UnitOption("mi", "Mile", "mi", 1609.344)
    ),
    "Area" to listOf(
        UnitOption("ac", "Acre", "ac", 4046.8564224),
        UnitOption("m2", "Square Meter", "m²", 1.0),
        UnitOption("are", "Are", "a", 100.0),
        UnitOption("sqft", "Square Foot", "ft²", 0.09290304),
        UnitOption("ha", "Hectare", "ha", 10000.0),
        UnitOption("km2", "Square Kilometer", "km²", 1000000.0),
        UnitOption("dec", "Decimal (Shotok)", "dec", 40.468564224),
        UnitOption("katha", "Katha", "katha", 66.8901888)
    ),
    "Volume" to listOf(
        UnitOption("l", "Liter", "L", 1.0),
        UnitOption("ml", "Milliliter", "mL", 0.001),
        UnitOption("m3", "Cubic Meter", "m³", 1000.0),
        UnitOption("gal", "US Gallon", "gal", 3.785411784),
        UnitOption("floz", "Fluid Ounce", "fl oz", 0.0295735296)
    ),
    "Time" to listOf(
        UnitOption("hr", "Hour", "h", 3600.0),
        UnitOption("min", "Minute", "min", 60.0),
        UnitOption("s", "Second", "s", 1.0),
        UnitOption("day", "Day", "d", 86400.0),
        UnitOption("wk", "Week", "wk", 604800.0)
    ),
    "Temperature" to listOf(
        UnitOption("c", "Celsius", "°C", 1.0),
        UnitOption("f", "Fahrenheit", "°F", 1.0),
        UnitOption("k", "Kelvin", "K", 1.0)
    ),
    "Weight" to listOf(
        UnitOption("kg", "Kilogram", "kg", 1.0),
        UnitOption("g", "Gram", "g", 0.001),
        UnitOption("lb", "Pound", "lb", 0.45359237),
        UnitOption("oz", "Ounce", "oz", 0.028349523125),
        UnitOption("t", "Metric Ton", "t", 1000.0)
    ),
    "Speed" to listOf(
        UnitOption("kmh", "km/h", "km/h", 1.0 / 3.6),
        UnitOption("ms", "m/s", "m/s", 1.0),
        UnitOption("mph", "mph", "mph", 0.44704),
        UnitOption("kn", "Knot", "kn", 0.514444)
    ),
    "Data" to listOf(
        UnitOption("gb", "Gigabyte", "GB", 1073741824.0),
        UnitOption("mb", "Megabyte", "MB", 1048576.0),
        UnitOption("kb", "Kilobyte", "KB", 1024.0),
        UnitOption("tb", "Terabyte", "TB", 1099511627776.0),
        UnitOption("b", "Byte", "B", 1.0)
    )
)

private fun isoToFlag(code: String): String {
    val clean = code.uppercase().filter { it in 'A'..'Z' }.take(2)
    if (clean.length != 2) return "🌐"
    val first = Character.codePointAt(clean, 0) - 'A'.code + 0x1F1E6
    val second = Character.codePointAt(clean, 1) - 'A'.code + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

private fun formatCalcNumber(value: Double): String {
    if (!value.isFinite()) return "Error"
    if (abs(value) == 0.0) return "0"
    val a = abs(value)
    if (a >= 1e12 || a < 1e-8) {
        return String.format(Locale.US, "%.6e", value).replace(Regex("\\.?0+e"), "e")
    }
    val rounded = String.format(Locale.US, "%.10g", value).toDoubleOrNull() ?: value
    val raw = if (rounded % 1.0 == 0.0) String.format(Locale.US, "%.0f", rounded) else rounded.toBigDecimal().stripTrailingZeros().toPlainString()
    val parts = raw.split(".")
    val intGrouped = parts[0].replace(Regex("\\B(?=(\\d{3})+(?!\\d))"), ",")
    return if (parts.size > 1) "$intGrouped.${parts[1]}" else intGrouped
}

private fun formatExprWithCommas(expr: String): String {
    return Regex("\\d+(?:\\.\\d+)?").replace(expr) { m ->
        val p = m.value.split(".")
        val g = p[0].replace(Regex("\\B(?=(\\d{3})+(?!\\d))"), ",")
        if (p.size > 1) "$g.${p[1]}" else g
    }
}

private fun evalExpression(raw: String, useDeg: Boolean): Double? {
    var s = raw
        .replace("×", "*")
        .replace("÷", "/")
        .replace("−", "-")
        .replace(",", "")
        .replace(" ", "")
    if (s.isEmpty()) return null
    val open = s.count { it == '(' }
    val close = s.count { it == ')' }
    if (open > close) s += ")".repeat(open - close)

    var pos = 0
    fun peek(): Char = if (pos < s.length) s[pos] else '\u0000'
    fun toRad(v: Double) = if (useDeg) v * PI / 180.0 else v
    fun fromRad(v: Double) = if (useDeg) v * 180.0 / PI else v

    fun fact(n: Double): Double {
        if (n < 0 || !n.isFinite() || n != kotlin.math.floor(n)) return Double.NaN
        if (n > 170) return Double.POSITIVE_INFINITY
        var r = 1.0
        for (i in 2..n.toInt()) r *= i
        return r
    }

    lateinit var parseExpr: () -> Double
    lateinit var parseUnary: () -> Double

    fun parsePrimary(): Double {
        if (peek() == '(') {
            pos++
            val v = parseExpr()
            if (peek() == ')') pos++
            return v
        }
        if (peek() == 'π') { pos++; return PI }
        if (peek() == 'e' && (pos + 1 >= s.length || !s[pos + 1].isLetter())) { pos++; return Math.E }
        if (peek() == '√') { pos++; return sqrt(parseUnary()) }
        val rest = s.substring(pos)
        val fnMatch = Regex("^(asin|acos|atan|sin|cos|tan|log|ln)\\(").find(rest)
        if (fnMatch != null) {
            val fn = fnMatch.groupValues[1]
            pos += fn.length + 1
            val arg = parseExpr()
            if (peek() == ')') pos++
            return when (fn) {
                "sin" -> sin(toRad(arg))
                "cos" -> cos(toRad(arg))
                "tan" -> tan(toRad(arg))
                "asin" -> fromRad(asin(arg))
                "acos" -> fromRad(acos(arg))
                "atan" -> fromRad(atan(arg))
                "log" -> log10(arg)
                else -> ln(arg)
            }
        }
        val numMatch = Regex("^(?:\\d+\\.?\\d*|\\.\\d+)").find(rest)
        if (numMatch != null) {
            pos += numMatch.value.length
            return numMatch.value.toDouble()
        }
        throw IllegalArgumentException("syntax")
    }

    fun parsePostfix(): Double {
        var v = parsePrimary()
        while (peek() == '!' || peek() == '%') {
            val op = s[pos++]
            v = if (op == '!') fact(v) else v / 100.0
        }
        return v
    }

    parseUnary = {
        when (peek()) {
            '-' -> { pos++; -parseUnary() }
            '+' -> { pos++; parseUnary() }
            else -> parsePostfix()
        }
    }

    fun parsePower(): Double {
        var base = parseUnary()
        if (peek() == '^') {
            pos++
            base = base.pow(parsePower())
        }
        return base
    }

    fun parseTerm(): Double {
        var v = parsePower()
        while (peek() == '*' || peek() == '/') {
            val op = s[pos++]
            val rhs = parsePower()
            v = if (op == '*') v * rhs else v / rhs
        }
        return v
    }

    parseExpr = {
        var v = parseTerm()
        while (peek() == '+' || peek() == '-') {
            val op = s[pos++]
            val rhs = parseTerm()
            v = if (op == '+') v + rhs else v - rhs
        }
        v
    }

    return runCatching {
        val result = parseExpr()
        if (pos < s.length || !result.isFinite()) null else result
    }.getOrNull()
}

private fun convertTemp(v: Double, from: String, to: String): Double {
    if (from == to) return v
    val c = when (from) {
        "c" -> v
        "f" -> (v - 32.0) * 5.0 / 9.0
        else -> v - 273.15
    }
    return when (to) {
        "c" -> c
        "f" -> c * 9.0 / 5.0 + 32.0
        else -> c + 273.15
    }
}

private fun loadCalcHistory(ctx: Context): List<CalcHistoryItem> {
    val prefs = ctx.getSharedPreferences("myhelper_calc_prefs", Context.MODE_PRIVATE)
    return runCatching {
        val arr = JSONArray(prefs.getString("history", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            CalcHistoryItem(o.optString("e"), o.optString("r"), o.optLong("t"))
        }
    }.getOrDefault(emptyList())
}

private fun saveCalcHistory(ctx: Context, list: List<CalcHistoryItem>) {
    val arr = JSONArray()
    list.take(60).forEach {
        arr.put(JSONObject().put("e", it.expr).put("r", it.result).put("t", it.ts))
    }
    ctx.getSharedPreferences("myhelper_calc_prefs", Context.MODE_PRIVATE)
        .edit().putString("history", arr.toString()).apply()
}

private val fxHttpClient = OkHttpClient.Builder()
    .connectTimeout(8, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .build()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorFullScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("myhelper_calc_prefs", Context.MODE_PRIVATE) }

    var mode by remember { mutableStateOf(CalcMode.STANDARD) }
    var expr by remember { mutableStateOf("") }
    var justEvaluated by remember { mutableStateOf(false) }
    var useDeg by remember { mutableStateOf(false) }
    var invMode by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(loadCalcHistory(context)) }

    // Currency state
    var fxRates by remember {
        mutableStateOf(
            runCatching {
                val raw = prefs.getString("fx_rates", "").orEmpty()
                if (raw.isBlank()) FALLBACK_FX
                else {
                    val o = JSONObject(raw)
                    val m = FALLBACK_FX.toMutableMap()
                    o.keys().forEach { k -> m[k] = o.optDouble(k, m[k] ?: 1.0) }
                    m
                }
            }.getOrDefault(FALLBACK_FX)
        )
    }
    var fxUpdatedAt by remember { mutableStateOf(prefs.getString("fx_updated", "").orEmpty()) }
    var fxLoading by remember { mutableStateOf(false) }
    var fxCodes by remember { mutableStateOf(listOf("BDT", "USD", "EUR")) }
    var activeFxIdx by remember { mutableIntStateOf(0) }
    var fxInput by remember { mutableStateOf("100") }
    var fxPickerIdx by remember { mutableStateOf<Int?>(null) }
    var fxSearch by remember { mutableStateOf("") }

    // Unit state
    var unitCat by remember { mutableStateOf("Length") }
    var unitIds by remember { mutableStateOf(listOf("ft", "cm", "in")) }
    var activeUnitIdx by remember { mutableIntStateOf(0) }
    var unitInput by remember { mutableStateOf("1") }
    var unitPickerIdx by remember { mutableStateOf<Int?>(null) }

    fun refreshFx() {
        fxLoading = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val req = Request.Builder().url("https://open.er-api.com/v6/latest/USD").build()
                    fxHttpClient.newCall(req).execute().use { r ->
                        if (!r.isSuccessful) error("HTTP ${r.code}")
                        val json = JSONObject(r.body?.string().orEmpty())
                        json.getJSONObject("rates")
                    }
                }
            }
            fxLoading = false
            res.onSuccess { ratesObj ->
                val map = FALLBACK_FX.toMutableMap()
                ratesObj.keys().forEach { k -> map[k] = ratesObj.optDouble(k, map[k] ?: 1.0) }
                val stamp = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date())
                fxRates = map
                fxUpdatedAt = stamp
                prefs.edit()
                    .putString("fx_rates", ratesObj.toString())
                    .putString("fx_updated", stamp)
                    .apply()
            }.onFailure {
                Toast.makeText(context, "Using cached exchange rates", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(mode) {
        if (mode == CalcMode.CURRENCY && fxUpdatedAt.isBlank()) refreshFx()
    }

    fun append(token: String) {
        val isNum = token.length == 1 && (token[0].isDigit() || token[0] == '.')
        if (justEvaluated && isNum) {
            expr = if (token == ".") "0." else token
            justEvaluated = false
            return
        }
        justEvaluated = false
        if (token in listOf("+", "−", "×", "÷", "^")) {
            if (expr.isEmpty()) {
                if (token == "−") expr = "−"
                return
            }
            if (expr.last().toString() in listOf("+", "−", "×", "÷", "^")) {
                expr = expr.dropLast(1) + token
                return
            }
        }
        expr += token
    }

    fun backspace() {
        justEvaluated = false
        val fnEnds = listOf("asin(", "acos(", "atan(", "sin(", "cos(", "tan(", "log(", "ln(")
        val matched = fnEnds.firstOrNull { expr.endsWith(it) }
        expr = if (matched != null) expr.dropLast(matched.length) else expr.dropLast(1)
    }

    fun evaluate() {
        if (expr.isEmpty()) return
        val v = evalExpression(expr, useDeg)
        if (v == null) {
            Toast.makeText(context, "Invalid expression", Toast.LENGTH_SHORT).show()
            return
        }
        val formatted = formatCalcNumber(v)
        val next = listOf(CalcHistoryItem(formatExprWithCommas(expr), formatted, System.currentTimeMillis())) + history
        history = next.take(60)
        saveCalcHistory(context, history)
        expr = formatted.replace(",", "")
        justEvaluated = true
        if (mode == CalcMode.HISTORY) mode = CalcMode.STANDARD
    }

    val livePreview = remember(expr, useDeg) {
        if (expr.isBlank()) "" else evalExpression(expr, useDeg)?.let(::formatCalcNumber).orEmpty()
    }

    fun handlePad(k: String, isFx: Boolean) {
        val cur = if (isFx) fxInput else unitInput
        val next = when (k) {
            "AC" -> "0"
            "DEL" -> if (cur.length <= 1) "0" else cur.dropLast(1)
            "." -> if (cur.contains(".")) cur else "$cur."
            else -> if (cur == "0") (if (k == "00") "0" else k) else if (cur.length >= 16) cur else cur + k
        }
        if (isFx) fxInput = next else unitInput = next
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CalcBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        when (mode) {
            CalcMode.CURRENCY -> {
                Column(modifier = Modifier.fillMaxSize()) {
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
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(CalcPillBg)
                                    .clickable { mode = CalcMode.STANDARD },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Color.White)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "Online Currency Converter",
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(CalcPillBg)
                                .clickable { refreshFx() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = if (fxLoading) CalcOrange else Color.White
                            )
                        }
                    }

                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        fxCodes.forEachIndexed { idx, code ->
                            val active = idx == activeFxIdx
                            val valueStr = if (active) {
                                formatExprWithCommas(fxInput)
                            } else {
                                val amt = fxInput.toDoubleOrNull() ?: 0.0
                                val fromR = fxRates[fxCodes[activeFxIdx]] ?: 1.0
                                val toR = fxRates[code] ?: 1.0
                                val conv = if (fromR == 0.0) 0.0 else (amt / fromR) * toR
                                if (conv == 0.0) "0"
                                else String.format(Locale.US, if (abs(conv) < 1) "%.4f" else "%.4f", conv)
                                    .trimEnd('0').trimEnd('.')
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeFxIdx = idx }
                                    .padding(vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable {
                                        fxSearch = ""
                                        fxPickerIdx = idx
                                    }
                                ) {
                                    Text(isoToFlag(ALL_CURRENCIES.find { it.code == code }?.flagCode ?: code), fontSize = 28.sp)
                                    Spacer(Modifier.width(12.dp))
                                    Text(code, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    if (code == "BDT") {
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Color.White.copy(0.6f), modifier = Modifier.size(16.dp))
                                    }
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = Color.White.copy(0.5f), modifier = Modifier.size(18.dp))
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = valueStr,
                                        color = if (active) Color.White else Color.White.copy(0.55f),
                                        fontSize = 28.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        maxLines = 1
                                    )
                                    if (active) {
                                        Spacer(Modifier.width(2.dp))
                                        Box(Modifier.width(2.dp).height(30.dp).background(CalcOrange))
                                    }
                                }
                            }
                            HorizontalDivider(color = Color.White.copy(0.1f))
                        }
                    }

                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (fxUpdatedAt.isNotBlank()) "Live Rates · Updated on $fxUpdatedAt"
                        else if (fxLoading) "Updating exchange rates…"
                        else "Using cached exchange rates",
                        color = Color.White.copy(0.45f),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                    )
                    ConverterKeypad(onKey = { handlePad(it, isFx = true) })
                }

                fxPickerIdx?.let { targetIdx ->
                    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ModalBottomSheet(
                        onDismissRequest = { fxPickerIdx = null },
                        sheetState = sheetState,
                        containerColor = Color(0xFF1C1C1C)
                    ) {
                        val filtered = remember(fxSearch) {
                            val q = fxSearch.trim().lowercase()
                            if (q.isEmpty()) ALL_CURRENCIES
                            else ALL_CURRENCIES.filter {
                                it.code.lowercase().contains(q) || it.name.lowercase().contains(q)
                            }
                        }
                        val grouped = remember(filtered) {
                            filtered.sortedBy { it.code }.groupBy { it.code.first() }.toList()
                        }
                        val listState = rememberLazyListState()

                        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 580.dp).padding(bottom = 14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Change Currency", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = Color.White.copy(0.7f),
                                    modifier = Modifier.clickable { fxPickerIdx = null }
                                )
                            }
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.weight(1f).padding(horizontal = 18.dp)
                                ) {
                                    if (fxSearch.isBlank()) {
                                        item {
                                            Text("Commonly Used", color = Color.White.copy(0.5f), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                                        }
                                        items(COMMON_CODES) { code ->
                                            val cur = ALL_CURRENCIES.find { it.code == code } ?: return@items
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        fxCodes = fxCodes.toMutableList().apply { set(targetIdx, code) }
                                                        fxPickerIdx = null
                                                    }
                                                    .padding(vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(isoToFlag(cur.flagCode), fontSize = 24.sp)
                                                Spacer(Modifier.width(12.dp))
                                                Text(cur.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                                Spacer(Modifier.width(8.dp))
                                                Text(cur.code, color = Color.White.copy(0.45f), fontSize = 13.sp)
                                            }
                                        }
                                    }
                                    grouped.forEach { (letter, list) ->
                                        item {
                                            Text(letter.toString(), color = Color.White.copy(0.5f), fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                                        }
                                        items(list) { cur ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        fxCodes = fxCodes.toMutableList().apply { set(targetIdx, cur.code) }
                                                        fxPickerIdx = null
                                                    }
                                                    .padding(vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(isoToFlag(cur.flagCode), fontSize = 24.sp)
                                                Spacer(Modifier.width(12.dp))
                                                Text(cur.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                                Spacer(Modifier.width(8.dp))
                                                Text(cur.code, color = Color.White.copy(0.45f), fontSize = 13.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = fxSearch,
                                onValueChange = { fxSearch = it },
                                placeholder = { Text("Search currency or country/region", color = Color.White.copy(0.45f), fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(0.5f)) },
                                singleLine = true,
                                shape = CircleShape,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = Color(0xFF2C2C2C),
                                    unfocusedContainerColor = Color(0xFF2C2C2C),
                                    focusedBorderColor = CalcOrange,
                                    unfocusedBorderColor = Color.Transparent
                                ),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            CalcMode.UNIT -> {
                val defs = UNIT_MAP[unitCat].orEmpty()
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(CalcPillBg)
                                .clickable { mode = CalcMode.STANDARD },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("Unit Converter", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        UNIT_CATEGORIES.forEach { cat ->
                            val selected = cat == unitCat
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable {
                                    unitCat = cat
                                    val d = UNIT_MAP[cat].orEmpty()
                                    unitIds = listOf(d[0].id, d[1].id, d.getOrNull(2)?.id ?: d[0].id)
                                    activeUnitIdx = 0
                                    unitInput = "1"
                                }
                            ) {
                                Text(
                                    text = cat,
                                    color = if (selected) Color.White else CalcOrange,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .width(if (selected) 44.dp else 0.dp)
                                        .height(2.5.dp)
                                        .background(if (selected) CalcOrange else Color.Transparent)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        unitIds.forEachIndexed { idx, uid ->
                            val def = defs.find { it.id == uid } ?: defs.first()
                            val active = idx == activeUnitIdx
                            val displayVal = if (active) {
                                formatExprWithCommas(unitInput)
                            } else {
                                val v = unitInput.toDoubleOrNull() ?: 0.0
                                val fromDef = defs.find { it.id == unitIds[activeUnitIdx] } ?: defs.first()
                                val out = if (unitCat == "Temperature") convertTemp(v, fromDef.id, def.id)
                                else (v * fromDef.factor) / def.factor
                                formatCalcNumber(out)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeUnitIdx = idx }
                                    .padding(vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { unitPickerIdx = idx }
                                ) {
                                    Text(def.label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(6.dp))
                                    Text(def.symbol, color = Color.White.copy(0.8f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = Color.White.copy(0.45f), modifier = Modifier.size(16.dp))
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = displayVal,
                                        color = if (active) Color.White else Color.White.copy(0.5f),
                                        fontSize = 24.sp,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (active) {
                                        Spacer(Modifier.width(2.dp))
                                        Box(Modifier.width(2.dp).height(26.dp).background(CalcOrange))
                                    }
                                }
                            }
                            HorizontalDivider(color = Color.White.copy(0.1f))
                        }
                    }

                    Spacer(Modifier.weight(1f))
                    ConverterKeypad(onKey = { handlePad(it, isFx = false) })
                }

                unitPickerIdx?.let { targetIdx ->
                    ModalBottomSheet(
                        onDismissRequest = { unitPickerIdx = null },
                        containerColor = Color(0xFF1C1C1C)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                            Text("Select $unitCat Unit", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            defs.forEach { d ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            unitIds = unitIds.toMutableList().apply { set(targetIdx, d.id) }
                                            unitPickerIdx = null
                                        }
                                        .padding(vertical = 13.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(d.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                    Text(d.symbol, color = CalcOrange, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                                HorizontalDivider(color = Color.White.copy(0.08f))
                            }
                            Spacer(Modifier.height(18.dp))
                        }
                    }
                }
            }

            else -> {
                val isSci = mode == CalcMode.SCIENTIFIC
                val isHist = mode == CalcMode.HISTORY

                Column(modifier = Modifier.fillMaxSize()) {
                    // Top bar with History & Menu pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(CalcPillBg)
                                .clickable(onClick = onClose),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }

                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(CalcPillBg)
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable { mode = if (isHist) CalcMode.STANDARD else CalcMode.HISTORY },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.History,
                                        contentDescription = "History",
                                        tint = if (isHist) CalcOrange else Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            MultiWindowToolActivity.open(context, MultiWindowToolActivity.TOOL_CALCULATOR)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.OpenInNew,
                                        contentDescription = "Open in new window",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable { showMenu = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.MoreVert,
                                        contentDescription = "Menu",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                                containerColor = Color(0xFF242424)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Online Currency Converter", color = Color.White) },
                                    onClick = { showMenu = false; mode = CalcMode.CURRENCY }
                                )
                                DropdownMenuItem(
                                    text = { Text("Unit Converter", color = Color.White) },
                                    onClick = { showMenu = false; mode = CalcMode.UNIT }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isSci) "Standard Mode" else "Scientific Mode", color = Color.White) },
                                    onClick = { showMenu = false; mode = if (isSci) CalcMode.STANDARD else CalcMode.SCIENTIFIC }
                                )
                            }
                        }
                    }

                    // Display Area
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.End
                    ) {
                        if (isSci) {
                            Text(
                                text = if (useDeg) "DEG" else "RAD",
                                color = Color.White.copy(0.5f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = if (expr.isNotEmpty()) formatExprWithCommas(expr) else "",
                                color = Color.White,
                                fontSize = 48.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1
                            )
                            Box(
                                modifier = Modifier
                                    .padding(start = 2.dp)
                                    .width(2.5.dp)
                                    .height(44.dp)
                                    .background(CalcOrange)
                            )
                        }
                        if (livePreview.isNotBlank() && expr != livePreview.replace(",", "")) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = livePreview,
                                color = Color.White.copy(0.5f),
                                fontSize = 24.sp,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }

                    if (isHist) {
                        // Exact history layout: list on left + operator stack on right + back/trash below
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1.45f)
                                .padding(horizontal = 14.dp)
                                .padding(bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                if (history.isEmpty()) {
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Text("No history yet", color = Color.White.copy(0.4f), fontSize = 14.sp)
                                    }
                                } else {
                                    LazyColumn(modifier = Modifier.weight(1f)) {
                                        items(history) { item ->
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        expr = item.result.replace(",", "")
                                                        mode = CalcMode.STANDARD
                                                    }
                                                    .padding(vertical = 12.dp, horizontal = 4.dp)
                                            ) {
                                                Text(item.expr, color = Color.White.copy(0.65f), fontSize = 15.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                                                Text(item.result, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, style = TextStyle(fontFeatureSettings = "tnum"))
                                            }
                                            HorizontalDivider(color = Color.White.copy(0.1f))
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, start = 8.dp, end = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(
                                        modifier = Modifier.size(48.dp).clip(CircleShape).background(CalcKeyDark)
                                            .clickable { mode = CalcMode.STANDARD },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Color.White)
                                    }
                                    Box(
                                        modifier = Modifier.size(48.dp).clip(CircleShape).background(CalcKeyDark)
                                            .clickable {
                                                history = emptyList()
                                                saveCalcHistory(context, emptyList())
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color.White)
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.width(74.dp).fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxWidth().clip(CircleShape).background(CalcKeyGray)
                                        .clickable { backspace() },
                                    contentAlignment = Alignment.Center
                                ) { Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = null, tint = Color.White) }
                                listOf("÷", "×", "−", "+").forEach { op ->
                                    Box(
                                        modifier = Modifier.weight(1f).fillMaxWidth().clip(CircleShape).background(CalcKeyGray)
                                            .clickable { append(op); mode = CalcMode.STANDARD },
                                        contentAlignment = Alignment.Center
                                    ) { Text(op, color = Color.White, fontSize = 28.sp) }
                                }
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxWidth().clip(CircleShape).background(CalcOrange)
                                        .clickable { evaluate() },
                                    contentAlignment = Alignment.Center
                                ) { Text("=", color = Color.White, fontSize = 30.sp) }
                            }
                        }
                    } else {
                        // Standard or Scientific keypad
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .padding(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isSci) {
                                SciRow(
                                    listOf(
                                        Triple("INV", if (invMode) CalcOrange.copy(0.28f) else CalcKeyDark) { invMode = !invMode },
                                        Triple(if (useDeg) "RAD" else "DEG", CalcKeyDark) { useDeg = !useDeg },
                                        Triple("x!", CalcKeyDark) { append("!") },
                                        Triple("(", CalcKeyDark) { append("(") },
                                        Triple(")", CalcKeyDark) { append(")") }
                                    ),
                                    invActive = invMode
                                )
                                SciRow(
                                    listOf(
                                        Triple(if (invMode) "sin⁻¹" else "sin", CalcKeyDark) { append(if (invMode) "asin(" else "sin(") },
                                        Triple(if (invMode) "cos⁻¹" else "cos", CalcKeyDark) { append(if (invMode) "acos(" else "cos(") },
                                        Triple(if (invMode) "tan⁻¹" else "tan", CalcKeyDark) { append(if (invMode) "atan(" else "tan(") },
                                        Triple(if (invMode) "10ˣ" else "log", CalcKeyDark) { append(if (invMode) "10^" else "log(") },
                                        Triple(if (invMode) "eˣ" else "ln", CalcKeyDark) { append(if (invMode) "e^" else "ln(") }
                                    )
                                )
                                SciRow(
                                    listOf(
                                        Triple(if (invMode) "x³" else "x²", CalcKeyDark) { append(if (invMode) "^3" else "^2") },
                                        Triple("xʸ", CalcKeyDark) { append("^") },
                                        Triple("π", CalcKeyDark) { append("π") },
                                        Triple("e", CalcKeyDark) { append("e") },
                                        Triple("√", CalcKeyDark) { append("√(") }
                                    )
                                )
                            }

                            val btnH = if (isSci) 54.dp else 74.dp
                            val rows = listOf(
                                listOf("AC", "%", "DEL", "÷"),
                                listOf("7", "8", "9", "×"),
                                listOf("4", "5", "6", "−"),
                                listOf("1", "2", "3", "+"),
                                listOf("SCI", "0", ".", "=")
                            )
                            rows.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    row.forEach { label ->
                                        val bg = when (label) {
                                            "=" -> CalcOrange
                                            "AC", "%", "DEL", "÷", "×", "−", "+" -> CalcKeyGray
                                            else -> CalcKeyDark
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(btnH)
                                                .clip(CircleShape)
                                                .background(bg)
                                                .clickable {
                                                    when (label) {
                                                        "AC" -> { expr = ""; justEvaluated = false }
                                                        "DEL" -> backspace()
                                                        "=" -> evaluate()
                                                        "SCI" -> mode = if (isSci) CalcMode.STANDARD else CalcMode.SCIENTIFIC
                                                        else -> append(label)
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            when (label) {
                                                "DEL" -> Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Delete", tint = Color.White, modifier = Modifier.size(if (isSci) 20.dp else 26.dp))
                                                "SCI" -> Box(
                                                    modifier = Modifier
                                                        .border(2.dp, Color.White.copy(0.85f), RoundedCornerShape(7.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = if (isSci) "+ −\n× ÷" else "√ π\ne =",
                                                        color = Color.White,
                                                        fontSize = 10.sp,
                                                        lineHeight = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                                else -> Text(
                                                    text = label,
                                                    color = Color.White,
                                                    fontSize = if (isSci) 22.sp else 29.sp,
                                                    fontWeight = FontWeight.Normal,
                                                    style = TextStyle(fontFeatureSettings = "tnum")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SciRow(
    items: List<Triple<String, Color, () -> Unit>>,
    invActive: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEachIndexed { idx, (label, bg, onClick) ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (idx == 0 && invActive) CalcOrange else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun ConverterKeypad(onKey: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .padding(bottom = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.weight(3f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                listOf("7", "8", "9"),
                listOf("4", "5", "6"),
                listOf("1", "2", "3"),
                listOf("00", "0", ".")
            ).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { digit ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(CircleShape)
                                .background(CalcKeyDark)
                                .clickable { onKey(digit) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = digit,
                                color = Color.White,
                                fontSize = 27.sp,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(146.dp)
                    .clip(RoundedCornerShape(50))
                    .background(CalcKeyGray)
                    .clickable { onKey("AC") },
                contentAlignment = Alignment.Center
            ) {
                Text("AC", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(146.dp)
                    .clip(RoundedCornerShape(50))
                    .background(CalcKeyGray)
                    .clickable { onKey("DEL") },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
    }
}
