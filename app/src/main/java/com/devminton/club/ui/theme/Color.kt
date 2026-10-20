package com.devminton.club.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

// Light red/white tokens from the Stitch screen "Trang chủ CLB (Tông Đỏ - Trắng Thể Thao)"
val Canvas = Color(0xFFFFFFFF)
val SurfaceLowest = Color(0xFFFFFFFF)
val SurfaceLow = Color(0xFFFFFFFF)
val SurfaceContainer = Color(0xFFF7F7F8)
val SurfaceHigh = Color(0xFFF1F2F4)
val SurfaceHighest = Color(0xFFE9EAED)
val OnSurface = Color(0xFF1A1A1A)
val OnSurfaceVariant = Color(0xFF4B5563)
val Outline = Color(0xFF9CA3AF)
val OutlineVariant = Color(0xFFE5E7EB)
val Stroke = Color(0xFFE5E7EB)
val TextMuted = Color(0xFF6B7280)

/** User-selectable primary accent; the darker tones are derived from [primary]. */
@Immutable
data class Accent(val primary: Color) {
    val dim: Color get() = lerp(primary, Color.Black, 0.12f)
    val onPrimary: Color get() = if (primary.luminance() > 0.4f) lerp(primary, Color.Black, 0.88f) else Color.White

    /** Too light to read as text/icons on the white canvas. */
    val lowContrast: Boolean get() = primary.luminance() > 0.45f

    companion object {
        val RED = Accent(Color(0xFFD32F2F))

        // Quick picks; hues avoid Cyan (team B) and the orange/peach tokens.
        val presets = listOf(
            "Đỏ" to RED,
            "Đỏ đô" to Accent(Color(0xFF9F1239)),
            "Xanh lá" to Accent(Color(0xFF15803D)),
            "Xanh dương" to Accent(Color(0xFF1D4ED8)),
            "Tím" to Accent(Color(0xFF7C3AED)),
        )
    }
}

val LocalAccent = staticCompositionLocalOf { Accent.RED }

// The primary tokens follow the selected accent, so call sites keep using Volt/OnVolt.
val Volt: Color @Composable @ReadOnlyComposable get() = LocalAccent.current.primary
val VoltDim: Color @Composable @ReadOnlyComposable get() = LocalAccent.current.dim
val OnVolt: Color @Composable @ReadOnlyComposable get() = LocalAccent.current.onPrimary
val Cyan = Color(0xFF475569)
val CyanContainer = Color(0xFFE2E8F0)
val CourtOrange = Color(0xFFC2410C)
val Peach = Color(0xFFB45309)
val PeachContainer = Color(0xFFFDECEC)
val ErrorRed = Color(0xFFB3261E)
val Loss = Color(0xFFD32F2F)
val Win = Color(0xFF16A34A)
/** Soft red wash behind highlighted blocks (live banner, selected rows). */
val AccentWash = Color(0xFFFDECEC)
