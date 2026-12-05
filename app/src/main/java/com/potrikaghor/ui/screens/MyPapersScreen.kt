package com.potrikaghor.ui.screens

import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.potrikaghor.data.BlocklistRepository
import com.potrikaghor.data.DirectoryRepository
import com.potrikaghor.data.PapersData
import com.potrikaghor.model.BangladeshDistrictLabelsBn
import com.potrikaghor.model.BangladeshDivisionLabelsBn
import com.potrikaghor.model.Paper
import com.potrikaghor.model.PinnedLocalArea
import com.potrikaghor.model.pinnedAreaFromDistrict
import com.potrikaghor.model.pinnedAreaFromDivision
import com.potrikaghor.ui.components.EmptyState
import com.potrikaghor.ui.components.GlassTopPanel
import com.potrikaghor.ui.components.LocalAreaPickerDialog
import com.potrikaghor.ui.components.MotionTokens
import com.potrikaghor.ui.components.PaperAvatar
import com.potrikaghor.ui.components.liquidGlassAmbientBackdrop
import com.potrikaghor.ui.components.liquidGlassCard
import com.potrikaghor.ui.components.pressScaleEffect
import com.potrikaghor.ui.components.rememberReducedMotion
import com.potrikaghor.ui.theme.FlagRed
import com.potrikaghor.ui.theme.GlassDefaults
import com.potrikaghor.ui.theme.LiquidGlassStyle
import com.potrikaghor.ui.theme.LocalLiquidGlass
import com.potrikaghor.ui.util.BengaliUtils
import java.net.URI

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyPapersScreen(
    appRepo: AppStateRepository,
    onOpenReader: (Paper, String) -> Unit,
    onAddPaper: () -> Unit,
    onFixUrl: (Paper) -> Unit,
    backdrop: LayerBackdrop? = null
) {
    val appState by appRepo.state.collectAsState()
    val reducedMotion = rememberReducedMotion()
    val stateHolder = appRepo.myPapersStateHolder
    var selectedCat by remember { mutableStateOf(stateHolder.selectedCat) }
    var selectedDivision by remember { mutableStateOf(stateHolder.selectedDivision) }
    var selectedDistrict by remember { mutableStateOf(stateHolder.selectedDistrict) }
    var searchQuery by remember { mutableStateOf(stateHolder.searchQuery) }
    var showLocalAreaPicker by remember { mutableStateOf(false) }

    val allPinnedAreas = remember(appState.primaryPinnedArea, appState.secondaryPinnedAreas) {
        appState.allPinnedAreas()
    }
    val activePinnedArea = remember(allPinnedAreas, appState.activeLocalAreaId) {
        appState.activePinnedLocalArea()
    }

    val blockedHosts by BlocklistRepository.blockedHostsFlow.collectAsState()
    val allList = appRepo.allPapers
    val directoryEntries = remember(blockedHosts) { DirectoryRepository.getAllEntries() }
    val divisionByUrl = remember(directoryEntries) {
        directoryEntries.associate { it.websiteUrl to it.division }
    }
    val districtByUrl = remember(directoryEntries) {
        directoryEntries.associate { it.websiteUrl to it.district }
    }

    val allDirectoryAndCustom = remember(allList, directoryEntries, appState.hiddenPapers, appState.urlFixes, blockedHosts) {
        val customPapers = allList.filter { it.custom }
        val builtInByNormalizedUrl = PapersData.builtInPapers.associateBy { normalizeLookupUrl(it.url) }
        val builtInByUniqueHost = PapersData.builtInPapers
            .groupBy { normalizeLookupHost(it.url) }
            .filter { (host, list) -> host.isNotEmpty() && list.size == 1 }
            .mapValues { it.value.first() }

        val mappedDirectory = directoryEntries
            .filter { !appState.hiddenPapers.contains(it.websiteUrl) }
            .map { dir ->
                val normalizedCat = when (dir.primaryCategory) {
                    "bu" -> "biz"
                    "on" -> "online"
                    "te" -> "tech"
                    "ed" -> "edu"
                    "sp" -> "sports"
                    "jo" -> "jobs"
                    "ko" -> "kol"
                    "lo" -> "local"
                    "ma" -> "mag"
                    "bl" -> "blog"
                    "in" -> "intl"
                    else -> dir.primaryCategory
                }
                val builtInMatch = builtInByNormalizedUrl[normalizeLookupUrl(dir.websiteUrl)]
                    ?: builtInByUniqueHost[normalizeLookupHost(dir.websiteUrl)]
                Paper(
                    cat = normalizedCat,
                    bn = builtInMatch?.bn ?: dir.newspaperName,
                    en = dir.newspaperName,
                    url = dir.websiteUrl,
                    custom = false,
                    fix = appState.urlFixes[dir.websiteUrl]
                )
            }
        customPapers + mappedDirectory
    }

    val allPapersByUrl = remember(allDirectoryAndCustom) {
        allDirectoryAndCustom.associateBy { it.url }
    }

    val recentPapers = remember(appState.recents, allPapersByUrl) {
        appState.recents
            .mapNotNull { recentUrl -> allPapersByUrl[recentUrl] ?: appRepo.paperFor(recentUrl) }
            .distinctBy { it.url }
    }

    val combinedList = remember(allDirectoryAndCustom, appState.onlyShowFavorites, appState.favs) {
        if (appState.onlyShowFavorites) {
            allDirectoryAndCustom.filter { appState.favs.contains(it.url) }
        } else {
            allDirectoryAndCustom
        }
    }

    val filteredList = remember(combinedList, selectedCat, selectedDivision, selectedDistrict, searchQuery, appState.favs) {
        combinedList.filter { p ->
            val matchCat = when (selectedCat) {
                "all" -> true
                "mine" -> p.custom
                "fav" -> appState.favs.contains(p.url)
                else -> p.cat == selectedCat
            }
            val matchDiv = if (selectedCat != "local" || selectedDivision == "all") {
                true
            } else {
                divisionByUrl[p.url] == selectedDivision
            }
            val matchDist = if (selectedCat != "local" || selectedDistrict == "all") {
                true
            } else {
                districtByUrl[p.url] == selectedDistrict
            }
            val matchQuery = if (searchQuery.trim().isEmpty()) true else {
                matchesBilingualPaperSearch(
                    paper = p,
                    query = searchQuery,
                    division = divisionByUrl[p.url],
                    district = districtByUrl[p.url]
                )
            }
            matchCat && matchDiv && matchDist && matchQuery
        }
    }

    val glassStyle = LocalLiquidGlass.current
    val viewModeInteraction = remember { MutableInteractionSource() }
    val fabInteraction = remember { MutableInteractionSource() }
    val density = LocalDensity.current
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = if (headerHeightPx > 0) {
        with(density) { headerHeightPx.toDp() }
    } else {
        290.dp
    }
    val canUseBackdrop = GlassDefaults.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val useGlassBubble = backdrop != null
    val isAppReady by appRepo.isReady.collectAsState()
    val bodyState = when {
        !isAppReady -> "loading"
        filteredList.isEmpty() -> "empty"
        appState.gridView -> "grid"
        else -> "list"
    }
    val activeFilterKey = remember(
        selectedCat,
        selectedDivision,
        selectedDistrict,
        searchQuery,
        appState.onlyShowFavorites
    ) {
        stateHolder.filterKey(
            selectedCat = selectedCat,
            selectedDivision = selectedDivision,
            selectedDistrict = selectedDistrict,
            searchQuery = searchQuery,
            onlyShowFavorites = appState.onlyShowFavorites
        )
    }
    val listState = remember(activeFilterKey) {
        val savedPos = stateHolder.getListScrollPosition(activeFilterKey)
        LazyListState(
            firstVisibleItemIndex = savedPos.firstVisibleItemIndex,
            firstVisibleItemScrollOffset = savedPos.firstVisibleItemScrollOffset
        )
    }
    val gridState = remember(activeFilterKey) {
        val savedPos = stateHolder.getGridScrollPosition(activeFilterKey)
        LazyGridState(
            firstVisibleItemIndex = savedPos.firstVisibleItemIndex,
            firstVisibleItemScrollOffset = savedPos.firstVisibleItemScrollOffset
        )
    }
    val categoryRowState = remember {
        val savedPos = stateHolder.categoryRowScrollPosition
        LazyListState(
            firstVisibleItemIndex = savedPos.firstVisibleItemIndex,
            firstVisibleItemScrollOffset = savedPos.firstVisibleItemScrollOffset
        )
    }
    val divisionRowState = remember {
        val savedPos = stateHolder.divisionRowScrollPosition
        LazyListState(
            firstVisibleItemIndex = savedPos.firstVisibleItemIndex,
            firstVisibleItemScrollOffset = savedPos.firstVisibleItemScrollOffset
        )
    }
    var divisionScrollKey by remember { mutableStateOf(selectedDivision) }
    val districtRowState = remember(divisionScrollKey) {
        val savedPos = stateHolder.districtRowScrollPosition
        LazyListState(
            firstVisibleItemIndex = savedPos.firstVisibleItemIndex,
            firstVisibleItemScrollOffset = savedPos.firstVisibleItemScrollOffset
        )
    }

    fun persistStateBeforeNavigation() {
        stateHolder.updateFilters(
            selectedCat = selectedCat,
            selectedDivision = selectedDivision,
            selectedDistrict = selectedDistrict,
            searchQuery = searchQuery
        )
        stateHolder.saveCategoryRowScrollPosition(
            index = categoryRowState.firstVisibleItemIndex,
            offset = categoryRowState.firstVisibleItemScrollOffset
        )
        if (selectedCat == "local") {
            stateHolder.saveDivisionRowScrollPosition(
                index = divisionRowState.firstVisibleItemIndex,
                offset = divisionRowState.firstVisibleItemScrollOffset
            )
            stateHolder.saveDistrictRowScrollPosition(
                index = districtRowState.firstVisibleItemIndex,
                offset = districtRowState.firstVisibleItemScrollOffset
            )
        }
        if (bodyState == "grid") {
            stateHolder.saveGridScrollPosition(
                filterKey = activeFilterKey,
                index = gridState.firstVisibleItemIndex,
                offset = gridState.firstVisibleItemScrollOffset
            )
        } else if (bodyState == "list") {
            stateHolder.saveListScrollPosition(
                filterKey = activeFilterKey,
                index = listState.firstVisibleItemIndex,
                offset = listState.firstVisibleItemScrollOffset
            )
        }
    }

    fun isPinnedAreaMatched(area: PinnedLocalArea): Boolean {
        if (selectedCat != "local") return false
        val dist = area.district?.takeIf { it.isNotBlank() }
        val div = area.division?.takeIf { it.isNotBlank() }
        return when {
            dist != null -> selectedDistrict == dist
            div != null -> selectedDivision == div && selectedDistrict == "all"
            else -> selectedDivision == "all" && selectedDistrict == "all" &&
                searchQuery.trim().equals(area.labelBn.trim(), ignoreCase = true)
        }
    }

    fun applyPinnedAreaFilter(area: PinnedLocalArea) {
        val resolvedDiv = area.division?.takeIf { it.isNotBlank() }
            ?: area.district?.let { DirectoryRepository.divisionForDistrict(it) }
            ?: "all"
        val resolvedDist = area.district?.takeIf { it.isNotBlank() } ?: "all"
        val isCustomWithoutGeo = area.division.isNullOrBlank() && area.district.isNullOrBlank()
        val nextQuery = if (isCustomWithoutGeo) area.labelBn else ""

        if (selectedDivision != resolvedDiv) {
            stateHolder.saveDistrictRowScrollPosition(0, 0)
            divisionScrollKey = resolvedDiv
        }
        selectedCat = "local"
        selectedDivision = resolvedDiv
        selectedDistrict = resolvedDist
        searchQuery = nextQuery
        stateHolder.updateFilters(
            selectedCat = "local",
            selectedDivision = resolvedDiv,
            selectedDistrict = resolvedDist,
            searchQuery = nextQuery
        )
        stateHolder.saveCategoryRowScrollPosition(
            index = categoryRowState.firstVisibleItemIndex,
            offset = categoryRowState.firstVisibleItemScrollOffset
        )
        appRepo.setLocalAreaFilter(enabled = true, areaId = area.id)
    }

    DisposableEffect(categoryRowState) {
        onDispose {
            stateHolder.updateFilters(
                selectedCat = selectedCat,
                selectedDivision = selectedDivision,
                selectedDistrict = selectedDistrict,
                searchQuery = searchQuery
            )
            stateHolder.saveCategoryRowScrollPosition(
                index = categoryRowState.firstVisibleItemIndex,
                offset = categoryRowState.firstVisibleItemScrollOffset
            )
        }
    }

    LaunchedEffect(categoryRowState) {
        snapshotFlow { categoryRowState.isScrollInProgress }
            .collect { inProgress ->
                if (!inProgress) {
                    stateHolder.saveCategoryRowScrollPosition(
                        index = categoryRowState.firstVisibleItemIndex,
                        offset = categoryRowState.firstVisibleItemScrollOffset
                    )
                }
            }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Layer 1 (Full-bleed scrolling content): recorded as the shared LayerBackdrop source
        // so both the top GlassTopPanel (Layer 2) and bottom NavCapsule blur the scrolling list/grid.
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
                label = "myPapersBodyCrossfade"
            ) { state ->
                when (state) {
                    "loading" -> {
                        com.potrikaghor.ui.components.BrandedLoadingIndicator(
                            message = "পত্রিকা প্রস্তুত হচ্ছে...",
                            logoSize = 72.dp,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = headerHeightDp)
                        )
                    }
                    "empty" -> {
                        EmptyState(
                            icon = Icons.Filled.Star,
                            title = "কোনো পত্রিকা মেলেনি",
                            body = "আপনার অনুসন্ধান বা নির্বাচিত ক্যাটাগরিতে কোনো পত্রিকা পাওয়া যায়নি।",
                            actionLabel = "সব দেখুন",
                            onAction = {
                                selectedCat = "all"
                                selectedDivision = "all"
                                selectedDistrict = "all"
                                searchQuery = ""
                                divisionScrollKey = "all"
                                stateHolder.updateFilters(
                                    selectedCat = "all",
                                    selectedDivision = "all",
                                    selectedDistrict = "all",
                                    searchQuery = ""
                                )
                                stateHolder.saveDivisionRowScrollPosition(0, 0)
                                stateHolder.saveDistrictRowScrollPosition(0, 0)
                                appRepo.setOnlyShowFavorites(false)
                            },
                            modifier = Modifier.padding(top = headerHeightDp)
                        )
                    }
                    "grid" -> {
                        DisposableEffect(activeFilterKey, gridState) {
                            onDispose {
                                stateHolder.saveGridScrollPosition(
                                    filterKey = activeFilterKey,
                                    index = gridState.firstVisibleItemIndex,
                                    offset = gridState.firstVisibleItemScrollOffset
                                )
                            }
                        }
                        LaunchedEffect(activeFilterKey, gridState) {
                            snapshotFlow { gridState.isScrollInProgress }
                                .collect { inProgress ->
                                    if (!inProgress) {
                                        stateHolder.saveGridScrollPosition(
                                            filterKey = activeFilterKey,
                                            index = gridState.firstVisibleItemIndex,
                                            offset = gridState.firstVisibleItemScrollOffset
                                        )
                                    }
                                }
                        }
                        LazyVerticalGrid(
                            modifier = Modifier.fillMaxSize(),
                            state = gridState,
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                bottom = 82.dp,
                                top = headerHeightDp + 6.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredList, key = { it.url }) { paper ->
                                MyPaperGridItem(
                                    paper = paper,
                                    isFav = appState.favs.contains(paper.url),
                                    onToggleFav = { appRepo.toggleFav(paper.url) },
                                    onOpen = {
                                        persistStateBeforeNavigation()
                                        appRepo.addRecent(paper.url)
                                        onOpenReader(paper, paper.openUrl)
                                    },
                                    onFixUrl = { onFixUrl(paper) }
                                )
                            }
                        }
                    }
                    else -> {
                        DisposableEffect(activeFilterKey, listState) {
                            onDispose {
                                stateHolder.saveListScrollPosition(
                                    filterKey = activeFilterKey,
                                    index = listState.firstVisibleItemIndex,
                                    offset = listState.firstVisibleItemScrollOffset
                                )
                            }
                        }
                        LaunchedEffect(activeFilterKey, listState) {
                            snapshotFlow { listState.isScrollInProgress }
                                .collect { inProgress ->
                                    if (!inProgress) {
                                        stateHolder.saveListScrollPosition(
                                            filterKey = activeFilterKey,
                                            index = listState.firstVisibleItemIndex,
                                            offset = listState.firstVisibleItemScrollOffset
                                        )
                                    }
                                }
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = listState,
                            contentPadding = PaddingValues(
                                bottom = 82.dp,
                                top = headerHeightDp + 4.dp
                            )
                        ) {
                            items(filteredList, key = { it.url }) { paper ->
                                MyPaperListItem(
                                    paper = paper,
                                    isFav = appState.favs.contains(paper.url),
                                    onToggleFav = { appRepo.toggleFav(paper.url) },
                                    onOpen = {
                                        persistStateBeforeNavigation()
                                        appRepo.addRecent(paper.url)
                                        onOpenReader(paper, paper.openUrl)
                                    },
                                    onFixUrl = { onFixUrl(paper) },
                                    onToggleHide = { appRepo.toggleHidePaper(paper.url) }
                                )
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "আমার পত্রিকা",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 19.sp,
                                    lineHeight = 24.sp,
                                    fontWeight = FontWeight.Bold,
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
                                    text = "${BengaliUtils.bnDigits(filteredList.size)}টি",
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
                            text = "পছন্দের সোর্স ও ব্যক্তিগত রিডিং বোর্ড",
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
                        onClick = { appRepo.setGridView(!appState.gridView) },
                        interactionSource = viewModeInteraction,
                        modifier = Modifier
                            .size(40.dp)
                            .pressScaleEffect(viewModeInteraction, pressedScale = 0.90f)
                            .liquidGlassCard(
                                shape = CircleShape,
                                style = glassStyle,
                                containerColor = glassStyle.chipContainer,
                                borderWidth = 0.85.dp
                            )
                    ) {
                        Crossfade(
                            targetState = appState.gridView,
                            animationSpec = tween(
                                durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
                                easing = FastOutSlowInEasing
                            ),
                            label = "gridListToggleIcon"
                        ) { isGrid ->
                            Icon(
                                imageVector = if (isGrid) Icons.Filled.ViewAgenda else Icons.Filled.GridView,
                                contentDescription = "ভিউ মোড"
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
            )

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    stateHolder.updateFilters(searchQuery = it)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                placeholder = { Text("পত্রিকার নাম (বাংলা/English) বা লিংক খুঁজুন...", fontSize = 13.5.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            searchQuery = ""
                            stateHolder.updateFilters(searchQuery = "")
                        }) {
                            Icon(Icons.Filled.Clear, contentDescription = "মুছুন")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = glassStyle.cardContainer,
                    unfocusedContainerColor = glassStyle.chipContainer,
                    unfocusedBorderColor = glassStyle.rimMid,
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                )
            )

            // Recently Read Row ("সম্প্রতি পড়া")
            if (recentPapers.isNotEmpty() && searchQuery.isBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "সম্প্রতি পড়া",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(recentPapers, key = { "recent_${it.url}" }) { recentPaper ->
                            val recentInteraction = remember { MutableInteractionSource() }
                            val recentShape = RoundedCornerShape(16.dp)
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .widthIn(max = 190.dp)
                                    .pressScaleEffect(recentInteraction, pressedScale = 0.97f)
                                    .liquidGlassCard(
                                        shape = recentShape,
                                        style = glassStyle,
                                        containerColor = glassStyle.cardContainer,
                                        borderWidth = 0.85.dp
                                    )
                                    .clickable(
                                        interactionSource = recentInteraction,
                                        indication = LocalIndication.current
                                    ) {
                                        persistStateBeforeNavigation()
                                        appRepo.addRecent(recentPaper.url)
                                        onOpenReader(recentPaper, recentPaper.openUrl)
                                    },
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PaperAvatar(paper = recentPaper, size = 26.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = recentPaper.bn,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Category Chips Row
            val availableCategories = listOf(
                Pair("all", "সব"),
                Pair("fav", "প্রিয় (${BengaliUtils.bnDigits(appState.favs.size)})"),
                Pair("mine", "নিজের যোগ করা (${BengaliUtils.bnDigits(appState.customPapers.size)})")
            ) + PapersData.categories.drop(1).map { Pair(it.id, it.label) }
            val myAreaChipLabel = if (activePinnedArea != null) {
                "আমার এলাকা • ${activePinnedArea.labelBn}"
            } else {
                "আমার এলাকা"
            }
            val myAreaChipSelected = activePinnedArea != null && isPinnedAreaMatched(activePinnedArea)

            LazyRow(
                state = categoryRowState,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                item(key = "all") {
                    LiquidGlassFilterChip(
                        label = "সব",
                        selected = selectedCat == "all",
                        onClick = {
                            selectedCat = "all"
                            selectedDivision = "all"
                            selectedDistrict = "all"
                            divisionScrollKey = "all"
                            stateHolder.saveDivisionRowScrollPosition(0, 0)
                            stateHolder.saveDistrictRowScrollPosition(0, 0)
                            stateHolder.updateFilters(
                                selectedCat = "all",
                                selectedDivision = "all",
                                selectedDistrict = "all"
                            )
                            stateHolder.saveCategoryRowScrollPosition(
                                index = categoryRowState.firstVisibleItemIndex,
                                offset = categoryRowState.firstVisibleItemScrollOffset
                            )
                        },
                        shape = CircleShape,
                        fontSize = 12.5.sp,
                        reducedMotion = reducedMotion,
                        glassStyle = glassStyle,
                        useGlassBubble = useGlassBubble,
                        backdrop = backdrop
                    )
                }

                item(key = "__my_local_area__") {
                    LiquidGlassFilterChip(
                        label = myAreaChipLabel,
                        selected = myAreaChipSelected,
                        leadingIcon = if (activePinnedArea != null) Icons.Filled.PushPin else Icons.Filled.LocationOn,
                        onClick = {
                            val target = activePinnedArea
                            if (target == null || myAreaChipSelected) {
                                showLocalAreaPicker = true
                            } else {
                                applyPinnedAreaFilter(target)
                            }
                        },
                        shape = CircleShape,
                        fontSize = 12.5.sp,
                        reducedMotion = reducedMotion,
                        glassStyle = glassStyle,
                        useGlassBubble = useGlassBubble,
                        backdrop = backdrop,
                        modifier = Modifier.testTag("mypapers_chip_my_local_area")
                    )
                }

                items(availableCategories.drop(1), key = { it.first }) { (id, label) ->
                    val isSelected = selectedCat == id
                    LiquidGlassFilterChip(
                        label = label,
                        selected = isSelected,
                        onClick = {
                            selectedCat = id
                            if (id != "local") {
                                selectedDivision = "all"
                                selectedDistrict = "all"
                                divisionScrollKey = "all"
                                stateHolder.saveDivisionRowScrollPosition(0, 0)
                                stateHolder.saveDistrictRowScrollPosition(0, 0)
                            }
                            stateHolder.updateFilters(
                                selectedCat = id,
                                selectedDivision = selectedDivision,
                                selectedDistrict = selectedDistrict
                            )
                            stateHolder.saveCategoryRowScrollPosition(
                                index = categoryRowState.firstVisibleItemIndex,
                                offset = categoryRowState.firstVisibleItemScrollOffset
                            )
                        },
                        shape = CircleShape,
                        fontSize = 12.5.sp,
                        reducedMotion = reducedMotion,
                        glassStyle = glassStyle,
                        useGlassBubble = useGlassBubble,
                        backdrop = backdrop
                    )
                }
            }

            // Division & District Filter Rows (shown when Local category is selected)
            if (selectedCat == "local") {
                // Pinned Local Areas + Quick Pin/Unpin row surfaced at top of division/district selection
                val currentSelectionArea = remember(selectedDivision, selectedDistrict) {
                    when {
                        selectedDistrict != "all" -> {
                            val parentDiv = DirectoryRepository.divisionForDistrict(selectedDistrict)
                                ?: selectedDivision.takeIf { it != "all" }
                            pinnedAreaFromDistrict(selectedDistrict, parentDiv)
                        }
                        selectedDivision != "all" -> pinnedAreaFromDivision(selectedDivision)
                        else -> null
                    }
                }
                LazyRow(
                    modifier = Modifier.testTag("mypapers_pinned_areas_row"),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(allPinnedAreas, key = { "pinned_${it.id}" }) { area ->
                        val isPrimary = area.id == appState.primaryPinnedArea?.id
                        val matched = isPinnedAreaMatched(area)
                        LiquidGlassFilterChip(
                            label = if (isPrimary) "${area.labelBn} (প্রধান)" else area.labelBn,
                            selected = matched,
                            leadingIcon = Icons.Filled.PushPin,
                            onClick = { applyPinnedAreaFilter(area) },
                            shape = CircleShape,
                            fontSize = 11.5.sp,
                            reducedMotion = reducedMotion,
                            glassStyle = glassStyle,
                            useGlassBubble = useGlassBubble,
                            backdrop = backdrop,
                            modifier = Modifier.testTag("mypapers_pinned_area_${area.id}")
                        )
                    }

                    if (currentSelectionArea != null) {
                        val isAlreadyPinned = appState.isAreaPinned(currentSelectionArea.id)
                        item(key = "quick_pin_${currentSelectionArea.id}") {
                            LiquidGlassFilterChip(
                                label = if (isAlreadyPinned) {
                                    "${currentSelectionArea.labelBn} আনপিন"
                                } else {
                                    "${currentSelectionArea.labelBn} পিন করুন"
                                },
                                selected = false,
                                leadingIcon = if (isAlreadyPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                onClick = {
                                    if (isAlreadyPinned) {
                                        appRepo.unpinLocalArea(currentSelectionArea.id)
                                    } else {
                                        appRepo.pinLocalArea(
                                            area = currentSelectionArea,
                                            makePrimary = true,
                                            activateFilter = true
                                        )
                                    }
                                },
                                shape = CircleShape,
                                fontSize = 11.5.sp,
                                reducedMotion = reducedMotion,
                                glassStyle = glassStyle,
                                useGlassBubble = false,
                                backdrop = backdrop,
                                modifier = Modifier.testTag("mypapers_quick_pin_toggle")
                            )
                        }
                    }

                    item(key = "open_local_area_picker") {
                        LiquidGlassFilterChip(
                            label = if (allPinnedAreas.isEmpty()) "আমার এলাকা পিন করুন" else "এলাকা বাছাই",
                            selected = false,
                            leadingIcon = Icons.Filled.AddLocationAlt,
                            onClick = { showLocalAreaPicker = true },
                            shape = CircleShape,
                            fontSize = 11.5.sp,
                            reducedMotion = reducedMotion,
                            glassStyle = glassStyle,
                            useGlassBubble = false,
                            backdrop = backdrop,
                            modifier = Modifier.testTag("mypapers_open_area_picker")
                        )
                    }
                }

                DisposableEffect(divisionRowState) {
                    onDispose {
                        stateHolder.saveDivisionRowScrollPosition(
                            index = divisionRowState.firstVisibleItemIndex,
                            offset = divisionRowState.firstVisibleItemScrollOffset
                        )
                    }
                }
                LaunchedEffect(divisionRowState) {
                    snapshotFlow { divisionRowState.isScrollInProgress }
                        .collect { inProgress ->
                            if (!inProgress) {
                                stateHolder.saveDivisionRowScrollPosition(
                                    index = divisionRowState.firstVisibleItemIndex,
                                    offset = divisionRowState.firstVisibleItemScrollOffset
                                )
                            }
                        }
                }

                val divisions = listOf(
                    "all" to "সব বিভাগ",
                    "Dhaka" to "ঢাকা",
                    "Chittagong" to "চট্টগ্রাম",
                    "Rajshahi" to "রাজশাহী",
                    "Khulna" to "খুলনা",
                    "Barisal" to "বরিশাল",
                    "Sylhet" to "সিলেট",
                    "Rangpur" to "রংপুর",
                    "Mymensingh" to "ময়মনসিংহ"
                )
                LazyRow(
                    state = divisionRowState,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(divisions, key = { it.first }) { (divId, divLabel) ->
                        LiquidGlassFilterChip(
                            label = divLabel,
                            selected = selectedDivision == divId,
                            onClick = {
                                if (selectedDivision != divId) {
                                    stateHolder.saveDistrictRowScrollPosition(0, 0)
                                    divisionScrollKey = divId
                                }
                                selectedDivision = divId
                                selectedDistrict = "all"
                                stateHolder.updateFilters(
                                    selectedDivision = divId,
                                    selectedDistrict = "all"
                                )
                                stateHolder.saveDivisionRowScrollPosition(
                                    index = divisionRowState.firstVisibleItemIndex,
                                    offset = divisionRowState.firstVisibleItemScrollOffset
                                )
                            },
                            shape = CircleShape,
                            fontSize = 11.5.sp,
                            reducedMotion = reducedMotion,
                            glassStyle = glassStyle,
                            useGlassBubble = useGlassBubble,
                            backdrop = backdrop
                        )
                    }
                }

                val availableDistricts = remember(directoryEntries, selectedDivision) {
                    directoryEntries
                        .asSequence()
                        .filter { !it.district.isNullOrBlank() && (selectedDivision == "all" || it.division == selectedDivision) }
                        .mapNotNull { it.district }
                        .distinct()
                        .sortedBy { BangladeshDistrictLabelsBn[it] ?: it }
                        .toList()
                }
                if (availableDistricts.isNotEmpty()) {
                    DisposableEffect(districtRowState) {
                        onDispose {
                            stateHolder.saveDistrictRowScrollPosition(
                                index = districtRowState.firstVisibleItemIndex,
                                offset = districtRowState.firstVisibleItemScrollOffset
                            )
                        }
                    }
                    LaunchedEffect(districtRowState) {
                        snapshotFlow { districtRowState.isScrollInProgress }
                            .collect { inProgress ->
                                if (!inProgress) {
                                    stateHolder.saveDistrictRowScrollPosition(
                                        index = districtRowState.firstVisibleItemIndex,
                                        offset = districtRowState.firstVisibleItemScrollOffset
                                    )
                                }
                            }
                    }
                    val districtChips = remember(availableDistricts) {
                        listOf("all" to "সব জেলা") + availableDistricts.map {
                            it to (BangladeshDistrictLabelsBn[it] ?: it)
                        }
                    }
                    LazyRow(
                        state = districtRowState,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        items(districtChips, key = { it.first }) { (distId, distLabel) ->
                            LiquidGlassFilterChip(
                                label = distLabel,
                                selected = selectedDistrict == distId,
                                onClick = {
                                    selectedDistrict = distId
                                    stateHolder.updateFilters(selectedDistrict = distId)
                                    stateHolder.saveDistrictRowScrollPosition(
                                        index = districtRowState.firstVisibleItemIndex,
                                        offset = districtRowState.firstVisibleItemScrollOffset
                                    )
                                },
                                shape = CircleShape,
                                fontSize = 11.5.sp,
                                reducedMotion = reducedMotion,
                                glassStyle = glassStyle,
                                useGlassBubble = useGlassBubble,
                                backdrop = backdrop
                            )
                        }
                    }
                }
            }

            // Only favorites toggle row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "শুধু পছন্দের পত্রিকা প্রদর্শন",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Switch(
                    checked = appState.onlyShowFavorites,
                    onCheckedChange = { appRepo.setOnlyShowFavorites(it) }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
        }

        // Layer 3 (Floating Action Button anchored at bottom-end as in the original Scaffold):
        FloatingActionButton(
            onClick = onAddPaper,
            interactionSource = fabInteraction,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .pressScaleEffect(fabInteraction, pressedScale = 0.95f),
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Row(modifier = Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("পত্রিকা যোগ করুন", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        if (showLocalAreaPicker) {
            LocalAreaPickerDialog(
                pinnedAreas = allPinnedAreas,
                primaryAreaId = appState.primaryPinnedArea?.id,
                activeAreaId = activePinnedArea?.id,
                initialDivisionFilter = selectedDivision,
                glassStyle = glassStyle,
                onSelectAndPinArea = { area ->
                    appRepo.pinLocalArea(area, makePrimary = true, activateFilter = true)
                    applyPinnedAreaFilter(area)
                    showLocalAreaPicker = false
                },
                onTogglePinSecondary = { area ->
                    if (appState.isAreaPinned(area.id)) {
                        appRepo.unpinLocalArea(area.id)
                    } else {
                        appRepo.pinLocalArea(area, makePrimary = false, activateFilter = false)
                    }
                },
                onUnpinArea = { areaId ->
                    appRepo.unpinLocalArea(areaId)
                },
                onDismiss = { showLocalAreaPicker = false }
            )
        }
    }
}

@Composable
private fun LiquidGlassFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    shape: Shape = CircleShape,
    fontSize: TextUnit,
    reducedMotion: Boolean,
    glassStyle: LiquidGlassStyle,
    useGlassBubble: Boolean = false,
    backdrop: LayerBackdrop? = null
) {
    val chipInteraction = remember { MutableInteractionSource() }
    val useSelectedGlassBubble = useGlassBubble && selected
    val isDark = glassStyle.isDark
    val canUseClearGlass = useSelectedGlassBubble &&
        GlassDefaults.enabled &&
        GlassDefaults.selectedClearEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val useClearLens = canUseClearGlass &&
        GlassDefaults.selectedLensEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val useClearVibrancy = canUseClearGlass &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val targetBg = if (selected) {
        glassStyle.activePillContainer
    } else {
        glassStyle.chipContainer
    }
    val chipBg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
            easing = FastOutSlowInEasing
        ),
        label = "glassChipBg"
    )
    val chipText by animateColorAsState(
        targetValue = if (selected) glassStyle.activePillContent else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
            easing = FastOutSlowInEasing
        ),
        label = "glassChipText"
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
    val clearTintBrush = if (canUseClearGlass) {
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
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = chipText,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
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
fun MyPaperListItem(
    paper: Paper,
    isFav: Boolean,
    onToggleFav: () -> Unit,
    onOpen: () -> Unit,
    onFixUrl: () -> Unit,
    onToggleHide: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val glassStyle = LocalLiquidGlass.current
    val cardShape = RoundedCornerShape(18.dp)
    val cardInteraction = remember { MutableInteractionSource() }
    val favInteraction = remember { MutableInteractionSource() }
    val editInteraction = remember { MutableInteractionSource() }
    val starTint by animateColorAsState(
        targetValue = if (isFav) FlagRed else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
            easing = FastOutSlowInEasing
        ),
        label = "listStarTint"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .pressScaleEffect(cardInteraction, pressedScale = 0.985f)
            .liquidGlassCard(
                shape = cardShape,
                style = glassStyle,
                containerColor = glassStyle.cardContainer,
                borderWidth = 0.85.dp
            )
            .clickable(
                interactionSource = cardInteraction,
                indication = LocalIndication.current,
                onClick = onOpen
            )
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PaperAvatar(paper = paper, size = 38.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = paper.bn,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            lineHeight = 20.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif
                    )
                    if (paper.custom) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier.liquidGlassCard(
                                shape = CircleShape,
                                style = glassStyle,
                                containerColor = glassStyle.activePillContainer,
                                borderWidth = 0.75.dp,
                                specularStrength = 0.8f
                            )
                        ) {
                            Text(
                                text = "কাস্টম",
                                fontSize = 9.5.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                                color = glassStyle.activePillContent
                            )
                        }
                    }
                }
                Text(
                    text = if (paper.en.isNotEmpty()) "${paper.en} • ${paper.host}" else paper.host,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onFixUrl,
                interactionSource = editInteraction,
                modifier = Modifier
                    .size(36.dp)
                    .pressScaleEffect(editInteraction, pressedScale = 0.88f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "লিংক ঠিক করুন",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onToggleFav,
                interactionSource = favInteraction,
                modifier = Modifier
                    .size(36.dp)
                    .pressScaleEffect(favInteraction, pressedScale = 0.86f)
            ) {
                Crossfade(
                    targetState = isFav,
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
                        easing = FastOutSlowInEasing
                    ),
                    label = "listStarCrossfade"
                ) { favored ->
                    Icon(
                        imageVector = if (favored) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "পছন্দের তালিকা",
                        tint = starTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MyPaperGridItem(
    paper: Paper,
    isFav: Boolean,
    onToggleFav: () -> Unit,
    onOpen: () -> Unit,
    onFixUrl: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val glassStyle = LocalLiquidGlass.current
    val cardShape = RoundedCornerShape(18.dp)
    val cardInteraction = remember { MutableInteractionSource() }
    val favInteraction = remember { MutableInteractionSource() }
    val starTint by animateColorAsState(
        targetValue = if (isFav) FlagRed else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
            easing = FastOutSlowInEasing
        ),
        label = "gridStarTint"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pressScaleEffect(cardInteraction, pressedScale = 0.98f)
            .liquidGlassCard(
                shape = cardShape,
                style = glassStyle,
                containerColor = glassStyle.cardContainer,
                borderWidth = 0.85.dp
            )
            .clickable(
                interactionSource = cardInteraction,
                indication = LocalIndication.current,
                onClick = onOpen
            )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaperAvatar(paper = paper, size = 34.dp)
                IconButton(
                    onClick = onToggleFav,
                    interactionSource = favInteraction,
                    modifier = Modifier
                        .size(28.dp)
                        .pressScaleEffect(favInteraction, pressedScale = 0.86f)
                ) {
                    Crossfade(
                        targetState = isFav,
                        animationSpec = tween(
                            durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
                            easing = FastOutSlowInEasing
                        ),
                        label = "gridStarCrossfade"
                    ) { favored ->
                        Icon(
                            imageVector = if (favored) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "পছন্দের তালিকা",
                            tint = starTint,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = paper.bn,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp
                ),
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = paper.host,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun normalizeLookupUrl(url: String): String =
    url.trim().trimEnd('/').lowercase()
        .replace("http://", "https://")
        .replace("://www.", "://")

private fun normalizeLookupHost(url: String): String = try {
    URI(url.trim()).host?.lowercase()?.removePrefix("www.") ?: ""
} catch (_: Exception) {
    ""
}

private fun hasBengaliChars(text: String): Boolean =
    text.any { it in '\u0980'..'\u09FF' }

private fun matchesBilingualPaperSearch(
    paper: Paper,
    query: String,
    division: String?,
    district: String?
): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true

    val bnLower = paper.bn.lowercase()
    val enLower = paper.en.lowercase()
    val urlLower = paper.url.lowercase()
    val fixLower = (paper.fix ?: "").lowercase()
    val divLower = (division ?: "").lowercase()
    val distLower = (district ?: "").lowercase()
    val divBnLower = (division?.let { BangladeshDivisionLabelsBn[it] } ?: "").lowercase()
    val distBnLower = (district?.let { BangladeshDistrictLabelsBn[it] } ?: "").lowercase()

    if (bnLower.contains(q) ||
        enLower.contains(q) ||
        urlLower.contains(q) ||
        fixLower.contains(q) ||
        divLower.contains(q) ||
        distLower.contains(q) ||
        divBnLower.contains(q) ||
        distBnLower.contains(q)
    ) {
        return true
    }

    if (hasBengaliChars(q)) {
        val collapsedTarget = (enLower + " " + urlLower + " " + divLower + " " + distLower)
            .replace(Regex("[^a-z0-9]"), "")
        val latinCandidates = buildBengaliToLatinCandidates(q)
        for (candidate in latinCandidates) {
            if (candidate.isBlank()) continue
            if (enLower.contains(candidate) ||
                urlLower.contains(candidate) ||
                divLower.contains(candidate) ||
                distLower.contains(candidate)
            ) {
                return true
            }
            val collapsedCandidate = candidate.replace(Regex("[^a-z0-9]"), "")
            if (collapsedCandidate.length >= 2 && collapsedTarget.contains(collapsedCandidate)) {
                return true
            }
        }
    } else {
        val collapsedEnQuery = q.replace(Regex("[^a-z0-9]"), "")
        if (collapsedEnQuery.length >= 2) {
            val collapsedTarget = (enLower + " " + urlLower).replace(Regex("[^a-z0-9]"), "")
            if (collapsedTarget.contains(collapsedEnQuery)) {
                return true
            }
        }
    }

    return false
}

private val BENGALI_WORD_TRANSLITERATIONS = listOf(
    "প্রথম আলো" to listOf("prothom alo", "prothomalo"),
    "কালের কণ্ঠ" to listOf("kaler kantho", "kalerkantho"),
    "বাংলাদেশ প্রতিদিন" to listOf("bangladesh pratidin", "bd-pratidin"),
    "নয়া দিগন্ত" to listOf("naya diganta", "nayadiganta"),
    "নয়া দিগন্ত" to listOf("naya diganta", "nayadiganta"),
    "আমাদের সময়" to listOf("amader shomoy", "amadershomoy"),
    "আমাদের সময়" to listOf("amader shomoy", "amadershomoy"),
    "যায়যায়দিন" to listOf("jaijaidin", "jai jai din"),
    "যায়যায়দিন" to listOf("jaijaidin", "jai jai din"),
    "ভোরের কাগজ" to listOf("bhorer kagoj", "vorerkagoj"),
    "দেশ রূপান্তর" to listOf("desh rupantor"),
    "আজকের পত্রিকা" to listOf("ajker patrika"),
    "মানবজমিন" to listOf("manob zamin", "manab zamin", "mzamin"),
    "দৈনিক" to listOf("dainik", "daily"),
    "প্রথম" to listOf("prothom"),
    "আলো" to listOf("alo"),
    "যুগান্তর" to listOf("jugantor"),
    "ইত্তেফাক" to listOf("ittefaq"),
    "সমকাল" to listOf("samakal"),
    "ইনকিলাব" to listOf("inqilab"),
    "জনকণ্ঠ" to listOf("janakantha"),
    "কালবেলা" to listOf("kalbela"),
    "সংবাদ" to listOf("sangbad", "sambad"),
    "খবর" to listOf("khabor", "khobor"),
    "বার্তা" to listOf("barta"),
    "প্রতিদিন" to listOf("pratidin", "protidin"),
    "পত্রিকা" to listOf("patrika"),
    "সময়" to listOf("shomoy", "somoy"),
    "সময়" to listOf("shomoy", "somoy"),
    "আমাদের" to listOf("amader"),
    "আজকের" to listOf("ajker"),
    "বাংলাদেশ" to listOf("bangladesh"),
    "বাংলা" to listOf("bangla"),
    "দেশ" to listOf("desh"),
    "নিউজ" to listOf("news"),
    "টাইমস" to listOf("times"),
    "পোস্ট" to listOf("post"),
    "ডেইলি" to listOf("daily"),
    "স্টার" to listOf("star"),
    "ট্রিবিউন" to listOf("tribune"),
    "টিভি" to listOf("tv"),
    "বিডি" to listOf("bd"),
    "২৪" to listOf("24"),
    "ঢাকা" to listOf("dhaka"),
    "চট্টগ্রাম" to listOf("chittagong", "chattogram"),
    "রাজশাহী" to listOf("rajshahi"),
    "খুলনা" to listOf("khulna"),
    "বরিশাল" to listOf("barisal", "barishal"),
    "সিলেট" to listOf("sylhet"),
    "রংপুর" to listOf("rangpur"),
    "ময়মনসিংহ" to listOf("mymensingh"),
    "ময়মনসিংহ" to listOf("mymensingh"),
    "কুমিল্লা" to listOf("comilla", "cumilla"),
    "কক্সবাজার" to listOf("cox's bazar", "coxsbazar"),
    "যশোর" to listOf("jessore", "jashore"),
    "বগুড়া" to listOf("bogra", "bogura"),
    "বগুড়া" to listOf("bogra", "bogura")
)

private fun buildBengaliToLatinCandidates(bnQuery: String): List<String> {
    val results = linkedSetOf<String>()
    var primary = bnQuery
    var secondary = bnQuery
    for ((bn, enVariants) in BENGALI_WORD_TRANSLITERATIONS) {
        if (primary.contains(bn)) {
            primary = primary.replace(bn, enVariants.first())
            secondary = secondary.replace(bn, enVariants.last())
        }
    }
    results.add(transliterateRemainingBengali(primary).trim())
    results.add(transliterateRemainingBengali(secondary).trim())
    results.add(transliterateRemainingBengali(bnQuery).trim())
    return results.filter { it.isNotBlank() }
}

private fun transliterateRemainingBengali(input: String): String {
    val normalized = input
        .replace("\u09AF\u09BC", "y")
        .replace("\u09A1\u09BC", "r")
        .replace("\u09A2\u09BC", "r")
    val sb = StringBuilder(normalized.length * 2)
    for (ch in normalized) {
        val mapped = when (ch) {
            'অ' -> "o"
            'আ', 'া' -> "a"
            'ই', 'ঈ', 'ি', 'ী' -> "i"
            'উ', 'ঊ', 'ু', 'ূ' -> "u"
            'ঋ', 'ৃ' -> "ri"
            'এ', 'ে' -> "e"
            'ঐ', 'ৈ' -> "oi"
            'ও', 'ো' -> "o"
            'ঔ', 'ৌ' -> "ou"
            'ক', 'খ' -> if (ch == 'ক') "k" else "kh"
            'গ', 'ঘ' -> if (ch == 'গ') "g" else "gh"
            'ঙ', 'ং' -> "ng"
            'চ' -> "ch"
            'ছ' -> "chh"
            'জ', 'য' -> "j"
            'ঝ' -> "jh"
            'ঞ' -> "n"
            'ট', 'ত', 'ৎ' -> "t"
            'ঠ', 'থ' -> "th"
            'ড', 'দ' -> "d"
            'ঢ', 'ধ' -> "dh"
            'ন', 'ণ' -> "n"
            'প' -> "p"
            'ফ' -> "f"
            'ব', 'ভ' -> if (ch == 'ব') "b" else "bh"
            'ম' -> "m"
            '\u09DF' -> "y"
            'র', '\u09DC', '\u09DD' -> "r"
            'ল' -> "l"
            'শ', 'ষ' -> "sh"
            'স' -> "s"
            'হ' -> "h"
            '০' -> "0"
            '১' -> "1"
            '২' -> "2"
            '৩' -> "3"
            '৪' -> "4"
            '৫' -> "5"
            '৬' -> "6"
            '৭' -> "7"
            '৮' -> "8"
            '৯' -> "9"
            '্', 'ঁ', '়' -> ""
            else -> ch.toString()
        }
        sb.append(mapped)
    }
    return sb.toString().replace(Regex("\\s+"), " ")
}
