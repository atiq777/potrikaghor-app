package com.potrikaghor.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat

@Composable
fun PotrikaghorTheme(
    themeMode: String = "system",
    themeStyle: String = "normal",
    accentIndex: Int = 0,
    customAccentColor: Color? = null,
    dynamicColor: Boolean = false,
    textScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isSystemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemDark
    }

    val isDynamicActive = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val isMono = !isDynamicActive && accentIndex == MONO_ACCENT_INDEX

    val rawPrimaryAccent = if (accentIndex == CUSTOM_ACCENT_INDEX && customAccentColor != null) {
        customAccentColor.copy(alpha = 1f)
    } else {
        AccentColors.getOrElse(accentIndex) { AccentColors[0] }
    }
    val lightSafeAccent = if (!isDark && !isMono && rawPrimaryAccent.luminance() > 0.54f) {
        darkenAccentForLight(rawPrimaryAccent)
    } else {
        rawPrimaryAccent
    }
    val darkPrimary = brightenAccentForDark(rawPrimaryAccent)
    val darkOnPrimary = if (darkPrimary.luminance() > 0.36f) Color(0xFF0B1415) else Color.White
    val lightOnPrimary = if (lightSafeAccent.luminance() > 0.48f) InkColor else Color.White
    val lightOnPrimaryContainer = if (lightSafeAccent.luminance() > 0.42f) {
        lerp(lightSafeAccent, InkColor, 0.48f)
    } else {
        lightSafeAccent
    }
    val lightAccentContainer = if (lightSafeAccent == BrandTeal) {
        Color(0xFFDCEBE9)
    } else {
        lerp(lightSafeAccent, Color.White, 0.84f)
    }

    val colorScheme: ColorScheme = if (isDynamicActive) {
        val dyn = if (isDark) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
        }
        when {
            isDark && themeStyle == "amoled" -> darkColorScheme(
                primary = dyn.primary,
                onPrimary = dyn.onPrimary,
                primaryContainer = dyn.primaryContainer,
                onPrimaryContainer = dyn.onPrimaryContainer,
                secondary = dyn.secondary,
                onSecondary = dyn.onSecondary,
                secondaryContainer = dyn.secondaryContainer,
                onSecondaryContainer = dyn.onSecondaryContainer,
                tertiary = dyn.tertiary,
                onTertiary = dyn.onTertiary,
                tertiaryContainer = dyn.tertiaryContainer,
                onTertiaryContainer = dyn.onTertiaryContainer,
                background = AmoledBackground,
                onBackground = Color(0xFFF2F6F5),
                surface = AmoledSurface,
                onSurface = Color(0xFFF2F6F5),
                surfaceVariant = AmoledCard,
                onSurfaceVariant = Color(0xFF9DB1AF),
                outline = AmoledBorder,
                outlineVariant = AmoledBorder
            )

            isDark -> darkColorScheme(
                primary = dyn.primary,
                onPrimary = dyn.onPrimary,
                primaryContainer = dyn.primaryContainer,
                onPrimaryContainer = dyn.onPrimaryContainer,
                secondary = dyn.secondary,
                onSecondary = dyn.onSecondary,
                secondaryContainer = dyn.secondaryContainer,
                onSecondaryContainer = dyn.onSecondaryContainer,
                tertiary = dyn.tertiary,
                onTertiary = dyn.onTertiary,
                tertiaryContainer = dyn.tertiaryContainer,
                onTertiaryContainer = dyn.onTertiaryContainer,
                background = Color(0xFF0B1415),
                onBackground = Color(0xFFF2F6F5),
                surface = Color(0xFF12201F),
                onSurface = Color(0xFFF2F6F5),
                surfaceVariant = Color(0xFF172A29),
                onSurfaceVariant = Color(0xFF9DB1AF),
                outline = Color(0xFF1F3332),
                outlineVariant = Color(0xFF1A2B2A)
            )

            themeStyle == "sepia" -> lightColorScheme(
                primary = dyn.primary,
                onPrimary = dyn.onPrimary,
                primaryContainer = dyn.primaryContainer,
                onPrimaryContainer = dyn.onPrimaryContainer,
                secondary = dyn.secondary,
                onSecondary = dyn.onSecondary,
                secondaryContainer = dyn.secondaryContainer,
                onSecondaryContainer = dyn.onSecondaryContainer,
                tertiary = dyn.tertiary,
                onTertiary = dyn.onTertiary,
                tertiaryContainer = dyn.tertiaryContainer,
                onTertiaryContainer = dyn.onTertiaryContainer,
                background = SepiaBackground,
                onBackground = SepiaText,
                surface = SepiaSurface,
                onSurface = SepiaText,
                surfaceVariant = Color(0xFFE8DAC0),
                onSurfaceVariant = SepiaTextSecondary,
                outline = Color(0xFFC2B18E),
                outlineVariant = Color(0xFFDDD0B3)
            )

            else -> lightColorScheme(
                primary = dyn.primary,
                onPrimary = dyn.onPrimary,
                primaryContainer = dyn.primaryContainer,
                onPrimaryContainer = dyn.onPrimaryContainer,
                secondary = dyn.secondary,
                onSecondary = dyn.onSecondary,
                secondaryContainer = dyn.secondaryContainer,
                onSecondaryContainer = dyn.onSecondaryContainer,
                tertiary = dyn.tertiary,
                onTertiary = dyn.onTertiary,
                tertiaryContainer = dyn.tertiaryContainer,
                onTertiaryContainer = dyn.onTertiaryContainer,
                background = Color(0xFFFBF4E8),
                onBackground = Color(0xFF1B1F1E),
                surface = Color(0xFFFFFCF6),
                onSurface = Color(0xFF1B1F1E),
                surfaceVariant = Color(0xFFF0E6D3),
                onSurfaceVariant = Color(0xFF5F6B6A),
                outline = Color(0xFFEADFCB),
                outlineVariant = Color(0xFFEADFCB)
            )
        }
    } else if (isMono) {
        when {
            isDark && themeStyle == "amoled" -> darkColorScheme(
                primary = Color(0xFFF3F5F7),
                onPrimary = Color(0xFF0E1012),
                primaryContainer = Color(0xFF24282D),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFE2E6EB),
                onSecondary = Color(0xFF0E1012),
                secondaryContainer = Color(0xFF1F2328),
                onSecondaryContainer = Color(0xFFF2F4F7),
                tertiary = Color(0xFFC5CCD4),
                onTertiary = Color(0xFF111316),
                tertiaryContainer = Color(0xFF262A30),
                onTertiaryContainer = Color(0xFFE8ECEF),
                background = AmoledBackground,
                onBackground = Color(0xFFF3F5F7),
                surface = Color(0xFF0E1013),
                onSurface = Color(0xFFF3F5F7),
                surfaceVariant = Color(0xFF16191D),
                onSurfaceVariant = Color(0xFFA6AEB7),
                outline = Color(0xFF262B31),
                outlineVariant = Color(0xFF1E2227)
            )

            isDark -> darkColorScheme(
                primary = Color(0xFFEEF1F4),
                onPrimary = Color(0xFF101215),
                primaryContainer = Color(0xFF2B3036),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFDCE1E7),
                onSecondary = Color(0xFF101215),
                secondaryContainer = Color(0xFF252A30),
                onSecondaryContainer = Color(0xFFF2F4F7),
                tertiary = Color(0xFFC2C9D1),
                onTertiary = Color(0xFF121417),
                tertiaryContainer = Color(0xFF2B3037),
                onTertiaryContainer = Color(0xFFEAECEF),
                background = Color(0xFF0E1013),
                onBackground = Color(0xFFF2F4F7),
                surface = Color(0xFF16191D),
                onSurface = Color(0xFFF2F4F7),
                surfaceVariant = Color(0xFF1E2228),
                onSurfaceVariant = Color(0xFFA6AEB7),
                outline = Color(0xFF2C3138),
                outlineVariant = Color(0xFF23272D)
            )

            themeStyle == "sepia" -> lightColorScheme(
                primary = SepiaText,
                onPrimary = Color(0xFFFFFDF7),
                primaryContainer = Color(0xFFE6D9C0),
                onPrimaryContainer = SepiaText,
                secondary = Color(0xFF5C4B36),
                onSecondary = Color(0xFFFFFDF7),
                secondaryContainer = Color(0xFFE6D9C0),
                onSecondaryContainer = SepiaText,
                tertiary = SepiaTextSecondary,
                onTertiary = Color(0xFFFFFDF7),
                tertiaryContainer = Color(0xFFE8DAC0),
                onTertiaryContainer = SepiaText,
                background = SepiaBackground,
                onBackground = SepiaText,
                surface = SepiaSurface,
                onSurface = SepiaText,
                surfaceVariant = Color(0xFFE8DAC0),
                onSurfaceVariant = SepiaTextSecondary,
                outline = Color(0xFFC2B18E),
                outlineVariant = Color(0xFFDDD0B3)
            )

            else -> lightColorScheme(
                primary = InkColor,
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE5E8EC),
                onPrimaryContainer = InkColor,
                secondary = Color(0xFF3E444B),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE5E8EC),
                onSecondaryContainer = InkColor,
                tertiary = Color(0xFF525962),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFECEFF2),
                onTertiaryContainer = InkColor,
                background = Color(0xFFFBF4E8),
                onBackground = Color(0xFF1B1F1E),
                surface = Color(0xFFFFFCF6),
                onSurface = Color(0xFF1B1F1E),
                surfaceVariant = Color(0xFFF0E6D3),
                onSurfaceVariant = Color(0xFF5F6B6A),
                outline = Color(0xFFEADFCB),
                outlineVariant = Color(0xFFEADFCB)
            )
        }
    } else if (isDark) {
        if (themeStyle == "amoled") {
            darkColorScheme(
                primary = darkPrimary,
                onPrimary = darkOnPrimary,
                primaryContainer = darkPrimary.copy(alpha = 0.2f),
                onPrimaryContainer = Color.White,
                secondary = darkPrimary,
                onSecondary = darkOnPrimary,
                secondaryContainer = darkPrimary.copy(alpha = 0.18f),
                onSecondaryContainer = Color(0xFFF2F6F5),
                tertiary = Color(0xFFFF7A66),
                onTertiary = Color(0xFF2A0A04),
                tertiaryContainer = Color(0xFF4A1A12),
                onTertiaryContainer = Color(0xFFFFD9D2),
                background = AmoledBackground,
                onBackground = Color(0xFFF2F6F5),
                surface = AmoledSurface,
                onSurface = Color(0xFFF2F6F5),
                surfaceVariant = AmoledCard,
                onSurfaceVariant = Color(0xFF9DB1AF),
                outline = AmoledBorder,
                outlineVariant = AmoledBorder
            )
        } else {
            darkColorScheme(
                primary = darkPrimary,
                onPrimary = darkOnPrimary,
                primaryContainer = darkPrimary.copy(alpha = 0.25f),
                onPrimaryContainer = Color.White,
                secondary = darkPrimary,
                onSecondary = darkOnPrimary,
                secondaryContainer = darkPrimary.copy(alpha = 0.18f),
                onSecondaryContainer = Color(0xFFF2F6F5),
                tertiary = Color(0xFFFF7A66),
                onTertiary = Color(0xFF2A0A04),
                tertiaryContainer = Color(0xFF4A1A12),
                onTertiaryContainer = Color(0xFFFFD9D2),
                background = Color(0xFF0B1415),
                onBackground = Color(0xFFF2F6F5),
                surface = Color(0xFF12201F),
                onSurface = Color(0xFFF2F6F5),
                surfaceVariant = Color(0xFF172A29),
                onSurfaceVariant = Color(0xFF9DB1AF),
                outline = Color(0xFF1F3332),
                outlineVariant = Color(0xFF1A2B2A)
            )
        }
    } else {
        if (themeStyle == "sepia") {
            lightColorScheme(
                primary = lightSafeAccent,
                onPrimary = lightOnPrimary,
                primaryContainer = Color(0xFFEADDC2),
                onPrimaryContainer = SepiaText,
                secondary = BrandGreen,
                onSecondary = Color.White,
                background = SepiaBackground,
                onBackground = SepiaText,
                surface = SepiaSurface,
                onSurface = SepiaText,
                surfaceVariant = Color(0xFFE8DAC0),
                onSurfaceVariant = SepiaTextSecondary,
                outline = Color(0xFFC2B18E),
                outlineVariant = Color(0xFFDDD0B3)
            )
        } else {
            // Warm Cream + Deep Teal + Coral Light Theme
            lightColorScheme(
                primary = lightSafeAccent,
                onPrimary = lightOnPrimary,
                primaryContainer = lightAccentContainer,
                onPrimaryContainer = lightOnPrimaryContainer,
                secondary = lightSafeAccent,
                onSecondary = lightOnPrimary,
                secondaryContainer = lightAccentContainer,
                onSecondaryContainer = lightOnPrimaryContainer,
                tertiary = BrandCoral,
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFFFE0DA),
                onTertiaryContainer = Color(0xFF7A2315),
                background = Color(0xFFFBF4E8),
                onBackground = Color(0xFF1B1F1E),
                surface = Color(0xFFFFFCF6),
                onSurface = Color(0xFF1B1F1E),
                surfaceVariant = Color(0xFFF0E6D3),
                onSurfaceVariant = Color(0xFF5F6B6A),
                outline = Color(0xFFEADFCB),
                outlineVariant = Color(0xFFEADFCB)
            )
        }
    }

    val typography = Typography(
        headlineLarge = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = (28 * textScale).sp,
            lineHeight = (34 * textScale).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = (22 * textScale).sp,
            lineHeight = (28 * textScale).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (19 * textScale).sp,
            lineHeight = (25 * textScale).sp
        ),
        titleLarge = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = (18 * textScale).sp,
            lineHeight = (24 * textScale).sp
        ),
        titleMedium = TextStyle(
            fontWeight = FontWeight.SemiBold,
            fontSize = (16 * textScale).sp,
            lineHeight = (22 * textScale).sp
        ),
        titleSmall = TextStyle(
            fontWeight = FontWeight.Medium,
            fontSize = (14 * textScale).sp,
            lineHeight = (19 * textScale).sp
        ),
        bodyLarge = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = (16 * textScale).sp,
            lineHeight = (23 * textScale).sp
        ),
        bodyMedium = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = (14 * textScale).sp,
            lineHeight = (20 * textScale).sp
        ),
        bodySmall = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = (12 * textScale).sp,
            lineHeight = (16 * textScale).sp
        ),
        labelLarge = TextStyle(
            fontWeight = FontWeight.SemiBold,
            fontSize = (14 * textScale).sp,
            lineHeight = (19 * textScale).sp
        ),
        labelMedium = TextStyle(
            fontWeight = FontWeight.Medium,
            fontSize = (12 * textScale).sp,
            lineHeight = (16 * textScale).sp
        )
    )

    val activeAccent = when {
        isDynamicActive -> colorScheme.primary
        isMono -> colorScheme.primary
        isDark -> darkPrimary
        else -> lightSafeAccent
    }
    val liquidGlassStyle = provideLiquidGlassStyle(
        colorScheme = colorScheme,
        themeStyle = themeStyle,
        accentColor = activeAccent,
        isMono = isMono,
        secondaryGlowColor = colorScheme.tertiary
    )

    // Keep the status bar & navigation bar icons readable on top of the real
    // background: dark icons on light surfaces, light icons on dark surfaces.
    val view = LocalView.current
    if (!view.isInEditMode) {
        val useDarkSystemBarIcons = colorScheme.surface.luminance() > 0.5f
        SideEffect {
            val window = view.context.findHostActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = useDarkSystemBarIcons
                controller.isAppearanceLightNavigationBars = useDarkSystemBarIcons
            }
        }
    }

    CompositionLocalProvider(LocalLiquidGlass provides liquidGlassStyle) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}

private fun brightenAccentForDark(accent: Color): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(accent.toArgb(), hsl)
    hsl[2] = hsl[2].coerceIn(0.54f, 0.82f)
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun darkenAccentForLight(accent: Color): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(accent.toArgb(), hsl)
    hsl[2] = hsl[2].coerceIn(0.24f, 0.44f)
    return Color(ColorUtils.HSLToColor(hsl))
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
