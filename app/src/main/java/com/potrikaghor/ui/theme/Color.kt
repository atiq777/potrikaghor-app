package com.potrikaghor.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

val InkColor = Color(0xFF141819)
val PaperColor = Color(0xFFF6F2EA)
val FlagRed = Color(0xFFE04332)
val BrandGreen = Color(0xFF0E6B4A)
val SalmonPink = Color(0xFFFF6E6E) // User's requested AMOLED pink/salmon accent

val BrandTeal = Color(0xFF1A5051)
val BrandCoral = Color(0xFFFE5941)
val BrandCream = Color(0xFFFDF2E2)

const val MONO_ACCENT_INDEX = 6
const val CUSTOM_ACCENT_INDEX = 7
const val DEFAULT_CUSTOM_ACCENT_ARGB: Int = 0xFFD93848.toInt()

data class AccentQuadrants(
    val topLeft: Color,
    val topRight: Color,
    val bottomLeft: Color,
    val bottomRight: Color
)

data class AccentPaletteSpec(
    val nameBn: String,
    val primary: Color,
    val quadrants: AccentQuadrants,
    val isMono: Boolean = false
)

val AccentPalettes: List<AccentPaletteSpec> = listOf(
    AccentPaletteSpec(
        nameBn = "ডিপ টিল",
        primary = BrandTeal,
        quadrants = AccentQuadrants(
            topLeft = Color(0xFF0C2D2E),
            topRight = BrandTeal,
            bottomLeft = Color(0xFF3E8485),
            bottomRight = Color(0xFF9AC9C9)
        )
    ),
    AccentPaletteSpec(
        nameBn = "ওশান",
        primary = Color(0xFF0F6B94),
        quadrants = AccentQuadrants(
            topLeft = Color(0xFF073A54),
            topRight = Color(0xFF0F6B94),
            bottomLeft = Color(0xFF3DA5D9),
            bottomRight = Color(0xFF9ED8F5)
        )
    ),
    AccentPaletteSpec(
        nameBn = "ভায়োলেট",
        primary = Color(0xFF6A3FB5),
        quadrants = AccentQuadrants(
            topLeft = Color(0xFF3A1280),
            topRight = Color(0xFF6A3FB5),
            bottomLeft = Color(0xFF9D7DF2),
            bottomRight = Color(0xFFD5C6FF)
        )
    ),
    AccentPaletteSpec(
        nameBn = "অ্যাম্বার",
        primary = Color(0xFFD9622B),
        quadrants = AccentQuadrants(
            topLeft = Color(0xFF6B2D0B),
            topRight = Color(0xFFD9622B),
            bottomLeft = Color(0xFFEFA14E),
            bottomRight = Color(0xFFFAD7A0)
        )
    ),
    AccentPaletteSpec(
        nameBn = "স্যামন",
        primary = SalmonPink,
        quadrants = AccentQuadrants(
            topLeft = Color(0xFF8C1D24),
            topRight = Color(0xFFD9383E),
            bottomLeft = SalmonPink,
            bottomRight = Color(0xFFFFC2BE)
        )
    ),
    AccentPaletteSpec(
        nameBn = "সবুজ",
        primary = BrandGreen,
        quadrants = AccentQuadrants(
            topLeft = Color(0xFF073B27),
            topRight = BrandGreen,
            bottomLeft = Color(0xFF4CA87A),
            bottomRight = Color(0xFFA7E0BE)
        )
    ),
    AccentPaletteSpec(
        nameBn = "মনো",
        primary = InkColor,
        quadrants = AccentQuadrants(
            topLeft = Color(0xFF141819),
            topRight = Color(0xFF4F565E),
            bottomLeft = Color(0xFFAEB6BF),
            bottomRight = Color(0xFFF6F7F9)
        ),
        isMono = true
    )
)

val AccentColors: List<Color> = AccentPalettes.map { it.primary }

val AccentNames: List<String> = AccentPalettes.map { it.nameBn }

val CustomAccentQuickPresets: List<Pair<String, Color>> = listOf(
    "ক্রিমসন" to Color(0xFFC62828),
    "রোজ" to Color(0xFFC2185B),
    "সায়ান" to Color(0xFF00838F),
    "গোল্ড" to Color(0xFFC48B14),
    "ইন্ডিগো" to Color(0xFF3949AB),
    "কোরাল" to BrandCoral,
    "মিন্ট" to Color(0xFF1B8A6B),
    "বেরি" to Color(0xFF8E24AA)
)

fun parseHexColorOrNull(input: String): Int? {
    val clean = input.trim().removePrefix("#")
    if (clean.length != 6) return null
    val rgb = clean.toIntOrNull(16) ?: return null
    return rgb or 0xFF000000.toInt()
}

fun deriveAccentQuadrants(primary: Color): AccentQuadrants {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(primary.toArgb(), hsl)
    val h = hsl[0]
    val s = hsl[1]
    val l = hsl[2]

    val deep = Color(ColorUtils.HSLToColor(floatArrayOf(h, (s * 1.05f).coerceAtMost(1f), (l * 0.48f).coerceIn(0.14f, 0.34f))))
    val mid = Color(ColorUtils.HSLToColor(floatArrayOf(h, (s * 0.95f).coerceAtMost(1f), (l + (1f - l) * 0.32f).coerceIn(0.45f, 0.74f))))
    val soft = Color(ColorUtils.HSLToColor(floatArrayOf(h, (s * 0.80f).coerceAtMost(1f), (l + (1f - l) * 0.66f).coerceIn(0.72f, 0.90f))))
    return AccentQuadrants(
        topLeft = deep,
        topRight = primary.copy(alpha = 1f),
        bottomLeft = mid,
        bottomRight = soft
    )
}

// Sepia palette
val SepiaBackground = Color(0xFFF3EAD3)
val SepiaSurface = Color(0xFFF7EFE0)
val SepiaText = Color(0xFF3B2F1E)
val SepiaTextSecondary = Color(0xFF6B5B43)

// AMOLED palette
val AmoledBackground = Color(0xFF000000)
val AmoledSurface = Color(0xFF0E1717)
val AmoledCard = Color(0xFF12201F)
val AmoledBorder = Color(0xFF1F3332)
