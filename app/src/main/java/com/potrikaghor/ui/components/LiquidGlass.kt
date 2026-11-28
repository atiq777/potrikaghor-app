package com.potrikaghor.ui.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.pointer.pointerInput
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
                                alpha = (style.ambientGlowPrimary.alpha * 0.50f).coerceIn(0f, 1f)
                            ),
                            style.specularMid,
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.22f, size.height * 0.15f),
                        radius = (size.maxDimension * 0.72f).coerceAtLeast(1f)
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
 * Lightweight draw-phase ambient backdrop that casts subtle radial light orbs behind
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

/**
 * Lightweight draw-phase floating Liquid Glass header panel designed to sit over scrolling feeds.
 *
 * Uses a vertical frosted gradient (more opaque near the top masthead for effortless text contrast,
 * clearer translucent glass across the lower chips zone so scrolling news softly glimmers through),
 * paired with a subtle top-left specular reflection and a crisp curved bottom glass rim.
 * Zero per-item blur — locked at 60fps on all Android versions.
 */
@Composable
fun Modifier.liquidGlassHeaderPanel(
    style: LiquidGlassStyle = LocalLiquidGlass.current,
    scrollProgress: Float = 0f,
    cornerRadius: Dp = 22.dp,
    borderWidth: Dp = 0.85.dp
): Modifier {
    val reducedMotion = rememberReducedMotion()
    val clampedProgress = scrollProgress.coerceIn(0f, 1f)
    val sheenFactor = if (reducedMotion) 0.72f else 1f
    val panelShape = RoundedCornerShape(bottomStart = cornerRadius, bottomEnd = cornerRadius)

    return this
        .clip(panelShape)
        .drawWithCache {
            val borderPx = borderWidth.toPx().coerceAtLeast(0f)
            val halfBorder = borderPx * 0.5f
            val fillOutline = panelShape.createOutline(size, layoutDirection, this)
            val strokeSize = Size(
                width = (size.width - borderPx).coerceAtLeast(0f),
                height = (size.height - borderPx).coerceAtLeast(0f)
            )
            val strokeOutline = if (borderPx > 0f && strokeSize.width > 0f && strokeSize.height > 0f) {
                panelShape.createOutline(strokeSize, layoutDirection, this)
            } else {
                null
            }

            val topAlphaBoost = 0.05f * clampedProgress
            val bottomAlphaBoost = 0.07f * clampedProgress
            val glassFillBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to style.headerGlassTop.copy(
                        alpha = (style.headerGlassTop.alpha + topAlphaBoost).coerceIn(0f, 0.94f)
                    ),
                    0.46f to style.headerGlassTop.copy(
                        alpha = ((style.headerGlassTop.alpha + style.headerGlassBottom.alpha) * 0.5f + topAlphaBoost)
                            .coerceIn(0f, 0.88f)
                    ),
                    1.0f to style.headerGlassBottom.copy(
                        alpha = (style.headerGlassBottom.alpha + bottomAlphaBoost).coerceIn(0f, 0.82f)
                    )
                ),
                startY = 0f,
                endY = size.height
            )

            val specularBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to style.specularStart.copy(
                        alpha = (style.specularStart.alpha * 0.9f * sheenFactor).coerceIn(0f, 1f)
                    ),
                    0.35f to style.specularMid.copy(
                        alpha = (style.specularMid.alpha * sheenFactor).coerceIn(0f, 1f)
                    ),
                    0.75f to style.specularEnd
                ),
                start = Offset.Zero,
                end = Offset(size.width * 0.85f, size.height * 0.85f)
            )

            val bottomEdgeGleam = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.82f to Color.Transparent,
                    1.0f to style.topEdgeHighlight.copy(
                        alpha = (style.topEdgeHighlight.alpha * (0.16f + 0.12f * clampedProgress) * sheenFactor)
                            .coerceIn(0f, 1f)
                    )
                ),
                startY = 0f,
                endY = size.height
            )

            val rimIntensity = 0.55f + 0.45f * clampedProgress
            val rimBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.55f to style.rimMid.copy(
                        alpha = (style.rimMid.alpha * rimIntensity).coerceIn(0f, 1f)
                    ),
                    0.85f to style.rimTopStart.copy(
                        alpha = (style.rimTopStart.alpha * (0.45f + 0.40f * clampedProgress)).coerceIn(0f, 1f)
                    ),
                    1.0f to style.rimBottomEnd.copy(
                        alpha = (style.rimBottomEnd.alpha * (0.65f + 0.35f * clampedProgress)).coerceIn(0f, 1f)
                    )
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width * 0.25f, size.height)
            )

            onDrawBehind {
                drawOutline(outline = fillOutline, brush = glassFillBrush)
                drawOutline(outline = fillOutline, brush = specularBrush)
                drawOutline(outline = fillOutline, brush = bottomEdgeGleam)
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
 * Tier 2 (Floating Translucent Top Glass Sheet):
 * Wraps a floating top header + filter chip rows so scrolling news cards and imagery can
 * pass smoothly underneath with a realistic translucent frosted glass see-through effect.
 *
 * - Keeps foreground header text, icons, and chips 100% sharp (never blurred).
 * - Intensifies frosted density and curved bottom specular rim cleanly once [isScrolled] is true.
 * - Uses a sibling background touch-absorber layer so stray taps on empty header space never
 *   click hidden cards underneath, while chips, buttons, and horizontal LazyRow drags in Layer 3
 *   work natively without interference.
 */
@Composable
fun LiquidGlassTopOverlay(
    isScrolled: Boolean,
    modifier: Modifier = Modifier,
    style: LiquidGlassStyle = LocalLiquidGlass.current,
    cornerRadius: Dp = 22.dp,
    borderWidth: Dp = 0.85.dp,
    enableBlur: Boolean = true,
    blurRadius: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current
    val panelShape = RoundedCornerShape(bottomStart = cornerRadius, bottomEnd = cornerRadius)
    val scrollStrength by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            tween(durationMillis = MotionTokens.NORMAL_MS, easing = FastOutSlowInEasing)
        },
        label = "glassHeaderScrollStrength"
    )

    val useBackdropRenderEffect = enableBlur &&
        !reducedMotion &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        blurRadius > 0.dp &&
        scrollStrength > 0.05f

    val clampedBlurPx = if (useBackdropRenderEffect) {
        with(density) { blurRadius.coerceIn(1.dp, 20.dp).toPx() }.coerceAtLeast(1f)
    } else {
        0f
    }

    Box(modifier = modifier.clip(panelShape)) {
        // Layer 1: Translucent frosted glass backdrop + optional API 31+ bounded RenderEffect wash.
        // Positioned as a sibling behind foreground content so stray taps on empty header space are
        // absorbed safely without intercepting chips, buttons, or LazyRow horizontal scrolling.
        Box(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { change ->
                                if (!change.isConsumed) {
                                    change.consume()
                                }
                            }
                        }
                    }
                }
                .then(
                    if (useBackdropRenderEffect && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.safeBackdropBlurLayer(clampedBlurPx)
                    } else {
                        Modifier
                    }
                )
                .drawWithCache {
                    val fillOutline = panelShape.createOutline(size, layoutDirection, this)
                    val topAlpha = (style.headerGlassTop.alpha * (0.68f + 0.32f * scrollStrength) + 0.04f * scrollStrength)
                        .coerceIn(0f, 0.90f)
                    val midAlpha = (((style.headerGlassTop.alpha + style.headerGlassBottom.alpha) * 0.5f) *
                        (0.58f + 0.42f * scrollStrength) + 0.04f * scrollStrength)
                        .coerceIn(0f, 0.80f)
                    val bottomAlpha = (style.headerGlassBottom.alpha * (0.48f + 0.52f * scrollStrength) + 0.06f * scrollStrength)
                        .coerceIn(0f, 0.72f)

                    val verticalFrost = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to style.headerGlassTop.copy(alpha = topAlpha),
                            0.50f to style.headerGlassTop.copy(alpha = midAlpha),
                            1.0f to style.headerGlassBottom.copy(alpha = bottomAlpha)
                        ),
                        startY = 0f,
                        endY = size.height
                    )
                    val causticWash = Brush.radialGradient(
                        colors = listOf(
                            style.ambientGlowPrimary.copy(
                                alpha = (style.ambientGlowPrimary.alpha * (0.20f + 0.32f * scrollStrength))
                                    .coerceIn(0f, 1f)
                            ),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.16f, size.height * 0.14f),
                        radius = (size.maxDimension * 0.72f).coerceAtLeast(1f)
                    )
                    onDrawBehind {
                        drawOutline(outline = fillOutline, brush = verticalFrost)
                        drawOutline(outline = fillOutline, brush = causticWash)
                    }
                }
        )

        // Layer 2: Crisp diagonal specular reflection, subtle bottom lip gleam & curved glass rim.
        val sheenFactor = if (reducedMotion) 0.72f else 1f
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val borderPx = borderWidth.toPx().coerceAtLeast(0f)
                    val halfBorder = borderPx * 0.5f
                    val fillOutline = panelShape.createOutline(size, layoutDirection, this)
                    val strokeSize = Size(
                        width = (size.width - borderPx).coerceAtLeast(0f),
                        height = (size.height - borderPx).coerceAtLeast(0f)
                    )
                    val strokeOutline = if (borderPx > 0f && strokeSize.width > 0f && strokeSize.height > 0f) {
                        panelShape.createOutline(strokeSize, layoutDirection, this)
                    } else {
                        null
                    }

                    val specularBrush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to style.specularStart.copy(
                                alpha = (style.specularStart.alpha * 0.72f * sheenFactor * (0.45f + 0.55f * scrollStrength))
                                    .coerceIn(0f, 1f)
                            ),
                            0.38f to style.specularMid.copy(
                                alpha = (style.specularMid.alpha * sheenFactor * (0.45f + 0.55f * scrollStrength))
                                    .coerceIn(0f, 1f)
                            ),
                            0.76f to Color.Transparent
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.78f, size.height * 0.90f)
                    )
                    val bottomEdgeGleam = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.82f to Color.Transparent,
                            1.0f to style.topEdgeHighlight.copy(
                                alpha = (style.topEdgeHighlight.alpha * (0.14f + 0.16f * scrollStrength) * sheenFactor)
                                    .coerceIn(0f, 1f)
                            )
                        ),
                        startY = 0f,
                        endY = size.height
                    )
                    val rimIntensity = 0.40f + 0.60f * scrollStrength
                    val rimBrush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.55f to style.rimMid.copy(
                                alpha = (style.rimMid.alpha * rimIntensity).coerceIn(0f, 1f)
                            ),
                            0.85f to style.rimTopStart.copy(
                                alpha = (style.rimTopStart.alpha * (0.40f + 0.48f * scrollStrength)).coerceIn(0f, 1f)
                            ),
                            1.0f to style.rimBottomEnd.copy(
                                alpha = (style.rimBottomEnd.alpha * (0.55f + 0.45f * scrollStrength)).coerceIn(0f, 1f)
                            )
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.25f, size.height)
                    )
                    onDrawBehind {
                        drawOutline(outline = fillOutline, brush = specularBrush)
                        drawOutline(outline = fillOutline, brush = bottomEdgeGleam)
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

        // Layer 3: Sharp foreground header & filter chips (never blurred).
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

/**
 * Non-interactive soft optical feather strip directly underneath [LiquidGlassTopOverlay]
 * so scrolling cards and headlines ease softly under the translucent header without harsh collision.
 */
@Composable
fun LiquidGlassTopEdgeFeather(
    isScrolled: Boolean,
    modifier: Modifier = Modifier,
    style: LiquidGlassStyle = LocalLiquidGlass.current,
    height: Dp = 10.dp
) {
    val reducedMotion = rememberReducedMotion()
    val strength by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            tween(durationMillis = MotionTokens.NORMAL_MS, easing = FastOutSlowInEasing)
        },
        label = "glassHeaderFeatherStrength"
    )

    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .drawWithCache {
                val topTint = style.shadowTint.copy(
                    alpha = (style.shadowTint.alpha * 0.38f * strength).coerceIn(0f, 0.20f)
                )
                val featherBrush = Brush.verticalGradient(
                    colors = listOf(topTint, Color.Transparent),
                    startY = 0f,
                    endY = size.height
                )
                onDrawBehind {
                    if (strength > 0.01f) {
                        drawRect(brush = featherBrush)
                    }
                }
            }
    )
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
