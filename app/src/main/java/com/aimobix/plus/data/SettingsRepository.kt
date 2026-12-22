package com.aimobix.plus.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "aimobix_settings")

/** User-facing settings persisted with DataStore (no sensitive data here). */
data class UiSettings(
    val dnsPreset: String = "cloudflare",
    val customDns: String = "",
    val adblock: Boolean = true,
    val excludedApps: Set<String> = emptySet(),
    val showIpInNotification: Boolean = false,
    val language: String = "system",   // system | fa | en
    val themeMode: String = "system",  // system | dark | light
    val accentColor: String = "blue"
) {
    /** Resolved upstream DNS address (custom value wins when present). */
    fun resolvedDns(): String =
        if (dnsPreset == "custom" && customDns.isNotBlank()) customDns
        else DnsPresets.byKey(dnsPreset)?.primary ?: "1.1.1.1"
}

/** Well-known public DNS presets (official public resolvers). */
object DnsPresets {
    val all = listOf(
        Preset("cloudflare", "1.1.1.1", "1.0.0.1"),
        Preset("google", "8.8.8.8", "8.8.4.4"),
        Preset("adguard", "94.140.14.14", "94.140.15.15"),
        Preset("opendns", "208.67.222.222", "208.67.220.220"),
        Preset("shecan", "178.22.122.100", "185.51.200.2"),
        Preset("radar", "10.202.10.10", "10.202.10.11")
    )

    fun byKey(key: String): Preset? = all.firstOrNull { it.key == key }

    data class Preset(val key: String, val primary: String, val secondary: String?)
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DNS_PRESET = stringPreferencesKey("dns_preset")
        val CUSTOM_DNS = stringPreferencesKey("custom_dns")
        val ADBLOCK = booleanPreferencesKey("adblock")
        val EXCLUDED_APPS = stringSetPreferencesKey("excluded_apps")
        val SHOW_IP_NOTIF = booleanPreferencesKey("show_ip_notif")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_color")
    }

    val settings: Flow<UiSettings> = context.dataStore.data.map { p ->
        UiSettings(
            dnsPreset = p[Keys.DNS_PRESET] ?: "cloudflare",
            customDns = p[Keys.CUSTOM_DNS] ?: "",
            adblock = p[Keys.ADBLOCK] ?: true,
            excludedApps = p[Keys.EXCLUDED_APPS] ?: emptySet(),
            showIpInNotification = p[Keys.SHOW_IP_NOTIF] ?: false,
            language = p[Keys.LANGUAGE] ?: "system",
            themeMode = p[Keys.THEME_MODE] ?: "system",
            accentColor = p[Keys.ACCENT] ?: "blue"
        )
    }

    suspend fun setDnsPreset(key: String) {
        context.dataStore.edit { it[Keys.DNS_PRESET] = key }
    }

    suspend fun setCustomDns(ip: String) {
        context.dataStore.edit {
            it[Keys.DNS_PRESET] = "custom"
            it[Keys.CUSTOM_DNS] = ip
        }
    }

    suspend fun setAdblock(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ADBLOCK] = enabled }
    }

    suspend fun setExcludedApps(packages: Set<String>) {
        context.dataStore.edit { it[Keys.EXCLUDED_APPS] = packages }
    }

    suspend fun setShowIpInNotification(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_IP_NOTIF] = enabled }
    }

    suspend fun setLanguage(language: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setAccentColor(color: String) {
        context.dataStore.edit { it[Keys.ACCENT] = color }
    }
}
