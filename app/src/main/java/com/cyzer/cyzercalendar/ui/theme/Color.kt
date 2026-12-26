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

    // Cyzer brand palette (Identidade Visual v3): Signal is the accent,
    // Growth is the slightly deeper companion.
    val Accent           = Color(0xFF00CF6A)
    val AccentSoft       = Color(0x1F00CF6A) // selected wash, glow
    val AccentBorder     = Color(0x5000CF6A)
    val AccentTrack      = Color(0x3000CF6A)
    val Growth           = Color(0xFF06B051)

    val TextPrimary      = Color(0xFFF5F5F7) // soft white, avoids OLED halation
    val TextSecondary    = Color(0xFFB4B4BE)
    val TextMuted        = Color(0xFF8E8E98)

    val Warning          = Color(0xFFFFC857)
    val WarningSoft      = Color(0x1AFFC857)
    val Danger           = Color(0xFFFF6B6B)
    val DangerSoft       = Color(0x1FFF6B6B)

    /** Live "now" marker — deliberately distinct from the accent and event palette. */
    val NowLine          = Color(0xFFFF5C7A)

    // Dark glass tokens shared with Pass / Gen / Notes, tuned for the obsidian canvas.
    // Blurred variants are used when real backdrop blur is live (Android 12+); older
    // devices get flat solid surfaces instead.
    val GlassCardFill          = Color(0xD00D0D10)
    // Airier card fill for surfaces that sit directly on the ambient canvas (Settings):
    // lets the faint signal glow bleed through so the sheen and hairline read as glass.
    val GlassCardFillAiry      = Color(0xA60D0D10)
    val GlassCardSelected      = Color(0xCF121E18)
    val GlassSheetFill         = Color(0xD80C0C0F)
    val GlassCardFillBlurred   = Color(0x990A0A0D)
    val GlassSheetFillBlurred  = Color(0xA809090B)
    val GlassHighlight         = Color(0x33FFFFFF)
    // Secondary translucent layers for controls nested inside a glass surface.
    val GlassLayerFill         = Color(0x12FFFFFF)
    val GlassLayerBorder       = Color(0x1FFFFFFF)
    val AmbientGlow            = Color(0x1A00CF6A)
    val AmbientGlowSoft        = Color(0x0F00CF6A)
    // Lock-screen blooms: slightly denser than the ambient glows so the Haze blur on
    // the unlock card has a visible frosted edge to diffuse.
    val LockBloomPrimary       = Color(0x3800CF6A)
    val LockBloomPrimarySoft   = Color(0x1A00CF6A)
    val LockBloomSecondary     = Color(0x2E06B051)
    val LockBloomSecondarySoft = Color(0x1406B051)
}

/** Default colour for newly seeded/preset calendars. Stored as packed ARGB. */
const val DefaultEventColor: Long = 0xFF00CF6AL

/** Colour swatches offered when creating or editing a calendar. ARGB packed. */
val CalendarPresetColors: List<Long> = listOf(
    0xFF00CF6AL, // signal green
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
