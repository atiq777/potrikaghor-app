package com.potrikaghor.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * Semantic color and refraction tokens for PotrikaGhor's two-tier Liquid Glass UI.
 *
 * All properties are immutable primitives / [Color] instances so Compose can skip
 * recompositions cleanly across large LazyColumn / LazyVerticalGrid feeds.
 */
@Immutable
data class LiquidGlassStyle(
    val themeStyle: String,
    val isDark: Boolean,
    /** Translucent container tint for lightweight list/grid glass cards. */
    val cardContainer: Color,
    /** Richer translucent container tint for floating/overlay surfaces (NavCapsule, top bars, FABs). */
    val floatingContainer: Color,
    /** Subtle frosted tint for filter chips, badges, and secondary pills. */
    val chipContainer: Color,
    /** Translucent tint for selected pills / refractive indicator capsules. */
    val activePillContainer: Color,
    /** Top-left specular light reflection start color. */
    val specularStart: Color,
    /** Mid-diagonal soft sheen color. */
    val specularMid: Color,
    /** Bottom-right fade-out specular color. */
    val specularEnd: Color,
    /** Top-left bright glass rim border color. */
    val rimTopStart: Color,
    /** Accent-tinted mid glass rim border color. */
    val rimMid: Color,
    /** Subtle bottom-right rim border color. */
    val rimBottomEnd: Color,
    /** Top-edge caustic light highlight for floating glass surfaces. */
    val topEdgeHighlight: Color,
    /** Primary subtle ambient glow tint behind glass surfaces. */
    val ambientGlowPrimary: Color,
    /** Secondary subtle ambient glow tint behind glass surfaces. */
    val ambientGlowSecondary: Color,
    /** Soft shadow tint for floating glass elements. */
    val shadowTint: Color
)

/**
 * Derives a cohesive [LiquidGlassStyle] aligned with the active [ColorScheme],
 * user-selected [themeStyle] ("amoled", "normal", "sepia"), and [accentColor].
 */
fun provideLiquidGlassStyle(
    colorScheme: ColorScheme,
    themeStyle: String,
    accentColor: Color
): LiquidGlassStyle {
    val isDark = colorScheme.background.luminance() < 0.5f

    return when {
        isDark && themeStyle == "amoled" -> {
            val tintedBase = lerp(AmoledCard, accentColor, 0.06f)
            val floatingBase = lerp(AmoledSurface, accentColor, 0.08f)
            LiquidGlassStyle(
                themeStyle = "amoled",
                isDark = true,
                cardContainer = tintedBase.copy(alpha = 0.72f),
                floatingContainer = floatingBase.copy(alpha = 0.82f),
                chipContainer = tintedBase.copy(alpha = 0.64f),
                activePillContainer = accentColor.copy(alpha = 0.28f),
                specularStart = Color.White.copy(alpha = 0.14f),
                specularMid = Color.White.copy(alpha = 0.03f),
                specularEnd = Color.Transparent,
                rimTopStart = Color.White.copy(alpha = 0.24f),
                rimMid = accentColor.copy(alpha = 0.22f),
                rimBottomEnd = Color.White.copy(alpha = 0.06f),
                topEdgeHighlight = Color.White.copy(alpha = 0.26f),
                ambientGlowPrimary = accentColor.copy(alpha = 0.14f),
                ambientGlowSecondary = colorScheme.tertiary.copy(alpha = 0.07f),
                shadowTint = Color.Black.copy(alpha = 0.55f)
            )
        }

        isDark -> {
            val tintedBase = lerp(colorScheme.surface, accentColor, 0.07f)
            val floatingBase = lerp(colorScheme.surfaceVariant, accentColor, 0.09f)
            LiquidGlassStyle(
                themeStyle = themeStyle,
                isDark = true,
                cardContainer = tintedBase.copy(alpha = 0.76f),
                floatingContainer = floatingBase.copy(alpha = 0.84f),
                chipContainer = tintedBase.copy(alpha = 0.68f),
                activePillContainer = accentColor.copy(alpha = 0.30f),
                specularStart = Color.White.copy(alpha = 0.16f),
                specularMid = Color.White.copy(alpha = 0.04f),
                specularEnd = Color.Transparent,
                rimTopStart = Color.White.copy(alpha = 0.28f),
                rimMid = accentColor.copy(alpha = 0.24f),
                rimBottomEnd = Color.White.copy(alpha = 0.08f),
                topEdgeHighlight = Color.White.copy(alpha = 0.30f),
                ambientGlowPrimary = accentColor.copy(alpha = 0.16f),
                ambientGlowSecondary = colorScheme.tertiary.copy(alpha = 0.08f),
                shadowTint = Color.Black.copy(alpha = 0.45f)
            )
        }

        themeStyle == "sepia" -> {
            val warmIvory = Color(0xFFFFFBF0)
            val cardBase = lerp(SepiaSurface, warmIvory, 0.28f)
            val floatingBase = lerp(SepiaSurface, warmIvory, 0.42f)
            LiquidGlassStyle(
                themeStyle = "sepia",
                isDark = false,
                cardContainer = cardBase.copy(alpha = 0.78f),
                floatingContainer = floatingBase.copy(alpha = 0.86f),
                chipContainer = cardBase.copy(alpha = 0.68f),
                activePillContainer = accentColor.copy(alpha = 0.16f),
                specularStart = warmIvory.copy(alpha = 0.68f),
                specularMid = warmIvory.copy(alpha = 0.16f),
                specularEnd = Color.Transparent,
                rimTopStart = Color(0xFFFFFCF5).copy(alpha = 0.85f),
                rimMid = accentColor.copy(alpha = 0.18f),
                rimBottomEnd = colorScheme.outline.copy(alpha = 0.34f),
                topEdgeHighlight = Color(0xFFFFFDF7).copy(alpha = 0.80f),
                ambientGlowPrimary = accentColor.copy(alpha = 0.09f),
                ambientGlowSecondary = Color(0xFFD9A96A).copy(alpha = 0.11f),
                shadowTint = SepiaText.copy(alpha = 0.12f)
            )
        }

        else -> {
            val cardBase = lerp(colorScheme.surface, Color.White, 0.35f)
            val floatingBase = lerp(colorScheme.surface, Color.White, 0.50f)
            LiquidGlassStyle(
                themeStyle = "normal",
                isDark = false,
                cardContainer = cardBase.copy(alpha = 0.76f),
                floatingContainer = floatingBase.copy(alpha = 0.85f),
                chipContainer = cardBase.copy(alpha = 0.66f),
                activePillContainer = accentColor.copy(alpha = 0.15f),
                specularStart = Color.White.copy(alpha = 0.80f),
                specularMid = Color.White.copy(alpha = 0.22f),
                specularEnd = Color.Transparent,
                rimTopStart = Color.White.copy(alpha = 0.92f),
                rimMid = accentColor.copy(alpha = 0.18f),
                rimBottomEnd = colorScheme.outline.copy(alpha = 0.45f),
                topEdgeHighlight = Color.White.copy(alpha = 0.88f),
                ambientGlowPrimary = accentColor.copy(alpha = 0.10f),
                ambientGlowSecondary = BrandCoral.copy(alpha = 0.07f),
                shadowTint = InkColor.copy(alpha = 0.11f)
            )
        }
    }
}

private val DefaultLiquidGlassStyle: LiquidGlassStyle = provideLiquidGlassStyle(
    colorScheme = lightColorScheme(
        primary = BrandTeal,
        background = Color(0xFFFBF4E8),
        surface = Color(0xFFFFFCF6),
        surfaceVariant = Color(0xFFF0E6D3),
        outline = Color(0xFFEADFCB),
        tertiary = BrandCoral
    ),
    themeStyle = "normal",
    accentColor = BrandTeal
)

/**
 * Provides the active [LiquidGlassStyle] throughout the Compose hierarchy.
 */
val LocalLiquidGlass = staticCompositionLocalOf<LiquidGlassStyle> { DefaultLiquidGlassStyle }
