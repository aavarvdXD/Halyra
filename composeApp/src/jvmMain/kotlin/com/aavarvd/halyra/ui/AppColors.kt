package com.aavarvd.halyra.ui

import androidx.compose.material.MaterialTheme
import androidx.compose.material.darkColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.aavarvd.halyra.explorer.Theme

object AppColors {
    val Background = Theme.bg
    val Panel = Theme.panel
    val Divider = Theme.border
    val Text = Theme.text
    val TextDim = Theme.textDim
    val TextFaint = Theme.textFaint
    val LineNumberBackground = Theme.panel
    val LineNumber = Theme.textFaint
    val TerminalBackground = Theme.bg
    val TerminalText = Theme.text
    val Accent = Theme.accent
    val AccentText = Theme.accentText
    val Selection = Theme.selection
    val SelectionHandle = Theme.accentText
    val SelectionBackground = Theme.selection.copy(alpha = 0.4f)
    val Hover = Theme.hover
    val HoverStrong = Theme.hoverStrong
    val Danger = Theme.danger
    val ScrollIdle = Theme.scrollIdle
    val ScrollHover = Theme.scrollHover
    val Cursor = Theme.text
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = darkColors(
            primary = AppColors.Accent,
            primaryVariant = AppColors.AccentText,
            secondary = AppColors.Accent,
            secondaryVariant = AppColors.AccentText,
            background = AppColors.Background,
            surface = AppColors.Panel,
            error = AppColors.Danger,
            onPrimary = Color.White,
            onSecondary = Color.White,
            onBackground = AppColors.Text,
            onSurface = AppColors.Text,
            onError = Color.White,
        ),
        content = content,
    )
}
