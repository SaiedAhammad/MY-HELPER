package com.myhelper.app.feature.home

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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.myhelper.app.feature.tools.ImageResizerToolContent
import com.myhelper.app.feature.tools.LiveTranslatorToolContent
import com.myhelper.app.feature.tools.LockerToolContent
import com.myhelper.app.feature.tools.PdfToolsContent
import com.myhelper.app.feature.tools.PictureTranslatorToolContent
import com.myhelper.app.feature.tools.ProEnglishToolContent
import com.myhelper.app.feature.tools.ScreenTranslatorToolContent
import com.myhelper.app.feature.tools.TextTranslatorToolContent
import com.myhelper.app.feature.tools.VoiceRecorderToolContent
import com.myhelper.app.feature.tools.ZipToolContent
import com.myhelper.app.ui.components.AnimatedRobotBadge

private enum class HomeToolSubView {
    MyApps,
    TextTranslator,
    LiveTranslator,
    PictureTranslator,
    ProEnglish,
    ScreenTranslator,
    Locker,
    VoiceRecorder,
    ZipTools,
    PdfTools,
    ImageResizer,
    AnalyzeDocs
}

@Composable
fun HomeScreen(
    webApps: List<WebAppEntity>,
    activeDownloadsCount: Int,
    onAddOrUpdateApp: (WebAppEntity) -> Unit,
    onDeleteApp: (String) -> Unit,
    onLaunchWebApp: (WebAppEntity) -> Unit,
    onOpenCalculator: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMenu: () -> Unit
) {
    var subViewName by rememberSaveable { mutableStateOf<String?>(null) }
    val subView = subViewName?.let { runCatching { HomeToolSubView.valueOf(it) }.getOrNull() }

    if (subView != null) {
        val titleRes = when (subView) {
            HomeToolSubView.MyApps -> R.string.nav_my_apps
            HomeToolSubView.TextTranslator -> R.string.tool_text_translator
            HomeToolSubView.LiveTranslator -> R.string.tool_live_translator
            HomeToolSubView.PictureTranslator -> R.string.tool_picture_translator
            HomeToolSubView.ProEnglish -> R.string.tool_pro_english
            HomeToolSubView.ScreenTranslator -> R.string.tool_screen_translator
            HomeToolSubView.Locker -> R.string.tool_locker
            HomeToolSubView.VoiceRecorder -> R.string.tool_voice_recorder
            HomeToolSubView.ZipTools -> R.string.tool_zip_tools
            HomeToolSubView.PdfTools -> R.string.tool_pdf_tools
            HomeToolSubView.ImageResizer -> R.string.tool_image_resizer
            HomeToolSubView.AnalyzeDocs -> R.string.tool_analyze_docs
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
                            .clickable { subViewName = null },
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
                    Text(
                        text = stringResource(titleRes),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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

            when (subView) {
                HomeToolSubView.MyApps -> {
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
                HomeToolSubView.TextTranslator -> TextTranslatorToolContent()
                HomeToolSubView.LiveTranslator -> LiveTranslatorToolContent()
                HomeToolSubView.PictureTranslator -> PictureTranslatorToolContent()
                HomeToolSubView.ProEnglish -> ProEnglishToolContent()
                HomeToolSubView.ScreenTranslator -> ScreenTranslatorToolContent()
                HomeToolSubView.Locker -> LockerToolContent()
                HomeToolSubView.VoiceRecorder -> VoiceRecorderToolContent()
                HomeToolSubView.ZipTools -> ZipToolContent()
                HomeToolSubView.PdfTools -> PdfToolsContent()
                HomeToolSubView.ImageResizer -> ImageResizerToolContent()
                HomeToolSubView.AnalyzeDocs -> AnalyzeDocsToolContent()
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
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

        Spacer(Modifier.height(26.dp))

        // Compact Tools Hub (NO bottom-bar items & NO Settings card!)
        Text(
            text = stringResource(R.string.all_tools_heading),
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.tool_calculator),
                    subtitle = stringResource(R.string.tool_calculator_desc),
                    icon = Icons.Rounded.Calculate,
                    gradStart = Color(0xFFFFB347),
                    gradEnd = Color(0xFFFF6B00),
                    badge = null,
                    onClick = onOpenCalculator
                )
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.tool_text_translator),
                    subtitle = stringResource(R.string.tool_text_translator_desc),
                    icon = Icons.Rounded.SwapHoriz,
                    gradStart = Color(0xFF22D3EE),
                    gradEnd = Color(0xFF2563EB),
                    badge = null,
                    onClick = { subViewName = HomeToolSubView.TextTranslator.name }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.tool_live_translator),
                    subtitle = stringResource(R.string.tool_live_translator_card_desc),
                    icon = Icons.Rounded.Translate,
                    gradStart = Color(0xFF2DD4BF),
                    gradEnd = Color(0xFF0E7490),
                    badge = null,
                    onClick = { subViewName = HomeToolSubView.LiveTranslator.name }
                )
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.tool_picture_translator),
                    subtitle = stringResource(R.string.tool_picture_translator_desc),
                    icon = Icons.Rounded.Image,
                    gradStart = Color(0xFF38BDF8),
                    gradEnd = Color(0xFF4F46E5),
                    badge = null,
                    onClick = { subViewName = HomeToolSubView.PictureTranslator.name }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.tool_screen_translator),
                    subtitle = stringResource(R.string.tool_screen_translator_desc),
                    icon = Icons.Rounded.Crop,
                    gradStart = Color(0xFFA78BFA),
                    gradEnd = Color(0xFF6D28D9),
                    badge = null,
                    onClick = { subViewName = HomeToolSubView.ScreenTranslator.name }
                )
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.tool_pdf_tools),
                    subtitle = stringResource(R.string.tool_pdf_tools_desc),
                    icon = Icons.Rounded.PictureAsPdf,
                    gradStart = Color(0xFFFB7185),
                    gradEnd = Color(0xFFDC2626),
                    badge = null,
                    onClick = { subViewName = HomeToolSubView.PdfTools.name }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.tool_image_resizer),
                    subtitle = stringResource(R.string.tool_image_resizer_desc),
                    icon = Icons.Rounded.PhotoSizeSelectLarge,
                    gradStart = Color(0xFFF472B6),
                    gradEnd = Color(0xFF9333EA),
                    badge = null,
                    onClick = { subViewName = HomeToolSubView.ImageResizer.name }
                )
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.tool_pro_english),
                    subtitle = stringResource(R.string.tool_pro_english_desc),
                    icon = Icons.Rounded.AutoAwesome,
                    gradStart = Color(0xFF34D399),
                    gradEnd = Color(0xFF059669),
                    badge = null,
                    onClick = { subViewName = HomeToolSubView.ProEnglish.name }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.tool_analyze_docs),
                    subtitle = stringResource(R.string.tool_analyze_docs_desc),
                    icon = Icons.Rounded.Description,
                    gradStart = Color(0xFF818CF8),
                    gradEnd = Color(0xFF4338CA),
                    badge = null,
                    onClick = { subViewName = HomeToolSubView.AnalyzeDocs.name }
                )
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.nav_my_apps),
                    subtitle = stringResource(R.string.tool_my_apps_desc),
                    icon = Icons.Rounded.Apps,
                    gradStart = Color(0xFF5EEAD4),
                    gradEnd = Color(0xFF0F766E),
                    badge = if (webApps.isNotEmpty()) webApps.size.toString() else null,
                    onClick = { subViewName = HomeToolSubView.MyApps.name }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.tool_locker),
                    subtitle = stringResource(R.string.tool_locker_desc),
                    icon = Icons.Rounded.Lock,
                    gradStart = Color(0xFFF59E0B),
                    gradEnd = Color(0xFFB91C1C),
                    badge = null,
                    onClick = { subViewName = HomeToolSubView.Locker.name }
                )
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.tool_voice_recorder),
                    subtitle = stringResource(R.string.tool_voice_recorder_desc),
                    icon = Icons.Rounded.Mic,
                    gradStart = Color(0xFFFB7185),
                    gradEnd = Color(0xFFE11D48),
                    badge = null,
                    onClick = { subViewName = HomeToolSubView.VoiceRecorder.name }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactToolCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.tool_zip_tools),
                    subtitle = stringResource(R.string.tool_zip_tools_desc),
                    icon = Icons.Rounded.FolderZip,
                    gradStart = Color(0xFFA78BFA),
                    gradEnd = Color(0xFF4F46E5),
                    badge = null,
                    onClick = { subViewName = HomeToolSubView.ZipTools.name }
                )
                Spacer(modifier = Modifier.weight(1f))
            }
        }

        // Subtle Check Updates strip placed lower down
        Spacer(Modifier.height(48.dp))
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
private fun CompactToolCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradStart: Color,
    gradEnd: Color,
    badge: String?,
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
            // Glossy multi-stop gradient squircle with top glass specular highlight & glow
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
            if (!badge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badge,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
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
