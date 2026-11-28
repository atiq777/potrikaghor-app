package com.potrikaghor.ui.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.potrikaghor.ui.theme.LiquidGlassStyle
import com.potrikaghor.ui.theme.LocalLiquidGlass

/**
 * Tier 1 (Lightweight Draw-Phase Glass):
 * Applies a translucent frosted fill, top-left specular sheen, and crisp glass rim border
 * strictly in the draw phase (`drawWithCache`) with ZERO per-item blur.
 *
 * Designed for high-density LazyColumn and LazyVerticalGrid items (e.g. 733 directory cards,
 * news feed cards, filter chips) to keep scrolling locked at 60fps across all Android versions.
 */
@Composable
fun Modifier.liquidGlassCard(
    shape: Shape = RoundedCornerShape(18.dp),
    style: LiquidGlassStyle = LocalLiquidGlass.current,
    containerColor: Color = style.cardContainer,
    borderWidth: Dp = 0.85.dp,
    specularStrength: Float = 1f
): Modifier {
    val reducedMotion = rememberReducedMotion()
    val effectiveSpecular = (if (reducedMotion) specularStrength * 0.7f else specularStrength)
        .coerceIn(0f, 1.5f)

    return this
        .clip(shape)
        .drawWithCache {
            val borderPx = borderWidth.toPx().coerceAtLeast(0f)
            val halfBorder = borderPx * 0.5f
            val fillOutline = shape.createOutline(size, layoutDirection, this)
            val strokeSize = Size(
                width = (size.width - borderPx).coerceAtLeast(0f),
                height = (size.height - borderPx).coerceAtLeast(0f)
            )
            val strokeOutline = if (borderPx > 0f && strokeSize.width > 0f && strokeSize.height > 0f) {
                shape.createOutline(strokeSize, layoutDirection, this)
            } else {
                null
            }

            val specularBrush = if (effectiveSpecular > 0.01f) {
                Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to style.specularStart.copy(
                            alpha = (style.specularStart.alpha * effectiveSpecular).coerceIn(0f, 1f)
                        ),
                        0.26f to style.specularMid.copy(
                            alpha = (style.specularMid.alpha * effectiveSpecular).coerceIn(0f, 1f)
                        ),
                        0.62f to style.specularEnd
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width * 0.65f, size.height * 0.55f)
                )
            } else {
                null
            }

            val topCausticBrush = if (effectiveSpecular > 0.01f) {
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to style.topEdgeHighlight.copy(
                            alpha = (style.topEdgeHighlight.alpha * 0.24f * effectiveSpecular).coerceIn(0f, 1f)
                        ),
                        0.14f to Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height
                )
            } else {
                null
            }

            val rimBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to style.rimTopStart,
                    0.46f to style.rimMid,
                    1.0f to style.rimBottomEnd
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )

            onDrawBehind {
                drawOutline(outline = fillOutline, color = containerColor)
                if (specularBrush != null) {
                    drawOutline(outline = fillOutline, brush = specularBrush)
                }
                if (topCausticBrush != null) {
                    drawOutline(outline = fillOutline, brush = topCausticBrush)
                }
                if (strokeOutline != null) {
                    translate(left = halfBorder, top = halfBorder) {
                        drawOutline(
                            outline = strokeOutline,
                            brush = rimBrush,
                            style = Stroke(width = borderPx)
                        )
                    }
                }
            }
        }
}

/**
 * Tier 2 (Floating / Overlay Glass Modifier):
 * Richer glass surface styling for floating bars, top app bars, search bars, FABs,
 * and overlay panels with translucent fill, layered diagonal specular sheen, top-edge
 * caustic reflection, subtle glass rim border, and soft elevation shadow.
 *
 * Intentionally avoids applying [AndroidRenderEffect] directly to the host node so child
 * typography and icons remain razor-sharp. For Android 12+ frosted backdrop diffusion on a
 * dedicated behind-content layer, use the [LiquidGlassSurface] composable.
 */
@Composable
fun Modifier.liquidGlassSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    style: LiquidGlassStyle = LocalLiquidGlass.current,
    containerColor: Color = style.floatingContainer,
    borderWidth: Dp = 0.95.dp,
    shadowElevation: Dp = 6.dp
): Modifier {
    val reducedMotion = rememberReducedMotion()
    val sheenFactor = if (reducedMotion) 0.75f else 1f

    val baseModifier = if (shadowElevation > 0.dp) {
        this.shadow(
            elevation = shadowElevation,
            shape = shape,
            ambientColor = style.shadowTint,
            spotColor = style.shadowTint
        )
    } else {
        this
    }

    return baseModifier
        .clip(shape)
        .drawWithCache {
            val borderPx = borderWidth.toPx().coerceAtLeast(0f)
            val halfBorder = borderPx * 0.5f
            val fillOutline = shape.createOutline(size, layoutDirection, this)
            val strokeSize = Size(
                width = (size.width - borderPx).coerceAtLeast(0f),
                height = (size.height - borderPx).coerceAtLeast(0f)
            )
            val strokeOutline = if (borderPx > 0f && strokeSize.width > 0f && strokeSize.height > 0f) {
                shape.createOutline(strokeSize, layoutDirection, this)
            } else {
                null
            }

            val specularBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to style.specularStart.copy(
                        alpha = (style.specularStart.alpha * sheenFactor).coerceIn(0f, 1f)
                    ),
                    0.28f to style.specularMid.copy(
                        alpha = (style.specularMid.alpha * sheenFactor).coerceIn(0f, 1f)
                    ),
                    0.65f to style.specularEnd,
                    1.0f to style.rimMid.copy(alpha = (style.rimMid.alpha * 0.18f).coerceIn(0f, 1f))
                ),
                start = Offset.Zero,
                end = Offset(size.width * 0.78f, size.height * 0.80f)
            )

            val topCausticBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to style.topEdgeHighlight.copy(
                        alpha = (style.topEdgeHighlight.alpha * 0.34f * sheenFactor).coerceIn(0f, 1f)
                    ),
                    0.18f to Color.Transparent
                ),
                startY = 0f,
                endY = size.height
            )

            val rimBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to style.rimTopStart,
                    0.42f to style.rimMid,
                    1.0f to style.rimBottomEnd
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )

            onDrawBehind {
                drawOutline(outline = fillOutline, color = containerColor)
                drawOutline(outline = fillOutline, brush = specularBrush)
                drawOutline(outline = fillOutline, brush = topCausticBrush)
                if (strokeOutline != null) {
                    translate(left = halfBorder, top = halfBorder) {
                        drawOutline(
                            outline = strokeOutline,
                            brush = rimBrush,
                            style = Stroke(width = borderPx)
                        )
                    }
                }
            }
        }
}

/**
 * Tier 2 (Floating / Overlay Liquid Glass Container):
 * Composable container built for floating navigation capsules, top bars, search bars,
 * FABs, and reader overlay bars.
 *
 * Uses a two-layer structure:
 * 1. A clipped background frosted layer that optionally applies a bounded Android 12+ (API 31+)
 *    [AndroidRenderEffect.createBlurEffect] (`Shader.TileMode.CLAMP`) to diffuse the internal
 *    tinted glass sheen without ever blurring foreground text or icons, falling back cleanly
 *    to translucent glass + specular rim on API 24–30 or when Reduced Motion is active.
 * 2. A crisp specular glass border and sharp foreground [content] layer.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    style: LiquidGlassStyle = LocalLiquidGlass.current,
    containerColor: Color = style.floatingContainer,
    borderWidth: Dp = 0.95.dp,
    shadowElevation: Dp = 6.dp,
    enableBlur: Boolean = false,
    blurRadius: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current
    val useBackdropRenderEffect = enableBlur &&
        !reducedMotion &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        blurRadius > 0.dp

    val clampedBlurPx = if (useBackdropRenderEffect) {
        with(density) { blurRadius.coerceIn(1.dp, 20.dp).toPx() }.coerceAtLeast(1f)
    } else {
        0f
    }

    val containerModifier = if (shadowElevation > 0.dp) {
        modifier.shadow(
            elevation = shadowElevation,
            shape = shape,
            ambientColor = style.shadowTint,
            spotColor = style.shadowTint
        )
    } else {
        modifier
    }

    Box(modifier = containerModifier.clip(shape)) {
        // Layer 1: Translucent frosted fill + optional Android 12+ bounded RenderEffect diffusion.
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (useBackdropRenderEffect && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.safeBackdropBlurLayer(clampedBlurPx)
                    } else {
                        Modifier
                    }
                )
                .drawWithCache {
                    val fillOutline = shape.createOutline(size, layoutDirection, this)
                    val causticWash = Brush.radialGradient(
                        colors = listOf(
                            style.ambientGlowPrimary.copy(
                                alpha = (style.ambientGlowPrimary.alpha * 0.72f).coerceIn(0f, 1f)
                            ),
                            style.specularMid,
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.22f, size.height * 0.15f),
                        radius = (size.maxDimension * 0.78f).coerceAtLeast(1f)
                    )
                    onDrawBehind {
                        drawOutline(outline = fillOutline, color = containerColor)
                        drawOutline(outline = fillOutline, brush = causticWash)
                    }
                }
        )

        // Layer 2: Razor-sharp specular reflection + diagonal glass rim border.
        val sheenFactor = if (reducedMotion) 0.75f else 1f
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val borderPx = borderWidth.toPx().coerceAtLeast(0f)
                    val halfBorder = borderPx * 0.5f
                    val fillOutline = shape.createOutline(size, layoutDirection, this)
                    val strokeSize = Size(
                        width = (size.width - borderPx).coerceAtLeast(0f),
                        height = (size.height - borderPx).coerceAtLeast(0f)
                    )
                    val strokeOutline = if (borderPx > 0f && strokeSize.width > 0f && strokeSize.height > 0f) {
                        shape.createOutline(strokeSize, layoutDirection, this)
                    } else {
                        null
                    }

                    val specularBrush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to style.specularStart.copy(
                                alpha = (style.specularStart.alpha * sheenFactor).coerceIn(0f, 1f)
                            ),
                            0.28f to style.specularMid.copy(
                                alpha = (style.specularMid.alpha * sheenFactor).coerceIn(0f, 1f)
                            ),
                            0.65f to style.specularEnd
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.72f, size.height * 0.75f)
                    )

                    val topCausticBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to style.topEdgeHighlight.copy(
                                alpha = (style.topEdgeHighlight.alpha * 0.34f * sheenFactor).coerceIn(0f, 1f)
                            ),
                            0.18f to Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height
                    )

                    val rimBrush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to style.rimTopStart,
                            0.45f to style.rimMid,
                            1.0f to style.rimBottomEnd
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )

                    onDrawBehind {
                        drawOutline(outline = fillOutline, brush = specularBrush)
                        drawOutline(outline = fillOutline, brush = topCausticBrush)
                        if (strokeOutline != null) {
                            translate(left = halfBorder, top = halfBorder) {
                                drawOutline(
                                    outline = strokeOutline,
                                    brush = rimBrush,
                                    style = Stroke(width = borderPx)
                                )
                            }
                        }
                    }
                }
        )

        // Layer 3: Sharp foreground content (never blurred).
        content()
    }
}

/**
 * Lightweight draw-phase ambient backdrop that casts two subtle radial light orbs behind
 * translucent glass surfaces with zero extra layout nodes.
 */
@Composable
fun Modifier.liquidGlassAmbientBackdrop(
    baseColor: Color,
    style: LiquidGlassStyle = LocalLiquidGlass.current
): Modifier {
    val reducedMotion = rememberReducedMotion()
    val glowScale = if (reducedMotion) 0.65f else 1f

    return this.drawWithCache {
        val primaryRadius = (size.maxDimension * 0.58f).coerceAtLeast(1f)
        val midRadius = (size.maxDimension * 0.44f).coerceAtLeast(1f)
        val secondaryRadius = (size.maxDimension * 0.52f).coerceAtLeast(1f)
        val primaryBrush = Brush.radialGradient(
            colors = listOf(
                style.ambientGlowPrimary.copy(
                    alpha = (style.ambientGlowPrimary.alpha * glowScale).coerceIn(0f, 1f)
                ),
                Color.Transparent
            ),
            center = Offset(size.width * 0.14f, size.height * 0.08f),
            radius = primaryRadius
        )
        val midBrush = Brush.radialGradient(
            colors = listOf(
                style.ambientGlowPrimary.copy(
                    alpha = (style.ambientGlowPrimary.alpha * 0.52f * glowScale).coerceIn(0f, 1f)
                ),
                Color.Transparent
            ),
            center = Offset(size.width * 0.86f, size.height * 0.44f),
            radius = midRadius
        )
        val secondaryBrush = Brush.radialGradient(
            colors = listOf(
                style.ambientGlowSecondary.copy(
                    alpha = (style.ambientGlowSecondary.alpha * glowScale).coerceIn(0f, 1f)
                ),
                Color.Transparent
            ),
            center = Offset(size.width * 0.88f, size.height * 0.84f),
            radius = secondaryRadius
        )
        onDrawBehind {
            drawRect(color = baseColor)
            drawRect(brush = primaryBrush)
            drawRect(brush = midBrush)
            drawRect(brush = secondaryBrush)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun Modifier.safeBackdropBlurLayer(radiusPx: Float): Modifier {
    val safeRadius = radiusPx.coerceIn(1f, 60f)
    return this.graphicsLayer {
        renderEffect = AndroidRenderEffect.createBlurEffect(
            safeRadius,
            safeRadius,
            Shader.TileMode.CLAMP
        ).asComposeRenderEffect()
    }
}
