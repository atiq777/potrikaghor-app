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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.potrikaghor.data.ArticleExtractor
import com.potrikaghor.model.Bookmark
import com.potrikaghor.model.DefaultBookmarkFolders
import com.potrikaghor.model.Paper
import com.potrikaghor.ui.components.EmptyState
import com.potrikaghor.ui.components.GlassTopPanel
import com.potrikaghor.ui.components.MotionTokens
import com.potrikaghor.ui.components.PaperAvatar
import com.potrikaghor.ui.components.liquidGlassAmbientBackdrop
import com.potrikaghor.ui.components.liquidGlassCard
import com.potrikaghor.ui.components.pressScaleEffect
import com.potrikaghor.ui.components.rememberReducedMotion
import com.potrikaghor.ui.theme.BrandGreen
import com.potrikaghor.ui.theme.GlassDefaults
import com.potrikaghor.ui.theme.LiquidGlassStyle
import com.potrikaghor.ui.theme.LocalLiquidGlass
import com.potrikaghor.ui.util.BengaliUtils
import com.potrikaghor.ui.util.StoryQuickActions
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    appRepo: AppStateRepository,
    onOpenReader: (Paper, String, String) -> Unit,
    backdrop: LayerBackdrop? = null
) {
    val appState by appRepo.state.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val reducedMotion = rememberReducedMotion()
    val glassStyle = LocalLiquidGlass.current

    var selectedFolder by remember { mutableStateOf("সব") }
    var changeFolderBookmark by remember { mutableStateOf<Bookmark?>(null) }
    var showReadingHistoryTab by remember { mutableStateOf(false) }

    val bookmarks = appState.bookmarks
    val readHistory = appState.readHistory
    val filteredBookmarks = remember(bookmarks, selectedFolder) {
        if (selectedFolder == "সব") bookmarks else bookmarks.filter { it.folder == selectedFolder }
    }
    val density = LocalDensity.current
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = if (headerHeightPx > 0) {
        with(density) { headerHeightPx.toDp() }
    } else {
        if (showReadingHistoryTab) 164.dp else 212.dp
    }
    val canUseBackdrop = GlassDefaults.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val useGlassBubble = backdrop != null
    val isAppReady by appRepo.isReady.collectAsState()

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
            if (showReadingHistoryTab) {
                if (readHistory.isEmpty()) {
                    EmptyState(
                        icon = Icons.Filled.History,
                        title = "কোনো পঠিত খবর নেই",
                        body = "আপনি যে খবরগুলো পড়বেন সেগুলোর তালিকা এখানে সংরক্ষিত থাকবে, যাতে পরে সহজেই খুঁজে পান।",
                        modifier = Modifier.padding(top = headerHeightDp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = headerHeightDp + 4.dp, bottom = 82.dp)
                    ) {
                        items(
                            items = readHistory,
                            key = { "${it.url}_${it.readAt}" }
                        ) { hist ->
                            val paper = appRepo.paperFor(hist.paperUrl)
                                ?: appRepo.allPapers.firstOrNull { it.bn == hist.sourceName || it.en == hist.sourceName }
                                ?: Paper(hist.sourceName, "", hist.paperUrl, "online")

                            val cardInteraction = remember { MutableInteractionSource() }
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
                                        onOpenReader(paper, hist.url, hist.title)
                                    }
                            ) {
                                Column(modifier = Modifier.padding(11.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PaperAvatar(paper = paper, size = 26.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = hist.sourceName,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontSize = 11.5.sp,
                                                    lineHeight = 15.sp
                                                ),
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "পড়া হয়েছে ${BengaliUtils.bnAgo(hist.readAt)}",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 11.sp,
                                                    lineHeight = 14.sp
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StoryQuickActions(
                                            title = hist.title,
                                            url = hist.url,
                                            iconSize = 16.dp,
                                            touchSize = 34.dp
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Text(
                                        text = hist.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 14.5.sp,
                                            lineHeight = 20.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Serif,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val bookmarksState = when {
                    !isAppReady -> "loading"
                    filteredBookmarks.isEmpty() -> "empty"
                    else -> "list"
                }

                Crossfade(
                    targetState = bookmarksState,
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
                        easing = FastOutSlowInEasing
                    ),
                    label = "bookmarksCrossfade"
                ) { state ->
                    when (state) {
                        "loading" -> {
                            com.potrikaghor.ui.components.BrandedLoadingIndicator(
                                message = "লোড হচ্ছে...",
                                logoSize = 72.dp,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = headerHeightDp)
                            )
                        }
                        "empty" -> {
                            EmptyState(
                                icon = Icons.Filled.Bookmark,
                                title = "কোনো বুকমার্ক নেই",
                                body = if (selectedFolder == "সব") {
                                    "কোনো খবর পড়ার সময় উপরের বুকমার্ক আইকন চাপলে সেটি এখানে ফোল্ডারে সেভ হবে এবং অফলাইনেও পড়া যাবে।"
                                } else {
                                    "'$selectedFolder' ফোল্ডারে বর্তমানে কোনো খবর নেই।"
                                },
                                modifier = Modifier.padding(top = headerHeightDp)
                            )
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = headerHeightDp + 4.dp, bottom = 82.dp)
                            ) {
                                items(
                                    items = filteredBookmarks,
                                    key = { it.url }
                                ) { bookmark ->
                                    val paper = appRepo.paperFor(bookmark.paperUrl)
                                        ?: Paper(bookmark.title, "", bookmark.paperUrl, "all")
                                    val cardInteraction = remember { MutableInteractionSource() }
                                    val folderInteraction = remember { MutableInteractionSource() }
                                    val delInteraction = remember { MutableInteractionSource() }
                                    val hasOfflineCopy = remember(bookmark.offlineContent) {
                                        ArticleExtractor.hasValidOfflineContent(bookmark.offlineContent)
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 4.dp)
                                            .testTag("bookmark_card")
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
                                                onOpenReader(paper, bookmark.url, bookmark.title)
                                            }
                                    ) {
                                        Column(modifier = Modifier.padding(11.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                PaperAvatar(paper = paper, size = 28.dp)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = paper.bn,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontSize = 11.5.sp,
                                                            lineHeight = 15.sp
                                                        ),
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = BengaliUtils.bnAgo(bookmark.savedAt),
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            fontSize = 11.sp,
                                                            lineHeight = 14.sp
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                // Folder Badge
                                                Box(
                                                    modifier = Modifier
                                                        .pressScaleEffect(folderInteraction, pressedScale = 0.95f)
                                                        .liquidGlassCard(
                                                            shape = CircleShape,
                                                            style = glassStyle,
                                                            containerColor = glassStyle.activePillContainer,
                                                            borderWidth = 0.8.dp,
                                                            specularStrength = 0.85f
                                                        )
                                                        .clickable(
                                                            interactionSource = folderInteraction,
                                                            indication = LocalIndication.current
                                                        ) { changeFolderBookmark = bookmark }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.Folder,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(12.dp),
                                                            tint = glassStyle.activePillContent
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = bookmark.folder,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontSize = 10.5.sp,
                                                                lineHeight = 14.sp
                                                            ),
                                                            color = glassStyle.activePillContent,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }

                                                IconButton(
                                                    onClick = {
                                                        val removed = bookmark
                                                        val idx = bookmarks.indexOf(removed)
                                                        appRepo.removeBookmark(bookmark.url)
                                                        scope.launch {
                                                            val res = snackbarHostState.showSnackbar(
                                                                message = "বুকমার্ক সরানো হয়েছে",
                                                                actionLabel = "ফিরিয়ে আনুন",
                                                                duration = SnackbarDuration.Short
                                                            )
                                                            if (res == SnackbarResult.ActionPerformed) {
                                                                appRepo.restoreBookmark(removed, idx)
                                                            }
                                                        }
                                                    },
                                                    interactionSource = delInteraction,
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .pressScaleEffect(delInteraction, pressedScale = 0.88f)
                                                ) {
                                                    Icon(
                                                        Icons.Filled.DeleteOutline,
                                                        contentDescription = "মুছুন",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(7.dp))

                                            Text(
                                                text = bookmark.title,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontSize = 15.sp,
                                                    lineHeight = 20.5.sp
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Serif,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                if (hasOfflineCopy) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.testTag("bookmark_offline_badge")
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.OfflinePin,
                                                            contentDescription = null,
                                                            tint = BrandGreen,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "অফলাইনে সংরক্ষিত",
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                fontSize = 11.sp,
                                                                lineHeight = 14.sp
                                                            ),
                                                            color = BrandGreen,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                } else {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.testTag("bookmark_online_badge")
                                                    ) {
                                                        Icon(
                                                            Icons.Outlined.CloudDownload,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "অনলাইন কপি • খুললে সেভ হবে",
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                fontSize = 11.sp,
                                                                lineHeight = 14.sp
                                                            ),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                                        )
                                                    }
                                                }
                                                StoryQuickActions(
                                                    title = bookmark.title,
                                                    url = bookmark.url,
                                                    iconSize = 16.dp,
                                                    touchSize = 34.dp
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
                                text = "বুকমার্ক ও পঠন ইতিহাস",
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
                                    text = if (showReadingHistoryTab) {
                                        "${BengaliUtils.bnDigits(readHistory.size)}টি পঠিত"
                                    } else {
                                        "${BengaliUtils.bnDigits(bookmarks.size)}টি সেভ করা"
                                    },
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
                            text = if (showReadingHistoryTab) {
                                "আপনার সম্প্রতি পড়া সংবাদের তালিকা"
                            } else {
                                "ফোল্ডারে সাজানো আপনার পছন্দের সংবাদ"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (showReadingHistoryTab && readHistory.isNotEmpty()) {
                        TextButton(onClick = { appRepo.clearReadHistory() }) {
                            Text("ইতিহাস মুছুন", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }
                }
            )

            // Segmented Switch: Bookmarks vs Reading History
            BookmarksGlassTabSwitch(
                showReadingHistoryTab = showReadingHistoryTab,
                bookmarksCount = bookmarks.size,
                historyCount = readHistory.size,
                reducedMotion = reducedMotion,
                glassStyle = glassStyle,
                useGlassBubble = useGlassBubble,
                backdrop = backdrop,
                onSelectHistory = { showReadingHistoryTab = it }
            )

            if (!showReadingHistoryTab) {
                // Folder Tabs
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(DefaultBookmarkFolders, key = { it }) { folder ->
                        val isSelected = selectedFolder == folder
                        val count = if (folder == "সব") bookmarks.size else bookmarks.count { it.folder == folder }
                        BookmarksGlassFolderChip(
                            label = "$folder (${BengaliUtils.bnDigits(count)})",
                            selected = isSelected,
                            reducedMotion = reducedMotion,
                            glassStyle = glassStyle,
                            useGlassBubble = useGlassBubble,
                            backdrop = backdrop,
                            onClick = { selectedFolder = folder }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }

        // Layer 3 (SnackbarHost anchored at bottom-center as in the original Scaffold):
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    // Change Folder Dialog
    if (changeFolderBookmark != null) {
        val b = changeFolderBookmark!!
        AlertDialog(
            onDismissRequest = { changeFolderBookmark = null },
            title = { Text("ফোল্ডার পরিবর্তন করুন") },
            text = {
                Column {
                    Text(
                        text = b.title,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    DefaultBookmarkFolders.drop(1).forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    appRepo.updateBookmarkFolder(b.url, folder)
                                    changeFolderBookmark = null
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Folder,
                                contentDescription = null,
                                tint = if (b.folder == folder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = folder,
                                fontWeight = if (b.folder == folder) FontWeight.Bold else FontWeight.Normal,
                                color = if (b.folder == folder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { changeFolderBookmark = null }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
private fun BookmarksGlassTabSwitch(
    showReadingHistoryTab: Boolean,
    bookmarksCount: Int,
    historyCount: Int,
    reducedMotion: Boolean,
    glassStyle: LiquidGlassStyle,
    useGlassBubble: Boolean = false,
    backdrop: LayerBackdrop? = null,
    onSelectHistory: (Boolean) -> Unit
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
            .padding(horizontal = 14.dp, vertical = 5.dp)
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
        val tabs = listOf(
            false to "বুকমার্ক (${BengaliUtils.bnDigits(bookmarksCount)})",
            true to "সাম্প্রতিক পঠন (${BengaliUtils.bnDigits(historyCount)})"
        )
        tabs.forEach { (isHistory, label) ->
            val isSelected = showReadingHistoryTab == isHistory
            val useSelectedGlassBubble = useGlassBubble && isSelected
            val tabInteraction = remember(isHistory) { MutableInteractionSource() }
            val tabBg by animateColorAsState(
                targetValue = if (isSelected) glassStyle.activePillContainer else Color.Transparent,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
                    easing = FastOutSlowInEasing
                ),
                label = "bookmarksTabBg"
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
                label = "bookmarksTabText"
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
                        onClick = { onSelectHistory(isHistory) }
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
private fun BookmarksGlassFolderChip(
    label: String,
    selected: Boolean,
    reducedMotion: Boolean,
    glassStyle: LiquidGlassStyle,
    useGlassBubble: Boolean = false,
    backdrop: LayerBackdrop? = null,
    onClick: () -> Unit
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
        label = "bmFolderChipBg"
    )
    val chipText by animateColorAsState(
        targetValue = if (selected) {
            glassStyle.activePillContent
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MotionTokens.FAST_MS,
            easing = FastOutSlowInEasing
        ),
        label = "bmFolderChipText"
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
        modifier = Modifier
            .heightIn(min = 36.dp)
            .semantics { this.selected = selected }
            .pressScaleEffect(chipInteraction, pressedScale = 0.95f)
            .then(
                when {
                    canUseClearGlass && backdrop != null && clearTintBrush != null -> {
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
                    else -> {
                        Modifier.liquidGlassCard(
                            shape = CircleShape,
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
        Text(
            text = label,
            fontSize = 12.5.sp,
            color = chipText,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
