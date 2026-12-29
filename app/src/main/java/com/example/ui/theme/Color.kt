package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.data.model.ThemeId

// Core Brand Accents
val RosePrimary = Color(0xFFE11D48)
val RoseBright = Color(0xFFF43F5E)
val RoseSoft = Color(0xFFFB7185)
val OrangeWarm = Color(0xFFF97316)
val AmberTimer = Color(0xFFFBBF24)
val CyanGlow = Color(0xFF38BDF8)
val CyanBright = Color(0xFF67E8F9)
val PurpleGlow = Color(0xFFA855F7)
val FuchsiaGlow = Color(0xFFD946EF)
val EmeraldAccent = Color(0xFF10B981)
val EmeraldBright = Color(0xFF34D399)
val TerracottaAccent = Color(0xFFD96B43)
val TerracottaBright = Color(0xFFF29572)

@Immutable
data class MyTubePalette(
    val themeId: ThemeId,
    val isLight: Boolean,
    val bgGradient: List<Color>,
    val headerBg: Color,
    val cardBg: Color,
    val cardHighlightTop: Color,
    val cardBorder: Color,
    val inputBg: Color,
    val inputBorder: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val accentBg: Color,
    val accentOnBg: Color,
    val accentBorder: Color,
    val accentText: Color,
    val activeItemBg: Color,
    val activeItemBorder: Color,
    val swatchColors: List<Color>,
    val modalBg: Color,
    val toastBg: Color
)

fun paletteForTheme(themeId: ThemeId): MyTubePalette = when (themeId) {
    ThemeId.DEFAULT -> MyTubePalette(
        themeId = ThemeId.DEFAULT,
        isLight = false,
        bgGradient = listOf(Color(0xFF0F0F0F), Color(0xFF0F0F0F)),
        headerBg = Color(0xF50F0F0F),
        cardBg = Color(0xFF212121),
        cardHighlightTop = Color(0x14FFFFFF),
        cardBorder = Color(0xFF2F2F2F),
        inputBg = Color(0xFF222222),
        inputBorder = Color(0xFF3A3A3A),
        textPrimary = Color(0xFFF1F1F1),
        textMuted = Color(0xFFAAAAAA),
        accentBg = Color(0xFFFF0033),
        accentOnBg = Color.White,
        accentBorder = Color.Transparent,
        accentText = Color(0xFFFF4E45),
        activeItemBg = Color(0xFF272727),
        activeItemBorder = Color(0xFFFF0033),
        swatchColors = listOf(Color(0xFF0F0F0F), Color(0xFFFF0033)),
        modalBg = Color(0xFF1A1A1A),
        toastBg = Color(0xF2282828)
    )

    ThemeId.TERRACOTTA -> MyTubePalette(
        themeId = ThemeId.TERRACOTTA,
        isLight = false,
        bgGradient = listOf(Color(0xFF24130D), Color(0xFF3B1E13), Color(0xFF1C0F0A)),
        headerBg = Color(0xE824130D),
        cardBg = Color(0xD92F1810),
        cardHighlightTop = Color(0x18F29572),
        cardBorder = Color(0x996E3A26),
        inputBg = Color(0xE61E0F0A),
        inputBorder = Color(0xFF7D432C),
        textPrimary = Color(0xFFFFF3EB),
        textMuted = Color(0xFFD9A892),
        accentBg = TerracottaAccent,
        accentOnBg = Color.White,
        accentBorder = Color.Transparent,
        accentText = TerracottaBright,
        activeItemBg = Color(0x33D96B43),
        activeItemBorder = TerracottaAccent,
        swatchColors = listOf(Color(0xFF5C2817), TerracottaAccent),
        modalBg = Color(0xF72A150E),
        toastBg = Color(0xF224130D)
    )

    ThemeId.LIQUID_GLASS -> MyTubePalette(
        themeId = ThemeId.LIQUID_GLASS,
        isLight = false,
        bgGradient = listOf(Color(0xFF090D1F), Color(0xFF151936), Color(0xFF0E1228)),
        headerBg = Color(0xCC0A0C18),
        cardBg = Color(0x1EFFFFFF),
        cardHighlightTop = Color(0x52FFFFFF),
        cardBorder = Color(0x40FFFFFF),
        inputBg = Color(0x45000000),
        inputBorder = Color(0x4DFFFFFF),
        textPrimary = Color.White,
        textMuted = Color(0xC2FFFFFF),
        accentBg = Color(0x40FFFFFF),
        accentOnBg = Color.White,
        accentBorder = Color(0x59FFFFFF),
        accentText = Color(0xFFA5F3FC),
        activeItemBg = Color(0x30F43F5E),
        activeItemBorder = RoseBright,
        swatchColors = listOf(CyanGlow, PurpleGlow, RoseBright),
        modalBg = Color(0xEB12162A),
        toastBg = Color(0xEB12162A)
    )

    ThemeId.EMERALD -> MyTubePalette(
        themeId = ThemeId.EMERALD,
        isLight = false,
        bgGradient = listOf(Color(0xFF061B17), Color(0xFF0D2E27), Color(0xFF041310)),
        headerBg = Color(0xE8051713),
        cardBg = Color(0xD90B2520),
        cardHighlightTop = Color(0x1A34D399),
        cardBorder = Color(0x99065F46),
        inputBg = Color(0xE6061814),
        inputBorder = Color(0xB3047857),
        textPrimary = Color(0xFFECFDF5),
        textMuted = Color(0xBF6EE7B7),
        accentBg = Color(0xFF059669),
        accentOnBg = Color.White,
        accentBorder = Color.Transparent,
        accentText = EmeraldBright,
        activeItemBg = Color(0x3010B981),
        activeItemBorder = EmeraldAccent,
        swatchColors = listOf(Color(0xFF064E3B), EmeraldAccent),
        modalBg = Color(0xF708211C),
        toastBg = Color(0xF2061B17)
    )

    ThemeId.LIGHT -> MyTubePalette(
        themeId = ThemeId.LIGHT,
        isLight = true,
        bgGradient = listOf(Color(0xFFFFFFFF), Color(0xFFFFFFFF)),
        headerBg = Color(0xF5FFFFFF),
        cardBg = Color(0xFFF2F2F2),
        cardHighlightTop = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFE5E5E5),
        inputBg = Color(0xFFF2F2F2),
        inputBorder = Color(0xFFD9D9D9),
        textPrimary = Color(0xFF0F0F0F),
        textMuted = Color(0xFF606060),
        accentBg = Color(0xFFFF0033),
        accentOnBg = Color.White,
        accentBorder = Color.Transparent,
        accentText = Color(0xFFCC0000),
        activeItemBg = Color(0x1AFF0033),
        activeItemBorder = Color(0xFFFF0033),
        swatchColors = listOf(Color(0xFFFFFFFF), Color(0xFFE5E5E5)),
        modalBg = Color(0xFFFFFFFF),
        toastBg = Color(0xF20F0F0F)
    )
}
