package com.minizyz.miuixcalculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.minizyz.miuixcalculator.ui.CalculatorScreen
import com.minizyz.miuixcalculator.ui.CalculatorTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

        setContent {
            val systemDark = isSystemInDarkTheme()
            var darkTheme by remember {
                mutableStateOf(prefs.getBoolean(KEY_DARK, systemDark))
            }

            CalculatorTheme(darkTheme = darkTheme) {
                CalculatorScreen(
                    darkTheme = darkTheme,
                    onToggleDarkTheme = {
                        darkTheme = !darkTheme
                        prefs.edit().putBoolean(KEY_DARK, darkTheme).apply()
                    },
                )
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "calculator_prefs"
        private const val KEY_DARK = "dark_theme"
    }
}
