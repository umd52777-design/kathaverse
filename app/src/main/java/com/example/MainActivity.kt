package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.auth.configureAppCheck
import com.example.data.ThemePreferences
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.KathaVerseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check silently in the background for Firebase AI Logic (no login/UI popup)
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val themePrefs = ThemePreferences(this)

        setContent {
            var themeMode by remember { mutableStateOf(themePrefs.loadThemeMode()) }
            KathaVerseTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    HomeScreen(
                        themeMode = themeMode,
                        onThemeModeChange = { next ->
                            themeMode = next
                            themePrefs.saveThemeMode(next)
                        },
                    )
                }
            }
        }
    }
}
