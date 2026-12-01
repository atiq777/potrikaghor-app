package com.potrikaghor.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized tunable constants for real frosted-glass (Haze blur) surfaces.
 * Step 1: applied exclusively to the floating bottom [com.potrikaghor.ui.components.NavCapsule].
 */
object GlassDefaults {
    /** Master switch for real frosted-glass blur. */
    const val enabled: Boolean = true

    /** Backdrop blur radius on Android 12+ (API 31+); denser option: 30.dp. */
    val blurRadius: Dp = 18.dp

    /** Surface tint alpha in light mode (denser option: 0.72f); colour = MaterialTheme.colorScheme.surface. */
    const val tintAlphaLight: Float = 0.50f

    /** Surface tint alpha in dark mode; colour = MaterialTheme.colorScheme.surface. */
    const val tintAlphaDark: Float = 0.45f

    /** Fallback surface alpha used on API < 31 or whenever [enabled] is false. */
    const val fallbackTintAlpha: Float = 0.90f

    /** 1.dp border alpha in light mode (Color.White at this alpha). */
    const val borderAlpha: Float = 0.55f

    /** 1.dp border alpha in dark mode (MaterialTheme.colorScheme.outline at this alpha). */
    const val borderAlphaDark: Float = 0.60f

    /** Border width for the frosted-glass capsule. */
    val borderWidth: Dp = 1.dp
}
