package com.aimobix.plus

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import com.aimobix.plus.data.SettingsRepository
import com.aimobix.plus.ui.AppRoot
import com.aimobix.plus.ui.theme.AimobixTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        settingsRepository = SettingsRepository(this)
        // Apply the persisted per-app language before composing (Android 13+
        // uses the system per-app locales, older versions go through AppCompat).
        lifecycleScope.launch {
            val language = settingsRepository.settings.first().language
            val locales = when (language) {
                "fa" -> LocaleListCompat.forLanguageTags("fa")
                "en" -> LocaleListCompat.forLanguageTags("en")
                else -> LocaleListCompat.getEmptyLocaleList()
            }
            if (AppCompatDelegate.getApplicationLocales() != locales) {
                AppCompatDelegate.setApplicationLocales(locales)
            }
        }

        super.onCreate(savedInstanceState)
        setContent {
            val settings by settingsRepository.settings.collectAsState(initial = com.aimobix.plus.data.UiSettings())
            AimobixTheme(themeMode = settings.themeMode, accentKey = settings.accentColor) {
                AppRoot()
            }
        }
    }
}
