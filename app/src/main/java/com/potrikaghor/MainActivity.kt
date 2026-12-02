package com.potrikaghor

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import com.potrikaghor.data.AppStateRepository
import com.potrikaghor.data.BlocklistRepository
import com.potrikaghor.data.BreakingNewsNotifier
import com.potrikaghor.data.NewsRepository
import com.potrikaghor.model.Paper
import com.potrikaghor.ui.ads.AdMobConfig
import com.potrikaghor.ui.components.BrandedLoadingIndicator
import com.potrikaghor.ui.components.NavCapsule
import com.potrikaghor.ui.components.NavItemSpec
import com.potrikaghor.ui.components.liquidGlassAmbientBackdrop
import com.potrikaghor.ui.dialogs.AddPaperDialog
import com.potrikaghor.ui.dialogs.FixUrlDialog
import com.potrikaghor.ui.screens.BookmarksScreen
import com.potrikaghor.ui.screens.CoverageScreen
import com.potrikaghor.ui.screens.MyPapersScreen
import com.potrikaghor.ui.screens.PersonalHomeScreen
import com.potrikaghor.ui.screens.ReaderScreen
import com.potrikaghor.ui.screens.SearchScreen
import com.potrikaghor.ui.screens.SettingsScreen
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.potrikaghor.ui.theme.GlassDefaults
import com.potrikaghor.ui.theme.PotrikaghorTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private lateinit var appRepo: AppStateRepository
    private val newsRepo = NewsRepository()
    private val pendingNotificationScreen = MutableStateFlow<Screen.Reader?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReport.install(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                Color.TRANSPARENT,
                Color.TRANSPARENT
            )
        )
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        try {
            java.io.File(applicationContext.cacheDir, "WebView/Default/HTTP Cache/Code Cache/js").mkdirs()
            java.io.File(applicationContext.cacheDir, "WebView/Default/HTTP Cache/Code Cache/wasm").mkdirs()
        } catch (_: Exception) {}
        appRepo = AppStateRepository(applicationContext)
        BlocklistRepository.loadAtStart(applicationContext, newsRepo.client)
        AdMobConfig.initializeMobileAdsIfNeeded(applicationContext)
        BreakingNewsNotifier.ensureChannel(applicationContext)
        handleNotificationIntent(intent)

        setContent {
            val appState by appRepo.state.collectAsState()
            val notifTarget by pendingNotificationScreen.collectAsState()

            PotrikaghorTheme(
                themeMode = appState.themeMode,
                themeStyle = appState.themeStyle,
                accentIndex = appState.accent,
                customAccentColor = ComposeColor(appState.customAccentArgb),
                textScale = appState.textScale
            ) {
                PotrikaghorApp(
                    appRepo = appRepo,
                    newsRepo = newsRepo,
                    notificationTarget = notifTarget,
                    onConsumeNotificationTarget = { pendingNotificationScreen.value = null }
                )
                CrashReportDialogHost()
                FirstLaunchDisclaimerHost()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val url = intent?.getStringExtra(BreakingNewsNotifier.EXTRA_NOTIFICATION_URL)
        if (!url.isNullOrEmpty()) {
            intent.removeExtra(BreakingNewsNotifier.EXTRA_NOTIFICATION_URL)
            if (BlocklistRepository.isBlockedUrl(url)) return
            val source = intent.getStringExtra(BreakingNewsNotifier.EXTRA_NOTIFICATION_SOURCE) ?: "সংবাদ"
            val title = intent.getStringExtra(BreakingNewsNotifier.EXTRA_NOTIFICATION_TITLE) ?: ""
            val paper = appRepo.allPapers.firstOrNull { it.bn == source || it.en == source }
                ?: Paper(source, "", url, "online")
            if (BlocklistRepository.isBlockedUrl(paper.openUrl) || BlocklistRepository.isBlockedUrl(paper.url)) return
            pendingNotificationScreen.value = Screen.Reader(paper, url, title)
        }
    }
}

sealed class Screen {
    object Main : Screen()
    data class Reader(val paper: Paper, val url: String, val articleTitle: String = "") : Screen()
    object Search : Screen()
}

@Composable
fun PotrikaghorApp(
    appRepo: AppStateRepository,
    newsRepo: NewsRepository,
    notificationTarget: Screen.Reader? = null,
    onConsumeNotificationTarget: () -> Unit = {}
) {
    val context = LocalContext.current
    val appState by appRepo.state.collectAsState()
    val isAppReady by appRepo.isReady.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Main) }

    LaunchedEffect(appState.dataSaverMode) {
        newsRepo.dataSaverMode = appState.dataSaverMode
    }

    if (!isAppReady) {
        BrandedLoadingIndicator(
            message = "লোড হচ্ছে...",
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    // Dialog states
    var showAddPaperDialog by remember { mutableStateOf(false) }
    var paperToFixUrl by remember { mutableStateOf<Paper?>(null) }

    fun openReaderChecked(paper: Paper, url: String, title: String = "") {
        if (BlocklistRepository.isBlockedUrl(url) ||
            BlocklistRepository.isBlockedUrl(paper.openUrl) ||
            BlocklistRepository.isBlockedUrl(paper.url)
        ) {
            Toast.makeText(context, "এই উৎসটি বর্তমানে উপলব্ধ নয়", Toast.LENGTH_SHORT).show()
            return
        }
        currentScreen = Screen.Reader(paper, url, title)
    }

    // Open Reader when a breaking news notification is tapped
    LaunchedEffect(notificationTarget) {
        if (notificationTarget != null) {
            openReaderChecked(
                paper = notificationTarget.paper,
                url = notificationTarget.url,
                title = notificationTarget.articleTitle
            )
            onConsumeNotificationTarget()
        }
    }

    // Periodic background check for breaking news (3+ sources)
    LaunchedEffect(appState.notificationTopics) {
        if (appState.notificationTopics.isNotEmpty()) {
            // Wait until the initial Home Screen load completes (with bounded fallback)
            // so BreakingNewsNotifier does not launch duplicate fetches during startup.
            newsRepo.awaitInitialHomeLoadBeforeBackgroundWork()
            delay(1_500L)
            while (true) {
                BreakingNewsNotifier.checkAndNotifyBreakingNews(
                    context = context,
                    appRepo = appRepo,
                    newsRepo = newsRepo,
                    forceManualTest = false
                )
                delay(15 * 60 * 1000L)
            }
        }
    }

    BackHandler(enabled = currentScreen !is Screen.Main || selectedTab != 0) {
        if (currentScreen !is Screen.Main) {
            currentScreen = Screen.Main
        } else if (selectedTab != 0) {
            selectedTab = 0
        }
    }

    val navItems = listOf(
        NavItemSpec(Icons.Outlined.Bolt, Icons.Filled.Bolt, "আমার নিউজ"),
        NavItemSpec(Icons.Outlined.Hub, Icons.Filled.Hub, "কভারেজ"),
        NavItemSpec(Icons.Outlined.Newspaper, Icons.Filled.Newspaper, "আমার পত্রিকা"),
        NavItemSpec(Icons.Outlined.BookmarkBorder, Icons.Filled.Bookmark, "বুকমার্ক", badge = appState.bookmarks.size),
        NavItemSpec(Icons.Outlined.Settings, Icons.Filled.Settings, "সেটিংস")
    )

    val reducedMotion = com.potrikaghor.ui.components.rememberReducedMotion()

    androidx.compose.animation.AnimatedContent(
        targetState = currentScreen,
        transitionSpec = {
            if (reducedMotion) {
                androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
            } else {
                (androidx.compose.animation.fadeIn(
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = com.potrikaghor.ui.components.MotionTokens.NORMAL_MS,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                ) + androidx.compose.animation.slideInVertically(
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = com.potrikaghor.ui.components.MotionTokens.NORMAL_MS,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    ),
                    initialOffsetY = { fullHeight -> (fullHeight * 0.025f).toInt() }
                )) togetherWith androidx.compose.animation.fadeOut(
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = com.potrikaghor.ui.components.MotionTokens.FAST_MS,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                )
            }
        },
        label = "screenTransition"
    ) { screen ->
        when (screen) {
            is Screen.Reader -> {
                ReaderScreen(
                    paper = screen.paper,
                    initialUrl = screen.url,
                    initialTitle = screen.articleTitle,
                    appRepo = appRepo,
                    onBack = { currentScreen = Screen.Main }
                )
            }
            is Screen.Search -> {
                SearchScreen(
                    appRepo = appRepo,
                    newsRepo = newsRepo,
                    onBack = { currentScreen = Screen.Main },
                    onOpenReader = { paper, url, title ->
                        openReaderChecked(paper, url, title)
                    }
                )
            }
            is Screen.Main -> {
                val useBackdropSource = GlassDefaults.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                val navBackdrop = rememberLayerBackdrop()
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = ComposeColor.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        NavCapsule(
                            selectedIndex = selectedTab,
                            onSelectIndex = { selectedTab = it },
                            items = navItems,
                            backdrop = navBackdrop
                        )
                    }
                ) { paddingValues ->
                    val bottomBarHeight = paddingValues.calculateBottomPadding()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .liquidGlassAmbientBackdrop(baseColor = MaterialTheme.colorScheme.background)
                    ) {
                        androidx.compose.animation.AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                if (reducedMotion) {
                                    androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                                } else {
                                    (androidx.compose.animation.fadeIn(
                                        animationSpec = androidx.compose.animation.core.tween(
                                            durationMillis = com.potrikaghor.ui.components.MotionTokens.NORMAL_MS,
                                            easing = androidx.compose.animation.core.FastOutSlowInEasing
                                        )
                                    ) + androidx.compose.animation.slideInVertically(
                                        animationSpec = androidx.compose.animation.core.tween(
                                            durationMillis = com.potrikaghor.ui.components.MotionTokens.NORMAL_MS,
                                            easing = androidx.compose.animation.core.FastOutSlowInEasing
                                        ),
                                        initialOffsetY = { 16 }
                                    )) togetherWith androidx.compose.animation.fadeOut(
                                        animationSpec = androidx.compose.animation.core.tween(
                                            durationMillis = com.potrikaghor.ui.components.MotionTokens.FAST_MS,
                                            easing = androidx.compose.animation.core.FastOutSlowInEasing
                                        )
                                    )
                                }
                            },
                            label = "tabTransition"
                        ) { tab ->
                            if (tab == 0) {
                                PersonalHomeScreen(
                                    appRepo = appRepo,
                                    newsRepo = newsRepo,
                                    onOpenReader = { paper, url, title -> openReaderChecked(paper, url, title) },
                                    onOpenSearch = { currentScreen = Screen.Search },
                                    onOpenSettings = { selectedTab = 4 },
                                    onOpenCoverage = { selectedTab = 1 },
                                    bottomBarPadding = bottomBarHeight,
                                    backdrop = navBackdrop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (useBackdropSource) {
                                                Modifier.layerBackdrop(navBackdrop)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .liquidGlassAmbientBackdrop(baseColor = MaterialTheme.colorScheme.background)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(paddingValues)
                                            .consumeWindowInsets(paddingValues)
                                    ) {
                                        when (tab) {
                                            1 -> CoverageScreen(
                                                appRepo = appRepo,
                                                newsRepo = newsRepo,
                                                onOpenReader = { paper, url, title -> openReaderChecked(paper, url, title) }
                                            )
                                            2 -> MyPapersScreen(
                                                appRepo = appRepo,
                                                onOpenReader = { paper, url -> openReaderChecked(paper, url) },
                                                onAddPaper = { showAddPaperDialog = true },
                                                onFixUrl = { paperToFixUrl = it }
                                            )
                                            3 -> BookmarksScreen(
                                                appRepo = appRepo,
                                                onOpenReader = { paper, url, title -> openReaderChecked(paper, url, title) }
                                            )
                                            4 -> SettingsScreen(
                                                appRepo = appRepo,
                                                newsRepo = newsRepo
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

    if (showAddPaperDialog) {
        AddPaperDialog(
            onDismiss = { showAddPaperDialog = false },
            onSave = { appRepo.addCustomPaper(it) }
        )
    }

    if (paperToFixUrl != null) {
        FixUrlDialog(
            paper = paperToFixUrl!!,
            onDismiss = { paperToFixUrl = null },
            onSaveFix = { newUrl ->
                paperToFixUrl?.let { p ->
                    appRepo.setUrlFix(p.url, newUrl)
                }
            }
        )
    }
}
