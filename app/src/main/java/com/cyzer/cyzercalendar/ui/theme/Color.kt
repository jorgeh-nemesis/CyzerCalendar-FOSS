package com.cyzer.cyzercalendar.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Cyzer Calendar's "obsidian" slice of the suite palette.
 *
 * Identical accent and neutral ramp to Cyzer Notes / Pass / Gen so the three apps
 * read as one family. Calendar-specific semantics (warnings, live time marker)
 * live here too — no hex literals belong anywhere else.
 */
object CyzerColors {
    val Background       = Color(0xFF0A0A0C) // deep obsidian canvas
    val Surface          = Color(0xFF121215) // sheets, inputs
    val SurfaceElevated  = Color(0xFF19191D) // cards, grids, drawer panels
    val SurfaceHighlight = Color(0xFF222227) // pressed states, active chips
    val Outline          = Color(0xFF2B2B31) // hairline borders
    val OutlineStrong    = Color(0xFF5A5A64) // form-control boundaries

    val Accent           = Color(0xFF2EFC54) // suite parity
    val AccentSoft       = Color(0x1F2EFC54) // selected wash, glow
    val AccentBorder     = Color(0x502EFC54)

    val TextPrimary      = Color(0xFFF5F5F7) // soft white, avoids OLED halation
    val TextSecondary    = Color(0xFFB4B4BE)
    val TextMuted        = Color(0xFF8E8E98)

    val Warning          = Color(0xFFFFC857)
    val WarningSoft      = Color(0x1AFFC857)
    val Danger           = Color(0xFFFF6B6B)
    val DangerSoft       = Color(0x1FFF6B6B)

    /** Live "now" marker — deliberately distinct from the accent and event palette. */
    val NowLine          = Color(0xFFFF5C7A)
}

/** Default colour for newly seeded/preset calendars. Stored as packed ARGB. */
const val DefaultEventColor: Long = 0xFF2EFC54L

/** Colour swatches offered when creating or editing a calendar. ARGB packed. */
val CalendarPresetColors: List<Long> = listOf(
    0xFF2EFC54L, // accent green
    0xFFFFAA00L, // amber
    0xFF00FFFFL, // cyan
    0xFFFF00FFL, // magenta
    0xFF3366FFL, // blue
    0xFFFF3333L, // red
    0xFF9933FFL, // purple
    0xFFE2E2E6L  // white
)

// ── Legacy aliases ───────────────────────────────────────────────────────────
// Screens still reference the old flat token names. Keeping these aliases lets the
// palette migrate screen by screen without a build-breaking rename.

val BackgroundCanvas: Color get() = CyzerColors.Background
val SurfaceContainer: Color get() = CyzerColors.SurfaceElevated
val StructuralBorder: Color get() = CyzerColors.Outline

val TextPrimary: Color get() = CyzerColors.TextPrimary
val TextSecondary: Color get() = CyzerColors.TextSecondary

val AccentGreen: Color get() = CyzerColors.Accent
val AccentAmber: Color get() = CyzerColors.Warning
val AccentDanger: Color get() = CyzerColors.Danger

val NeonTimeLine: Color get() = CyzerColors.NowLine
