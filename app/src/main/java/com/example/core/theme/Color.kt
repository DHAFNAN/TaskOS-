package com.example.core.theme

import androidx.compose.ui.graphics.Color

// Brand Core Palette
val Navy950 = Color(0xFF0B1120)
val Navy900 = Color(0xFF0F172A)
val Navy850 = Color(0xFF152036)
val Navy800 = Color(0xFF1E293B)
val Navy700 = Color(0xFF334155)

val Slate50 = Color(0xFFF8FAFC)
val Slate100 = Color(0xFFF1F5F9)
val Slate200 = Color(0xFFE2E8F0)
val Slate300 = Color(0xFFCBD5E1)
val Slate400 = Color(0xFF94A3B8)
val Slate500 = Color(0xFF64748B)
val Slate600 = Color(0xFF475569)

// Primary: Electric Cobalt
val CobaltLight = Color(0xFF2B4CE0)
val CobaltContainerLight = Color(0xFFDCE3FF)
val OnCobaltContainerLight = Color(0xFF001453)

val CobaltDark = Color(0xFF8AA4FF)
val CobaltContainerDark = Color(0xFF1A3399)
val OnCobaltContainerDark = Color(0xFFDCE3FF)

// Secondary: Momentum Mint / Teal
val TealLight = Color(0xFF0D9488)
val TealContainerLight = Color(0xFFCCFBF1)
val OnTealContainerLight = Color(0xFF042F2E)

val TealDark = Color(0xFF2DD4BF)
val TealContainerDark = Color(0xFF115E59)
val OnTealContainerDark = Color(0xFFCCFBF1)

// Tertiary: Achievement Amber
val AmberLight = Color(0xFFB45309)
val AmberContainerLight = Color(0xFFFEF3C7)
val OnAmberContainerLight = Color(0xFF451A03)

val AmberDark = Color(0xFFFBBF24)
val AmberContainerDark = Color(0xFF78350F)
val OnAmberContainerDark = Color(0xFFFEF3C7)

// Semantic Status
val ErrorLight = Color(0xFFDC2626)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF7F1D1D)

val ErrorDark = Color(0xFFF87171)
val ErrorContainerDark = Color(0xFF7F1D1D)
val OnErrorContainerDark = Color(0xFFFEE2E2)

// Category Accent Swatches (stored as ARGB Long in local DB)
object CategoryPalette {
    val swatches: List<Pair<String, Long>> = listOf(
        "Cobalt" to 0xFF2B4CE0L,
        "Teal" to 0xFF0D9488L,
        "Amber" to 0xFFB45309L,
        "Crimson" to 0xFFDC2626L,
        "Indigo" to 0xFF4F46E5L,
        "Emerald" to 0xFF059669L,
        "Plum" to 0xFF9333EAL,
        "Slate" to 0xFF475569L,
    )
}

