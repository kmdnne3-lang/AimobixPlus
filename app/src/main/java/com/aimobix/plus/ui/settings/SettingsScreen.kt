package com.aimobix.plus.ui.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.appcompat.app.AppCompatDelegate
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aimobix.plus.data.DnsPresets
import com.aimobix.plus.data.SettingsRepository
import com.aimobix.plus.data.UiSettings
import com.aimobix.plus.model.AppItem
import com.aimobix.plus.ui.components.InfoCard
import com.aimobix.plus.ui.components.SectionHeader
import com.aimobix.plus.ui.components.str
import com.aimobix.plus.ui.theme.Accents
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel : ViewModel() {

    val launchableApps = MutableStateFlow<List<AppItem>>(emptyList())

    fun loadApps(context: Context) {
        viewModelScope.launch {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolveInfos = try {
                pm.queryIntentActivities(intent, 0)
            } catch (_: Exception) {
                emptyList()
            }
            launchableApps.value = resolveInfos
                .filter { it.activityInfo.packageName != context.packageName }
                .distinctBy { it.activityInfo.packageName }
                .map { AppItem(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
                .sortedBy { it.label.lowercase() }
        }
    }
}

@Composable
fun SettingsScreen(onNavigateToLogs: () -> Unit) {
    val context = LocalContext.current
    val viewModel: SettingsViewModel = viewModel()
    val repository = remember { SettingsRepository(context) }
    val settings by repository.settings.collectAsState(initial = UiSettings())
    val scope = rememberCoroutineScope()

    var showAppsDialog by remember { mutableStateOf(false) }
    var customDnsInput by remember(settings.customDns) { mutableStateOf(settings.customDns) }
    var dnsMessage by remember { mutableStateOf<String?>(null) }
    val dnsAppliedText = str(com.aimobix.plus.R.string.dns_applied)
    val dnsInvalidText = str(com.aimobix.plus.R.string.dns_invalid)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = str(com.aimobix.plus.R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium
        )

        // ------------------------------------------------------------- DNS
        SectionHeader(str(com.aimobix.plus.R.string.settings_section_dns))
        InfoCard {
            DnsPresets.all.forEach { preset ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { scope.launch { repository.setDnsPreset(preset.key) } }
                ) {
                    RadioButton(
                        selected = settings.dnsPreset == preset.key,
                        onClick = { scope.launch { repository.setDnsPreset(preset.key) } }
                    )
                    Text(
                        text = dnsPresetLabel(preset.key),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = preset.primary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { scope.launch { repository.setDnsPreset("custom") } }
            ) {
                RadioButton(
                    selected = settings.dnsPreset == "custom",
                    onClick = { scope.launch { repository.setDnsPreset("custom") } }
                )
                Text(
                    text = str(com.aimobix.plus.R.string.dns_custom),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = customDnsInput,
                    onValueChange = { customDnsInput = it },
                    placeholder = { Text(str(com.aimobix.plus.R.string.dns_custom_hint), style = MaterialTheme.typography.bodyMedium) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.size(8.dp))
                TextButton(
                    onClick = {
                        val ip = customDnsInput.trim()
                        if (isValidIp(ip)) {
                            scope.launch {
                                repository.setCustomDns(ip)
                                dnsMessage = dnsAppliedText
                            }
                        } else {
                            dnsMessage = dnsInvalidText
                        }
                    }
                ) { Text(str(com.aimobix.plus.R.string.dns_apply)) }
            }
            dnsMessage?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                str(com.aimobix.plus.R.string.dns_restart_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // --------------------------------------------------------- Ad block
        SectionHeader(str(com.aimobix.plus.R.string.settings_section_adblock))
        InfoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Block,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(str(com.aimobix.plus.R.string.adblock_toggle), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        str(com.aimobix.plus.R.string.adblock_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.adblock,
                    onCheckedChange = { scope.launch { repository.setAdblock(it) } }
                )
            }
        }

        // ----------------------------------------------------- App exceptions
        SectionHeader(str(com.aimobix.plus.R.string.settings_section_apps))
        InfoCard {
            Text(
                str(com.aimobix.plus.R.string.apps_exceptions_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = {
                viewModel.loadApps(context)
                showAppsDialog = true
            }) {
                Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(
                    if (settings.excludedApps.isEmpty()) str(com.aimobix.plus.R.string.apps_pick)
                    else str(com.aimobix.plus.R.string.apps_selected_count, settings.excludedApps.size)
                )
            }
        }

        // ------------------------------------------------------ Notifications
        SectionHeader(str(com.aimobix.plus.R.string.settings_section_notifications))
        InfoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.size(12.dp))
                Text(
                    str(com.aimobix.plus.R.string.notif_toggle_show_ip),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = settings.showIpInNotification,
                    onCheckedChange = { scope.launch { repository.setShowIpInNotification(it) } }
                )
            }
        }

        // ---------------------------------------------------------- Language
        SectionHeader(str(com.aimobix.plus.R.string.settings_section_language))
        InfoCard {
            listOf("system" to str(com.aimobix.plus.R.string.lang_system),
                "fa" to str(com.aimobix.plus.R.string.lang_fa),
                "en" to str(com.aimobix.plus.R.string.lang_en)).forEach { (key, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch { repository.setLanguage(key) }
                            val locales = when (key) {
                                "fa" -> LocaleListCompat.forLanguageTags("fa")
                                "en" -> LocaleListCompat.forLanguageTags("en")
                                else -> LocaleListCompat.getEmptyLocaleList()
                            }
                            AppCompatDelegate.setApplicationLocales(locales)
                        }
                ) {
                    RadioButton(
                        selected = settings.language == key,
                        onClick = {
                            scope.launch { repository.setLanguage(key) }
                            val locales = when (key) {
                                "fa" -> LocaleListCompat.forLanguageTags("fa")
                                "en" -> LocaleListCompat.forLanguageTags("en")
                                else -> LocaleListCompat.getEmptyLocaleList()
                            }
                            AppCompatDelegate.setApplicationLocales(locales)
                        }
                    )
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        // ------------------------------------------------------------- Theme
        SectionHeader(str(com.aimobix.plus.R.string.settings_section_theme))
        InfoCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "system" to str(com.aimobix.plus.R.string.theme_system),
                    "dark" to str(com.aimobix.plus.R.string.theme_dark),
                    "light" to str(com.aimobix.plus.R.string.theme_light)
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = settings.themeMode == key,
                        onClick = { scope.launch { repository.setThemeMode(key) } },
                        label = { Text(label) }
                    )
                }
            }
        }

        // ------------------------------------------------------ Accent color
        SectionHeader(str(com.aimobix.plus.R.string.settings_section_color))
        InfoCard {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Accents.forEach { (key, color) ->
                    Box(
                        Modifier
                            .size(36.dp)
                            .background(color, CircleShape)
                            .border(
                                width = if (settings.accentColor == key) 3.dp else 0.dp,
                                color = MaterialTheme.colorScheme.onSurface,
                                shape = CircleShape
                            )
                            .clickable { scope.launch { repository.setAccentColor(key) } }
                    )
                }
            }
        }

        // -------------------------------------------------------------- Logs
        SectionHeader(str(com.aimobix.plus.R.string.settings_section_logs))
        InfoCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToLogs() }
            ) {
                Icon(
                    Icons.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.size(12.dp))
                Text(
                    str(com.aimobix.plus.R.string.settings_view_logs),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showAppsDialog) {
        AppsDialog(
            repository = repository,
            settings = settings,
            apps = viewModel.launchableApps.collectAsState().value,
            onDismiss = { showAppsDialog = false }
        )
    }
}

@Composable
private fun AppsDialog(
    repository: SettingsRepository,
    settings: UiSettings,
    apps: List<AppItem>,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val selected = remember(settings.excludedApps) { settings.excludedApps.toMutableSet() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str(com.aimobix.plus.R.string.apps_pick)) },
        text = {
            Column(Modifier.height(360.dp)) {
                apps.forEach { app ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (selected.contains(app.packageName)) selected.remove(app.packageName)
                                else selected.add(app.packageName)
                                scope.launch { repository.setExcludedApps(selected.toSet()) }
                            }
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = selected.contains(app.packageName),
                            onCheckedChange = { checked ->
                                if (checked) selected.add(app.packageName) else selected.remove(app.packageName)
                                scope.launch { repository.setExcludedApps(selected.toSet()) }
                            }
                        )
                        Text(app.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(str(com.aimobix.plus.R.string.common_ok)) }
        }
    )
}

@Composable
private fun dnsPresetLabel(key: String): String = when (key) {
    "cloudflare" -> str(com.aimobix.plus.R.string.dns_preset_cloudflare)
    "google" -> str(com.aimobix.plus.R.string.dns_preset_google)
    "adguard" -> str(com.aimobix.plus.R.string.dns_preset_adguard)
    "opendns" -> str(com.aimobix.plus.R.string.dns_preset_opendns)
    "shecan" -> str(com.aimobix.plus.R.string.dns_preset_shecan)
    "radar" -> str(com.aimobix.plus.R.string.dns_preset_radar)
    else -> key
}

private fun isValidIp(value: String): Boolean {
    val parts = value.split(".")
    if (parts.size != 4) return false
    return parts.all {
        val n = it.toIntOrNull() ?: return false
        n in 0..255
    }
}
