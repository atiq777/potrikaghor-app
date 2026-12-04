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
    /** High-contrast tinted foreground color for text & icons on translucent active pills. */
    val activePillContent: Color,
    /** Upper frosted glass tint for floating top header (keeps masthead & date crisp over scrolling content). */
    val headerGlassTop: Color,
    /** Lower clearer translucent glass tint for floating top header (lets scrolling news softly show through). */
    val headerGlassBottom: Color,
    /** Crisp frosted pill fill for chips and icon buttons sitting on the translucent glass header. */
    val headerChipContainer: Color,
    /** Tuned translucent fill for the floating bottom NavCapsule over scrolling content. */
    val navCapsuleContainer: Color,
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
    accentColor: Color,
    isMono: Boolean = false,
    secondaryGlowColor: Color = colorScheme.tertiary
): LiquidGlassStyle {
    val isDark = colorScheme.background.luminance() < 0.5f

    if (isMono) {
        return when {
            isDark && themeStyle == "amoled" -> {
                LiquidGlassStyle(
                    themeStyle = "amoled",
                    isDark = true,
                    cardContainer = Color(0xFF121417).copy(alpha = 0.54f),
                    floatingContainer = Color(0xFF16191D).copy(alpha = 0.60f),
                    chipContainer = Color.White.copy(alpha = 0.08f),
                    activePillContainer = Color.White.copy(alpha = 0.22f),
                    activePillContent = Color(0xFFFFFFFF),
                    headerGlassTop = Color(0xFF0A0B0D).copy(alpha = 0.78f),
                    headerGlassBottom = Color(0xFF0A0B0D).copy(alpha = 0.52f),
                    headerChipContainer = Color.White.copy(alpha = 0.14f),
                    navCapsuleContainer = Color(0xFF121417).copy(alpha = 0.60f),
                    specularStart = Color.White.copy(alpha = 0.15f),
                    specularMid = Color.White.copy(alpha = 0.025f),
                    specularEnd = Color.Transparent,
                    rimTopStart = Color.White.copy(alpha = 0.40f),
                    rimMid = Color.White.copy(alpha = 0.24f),
                    rimBottomEnd = Color.White.copy(alpha = 0.12f),
                    topEdgeHighlight = Color.White.copy(alpha = 0.36f),
                    ambientGlowPrimary = Color.White.copy(alpha = 0.10f),
                    ambientGlowSecondary = Color(0xFF9AA3AD).copy(alpha = 0.07f),
                    shadowTint = Color.Black.copy(alpha = 0.54f)
                )
            }

            isDark -> {
                LiquidGlassStyle(
                    themeStyle = themeStyle,
                    isDark = true,
                    cardContainer = Color(0xFF191C20).copy(alpha = 0.56f),
                    floatingContainer = Color(0xFF202429).copy(alpha = 0.62f),
                    chipContainer = Color.White.copy(alpha = 0.09f),
                    activePillContainer = Color.White.copy(alpha = 0.22f),
                    activePillContent = Color(0xFFFFFFFF),
                    headerGlassTop = Color(0xFF101215).copy(alpha = 0.78f),
                    headerGlassBottom = Color(0xFF101215).copy(alpha = 0.52f),
                    headerChipContainer = Color.White.copy(alpha = 0.15f),
                    navCapsuleContainer = Color(0xFF1B1F24).copy(alpha = 0.60f),
                    specularStart = Color.White.copy(alpha = 0.16f),
                    specularMid = Color.White.copy(alpha = 0.03f),
                    specularEnd = Color.Transparent,
                    rimTopStart = Color.White.copy(alpha = 0.42f),
                    rimMid = Color.White.copy(alpha = 0.25f),
                    rimBottomEnd = Color.White.copy(alpha = 0.13f),
                    topEdgeHighlight = Color.White.copy(alpha = 0.38f),
                    ambientGlowPrimary = Color.White.copy(alpha = 0.11f),
                    ambientGlowSecondary = Color(0xFFA2ABB5).copy(alpha = 0.08f),
                    shadowTint = Color.Black.copy(alpha = 0.44f)
                )
            }

            themeStyle == "sepia" -> {
                val warmGlass = Color(0xFFFFFDF7)
                val headerBase = lerp(SepiaBackground, warmGlass, 0.55f)
                LiquidGlassStyle(
                    themeStyle = "sepia",
                    isDark = false,
                    cardContainer = warmGlass.copy(alpha = 0.52f),
                    floatingContainer = warmGlass.copy(alpha = 0.64f),
                    chipContainer = warmGlass.copy(alpha = 0.38f),
                    activePillContainer = SepiaText.copy(alpha = 0.16f),
                    activePillContent = SepiaText,
                    headerGlassTop = headerBase.copy(alpha = 0.80f),
                    headerGlassBottom = headerBase.copy(alpha = 0.54f),
                    headerChipContainer = warmGlass.copy(alpha = 0.62f),
                    navCapsuleContainer = warmGlass.copy(alpha = 0.64f),
                    specularStart = warmGlass.copy(alpha = 0.38f),
                    specularMid = warmGlass.copy(alpha = 0.07f),
                    specularEnd = Color.Transparent,
                    rimTopStart = Color(0xFFFFFEFA).copy(alpha = 0.94f),
                    rimMid = SepiaText.copy(alpha = 0.20f),
                    rimBottomEnd = colorScheme.outline.copy(alpha = 0.38f),
                    topEdgeHighlight = Color(0xFFFFFEFA).copy(alpha = 0.80f),
                    ambientGlowPrimary = SepiaText.copy(alpha = 0.08f),
                    ambientGlowSecondary = Color(0xFF9C8D76).copy(alpha = 0.10f),
                    shadowTint = SepiaText.copy(alpha = 0.10f)
                )
            }

            else -> {
                val headerBase = lerp(colorScheme.background, Color.White, 0.65f)
                LiquidGlassStyle(
                    themeStyle = "normal",
                    isDark = false,
                    cardContainer = Color.White.copy(alpha = 0.54f),
                    floatingContainer = Color.White.copy(alpha = 0.64f),
                    chipContainer = Color.White.copy(alpha = 0.38f),
                    activePillContainer = InkColor.copy(alpha = 0.13f),
                    activePillContent = InkColor,
                    headerGlassTop = headerBase.copy(alpha = 0.80f),
                    headerGlassBottom = headerBase.copy(alpha = 0.54f),
                    headerChipContainer = Color.White.copy(alpha = 0.66f),
                    navCapsuleContainer = Color.White.copy(alpha = 0.64f),
                    specularStart = Color.White.copy(alpha = 0.42f),
                    specularMid = Color.White.copy(alpha = 0.08f),
                    specularEnd = Color.Transparent,
                    rimTopStart = Color.White.copy(alpha = 0.98f),
                    rimMid = InkColor.copy(alpha = 0.18f),
                    rimBottomEnd = colorScheme.outline.copy(alpha = 0.44f),
                    topEdgeHighlight = Color.White.copy(alpha = 0.88f),
                    ambientGlowPrimary = InkColor.copy(alpha = 0.07f),
                    ambientGlowSecondary = Color(0xFF8B949E).copy(alpha = 0.08f),
                    shadowTint = InkColor.copy(alpha = 0.09f)
                )
            }
        }
    }

    val lightPillContent = if (accentColor.luminance() > 0.50f) {
        lerp(accentColor, InkColor, 0.62f)
    } else {
        lerp(accentColor, InkColor, 0.32f)
    }
    val lightPillContainer = if (accentColor.luminance() > 0.62f) {
        lerp(accentColor, InkColor, 0.32f).copy(alpha = 0.18f)
    } else {
        accentColor.copy(alpha = 0.17f)
    }

    return when {
        isDark && themeStyle == "amoled" -> {
            val tintedBase = lerp(Color(0xFF0E1818), accentColor, 0.05f)
            val floatingBase = lerp(Color(0xFF101C1C), accentColor, 0.06f)
            val headerBase = lerp(Color(0xFF081010), accentColor, 0.04f)
            LiquidGlassStyle(
                themeStyle = "amoled",
                isDark = true,
                cardContainer = tintedBase.copy(alpha = 0.48f),
                floatingContainer = floatingBase.copy(alpha = 0.54f),
                chipContainer = Color.White.copy(alpha = 0.07f),
                activePillContainer = accentColor.copy(alpha = 0.27f),
                activePillContent = lerp(accentColor, Color.White, 0.58f),
                headerGlassTop = headerBase.copy(alpha = 0.74f),
                headerGlassBottom = headerBase.copy(alpha = 0.48f),
                headerChipContainer = Color.White.copy(alpha = 0.13f),
                navCapsuleContainer = lerp(Color(0xFF0C1515), accentColor, 0.05f).copy(alpha = 0.54f),
                specularStart = Color.White.copy(alpha = 0.14f),
                specularMid = Color.White.copy(alpha = 0.02f),
                specularEnd = Color.Transparent,
                rimTopStart = Color.White.copy(alpha = 0.36f),
                rimMid = accentColor.copy(alpha = 0.28f),
                rimBottomEnd = Color.White.copy(alpha = 0.10f),
                topEdgeHighlight = Color.White.copy(alpha = 0.34f),
                ambientGlowPrimary = accentColor.copy(alpha = 0.20f),
                ambientGlowSecondary = secondaryGlowColor.copy(alpha = 0.11f),
                shadowTint = Color.Black.copy(alpha = 0.52f)
            )
        }

        isDark -> {
            val tintedBase = lerp(colorScheme.surface, accentColor, 0.06f)
            val floatingBase = lerp(colorScheme.surfaceVariant, accentColor, 0.07f)
            val headerBase = lerp(colorScheme.background, accentColor, 0.05f)
            LiquidGlassStyle(
                themeStyle = themeStyle,
                isDark = true,
                cardContainer = tintedBase.copy(alpha = 0.50f),
                floatingContainer = floatingBase.copy(alpha = 0.56f),
                chipContainer = Color.White.copy(alpha = 0.08f),
                activePillContainer = accentColor.copy(alpha = 0.28f),
                activePillContent = lerp(accentColor, Color.White, 0.58f),
                headerGlassTop = headerBase.copy(alpha = 0.76f),
                headerGlassBottom = headerBase.copy(alpha = 0.50f),
                headerChipContainer = Color.White.copy(alpha = 0.14f),
                navCapsuleContainer = lerp(colorScheme.surfaceVariant, accentColor, 0.06f).copy(alpha = 0.56f),
                specularStart = Color.White.copy(alpha = 0.15f),
                specularMid = Color.White.copy(alpha = 0.025f),
                specularEnd = Color.Transparent,
                rimTopStart = Color.White.copy(alpha = 0.38f),
                rimMid = accentColor.copy(alpha = 0.30f),
                rimBottomEnd = Color.White.copy(alpha = 0.12f),
                topEdgeHighlight = Color.White.copy(alpha = 0.36f),
                ambientGlowPrimary = accentColor.copy(alpha = 0.22f),
                ambientGlowSecondary = secondaryGlowColor.copy(alpha = 0.12f),
                shadowTint = Color.Black.copy(alpha = 0.42f)
            )
        }

        themeStyle == "sepia" -> {
            val warmGlass = Color(0xFFFFFDF7)
            val headerBase = lerp(SepiaBackground, warmGlass, 0.55f)
            LiquidGlassStyle(
                themeStyle = "sepia",
                isDark = false,
                cardContainer = warmGlass.copy(alpha = 0.48f),
                floatingContainer = warmGlass.copy(alpha = 0.60f),
                chipContainer = warmGlass.copy(alpha = 0.34f),
                activePillContainer = lightPillContainer,
                activePillContent = if (accentColor.luminance() > 0.50f) {
                    lerp(accentColor, SepiaText, 0.62f)
                } else {
                    lerp(accentColor, SepiaText, 0.34f)
                },
                headerGlassTop = headerBase.copy(alpha = 0.78f),
                headerGlassBottom = headerBase.copy(alpha = 0.52f),
                headerChipContainer = warmGlass.copy(alpha = 0.60f),
                navCapsuleContainer = warmGlass.copy(alpha = 0.60f),
                specularStart = warmGlass.copy(alpha = 0.36f),
                specularMid = warmGlass.copy(alpha = 0.06f),
                specularEnd = Color.Transparent,
                rimTopStart = Color(0xFFFFFEFA).copy(alpha = 0.92f),
                rimMid = accentColor.copy(alpha = 0.24f),
                rimBottomEnd = colorScheme.outline.copy(alpha = 0.36f),
                topEdgeHighlight = Color(0xFFFFFEFA).copy(alpha = 0.78f),
                ambientGlowPrimary = accentColor.copy(alpha = 0.13f),
                ambientGlowSecondary = Color(0xFFD9A96A).copy(alpha = 0.16f),
                shadowTint = SepiaText.copy(alpha = 0.10f)
            )
        }

        else -> {
            val headerBase = lerp(colorScheme.background, Color.White, 0.65f)
            LiquidGlassStyle(
                themeStyle = "normal",
                isDark = false,
                cardContainer = Color.White.copy(alpha = 0.50f),
                floatingContainer = Color.White.copy(alpha = 0.60f),
                chipContainer = Color.White.copy(alpha = 0.34f),
                activePillContainer = lightPillContainer,
                activePillContent = lightPillContent,
                headerGlassTop = headerBase.copy(alpha = 0.78f),
                headerGlassBottom = headerBase.copy(alpha = 0.52f),
                headerChipContainer = Color.White.copy(alpha = 0.62f),
                navCapsuleContainer = Color.White.copy(alpha = 0.60f),
                specularStart = Color.White.copy(alpha = 0.38f),
                specularMid = Color.White.copy(alpha = 0.07f),
                specularEnd = Color.Transparent,
                rimTopStart = Color.White.copy(alpha = 0.96f),
                rimMid = accentColor.copy(alpha = 0.24f),
                rimBottomEnd = colorScheme.outline.copy(alpha = 0.42f),
                topEdgeHighlight = Color.White.copy(alpha = 0.85f),
                ambientGlowPrimary = accentColor.copy(alpha = 0.14f),
                ambientGlowSecondary = secondaryGlowColor.copy(alpha = 0.10f),
                shadowTint = InkColor.copy(alpha = 0.09f)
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
