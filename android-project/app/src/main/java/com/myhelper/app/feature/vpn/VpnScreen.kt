package com.myhelper.app.feature.vpn

import android.app.Activity
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Icon as AndroidDrawableIcon
import android.net.VpnService
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhelper.app.R
import com.myhelper.app.core.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VpnScreen(
    onOpenMenu: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vpnPrefs = remember { VpnPreferences(context) }
    val runtime by MyHelperVpnService.state.collectAsState()

    var liveServers by remember { mutableStateOf(VpnGateRepository.loadCachedServers(context)) }
    var importedServers by remember { mutableStateOf(VpnGateRepository.loadImportedProfiles(context)) }
    var selectedServerId by remember { mutableStateOf(vpnPrefs.selectedServerId) }
    var favoriteIds by remember { mutableStateOf(vpnPrefs.favoriteServerIds) }
    var autoFailover by remember { mutableStateOf(vpnPrefs.autoFailover) }
    var loadingServers by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }

    var showLocationsSheet by remember { mutableStateOf(false) }
    var locationSearch by remember { mutableStateOf("") }
    var locationTab by remember { mutableStateOf(0) } // 0=All, 1=Americas, 2=Europe, 3=Asia, 4=Favorites
    var showMoreTools by remember { mutableStateOf(false) }

    var dnsPreset by remember { mutableStateOf(vpnPrefs.dnsPreset) }
    var customDnsText by remember { mutableStateOf(vpnPrefs.customDns) }
    var splitMode by remember { mutableStateOf(vpnPrefs.splitMode) }
    var excludedPkgs by remember { mutableStateOf(vpnPrefs.excludedPackages) }
    var showAppPicker by remember { mutableStateOf(false) }

    var testingSpeed by remember { mutableStateOf(false) }
    var speedResult by remember { mutableStateOf<SpeedTestResult?>(null) }
    var totalUsedBytes by remember { mutableStateOf(vpnPrefs.totalBytesUsed) }
    var history by remember { mutableStateOf(vpnPrefs.getSessionHistory()) }
    var pendingQueue by remember { mutableStateOf<List<VpnServer>>(emptyList()) }
    var pendingCredsFileName by remember { mutableStateOf<String?>(null) }
    var pendingCredsOvpn by remember { mutableStateOf<String?>(null) }
    var credsUsername by remember { mutableStateOf("") }
    var credsPassword by remember { mutableStateOf("") }

    val rxSamples = remember { mutableStateListOf<Float>() }
    val txSamples = remember { mutableStateListOf<Float>() }
    var peakBps by remember { mutableStateOf(0L) }

    val allServers = remember(importedServers, liveServers) { importedServers + liveServers }
    val selectedServer = remember(allServers, selectedServerId) {
        allServers.firstOrNull { it.id == selectedServerId } ?: allServers.firstOrNull()
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            if (pendingQueue.isNotEmpty()) {
                MyHelperVpnService.connectQueue(context, pendingQueue)
            }
        } else {
            Toast.makeText(context, R.string.vpn_permission_denied, Toast.LENGTH_SHORT).show()
        }
        pendingQueue = emptyList()
    }

    val ovpnPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readRes = withContext(Dispatchers.IO) {
                    runCatching {
                        val content = context.contentResolver.openInputStream(uri)?.use {
                            it.readBytes().toString(Charsets.UTF_8)
                        } ?: error("Cannot read file")
                        val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "profile.ovpn"
                        fileName to content
                    }
                }
                readRes.onSuccess { (fileName, content) ->
                    if (VpnGateRepository.requiresCredentials(content)) {
                        pendingCredsFileName = fileName
                        pendingCredsOvpn = content
                        credsUsername = ""
                        credsPassword = ""
                    } else {
                        val addRes = withContext(Dispatchers.IO) {
                            VpnGateRepository.addImportedProfile(context, fileName, content)
                        }
                        addRes.onSuccess { added ->
                            importedServers = VpnGateRepository.loadImportedProfiles(context)
                            selectedServerId = added.id
                            vpnPrefs.selectedServerId = added.id
                            Toast.makeText(context, R.string.vpn_profile_imported, Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Import failed", Toast.LENGTH_LONG).show()
                        }
                    }
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Import failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun refreshServers() {
        loadingServers = true
        serverError = null
        scope.launch {
            val result = VpnGateRepository.clearCacheAndFetchFresh(context)
            loadingServers = false
            result.onSuccess { list ->
                liveServers = list
                if (selectedServerId.isBlank() && list.isNotEmpty()) {
                    selectedServerId = list.first().id
                    vpnPrefs.selectedServerId = list.first().id
                }
            }.onFailure {
                serverError = context.getString(R.string.vpn_fetch_failed)
            }
        }
    }

    fun connectWithQueue(
        preferred: VpnServer,
        forceFailover: Boolean = autoFailover,
        strictCountryOnly: Boolean = true
    ) {
        selectedServerId = preferred.id
        vpnPrefs.selectedServerId = preferred.id
        vpnPrefs.syncTunnelPolicy()
        val queue = if (forceFailover && !preferred.isImported) {
            VpnGateRepository.buildFailoverQueue(
                preferred = preferred,
                allServers = allServers,
                strictCountryOnly = strictCountryOnly
            )
        } else {
            listOf(preferred)
        }
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            pendingQueue = queue
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            MyHelperVpnService.connectQueue(context, queue)
        }
    }

    fun connectFastest() {
        val best = allServers
            .filter { !it.isImported }
            .sortedWith(
                compareByDescending<VpnServer> { it.reachable }
                    .thenByDescending { it.port == 443 }
                    .thenByDescending { it.protocol == "TCP" }
                    .thenBy { it.pingMs }
                    .thenByDescending { it.speedMbps }
            )
            .firstOrNull()
            ?: allServers.firstOrNull()
        if (best != null) {
            connectWithQueue(best, forceFailover = true, strictCountryOnly = false)
        } else {
            refreshServers()
        }
    }

    fun requestAddQuickTile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = context.getSystemService(StatusBarManager::class.java)
            sbm?.requestAddTileService(
                ComponentName(context, VpnQuickTileService::class.java),
                context.getString(R.string.vpn_tile_label),
                AndroidDrawableIcon.createWithResource(context, R.drawable.ic_vpn_tile),
                context.mainExecutor
            ) { resultCode ->
                val msgRes = if (resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                    resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
                ) {
                    R.string.vpn_tile_added
                } else {
                    R.string.vpn_tile_hint
                }
                Toast.makeText(context, msgRes, Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(context, R.string.vpn_tile_hint, Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        if (liveServers.isEmpty() || VpnGateRepository.isCacheStale(context)) {
            refreshServers()
        }
    }

    LaunchedEffect(runtime.status) {
        totalUsedBytes = vpnPrefs.totalBytesUsed
        history = vpnPrefs.getSessionHistory()
        if (runtime.status != VpnStatus.CONNECTED) {
            rxSamples.clear()
            txSamples.clear()
            peakBps = 0L
        }
    }

    LaunchedEffect(runtime.rxBps, runtime.txBps, runtime.status) {
        if (runtime.status == VpnStatus.CONNECTED) {
            rxSamples.add(runtime.rxBps.toFloat())
            txSamples.add(runtime.txBps.toFloat())
            if (rxSamples.size > 40) rxSamples.removeAt(0)
            if (txSamples.size > 40) txSamples.removeAt(0)
            val m = maxOf(runtime.rxBps, runtime.txBps)
            if (m > peakBps) peakBps = m
        }
    }

    val toolsArrowAngle by animateFloatAsState(
        targetValue = if (showMoreTools) 180f else 0f,
        label = "toolsArrow"
    )

    val isConnected = runtime.status == VpnStatus.CONNECTED
    val isConnecting = runtime.status == VpnStatus.CONNECTING

    var elapsedSeconds by remember { mutableStateOf(0L) }
    LaunchedEffect(isConnected, runtime.connectedAtMs) {
        if (isConnected && runtime.connectedAtMs > 0L) {
            while (true) {
                elapsedSeconds = ((System.currentTimeMillis() - runtime.connectedAtMs) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        } else {
            elapsedSeconds = 0L
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 148.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.vpn_title),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.vpn_subtitle),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { requestAddQuickTile() },
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Icon(
                        Icons.Rounded.Widgets,
                        contentDescription = stringResource(R.string.vpn_tile_label),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Icon(
                        Icons.Rounded.Menu,
                        contentDescription = stringResource(R.string.menu_title),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Top Active Location Bar (Rewire style)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                .clickable { showLocationsSheet = true }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val activeCode = if (isConnected || isConnecting) {
                runtime.activeCountryCode.ifBlank { selectedServer?.countryCode.orEmpty() }
            } else {
                selectedServer?.countryCode.orEmpty()
            }
            val activeName = if (isConnected || isConnecting) {
                runtime.activeServerName.ifBlank { selectedServer?.name ?: stringResource(R.string.vpn_no_servers) }
            } else {
                selectedServer?.name ?: stringResource(R.string.vpn_no_servers)
            }
            val proto = if (isConnected || isConnecting) runtime.activeProtocol else (selectedServer?.protocol ?: "UDP")

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(text = countryCodeToFlag(activeCode), fontSize = 26.sp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = activeName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            selectedServer != null && !selectedServer.isImported ->
                                "${if (autoFailover) "Automatic · " else ""}$proto · ${selectedServer.pingMs} ms · ${allServers.size} ${stringResource(R.string.vpn_servers_count)}"
                            selectedServer?.isImported == true ->
                                "Imported · $proto · ${selectedServer.ip}"
                            else -> stringResource(R.string.vpn_tap_refresh)
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.vpn_locations_title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Status & Live Session Duration Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val dotColor = when (runtime.status) {
                    VpnStatus.CONNECTED -> Color(0xFF10B981)
                    VpnStatus.CONNECTING -> Color(0xFFF59E0B)
                    VpnStatus.ERROR -> MaterialTheme.colorScheme.error
                    VpnStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Column {
                    Text(
                        text = when (runtime.status) {
                            VpnStatus.CONNECTED -> stringResource(R.string.vpn_connected)
                            VpnStatus.CONNECTING -> stringResource(R.string.vpn_connecting)
                            VpnStatus.ERROR -> "Connection Failed"
                            VpnStatus.DISCONNECTED -> "Disconnected"
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = when (runtime.status) {
                            VpnStatus.CONNECTED -> "Your traffic is protected."
                            VpnStatus.CONNECTING -> runtime.statusMessage.ifBlank { stringResource(R.string.vpn_connecting) }
                            VpnStatus.ERROR -> runtime.errorMessage ?: stringResource(R.string.vpn_error_generic)
                            VpnStatus.DISCONNECTED -> stringResource(R.string.vpn_disconnected_hint)
                        },
                        fontSize = 12.sp,
                        color = if (runtime.status == VpnStatus.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (runtime.status == VpnStatus.ERROR) 8 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isConnected && runtime.connectedAtMs > 0L) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FormatUtils.formatDuration(elapsedSeconds),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF10B981),
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = stringResource(R.string.vpn_session_label),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Main Connect Orb Button (matching Circular 3D / Rewire tactile dial)
        Spacer(Modifier.height(2.dp))
        val orbColors = when {
            isConnected -> listOf(Color(0xFFA3E635), Color(0xFF10B981))
            isConnecting -> listOf(Color(0xFFF59E0B), Color(0xFFD97706))
            else -> listOf(MaterialTheme.colorScheme.primary, Color(0xFF0EA5E9))
        }
        val ringBg = MaterialTheme.colorScheme.surface
        val ringOutline = MaterialTheme.colorScheme.outline
        Box(
            modifier = Modifier
                .size(168.dp)
                .clip(CircleShape)
                .background(ringBg)
                .border(2.dp, ringOutline, CircleShape)
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(18.dp, CircleShape, ambientColor = orbColors.first(), spotColor = orbColors.first())
                    .clip(CircleShape)
                    .background(Brush.linearGradient(orbColors))
                    .border(3.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    .clickable {
                        when {
                            isConnected || isConnecting -> MyHelperVpnService.disconnect(context)
                            selectedServer != null -> connectWithQueue(selectedServer)
                            else -> refreshServers()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isConnecting) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(38.dp)
                        )
                    } else {
                        Icon(
                            Icons.Rounded.PowerSettingsNew,
                            contentDescription = null,
                            tint = if (isConnected) Color(0xFF052E16) else Color.White,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            isConnected -> stringResource(R.string.vpn_connected)
                            isConnecting -> stringResource(R.string.vpn_connecting)
                            else -> stringResource(R.string.vpn_connect)
                        },
                        color = if (isConnected) Color(0xFF052E16) else Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Quick Actions Bar (Fastest · Locations · Import .ovpn · Refresh)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = { connectFastest() }
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.vpn_auto_fastest), fontSize = 12.sp, maxLines = 1)
            }
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = { ovpnPickerLauncher.launch(arrayOf("*/*")) }
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.vpn_import_ovpn), fontSize = 12.sp, maxLines = 1)
            }
            IconButton(
                onClick = { refreshServers() },
                enabled = !loadingServers,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            ) {
                if (loadingServers) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.vpn_refresh_servers),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (serverError != null) {
            Text(serverError!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
        }

        // Live Traffic Card with Sparkline Graph + Exit IP (visible when Connected)
        AnimatedVisibility(
            visible = isConnected,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.vpn_live_traffic),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "● Download",
                            fontSize = 11.sp,
                            color = Color(0xFF10B981),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = FormatUtils.formatSpeed(runtime.rxBps),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = FormatUtils.formatBytes(runtime.rxBytes),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "● Upload",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = FormatUtils.formatSpeed(runtime.txBps),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = "${FormatUtils.formatBytes(runtime.txBytes)} · max ${FormatUtils.formatSpeed(peakBps)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Live Sparkline Chart
                val dlColor = Color(0xFF84CC16)
                val ulColor = Color(0xFF38BDF8)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    val maxVal = maxOf(
                        1024f,
                        rxSamples.maxOrNull() ?: 1024f,
                        txSamples.maxOrNull() ?: 1024f
                    )
                    val w = size.width
                    val h = size.height
                    if (rxSamples.size >= 2) {
                        val path = Path()
                        rxSamples.forEachIndexed { idx, v ->
                            val x = w * idx / (rxSamples.size - 1).coerceAtLeast(1)
                            val y = h - (v / maxVal).coerceIn(0f, 1f) * (h - 6f) - 3f
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color = dlColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
                    } else {
                        drawLine(
                            color = dlColor.copy(alpha = 0.4f),
                            start = Offset(0f, h - 4f),
                            end = Offset(w, h - 4f),
                            strokeWidth = 3f
                        )
                    }
                    if (txSamples.size >= 2) {
                        val path = Path()
                        txSamples.forEachIndexed { idx, v ->
                            val x = w * idx / (txSamples.size - 1).coerceAtLeast(1)
                            val y = h - (v / maxVal).coerceIn(0f, 1f) * (h - 6f) - 3f
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path,
                            color = ulColor,
                            style = Stroke(
                                width = 3f,
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                            )
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text(
                    text = "Exit IP ${runtime.exitIp.ifBlank { runtime.activeIp }} · ${runtime.activeProtocol}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Protection & More VPN Tools Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // AdGuard Ad Blocking Quick Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.vpn_ad_blocking),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (dnsPreset == DnsPreset.ADGUARD) "Active (AdGuard DNS)" else "Block ads & trackers via DNS",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = dnsPreset == DnsPreset.ADGUARD,
                    onCheckedChange = { enabled ->
                        val next = if (enabled) DnsPreset.ADGUARD else DnsPreset.SYSTEM
                        dnsPreset = next
                        vpnPrefs.dnsPreset = next
                    }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Expandable More Tools Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showMoreTools = !showMoreTools }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.vpn_more_tools),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(toolsArrowAngle)
                )
            }

            AnimatedVisibility(
                visible = showMoreTools,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    // Automatic Multi-Server Failover
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.vpn_auto_failover),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.vpn_auto_failover_hint),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoFailover,
                            onCheckedChange = {
                                autoFailover = it
                                vpnPrefs.autoFailover = it
                            }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    // Notification Bar Quick Tile
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.vpn_tile_label),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.vpn_tile_hint),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { requestAddQuickTile() }) {
                            Text(stringResource(R.string.vpn_add_tile_btn), fontSize = 11.sp)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    // DNS & Ad Block
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.vpn_dns_title), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DnsPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = dnsPreset == preset,
                                    onClick = {
                                        dnsPreset = preset
                                        vpnPrefs.dnsPreset = preset
                                    },
                                    label = { Text(preset.label, fontSize = 11.sp) }
                                )
                            }
                        }
                        if (dnsPreset == DnsPreset.CUSTOM) {
                            OutlinedTextField(
                                value = customDnsText,
                                onValueChange = {
                                    customDnsText = it
                                    vpnPrefs.customDns = it
                                },
                                label = { Text("Custom DNS (e.g. 1.1.1.1, 8.8.8.8)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    // Split Tunneling
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.vpn_split_tunnel), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                if (splitMode == SplitMode.EXCLUDE && excludedPkgs.isNotEmpty()) {
                                    "${excludedPkgs.size} apps bypassed"
                                } else {
                                    stringResource(R.string.vpn_split_tunnel_hint)
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = splitMode == SplitMode.EXCLUDE,
                                onCheckedChange = { enabled ->
                                    val mode = if (enabled) SplitMode.EXCLUDE else SplitMode.ALL
                                    splitMode = mode
                                    vpnPrefs.splitMode = mode
                                }
                            )
                            TextButton(onClick = { showAppPicker = true }) {
                                Text(stringResource(R.string.edit), fontSize = 12.sp)
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    // Kill Switch (Android Always-on VPN)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(stringResource(R.string.vpn_kill_switch), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                Text(stringResource(R.string.vpn_kill_switch_hint), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        OutlinedButton(onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS)) }
                        }) {
                            Text(stringResource(R.string.open), fontSize = 12.sp)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    // Speed Test
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(stringResource(R.string.vpn_speed_test), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    speedResult?.let {
                                        "${it.pingMs} ms · ${"%.1f".format(it.downloadMbps)} Mbps"
                                    } ?: stringResource(R.string.vpn_speed_test_hint),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            enabled = !testingSpeed,
                            onClick = {
                                testingSpeed = true
                                scope.launch {
                                    val r = SpeedTestHelper.runTest()
                                    testingSpeed = false
                                    r.onSuccess { speedResult = it }
                                        .onFailure {
                                            Toast.makeText(context, "Speed test failed", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            }
                        ) {
                            Text(if (testingSpeed) "…" else stringResource(R.string.vpn_run_test), fontSize = 12.sp)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    // Data Usage & Session History
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${stringResource(R.string.vpn_data_usage)}: ${FormatUtils.formatBytes(totalUsedBytes)}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (history.isNotEmpty() || totalUsedBytes > 0L) {
                                TextButton(onClick = {
                                    vpnPrefs.clearHistory()
                                    totalUsedBytes = 0L
                                    history = emptyList()
                                }) {
                                    Text(stringResource(R.string.delete), fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        history.take(5).forEach { rec ->
                            Text(
                                text = "${countryCodeToFlag(rec.countryCode)} ${rec.serverName} · ${FormatUtils.formatDuration(rec.durationSec)} · ${FormatUtils.formatBytes(rec.bytesUsed)}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    // Rewire-Style Searchable Locations Modal Sheet
    if (showLocationsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLocationsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            val filtered = remember(allServers, locationSearch, locationTab, favoriteIds) {
                val query = locationSearch.trim().lowercase()
                allServers.filter { srv ->
                    val region = VpnGateRepository.regionOf(srv.countryCode)
                    val matchesTab = when (locationTab) {
                        1 -> region == "Americas"
                        2 -> region == "Europe"
                        3 -> region == "Asia" || region == "Oceania"
                        4 -> srv.id in favoriteIds
                        else -> true
                    }
                    val matchesQuery = query.isEmpty() ||
                        srv.name.lowercase().contains(query) ||
                        srv.countryName.lowercase().contains(query) ||
                        srv.ip.lowercase().contains(query) ||
                        region.lowercase().contains(query)
                    matchesTab && matchesQuery
                }
            }
            val countryCount = remember(allServers) {
                allServers.map { it.countryCode }.distinct().size
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.vpn_locations_title),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$countryCount countries · ${allServers.size} ${stringResource(R.string.vpn_servers_count)}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showLocationsSheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                    }
                }

                // Automatic / Fastest Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        .clickable {
                            showLocationsSheet = false
                            connectFastest()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Automatic (Fastest Failover)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text("Tries reachable relays automatically until connected", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }

                OutlinedTextField(
                    value = locationSearch,
                    onValueChange = { locationSearch = it },
                    placeholder = { Text(stringResource(R.string.vpn_search_locations)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val americasCount = remember(allServers) { allServers.count { VpnGateRepository.regionOf(it.countryCode) == "Americas" } }
                    val europeCount = remember(allServers) { allServers.count { VpnGateRepository.regionOf(it.countryCode) == "Europe" } }
                    val asiaCount = remember(allServers) { allServers.count { val r = VpnGateRepository.regionOf(it.countryCode); r == "Asia" || r == "Oceania" } }
                    FilterChip(
                        selected = locationTab == 0,
                        onClick = { locationTab = 0 },
                        label = { Text("All (${allServers.size})") }
                    )
                    FilterChip(
                        selected = locationTab == 1,
                        onClick = { locationTab = 1 },
                        label = { Text("Americas ($americasCount)") }
                    )
                    FilterChip(
                        selected = locationTab == 2,
                        onClick = { locationTab = 2 },
                        label = { Text("Europe ($europeCount)") }
                    )
                    FilterChip(
                        selected = locationTab == 3,
                        onClick = { locationTab = 3 },
                        label = { Text("Asia ($asiaCount)") }
                    )
                    FilterChip(
                        selected = locationTab == 4,
                        onClick = { locationTab = 4 },
                        label = { Text("★ (${allServers.count { it.id in favoriteIds }})") }
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.id }) { server ->
                        val active = server.id == selectedServer?.id
                        val isFav = server.id in favoriteIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.background.copy(alpha = 0.45f)
                                )
                                .border(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    showLocationsSheet = false
                                    connectWithQueue(server)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Text(countryCodeToFlag(server.countryCode), fontSize = 22.sp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = server.name,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (server.isImported) {
                                            "Imported · ${server.protocol} · ${server.ip}"
                                        } else {
                                            "${server.protocol} · ${server.pingMs} ms · ${server.speedMbps} Mbps"
                                        },
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (server.isImported) {
                                    IconButton(
                                        onClick = {
                                            VpnGateRepository.removeImportedProfile(context, server.id)
                                            importedServers = VpnGateRepository.loadImportedProfiles(context)
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            val next = favoriteIds.toMutableSet().apply {
                                                if (isFav) remove(server.id) else add(server.id)
                                            }
                                            favoriteIds = next
                                            vpnPrefs.favoriteServerIds = next
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = null,
                                            tint = if (isFav) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Icon(
                                    if (active) Icons.Rounded.CheckCircle else Icons.Rounded.PowerSettingsNew,
                                    contentDescription = null,
                                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        val installedApps = remember {
            val pm = context.packageManager
            pm.getInstalledApplications(0)
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != context.packageName }
                .map { it.packageName to pm.getApplicationLabel(it).toString() }
                .sortedBy { it.second.lowercase() }
        }
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            title = { Text(stringResource(R.string.vpn_split_tunnel)) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(installedApps, key = { it.first }) { (pkg, label) ->
                        val checked = pkg in excludedPkgs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = excludedPkgs.toMutableSet().apply {
                                        if (checked) remove(pkg) else add(pkg)
                                    }
                                    excludedPkgs = next
                                    vpnPrefs.excludedPackages = next
                                    if (next.isNotEmpty()) {
                                        splitMode = SplitMode.EXCLUDE
                                        vpnPrefs.splitMode = SplitMode.EXCLUDE
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(label, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showAppPicker = false }) { Text(stringResource(R.string.done)) }
            }
        )
    }

    val pendingOvpn = pendingCredsOvpn
    if (pendingOvpn != null) {
        AlertDialog(
            onDismissRequest = {
                pendingCredsOvpn = null
                pendingCredsFileName = null
            },
            title = { Text("OpenVPN Login") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${pendingCredsFileName ?: "Profile"} requires OpenVPN username & password (e.g. from Proton VPN Free or VPNBook).",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = credsUsername,
                        onValueChange = { credsUsername = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = credsPassword,
                        onValueChange = { credsPassword = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = credsUsername.isNotBlank() && credsPassword.isNotBlank(),
                    onClick = {
                        val fileName = pendingCredsFileName ?: "profile.ovpn"
                        val user = credsUsername.trim()
                        val pass = credsPassword
                        pendingCredsOvpn = null
                        pendingCredsFileName = null
                        scope.launch {
                            val addRes = withContext(Dispatchers.IO) {
                                VpnGateRepository.addImportedProfile(context, fileName, pendingOvpn, user, pass)
                            }
                            addRes.onSuccess { added ->
                                importedServers = VpnGateRepository.loadImportedProfiles(context)
                                selectedServerId = added.id
                                vpnPrefs.selectedServerId = added.id
                                Toast.makeText(context, R.string.vpn_profile_imported, Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Import failed", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingCredsOvpn = null
                        pendingCredsFileName = null
                    }
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
