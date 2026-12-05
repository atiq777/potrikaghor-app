package com.potrikaghor.ui.components

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.potrikaghor.R
import com.potrikaghor.data.ImagePipelineDiagnostic
import com.potrikaghor.data.NewsRepository
import com.potrikaghor.model.NewsItem
import com.potrikaghor.model.Paper
import com.potrikaghor.ui.theme.FlagRed
import com.potrikaghor.ui.theme.GlassDefaults
import com.potrikaghor.ui.theme.LocalLiquidGlass
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.DpOffset
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.shadow.Shadow
import com.potrikaghor.ui.util.BengaliUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Consistent, subtle motion tokens across PotrikaGhor.
 * Fast interaction: ~150–200ms
 * Normal transition: ~200–300ms
 * Content reveal: ~250–350ms
 * Branded breathing cycle: 1200ms (within 1000–1400ms target)
 */
object MotionTokens {
    const val FAST_MS = 160
    const val NORMAL_MS = 220
    const val REVEAL_MS = 280
    const val BREATHING_MS = 1200
}

/**
 * Detects whether the user has enabled Reduced Motion / disabled animator duration scale in system settings.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale == 0f
        } catch (_: Exception) {
            false
        }
    }
}

/**
 * Applies a subtle, draw-phase press scale effect to any existing [InteractionSource]
 * without causing layout shifts or extra recompositions.
 */
fun Modifier.pressScaleEffect(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.98f
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) pressedScale else 1f,
        animationSpec = tween(
            durationMillis = MotionTokens.FAST_MS,
            easing = FastOutSlowInEasing
        ),
        label = "pressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Combines standard Material ripple clickable behavior with a subtle scale press feedback.
 */
fun Modifier.subtleClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.982f,
    indication: Indication? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val activeIndication = indication ?: LocalIndication.current
    this
        .pressScaleEffect(interactionSource = interactionSource, pressedScale = pressedScale)
        .clickable(
            interactionSource = interactionSource,
            indication = activeIndication,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Performs a subtle, one-time fade + upward settle animation in the draw phase (`graphicsLayer`).
 * Does not cause layout jumping and respects Reduced Motion preferences.
 */
@Composable
fun SubtleContentReveal(
    visibleKey: Any? = Unit,
    delayMillis: Int = 0,
    durationMillis: Int = MotionTokens.REVEAL_MS,
    initialOffsetYDp: Dp = 7.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val offsetPx = with(LocalDensity.current) { initialOffsetYDp.toPx() }
    var appeared by remember(visibleKey) { mutableStateOf(reducedMotion) }

    LaunchedEffect(visibleKey, reducedMotion) {
        if (reducedMotion) {
            appeared = true
        } else if (!appeared) {
            if (delayMillis > 0) {
                delay(delayMillis.toLong())
            }
            appeared = true
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else durationMillis,
            easing = LinearOutSlowInEasing
        ),
        label = "revealAlpha"
    )
    val translationY by animateFloatAsState(
        targetValue = if (appeared || reducedMotion) 0f else offsetPx,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else durationMillis,
            easing = FastOutSlowInEasing
        ),
        label = "revealOffsetY"
    )

    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            this.translationY = translationY
        }
    ) {
        content()
    }
}

private object SharedCoilLoaderHolder {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: android.content.Context, newsRepo: NewsRepository): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: ImageLoader.Builder(context.applicationContext)
                .okHttpClient(newsRepo.imageHttpClient)
                .respectCacheHeaders(false)
                .crossfade(MotionTokens.NORMAL_MS)
                .build()
                .also { instance = it }
        }
    }
}

@Composable
fun PaperAvatar(
    paper: Paper,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val seed = if (paper.en.isNotEmpty()) paper.en else paper.bn
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val fallbackColor = BengaliUtils.avatarColor(seed, isDark)
    val firstChar = paper.bn.firstOrNull()?.toString() ?: "প"

    Surface(
        modifier = modifier
            .size(size)
            .shadow(4.dp, RoundedCornerShape(size * 0.28f)),
        shape = RoundedCornerShape(size * 0.28f),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(fallbackColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = firstChar,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    fontSize = (size.value * 0.46f).sp
                )
            }

            if (paper.logoUrl.isNotEmpty()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(paper.logoUrl)
                        .memoryCacheKey(paper.logoUrl)
                        .diskCacheKey(paper.logoUrl)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .crossfade(MotionTokens.FAST_MS)
                        .build(),
                    contentDescription = paper.bn,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}

/**
 * Displays a rectangular article cover/thumbnail image for visual news cards (e.g. 16:9 top cards
 * or 4:3 horizontal feed thumbnails).
 * - Maintains consistent dimensions across loading, success, and fallback states to prevent layout jumping.
 * - Shows a subtle shimmer while resolving or loading.
 * - Smoothly crossfades the loaded image over the skeleton with zero layout shift.
 */
@Composable
fun ArticleCoverImage(
    item: NewsItem,
    paper: Paper,
    newsRepo: NewsRepository,
    modifier: Modifier = Modifier,
    fallbackItems: List<NewsItem> = emptyList(),
    shape: RoundedCornerShape = RoundedCornerShape(12.dp),
    fallbackAvatarSize: Dp = 36.dp
) {
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()
    val imageLoader = remember(context, newsRepo) { SharedCoilLoaderHolder.get(context, newsRepo) }
    val itemKey = remember(item.link, item.title) {
        item.link.ifBlank { "${item.source}:${item.title}" }
    }

    var resolvedImageUrl by remember(itemKey, newsRepo.dataSaverMode) {
        mutableStateOf(
            if (newsRepo.dataSaverMode) null
            else newsRepo.getCachedArticleImage(item, fallbackItems)?.takeIf {
                newsRepo.isValidArticleImageUrl(it, item.link)
            }
        )
    }
    var isResolving by remember(itemKey, newsRepo.dataSaverMode) {
        mutableStateOf(
            !newsRepo.dataSaverMode &&
                resolvedImageUrl == null &&
                !newsRepo.isLookupFailed(item, fallbackItems)
        )
    }
    var imageLoadFailed by remember(itemKey, resolvedImageUrl) {
        mutableStateOf(false)
    }
    var isCoilLoading by remember(itemKey, resolvedImageUrl) {
        mutableStateOf(true)
    }
    var triedHttpsUpgrade by remember(itemKey) {
        mutableStateOf(false)
    }

    LaunchedEffect(itemKey, newsRepo.dataSaverMode) {
        if (newsRepo.dataSaverMode) {
            resolvedImageUrl = null
            isResolving = false
        } else if (resolvedImageUrl == null && !newsRepo.isLookupFailed(item, fallbackItems)) {
            isResolving = true
            val fetched = newsRepo.resolveArticleImage(item, fallbackItems)
            resolvedImageUrl = fetched?.takeIf { newsRepo.isValidArticleImageUrl(it, item.link) }
            isResolving = false
        }
    }

    val imageAlpha by animateFloatAsState(
        targetValue = if (!isCoilLoading && !imageLoadFailed && !resolvedImageUrl.isNullOrBlank()) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
            easing = FastOutSlowInEasing
        ),
        label = "coverImageAlpha"
    )

    Surface(
        modifier = modifier.clip(shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            width = 0.8.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            when {
                isResolving -> {
                    ThumbnailShimmerBox(modifier = Modifier.fillMaxSize())
                }

                !resolvedImageUrl.isNullOrBlank() && !imageLoadFailed -> {
                    val imageUrl = resolvedImageUrl!!
                    if (isCoilLoading || imageAlpha < 0.99f) {
                        ThumbnailShimmerBox(modifier = Modifier.fillMaxSize())
                    }

                    AsyncImage(
                        model = remember(imageUrl) {
                            ImageRequest.Builder(context)
                                .data(imageUrl)
                                .addHeader("User-Agent", NewsRepository.BROWSER_USER_AGENT)
                                .addHeader("Accept", NewsRepository.IMAGE_ACCEPT_HEADER)
                                .memoryCacheKey(imageUrl)
                                .diskCacheKey(imageUrl)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .crossfade(MotionTokens.NORMAL_MS)
                                .build()
                        },
                        imageLoader = imageLoader,
                        contentDescription = item.title,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = imageAlpha },
                        contentScale = ContentScale.Crop,
                        onState = { state ->
                            when (state) {
                                is AsyncImagePainter.State.Loading -> {
                                    isCoilLoading = true
                                }
                                is AsyncImagePainter.State.Success -> {
                                    isCoilLoading = false
                                    NewsRepository.logArticleImagePipeline(
                                        ImagePipelineDiagnostic(
                                            title = item.title,
                                            source = item.source,
                                            originalArticleUrl = item.link,
                                            rssImageUrl = item.imageUrl,
                                            extractedImageUrl = imageUrl,
                                            resolvedPublisherUrl = item.link.takeIf { !it.contains("news.google.com") },
                                            isHttp200Valid = true,
                                            httpStatusDetail = "HTTP 200 (source=${state.result.dataSource})",
                                            loadStatus = "COIL_LOAD_SUCCESS"
                                        )
                                    )
                                }
                                is AsyncImagePainter.State.Error -> {
                                    val err = state.result.throwable
                                    if (imageUrl.startsWith("http://") && !triedHttpsUpgrade) {
                                        triedHttpsUpgrade = true
                                        resolvedImageUrl = "https://" + imageUrl.removePrefix("http://")
                                    } else {
                                        isCoilLoading = false
                                        imageLoadFailed = true
                                        NewsRepository.logArticleImagePipeline(
                                            ImagePipelineDiagnostic(
                                                title = item.title,
                                                source = item.source,
                                                originalArticleUrl = item.link,
                                                rssImageUrl = item.imageUrl,
                                                extractedImageUrl = imageUrl,
                                                resolvedPublisherUrl = item.link.takeIf { !it.contains("news.google.com") },
                                                isHttp200Valid = false,
                                                httpStatusDetail = "COIL_ERROR: ${err.javaClass.simpleName}: ${err.message}",
                                                loadStatus = "COIL_LOAD_FAILURE_FALLBACK_TO_LOGO"
                                            )
                                        )
                                    }
                                }
                                else -> {}
                            }
                        }
                    )
                }

                else -> {
                    val hasSourceIdentity = paper.logoUrl.isNotEmpty() ||
                        (paper.bn.isNotBlank() && paper.bn != "অজানা উৎস") ||
                        paper.en.isNotBlank()

                    if (hasSourceIdentity) {
                        PaperAvatar(
                            paper = paper,
                            size = fallbackAvatarSize
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Article,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(fallbackAvatarSize * 0.8f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Displays a compact square thumbnail for secondary rows, falling back to [PaperAvatar].
 */
@Composable
fun ArticleThumbnail(
    item: NewsItem,
    paper: Paper,
    newsRepo: NewsRepository,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()
    val imageLoader = remember(context, newsRepo) { SharedCoilLoaderHolder.get(context, newsRepo) }
    val itemKey = remember(item.link, item.title) {
        item.link.ifBlank { "${item.source}:${item.title}" }
    }

    var resolvedImageUrl by remember(itemKey, newsRepo.dataSaverMode) {
        mutableStateOf(
            if (newsRepo.dataSaverMode) null
            else newsRepo.getCachedArticleImage(item)?.takeIf {
                newsRepo.isValidArticleImageUrl(it, item.link)
            }
        )
    }
    var isResolving by remember(itemKey, newsRepo.dataSaverMode) {
        mutableStateOf(
            !newsRepo.dataSaverMode &&
                resolvedImageUrl == null &&
                !newsRepo.isLookupFailed(item)
        )
    }
    var imageLoadFailed by remember(itemKey, resolvedImageUrl) {
        mutableStateOf(false)
    }
    var isCoilLoading by remember(itemKey, resolvedImageUrl) {
        mutableStateOf(true)
    }
    var triedHttpsUpgrade by remember(itemKey) {
        mutableStateOf(false)
    }

    LaunchedEffect(itemKey, newsRepo.dataSaverMode) {
        if (newsRepo.dataSaverMode) {
            resolvedImageUrl = null
            isResolving = false
        } else if (resolvedImageUrl == null && !newsRepo.isLookupFailed(item)) {
            isResolving = true
            val fetched = newsRepo.resolveArticleImage(item)
            resolvedImageUrl = fetched?.takeIf { newsRepo.isValidArticleImageUrl(it, item.link) }
            isResolving = false
        }
    }

    val imageAlpha by animateFloatAsState(
        targetValue = if (!isCoilLoading && !imageLoadFailed && !resolvedImageUrl.isNullOrBlank()) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
            easing = FastOutSlowInEasing
        ),
        label = "thumbImageAlpha"
    )

    val cornerShape = RoundedCornerShape(size * 0.28f)

    when {
        isResolving -> {
            ThumbnailShimmerPlaceholder(
                size = size,
                shape = cornerShape,
                modifier = modifier
            )
        }

        !resolvedImageUrl.isNullOrBlank() && !imageLoadFailed -> {
            val imageUrl = resolvedImageUrl!!
            Surface(
                modifier = modifier
                    .size(size)
                    .aspectRatio(1f)
                    .shadow(4.dp, cornerShape),
                shape = cornerShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (isCoilLoading || imageAlpha < 0.99f) {
                        ThumbnailShimmerBox(modifier = Modifier.fillMaxSize())
                    }

                    AsyncImage(
                        model = remember(imageUrl) {
                            ImageRequest.Builder(context)
                                .data(imageUrl)
                                .addHeader("User-Agent", NewsRepository.BROWSER_USER_AGENT)
                                .addHeader("Accept", NewsRepository.IMAGE_ACCEPT_HEADER)
                                .memoryCacheKey(imageUrl)
                                .diskCacheKey(imageUrl)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .crossfade(MotionTokens.NORMAL_MS)
                                .build()
                        },
                        imageLoader = imageLoader,
                        contentDescription = item.title,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(cornerShape)
                            .graphicsLayer { alpha = imageAlpha },
                        contentScale = ContentScale.Crop,
                        onState = { state ->
                            when (state) {
                                is AsyncImagePainter.State.Loading -> {
                                    isCoilLoading = true
                                }
                                is AsyncImagePainter.State.Success -> {
                                    isCoilLoading = false
                                }
                                is AsyncImagePainter.State.Error -> {
                                    val err = state.result.throwable
                                    if (imageUrl.startsWith("http://") && !triedHttpsUpgrade) {
                                        triedHttpsUpgrade = true
                                        resolvedImageUrl = "https://" + imageUrl.removePrefix("http://")
                                    } else {
                                        isCoilLoading = false
                                        imageLoadFailed = true
                                        NewsRepository.logDiag(
                                            "THUMBNAIL_COIL_ERROR | title=\"${item.title.take(40)}\" | url=\"$imageUrl\" | error=\"${err.message}\""
                                        )
                                    }
                                }
                                else -> {}
                            }
                        }
                    )
                }
            }
        }

        else -> {
            PaperAvatar(
                paper = paper,
                size = size,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun ThumbnailShimmerPlaceholder(
    size: Dp,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .size(size)
            .aspectRatio(1f)
            .shadow(4.dp, shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        ThumbnailShimmerBox(modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun ThumbnailShimmerBox(modifier: Modifier = Modifier) {
    val reducedMotion = rememberReducedMotion()
    val baseColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    if (reducedMotion) {
        Box(modifier = modifier.background(baseColor))
        return
    }

    val transition = rememberInfiniteTransition(label = "thumbShimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 320f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "thumbShimmerOffset"
    )

    val highlightColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    val brush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateAnim - 160f, translateAnim - 160f),
        end = Offset(translateAnim, translateAnim)
    )

    Box(modifier = modifier.background(brush))
}

data class NavItemSpec(
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val label: String,
    val badge: Int = 0
)

@Composable
fun NavCapsule(
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    items: List<NavItemSpec>,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null
) {
    val glassStyle = LocalLiquidGlass.current
    val colorScheme = MaterialTheme.colorScheme
    val reducedMotion = rememberReducedMotion()
    val capsuleShape = CircleShape
    val pillShape = CircleShape

    val unselectedTint = if (glassStyle.isDark) {
        Color.White.copy(alpha = 0.86f)
    } else {
        colorScheme.onSurface.copy(alpha = 0.84f)
    }
    val selectedPillBase = glassStyle.activePillContainer.copy(
        alpha = (glassStyle.activePillContainer.alpha + 0.07f).coerceAtMost(0.44f)
    )
    val selectedRimTop = glassStyle.rimTopStart
    val selectedRimMid = glassStyle.rimMid

    val capsuleContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == selectedIndex
                    val interactionSource = remember { MutableInteractionSource() }

                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) selectedPillBase else Color.Transparent,
                        animationSpec = if (reducedMotion) {
                            snap()
                        } else {
                            tween(
                                durationMillis = MotionTokens.NORMAL_MS,
                                easing = FastOutSlowInEasing
                            )
                        },
                        label = "navPillBg"
                    )
                    val pillBorderAlpha by animateFloatAsState(
                        targetValue = if (isSelected) 1f else 0f,
                        animationSpec = if (reducedMotion) {
                            snap()
                        } else {
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        },
                        label = "navPillBorderAlpha"
                    )
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) glassStyle.activePillContent else unselectedTint,
                        animationSpec = if (reducedMotion) {
                            snap()
                        } else {
                            tween(
                                durationMillis = MotionTokens.FAST_MS,
                                easing = FastOutSlowInEasing
                            )
                        },
                        label = "navTint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected && !reducedMotion) 1.07f else 1f,
                        animationSpec = if (reducedMotion) {
                            snap()
                        } else {
                            spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        },
                        label = "navIconScale"
                    )

                    val useSelectedGlassBubble = backdrop != null && isSelected
                    val isDark = colorScheme.background.luminance() < 0.5f
                    val sdkInt = Build.VERSION.SDK_INT
                    val useClearGlassBubble = isSelected &&
                        GlassDefaults.enabled &&
                        GlassDefaults.selectedClearEnabled &&
                        sdkInt >= Build.VERSION_CODES.S
                    val useClearVibrancy = useClearGlassBubble && sdkInt >= Build.VERSION_CODES.TIRAMISU
                    val useClearLens = useClearVibrancy && GlassDefaults.selectedLensEnabled
                    val clearTopAlpha = if (isDark) {
                        GlassDefaults.selectedClearTopAlphaDark
                    } else {
                        GlassDefaults.selectedClearTopAlphaLight
                    }
                    val clearBottomAlpha = if (isDark) {
                        GlassDefaults.selectedClearBottomAlphaDark
                    } else {
                        GlassDefaults.selectedClearBottomAlphaLight
                    }
                    val clearBorderAlpha = if (isDark) {
                        GlassDefaults.selectedClearBorderAlphaDark
                    } else {
                        GlassDefaults.selectedClearBorderAlphaLight
                    }
                    val clearTintBrush = if (useSelectedGlassBubble && useClearGlassBubble) {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = clearTopAlpha),
                                Color.White.copy(alpha = clearBottomAlpha)
                            )
                        )
                    } else {
                        null
                    }
                    val pillBorderStroke = when {
                        useSelectedGlassBubble && useClearGlassBubble -> BorderStroke(
                            width = GlassDefaults.selectedBubbleBorderWidth,
                            color = Color.White.copy(alpha = clearBorderAlpha)
                        )
                        useSelectedGlassBubble -> BorderStroke(
                            width = GlassDefaults.selectedBubbleBorderWidth,
                            color = Color.White.copy(alpha = GlassDefaults.selectedBubbleBorderAlpha)
                        )
                        backdrop == null && pillBorderAlpha > 0.02f -> BorderStroke(
                            width = 0.85.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    selectedRimTop.copy(alpha = selectedRimTop.alpha * pillBorderAlpha),
                                    selectedRimMid.copy(alpha = selectedRimMid.alpha * pillBorderAlpha)
                                )
                            )
                        )
                        else -> null
                    }
                    val bubbleShadowColor = Color.Black.copy(alpha = GlassDefaults.selectedBubbleShadowAlpha)
                    val bubbleFillBrush = if (useSelectedGlassBubble && !useClearGlassBubble) {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = GlassDefaults.selectedBubbleTopAlpha),
                                Color.White.copy(alpha = GlassDefaults.selectedBubbleBottomAlpha)
                            )
                        )
                    } else {
                        null
                    }

                    Surface(
                        modifier = Modifier
                            .then(if (isSelected) Modifier.weight(1f, fill = false) else Modifier)
                            .then(
                                when {
                                    useClearGlassBubble && backdrop != null && clearTintBrush != null -> {
                                        Modifier.drawBackdrop(
                                            backdrop = backdrop,
                                            shape = { pillShape },
                                            highlight = null,
                                            shadow = {
                                                Shadow(
                                                    radius = GlassDefaults.selectedClearShadowRadius,
                                                    offset = DpOffset(0.dp, GlassDefaults.selectedClearShadowOffsetY),
                                                    color = Color.Black,
                                                    alpha = GlassDefaults.selectedClearShadowAlpha
                                                )
                                            },
                                            effects = {
                                                if (useClearVibrancy) {
                                                    vibrancy()
                                                }
                                                blur(GlassDefaults.selectedBlurRadius.toPx())
                                                if (useClearLens) {
                                                    lens(
                                                        refractionHeight = GlassDefaults.selectedRefractionHeight.toPx(),
                                                        refractionAmount = GlassDefaults.selectedRefractionAmount.toPx()
                                                    )
                                                }
                                            },
                                            onDrawSurface = {
                                                drawRect(brush = clearTintBrush)
                                            }
                                        )
                                    }
                                    useSelectedGlassBubble -> {
                                        Modifier.shadow(
                                            elevation = GlassDefaults.selectedBubbleShadowElevation,
                                            shape = pillShape,
                                            ambientColor = bubbleShadowColor,
                                            spotColor = bubbleShadowColor
                                        )
                                    }
                                    else -> {
                                        Modifier
                                    }
                                }
                            )
                            .testTag("nav_tab_$index")
                            .semantics { selected = isSelected }
                            .pressScaleEffect(interactionSource = interactionSource, pressedScale = 0.94f)
                            .clip(pillShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = LocalIndication.current,
                                role = Role.Tab
                            ) { onSelectIndex(index) },
                        shape = pillShape,
                        color = if (backdrop != null) Color.Transparent else bgColor,
                        border = pillBorderStroke
                    ) {
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .drawBehind {
                                    if (bubbleFillBrush != null) {
                                        drawRect(brush = bubbleFillBrush)
                                    } else if (backdrop == null && pillBorderAlpha > 0.02f) {
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    glassStyle.topEdgeHighlight.copy(
                                                        alpha = (glassStyle.topEdgeHighlight.alpha * 0.30f * pillBorderAlpha)
                                                            .coerceIn(0f, 1f)
                                                    ),
                                                    Color.Transparent
                                                ),
                                                startY = 0f,
                                                endY = size.height * 0.42f
                                            )
                                        )
                                    }
                                }
                                .animateContentSize(
                                    animationSpec = if (reducedMotion) {
                                        snap()
                                    } else {
                                        spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    }
                                )
                                .padding(horizontal = if (isSelected) 11.dp else 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (item.badge > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = FlagRed, contentColor = Color.White) {
                                            Text(BengaliUtils.bnDigits(item.badge), fontSize = 9.5.sp)
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) item.selectedIcon else item.icon,
                                        contentDescription = item.label,
                                        tint = tint,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = if (isSelected) item.selectedIcon else item.icon,
                                    contentDescription = item.label,
                                    tint = tint,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                )
                            }

                            AnimatedVisibility(
                                visible = isSelected,
                                enter = if (reducedMotion) {
                                    fadeIn(snap())
                                } else {
                                    expandHorizontally(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) + fadeIn(
                                        animationSpec = tween(
                                            durationMillis = MotionTokens.FAST_MS,
                                            easing = FastOutSlowInEasing
                                        )
                                    )
                                },
                                exit = if (reducedMotion) {
                                    fadeOut(snap())
                                } else {
                                    shrinkHorizontally(
                                        animationSpec = tween(
                                            durationMillis = MotionTokens.FAST_MS,
                                            easing = FastOutSlowInEasing
                                        )
                                    ) + fadeOut(
                                        animationSpec = tween(
                                            durationMillis = 120,
                                            easing = FastOutSlowInEasing
                                        )
                                    )
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = item.label,
                                        color = tint,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        if (backdrop == null) {
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nav_capsule"),
                shape = capsuleShape,
                style = glassStyle,
                containerColor = glassStyle.navCapsuleContainer,
                borderWidth = 1.dp,
                shadowElevation = 8.dp,
                enableBlur = true,
                blurRadius = 12.dp
            ) {
                capsuleContent()
            }
        } else {
            val isDark = colorScheme.background.luminance() < 0.5f
            val sdkInt = Build.VERSION.SDK_INT
            val useBlur = GlassDefaults.enabled && sdkInt >= Build.VERSION_CODES.S
            val useFullLiquidGlass = useBlur &&
                GlassDefaults.lensEnabled &&
                sdkInt >= Build.VERSION_CODES.TIRAMISU
            val surfaceColor = colorScheme.surface
            val tintColor = if (isDark) {
                surfaceColor.copy(alpha = GlassDefaults.tintAlphaDark)
            } else {
                Color.White.copy(alpha = GlassDefaults.tintAlphaLight)
            }
            val borderColor = if (isDark) {
                colorScheme.outline.copy(alpha = GlassDefaults.borderAlphaDark)
            } else {
                Color.White.copy(alpha = GlassDefaults.borderAlpha)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nav_capsule")
                    .shadow(
                        elevation = 8.dp,
                        shape = capsuleShape,
                        ambientColor = glassStyle.shadowTint,
                        spotColor = glassStyle.shadowTint
                    )
                    .then(
                        if (useBlur) {
                            Modifier.drawBackdrop(
                                backdrop = backdrop,
                                shape = { capsuleShape },
                                highlight = null,
                                shadow = null,
                                effects = {
                                    if (useFullLiquidGlass) {
                                        vibrancy()
                                        blur(GlassDefaults.blurRadius.toPx())
                                        lens(
                                            refractionHeight = GlassDefaults.refractionHeight.toPx(),
                                            refractionAmount = GlassDefaults.refractionAmount.toPx()
                                        )
                                    } else {
                                        blur(GlassDefaults.blurRadius.toPx())
                                    }
                                },
                                onDrawSurface = {
                                    drawRect(tintColor)
                                }
                            )
                        } else {
                            Modifier
                                .clip(capsuleShape)
                                .background(
                                    color = surfaceColor.copy(alpha = GlassDefaults.fallbackTintAlpha),
                                    shape = capsuleShape
                                )
                        }
                    )
                    .border(
                        width = GlassDefaults.borderWidth,
                        color = borderColor,
                        shape = capsuleShape
                    )
            ) {
                capsuleContent()
            }
        }
    }
}

/**
 * Reusable top glass panel for main tabs (Coverage, My Papers, Bookmarks, Settings).
 * Draws a single frosted/liquid glass surface using Kyant Backdrop with bottom-only rounded corners
 * (22.dp), a 1.dp border along the bottom edge and bottom corners, background touch absorption,
 * and a solid surface fallback when [backdrop] is null, API < 31, or glass is disabled.
 */
@Composable
fun GlassTopPanel(
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f
    val sdkInt = Build.VERSION.SDK_INT
    val canUseTopBlur = GlassDefaults.enabled &&
        GlassDefaults.topEnabled &&
        sdkInt >= Build.VERSION_CODES.S
    val useTopVibrancy = canUseTopBlur && sdkInt >= Build.VERSION_CODES.TIRAMISU
    val useTopLens = useTopVibrancy && GlassDefaults.topLensEnabled
    val surfaceColor = colorScheme.surface
    val topTintColor = if (isDark) {
        surfaceColor.copy(alpha = GlassDefaults.topTintAlphaDark)
    } else {
        Color.White.copy(alpha = GlassDefaults.topTintAlphaLight)
    }
    val topBorderColor = if (isDark) {
        colorScheme.outline.copy(alpha = GlassDefaults.borderAlphaDark)
    } else {
        Color.White.copy(alpha = GlassDefaults.borderAlpha)
    }
    val topPanelShape = RoundedCornerShape(
        bottomStart = cornerRadius,
        bottomEnd = cornerRadius
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (canUseTopBlur && backdrop != null) {
                    Modifier.drawBackdrop(
                        backdrop = backdrop,
                        shape = { topPanelShape },
                        highlight = null,
                        shadow = null,
                        effects = {
                            if (useTopVibrancy) {
                                vibrancy()
                            }
                            blur(GlassDefaults.topBlurRadius.toPx())
                            if (useTopLens) {
                                lens(
                                    refractionHeight = GlassDefaults.refractionHeight.toPx(),
                                    refractionAmount = GlassDefaults.refractionAmount.toPx()
                                )
                            }
                        },
                        onDrawSurface = {
                            drawRect(topTintColor)
                        }
                    )
                } else {
                    Modifier
                        .clip(topPanelShape)
                        .background(
                            color = surfaceColor.copy(alpha = GlassDefaults.fallbackTintAlpha),
                            shape = topPanelShape
                        )
                }
            )
            .drawWithCache {
                val strokePx = GlassDefaults.borderWidth.toPx()
                val half = strokePx * 0.5f
                val w = size.width
                val h = size.height
                val r = (cornerRadius.toPx() - half)
                    .coerceIn(0f, minOf(w * 0.5f, (h - half).coerceAtLeast(0f)))
                val borderPath = Path().apply {
                    if (r > 0f) {
                        arcTo(
                            rect = Rect(
                                left = half,
                                top = h - half - 2f * r,
                                right = half + 2f * r,
                                bottom = h - half
                            ),
                            startAngleDegrees = 180f,
                            sweepAngleDegrees = -90f,
                            forceMoveTo = true
                        )
                        lineTo(w - half - r, h - half)
                        arcTo(
                            rect = Rect(
                                left = w - half - 2f * r,
                                top = h - half - 2f * r,
                                right = w - half,
                                bottom = h - half
                            ),
                            startAngleDegrees = 90f,
                            sweepAngleDegrees = -90f,
                            forceMoveTo = false
                        )
                    } else {
                        moveTo(half, h - half)
                        lineTo(w - half, h - half)
                    }
                }
                onDrawWithContent {
                    drawContent()
                    if (strokePx > 0f && w > 0f && h > 0f) {
                        drawPath(
                            path = borderPath,
                            color = topBorderColor,
                            style = Stroke(width = strokePx)
                        )
                    }
                }
            }
    ) {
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
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val glassStyle = LocalLiquidGlass.current
    SubtleContentReveal(
        visibleKey = title,
        durationMillis = MotionTokens.NORMAL_MS,
        initialOffsetYDp = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.liquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    style = glassStyle,
                    containerColor = glassStyle.activePillContainer,
                    borderWidth = 0.85.dp
                )
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = glassStyle.activePillContent,
                    modifier = Modifier
                        .padding(14.dp)
                        .size(34.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                val btnInteraction = remember { MutableInteractionSource() }
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    interactionSource = btnInteraction,
                    modifier = Modifier.pressScaleEffect(btnInteraction, pressedScale = 0.96f),
                    shape = CircleShape
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun SkeletonCard(modifier: Modifier = Modifier) {
    val reducedMotion = rememberReducedMotion()
    val glassStyle = LocalLiquidGlass.current
    val alpha = if (reducedMotion) {
        0.38f
    } else {
        val transition = rememberInfiniteTransition(label = "skeleton")
        val animatedAlpha by transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "skeletonAlpha"
        )
        animatedAlpha
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .liquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                style = glassStyle,
                containerColor = glassStyle.cardContainer.copy(
                    alpha = (glassStyle.cardContainer.alpha * (0.65f + 0.55f * alpha)).coerceIn(0.22f, 0.72f)
                ),
                borderWidth = 0.85.dp
            )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.4f)
                    .height(12.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f), CircleShape)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(16.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f), CircleShape)
            )
            Spacer(modifier = Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .height(16.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f), CircleShape)
            )
        }
    }
}

/**
 * Unified PotrikaGhor Branded Loader ('প' letter animation).
 *
 * Animates the Bengali 'প' (Potrika) letter using [Animatable] and [infiniteRepeatable] with:
 * 1. Floating (vertical offset: -6dp <-> +6dp, scaled proportionally for compact sizes)
 * 2. Fading (alpha: 0.48f <-> 1.0f)
 * 3. Breathing (scale / puff-slim: 0.88f <-> 1.12f)
 *
 * Respects [rememberReducedMotion] for accessibility.
 */
@Composable
fun PotrikaGhorLoader(
    modifier: Modifier = Modifier,
    size: Dp = 74.dp,
    message: String = "",
    subtitle: String? = null
) {
    val reducedMotion = rememberReducedMotion()
    val brandCoral = Color(0xFFF04E37)
    val isCompact = size <= 28.dp && message.isBlank() && subtitle.isNullOrBlank()
    val maxFloatDp = if (isCompact) 2.2f else 6.0f

    val floatOffset = remember { Animatable(0f) }
    val fadeAlpha = remember { Animatable(1f) }
    val breathScale = remember { Animatable(1f) }

    LaunchedEffect(reducedMotion, maxFloatDp) {
        if (reducedMotion) {
            floatOffset.snapTo(0f)
            fadeAlpha.snapTo(1f)
            breathScale.snapTo(1f)
        } else {
            launch {
                floatOffset.snapTo(-maxFloatDp)
                floatOffset.animateTo(
                    targetValue = maxFloatDp,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = MotionTokens.BREATHING_MS,
                            easing = FastOutSlowInEasing
                        ),
                        repeatMode = RepeatMode.Reverse
                    )
                )
            }
            launch {
                fadeAlpha.snapTo(0.48f)
                fadeAlpha.animateTo(
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = MotionTokens.BREATHING_MS,
                            easing = FastOutSlowInEasing
                        ),
                        repeatMode = RepeatMode.Reverse
                    )
                )
            }
            launch {
                breathScale.snapTo(0.88f)
                breathScale.animateTo(
                    targetValue = 1.12f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = MotionTokens.BREATHING_MS,
                            easing = FastOutSlowInEasing
                        ),
                        repeatMode = RepeatMode.Reverse
                    )
                )
            }
        }
    }

    val currentOffsetDp = floatOffset.value
    val currentAlpha = fadeAlpha.value
    val currentScale = breathScale.value
    val glowAlpha = if (reducedMotion) 0.08f else (0.05f + (currentAlpha - 0.48f) * 0.18f).coerceIn(0.04f, 0.16f)
    val textAlpha = if (reducedMotion) 1.0f else (0.72f + (currentAlpha - 0.48f) * 0.53f).coerceIn(0.70f, 1.0f)

    if (isCompact) {
        Box(
            modifier = modifier
                .size(size)
                .testTag("potrikaghor_loader"),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.potrikaghor_logo),
                contentDescription = "পত্রিকাঘর লোড হচ্ছে",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(size)
                    .offset(y = currentOffsetDp.dp)
                    .graphicsLayer {
                        scaleX = currentScale
                        scaleY = currentScale
                        alpha = currentAlpha
                    }
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .testTag("potrikaghor_loader"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(size + 28.dp)
                .drawBehind {
                    val radius = this.size.minDimension * 0.52f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                brandCoral.copy(alpha = glowAlpha),
                                brandCoral.copy(alpha = glowAlpha * 0.35f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.potrikaghor_logo),
                contentDescription = "পত্রিকাঘর লোড হচ্ছে",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(size)
                    .offset(y = currentOffsetDp.dp)
                    .graphicsLayer {
                        scaleX = currentScale
                        scaleY = currentScale
                        alpha = currentAlpha
                    }
            )
        }

        if (message.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = textAlpha }
            )
        }

        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer { alpha = textAlpha * 0.9f }
            )
        }
    }
}

/**
 * Reusable PotrikaGhor Branded Breathing Loading Indicator.
 * Delegates to [PotrikaGhorLoader] for a unified branded loading experience across all screens.
 */
@Composable
fun BrandedLoadingIndicator(
    message: String = "লোড হচ্ছে...",
    subtitle: String? = null,
    logoSize: Dp = 74.dp,
    modifier: Modifier = Modifier
) {
    PotrikaGhorLoader(
        modifier = modifier,
        size = logoSize,
        message = message,
        subtitle = subtitle
    )
}

/**
 * Subtle, zero-blur "পঠিত" indicator badge for already-read articles across feeds.
 */
@Composable
fun ReadStatusBadge(
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(colorScheme.onSurfaceVariant.copy(alpha = 0.12f))
            .border(
                width = 0.6.dp,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.24f),
                shape = CircleShape
            )
            .padding(horizontal = 6.dp, vertical = 1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "পঠিত",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                lineHeight = 12.sp
            ),
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.88f),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}


