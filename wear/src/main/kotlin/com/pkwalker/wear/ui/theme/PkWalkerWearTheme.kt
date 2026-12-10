package com.pkwalker.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme
import com.pkwalker.shared.model.DisplayTheme

data class WalkerPalette(
    val background: Color,
    val surface: Color,
    val lcdScreen: Color,
    val lcdText: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color,
    val border: Color
)

object PkWalkerPalettes {
    val LcdMonochrome = WalkerPalette(
        background = Color(0xFF9BBC0F),
        surface = Color(0xFF8BAC0F),
        lcdScreen = Color(0xFF9BBC0F),
        lcdText = Color(0xFF0F380F),
        primaryText = Color(0xFF0F380F),
        secondaryText = Color(0xFF306230),
        accent = Color(0xFF0F380F),
        border = Color(0xFF0F380F)
    )

    val FullColor = WalkerPalette(
        background = Color(0xFF1A1E24),
        surface = Color(0xFF282F38),
        lcdScreen = Color(0xFFD0D4C2), // Photo-3 matte sage LCD window
        lcdText = Color(0xFF1B1F1B),
        primaryText = Color(0xFFF5F7FA),
        secondaryText = Color(0xFFB0BEC5),
        accent = Color(0xFFE53935),
        border = Color(0xFF1F2421)
    )

    val Ambient = WalkerPalette(
        background = Color(0xFF000000),
        surface = Color(0xFF000000),
        lcdScreen = Color(0xFF000000),
        lcdText = Color(0xFFE0F8D0),
        primaryText = Color(0xFFE0F8D0),
        secondaryText = Color(0xFF90A4AE),
        accent = Color(0xFFA5D6A7),
        border = Color(0xFF455A64)
    )

    fun forTheme(theme: DisplayTheme, isAmbient: Boolean): WalkerPalette = when {
        isAmbient -> Ambient
        theme == DisplayTheme.LCD_MONOCHROME -> LcdMonochrome
        else -> FullColor
    }
}

@Composable
fun PkWalkerWearTheme(
    theme: DisplayTheme,
    isAmbient: Boolean,
    content: @Composable () -> Unit
) {
    val palette = PkWalkerPalettes.forTheme(theme, isAmbient)
    val wearColors = Colors(
        primary = palette.accent,
        primaryVariant = palette.border,
        secondary = palette.secondaryText,
        background = palette.background,
        surface = palette.surface,
        onPrimary = if (theme == DisplayTheme.LCD_MONOCHROME && !isAmbient) Color(0xFF9BBC0F) else Color.White,
        onBackground = palette.primaryText,
        onSurface = palette.primaryText
    )
    MaterialTheme(colors = wearColors, content = content)
}
