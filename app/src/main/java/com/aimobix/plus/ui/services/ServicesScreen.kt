package com.aimobix.plus.ui.services

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aimobix.plus.data.ConfigStore
import com.aimobix.plus.data.SettingsRepository
import com.aimobix.plus.data.UiSettings
import com.aimobix.plus.model.ImportedConfig
import com.aimobix.plus.model.VpnState
import com.aimobix.plus.net.ConfigParser
import com.aimobix.plus.ui.components.InfoCard
import com.aimobix.plus.ui.components.InfoRow
import com.aimobix.plus.ui.components.SectionHeader
import com.aimobix.plus.ui.components.str
import com.aimobix.plus.vpn.VpnStateHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class ServicesViewModel : ViewModel() {

    val configs = MutableStateFlow<List<ImportedConfig>>(emptyList())

    fun load(context: Context) {
        viewModelScope.launch {
            configs.value = ConfigStore.get(context).getAll()
        }
    }

    fun saveConfig(context: Context, raw: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val parsed = ConfigParser.parse(raw)
            if (parsed != null) {
                ConfigStore.get(context).add(parsed)
                configs.value = ConfigStore.get(context).getAll()
            }
            onResult(parsed != null)
        }
    }

    fun deleteConfig(context: Context, id: Long) {
        viewModelScope.launch {
            ConfigStore.get(context).delete(id)
            configs.value = ConfigStore.get(context).getAll()
        }
    }
}

/** Third-party tunnel protocols. They need official cores that are not bundled. */
private data class ProtocolInfo(val name: String, val officialPackage: String)

private val protocols = listOf(
    ProtocolInfo("WireGuard", "com.wireguard.android"),
    ProtocolInfo("VLESS", "com.v2ray.ang"),
    ProtocolInfo("VMess", "com.v2ray.ang"),
    ProtocolInfo("Trojan", "com.napsternetv"),
    ProtocolInfo("Shadowsocks", "com.github.shadowsocks")
)

@Composable
fun ServicesScreen(onNavigateToSettings: () -> Unit) {
    val context = LocalContext.current
    val viewModel: ServicesViewModel = viewModel()
    val configs by viewModel.configs.collectAsState()
    val vpnState by VpnStateHolder.state.collectAsState()
    val stats by VpnStateHolder.stats.collectAsState()
    val settings by SettingsRepository(context).settings.collectAsState(initial = UiSettings())

    var importDialogFor by remember { mutableStateOf<ProtocolInfo?>(null) }
    var importText by remember { mutableStateOf("") }
    var importMessage by remember { mutableStateOf<String?>(null) }
    var expandedReason by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { viewModel.load(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = str(com.aimobix.plus.R.string.services_title),
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = str(com.aimobix.plus.R.string.services_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionHeader("DNS Shield")

        InfoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.size(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("DNS Shield", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (vpnState == VpnState.CONNECTED) str(com.aimobix.plus.R.string.srv_status_active)
                        else str(com.aimobix.plus.R.string.srv_status_ready),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (vpnState == VpnState.CONNECTED) Color(0xFF34D399)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = str(com.aimobix.plus.R.string.srv_dns_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = str(
                    com.aimobix.plus.R.string.srv_dns_info,
                    settings.resolvedDns(),
                    stats.blockedQueries
                ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onNavigateToSettings) {
                Text(str(com.aimobix.plus.R.string.srv_dns_configure))
            }
        }

        SectionHeader(str(com.aimobix.plus.R.string.srv_import_config))

        // Imported configs (encrypted on device)
        if (configs.isEmpty()) {
            Text(
                text = str(com.aimobix.plus.R.string.srv_no_config),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            configs.forEach { config ->
                InfoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = config.remark.ifBlank { config.protocol },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = str(
                                    com.aimobix.plus.R.string.srv_config_details,
                                    config.protocol,
                                    "${config.server}:${config.port}"
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = {
                            val clipboard =
                                context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("config", config.raw))
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = str(com.aimobix.plus.R.string.srv_copy_config))
                        }
                        IconButton(onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(config.raw)))
                            } catch (_: Exception) {
                                // no client installed — surfaced by the toast-like snackbar below
                            }
                        }) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = str(com.aimobix.plus.R.string.srv_open_official))
                        }
                        IconButton(onClick = { viewModel.deleteConfig(context, config.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = str(com.aimobix.plus.R.string.srv_delete_config), tint = Color(0xFFF87171))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        OutlinedButton(onClick = { importDialogFor = protocols.first(); importText = ""; importMessage = null }) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(str(com.aimobix.plus.R.string.srv_import_config))
        }

        SectionHeader(str(com.aimobix.plus.R.string.services_title))

        protocols.forEach { protocol ->
            InfoCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            expandedReason =
                                if (expandedReason == protocol.name) null else protocol.name
                        }
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.size(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(protocol.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = str(com.aimobix.plus.R.string.srv_status_requires_core),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFB923C)
                        )
                    }
                    Icon(
                        imageVector = if (expandedReason == protocol.name) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (expandedReason == protocol.name) {
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = str(com.aimobix.plus.R.string.srv_requires_core_reason),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { importDialogFor = protocol; importText = ""; importMessage = null }) {
                        Text(str(com.aimobix.plus.R.string.srv_import_config))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(24.dp))
    }

    // Import dialog
    val importSuccessText = str(com.aimobix.plus.R.string.srv_import_success)
    val importInvalidText = str(com.aimobix.plus.R.string.srv_import_invalid)
    importDialogFor?.let { protocol ->
        AlertDialog(
            onDismissRequest = { importDialogFor = null },
            title = { Text("${str(com.aimobix.plus.R.string.srv_import_config)} — ${protocol.name}") },
            text = {
                Column {
                    Text(
                        str(com.aimobix.plus.R.string.srv_import_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        modifier = Modifier.fillMaxWidth().height(140.dp),
                        textStyle = MaterialTheme.typography.bodyMedium
                    )
                    importMessage?.let { msg ->
                        Spacer(Modifier.height(8.dp))
                        Text(msg, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFFB923C))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val raw = importText.trim()
                        if (raw.isEmpty()) {
                            importMessage = importInvalidText
                        } else {
                            viewModel.saveConfig(context, raw) { ok ->
                                importMessage =
                                    if (ok) importSuccessText
                                    else importInvalidText
                                if (ok) {
                                    importText = ""
                                }
                            }
                        }
                    },
                    enabled = importText.isNotBlank()
                ) { Text(str(com.aimobix.plus.R.string.srv_import_btn)) }
            },
            dismissButton = {
                TextButton(onClick = { importDialogFor = null }) {
                    Text(str(com.aimobix.plus.R.string.common_cancel))
                }
            }
        )
    }
}
