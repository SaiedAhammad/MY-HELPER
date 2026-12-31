package com.myhelper.app.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.BuildConfig
import com.myhelper.app.R
import com.myhelper.app.core.data.WebAppEntity
import com.myhelper.app.feature.myapps.MyAppsSection
import com.myhelper.app.feature.tools.AnalyzeDocsToolContent
import com.myhelper.app.feature.tools.AppLockToolContent
import com.myhelper.app.feature.tools.DebtLedgerToolContent
import com.myhelper.app.feature.tools.DictionaryToolContent
import com.myhelper.app.feature.tools.DocumentScannerToolContent
import com.myhelper.app.feature.tools.ExpenseTrackerToolContent
import com.myhelper.app.feature.tools.ImageResizerToolContent
import com.myhelper.app.feature.tools.InternetSpeedTestToolContent
import com.myhelper.app.feature.tools.LiveTranslatorToolContent
import com.myhelper.app.feature.tools.LockerToolContent
import com.myhelper.app.feature.tools.MediaTrimmerToolContent
import com.myhelper.app.feature.tools.OcrScannerToolContent
import com.myhelper.app.feature.tools.PassportPhotoToolContent
import com.myhelper.app.feature.tools.PasswordManagerToolContent
import com.myhelper.app.feature.tools.PdfSplitExtractToolContent
import com.myhelper.app.feature.tools.PdfToolsContent
import com.myhelper.app.feature.tools.PictureTranslatorToolContent
import com.myhelper.app.feature.tools.PrayerQiblaToolContent
import com.myhelper.app.feature.tools.ProEnglishToolContent
import com.myhelper.app.feature.tools.QrBarcodeToolContent
import com.myhelper.app.feature.tools.ScreenTranslatorToolContent
import com.myhelper.app.feature.tools.TextTranslatorToolContent
import com.myhelper.app.feature.tools.VideoToAudioToolContent
import com.myhelper.app.feature.tools.VoiceRecorderToolContent
import com.myhelper.app.feature.tools.ZipToolContent
import com.myhelper.app.ui.components.AnimatedRobotBadge

private enum class HubId {
    Translator,
    PdfDocs,
    Media,
    Security,
    Finance,
    Utilities
}

private enum class ToolId {
    TextTranslator,
    LiveTranslator,
    PictureTranslator,
    ScreenTranslator,
    ProEnglish,
    Dictionary,
    PdfTools,
    PdfSplit,
    DocScanner,
    OcrScanner,
    AnalyzeDocs,
    ZipTools,
    ImageResizer,
    PassportPhoto,
    VoiceRecorder,
    VideoToAudio,
    MediaTrimmer,
    Locker,
    PasswordManager,
    AppLock,
    ExpenseTracker,
    DebtLedger,
    Calculator,
    QrBarcode,
    SpeedTest,
    PrayerQibla,
    MyApps
}

private data class ToolTabDef(
    val id: ToolId,
    val labelRes: Int,
    val icon: ImageVector
)

private data class HubDef(
    val id: HubId,
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector,
    val gradStart: Color,
    val gradEnd: Color,
    val tabs: List<ToolTabDef>
)

private val TOOL_HUBS = listOf(
    HubDef(
        id = HubId.Translator,
        titleRes = R.string.hub_translator_title,
        descRes = R.string.hub_translator_desc,
        icon = Icons.Rounded.Translate,
        gradStart = Color(0xFF22D3EE),
        gradEnd = Color(0xFF2563EB),
        tabs = listOf(
            ToolTabDef(ToolId.TextTranslator, R.string.tool_text_translator, Icons.Rounded.SwapHoriz),
            ToolTabDef(ToolId.LiveTranslator, R.string.tool_live_translator, Icons.Rounded.Translate),
            ToolTabDef(ToolId.PictureTranslator, R.string.tool_picture_translator, Icons.Rounded.Image),
            ToolTabDef(ToolId.ScreenTranslator, R.string.tool_screen_translator, Icons.Rounded.Crop),
            ToolTabDef(ToolId.ProEnglish, R.string.tool_pro_english, Icons.Rounded.AutoAwesome)
        )
    ),
    HubDef(
        id = HubId.PdfDocs,
        titleRes = R.string.hub_pdf_docs_title,
        descRes = R.string.hub_pdf_docs_desc,
        icon = Icons.Rounded.PictureAsPdf,
        gradStart = Color(0xFFFB7185),
        gradEnd = Color(0xFFDC2626),
        tabs = listOf(
            ToolTabDef(ToolId.PdfTools, R.string.tool_pdf_tools, Icons.Rounded.PictureAsPdf),
            ToolTabDef(ToolId.PdfSplit, R.string.tool_pdf_split, Icons.Rounded.Description),
            ToolTabDef(ToolId.DocScanner, R.string.tool_doc_scanner, Icons.Rounded.DocumentScanner),
            ToolTabDef(ToolId.OcrScanner, R.string.tool_ocr_scanner, Icons.Rounded.TextSnippet),
            ToolTabDef(ToolId.AnalyzeDocs, R.string.tool_analyze_docs, Icons.Rounded.Description),
            ToolTabDef(ToolId.ZipTools, R.string.tool_zip_tools, Icons.Rounded.FolderZip)
        )
    ),
    HubDef(
        id = HubId.Media,
        titleRes = R.string.hub_media_title,
        descRes = R.string.hub_media_desc,
        icon = Icons.Rounded.PhotoSizeSelectLarge,
        gradStart = Color(0xFFF472B6),
        gradEnd = Color(0xFF9333EA),
        tabs = listOf(
            ToolTabDef(ToolId.ImageResizer, R.string.tool_image_resizer, Icons.Rounded.PhotoSizeSelectLarge),
            ToolTabDef(ToolId.PassportPhoto, R.string.tool_passport_photo, Icons.Rounded.PhotoCamera),
            ToolTabDef(ToolId.VoiceRecorder, R.string.tool_voice_recorder, Icons.Rounded.Mic),
            ToolTabDef(ToolId.VideoToAudio, R.string.tool_video_to_audio, Icons.Rounded.AudioFile),
            ToolTabDef(ToolId.MediaTrimmer, R.string.tool_media_trimmer, Icons.Rounded.ContentCut)
        )
    ),
    HubDef(
        id = HubId.Security,
        titleRes = R.string.hub_security_title,
        descRes = R.string.hub_security_desc,
        icon = Icons.Rounded.Security,
        gradStart = Color(0xFFF59E0B),
        gradEnd = Color(0xFFB91C1C),
        tabs = listOf(
            ToolTabDef(ToolId.Locker, R.string.tool_locker, Icons.Rounded.Lock),
            ToolTabDef(ToolId.PasswordManager, R.string.tool_password_manager, Icons.Rounded.Key),
            ToolTabDef(ToolId.AppLock, R.string.tool_app_lock, Icons.Rounded.Security)
        )
    ),
    HubDef(
        id = HubId.Finance,
        titleRes = R.string.hub_finance_title,
        descRes = R.string.hub_finance_desc,
        icon = Icons.Rounded.AccountBalanceWallet,
        gradStart = Color(0xFFFFB347),
        gradEnd = Color(0xFFEA580C),
        tabs = listOf(
            ToolTabDef(ToolId.ExpenseTracker, R.string.tool_expense_tracker, Icons.Rounded.AccountBalanceWallet),
            ToolTabDef(ToolId.DebtLedger, R.string.tool_debt_ledger, Icons.Rounded.ReceiptLong)
        )
    ),
    HubDef(
        id = HubId.Utilities,
        titleRes = R.string.hub_utilities_title,
        descRes = R.string.hub_utilities_desc,
        icon = Icons.Rounded.QrCode2,
        gradStart = Color(0xFF5EEAD4),
        gradEnd = Color(0xFF0F766E),
        tabs = listOf(
            ToolTabDef(ToolId.QrBarcode, R.string.tool_qr_barcode, Icons.Rounded.QrCode2),
            ToolTabDef(ToolId.SpeedTest, R.string.tool_speed_test, Icons.Rounded.Speed),
            ToolTabDef(ToolId.PrayerQibla, R.string.tool_prayer_qibla, Icons.Rounded.Explore)
        )
    )
)

@Composable
fun HomeScreen(
    webApps: List<WebAppEntity>,
    activeDownloadsCount: Int,
    onAddOrUpdateApp: (WebAppEntity) -> Unit,
    onDeleteApp: (String) -> Unit,
    onLaunchWebApp: (WebAppEntity) -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenKeyboard: () -> Unit,
    onOpenDictionary: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val isBn = stringResource(R.string.nav_home) == "হোম"
    var showMyApps by rememberSaveable { mutableStateOf(false) }
    var activeHubName by rememberSaveable { mutableStateOf<String?>(null) }
    var activeToolName by rememberSaveable { mutableStateOf<String?>(null) }

    // Hoisted scroll states so pressing Back from any Hub, Tool, or My Apps preserves exact scroll position
    val homeScrollState = rememberScrollState()
    val myAppsScrollState = rememberScrollState()
    val hubTranslatorScroll = rememberScrollState()
    val hubPdfDocsScroll = rememberScrollState()
    val hubMediaScroll = rememberScrollState()
    val hubSecurityScroll = rememberScrollState()
    val hubFinanceScroll = rememberScrollState()
    val hubUtilitiesScroll = rememberScrollState()

    val activeHub = activeHubName?.let { name ->
        TOOL_HUBS.firstOrNull { it.id.name == name }
    }
    val activeHubScrollState = when (activeHub?.id) {
        HubId.Translator -> hubTranslatorScroll
        HubId.PdfDocs -> hubPdfDocsScroll
        HubId.Media -> hubMediaScroll
        HubId.Security -> hubSecurityScroll
        HubId.Finance -> hubFinanceScroll
        HubId.Utilities -> hubUtilitiesScroll
        null -> homeScrollState
    }

    // Intercept system Back: Tool -> Hub Grid -> Home
    BackHandler(enabled = showMyApps) {
        showMyApps = false
    }
    BackHandler(enabled = !showMyApps && activeHub != null && activeToolName != null) {
        activeToolName = null
    }
    BackHandler(enabled = !showMyApps && activeHub != null && activeToolName == null) {
        activeHubName = null
        activeToolName = null
    }

    if (showMyApps) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .clickable { showMyApps = false },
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
                            text = stringResource(R.string.nav_my_apps),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.tool_my_apps_desc),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenMenu),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Menu,
                        contentDescription = stringResource(R.string.menu_title),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(myAppsScrollState)
                    .padding(bottom = 148.dp)
            ) {
                MyAppsSection(
                    apps = webApps,
                    onAddOrUpdate = onAddOrUpdateApp,
                    onDelete = onDeleteApp,
                    onLaunch = onLaunchWebApp
                )
            }
        }
        return
    }

    if (activeHub != null) {
        val selectedToolDef = activeToolName?.let { t ->
            activeHub.tabs.firstOrNull { it.id.name == t }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .clickable {
                                if (selectedToolDef != null) {
                                    activeToolName = null
                                } else {
                                    activeHubName = null
                                }
                            },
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
                            text = if (selectedToolDef != null) stringResource(selectedToolDef.labelRes) else stringResource(activeHub.titleRes),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (selectedToolDef != null) stringResource(activeHub.titleRes) else stringResource(activeHub.descRes),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenMenu),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Menu,
                        contentDescription = stringResource(R.string.menu_title),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            if (selectedToolDef == null) {
                // Compact 2-column app-icon grid sub-page for this Hub
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(activeHubScrollState)
                        .padding(bottom = 148.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    activeHub.tabs.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { tab ->
                                val tileShape = RoundedCornerShape(13.dp)
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                                        .clickable {
                                            if (tab.id == ToolId.Calculator) {
                                                onOpenCalculator()
                                            } else {
                                                activeToolName = tab.id.name
                                            }
                                        }
                                        .padding(horizontal = 11.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .shadow(
                                                elevation = 6.dp,
                                                shape = tileShape,
                                                ambientColor = activeHub.gradEnd.copy(alpha = 0.45f),
                                                spotColor = activeHub.gradEnd.copy(alpha = 0.55f)
                                            )
                                            .clip(tileShape)
                                            .background(Brush.linearGradient(listOf(activeHub.gradStart, activeHub.gradEnd)))
                                            .border(
                                                1.dp,
                                                Brush.verticalGradient(
                                                    listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.1f))
                                                ),
                                                tileShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 15.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                when (selectedToolDef.id) {
                    ToolId.TextTranslator -> TextTranslatorToolContent()
                    ToolId.LiveTranslator -> LiveTranslatorToolContent()
                    ToolId.PictureTranslator -> PictureTranslatorToolContent()
                    ToolId.ScreenTranslator -> ScreenTranslatorToolContent()
                    ToolId.ProEnglish -> ProEnglishToolContent()
                    ToolId.Dictionary -> DictionaryToolContent()
                    ToolId.PdfTools -> PdfToolsContent()
                    ToolId.PdfSplit -> PdfSplitExtractToolContent()
                    ToolId.DocScanner -> DocumentScannerToolContent()
                    ToolId.OcrScanner -> OcrScannerToolContent()
                    ToolId.AnalyzeDocs -> AnalyzeDocsToolContent()
                    ToolId.ZipTools -> ZipToolContent()
                    ToolId.ImageResizer -> ImageResizerToolContent()
                    ToolId.PassportPhoto -> PassportPhotoToolContent()
                    ToolId.VoiceRecorder -> VoiceRecorderToolContent()
                    ToolId.VideoToAudio -> VideoToAudioToolContent()
                    ToolId.MediaTrimmer -> MediaTrimmerToolContent()
                    ToolId.Locker -> LockerToolContent()
                    ToolId.PasswordManager -> PasswordManagerToolContent()
                    ToolId.AppLock -> AppLockToolContent()
                    ToolId.ExpenseTracker -> ExpenseTrackerToolContent()
                    ToolId.DebtLedger -> DebtLedgerToolContent()
                    ToolId.Calculator -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Calculate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Button(onClick = onOpenCalculator) {
                                Text(if (isBn) "ক্যালকুলেটর খুলুন" else "Open Calculator")
                            }
                        }
                    }
                    ToolId.QrBarcode -> QrBarcodeToolContent()
                    ToolId.SpeedTest -> InternetSpeedTestToolContent()
                    ToolId.PrayerQibla -> PrayerQiblaToolContent()
                    ToolId.MyApps -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 148.dp)
                        ) {
                            MyAppsSection(
                                apps = webApps,
                                onAddOrUpdate = onAddOrUpdateApp,
                                onDelete = onDeleteApp,
                                onLaunch = onLaunchWebApp
                            )
                        }
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(homeScrollState)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 148.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                AnimatedRobotBadge(
                    contentDescription = stringResource(R.string.app_name),
                    isWorking = activeDownloadsCount > 0,
                    size = 44.dp
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenSettings)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.nav_settings),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.nav_settings),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenMenu),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Menu,
                        contentDescription = stringResource(R.string.menu_title),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Top Quick Access Cards: My Apps & Quick Calculator (50/50 split)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // My Apps Card
            val myAppsIconShape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                    .clickable {
                        activeHubName = null
                        activeToolName = null
                        showMyApps = true
                    }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = myAppsIconShape,
                            ambientColor = Color(0xFF0F766E).copy(alpha = 0.55f),
                            spotColor = Color(0xFF0F766E).copy(alpha = 0.65f)
                        )
                        .clip(myAppsIconShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF2DD4BF), Color(0xFF0F766E))))
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.12f)
                                )
                            ),
                            shape = myAppsIconShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.nav_my_apps),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (webApps.isNotEmpty()) {
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = webApps.size.toString(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Text(
                        text = if (isBn) "পছন্দের শর্টকাট" else "Shortcuts",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Quick Calculator Card
            val calcIconShape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                    .clickable {
                        onOpenCalculator()
                    }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = calcIconShape,
                            ambientColor = Color(0xFFEA580C).copy(alpha = 0.55f),
                            spotColor = Color(0xFFEA580C).copy(alpha = 0.65f)
                        )
                        .clip(calcIconShape)
                        .background(Brush.linearGradient(listOf(Color(0xFFFFB347), Color(0xFFEA580C))))
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.12f)
                                )
                            ),
                            shape = calcIconShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Calculate,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = stringResource(R.string.tool_calculator),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isBn) "দ্রুত হিসাব করুন" else "Quick Calc",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Second Quick Access Row: Keyboard (under My Apps) & Dictionary (under Calculator)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Keyboard Card
            val kbdIconShape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenKeyboard)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = kbdIconShape,
                            ambientColor = Color(0xFF4F46E5).copy(alpha = 0.55f),
                            spotColor = Color(0xFF4F46E5).copy(alpha = 0.65f)
                        )
                        .clip(kbdIconShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFF2563EB))))
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.12f)
                                )
                            ),
                            shape = kbdIconShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Keyboard,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = stringResource(R.string.tool_keyboard),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.tool_keyboard_desc),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Dictionary Card
            val dictIconShape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenDictionary)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = dictIconShape,
                            ambientColor = Color(0xFF0284C7).copy(alpha = 0.55f),
                            spotColor = Color(0xFF0284C7).copy(alpha = 0.65f)
                        )
                        .clip(dictIconShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF0284C7))))
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.12f)
                                )
                            ),
                            shape = dictIconShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MenuBook,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = stringResource(R.string.tool_dictionary),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isBn) "অফলাইন অভিধান" else "EN · AR · BN",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.all_tools_heading),
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            val totalToolsCount = remember { TOOL_HUBS.sumOf { it.tabs.size } }
            Text(
                text = if (isBn) "${TOOL_HUBS.size}টি ক্যাটাগরি · ${totalToolsCount}টি টুল" else "${TOOL_HUBS.size} Hubs · $totalToolsCount Tools",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TOOL_HUBS.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { hub ->
                        HubCard(
                            modifier = Modifier.weight(1f),
                            title = stringResource(hub.titleRes),
                            subtitle = stringResource(hub.descRes),
                            icon = hub.icon,
                            gradStart = hub.gradStart,
                            gradEnd = hub.gradEnd,
                            count = hub.tabs.size,
                            onClick = {
                                activeHubName = hub.id.name
                                activeToolName = null
                            }
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(36.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                .clickable(onClick = onCheckUpdates)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tool_check_updates),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.tool_check_updates_desc),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun HubCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradStart: Color,
    gradEnd: Color,
    count: Int,
    onClick: () -> Unit
) {
    val iconShape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = iconShape,
                        ambientColor = gradEnd.copy(alpha = 0.55f),
                        spotColor = gradEnd.copy(alpha = 0.65f)
                    )
                    .clip(iconShape)
                    .background(Brush.linearGradient(listOf(gradStart, gradEnd)))
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.55f),
                                Color.White.copy(alpha = 0.12f)
                            )
                        ),
                        shape = iconShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(24.dp)
                        .clip(RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.44f),
                                    Color.White.copy(alpha = 0.10f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = count.toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
