package com.hwt.event

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.hwt.event.data.EventStore
import com.hwt.event.data.UpdatePush
import com.hwt.event.ui.EventApp
import com.hwt.event.ui.theme.EventPalette
import com.hwt.event.ui.theme.EventTheme
import com.hwt.event.ui.theme.EventThemeMode

class MainActivity : ComponentActivity() {
    private val eventStore by lazy { EventStore(applicationContext) }
    private val updatePromptSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        intent?.let { current ->
            if (current.getBooleanExtra(UpdatePush.EXTRA_OPEN_UPDATE, false)) {
                current.removeExtra(UpdatePush.EXTRA_OPEN_UPDATE)
                updatePromptSignal.intValue++
            }
        }
        val preferences = getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE)
        setContent {
            var palette by remember {
                mutableStateOf(EventPalette.fromPreference(preferences.getString(PALETTE_KEY, null)))
            }
            var themeMode by remember {
                mutableStateOf(EventThemeMode.fromPreference(preferences.getString(THEME_MODE_KEY, null)))
            }
            val darkTheme = when (themeMode) {
                EventThemeMode.SYSTEM -> isSystemInDarkTheme()
                EventThemeMode.LIGHT -> false
                EventThemeMode.DARK -> true
            }
            // Keep status/navigation bar icon contrast in sync with the in-app theme choice,
            // including when it overrides the system dark-mode setting.
            SideEffect {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }
            EventTheme(darkTheme = darkTheme, palette = palette) {
                EventApp(
                    store = eventStore,
                    selectedPalette = palette,
                    onPaletteChange = { selected ->
                        palette = selected
                        preferences.edit().putString(PALETTE_KEY, selected.preferenceValue).apply()
                    },
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        themeMode = mode
                        preferences.edit().putString(THEME_MODE_KEY, mode.preferenceValue).apply()
                    },
                    updatePromptSignal = updatePromptSignal.intValue
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(UpdatePush.EXTRA_OPEN_UPDATE, false)) {
            intent.removeExtra(UpdatePush.EXTRA_OPEN_UPDATE)
            updatePromptSignal.intValue++
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "event_preferences"
        const val PALETTE_KEY = "theme_palette"
        const val THEME_MODE_KEY = "theme_mode"
    }
}
