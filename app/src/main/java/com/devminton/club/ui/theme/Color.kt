package com.devminton.club.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

// Tokens from the Stitch design system "Devminton Dynamic Athletic"
val Canvas = Color(0xFF10141A)
val SurfaceLowest = Color(0xFF0A0E14)
val SurfaceLow = Color(0xFF181C22)
val SurfaceContainer = Color(0xFF1C2026)
val SurfaceHigh = Color(0xFF262A31)
val SurfaceHighest = Color(0xFF31353C)
val OnSurface = Color(0xFFDFE2EB)
val OnSurfaceVariant = Color(0xFFC4C9AC)
val Outline = Color(0xFF8E9379)
val OutlineVariant = Color(0xFF444933)
val Stroke = Color(0xFF30363D)
val TextMuted = Color(0xFF8B949E)

/** User-selectable primary accent; the darker tones are derived from [primary]. */
@Immutable
data class Accent(val primary: Color) {
    val dim: Color get() = lerp(primary, Color.Black, 0.12f)
    val onPrimary: Color get() = if (primary.luminance() > 0.4f) lerp(primary, Color.Black, 0.88f) else Color.White

    /** Too dark to read as text/icons on the dark canvas. */
    val lowContrast: Boolean get() = primary.luminance() < 0.12f

    companion object {
        val VOLT = Accent(Color(0xFFC3F400))

        // Quick picks; hues avoid Cyan (team B) and the orange/peach tokens.
        val presets = listOf(
            "Volt" to VOLT,
            "Mint" to Accent(Color(0xFF4ADE80)),
            "Gold" to Accent(Color(0xFFFFD60A)),
            "Pink" to Accent(Color(0xFFF472B6)),
            "Violet" to Accent(Color(0xFFA78BFA)),
        )
    }
}

val LocalAccent = staticCompositionLocalOf { Accent.VOLT }

// The primary tokens follow the selected accent, so call sites keep using Volt/OnVolt.
val Volt: Color @Composable @ReadOnlyComposable get() = LocalAccent.current.primary
val VoltDim: Color @Composable @ReadOnlyComposable get() = LocalAccent.current.dim
val OnVolt: Color @Composable @ReadOnlyComposable get() = LocalAccent.current.onPrimary
val Cyan = Color(0xFF4CD7F6)
val CyanContainer = Color(0xFF03B5D3)
val CourtOrange = Color(0xFFF97316)
val Peach = Color(0xFFFFB690)
val PeachContainer = Color(0xFFFFDBCA)
val ErrorRed = Color(0xFFFFB4AB)
val Loss = Color(0xFFFF8A80)
