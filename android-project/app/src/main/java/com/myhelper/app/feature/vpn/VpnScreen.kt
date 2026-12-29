package com.myhelper.app.feature.vpn

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.VpnService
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
    var loadingServers by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }

    var showServerList by remember { mutableStateOf(false) }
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
    var pendingServer by remember { mutableStateOf<VpnServer?>(null) }

    val allServers = remember(importedServers, liveServers) { importedServers + liveServers }
    val selectedServer = remember(allServers, selectedServerId) {
        allServers.firstOrNull { it.id == selectedServerId } ?: allServers.firstOrNull()
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pendingServer?.let { MyHelperVpnService.connect(context, it) }
        } else {
            Toast.makeText(context, R.string.vpn_permission_denied, Toast.LENGTH_SHORT).show()
        }
        pendingServer = null
    }

    val ovpnPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val content = context.contentResolver.openInputStream(uri)?.use {
                            it.readBytes().toString(Charsets.UTF_8)
                        } ?: error("Cannot read file")
                        val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "profile.ovpn"
                        VpnGateRepository.addImportedProfile(context, fileName, content).getOrThrow()
                    }
                }
                res.onSuccess { added ->
                    importedServers = VpnGateRepository.loadImportedProfiles(context)
                    selectedServerId = added.id
                    vpnPrefs.selectedServerId = added.id
                    Toast.makeText(context, R.string.vpn_profile_imported, Toast.LENGTH_SHORT).show()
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
            val result = VpnGateRepository.fetchLiveServers(context)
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

    fun connectTo(server: VpnServer) {
        selectedServerId = server.id
        vpnPrefs.selectedServerId = server.id
        vpnPrefs.syncTunnelPolicy()
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            pendingServer = server
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            MyHelperVpnService.connect(context, server)
        }
    }

    LaunchedEffect(Unit) {
        if (liveServers.isEmpty()) refreshServers()
    }

    LaunchedEffect(runtime.status) {
        totalUsedBytes = vpnPrefs.totalBytesUsed
        history = vpnPrefs.getSessionHistory()
    }

    val toolsArrowAngle by animateFloatAsState(
        targetValue = if (showMoreTools) 180f else 0f,
        label = "toolsArrow"
    )
    val serverArrowAngle by animateFloatAsState(
        targetValue = if (showServerList) 180f else 0f,
        label = "serverArrow"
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
        // Header (keeps My Helper brand style)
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

        // Main Connect Orb Button
        Spacer(Modifier.height(6.dp))
        val orbColors = when {
            isConnected -> listOf(Color(0xFF10B981), Color(0xFF059669))
            isConnecting -> listOf(Color(0xFFF59E0B), Color(0xFFD97706))
            else -> listOf(MaterialTheme.colorScheme.primary, Color(0xFF0EA5E9))
        }
        Box(
            modifier = Modifier
                .size(152.dp)
                .shadow(20.dp, CircleShape, ambientColor = orbColors.first(), spotColor = orbColors.first())
                .clip(CircleShape)
                .background(Brush.linearGradient(orbColors))
                .border(4.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                .clickable {
                    when {
                        isConnected || isConnecting -> MyHelperVpnService.disconnect(context)
                        selectedServer != null -> connectTo(selectedServer)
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
                        tint = Color.White,
                        modifier = Modifier.size(42.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        isConnected -> stringResource(R.string.vpn_connected)
                        isConnecting -> stringResource(R.string.vpn_connecting)
                        else -> stringResource(R.string.vpn_connect)
                    },
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
            }
        }

        // Live Connection Duration Timer
        AnimatedVisibility(
            visible = isConnected && runtime.connectedAtMs > 0L,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF10B981).copy(alpha = 0.12f))
                    .border(1.dp, Color(0xFF10B981).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = stringResource(R.string.vpn_duration_label),
                    tint = Color(0xFF10B981),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.vpn_duration_label),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = FormatUtils.formatDuration(elapsedSeconds),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF10B981),
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }

        // Live Status + Speed + Error Banner
        if (runtime.status == VpnStatus.ERROR) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.10f))
                    .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = runtime.errorMessage ?: stringResource(R.string.vpn_error_generic),
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Text(
                text = when (runtime.status) {
                    VpnStatus.CONNECTED -> "↓ ${FormatUtils.formatSpeed(runtime.rxBps)}   ·   ↑ ${FormatUtils.formatSpeed(runtime.txBps)}"
                    VpnStatus.CONNECTING -> {
                        val step = runtime.statusMessage.ifBlank { stringResource(R.string.vpn_connecting) }
                        "$step · Tap circle to cancel"
                    }
                    VpnStatus.DISCONNECTED -> stringResource(R.string.vpn_disconnected_hint)
                    VpnStatus.ERROR -> ""
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }

        // Selected Server Card + Server Picker
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showServerList = !showServerList },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = countryCodeToFlag(selectedServer?.countryCode.orEmpty()),
                        fontSize = 26.sp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = selectedServer?.name ?: stringResource(R.string.vpn_no_servers),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (selectedServer != null && !selectedServer.isImported) {
                                "${selectedServer.pingMs} ms · ${selectedServer.speedMbps} Mbps · ${allServers.size} ${stringResource(R.string.vpn_servers_count)}"
                            } else if (selectedServer?.isImported == true) {
                                selectedServer.ip
                            } else {
                                stringResource(R.string.vpn_tap_refresh)
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(serverArrowAngle)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val best = liveServers.maxByOrNull { it.speedMbps * 10 - it.pingMs } ?: allServers.firstOrNull()
                        if (best != null) connectTo(best) else refreshServers()
                    }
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

            AnimatedVisibility(visible = showServerList, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    allServers.forEach { server ->
                        val active = server.id == selectedServer?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    selectedServerId = server.id
                                    vpnPrefs.selectedServerId = server.id
                                    showServerList = false
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Text(countryCodeToFlag(server.countryCode), fontSize = 20.sp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        server.name,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (server.isImported) "Imported · ${server.ip}"
                                        else "${server.pingMs} ms · ${server.speedMbps} Mbps · ${server.sessions} users",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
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
                            } else if (active) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Expandable Arrow Menu for All Secondary VPN Features
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showMoreTools = !showMoreTools }
                    .padding(vertical = 4.dp),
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
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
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
}
