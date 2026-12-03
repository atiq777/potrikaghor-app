package com.potrikaghor.ui.screens

import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.shadow.Shadow
import com.potrikaghor.data.AppStateRepository
import com.potrikaghor.data.CachedCoverageResult
import com.potrikaghor.data.NewsRepository
import com.potrikaghor.model.Coverage
import com.potrikaghor.model.NewsItem
import com.potrikaghor.model.Paper
import com.potrikaghor.ui.components.EmptyState
import com.potrikaghor.ui.components.GlassTopPanel
import com.potrikaghor.ui.components.MotionTokens
import com.potrikaghor.ui.components.PaperAvatar
import com.potrikaghor.ui.components.SkeletonCard
import com.potrikaghor.ui.components.liquidGlassAmbientBackdrop
import com.potrikaghor.ui.components.liquidGlassCard
import com.potrikaghor.ui.components.pressScaleEffect
import com.potrikaghor.ui.components.rememberReducedMotion
import com.potrikaghor.ui.components.subtleClickable
import com.potrikaghor.ui.theme.GlassDefaults
import com.potrikaghor.ui.theme.LiquidGlassStyle
import com.potrikaghor.ui.theme.LocalLiquidGlass
import com.potrikaghor.ui.util.BengaliUtils
import com.potrikaghor.ui.util.StoryQuickActions
import kotlinx.coroutines.launch

enum class CoverageBodyState {
    LOADING,
    ERROR,
    EMPTY,
    CONTENT
}

enum class CoverageEnterAction {
    SHOW_CACHED_ONLY,
    BACKGROUND_REFRESH,
    INITIAL_LOAD
}

data class CoverageUiStateSnapshot(
    val coverageList: List<Coverage> = emptyList(),
    val manyCoverage: List<Coverage> = emptyList(),
    val fewCoverage: List<Coverage> = emptyList(),
    val originalItems: List<NewsItem> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMsg: String? = null,
    val fetchedAtMs: Long = 0L
)

const val COVERAGE_LOAD_ERROR_MESSAGE = "কভারেজ লোড করা যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করুন।"

fun resolveCoverageEnterAction(
    cached: CachedCoverageResult?,
    isCacheFresh: Boolean,
    returningFromReader: Boolean = false
): CoverageEnterAction {
    if (cached == null || cached.coverageList.isEmpty()) {
        return CoverageEnterAction.INITIAL_LOAD
    }
    if (returningFromReader || isCacheFresh) {
        return CoverageEnterAction.SHOW_CACHED_ONLY
    }
    return CoverageEnterAction.BACKGROUND_REFRESH
}

fun createInitialCoverageSnapshot(cached: CachedCoverageResult?): CoverageUiStateSnapshot {
    return if (cached != null && cached.coverageList.isNotEmpty()) {
        CoverageUiStateSnapshot(
            coverageList = cached.coverageList,
            manyCoverage = cached.manyCoverage,
            fewCoverage = cached.fewCoverage,
            originalItems = cached.originalItems,
            isLoading = false,
            isRefreshing = false,
            errorMsg = null,
            fetchedAtMs = cached.fetchedAtMs
        )
    } else {
        CoverageUiStateSnapshot(
            coverageList = emptyList(),
            manyCoverage = emptyList(),
            fewCoverage = emptyList(),
            originalItems = emptyList(),
            isLoading = true,
            isRefreshing = false,
            errorMsg = null,
            fetchedAtMs = 0L
        )
    }
}

fun beginCoverageRefreshState(current: CoverageUiStateSnapshot): CoverageUiStateSnapshot {
    return if (current.coverageList.isNotEmpty()) {
        current.copy(isLoading = false, isRefreshing = true, errorMsg = null)
    } else {
        current.copy(isLoading = true, isRefreshing = false, errorMsg = null)
    }
}

fun applyCoverageLoadResult(
    current: CoverageUiStateSnapshot,
    newResult: CachedCoverageResult?,
    errorMessage: String? = null
): CoverageUiStateSnapshot {
    return if (newResult != null) {
        CoverageUiStateSnapshot(
            coverageList = newResult.coverageList,
            manyCoverage = newResult.manyCoverage,
            fewCoverage = newResult.fewCoverage,
            originalItems = newResult.originalItems,
            isLoading = false,
            isRefreshing = false,
            errorMsg = null,
            fetchedAtMs = newResult.fetchedAtMs
        )
    } else if (current.coverageList.isNotEmpty()) {
        // Stale-while-revalidate failure: preserve existing results and never blank the screen
        current.copy(
            isLoading = false,
            isRefreshing = false,
            errorMsg = null
        )
    } else {
        current.copy(
            isLoading = false,
            isRefreshing = false,
            errorMsg = errorMessage ?: COVERAGE_LOAD_ERROR_MESSAGE
        )
    }
}

fun resolveCoverageBodyState(snapshot: CoverageUiStateSnapshot): CoverageBodyState {
    return when {
        snapshot.coverageList.isNotEmpty() -> CoverageBodyState.CONTENT
        snapshot.isLoading -> CoverageBodyState.LOADING
        snapshot.errorMsg != null -> CoverageBodyState.ERROR
        else -> CoverageBodyState.EMPTY
    }
}

internal fun coverageStableKey(prefix: String, index: Int, coverage: Coverage): String {
    val firstLink = coverage.items.firstOrNull()?.link?.takeIf { it.isNotBlank() }
    return if (firstLink != null) {
        "${prefix}_${firstLink}"
    } else {
        "${prefix}_${index}_${coverage.headline.hashCode()}"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverageScreen(
    appRepo: AppStateRepository,
    newsRepo: NewsRepository,
    onOpenReader: (Paper, String, String) -> Unit,
    backdrop: LayerBackdrop? = null
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val stateHolder = newsRepo.coverageStateHolder

    var isIntl by remember { mutableStateOf(stateHolder.isIntl) }
    val selectedTopic by remember { mutableStateOf(stateHolder.selectedTopic) }
    val activeKey = remember(isIntl, selectedTopic) {
        newsRepo.coverageCacheKey(isIntl, selectedTopic)
    }

    var uiState by remember(activeKey) {
        val cached = newsRepo.getCachedCoverageResult(isIntl, selectedTopic)
        mutableStateOf(createInitialCoverageSnapshot(cached))
    }

    val listState = remember(activeKey) {
        val savedPos = stateHolder.getScrollPosition(activeKey)
        LazyListState(
            firstVisibleItemIndex = savedPos.firstVisibleItemIndex,
            firstVisibleItemScrollOffset = savedPos.firstVisibleItemScrollOffset
        )
    }

    DisposableEffect(activeKey, listState) {
        onDispose {
            stateHolder.isIntl = isIntl
            stateHolder.selectedTopic = selectedTopic
            stateHolder.saveScrollPosition(
                cacheKey = activeKey,
                index = listState.firstVisibleItemIndex,
                offset = listState.firstVisibleItemScrollOffset
            )
        }
    }

    suspend fun performLoad(forceRefresh: Boolean) {
        uiState = beginCoverageRefreshState(uiState)
        stateHolder.isLoading = uiState.isLoading
        stateHolder.isRefreshing = uiState.isRefreshing
        stateHolder.errorMsg = uiState.errorMsg
        try {
            val result = newsRepo.fetchCoverageCached(
                intl = isIntl,
                filterQuery = selectedTopic,
                forceRefresh = forceRefresh
            )
            uiState = applyCoverageLoadResult(uiState, newResult = result)
            stateHolder.lastSuccessfulResult = result
        } catch (_: Exception) {
            uiState = applyCoverageLoadResult(
                current = uiState,
                newResult = null,
                errorMessage = COVERAGE_LOAD_ERROR_MESSAGE
            )
        } finally {
            stateHolder.isLoading = uiState.isLoading
            stateHolder.isRefreshing = uiState.isRefreshing
            stateHolder.errorMsg = uiState.errorMsg
        }
    }

    fun triggerManualRefresh() {
        scope.launch {
            performLoad(forceRefresh = true)
        }
    }

    LaunchedEffect(activeKey) {
        stateHolder.isIntl = isIntl
        stateHolder.selectedTopic = selectedTopic
        val wasReturningFromReader = stateHolder.consumeReturningFromReader()

        val cached = newsRepo.getCachedCoverageResult(isIntl, selectedTopic)
        val isFresh = newsRepo.isCoverageCacheFresh(isIntl, selectedTopic)
        val action = resolveCoverageEnterAction(
            cached = cached,
            isCacheFresh = isFresh,
            returningFromReader = wasReturningFromReader
        )

        when (action) {
            CoverageEnterAction.SHOW_CACHED_ONLY -> {
                if (cached != null) {
                    uiState = applyCoverageLoadResult(uiState, newResult = cached)
                    stateHolder.lastSuccessfulResult = cached
                    stateHolder.isLoading = false
                    stateHolder.isRefreshing = false
                    stateHolder.errorMsg = null
                }
            }
            CoverageEnterAction.BACKGROUND_REFRESH -> {
                if (cached != null && uiState.coverageList.isEmpty()) {
                    uiState = createInitialCoverageSnapshot(cached)
                }
                performLoad(forceRefresh = true)
            }
            CoverageEnterAction.INITIAL_LOAD -> {
                performLoad(forceRefresh = false)
            }
        }
    }

    // Silently refresh stale coverage when returning to the app from background (ON_RESUME)
    val lifecycleOwner = LocalLifecycleOwner.current
    var wasAppStopped by remember { mutableStateOf(false) }
    val checkStaleOnResume by rememberUpdatedState {
        if (stateHolder.returningFromReader) return@rememberUpdatedState
        val cached = newsRepo.getCachedCoverageResult(isIntl, selectedTopic)
        val isFresh = newsRepo.isCoverageCacheFresh(isIntl, selectedTopic)
        if (cached != null && cached.coverageList.isNotEmpty() && !isFresh &&
            !uiState.isLoading && !uiState.isRefreshing
        ) {
            scope.launch {
                performLoad(forceRefresh = true)
            }
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> wasAppStopped = true
                Lifecycle.Event.ON_RESUME -> {
                    if (wasAppStopped) {
                        wasAppStopped = false
                        checkStaleOnResume()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val appState by appRepo.state.collectAsState()
    val (manyCoverage, fewCoverage) = remember(
        uiState.coverageList,
        uiState.manyCoverage,
        uiState.fewCoverage,
        appState.mutedKeywords
    ) {
        if (appState.mutedKeywords.isEmpty()) {
            Pair(uiState.manyCoverage, uiState.fewCoverage)
        } else {
            val filtered = uiState.coverageList.filter { cov ->
                cov.items.none { appRepo.isMuted(it.title, it.snippet) }
            }
            Pair(
                filtered.filter { it.count >= 3 },
                filtered.filter { it.count == 2 }
            )
        }
    }

    val isBusy = uiState.isLoading || uiState.isRefreshing
    val refreshRotation = if (isBusy && !reducedMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "covRefreshSpin")
        val angle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "covRefreshAngle"
        )
        angle
    } else {
        0f
    }
    val refreshInteraction = remember { MutableInteractionSource() }
    val glassStyle = LocalLiquidGlass.current
    val density = LocalDensity.current
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = if (headerHeightPx > 0) {
        with(density) { headerHeightPx.toDp() }
    } else {
        164.dp
    }
    val canUseBackdrop = GlassDefaults.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val useGlassBubble = backdrop != null
    val bodyState = resolveCoverageBodyState(uiState)

    Box(modifier = Modifier.fillMaxSize()) {
        // Layer 1 (Full-bleed scrolling content): recorded as the shared LayerBackdrop source
        // so both the top GlassTopPanel (Layer 2) and bottom NavCapsule blur the scrolling list.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (canUseBackdrop && backdrop != null) {
                        Modifier.layerBackdrop(backdrop)
                    } else {
                        Modifier
                    }
                )
                .liquidGlassAmbientBackdrop(baseColor = MaterialTheme.colorScheme.background)
        ) {
            Crossfade(
                targetState = bodyState,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
                    easing = FastOutSlowInEasing
                ),
                label = "coverageBodyCrossfade"
            ) { state ->
                when (state) {
                    CoverageBodyState.LOADING -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = headerHeightDp + 4.dp, bottom = 82.dp)
                        ) {
                            item(key = "coverage_branded_loader") {
                                com.potrikaghor.ui.components.BrandedLoadingIndicator(
                                    message = "আপনার খবর সাজানো হচ্ছে...",
                                    logoSize = 72.dp
                                )
                            }
                            items(4, key = { "coverage_skeleton_$it" }) {
                                SkeletonCard()
                            }
                        }
                    }

                    CoverageBodyState.ERROR -> {
                        EmptyState(
                            icon = Icons.Filled.Hub,
                            title = "কভারেজ লোড হয়নি",
                            body = uiState.errorMsg ?: "",
                            actionLabel = "আবার চেষ্টা করুন",
                            onAction = { triggerManualRefresh() },
                            modifier = Modifier.padding(top = headerHeightDp)
                        )
                    }

                    CoverageBodyState.EMPTY -> {
                        EmptyState(
                            icon = Icons.Filled.Hub,
                            title = "কোনো কভারেজ পাওয়া যায়নি",
                            body = "এই মুহূর্তে একাধিক পত্রিকায় প্রকাশিত কোনো সাধারণ ঘটনা মেলেনি। একটু পরে আবার চেষ্টা করুন।",
                            modifier = Modifier.padding(top = headerHeightDp)
                        )
                    }

                    CoverageBodyState.CONTENT -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = listState,
                            contentPadding = PaddingValues(top = headerHeightDp + 4.dp, bottom = 82.dp)
                        ) {
                            if (manyCoverage.isNotEmpty()) {
                                item(key = "header_many_coverage") {
                                    Text(
                                        text = "বেশি কভার হওয়া খবর (৩+ পত্রিকায়)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontFamily = FontFamily.Serif,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }

                                itemsIndexed(
                                    items = manyCoverage,
                                    key = { idx, item -> coverageStableKey("many", idx, item) }
                                ) { _, item ->
                                    CoverageDetailCard(
                                        coverage = item,
                                        appRepo = appRepo,
                                        readArticles = appState.readArticles,
                                        onOpenReader = { paper, link, title ->
                                            stateHolder.saveScrollPosition(
                                                cacheKey = activeKey,
                                                index = listState.firstVisibleItemIndex,
                                                offset = listState.firstVisibleItemScrollOffset
                                            )
                                            stateHolder.markNavigatingToReader()
                                            onOpenReader(paper, link, title)
                                        }
                                    )
                                }
                            }

                            if (fewCoverage.isNotEmpty()) {
                                item(key = "header_few_coverage") {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "অন্যান্য কভার হওয়া খবর (২টি পত্রিকায়)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontFamily = FontFamily.Serif,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }

                                itemsIndexed(
                                    items = fewCoverage,
                                    key = { idx, item -> coverageStableKey("few", idx, item) }
                                ) { _, item ->
                                    CoverageDetailCard(
                                        coverage = item,
                                        appRepo = appRepo,
                                        readArticles = appState.readArticles,
                                        onOpenReader = { paper, link, title ->
                                            stateHolder.saveScrollPosition(
                                                cacheKey = activeKey,
                                                index = listState.firstVisibleItemIndex,
                                                offset = listState.firstVisibleItemScrollOffset
                                            )
                                            stateHolder.markNavigatingToReader()
                                            onOpenReader(paper, link, title)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Layer 2 (Top glass overlay outside the recorded backdrop source):
        GlassTopPanel(
            backdrop = backdrop,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .onSizeChanged { headerHeightPx = it.height }
        ) {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                ),
                title = {
                    Column {
                        Text(
                            text = "কভারেজ তুলনা",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 19.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Serif
                            )
                        )
                        Text(
                            text = "কোন খবর কয়টি পত্রিকায়, কে কীভাবে শিরোনাম দিয়েছে",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { if (!isBusy) triggerManualRefresh() },
                        enabled = !isBusy,
                        interactionSource = refreshInteraction,
                        modifier = Modifier
                            .size(40.dp)
                            .pressScaleEffect(refreshInteraction, pressedScale = 0.90f)
                            .liquidGlassCard(
                                shape = CircleShape,
                                style = glassStyle,
                                containerColor = glassStyle.chipContainer,
                                borderWidth = 0.85.dp
                            )
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "রিফ্রেশ",
                            modifier = Modifier.graphicsLayer { rotationZ = refreshRotation }
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
            )

            // Edition Toggle: Bangladesh vs International
            CoverageGlassEditionSwitch(
                isIntl = isIntl,
                reducedMotion = reducedMotion,
                glassStyle = glassStyle,
                useGlassBubble = useGlassBubble,
                backdrop = backdrop,
                onSelectEdition = { targetIntl ->
                    if (isIntl != targetIntl) {
                        stateHolder.saveScrollPosition(
                            cacheKey = activeKey,
                            index = listState.firstVisibleItemIndex,
                            offset = listState.firstVisibleItemScrollOffset
                        )
                        stateHolder.isIntl = targetIntl
                        isIntl = targetIntl
                    }
                }
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (uiState.isRefreshing && uiState.coverageList.isNotEmpty()) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }
        }
    }
}

@Composable
private fun CoverageGlassEditionSwitch(
    isIntl: Boolean,
    reducedMotion: Boolean,
    glassStyle: LiquidGlassStyle,
    useGlassBubble: Boolean = false,
    backdrop: LayerBackdrop? = null,
    onSelectEdition: (Boolean) -> Unit
) {
    val isDark = glassStyle.isDark
    val canUseClearGlass = GlassDefaults.enabled &&
        GlassDefaults.selectedClearEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val useClearLens = canUseClearGlass &&
        GlassDefaults.selectedLensEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val useClearVibrancy = canUseClearGlass &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .liquidGlassCard(
                shape = CircleShape,
                style = glassStyle,
                containerColor = glassStyle.chipContainer,
                borderWidth = 0.85.dp,
                specularStrength = 0.85f
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val options = remember {
            listOf(
                false to "বাংলাদেশ সংস্করণ",
                true to "আন্তর্জাতিক"
            )
        }
        options.forEach { (targetIntl, label) ->
            val isSelected = isIntl == targetIntl
            val useSelectedGlassBubble = useGlassBubble && isSelected
            val tabInteraction = remember(targetIntl) { MutableInteractionSource() }
            val tabBg by animateColorAsState(
                targetValue = if (isSelected) glassStyle.activePillContainer else Color.Transparent,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
                    easing = FastOutSlowInEasing
                ),
                label = "coverageEditionBg"
            )
            val tabTextColor by animateColorAsState(
                targetValue = if (isSelected) {
                    glassStyle.activePillContent
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
                    easing = FastOutSlowInEasing
                ),
                label = "coverageEditionText"
            )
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
            val clearTintBrush = if (useSelectedGlassBubble && canUseClearGlass) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = clearTopAlpha),
                        Color.White.copy(alpha = clearBottomAlpha)
                    )
                )
            } else {
                null
            }
            val bubbleShadowColor = Color.Black.copy(alpha = GlassDefaults.selectedBubbleShadowAlpha)
            val bubbleFillBrush = if (useSelectedGlassBubble) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = GlassDefaults.selectedBubbleTopAlpha),
                        Color.White.copy(alpha = GlassDefaults.selectedBubbleBottomAlpha)
                    )
                )
            } else {
                null
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .semantics { this.selected = isSelected }
                    .pressScaleEffect(tabInteraction, pressedScale = 0.97f)
                    .then(
                        when {
                            useSelectedGlassBubble && canUseClearGlass && backdrop != null && clearTintBrush != null -> {
                                Modifier
                                    .drawBackdrop(
                                        backdrop = backdrop,
                                        shape = { CircleShape },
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
                                    .border(
                                        width = GlassDefaults.selectedBubbleBorderWidth,
                                        color = Color.White.copy(alpha = clearBorderAlpha),
                                        shape = CircleShape
                                    )
                            }
                            useSelectedGlassBubble && bubbleFillBrush != null -> {
                                Modifier
                                    .shadow(
                                        elevation = GlassDefaults.selectedBubbleShadowElevation,
                                        shape = CircleShape,
                                        ambientColor = bubbleShadowColor,
                                        spotColor = bubbleShadowColor
                                    )
                                    .clip(CircleShape)
                                    .background(brush = bubbleFillBrush, shape = CircleShape)
                                    .border(
                                        width = GlassDefaults.selectedBubbleBorderWidth,
                                        color = Color.White.copy(alpha = GlassDefaults.selectedBubbleBorderAlpha),
                                        shape = CircleShape
                                    )
                            }
                            isSelected -> {
                                Modifier.liquidGlassCard(
                                    shape = CircleShape,
                                    style = glassStyle,
                                    containerColor = tabBg,
                                    borderWidth = 0.85.dp,
                                    specularStrength = 1.0f
                                )
                            }
                            else -> {
                                Modifier.clip(CircleShape)
                            }
                        }
                    )
                    .clickable(
                        interactionSource = tabInteraction,
                        indication = LocalIndication.current,
                        role = Role.Tab,
                        onClick = { onSelectEdition(targetIntl) }
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 12.5.sp,
                    color = tabTextColor,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CoverageDetailCard(
    coverage: Coverage,
    appRepo: AppStateRepository,
    readArticles: List<String> = emptyList(),
    onOpenReader: (Paper, String, String) -> Unit
) {
    // Cards with more than 2 papers start collapsed: lead headline + paper avatars. Tap to show all headlines.
    val collapsible = coverage.items.size > 2
    var expanded by remember(coverage.items.firstOrNull()?.link) { mutableStateOf(false) }
    val visibleItems = if (!collapsible || expanded) coverage.items else coverage.items.take(1)
    val glassStyle = LocalLiquidGlass.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.5.dp)
            .liquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                style = glassStyle,
                containerColor = glassStyle.cardContainer,
                borderWidth = 0.85.dp
            )
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.liquidGlassCard(
                        shape = CircleShape,
                        style = glassStyle,
                        containerColor = glassStyle.activePillContainer,
                        borderWidth = 0.8.dp,
                        specularStrength = 0.85f
                    )
                ) {
                    Text(
                        text = "${BengaliUtils.bnDigits(coverage.count)}টি পত্রিকায় কভার হয়েছে",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = glassStyle.activePillContent
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (coverage.latest != null) {
                        Text(
                            text = BengaliUtils.bnAgo(coverage.latest!!),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    val leadItem = coverage.items.firstOrNull()
                    if (leadItem != null) {
                        StoryQuickActions(
                            title = leadItem.title,
                            url = leadItem.link,
                            iconSize = 16.dp,
                            touchSize = 32.dp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            visibleItems.forEachIndexed { idx, itm ->
                val paper = appRepo.allPapers.firstOrNull { it.bn == itm.source || it.en == itm.source }
                    ?: Paper(itm.source, "", itm.link, "online")
                val isRead = remember(readArticles, itm.link, itm.title) {
                    appRepo.isArticleRead(itm.link, itm.title)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .subtleClickable(pressedScale = 0.985f) {
                            appRepo.markArticleRead(itm.link, itm.title, paper.bn, paper.url)
                            onOpenReader(paper, itm.link, itm.title)
                        }
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    PaperAvatar(paper = paper, size = 22.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = itm.source,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp
                                ),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (isRead) {
                                Text(
                                    text = " • পঠিত",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                )
                            }
                        }
                        Text(
                            text = itm.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp
                            ),
                            color = if (isRead) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal,
                            fontFamily = FontFamily.Serif
                        )
                    }
                }

                if (idx < visibleItems.size - 1) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 3.dp),
                        color = glassStyle.rimBottomEnd.copy(alpha = 0.7f)
                    )
                }
            }

            if (collapsible) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { expanded = !expanded }
                        .padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!expanded) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy((-6).dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            coverage.items.take(5).forEach { coveredItem ->
                                val avatarPaper = appRepo.allPapers.firstOrNull {
                                    it.bn == coveredItem.source || it.en == coveredItem.source
                                } ?: Paper(coveredItem.source, "", coveredItem.link, "online")
                                PaperAvatar(paper = avatarPaper, size = 24.dp)
                            }
                            if (coverage.items.size > 5) {
                                Text(
                                    text = "  +${BengaliUtils.bnDigits(coverage.items.size - 5)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (expanded) "বন্ধ করুন" else "সব শিরোনাম",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                lineHeight = 15.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

