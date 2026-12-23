package com.hwt.event.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * BoardUI design tokens, mirrored from the BoardUI React design system
 * (https://www.boardui.com): white canvas, #F7F7F7 soft panels, #EBEBEB hairlines,
 * #3392FF accent and a teal/purple/pink chart palette.
 */
internal object BoardUi {
    // Light neutrals
    val White = Color(0xFFFFFFFF)
    val Paper = Color(0xFFF7F7F7)
    val PaperDeep = Color(0xFFF2F2F2)
    val Hairline = Color(0xFFEBEBEB)
    val Ink = Color(0xFF0A0A0A)
    val InkSecondary = Color(0xFF6E6E6E)
    val InkTertiary = Color(0xFF9A9A9A)

    // Dark neutrals
    val Night = Color(0xFF0A0A0A)
    val NightSurface = Color(0xFF121212)
    val NightPanel = Color(0xFF1C1C1C)
    val NightHairline = Color(0xFF2A2A2A)
    val NightInk = Color(0xFFF5F5F5)
    val NightInkSecondary = Color(0xFFA1A1A1)

    // Accent + chart palette
    val Blue = Color(0xFF3392FF)
    val Purple = Color(0xFF7C5CFF)
    val Pink = Color(0xFFF4509A)
    val Red = Color(0xFFF0435A)
    val Orange = Color(0xFFF59E0B)
    val Green = Color(0xFF22B573)
    val Teal = Color(0xFF12C9C0)
    val TealBright = Color(0xFF12D6C4)
    val Error = Color(0xFFE5484D)
    val ErrorDark = Color(0xFFFF6369)
}
