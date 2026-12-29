package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.model.ThemeId

val LocalMyTubePalette = staticCompositionLocalOf {
    paletteForTheme(ThemeId.DEFAULT)
}

@Composable
fun MyTubeTheme(
    themeId: ThemeId = ThemeId.DEFAULT,
    content: @Composable () -> Unit
) {
    val palette = paletteForTheme(themeId)
    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accentBg,
            onPrimary = palette.accentOnBg,
            secondary = palette.accentText,
            background = palette.bgGradient.first(),
            onBackground = palette.textPrimary,
            surface = palette.cardBg,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.inputBg,
            onSurfaceVariant = palette.textMuted,
            outline = palette.cardBorder
        )
    } else {
        darkColorScheme(
            primary = if (themeId == ThemeId.LIQUID_GLASS) RoseBright else palette.accentBg,
            onPrimary = palette.accentOnBg,
            secondary = palette.accentText,
            background = palette.bgGradient.first(),
            onBackground = palette.textPrimary,
            surface = palette.cardBg,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.inputBg,
            onSurfaceVariant = palette.textMuted,
            outline = palette.cardBorder
        )
    }

    CompositionLocalProvider(LocalMyTubePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MyTubeTypography,
            content = content
        )
    }
}
