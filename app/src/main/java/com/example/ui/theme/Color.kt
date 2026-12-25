package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class PourlyColors(
    val isDark: Boolean,
    val canvas: Color,
    val stageBg: Color,
    val stageBgBottom: Color,
    val surface: Color,
    val elevated: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val accentPrimary: Color,
    val accentPrimaryHover: Color,
    val onAccentPrimary: Color,
    val accentCoral: Color,
    val success: Color,
    val danger: Color,
    val borderSubtle: Color,
    val glassRim: Color,
    val glowA: Color,
    val glowB: Color,
    val gridLine: Color
)

val DarkPourlyColors = PourlyColors(
    isDark = true,
    canvas = Color(0xFF0A1628),
    stageBg = Color(0xFF0A192F),
    stageBgBottom = Color(0xFF071122),
    surface = Color(0xFF12233E),
    elevated = Color(0xFF1B3154),
    inkPrimary = Color(0xFFF2F7FF),
    inkSecondary = Color(0xFF9EB5D6),
    accentPrimary = Color(0xFF3A94FF),
    accentPrimaryHover = Color(0xFF5CA8FF),
    onAccentPrimary = Color(0xFFFFFFFF),
    accentCoral = Color(0xFFFF8A75),
    success = Color(0xFF2FD4A0),
    danger = Color(0xFFF27285),
    borderSubtle = Color(0xFF27426B),
    glassRim = Color(0x99C2DCFF),
    glowA = Color(0x2A3A94FF),
    glowB = Color(0x1E26C9D9),
    gridLine = Color(0x2268A6E8)
)

val LightPourlyColors = PourlyColors(
    isDark = false,
    canvas = Color(0xFFE7F2FC),
    stageBg = Color(0xFFF3F9FF),
    stageBgBottom = Color(0xFFD6E9FA),
    surface = Color(0xFFFFFFFF),
    elevated = Color(0xFFE4F0FB),
    inkPrimary = Color(0xFF133159),
    inkSecondary = Color(0xFF3D5D85),
    accentPrimary = Color(0xFF1E78EC),
    accentPrimaryHover = Color(0xFF1360C7),
    onAccentPrimary = Color(0xFFFFFFFF),
    accentCoral = Color(0xFFE05A3A),
    success = Color(0xFF16A074),
    danger = Color(0xFFD13C51),
    borderSubtle = Color(0xFFC2DAF0),
    glassRim = Color(0xCC3C6FA1),
    glowA = Color(0x2278BEF5),
    glowB = Color(0x1C5BAEE8),
    gridLine = Color(0x2467A4D8)
)
