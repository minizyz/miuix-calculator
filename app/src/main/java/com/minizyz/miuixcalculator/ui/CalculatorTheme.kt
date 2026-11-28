package com.minizyz.miuixcalculator.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * 计算器主题：根据 [darkTheme] 在 Miuix 浅色 / 深色配色方案之间切换。
 */
@Composable
fun CalculatorTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val controller = remember(darkTheme) {
        ThemeController(
            if (darkTheme) ColorSchemeMode.Dark else ColorSchemeMode.Light,
        )
    }
    MiuixTheme(controller = controller, content = content)
}
