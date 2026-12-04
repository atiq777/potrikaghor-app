package com.potrikaghor.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.ColorUtils
import com.potrikaghor.ui.theme.AccentPaletteSpec
import com.potrikaghor.ui.theme.AccentPalettes
import com.potrikaghor.ui.theme.AccentQuadrants
import com.potrikaghor.ui.theme.CUSTOM_ACCENT_INDEX
import com.potrikaghor.ui.theme.CustomAccentQuickPresets
import com.potrikaghor.ui.theme.InkColor
import com.potrikaghor.ui.theme.LiquidGlassStyle
import com.potrikaghor.ui.theme.deriveAccentQuadrants
import com.potrikaghor.ui.theme.parseHexColorOrNull
import kotlin.math.roundToInt

private val SwatchCornerShape = RoundedCornerShape(16.dp)
private val SwatchInnerShape = RoundedCornerShape(13.5.dp)

private const val CUSTOM_LIGHTNESS_MIN = 0.10f
private const val CUSTOM_LIGHTNESS_MAX = 0.92f

private val RainbowSpectrumColors = listOf(
    Color(0xFF2196F3), // Blue
    Color(0xFF7C4DFF), // Violet
    Color(0xFFE040FB), // Magenta
    Color(0xFFFF3D5A), // Crimson-Red
    Color(0xFFFF7043), // Orange
    Color(0xFFFFCA28), // Amber-Yellow
    Color(0xFF66BB6A), // Green
    Color(0xFF26C6DA), // Cyan
    Color(0xFF2196F3)  // Wrap back to Blue
)

/**
 * 2-row x 4-column grid of rounded-square 4-quadrant tonal accent swatches
 * (6 curated presets + Mono) plus an 8th rainbow "Custom" swatch card.
 */
@Composable
fun AccentPaletteGrid(
    selectedIndex: Int,
    customAccentColor: Color,
    glassStyle: LiquidGlassStyle,
    reducedMotion: Boolean,
    onSelectPreset: (Int) -> Unit,
    onOpenCustomPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Row 1: Presets 0..3
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for (idx in 0 until 4) {
                val spec = AccentPalettes[idx]
                AccentQuadrantSwatchCard(
                    spec = spec,
                    isSelected = selectedIndex == idx,
                    glassStyle = glassStyle,
                    reducedMotion = reducedMotion,
                    onClick = { onSelectPreset(idx) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("accent_swatch_$idx")
                )
            }
        }

        // Row 2: Presets 4..6 (including Mono at index 6) + Custom (index 7)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for (idx in 4 until AccentPalettes.size) {
                val spec = AccentPalettes[idx]
                AccentQuadrantSwatchCard(
                    spec = spec,
                    isSelected = selectedIndex == idx,
                    glassStyle = glassStyle,
                    reducedMotion = reducedMotion,
                    onClick = { onSelectPreset(idx) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("accent_swatch_$idx")
                )
            }

            CustomAccentSwatchCard(
                isSelected = selectedIndex == CUSTOM_ACCENT_INDEX,
                customAccentColor = customAccentColor,
                glassStyle = glassStyle,
                reducedMotion = reducedMotion,
                onClick = onOpenCustomPicker,
                modifier = Modifier
                    .weight(1f)
                    .testTag("accent_swatch_custom")
            )
        }
    }
}

@Composable
private fun AccentQuadrantSwatchCard(
    spec: AccentPaletteSpec,
    isSelected: Boolean,
    glassStyle: LiquidGlassStyle,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val unselectedRim = if (spec.isMono) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = if (glassStyle.isDark) 0.28f else 0.24f)
    } else {
        glassStyle.rimTopStart
    }
    val ringColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else unselectedRim,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
            easing = FastOutSlowInEasing
        ),
        label = "accentSwatchRing"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
            easing = FastOutSlowInEasing
        ),
        label = "accentSwatchLabel"
    )

    Column(
        modifier = modifier
            .semantics { this.selected = isSelected }
            .pressScaleEffect(interactionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.RadioButton,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .aspectRatio(1f)
                .clip(SwatchCornerShape)
                .border(
                    width = if (isSelected) 2.5.dp else if (spec.isMono) 1.dp else 0.85.dp,
                    color = ringColor,
                    shape = SwatchCornerShape
                )
                .padding(if (isSelected) 2.5.dp else 0.dp)
        ) {
            FourQuadrantColorTile(
                quadrants = spec.quadrants,
                shape = if (isSelected) SwatchInnerShape else SwatchCornerShape,
                modifier = Modifier.fillMaxSize()
            )

            if (isSelected) {
                SwatchCheckBadge(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = spec.nameBn,
            style = MaterialTheme.typography.labelMedium,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CustomAccentSwatchCard(
    isSelected: Boolean,
    customAccentColor: Color,
    glassStyle: LiquidGlassStyle,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val ringColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else glassStyle.rimTopStart,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
            easing = FastOutSlowInEasing
        ),
        label = "customSwatchRing"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
            easing = FastOutSlowInEasing
        ),
        label = "customSwatchLabel"
    )

    Column(
        modifier = modifier
            .semantics { this.selected = isSelected }
            .pressScaleEffect(interactionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .aspectRatio(1f)
                .clip(SwatchCornerShape)
                .border(
                    width = if (isSelected) 2.5.dp else 0.85.dp,
                    color = ringColor,
                    shape = SwatchCornerShape
                )
                .padding(if (isSelected) 2.5.dp else 0.dp),
            contentAlignment = Alignment.Center
        ) {
            val tileShape = if (isSelected) SwatchInnerShape else SwatchCornerShape
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(tileShape)
            ) {
                drawRect(
                    brush = Brush.sweepGradient(
                        colors = RainbowSpectrumColors,
                        center = Offset(size.width * 0.5f, size.height * 0.5f)
                    )
                )
                // Gentle radial center depth so the white eyedropper stays crisp
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.24f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = size.minDimension * 0.55f
                    )
                )
                // Subtle top-edge liquid glass sheen
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.34f
                    )
                )
            }

            Icon(
                imageVector = Icons.Filled.Colorize,
                contentDescription = "কাস্টম রঙ বাছুন",
                tint = Color.White,
                modifier = Modifier.size(23.dp)
            )

            if (isSelected) {
                SwatchCheckBadge(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                )
                // Small active custom-color dot in bottom-left for instant recognition
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(customAccentColor)
                        .border(1.5.dp, Color.White, CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "কাস্টম",
            style = MaterialTheme.typography.labelMedium,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FourQuadrantColorTile(
    quadrants: AccentQuadrants,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.clip(shape)
    ) {
        val halfW = size.width / 2f
        val halfH = size.height / 2f
        // Slight 0.5px overlap prevents sub-pixel hairlines between quadrants
        drawRect(
            color = quadrants.topLeft,
            topLeft = Offset.Zero,
            size = Size(halfW + 0.5f, halfH + 0.5f)
        )
        drawRect(
            color = quadrants.topRight,
            topLeft = Offset(halfW, 0f),
            size = Size(size.width - halfW, halfH + 0.5f)
        )
        drawRect(
            color = quadrants.bottomLeft,
            topLeft = Offset(0f, halfH),
            size = Size(halfW + 0.5f, size.height - halfH)
        )
        drawRect(
            color = quadrants.bottomRight,
            topLeft = Offset(halfW, halfH),
            size = Size(size.width - halfW, size.height - halfH)
        )
        // Subtle top glass specular highlight
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.12f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = size.height * 0.30f
            )
        )
    }
}

@Composable
private fun SwatchCheckBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(Color(0xCC2E2828))
            .border(0.75.dp, Color.White.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = "নির্বাচিত",
            tint = Color.White,
            modifier = Modifier.size(13.dp)
        )
    }
}

private fun formatHexColor(argb: Int): String =
    String.format("#%06X", argb and 0xFFFFFF)

@Composable
fun CustomAccentColorDialog(
    initialColor: Color,
    glassStyle: LiquidGlassStyle,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit
) {
    val initialOpaqueArgb = remember(initialColor) { initialColor.toArgb() or 0xFF000000.toInt() }
    val initialHsl = remember(initialOpaqueArgb) {
        FloatArray(3).also { ColorUtils.colorToHSL(initialOpaqueArgb, it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsl[0].coerceIn(0f, 360f)) }
    var saturation by remember { mutableFloatStateOf(initialHsl[1].coerceIn(0f, 1f)) }
    var lightness by remember {
        mutableFloatStateOf(initialHsl[2].coerceIn(CUSTOM_LIGHTNESS_MIN, CUSTOM_LIGHTNESS_MAX))
    }
    var exactHexArgb by remember { mutableStateOf<Int?>(initialOpaqueArgb) }
    var hexInput by remember { mutableStateOf(formatHexColor(initialOpaqueArgb)) }

    val parsedHexArgb = remember(hexInput) { parseHexColorOrNull(hexInput) }
    val isHexValid = parsedHexArgb != null
    val isHexError = !isHexValid

    val sliderArgb = remember(hue, saturation, lightness) {
        ColorUtils.HSLToColor(floatArrayOf(hue, saturation, lightness)) or 0xFF000000.toInt()
    }
    val previewArgb = exactHexArgb ?: sliderArgb
    val previewColor = remember(previewArgb) { Color(previewArgb) }
    val previewQuadrants = remember(previewColor) { deriveAccentQuadrants(previewColor) }
    val previewOnColor = remember(previewColor) {
        if (previewColor.luminance() > 0.48f) InkColor else Color.White
    }
    val hexBadge = remember(previewArgb) { formatHexColor(previewArgb) }

    val dialogSurfaceColor = lerp(
        MaterialTheme.colorScheme.surface,
        glassStyle.floatingContainer,
        0.48f
    ).copy(alpha = if (glassStyle.isDark) 0.94f else 0.96f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(26.dp),
                        style = glassStyle,
                        containerColor = dialogSurfaceColor,
                        borderWidth = 1.dp,
                        shadowElevation = 12.dp
                    )
            ) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        // Dialog Header with Live 4-Quadrant Preview
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FourQuadrantColorTile(
                                quadrants = previewQuadrants,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .size(52.dp)
                                    .border(1.dp, glassStyle.rimTopStart, RoundedCornerShape(14.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "কাস্টম অ্যাকসেন্ট রঙ",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = hexBadge,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(previewColor)
                                            .border(
                                                width = 0.75.dp,
                                                color = glassStyle.rimTopStart,
                                                shape = CircleShape
                                            )
                                            .padding(horizontal = 10.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "নমুনা",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = previewOnColor
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Scrollable Body: Hex Input + Quick Presets + HSL Sliders
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = hexInput,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { ch ->
                                        ch == '#' || ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F'
                                    }.uppercase().take(7)
                                    hexInput = filtered
                                    val parsed = parseHexColorOrNull(filtered)
                                    if (parsed != null) {
                                        exactHexArgb = parsed
                                        val hsl = FloatArray(3)
                                        ColorUtils.colorToHSL(parsed, hsl)
                                        hue = hsl[0].coerceIn(0f, 360f)
                                        saturation = hsl[1].coerceIn(0f, 1f)
                                        lightness = hsl[2].coerceIn(CUSTOM_LIGHTNESS_MIN, CUSTOM_LIGHTNESS_MAX)
                                    }
                                },
                                singleLine = true,
                                label = { Text("হেক্স কোড (#RRGGBB)") },
                                placeholder = { Text("#FF6E6E") },
                                isError = isHexError,
                                supportingText = if (isHexError) {
                                    { Text("সঠিক ৬-অক্ষরের হেক্স কোড লিখুন (যেমন #FF6E6E)") }
                                } else null,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters,
                                    autoCorrectEnabled = false
                                ),
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(previewColor)
                                            .border(1.dp, glassStyle.rimTopStart, CircleShape)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = previewColor,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                    focusedLabelColor = previewColor
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_accent_hex_input")
                            )

                            Text(
                                text = "দ্রুত বাছাই",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // 2 rows x 4 quick presets
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                CustomAccentQuickPresets.chunked(4).forEach { rowPresets ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowPresets.forEach { (label, presetColor) ->
                                            val presetArgb = presetColor.toArgb() or 0xFF000000.toInt()
                                            val isClose = presetArgb == previewArgb
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        val hsl = FloatArray(3)
                                                        ColorUtils.colorToHSL(presetArgb, hsl)
                                                        hue = hsl[0].coerceIn(0f, 360f)
                                                        saturation = hsl[1].coerceIn(0f, 1f)
                                                        lightness = hsl[2].coerceIn(CUSTOM_LIGHTNESS_MIN, CUSTOM_LIGHTNESS_MAX)
                                                        exactHexArgb = presetArgb
                                                        hexInput = formatHexColor(presetArgb)
                                                    }
                                                    .padding(vertical = 4.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(presetColor)
                                                        .border(
                                                            width = if (isClose) 2.dp else 0.75.dp,
                                                            color = if (isClose) MaterialTheme.colorScheme.onSurface else glassStyle.rimTopStart,
                                                            shape = CircleShape
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isClose) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Check,
                                                            contentDescription = null,
                                                            tint = if (presetColor.luminance() > 0.48f) InkColor else Color.White,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = label,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            // Hue slider
                            HslGradientSlider(
                                label = "রঙ (Hue)",
                                valueLabel = "${hue.roundToInt()}°",
                                value = hue,
                                valueRange = 0f..360f,
                                onValueChange = { newHue ->
                                    hue = newHue
                                    exactHexArgb = null
                                    val newArgb = ColorUtils.HSLToColor(floatArrayOf(newHue, saturation, lightness)) or 0xFF000000.toInt()
                                    hexInput = formatHexColor(newArgb)
                                },
                                gradientColors = remember {
                                    listOf(
                                        Color(0xFFFF3B30),
                                        Color(0xFFFFCC00),
                                        Color(0xFF34C759),
                                        Color(0xFF00C7BE),
                                        Color(0xFF007AFF),
                                        Color(0xFFAF52DE),
                                        Color(0xFFFF2D55),
                                        Color(0xFFFF3B30)
                                    )
                                },
                                thumbColor = previewColor
                            )

                            // Saturation slider
                            val grayAtLightness = remember(hue, lightness) {
                                Color(ColorUtils.HSLToColor(floatArrayOf(hue, 0f, lightness)))
                            }
                            val vividAtHue = remember(hue, lightness) {
                                Color(ColorUtils.HSLToColor(floatArrayOf(hue, 1f, lightness)))
                            }
                            HslGradientSlider(
                                label = "গাঢ়তা (Saturation)",
                                valueLabel = "${(saturation * 100).roundToInt()}%",
                                value = saturation,
                                valueRange = 0f..1f,
                                onValueChange = { newSat ->
                                    saturation = newSat
                                    exactHexArgb = null
                                    val newArgb = ColorUtils.HSLToColor(floatArrayOf(hue, newSat, lightness)) or 0xFF000000.toInt()
                                    hexInput = formatHexColor(newArgb)
                                },
                                gradientColors = listOf(grayAtLightness, vividAtHue),
                                thumbColor = previewColor
                            )

                            // Lightness slider (expanded range 10%..92% for full contrast flexibility)
                            val darkAtHue = remember(hue, saturation) {
                                Color(ColorUtils.HSLToColor(floatArrayOf(hue, saturation, CUSTOM_LIGHTNESS_MIN)))
                            }
                            val midAtHue = remember(hue, saturation) {
                                Color(ColorUtils.HSLToColor(floatArrayOf(hue, saturation, 0.50f)))
                            }
                            val lightAtHue = remember(hue, saturation) {
                                Color(ColorUtils.HSLToColor(floatArrayOf(hue, saturation, CUSTOM_LIGHTNESS_MAX)))
                            }
                            HslGradientSlider(
                                label = "উজ্জ্বলতা (Lightness)",
                                valueLabel = "${(lightness * 100).roundToInt()}%",
                                value = lightness,
                                valueRange = CUSTOM_LIGHTNESS_MIN..CUSTOM_LIGHTNESS_MAX,
                                onValueChange = { newLight ->
                                    lightness = newLight
                                    exactHexArgb = null
                                    val newArgb = ColorUtils.HSLToColor(floatArrayOf(hue, saturation, newLight)) or 0xFF000000.toInt()
                                    hexInput = formatHexColor(newArgb)
                                },
                                gradientColors = listOf(darkAtHue, midAtHue, lightAtHue),
                                thumbColor = previewColor
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Action Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("custom_accent_cancel_button")
                            ) {
                                Text("বাতিল")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onApply(previewArgb) },
                                enabled = isHexValid,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = previewColor,
                                    contentColor = previewOnColor
                                ),
                                modifier = Modifier.testTag("custom_accent_apply_button")
                            ) {
                                Text("প্রয়োগ করুন", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HslGradientSlider(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    gradientColors: List<Color>,
    thumbColor: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(gradientColors))
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = thumbColor,
                activeTrackColor = thumbColor.copy(alpha = 0.72f),
                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        )
    }
}
