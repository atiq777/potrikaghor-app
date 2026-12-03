package com.potrikaghor.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized tunable constants for real liquid-glass (Kyant Backdrop) surfaces.
 * Step 2: floating bottom [com.potrikaghor.ui.components.NavCapsule].
 * Step 3: Home tab top overlay in [com.potrikaghor.ui.screens.PersonalHomeScreen].
 */
object GlassDefaults {
    /** Master switch for real liquid-glass backdrop blur/refraction. */
    const val enabled: Boolean = true

    /** Backdrop blur radius on Android 12+ (API 31+). */
    val blurRadius: Dp = 30.dp

    /** Master switch for optical lens refraction + vibrancy on Android 13+ (API 33+). */
    const val lensEnabled: Boolean = true

    /** Lens refraction height on Android 13+ (API 33+). */
    val refractionHeight: Dp = 14.dp

    /** Lens refraction distortion amount on Android 13+ (API 33+). */
    val refractionAmount: Dp = 24.dp

    /** Surface tint alpha in light mode (colour = Color.White). */
    const val tintAlphaLight: Float = 0.26f

    /** Surface tint alpha in dark mode (colour = MaterialTheme.colorScheme.surface). */
    const val tintAlphaDark: Float = 0.30f

    /** Fallback surface alpha used on API < 31 or whenever [enabled] is false. */
    const val fallbackTintAlpha: Float = 0.90f

    /** 1.dp capsule border alpha in light mode (Color.White at this alpha). */
    const val borderAlpha: Float = 0.75f

    /** 1.dp capsule border alpha in dark mode (MaterialTheme.colorScheme.outline at this alpha). */
    const val borderAlphaDark: Float = 0.60f

    /** Border width for the liquid-glass capsule. */
    val borderWidth: Dp = 1.dp

    /** Selected-item glass bubble vertical gradient top alpha (Color.White). */
    const val selectedBubbleTopAlpha: Float = 0.70f

    /** Selected-item glass bubble vertical gradient bottom alpha (Color.White). */
    const val selectedBubbleBottomAlpha: Float = 0.35f

    /** Selected-item glass bubble border alpha (Color.White). */
    const val selectedBubbleBorderAlpha: Float = 0.90f

    /** Selected-item glass bubble border width. */
    val selectedBubbleBorderWidth: Dp = 1.dp

    /** Selected-item glass bubble soft shadow elevation. */
    val selectedBubbleShadowElevation: Dp = 4.dp

    /** Selected-item glass bubble shadow colour alpha (Color.Black). */
    const val selectedBubbleShadowAlpha: Float = 0.12f

    /** Master switch for real liquid-glass backdrop on the Home tab top area. */
    const val topEnabled: Boolean = true

    /** Home top glass area backdrop blur radius on Android 12+ (API 31+). */
    val topBlurRadius: Dp = 30.dp

    /** Optical lens refraction toggle for the Home top glass area on Android 13+ (API 33+). */
    const val topLensEnabled: Boolean = false

    /** Home top glass area surface tint alpha in light mode (colour = Color.White). */
    const val topTintAlphaLight: Float = 0.40f

    /** Home top glass area surface tint alpha in dark mode (colour = MaterialTheme.colorScheme.surface). */
    const val topTintAlphaDark: Float = 0.40f

    /** Step 5: master switch for the "clear glass window" look on selected bubbles/chips. */
    const val selectedClearEnabled: Boolean = true

    /** Step 5: smaller backdrop blur radius inside the selected bubble on Android 12+ (API 31+). */
    val selectedBlurRadius: Dp = 7.dp

    /** Step 5: optical lens refraction toggle on the selected bubble on Android 13+ (API 33+). */
    const val selectedLensEnabled: Boolean = true

    /** Step 5: lens refraction height for the selected bubble on Android 13+ (API 33+). */
    val selectedRefractionHeight: Dp = 8.dp

    /** Step 5: lens refraction distortion amount for the selected bubble on Android 13+ (API 33+). */
    val selectedRefractionAmount: Dp = 12.dp

    /** Step 5: selected clear-glass vertical gradient top alpha in light mode (Color.White). */
    const val selectedClearTopAlphaLight: Float = 0.34f

    /** Step 5: selected clear-glass vertical gradient bottom alpha in light mode (Color.White). */
    const val selectedClearBottomAlphaLight: Float = 0.06f

    /** Step 5: selected clear-glass vertical gradient top alpha in dark mode (Color.White). */
    const val selectedClearTopAlphaDark: Float = 0.22f

    /** Step 5: selected clear-glass vertical gradient bottom alpha in dark mode (Color.White). */
    const val selectedClearBottomAlphaDark: Float = 0.04f

    /** Step 5: selected clear-glass 1.dp white border alpha in light mode. */
    const val selectedClearBorderAlphaLight: Float = 0.95f

    /** Step 5: selected clear-glass 1.dp white border alpha in dark mode. */
    const val selectedClearBorderAlphaDark: Float = 0.60f

    /** Step 5: selected clear-glass soft shadow vertical offset. */
    val selectedClearShadowOffsetY: Dp = 3.dp

    /** Step 5: selected clear-glass soft shadow blur radius. */
    val selectedClearShadowRadius: Dp = 10.dp

    /** Step 5: selected clear-glass soft shadow black alpha. */
    const val selectedClearShadowAlpha: Float = 0.16f
}
