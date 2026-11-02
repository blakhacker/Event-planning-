package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Refined Monochrome Architectural Palette (Pure Black, Ink, Warm Paper White & Neutral Graphite)
// Zero neon or sci-fi colors — classic architectural studio elegance.

val MonoBlack = Color(0xFF0A0A0B)
val MonoObsidian = Color(0xFF121214)
val MonoCharcoal = Color(0xFF1B1B1F)
val MonoGraphite = Color(0xFF26262B)
val MonoBorderDark = Color(0xFF323238)

val MonoPureWhite = Color(0xFFFFFFFF)
val MonoPaper = Color(0xFFF7F7F8)
val MonoStone = Color(0xFFEFEFF1)
val MonoPebble = Color(0xFFE4E4E7)
val MonoBorderLight = Color(0xFFD6D6DC)

val MonoInk = Color(0xFF111113)
val MonoSlateDark = Color(0xFF52525B)
val MonoSlateLight = Color(0xFFA1A1AA)
val MonoMuted = Color(0xFF71717A)

// Subtle Architectural Drafting Status Tones (understated, editorial)
val DraftCrimson = Color(0xFFB91C1C)
val DraftCrimsonLight = Color(0xFFFEE2E2)
val DraftCrimsonDarkBg = Color(0xFF3B1215)

@Immutable
data class CadExtendedColors(
    val canvasBackground: Color,
    val canvasOutsideVenue: Color,
    val gridMinor: Color,
    val gridMajor: Color,
    val venueBorder: Color,
    val trussStroke: Color,
    val trussFill: Color,
    val pillarStroke: Color,
    val stageStroke: Color,
    val stageFill: Color,
    val decorStroke: Color,
    val selectionGlow: Color,
    val selectionBadgeBg: Color,
    val selectionBadgeText: Color,
    val snapHighlight: Color,
    val measureLine: Color,
    val outOfBoundsStroke: Color
)

// Crisp Ink-on-Vellum Architectural Drafting Sheet (Light Monochrome)
val LightMonochromeCadColors = CadExtendedColors(
    canvasBackground = Color(0xFFFCFCFD),
    canvasOutsideVenue = Color(0xFFECECEF),
    gridMinor = Color(0xFFEDEDEF),
    gridMajor = Color(0xFFD8D8DE),
    venueBorder = Color(0xFF111113),
    trussStroke = Color(0xFF18181B),
    trussFill = Color(0x1418181B),
    pillarStroke = Color(0xFF09090B),
    stageStroke = Color(0xFF3F3F46),
    stageFill = Color(0x123F3F46),
    decorStroke = Color(0xFF52525B),
    selectionGlow = Color(0xFF09090B),
    selectionBadgeBg = Color(0xF2111113),
    selectionBadgeText = Color(0xFFFFFFFF),
    snapHighlight = Color(0xFF111113),
    measureLine = Color(0xFF27272A),
    outOfBoundsStroke = Color(0xFFB91C1C)
)

// Matte Charcoal-and-Chalk Architectural Drafting Sheet (Dark Monochrome)
val DarkMonochromeCadColors = CadExtendedColors(
    canvasBackground = Color(0xFF111113),
    canvasOutsideVenue = Color(0xFF09090B),
    gridMinor = Color(0xFF1D1D21),
    gridMajor = Color(0xFF2B2B31),
    venueBorder = Color(0xFFF4F4F5),
    trussStroke = Color(0xFFE4E4E7),
    trussFill = Color(0x1FFFFFFF),
    pillarStroke = Color(0xFFFFFFFF),
    stageStroke = Color(0xFFA1A1AA),
    stageFill = Color(0x1AA1A1AA),
    decorStroke = Color(0xFFD4D4D8),
    selectionGlow = Color(0xFFFFFFFF),
    selectionBadgeBg = Color(0xF2FFFFFF),
    selectionBadgeText = Color(0xFF0A0A0B),
    snapHighlight = Color(0xFFFFFFFF),
    measureLine = Color(0xFFE4E4E7),
    outOfBoundsStroke = Color(0xFFF87171)
)

val LocalCadColors = staticCompositionLocalOf { LightMonochromeCadColors }
