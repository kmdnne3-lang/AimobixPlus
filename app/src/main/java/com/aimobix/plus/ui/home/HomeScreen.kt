package com.aimobix.plus.ui.home

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aimobix.plus.model.NetInfo
import com.aimobix.plus.model.VpnState
import com.aimobix.plus.net.NetInfoClient
import com.aimobix.plus.ui.components.InfoCard
import com.aimobix.plus.ui.components.InfoRow
import com.aimobix.plus.ui.components.SectionHeader
import com.aimobix.plus.ui.components.StatusPill
import com.aimobix.plus.ui.components.formatBytes
import com.aimobix.plus.ui.components.formatDuration
import com.aimobix.plus.ui.components.str
import com.aimobix.plus.vpn.DnsVpnService
import com.aimobix.plus.vpn.VpnStateHolder
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class HomeViewModel : ViewModel() {

    private val _netInfo = MutableStateFlow<NetInfo?>(null)
    val netInfo: StateFlow<NetInfo?> = _netInfo

    private val _checkingIp = MutableStateFlow(false)
    val checkingIp: StateFlow<Boolean> = _checkingIp

    fun refreshIp() {
        if (_checkingIp.value) return
        _checkingIp.value = true
        viewModelScope.launch {
            _netInfo.value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                NetInfoClient.fetch()
            }
            _checkingIp.value = false
        }
    }
}

@Composable
fun HomeScreen(onNavigateToServices: () -> Unit) {
    val context = LocalContext.current
    val viewModel: HomeViewModel = viewModel()
    val vpnState by VpnStateHolder.state.collectAsState()
    val stats by VpnStateHolder.stats.collectAsState()
    val activeDns by VpnStateHolder.activeDns.collectAsState()
    val netInfo by viewModel.netInfo.collectAsState()
    val checkingIp by viewModel.checkingIp.collectAsState()

    // Live duration while connected (ticks every second).
    val elapsedSeconds by produceState(0L, vpnState, stats.startedAtMillis) {
        if (vpnState == VpnState.CONNECTED) {
            while (true) {
                value = (System.currentTimeMillis() - stats.startedAtMillis) / 1000
                delay(1000)
            }
        } else {
            value = 0L
        }
    }

    // Fetch public IP when the screen opens and after each state change.
    LaunchedEffect(vpnState) {
        if (vpnState != VpnState.CONNECTING) viewModel.refreshIp()
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            context.startService(
                Intent(context, DnsVpnService::class.java).setAction(DnsVpnService.ACTION_CONNECT)
            )
        }
    }

    fun connect() {
        val intent = android.net.VpnService.prepare(context)
        if (intent != null) {
            vpnPermissionLauncher.launch(intent)
        } else {
            context.startService(
                Intent(context, DnsVpnService::class.java).setAction(DnsVpnService.ACTION_CONNECT)
            )
        }
    }

    fun disconnect() {
        context.startService(
            Intent(context, DnsVpnService::class.java).setAction(DnsVpnService.ACTION_DISCONNECT)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = str(com.aimobix.plus.R.string.home_title),
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            StatusPill(vpnState)
        }

        Spacer(Modifier.height(28.dp))

        ConnectButton(vpnState = vpnState, onConnect = { connect() }, onDisconnect = { disconnect() })

        Spacer(Modifier.height(10.dp))
        Text(
            text = if (vpnState == VpnState.CONNECTED) str(com.aimobix.plus.R.string.home_hint_protected)
            else str(com.aimobix.plus.R.string.home_hint_unprotected),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        if (vpnState == VpnState.IDLE) {
            Spacer(Modifier.height(6.dp))
            Button(onClick = onNavigateToServices) {
                Text(str(com.aimobix.plus.R.string.services_title))
            }
        }

        SectionHeader(str(com.aimobix.plus.R.string.home_info_section))

        InfoCard {
            InfoRow(
                icon = Icons.Filled.Shield,
                label = str(com.aimobix.plus.R.string.home_service_status),
                value = if (vpnState == VpnState.CONNECTED) str(com.aimobix.plus.R.string.home_service_active)
                else str(com.aimobix.plus.R.string.home_service_inactive),
                valueColor = if (vpnState == VpnState.CONNECTED) Color(0xFF34D399)
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            InfoRow(
                icon = Icons.Filled.Dns,
                label = str(com.aimobix.plus.R.string.home_method),
                value = str(com.aimobix.plus.R.string.home_method_dns_shield)
            )
            InfoRow(
                icon = Icons.Filled.Timer,
                label = str(com.aimobix.plus.R.string.home_duration),
                value = if (vpnState == VpnState.CONNECTED) formatDuration(elapsedSeconds)
                else str(com.aimobix.plus.R.string.home_value_unknown)
            )
        }

        SectionHeader(str(com.aimobix.plus.R.string.home_public_ip))

        InfoCard {
            val ipText = when {
                checkingIp -> str(com.aimobix.plus.R.string.home_checking)
                netInfo?.ip != null -> netInfo!!.ip ?: str(com.aimobix.plus.R.string.home_value_unknown)
                else -> str(com.aimobix.plus.R.string.home_value_unknown)
            }
            InfoRow(
                icon = Icons.Filled.Public,
                label = str(com.aimobix.plus.R.string.home_public_ip),
                value = ipText,
                trailing = {
                    IconButton(onClick = { viewModel.refreshIp() }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = str(com.aimobix.plus.R.string.home_refresh_ip),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
            val location: String = netInfo?.let { info ->
                listOfNotNull(info.flag, info.country, info.city).filter { it.isNotBlank() }
                    .joinToString(" ")
            } ?: ""
            InfoRow(
                icon = Icons.Filled.Place,
                label = str(com.aimobix.plus.R.string.home_location),
                value = location.ifBlank { str(com.aimobix.plus.R.string.home_value_unknown) }
            )
        }

        SectionHeader(str(com.aimobix.plus.R.string.settings_section_dns))

        InfoCard {
            InfoRow(
                icon = Icons.Filled.Dns,
                label = str(com.aimobix.plus.R.string.home_dns_server),
                value = if (vpnState == VpnState.CONNECTED && activeDns.isNotBlank()) activeDns
                else str(com.aimobix.plus.R.string.home_value_unknown)
            )
            InfoRow(
                icon = Icons.Filled.ArrowDownward,
                label = str(com.aimobix.plus.R.string.home_traffic_down),
                value = formatBytes(stats.bytesIn)
            )
            InfoRow(
                icon = Icons.Filled.ArrowUpward,
                label = str(com.aimobix.plus.R.string.home_traffic_up),
                value = formatBytes(stats.bytesOut)
            )
            InfoRow(
                icon = Icons.Filled.Block,
                label = str(com.aimobix.plus.R.string.home_blocked_queries),
                value = stats.blockedQueries.toString(),
                valueColor = if (stats.blockedQueries > 0) Color(0xFFF87171)
                else MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

/** The large circular connect / disconnect button with animated feedback. */
@Composable
private fun ConnectButton(vpnState: VpnState, onConnect: () -> Unit, onDisconnect: () -> Unit) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val pulseScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (vpnState == VpnState.CONNECTING) 1.08f else 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulseScale"
    )
    val pressScale = if (pressed) 0.94f else 1f
    val connected = vpnState == VpnState.CONNECTED
    val connecting = vpnState == VpnState.CONNECTING || vpnState == VpnState.DISCONNECTING

    val accent = MaterialTheme.colorScheme.primary
    val gradient = Brush.linearGradient(
        if (connected) listOf(Color(0xFF34D399), Color(0xFF10B981))
        else listOf(accent, accent.copy(alpha = 0.7f))
    )

    Box(
        modifier = Modifier.size(210.dp),
        contentAlignment = Alignment.Center
    ) {
        // soft outer glow ring
        Box(
            Modifier
                .size(210.dp)
                .scale(if (connected) 1f else pulseScale)
                .background(accent.copy(alpha = 0.12f), CircleShape)
        )
        Box(
            Modifier
                .size(180.dp)
                .scale(pressScale * pulseScale)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    if (connected) onDisconnect() else if (!connecting) onConnect()
                }
                .background(gradient, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.PowerSettingsNew,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (connected) str(com.aimobix.plus.R.string.home_disconnect)
                    else str(com.aimobix.plus.R.string.home_connect),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
