package com.potrikaghor.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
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
import com.potrikaghor.data.CachedHomeFeedResult
import com.potrikaghor.data.NewsRepository
import com.potrikaghor.data.filterCoverageForLocalArea
import com.potrikaghor.data.filterItemsForLocalArea
import com.potrikaghor.model.BangladeshLocalRegions
import com.potrikaghor.model.Coverage
import com.potrikaghor.model.HomeFeedMode
import com.potrikaghor.model.NewsItem
import com.potrikaghor.model.Paper
import com.potrikaghor.model.PinnedLocalArea
import com.potrikaghor.ui.ads.AdMobConfig
import com.potrikaghor.ui.ads.PotrikaGhorNativeAd
import com.potrikaghor.ui.ads.rememberNativeAdSlotManager
import com.potrikaghor.ui.components.ArticleCoverImage
import com.potrikaghor.ui.components.EmptyState
import com.potrikaghor.ui.components.LiquidGlassTopEdgeFeather
import com.potrikaghor.ui.components.LiquidGlassTopOverlay
import com.potrikaghor.ui.components.LocalAreaPickerDialog
import com.potrikaghor.ui.components.MotionTokens
import com.potrikaghor.ui.components.PaperAvatar
import com.potrikaghor.ui.components.ReadStatusBadge
import com.potrikaghor.ui.components.SkeletonCard
import com.potrikaghor.ui.components.liquidGlassAmbientBackdrop
import com.potrikaghor.ui.components.liquidGlassCard
import com.potrikaghor.ui.components.pressScaleEffect
import com.potrikaghor.ui.components.rememberReducedMotion
import com.potrikaghor.ui.components.subtleClickable
import com.potrikaghor.ui.theme.FlagRed
import com.potrikaghor.ui.theme.GlassDefaults
import com.potrikaghor.ui.theme.LiquidGlassStyle
import com.potrikaghor.ui.theme.LocalLiquidGlass
import com.potrikaghor.ui.util.BengaliUtils
import com.potrikaghor.ui.util.StoryQuickActions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

internal const val HOME_SCREEN_LOAD_TIMEOUT_MS = 16_000L
internal const val HOME_LOAD_ERROR_MESSAGE = "সংবাদ লোড করা যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করুন।"

internal enum class HomeBodyState {
    LOADING,
    ERROR,
    EMPTY,
    CONTENT
}

internal data class HomeLoadStateSnapshot(
    val newsItems: List<NewsItem>,
    val coverageList: List<Coverage>,
    val isLoading: Boolean,
    val isManualRefreshing: Boolean,
    val errorMsg: String?,
    val loadedCategoryKey: String,
    val requestVersion: Int
)

internal fun resolveHomeBodyState(
    isLoading: Boolean,
    newsItems: List<NewsItem>,
    loadedCategoryKey: String?,
    effectiveCatKey: String,
    errorMsg: String?
): HomeBodyState = when {
    (isLoading && newsItems.isEmpty()) || loadedCategoryKey != effectiveCatKey -> HomeBodyState.LOADING
    errorMsg != null && newsItems.isEmpty() -> HomeBodyState.ERROR
    newsItems.isEmpty() -> HomeBodyState.EMPTY
    else -> HomeBodyState.CONTENT
}

internal fun applyHomeLoadResult(
    currentSnapshot: HomeLoadStateSnapshot,
    completedRequestVersion: Int,
    targetCategoryKey: String,
    fetchedItems: List<NewsItem>?,
    builtCoverage: List<Coverage>?,
    failure: Throwable?
): HomeLoadStateSnapshot {
    // Prevent an older cancelled or superseded request from overwriting newer state
    if (completedRequestVersion != currentSnapshot.requestVersion ||
        currentSnapshot.loadedCategoryKey != targetCategoryKey
    ) {
        return currentSnapshot
    }

    if (failure is CancellationException) {
        throw failure
    }

    return if (failure == null && fetchedItems != null) {
        if (fetchedItems.isNotEmpty()) {
            currentSnapshot.copy(
                newsItems = fetchedItems,
                coverageList = builtCoverage ?: fetchedItems.map { Coverage(listOf(it)) },
                isLoading = false,
                isManualRefreshing = false,
                errorMsg = null,
                loadedCategoryKey = targetCategoryKey
            )
        } else {
            currentSnapshot.copy(
                newsItems = emptyList(),
                coverageList = emptyList(),
                isLoading = false,
                isManualRefreshing = false,
                errorMsg = null,
                loadedCategoryKey = targetCategoryKey
            )
        }
    } else {
        // Preserve cached news if already present; only show error when no items are available
        val hasCachedNews = currentSnapshot.newsItems.isNotEmpty()
        currentSnapshot.copy(
            isLoading = false,
            isManualRefreshing = false,
            errorMsg = if (hasCachedNews) null else HOME_LOAD_ERROR_MESSAGE,
            loadedCategoryKey = targetCategoryKey
        )
    }
}

private fun CachedHomeFeedResult.filterForLocalArea(area: PinnedLocalArea?): CachedHomeFeedResult? {
    if (area == null) return this
    val filteredItems = filterItemsForLocalArea(newsItems, area)
    if (filteredItems.isEmpty()) return null
    val filteredCoverage = filterCoverageForLocalArea(coverageList, area)
    return copy(
        newsItems = filteredItems,
        coverageList = if (filteredCoverage.isNotEmpty()) {
            filteredCoverage
        } else {
            filteredItems.map { Coverage(listOf(it)) }
        }
    )
}

internal enum class HomeFeedEnterAction {
    SHOW_CACHED_ONLY,
    BACKGROUND_REFRESH,
    INITIAL_LOAD
}

internal fun resolveHomeFeedEnterAction(
    cached: CachedHomeFeedResult?,
    isCacheFresh: Boolean,
    returningFromReader: Boolean
): HomeFeedEnterAction {
    if (cached == null || cached.newsItems.isEmpty()) {
        return HomeFeedEnterAction.INITIAL_LOAD
    }
    if (returningFromReader || isCacheFresh) {
        return HomeFeedEnterAction.SHOW_CACHED_ONLY
    }
    return HomeFeedEnterAction.BACKGROUND_REFRESH
}

internal fun stableArticleIdentifier(item: NewsItem?): String {
    if (item == null) return "empty_story"
    val normalizedLink = item.link.trim()
        .substringBefore('#')
        .trimEnd('/')
        .lowercase(Locale.ROOT)
    if (normalizedLink.isNotEmpty()) {
        return "url:$normalizedLink"
    }
    val normalizedSource = (item.sourceUrl.ifBlank { item.source })
        .trim()
        .lowercase(Locale.ROOT)
    val normalizedTitle = item.title.trim()
        .replace(Regex("\\s+"), " ")
        .lowercase(Locale.ROOT)
    return "pub:$normalizedSource|title:$normalizedTitle"
}

internal fun buildStableFeedStoryKeys(
    stories: List<Coverage>,
    prefix: String = "feed"
): List<String> {
    if (stories.isEmpty()) return emptyList()
    val seenCounts = HashMap<String, Int>(stories.size)
    return stories.map { coverage ->
        val primary = coverage.items.firstOrNull()
        val baseId = stableArticleIdentifier(primary)
        val nextCount = (seenCounts[baseId] ?: 0) + 1
        seenCounts[baseId] = nextCount
        if (nextCount == 1) {
            "${prefix}_$baseId"
        } else {
            "${prefix}_${baseId}#dup$nextCount"
        }
    }
}

internal fun applyUnreadFirstOrder(
    stories: List<Coverage>,
    unreadFirst: Boolean,
    isRead: (NewsItem) -> Boolean
): List<Coverage> {
    if (!unreadFirst || stories.size <= 1) return stories
    val (readStories, unreadStories) = stories.partition { cov ->
        val primary = cov.items.firstOrNull()
        primary != null && isRead(primary)
    }
    return if (readStories.isEmpty() || unreadStories.isEmpty()) {
        stories
    } else {
        unreadStories + readStories
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalHomeScreen(
    appRepo: AppStateRepository,
    newsRepo: NewsRepository,
    onOpenReader: (Paper, String, String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCoverage: () -> Unit = {},
    bottomBarPadding: Dp = 0.dp,
    backdrop: LayerBackdrop? = null
) {
    val appState by appRepo.state.collectAsState()
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val nativeAdSlotManager = rememberNativeAdSlotManager()
    val stateHolder = newsRepo.homeFeedStateHolder

    val activeCategories = remember(appState.homeCategories) {
        appState.homeCategories.filter { it.enabled }.sortedBy { it.order }
    }

    var selectedCategoryIndex by remember {
        val savedIdx = stateHolder.selectedCategoryIndex
        val validIdx = if (activeCategories.isNotEmpty()) {
            savedIdx.coerceIn(0, activeCategories.lastIndex)
        } else {
            0
        }
        mutableStateOf(validIdx)
    }
    var selectedLocalRegionId by remember {
        val savedRegion = stateHolder.selectedLocalRegionId
        val validRegion = BangladeshLocalRegions.firstOrNull { it.id == savedRegion }?.id
            ?: BangladeshLocalRegions.first().id
        mutableStateOf(validRegion)
    }

    LaunchedEffect(activeCategories.size) {
        if (activeCategories.isNotEmpty() && selectedCategoryIndex > activeCategories.lastIndex) {
            selectedCategoryIndex = 0
            stateHolder.selectedCategoryIndex = 0
        }
    }

    val currentFeedMode = appState.homeFeedMode
    val favoriteUrls = remember(appState.favs) { appState.favs.toSet() }
    val allPinnedAreas = remember(appState.primaryPinnedArea, appState.secondaryPinnedAreas) {
        appState.allPinnedAreas()
    }
    val activePinnedArea = remember(
        appState.primaryPinnedArea,
        appState.secondaryPinnedAreas,
        appState.activeLocalAreaId
    ) {
        appState.activePinnedLocalArea()
    }
    val isLocalAreaMode = appState.localAreaFilterEnabled && activePinnedArea != null
    var showLocalAreaPicker by remember { mutableStateOf(false) }

    val currentCat = activeCategories.getOrNull(selectedCategoryIndex) ?: activeCategories.firstOrNull()
    val currentLocalRegion = remember(selectedLocalRegionId) {
        BangladeshLocalRegions.firstOrNull { it.id == selectedLocalRegionId } ?: BangladeshLocalRegions.first()
    }
    val effectiveCatKey = remember(isLocalAreaMode, activePinnedArea?.id, currentCat?.id, selectedLocalRegionId) {
        when {
            isLocalAreaMode -> appRepo.localAreaCacheKey(activePinnedArea)
            currentCat?.id == "local" -> "local_$selectedLocalRegionId"
            else -> currentCat?.id ?: "top"
        }
    }

    val initialCached = remember(effectiveCatKey, currentFeedMode, favoriteUrls, isLocalAreaMode, activePinnedArea?.id) {
        val cached = newsRepo.getCachedHomeFeedResult(
            categoryKey = effectiveCatKey,
            feedMode = currentFeedMode,
            favoriteUrls = favoriteUrls
        )
        if (isLocalAreaMode && activePinnedArea != null) {
            cached?.filterForLocalArea(activePinnedArea)
        } else {
            cached
        }
    }

    var loadedCategoryKey by remember {
        mutableStateOf<String?>(if (initialCached != null) effectiveCatKey else null)
    }
    var newsItems by remember {
        mutableStateOf(initialCached?.newsItems ?: emptyList())
    }
    var coverageList by remember {
        mutableStateOf(initialCached?.coverageList ?: emptyList())
    }
    var isLoading by remember {
        mutableStateOf(initialCached == null)
    }
    var isBackgroundRefreshing by remember { mutableStateOf(false) }
    var isManualRefreshing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var loadJob by remember { mutableStateOf<Job?>(null) }
    var requestVersion by remember { mutableStateOf(0) }

    val listState = remember(effectiveCatKey, currentFeedMode) {
        val savedPos = stateHolder.getScrollPosition(effectiveCatKey, currentFeedMode)
        LazyListState(
            firstVisibleItemIndex = savedPos.firstVisibleItemIndex,
            firstVisibleItemScrollOffset = savedPos.firstVisibleItemScrollOffset
        )
    }

    DisposableEffect(effectiveCatKey, currentFeedMode, listState) {
        onDispose {
            stateHolder.selectedCategoryIndex = selectedCategoryIndex
            stateHolder.selectedLocalRegionId = selectedLocalRegionId
            stateHolder.saveScrollPosition(
                categoryKey = effectiveCatKey,
                feedMode = currentFeedMode,
                index = listState.firstVisibleItemIndex,
                offset = listState.firstVisibleItemScrollOffset
            )
        }
    }

    fun loadData(force: Boolean = false, backgroundRefresh: Boolean = false) {
        val currentSnapshot = appRepo.state.value
        val pinnedForLoad = currentSnapshot.activePinnedLocalArea()
        val usePinnedLocal = currentSnapshot.localAreaFilterEnabled && pinnedForLoad != null
        val targetCat = currentCat
        val targetCatId = targetCat?.id
        val cacheKey = when {
            usePinnedLocal -> appRepo.localAreaCacheKey(pinnedForLoad)
            targetCatId == "local" -> "local_$selectedLocalRegionId"
            else -> targetCatId ?: "top"
        }
        val targetMode = currentSnapshot.homeFeedMode
        val targetFavs = currentSnapshot.favs.toSet()
        val isCategorySwitch = loadedCategoryKey != cacheKey

        // Prevent duplicate manual refresh while already performing an initial load or manual refresh;
        // never drop a manual refresh when only a silent non-forced background refresh is running.
        if (force && !isCategorySwitch && (isLoading || isManualRefreshing) && loadJob?.isActive == true) {
            return
        }

        val rawCachedProcessed = newsRepo.getCachedHomeFeedResult(
            categoryKey = cacheKey,
            feedMode = targetMode,
            favoriteUrls = targetFavs
        )
        val cachedProcessed = if (usePinnedLocal) {
            rawCachedProcessed?.filterForLocalArea(pinnedForLoad)
        } else {
            rawCachedProcessed
        }

        if (!force && !backgroundRefresh && cachedProcessed != null &&
            newsRepo.isHomeFeedCacheFresh(cacheKey, targetMode, targetFavs)
        ) {
            loadedCategoryKey = cacheKey
            newsItems = cachedProcessed.newsItems
            coverageList = cachedProcessed.coverageList
            errorMsg = null
            isLoading = false
            isBackgroundRefreshing = false
            isManualRefreshing = false
            newsRepo.markInitialHomeLoadCompleted()
            return
        }

        loadJob?.cancel()
        val currentRequestVersion = ++requestVersion
        loadedCategoryKey = cacheKey

        if (cachedProcessed != null && cachedProcessed.newsItems.isNotEmpty()) {
            newsItems = cachedProcessed.newsItems
            coverageList = cachedProcessed.coverageList
            errorMsg = null
            isLoading = false
            isBackgroundRefreshing = !force
            isManualRefreshing = force
        } else if (isCategorySwitch || newsItems.isEmpty() || (usePinnedLocal && cachedProcessed == null)) {
            newsItems = emptyList()
            coverageList = emptyList()
            errorMsg = null
            isLoading = true
            isBackgroundRefreshing = false
            isManualRefreshing = false
        } else {
            errorMsg = null
            isLoading = false
            isBackgroundRefreshing = !force
            isManualRefreshing = force && newsItems.isNotEmpty()
        }

        loadJob = scope.launch {
            try {
                // If processed memory cache is empty on cold start or category switch, hydrate from disk cache
                // on background threads (never on Main Thread) before network fetch completes.
                if (newsItems.isEmpty()) {
                    val rawFallback = newsRepo.filterBlockedNewsItems(
                        newsRepo.getMemoryCachedCategoryFeed(cacheKey).ifEmpty {
                            appRepo.getCachedFeed(cacheKey)
                        }
                    )
                    val fallbackRaw = if (usePinnedLocal) {
                        filterItemsForLocalArea(rawFallback, pinnedForLoad)
                    } else {
                        rawFallback
                    }
                    if (fallbackRaw.isNotEmpty() && currentRequestVersion == requestVersion && loadedCategoryKey == cacheKey) {
                        val fallbackBuilt = newsRepo.buildHomeFeedCoverageOnDefault(
                            items = fallbackRaw,
                            feedMode = targetMode,
                            favoriteUrls = targetFavs
                        )
                        if (currentRequestVersion == requestVersion && loadedCategoryKey == cacheKey && newsItems.isEmpty()) {
                            newsItems = fallbackRaw
                            coverageList = fallbackBuilt
                            errorMsg = null
                            isLoading = false
                            isBackgroundRefreshing = true
                        }
                    }
                }

                val q = when {
                    usePinnedLocal -> pinnedForLoad.newsQuery
                    targetCatId == "local" -> currentLocalRegion.query
                    else -> targetCat?.query ?: ""
                }
                val fetchedResult = withTimeoutOrNull(HOME_SCREEN_LOAD_TIMEOUT_MS) {
                    newsRepo.fetchHomeFeedCached(
                        categoryKey = cacheKey,
                        query = q,
                        intl = (!usePinnedLocal && targetCatId == "intl"),
                        feedMode = targetMode,
                        favoriteUrls = targetFavs,
                        forceRefresh = force,
                        pinnedLocalArea = if (usePinnedLocal) pinnedForLoad else null
                    )
                }

                val updated = applyHomeLoadResult(
                    currentSnapshot = HomeLoadStateSnapshot(
                        newsItems = newsItems,
                        coverageList = coverageList,
                        isLoading = isLoading,
                        isManualRefreshing = isManualRefreshing,
                        errorMsg = errorMsg,
                        loadedCategoryKey = loadedCategoryKey ?: cacheKey,
                        requestVersion = requestVersion
                    ),
                    completedRequestVersion = currentRequestVersion,
                    targetCategoryKey = cacheKey,
                    fetchedItems = fetchedResult?.newsItems,
                    builtCoverage = fetchedResult?.coverageList,
                    failure = if (fetchedResult == null) Exception("Home load timed out") else null
                )

                if (currentRequestVersion == requestVersion && loadedCategoryKey == cacheKey) {
                    newsItems = updated.newsItems
                    coverageList = updated.coverageList
                    errorMsg = updated.errorMsg
                    if (fetchedResult != null && fetchedResult.newsItems.isNotEmpty()) {
                        appRepo.saveCachedFeed(cacheKey, fetchedResult.newsItems)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val updated = applyHomeLoadResult(
                    currentSnapshot = HomeLoadStateSnapshot(
                        newsItems = newsItems,
                        coverageList = coverageList,
                        isLoading = isLoading,
                        isManualRefreshing = isManualRefreshing,
                        errorMsg = errorMsg,
                        loadedCategoryKey = loadedCategoryKey ?: cacheKey,
                        requestVersion = requestVersion
                    ),
                    completedRequestVersion = currentRequestVersion,
                    targetCategoryKey = cacheKey,
                    fetchedItems = null,
                    builtCoverage = null,
                    failure = e
                )
                if (currentRequestVersion == requestVersion && loadedCategoryKey == cacheKey) {
                    newsItems = updated.newsItems
                    coverageList = updated.coverageList
                    errorMsg = updated.errorMsg
                }
            } finally {
                if (currentRequestVersion == requestVersion) {
                    if (loadedCategoryKey == null) {
                        loadedCategoryKey = cacheKey
                    }
                    isLoading = false
                    isBackgroundRefreshing = false
                    isManualRefreshing = false
                }
                newsRepo.markInitialHomeLoadCompleted()
            }
        }
    }

    val activeCacheKey = remember(effectiveCatKey, currentFeedMode, favoriteUrls) {
        newsRepo.homeFeedCacheKey(effectiveCatKey, currentFeedMode, favoriteUrls)
    }

    LaunchedEffect(activeCacheKey) {
        val wasReturningFromReader = stateHolder.consumeReturningFromReader()
        val rawCached = newsRepo.getCachedHomeFeedResult(
            categoryKey = effectiveCatKey,
            feedMode = currentFeedMode,
            favoriteUrls = favoriteUrls
        )
        val cached = if (isLocalAreaMode && activePinnedArea != null) {
            rawCached?.filterForLocalArea(activePinnedArea)
        } else {
            rawCached
        }
        val isFresh = newsRepo.isHomeFeedCacheFresh(
            categoryKey = effectiveCatKey,
            feedMode = currentFeedMode,
            favoriteUrls = favoriteUrls
        )
        val action = resolveHomeFeedEnterAction(
            cached = cached,
            isCacheFresh = isFresh,
            returningFromReader = wasReturningFromReader
        )
        when (action) {
            HomeFeedEnterAction.SHOW_CACHED_ONLY -> {
                if (cached != null) {
                    loadedCategoryKey = effectiveCatKey
                    newsItems = cached.newsItems
                    coverageList = cached.coverageList
                    errorMsg = null
                    isLoading = false
                    isBackgroundRefreshing = false
                    isManualRefreshing = false
                    newsRepo.markInitialHomeLoadCompleted()
                }
            }
            HomeFeedEnterAction.BACKGROUND_REFRESH -> {
                if (cached != null) {
                    loadedCategoryKey = effectiveCatKey
                    newsItems = cached.newsItems
                    coverageList = cached.coverageList
                    errorMsg = null
                    isLoading = false
                }
                loadData(force = false, backgroundRefresh = true)
            }
            HomeFeedEnterAction.INITIAL_LOAD -> {
                loadData(force = false, backgroundRefresh = false)
            }
        }
    }

    // Silently refresh stale home feed when returning to the app from background (ON_RESUME)
    val lifecycleOwner = LocalLifecycleOwner.current
    var wasAppStopped by remember { mutableStateOf(false) }
    val checkStaleOnResume by rememberUpdatedState {
        if (stateHolder.returningFromReader) return@rememberUpdatedState
        val rawCached = newsRepo.getCachedHomeFeedResult(
            categoryKey = effectiveCatKey,
            feedMode = currentFeedMode,
            favoriteUrls = favoriteUrls
        )
        val cached = if (isLocalAreaMode && activePinnedArea != null) {
            rawCached?.filterForLocalArea(activePinnedArea)
        } else {
            rawCached
        }
        val isFresh = newsRepo.isHomeFeedCacheFresh(
            categoryKey = effectiveCatKey,
            feedMode = currentFeedMode,
            favoriteUrls = favoriteUrls
        )
        if (cached != null && cached.newsItems.isNotEmpty() && !isFresh &&
            !isLoading && !isManualRefreshing && !isBackgroundRefreshing
        ) {
            loadData(force = false, backgroundRefresh = true)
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

    val navigateToReaderWithSave: (Paper, String, String) -> Unit = { paper, url, title ->
        stateHolder.selectedCategoryIndex = selectedCategoryIndex
        stateHolder.selectedLocalRegionId = selectedLocalRegionId
        stateHolder.saveScrollPosition(
            categoryKey = effectiveCatKey,
            feedMode = currentFeedMode,
            index = listState.firstVisibleItemIndex,
            offset = listState.firstVisibleItemScrollOffset
        )
        stateHolder.markNavigatingToReader()
        onOpenReader(paper, url, title)
    }

    val recentPaper = remember(appState.recents) {
        appState.recents.firstOrNull()?.let { appRepo.paperFor(it) }
    }

    // Track which items have already animated in for the active category across Reader/Tab navigation
    val seenItemKeys = remember(loadedCategoryKey ?: effectiveCatKey) {
        stateHolder.getOrCreateSeenKeys(loadedCategoryKey ?: effectiveCatKey)
    }

    // Header quick fade-in on first mount (instant when returning with cached content)
    var headerVisible by remember { mutableStateOf(reducedMotion || initialCached != null) }
    LaunchedEffect(reducedMotion) {
        headerVisible = true
    }
    val headerAlpha by animateFloatAsState(
        targetValue = if (headerVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
            easing = FastOutSlowInEasing
        ),
        label = "homeHeaderAlpha"
    )

    // Natural refresh icon rotation while loading or refreshing
    val refreshRotation = if ((isLoading || isBackgroundRefreshing || isManualRefreshing) && !reducedMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "homeRefreshSpin")
        val angle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "homeRefreshAngle"
        )
        angle
    } else {
        0f
    }

    val searchBtnInteraction = remember { MutableInteractionSource() }
    val refreshBtnInteraction = remember { MutableInteractionSource() }
    val glassStyle = LocalLiquidGlass.current
    val density = LocalDensity.current
    val pullToRefreshState = rememberPullToRefreshState()

    var headerHeightPx by remember { mutableIntStateOf(0) }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val headerHeightDp = if (headerHeightPx > 0) {
        with(density) { headerHeightPx.toDp() }
    } else {
        statusBarTop + 148.dp
    }
    val bottomContentPadding = if (bottomBarPadding > 0.dp) {
        bottomBarPadding + 14.dp
    } else {
        86.dp
    }

    val bodyState = resolveHomeBodyState(
        isLoading = isLoading,
        newsItems = newsItems,
        loadedCategoryKey = loadedCategoryKey,
        effectiveCatKey = effectiveCatKey,
        errorMsg = errorMsg
    )

    val isScrolledUnderHeader by remember(listState, bodyState) {
        derivedStateOf {
            bodyState == HomeBodyState.CONTENT &&
                (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8)
        }
    }

    val canUseBackdrop = GlassDefaults.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(modifier = Modifier.fillMaxSize()) {
        // Layer 1 (Full-bleed scrolling feed): recorded as the shared LayerBackdrop source
        // so both the Home top glass overlay (Layer 2) and the floating bottom NavCapsule
        // blur the live scrolling news content without self-recording.
        PullToRefreshBox(
            isRefreshing = isManualRefreshing,
            onRefresh = { loadData(true) },
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullToRefreshState,
                    isRefreshing = isManualRefreshing,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = headerHeightDp)
                )
            },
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
                label = "homeBodyStateCrossfade"
            ) { state ->
                when (state) {
                    HomeBodyState.LOADING -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = headerHeightDp + 4.dp,
                                bottom = bottomContentPadding
                            )
                        ) {
                            item(key = "home_branded_loader") {
                                com.potrikaghor.ui.components.BrandedLoadingIndicator(
                                    message = "খবর লোড হচ্ছে...",
                                    logoSize = 72.dp
                                )
                            }
                            items(4, key = { "home_skeleton_$it" }) {
                                SkeletonCard()
                            }
                        }
                    }

                    HomeBodyState.ERROR -> {
                        EmptyState(
                            icon = Icons.Filled.Bolt,
                            title = "সংবাদ পাওয়া যায়নি",
                            body = errorMsg ?: "",
                            actionLabel = "আবার চেষ্টা করুন",
                            onAction = { loadData(true) },
                            modifier = Modifier.padding(
                                top = headerHeightDp + 16.dp,
                                bottom = bottomContentPadding
                            )
                        )
                    }

                    HomeBodyState.EMPTY -> {
                        if (isLocalAreaMode && activePinnedArea != null) {
                            LocalAreaEmptyState(
                                areaLabelBn = activePinnedArea.labelBn,
                                glassStyle = glassStyle,
                                onSwitchArea = { showLocalAreaPicker = true },
                                onShowAllNews = { appRepo.setLocalAreaFilter(false) },
                                onRetry = { loadData(true) },
                                topPadding = headerHeightDp + 16.dp,
                                bottomPadding = bottomContentPadding
                            )
                        } else {
                            EmptyState(
                                icon = Icons.Filled.Bolt,
                                title = "কোনো সংবাদ পাওয়া যায়নি",
                                body = "এই বিভাগে বর্তমানে কোনো সংবাদ নেই।",
                                actionLabel = "আবার চেষ্টা করুন",
                                onAction = { loadData(true) },
                                modifier = Modifier.padding(
                                    top = headerHeightDp + 16.dp,
                                    bottom = bottomContentPadding
                                )
                            )
                        }
                    }

                    HomeBodyState.CONTENT -> {
                        val rawStories = remember(
                            coverageList,
                            newsItems,
                            isLocalAreaMode,
                            activePinnedArea
                        ) {
                            val base = if (coverageList.isNotEmpty()) {
                                coverageList
                            } else {
                                newsItems.map { Coverage(listOf(it)) }
                            }
                            if (isLocalAreaMode && activePinnedArea != null) {
                                filterCoverageForLocalArea(base, activePinnedArea)
                            } else {
                                base
                            }
                        }
                        val rankedStories = remember(
                            rawStories,
                            appState.mutedKeywords,
                            appState.unreadFirst,
                            appState.readArticles
                        ) {
                            val unmuted = if (appState.mutedKeywords.isEmpty()) {
                                rawStories
                            } else {
                                rawStories.filter { cov ->
                                    cov.items.none { appRepo.isMuted(it.title, it.snippet) }
                                }
                            }
                            applyUnreadFirstOrder(
                                stories = unmuted,
                                unreadFirst = appState.unreadFirst,
                                isRead = { item -> appRepo.isArticleRead(item.link, item.title) }
                            )
                        }
                        if (isLocalAreaMode && activePinnedArea != null && rankedStories.isEmpty()) {
                            LocalAreaEmptyState(
                                areaLabelBn = activePinnedArea.labelBn,
                                glassStyle = glassStyle,
                                onSwitchArea = { showLocalAreaPicker = true },
                                onShowAllNews = { appRepo.setLocalAreaFilter(false) },
                                onRetry = { loadData(true) },
                                topPadding = headerHeightDp + 16.dp,
                                bottomPadding = bottomContentPadding
                            )
                        } else {
                            val leadStory = remember(rankedStories) { rankedStories.firstOrNull() }
                            val briefingStories = remember(rankedStories) { rankedStories.drop(1).take(5) }
                            val feedStories = remember(rankedStories) { rankedStories.drop(6) }
                            val stableFeedKeys = remember(feedStories) {
                                buildStableFeedStoryKeys(feedStories, prefix = "feed")
                            }
                            val topMultiCoverage = remember(rankedStories) {
                                rankedStories.filter { it.count >= 3 }.take(2)
                            }

                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    top = headerHeightDp + 4.dp,
                                    bottom = bottomContentPadding
                                )
                            ) {
                            // 0. Active "আমার এলাকা" Liquid Glass Status Card
                            if (isLocalAreaMode) {
                                item(key = "local_area_active_banner_${activePinnedArea.id}") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 4.dp)
                                            .liquidGlassCard(
                                                shape = RoundedCornerShape(18.dp),
                                                style = glassStyle,
                                                containerColor = glassStyle.cardContainer,
                                                borderWidth = 0.85.dp
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .liquidGlassCard(
                                                        shape = CircleShape,
                                                        style = glassStyle,
                                                        containerColor = glassStyle.activePillContainer,
                                                        borderWidth = 0.8.dp
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.LocationOn,
                                                    contentDescription = null,
                                                    tint = glassStyle.activePillContent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "আমার এলাকা: ${activePinnedArea.labelBn}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Serif,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "পিন করা এলাকার স্থানীয় সংবাদ",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            TextButton(
                                                onClick = { showLocalAreaPicker = true },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = "বদলান",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            TextButton(
                                                onClick = {
                                                    stateHolder.saveScrollPosition(
                                                        categoryKey = effectiveCatKey,
                                                        feedMode = currentFeedMode,
                                                        index = listState.firstVisibleItemIndex,
                                                        offset = listState.firstVisibleItemScrollOffset
                                                    )
                                                    appRepo.setLocalAreaFilter(false)
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = "বন্ধ",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 1. Continue reading recent paper card
                            if (recentPaper != null) {
                                item(key = "continue_reading_${recentPaper.url}") {
                                    OncePerSessionReveal(
                                        itemKey = "continue_${recentPaper.url}",
                                        seenKeys = seenItemKeys,
                                        delayMillis = 0,
                                        initialOffsetYDp = 6.dp
                                    ) {
                                        val continueInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                                .pressScaleEffect(continueInteraction, pressedScale = 0.985f)
                                                .liquidGlassCard(
                                                    shape = RoundedCornerShape(18.dp),
                                                    style = glassStyle,
                                                    containerColor = glassStyle.activePillContainer,
                                                    borderWidth = 0.85.dp
                                                )
                                                .clickable(
                                                    interactionSource = continueInteraction,
                                                    indication = LocalIndication.current
                                                ) {
                                                    navigateToReaderWithSave(recentPaper, recentPaper.openUrl, recentPaper.bn)
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                PaperAvatar(paper = recentPaper, size = 34.dp)
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "চালিয়ে পড়ুন",
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            fontSize = 11.sp,
                                                            lineHeight = 14.sp
                                                        ),
                                                        color = glassStyle.activePillContent,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = recentPaper.bn,
                                                        style = MaterialTheme.typography.titleMedium.copy(
                                                            fontSize = 14.5.sp,
                                                            lineHeight = 19.sp
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = FontFamily.Serif,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.Default.ChevronRight,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Lead Story / Hero (Story #1)
                            if (leadStory != null) {
                                val leadPrimary = leadStory.items.firstOrNull()
                                val leadKey = stableArticleIdentifier(leadPrimary)
                                item(key = "lead_$leadKey") {
                                    val isLeadRead = remember(appState.readArticles, leadPrimary?.link, leadPrimary?.title) {
                                        if (leadPrimary != null) {
                                            appRepo.isArticleRead(leadPrimary.link, leadPrimary.title)
                                        } else {
                                            false
                                        }
                                    }
                                    OncePerSessionReveal(
                                        itemKey = "lead_$leadKey",
                                        seenKeys = seenItemKeys,
                                        delayMillis = 25,
                                        initialOffsetYDp = 8.dp
                                    ) {
                                        LeadStoryCard(
                                            coverage = leadStory,
                                            appRepo = appRepo,
                                            newsRepo = newsRepo,
                                            onOpenReader = navigateToReaderWithSave,
                                            isRead = isLeadRead,
                                            badgeLabel = if (currentFeedMode == HomeFeedMode.LATEST_NEWS) {
                                                "সর্বশেষ সংবাদ"
                                            } else {
                                                "প্রধান সংবাদ"
                                            }
                                        )
                                    }
                                }
                            }

                            // 3. Morning Briefing / আজকের গুরুত্বপূর্ণ খবর (Stories #2–#6)
                            if (briefingStories.isNotEmpty()) {
                                item(key = "briefing_header") {
                                    OncePerSessionReveal(
                                        itemKey = "briefing_header_${loadedCategoryKey}",
                                        seenKeys = seenItemKeys,
                                        delayMillis = 55,
                                        initialOffsetYDp = 6.dp
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    if (currentFeedMode == HomeFeedMode.LATEST_NEWS) {
                                                        Icons.Filled.Schedule
                                                    } else {
                                                        Icons.Filled.Bolt
                                                    },
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    text = if (currentFeedMode == HomeFeedMode.LATEST_NEWS) {
                                                        "সর্বশেষ আপডেট"
                                                    } else {
                                                        "আজকের গুরুত্বপূর্ণ খবর"
                                                    },
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontSize = 15.sp,
                                                        lineHeight = 20.sp
                                                    ),
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Serif
                                                )
                                            }
                                            Text(
                                                text = if (currentFeedMode == HomeFeedMode.LATEST_NEWS) {
                                                    "প্রকাশের সময় অনুযায়ী সাম্প্রতিক খবর"
                                                } else {
                                                    "দিনের শীর্ষ ঘটনা সংক্ষেপে"
                                                },
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 11.sp,
                                                    lineHeight = 14.sp
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                item(key = "briefing_row") {
                                    OncePerSessionReveal(
                                        itemKey = "briefing_row_${loadedCategoryKey}",
                                        seenKeys = seenItemKeys,
                                        delayMillis = 75,
                                        initialOffsetYDp = 7.dp
                                    ) {
                                        Column {
                                            LazyRow(
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                items(
                                                    items = briefingStories,
                                                    key = { cov ->
                                                        cov.items.firstOrNull()?.link?.ifBlank {
                                                            cov.items.firstOrNull()?.title
                                                        } ?: cov.hashCode()
                                                    }
                                                ) { coverage ->
                                                    val item = coverage.items.firstOrNull() ?: return@items
                                                    val paper = remember(item.source, item.link) {
                                                        appRepo.allPapers.firstOrNull { it.bn == item.source || it.en == item.source }
                                                            ?: Paper(item.source, "", item.link, "online")
                                                    }
                                                    val fallbackItems = remember(coverage.items, item) {
                                                        coverage.items.drop(1) + item.related
                                                    }

                                                    val isBriefingRead = remember(appState.readArticles, item.link, item.title) {
                                                        appRepo.isArticleRead(item.link, item.title)
                                                    }

                                                    val briefingInteraction = remember { MutableInteractionSource() }
                                                    Box(
                                                        modifier = Modifier
                                                            .width(240.dp)
                                                            .pressScaleEffect(briefingInteraction, pressedScale = 0.982f)
                                                            .liquidGlassCard(
                                                                shape = RoundedCornerShape(18.dp),
                                                                style = glassStyle,
                                                                containerColor = glassStyle.cardContainer,
                                                                borderWidth = 0.85.dp
                                                            )
                                                            .clickable(
                                                                interactionSource = briefingInteraction,
                                                                indication = LocalIndication.current
                                                            ) {
                                                                appRepo.markArticleRead(item.link, item.title, paper.bn, paper.url)
                                                                navigateToReaderWithSave(paper, item.link, item.title)
                                                            }
                                                    ) {
                                                        Column(modifier = Modifier.padding(8.dp)) {
                                                            // 16:9 Top Cover Image
                                                            ArticleCoverImage(
                                                                item = item,
                                                                paper = paper,
                                                                newsRepo = newsRepo,
                                                                fallbackItems = fallbackItems,
                                                                shape = RoundedCornerShape(12.dp),
                                                                fallbackAvatarSize = 34.dp,
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .aspectRatio(16f / 9f)
                                                            )

                                                            Spacer(modifier = Modifier.height(7.dp))

                                                            // Source row (small logo + source name + relative time)
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(horizontal = 2.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                PaperAvatar(
                                                                    paper = paper,
                                                                    size = 14.dp
                                                                )
                                                                Spacer(modifier = Modifier.width(5.dp))
                                                                Text(
                                                                    text = item.source,
                                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                                        fontSize = 11.sp,
                                                                        lineHeight = 14.sp
                                                                    ),
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = MaterialTheme.colorScheme.primary,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                    modifier = Modifier.weight(1f, fill = false)
                                                                )
                                                                if (item.time != null) {
                                                                    Text(
                                                                        text = " • ${BengaliUtils.bnAgo(item.time)}",
                                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                                            fontSize = 10.5.sp,
                                                                            lineHeight = 14.sp
                                                                        ),
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        maxLines = 1
                                                                    )
                                                                }
                                                                if (isBriefingRead) {
                                                                    Spacer(modifier = Modifier.width(6.dp))
                                                                    ReadStatusBadge()
                                                                }
                                                            }

                                                            Spacer(modifier = Modifier.height(4.dp))

                                                            // Full-width Headline
                                                            Text(
                                                                text = item.title,
                                                                style = MaterialTheme.typography.titleMedium.copy(
                                                                    fontSize = 14.5.sp,
                                                                    lineHeight = 19.5.sp
                                                                ),
                                                                fontWeight = FontWeight.Bold,
                                                                fontFamily = FontFamily.Serif,
                                                                color = if (isBriefingRead) {
                                                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.64f)
                                                                } else {
                                                                    MaterialTheme.colorScheme.onSurface
                                                                },
                                                                minLines = 3,
                                                                maxLines = 3,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp))
                                        }
                                    }
                                }
                            }

                            // 3.5 Top Multi-Newspaper Coverage Preview Card (২.ক)
                            if (topMultiCoverage.isNotEmpty()) {
                                item(key = "top_coverage_preview_card") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 6.dp)
                                            .liquidGlassCard(
                                                shape = RoundedCornerShape(18.dp),
                                                style = glassStyle,
                                                containerColor = glassStyle.cardContainer,
                                                borderWidth = 0.85.dp
                                            )
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Hub,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "বহু-পত্রিকা শীর্ষ কভারেজ",
                                                        style = MaterialTheme.typography.titleSmall.copy(
                                                            fontSize = 14.sp,
                                                            lineHeight = 18.sp
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = FontFamily.Serif
                                                    )
                                                }
                                                TextButton(
                                                    onClick = onOpenCoverage,
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = "সব কভারেজ দেখুন →",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }

                                            topMultiCoverage.forEachIndexed { idx, cov ->
                                                val topItem = cov.items.firstOrNull() ?: return@forEachIndexed
                                                val topPaper = appRepo.allPapers.firstOrNull {
                                                    it.bn == topItem.source || it.en == topItem.source
                                                } ?: Paper(topItem.source, "", topItem.link, "online")
                                                val isTopRead = remember(appState.readArticles, topItem.link, topItem.title) {
                                                    appRepo.isArticleRead(topItem.link, topItem.title)
                                                }

                                                if (idx > 0) {
                                                    HorizontalDivider(
                                                        modifier = Modifier.padding(vertical = 6.dp),
                                                        color = glassStyle.rimBottomEnd.copy(alpha = 0.7f)
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .subtleClickable(pressedScale = 0.985f) {
                                                            appRepo.markArticleRead(topItem.link, topItem.title, topPaper.bn, topPaper.url)
                                                            navigateToReaderWithSave(topPaper, topItem.link, topItem.title)
                                                        }
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = topItem.title,
                                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                                fontSize = 13.5.sp,
                                                                lineHeight = 18.5.sp
                                                            ),
                                                            color = if (isTopRead) {
                                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.64f)
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurface
                                                            },
                                                            fontWeight = FontWeight.Bold,
                                                            fontFamily = FontFamily.Serif,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Spacer(modifier = Modifier.height(2.dp))
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Text(
                                                                text = "${BengaliUtils.bnDigits(cov.count)}টি পত্রিকায় কভার হয়েছে • ${topItem.source}",
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    fontSize = 10.5.sp,
                                                                    lineHeight = 14.sp
                                                                ),
                                                                color = MaterialTheme.colorScheme.primary,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f, fill = false)
                                                            )
                                                            if (isTopRead) {
                                                                Spacer(modifier = Modifier.width(6.dp))
                                                                ReadStatusBadge()
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Icon(
                                                        imageVector = Icons.Default.ChevronRight,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. Smart Grouped Feed (Stories #7+)
                            if (feedStories.isNotEmpty()) {
                                item(key = "smart_feed_header") {
                                    OncePerSessionReveal(
                                        itemKey = "smart_feed_header_${loadedCategoryKey}",
                                        seenKeys = seenItemKeys,
                                        delayMillis = 90,
                                        initialOffsetYDp = 5.dp
                                    ) {
                                        Text(
                                            text = if (currentFeedMode == HomeFeedMode.LATEST_NEWS) {
                                                "সর্বশেষ নিউজ ফিড"
                                            } else {
                                                "স্মার্ট নিউজ ফিড"
                                            },
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 15.sp,
                                                lineHeight = 20.sp
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Serif,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                feedStories.forEachIndexed { idx, cov ->
                                    val first = cov.items.firstOrNull()
                                    val stableStoryKey = stableFeedKeys.getOrElse(idx) {
                                        "feed_${stableArticleIdentifier(first)}#idx$idx"
                                    }
                                    item(
                                        key = stableStoryKey,
                                        contentType = "news_story"
                                    ) {
                                        val isSmartRead = remember(appState.readArticles, first?.link, first?.title) {
                                            if (first != null) {
                                                appRepo.isArticleRead(first.link, first.title)
                                            } else {
                                                false
                                            }
                                        }
                                        // Subtle stagger only for the first 5 cards on initial category load
                                        val staggerDelay = if (idx < 5) (idx + 1) * 28 else 0

                                        OncePerSessionReveal(
                                            itemKey = stableStoryKey,
                                            seenKeys = seenItemKeys,
                                            delayMillis = staggerDelay,
                                            initialOffsetYDp = 6.dp
                                        ) {
                                            SmartStoryCard(
                                                coverage = cov,
                                                appRepo = appRepo,
                                                newsRepo = newsRepo,
                                                onOpenReader = navigateToReaderWithSave,
                                                isRead = isSmartRead
                                            )
                                        }
                                    }

                                    if (!appState.hideAds && AdMobConfig.shouldShowAdAfterFeedIndex(idx, feedStories.size)) {
                                        val slotIndex = AdMobConfig.adSlotIndexForFeedIndex(idx)
                                        val slotKey = "${loadedCategoryKey ?: "home"}_slot_$slotIndex"
                                        item(
                                            key = "native_ad_$slotKey",
                                            contentType = "native_ad"
                                        ) {
                                            PotrikaGhorNativeAd(
                                                slotKey = slotKey,
                                                slotManager = nativeAdSlotManager
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }
        }

        // Layer 2 (Floating Frosted/Liquid Glass Header & Filter Chips Overlay):
        // Single glass surface sampling the shared LayerBackdrop so scrolling headlines and
        // images blur behind the header while foreground text, buttons, and chips stay sharp.
        val useGlassChipBubbles = backdrop != null
        val topHeaderContent: @Composable ColumnScope.() -> Unit = {
            TopAppBar(
                modifier = Modifier.graphicsLayer { alpha = headerAlpha },
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "পত্রিকাঘর",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 21.sp,
                                    lineHeight = 25.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Serif
                                )
                            )
                            Text(
                                text = ".",
                                color = FlagRed,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 21.sp,
                                    lineHeight = 25.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Serif
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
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
                                    text = "আমার নিউজ",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp
                                    ),
                                    color = glassStyle.activePillContent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = BengaliUtils.bnToday(),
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
                        onClick = onOpenSearch,
                        interactionSource = searchBtnInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .pressScaleEffect(searchBtnInteraction, pressedScale = 0.90f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .liquidGlassCard(
                                    shape = CircleShape,
                                    style = glassStyle,
                                    containerColor = glassStyle.headerChipContainer,
                                    borderWidth = 0.85.dp
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = "অনুসন্ধান")
                        }
                    }
                    IconButton(
                        onClick = { if (!isLoading && !isManualRefreshing) loadData(true) },
                        enabled = !isLoading && !isManualRefreshing,
                        interactionSource = refreshBtnInteraction,
                        modifier = Modifier
                            .testTag("home_refresh_button")
                            .size(48.dp)
                            .pressScaleEffect(refreshBtnInteraction, pressedScale = 0.90f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .liquidGlassCard(
                                    shape = CircleShape,
                                    style = glassStyle,
                                    containerColor = glassStyle.headerChipContainer,
                                    borderWidth = 0.85.dp
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "রিফ্রেশ",
                                modifier = Modifier.graphicsLayer { rotationZ = refreshRotation }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                )
            )

            // Category Chips Row (with "আমার এলাকা" pinned-area filter entry near the front)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                val firstCat = activeCategories.firstOrNull()
                if (firstCat != null) {
                    item(key = firstCat.id) {
                        val isSelected = !isLocalAreaMode && selectedCategoryIndex == 0
                        HomeLiquidGlassChip(
                            label = firstCat.label,
                            selected = isSelected,
                            onClick = {
                                if (isLocalAreaMode || selectedCategoryIndex != 0) {
                                    stateHolder.saveScrollPosition(
                                        categoryKey = effectiveCatKey,
                                        feedMode = currentFeedMode,
                                        index = listState.firstVisibleItemIndex,
                                        offset = listState.firstVisibleItemScrollOffset
                                    )
                                    if (isLocalAreaMode) {
                                        appRepo.setLocalAreaFilter(false)
                                    }
                                    selectedCategoryIndex = 0
                                    stateHolder.selectedCategoryIndex = 0
                                } else if (errorMsg != null || newsItems.isEmpty()) {
                                    loadData(true)
                                }
                            },
                            shape = CircleShape,
                            fontSize = 12.5.sp,
                            reducedMotion = reducedMotion,
                            glassStyle = glassStyle,
                            unselectedContainerColor = glassStyle.headerChipContainer,
                            useGlassBubble = useGlassChipBubbles,
                            backdrop = backdrop
                        )
                    }
                }

                item(key = "my_local_area_entry_chip") {
                    val areaLabel = activePinnedArea?.let { "আমার এলাকা • ${it.labelBn}" } ?: "আমার এলাকা"
                    HomeLiquidGlassChip(
                        label = areaLabel,
                        selected = isLocalAreaMode,
                        onClick = {
                            if (allPinnedAreas.isEmpty()) {
                                showLocalAreaPicker = true
                            } else if (!isLocalAreaMode) {
                                stateHolder.saveScrollPosition(
                                    categoryKey = effectiveCatKey,
                                    feedMode = currentFeedMode,
                                    index = listState.firstVisibleItemIndex,
                                    offset = listState.firstVisibleItemScrollOffset
                                )
                                appRepo.setLocalAreaFilter(true, activePinnedArea?.id)
                            } else {
                                showLocalAreaPicker = true
                            }
                        },
                        shape = CircleShape,
                        fontSize = 12.5.sp,
                        reducedMotion = reducedMotion,
                        glassStyle = glassStyle,
                        modifier = Modifier.testTag("home_chip_my_local_area"),
                        leadingIcon = if (activePinnedArea != null) {
                            Icons.Filled.PushPin
                        } else {
                            Icons.Filled.LocationOn
                        },
                        selectedContainerColor = glassStyle.activePillContainer,
                        selectedContentColor = glassStyle.activePillContent,
                        unselectedContainerColor = glassStyle.headerChipContainer,
                        useGlassBubble = useGlassChipBubbles,
                        backdrop = backdrop
                    )
                }

                val remainingIndices = if (activeCategories.size > 1) {
                    (1 until activeCategories.size).toList()
                } else {
                    emptyList()
                }
                items(
                    items = remainingIndices,
                    key = { idx -> activeCategories[idx].id }
                ) { idx ->
                    val cat = activeCategories[idx]
                    val isSelected = !isLocalAreaMode && idx == selectedCategoryIndex
                    HomeLiquidGlassChip(
                        label = cat.label,
                        selected = isSelected,
                        onClick = {
                            if (isLocalAreaMode || selectedCategoryIndex != idx) {
                                stateHolder.saveScrollPosition(
                                    categoryKey = effectiveCatKey,
                                    feedMode = currentFeedMode,
                                    index = listState.firstVisibleItemIndex,
                                    offset = listState.firstVisibleItemScrollOffset
                                )
                                if (isLocalAreaMode) {
                                    appRepo.setLocalAreaFilter(false)
                                }
                                selectedCategoryIndex = idx
                                stateHolder.selectedCategoryIndex = idx
                            } else if (errorMsg != null || newsItems.isEmpty()) {
                                loadData(true)
                            }
                        },
                        shape = CircleShape,
                        fontSize = 12.5.sp,
                        reducedMotion = reducedMotion,
                        glassStyle = glassStyle,
                        unselectedContainerColor = glassStyle.headerChipContainer,
                        useGlassBubble = useGlassChipBubbles,
                        backdrop = backdrop
                    )
                }
            }

            // Secondary Pinned Area Switcher Row when "আমার এলাকা" filter is active (or legacy "local")
            AnimatedVisibility(visible = isLocalAreaMode || currentCat?.id == "local") {
                if (isLocalAreaMode) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = allPinnedAreas,
                            key = { "home_pinned_${it.id}" }
                        ) { area ->
                            val isSelectedArea = area.id == activePinnedArea?.id
                            HomeLiquidGlassChip(
                                label = area.labelBn,
                                selected = isSelectedArea,
                                onClick = {
                                    if (!isSelectedArea) {
                                        stateHolder.saveScrollPosition(
                                            categoryKey = effectiveCatKey,
                                            feedMode = currentFeedMode,
                                            index = listState.firstVisibleItemIndex,
                                            offset = listState.firstVisibleItemScrollOffset
                                        )
                                        appRepo.setLocalAreaFilter(true, area.id)
                                    } else if (errorMsg != null || newsItems.isEmpty()) {
                                        loadData(true)
                                    }
                                },
                                shape = CircleShape,
                                fontSize = 11.5.sp,
                                reducedMotion = reducedMotion,
                                glassStyle = glassStyle,
                                leadingIcon = Icons.Filled.LocationOn,
                                selectedContainerColor = glassStyle.activePillContainer,
                                selectedContentColor = glassStyle.activePillContent,
                                unselectedContainerColor = glassStyle.headerChipContainer,
                                useGlassBubble = useGlassChipBubbles,
                                backdrop = backdrop
                            )
                        }
                        item(key = "home_change_local_area") {
                            HomeLiquidGlassChip(
                                label = "এলাকা বদলান",
                                selected = false,
                                onClick = { showLocalAreaPicker = true },
                                shape = CircleShape,
                                fontSize = 11.5.sp,
                                reducedMotion = reducedMotion,
                                glassStyle = glassStyle,
                                modifier = Modifier.testTag("home_change_local_area_button"),
                                leadingIcon = Icons.Filled.EditLocationAlt,
                                unselectedContainerColor = glassStyle.headerChipContainer,
                                useGlassBubble = useGlassChipBubbles,
                                backdrop = backdrop
                            )
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = BangladeshLocalRegions,
                            key = { it.id }
                        ) { region ->
                            val isRegionSelected = region.id == selectedLocalRegionId
                            HomeLiquidGlassChip(
                                label = region.nameBn,
                                selected = isRegionSelected,
                                onClick = {
                                    if (selectedLocalRegionId != region.id) {
                                        stateHolder.saveScrollPosition(
                                            categoryKey = effectiveCatKey,
                                            feedMode = currentFeedMode,
                                            index = listState.firstVisibleItemIndex,
                                            offset = listState.firstVisibleItemScrollOffset
                                        )
                                        selectedLocalRegionId = region.id
                                        stateHolder.selectedLocalRegionId = region.id
                                    } else if (errorMsg != null || newsItems.isEmpty()) {
                                        loadData(true)
                                    }
                                },
                                shape = CircleShape,
                                fontSize = 11.5.sp,
                                reducedMotion = reducedMotion,
                                glassStyle = glassStyle,
                                leadingIcon = if (region.isDivision) Icons.Filled.LocationOn else null,
                                selectedContainerColor = glassStyle.activePillContainer,
                                selectedContentColor = glassStyle.activePillContent,
                                unselectedContainerColor = glassStyle.headerChipContainer,
                                useGlassBubble = useGlassChipBubbles,
                                backdrop = backdrop
                            )
                        }
                    }
                }
            }

            // Feed Mode Toggle Chips: প্রধান সংবাদ | সর্বশেষ সংবাদ + Read Status Filter: সব খবর / অপঠিত আগে
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val feedModes = listOf(
                    HomeFeedMode.TOP_STORIES to "প্রধান সংবাদ",
                    HomeFeedMode.LATEST_NEWS to "সর্বশেষ সংবাদ"
                )
                items(
                    items = feedModes,
                    key = { it.first.name }
                ) { (mode, modeLabel) ->
                    val isModeSelected = currentFeedMode == mode
                    val modeTestTag = if (mode == HomeFeedMode.TOP_STORIES) {
                        "mode_chip_top_stories"
                    } else {
                        "mode_chip_latest_news"
                    }
                    HomeLiquidGlassChip(
                        label = modeLabel,
                        selected = isModeSelected,
                        onClick = {
                            if (currentFeedMode != mode) {
                                stateHolder.saveScrollPosition(
                                    categoryKey = effectiveCatKey,
                                    feedMode = currentFeedMode,
                                    index = listState.firstVisibleItemIndex,
                                    offset = listState.firstVisibleItemScrollOffset
                                )
                                appRepo.setHomeFeedMode(mode)
                            } else if (errorMsg != null || newsItems.isEmpty()) {
                                loadData(true)
                            }
                        },
                        shape = CircleShape,
                        fontSize = 12.sp,
                        reducedMotion = reducedMotion,
                        glassStyle = glassStyle,
                        modifier = Modifier.testTag(modeTestTag),
                        leadingIcon = if (mode == HomeFeedMode.TOP_STORIES) {
                            Icons.Filled.Bolt
                        } else {
                            Icons.Filled.Schedule
                        },
                        selectedContainerColor = glassStyle.activePillContainer,
                        selectedContentColor = glassStyle.activePillContent,
                        unselectedContainerColor = glassStyle.headerChipContainer,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                        useGlassBubble = useGlassChipBubbles,
                        backdrop = backdrop
                    )
                }

                item(key = "unread_first_filter") {
                    val unreadFirst = appState.unreadFirst
                    HomeLiquidGlassChip(
                        label = if (unreadFirst) "অপঠিত আগে" else "সব খবর",
                        selected = unreadFirst,
                        onClick = { appRepo.setUnreadFirst(!unreadFirst) },
                        shape = CircleShape,
                        fontSize = 12.sp,
                        reducedMotion = reducedMotion,
                        glassStyle = glassStyle,
                        modifier = Modifier.testTag("filter_chip_unread_first"),
                        leadingIcon = if (unreadFirst) {
                            Icons.Filled.MarkEmailUnread
                        } else {
                            Icons.Filled.FilterList
                        },
                        selectedContainerColor = glassStyle.activePillContainer,
                        selectedContentColor = glassStyle.activePillContent,
                        unselectedContainerColor = glassStyle.headerChipContainer,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                        useGlassBubble = useGlassChipBubbles,
                        backdrop = backdrop
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            if ((isBackgroundRefreshing || (isLoading && newsItems.isNotEmpty())) && !isManualRefreshing) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            if (backdrop == null) {
                LiquidGlassTopOverlay(
                    isScrolled = isScrolledUnderHeader,
                    style = glassStyle,
                    cornerRadius = 22.dp,
                    borderWidth = 0.85.dp,
                    enableBlur = true,
                    blurRadius = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { headerHeightPx = it.height },
                    content = topHeaderContent
                )
            } else {
                val colorScheme = MaterialTheme.colorScheme
                val isDark = colorScheme.background.luminance() < 0.5f
                val sdkInt = Build.VERSION.SDK_INT
                val useTopBlur = GlassDefaults.enabled &&
                    GlassDefaults.topEnabled &&
                    sdkInt >= Build.VERSION_CODES.S
                val useTopVibrancy = useTopBlur && sdkInt >= Build.VERSION_CODES.TIRAMISU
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
                val topCornerRadius = 22.dp
                val topPanelShape = RoundedCornerShape(
                    bottomStart = topCornerRadius,
                    bottomEnd = topCornerRadius
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { headerHeightPx = it.height }
                        .then(
                            if (useTopBlur) {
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
                            val r = (topCornerRadius.toPx() - half)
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
                    // Sibling background touch absorber so taps on empty header space do not
                    // pass through to scrolled news cards underneath while chips/buttons work natively.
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
                        content = topHeaderContent
                    )
                }
            }

            // Soft optical edge separation skirt under the floating glass lip so scrolling news
            // glides smoothly underneath without harsh visual collision.
            LiquidGlassTopEdgeFeather(
                isScrolled = isScrolledUnderHeader,
                style = glassStyle,
                height = 10.dp
            )
        }

        if (showLocalAreaPicker) {
            LocalAreaPickerDialog(
                pinnedAreas = allPinnedAreas,
                primaryAreaId = appState.primaryPinnedArea?.id,
                activeAreaId = activePinnedArea?.id,
                glassStyle = glassStyle,
                onSelectAndPinArea = { area ->
                    stateHolder.saveScrollPosition(
                        categoryKey = effectiveCatKey,
                        feedMode = currentFeedMode,
                        index = listState.firstVisibleItemIndex,
                        offset = listState.firstVisibleItemScrollOffset
                    )
                    appRepo.pinLocalArea(area = area, makePrimary = true, activateFilter = true)
                    showLocalAreaPicker = false
                },
                onTogglePinSecondary = { area ->
                    if (appState.isAreaPinned(area.id)) {
                        appRepo.unpinLocalArea(area.id)
                    } else {
                        appRepo.pinLocalArea(area = area, makePrimary = false, activateFilter = false)
                    }
                },
                onUnpinArea = { areaId -> appRepo.unpinLocalArea(areaId) },
                onDismiss = { showLocalAreaPicker = false }
            )
        }
    }
}

/**
 * Animates a feed item only the first time it appears in the current category session.
 * Subsequent scrolls up/down render at 1f alpha and 0f offset immediately with zero overhead.
 */
@Composable
private fun OncePerSessionReveal(
    itemKey: String,
    seenKeys: MutableSet<String>,
    delayMillis: Int = 0,
    initialOffsetYDp: Dp = 6.dp,
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val alreadySeen = remember(itemKey) {
        if (reducedMotion) {
            seenKeys.add(itemKey)
            true
        } else {
            seenKeys.contains(itemKey)
        }
    }
    var visible by remember(itemKey) { mutableStateOf(alreadySeen) }
    val offsetPx = with(LocalDensity.current) { initialOffsetYDp.toPx() }

    LaunchedEffect(itemKey, reducedMotion) {
        if (!visible) {
            if (delayMillis > 0 && !reducedMotion) {
                delay(delayMillis.toLong())
            }
            seenKeys.add(itemKey)
            visible = true
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (alreadySeen || reducedMotion) 0 else MotionTokens.REVEAL_MS,
            easing = LinearOutSlowInEasing
        ),
        label = "onceRevealAlpha"
    )
    val translationY by animateFloatAsState(
        targetValue = if (visible || alreadySeen || reducedMotion) 0f else offsetPx,
        animationSpec = tween(
            durationMillis = if (alreadySeen || reducedMotion) 0 else MotionTokens.REVEAL_MS,
            easing = FastOutSlowInEasing
        ),
        label = "onceRevealTranslationY"
    )

    Box(
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha
            this.translationY = translationY
        }
    ) {
        content()
    }
}

@Composable
private fun HomeLiquidGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    shape: Shape = CircleShape,
    fontSize: TextUnit,
    reducedMotion: Boolean,
    glassStyle: LiquidGlassStyle,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    selectedContainerColor: Color = glassStyle.activePillContainer,
    selectedContentColor: Color = glassStyle.activePillContent,
    unselectedContainerColor: Color = glassStyle.chipContainer,
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurface,
    useGlassBubble: Boolean = false,
    backdrop: LayerBackdrop? = null
) {
    val chipInteraction = remember { MutableInteractionSource() }
    val useSelectedGlassBubble = useGlassBubble && selected
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val sdkInt = Build.VERSION.SDK_INT
    val canUseClearGlass = useSelectedGlassBubble &&
        GlassDefaults.enabled &&
        GlassDefaults.selectedClearEnabled &&
        sdkInt >= Build.VERSION_CODES.S
    val useClearVibrancy = canUseClearGlass && sdkInt >= Build.VERSION_CODES.TIRAMISU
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
    val clearTintBrush = if (canUseClearGlass && backdrop != null) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = clearTopAlpha),
                Color.White.copy(alpha = clearBottomAlpha)
            )
        )
    } else {
        null
    }
    val chipBg by animateColorAsState(
        targetValue = if (selected) selectedContainerColor else unselectedContainerColor,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
            easing = FastOutSlowInEasing
        ),
        label = "homeGlassChipBg"
    )
    val chipText by animateColorAsState(
        targetValue = if (selected) selectedContentColor else unselectedContentColor,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
            easing = FastOutSlowInEasing
        ),
        label = "homeGlassChipText"
    )
    val bubbleShadowColor = Color.Black.copy(alpha = GlassDefaults.selectedBubbleShadowAlpha)
    val bubbleFillBrush = if (useSelectedGlassBubble && clearTintBrush == null) {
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
        modifier = modifier
            .heightIn(min = 36.dp)
            .semantics { this.selected = selected }
            .pressScaleEffect(chipInteraction, pressedScale = 0.95f)
            .then(
                when {
                    canUseClearGlass && backdrop != null && clearTintBrush != null -> {
                        Modifier
                            .drawBackdrop(
                                backdrop = backdrop,
                                shape = { shape },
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
                                shape = shape
                            )
                    }
                    useSelectedGlassBubble && bubbleFillBrush != null -> {
                        Modifier
                            .shadow(
                                elevation = GlassDefaults.selectedBubbleShadowElevation,
                                shape = shape,
                                ambientColor = bubbleShadowColor,
                                spotColor = bubbleShadowColor
                            )
                            .clip(shape)
                            .background(brush = bubbleFillBrush, shape = shape)
                            .border(
                                width = GlassDefaults.selectedBubbleBorderWidth,
                                color = Color.White.copy(alpha = GlassDefaults.selectedBubbleBorderAlpha),
                                shape = shape
                            )
                    }
                    else -> {
                        Modifier.liquidGlassCard(
                            shape = shape,
                            style = glassStyle,
                            containerColor = chipBg,
                            borderWidth = 0.85.dp,
                            specularStrength = if (selected) 1.0f else 0.85f
                        )
                    }
                }
            )
            .clickable(
                interactionSource = chipInteraction,
                indication = LocalIndication.current,
                role = Role.Checkbox,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = chipText,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                fontSize = fontSize,
                color = chipText,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LeadStoryCard(
    coverage: Coverage,
    appRepo: AppStateRepository,
    newsRepo: NewsRepository,
    onOpenReader: (Paper, String, String) -> Unit,
    isRead: Boolean = false,
    badgeLabel: String = "প্রধান সংবাদ"
) {
    val mainItem = coverage.items.firstOrNull() ?: return
    val reducedMotion = rememberReducedMotion()
    val glassStyle = LocalLiquidGlass.current
    val cardInteraction = remember { MutableInteractionSource() }
    var expanded by remember(mainItem.link, mainItem.title) { mutableStateOf(false) }
    val paper = remember(mainItem.source, mainItem.link) {
        appRepo.allPapers.firstOrNull { it.bn == mainItem.source || it.en == mainItem.source }
            ?: Paper(mainItem.source, "", mainItem.link, "online")
    }

    val multiCoverage = coverage.count > 1
    val siblingItems = remember(coverage.items, mainItem) {
        coverage.items.drop(1) + mainItem.related
    }

    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
            easing = FastOutSlowInEasing
        ),
        label = "leadExpandArrow"
    )

    val isLeadRead = isRead

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .pressScaleEffect(cardInteraction, pressedScale = 0.986f)
            .liquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                style = glassStyle,
                containerColor = glassStyle.cardContainer,
                borderWidth = 0.85.dp
            )
            .clickable(
                interactionSource = cardInteraction,
                indication = LocalIndication.current
            ) {
                appRepo.markArticleRead(mainItem.link, mainItem.title, paper.bn, paper.url)
                onOpenReader(paper, mainItem.link, mainItem.title)
            }
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            ArticleCoverImage(
                item = mainItem,
                paper = paper,
                newsRepo = newsRepo,
                fallbackItems = siblingItems,
                shape = RoundedCornerShape(12.dp),
                fallbackAvatarSize = 42.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaperAvatar(
                    paper = paper,
                    size = 16.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = mainItem.source,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (mainItem.time != null) {
                    Text(
                        text = " • ${BengaliUtils.bnAgo(mainItem.time)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                if (isLeadRead) {
                    Spacer(modifier = Modifier.width(6.dp))
                    ReadStatusBadge()
                }
                Spacer(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier.liquidGlassCard(
                        shape = CircleShape,
                        style = glassStyle,
                        containerColor = MaterialTheme.colorScheme.tertiary.copy(
                            alpha = if (glassStyle.isDark) 0.24f else 0.14f
                        ),
                        borderWidth = 0.8.dp,
                        specularStrength = 0.85f
                    )
                ) {
                    Text(
                        text = badgeLabel,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            lineHeight = 13.sp
                        ),
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = mainItem.title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 17.5.sp,
                    lineHeight = 24.sp
                ),
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                color = if (isLeadRead) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.64f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (multiCoverage) {
                    val expandInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .pressScaleEffect(expandInteraction, pressedScale = 0.96f)
                            .liquidGlassCard(
                                shape = CircleShape,
                                style = glassStyle,
                                containerColor = glassStyle.activePillContainer,
                                borderWidth = 0.8.dp,
                                specularStrength = 0.85f
                            )
                            .clickable(
                                interactionSource = expandInteraction,
                                indication = LocalIndication.current
                            ) { expanded = !expanded }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "এই খবরটি ${BengaliUtils.bnDigits(coverage.count)}টি পত্রিকায়",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp
                                ),
                                color = glassStyle.activePillContent,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(14.dp)
                                    .graphicsLayer { rotationZ = arrowRotation },
                                tint = glassStyle.activePillContent
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                StoryQuickActions(
                    title = mainItem.title,
                    url = mainItem.link,
                    iconSize = 17.dp,
                    touchSize = 36.dp,
                    copyTag = "lead_story_copy_link",
                    shareTag = "lead_story_share"
                )
            }

            AnimatedVisibility(
                visible = expanded && multiCoverage,
                enter = expandVertically(
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
                        easing = FastOutSlowInEasing
                    )
                ) + fadeIn(
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
                        easing = FastOutSlowInEasing
                    )
                ),
                exit = shrinkVertically(
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
                        easing = FastOutSlowInEasing
                    )
                ) + fadeOut(
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else 120,
                        easing = FastOutSlowInEasing
                    )
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Text(
                        text = "অন্যান্য পত্রিকার শিরোনাম ও দৃষ্টিভঙ্গি:",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    coverage.items.drop(1).forEach { rel ->
                        val relPaper = appRepo.allPapers.firstOrNull { it.bn == rel.source || it.en == rel.source }
                            ?: Paper(rel.source, "", rel.link, "online")
                        val isRelRead = appRepo.isArticleRead(rel.link, rel.title)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .subtleClickable(pressedScale = 0.985f) {
                                    appRepo.markArticleRead(rel.link, rel.title, relPaper.bn, relPaper.url)
                                    onOpenReader(relPaper, rel.link, rel.title)
                                }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            PaperAvatar(
                                paper = relPaper,
                                size = 18.dp
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = rel.source,
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isRelRead) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        ReadStatusBadge()
                                    }
                                }
                                Text(
                                    text = rel.title,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        lineHeight = 16.5.sp
                                    ),
                                    color = if (isRelRead) {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.64f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SmartStoryCard(
    coverage: Coverage,
    appRepo: AppStateRepository,
    newsRepo: NewsRepository,
    onOpenReader: (Paper, String, String) -> Unit,
    isRead: Boolean = false
) {
    val mainItem = coverage.items.firstOrNull() ?: return
    val reducedMotion = rememberReducedMotion()
    val glassStyle = LocalLiquidGlass.current
    val cardInteraction = remember { MutableInteractionSource() }
    var expanded by remember(mainItem.link, mainItem.title) {
        mutableStateOf(false)
    }
    val paper = remember(mainItem.source, mainItem.link) {
        appRepo.allPapers.firstOrNull {
            it.bn == mainItem.source || it.en == mainItem.source
        } ?: Paper(mainItem.source, "", mainItem.link, "online")
    }

    val multiCoverage = coverage.count > 1
    val siblingItems = remember(coverage.items, mainItem) {
        coverage.items.drop(1) + mainItem.related
    }

    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
            easing = FastOutSlowInEasing
        ),
        label = "smartExpandArrow"
    )

    val isSmartRead = isRead

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .pressScaleEffect(cardInteraction, pressedScale = 0.985f)
            .liquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                style = glassStyle,
                containerColor = glassStyle.cardContainer,
                borderWidth = 0.85.dp
            )
            .clickable(
                interactionSource = cardInteraction,
                indication = LocalIndication.current
            ) {
                appRepo.markArticleRead(mainItem.link, mainItem.title, paper.bn, paper.url)
                onOpenReader(paper, mainItem.link, mainItem.title)
            }
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // A) Top metadata row: small source logo + source name + relative time
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaperAvatar(
                    paper = paper,
                    size = 14.dp
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = mainItem.source,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (mainItem.time != null) {
                    Text(
                        text = " • ${BengaliUtils.bnAgo(mainItem.time)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                if (isSmartRead) {
                    Spacer(modifier = Modifier.width(6.dp))
                    ReadStatusBadge()
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            // B) Main content row: Headline on left, Thumbnail on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = mainItem.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            lineHeight = 20.5.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        color = if (isSmartRead) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.64f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                // 4:3 Rounded Thumbnail on the right
                ArticleCoverImage(
                    item = mainItem,
                    paper = paper,
                    newsRepo = newsRepo,
                    fallbackItems = siblingItems,
                    shape = RoundedCornerShape(12.dp),
                    fallbackAvatarSize = 30.dp,
                    modifier = Modifier
                        .width(90.dp)
                        .aspectRatio(4f / 3f)
                )
            }

            // Multi-source coverage control + lightweight Share & Copy Link actions
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (multiCoverage) {
                    val expandInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .pressScaleEffect(expandInteraction, pressedScale = 0.96f)
                            .liquidGlassCard(
                                shape = CircleShape,
                                style = glassStyle,
                                containerColor = glassStyle.activePillContainer,
                                borderWidth = 0.8.dp,
                                specularStrength = 0.85f
                            )
                            .clickable(
                                interactionSource = expandInteraction,
                                indication = LocalIndication.current
                            ) { expanded = !expanded }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "এই খবরটি ${BengaliUtils.bnDigits(coverage.count)}টি পত্রিকায়",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp
                                ),
                                color = glassStyle.activePillContent,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(14.dp)
                                    .graphicsLayer { rotationZ = arrowRotation },
                                tint = glassStyle.activePillContent
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                StoryQuickActions(
                    title = mainItem.title,
                    url = mainItem.link,
                    iconSize = 16.dp,
                    touchSize = 34.dp
                )
            }

            // Smoothly animated expand/collapse of sibling newspapers' versions
            AnimatedVisibility(
                visible = expanded && multiCoverage,
                enter = expandVertically(
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
                        easing = FastOutSlowInEasing
                    )
                ) + fadeIn(
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
                        easing = FastOutSlowInEasing
                    )
                ),
                exit = shrinkVertically(
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
                        easing = FastOutSlowInEasing
                    )
                ) + fadeOut(
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else 120,
                        easing = FastOutSlowInEasing
                    )
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Text(
                        text = "অন্যান্য পত্রিকার শিরোনাম ও দৃষ্টিভঙ্গি:",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    coverage.items.drop(1).forEach { rel ->
                        val relPaper = appRepo.allPapers.firstOrNull { it.bn == rel.source || it.en == rel.source }
                            ?: Paper(rel.source, "", rel.link, "online")
                        val isRelRead = appRepo.isArticleRead(rel.link, rel.title)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .subtleClickable(pressedScale = 0.985f) {
                                    appRepo.markArticleRead(rel.link, rel.title, relPaper.bn, relPaper.url)
                                    onOpenReader(relPaper, rel.link, rel.title)
                                }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            PaperAvatar(
                                paper = relPaper,
                                size = 18.dp
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = rel.source,
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isRelRead) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        ReadStatusBadge()
                                    }
                                }
                                Text(
                                    text = rel.title,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        lineHeight = 16.5.sp
                                    ),
                                    color = if (isRelRead) {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.64f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalAreaEmptyState(
    areaLabelBn: String,
    glassStyle: LiquidGlassStyle,
    onSwitchArea: () -> Unit,
    onShowAllNews: () -> Unit,
    onRetry: () -> Unit,
    topPadding: Dp,
    bottomPadding: Dp
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = topPadding,
            bottom = bottomPadding,
            start = 16.dp,
            end = 16.dp
        ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "local_area_empty_card") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .liquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        style = glassStyle,
                        containerColor = glassStyle.cardContainer,
                        borderWidth = 0.85.dp
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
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
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = glassStyle.activePillContent,
                            modifier = Modifier
                                .padding(14.dp)
                                .size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "\"$areaLabelBn\"-এর সাম্প্রতিক কোনো সংবাদ পাওয়া যায়নি",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "এই মুহূর্তে নির্বাচিত এলাকার সাথে সামঞ্জস্যপূর্ণ কোনো খবর পাওয়া যায়নি। চাইলে অন্য এলাকা বেছে নিন অথবা সব সংবাদ দেখুন।",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onSwitchArea,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("home_local_empty_switch_area")
                        ) {
                            Text(
                                text = "এলাকা বদলান",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onShowAllNews,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("home_local_empty_show_all")
                        ) {
                            Text(
                                text = "সব সংবাদ দেখুন",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("home_local_empty_retry")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "আবার চেষ্টা করুন")
                    }
                }
            }
        }
    }
}
