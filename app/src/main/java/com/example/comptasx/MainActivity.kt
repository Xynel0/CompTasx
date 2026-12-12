package com.example.comptasx

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.example.comptasx.navigation.AppNavigation
import com.example.comptasx.ui.theme.CompTasxTheme
import com.example.comptasx.ui.theme.ThemeMode

// FragmentActivity (e não ComponentActivity) porque o BiometricPrompt exige isso.
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var themeMode by rememberSaveable { mutableStateOf(ThemeMode.SYSTEM) }
            CompTasxTheme(themeMode = themeMode) {
                AppNavigation(
                    themeMode = themeMode,
                    onThemeChange = { themeMode = it }
                )
            }
        }
    }
}