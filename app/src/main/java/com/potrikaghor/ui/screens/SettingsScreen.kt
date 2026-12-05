package com.potrikaghor.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.potrikaghor.BuildConfig
import com.potrikaghor.LegalLinks
import com.potrikaghor.data.AppStateRepository
import com.potrikaghor.data.BreakingNewsNotifier
import com.potrikaghor.data.NewsRepository
import com.potrikaghor.model.LocalAreaAlertMode
import com.potrikaghor.ui.components.AccentPaletteGrid
import com.potrikaghor.ui.components.CustomAccentColorDialog
import com.potrikaghor.ui.components.GlassTopPanel
import com.potrikaghor.ui.components.LocalAreaPickerDialog
import com.potrikaghor.ui.components.MotionTokens
import com.potrikaghor.ui.components.liquidGlassAmbientBackdrop
import com.potrikaghor.ui.components.liquidGlassCard
import com.potrikaghor.ui.components.pressScaleEffect
import com.potrikaghor.ui.components.rememberReducedMotion
import com.potrikaghor.ui.theme.AccentPalettes
import com.potrikaghor.ui.theme.CUSTOM_ACCENT_INDEX
import com.potrikaghor.ui.theme.GlassDefaults
import com.potrikaghor.ui.theme.LiquidGlassStyle
import com.potrikaghor.ui.theme.LocalLiquidGlass
import com.potrikaghor.ui.util.BengaliUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    appRepo: AppStateRepository,
    newsRepo: NewsRepository = NewsRepository(),
    backdrop: LayerBackdrop? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appState by appRepo.state.collectAsState()

    var showRestoreDialog by remember { mutableStateOf(false) }
    var restoreCodeInput by remember { mutableStateOf("") }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var showCustomAccentDialog by remember { mutableStateOf(false) }
    var showLocalAreaPickerDialog by remember { mutableStateOf(false) }
    var muteKeywordInput by remember { mutableStateOf("") }

    var hasNotifPermission by remember {
        mutableStateOf(BreakingNewsNotifier.hasNotificationPermission(context))
    }
    var isTestingNotification by remember { mutableStateOf(false) }
    var pendingTestAfterPermission by remember { mutableStateOf(false) }
    var isTestingLocalNotification by remember { mutableStateOf(false) }
    var pendingLocalTestAfterPermission by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            BreakingNewsNotifier.ensureChannel(context)
            Toast.makeText(context, "নোটিফিকেশন চালু হয়েছে!", Toast.LENGTH_SHORT).show()
            if (pendingTestAfterPermission) {
                pendingTestAfterPermission = false
                isTestingNotification = true
                scope.launch {
                    val (_, msg) = BreakingNewsNotifier.checkAndNotifyBreakingNews(
                        context = context,
                        appRepo = appRepo,
                        newsRepo = newsRepo,
                        forceManualTest = true
                    )
                    isTestingNotification = false
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            }
            if (pendingLocalTestAfterPermission) {
                pendingLocalTestAfterPermission = false
                isTestingLocalNotification = true
                scope.launch {
                    val (_, msg) = BreakingNewsNotifier.checkAndNotifyLocalAreaAlerts(
                        context = context,
                        appRepo = appRepo,
                        newsRepo = newsRepo,
                        forceManualTest = true
                    )
                    isTestingLocalNotification = false
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            }
        } else {
            pendingTestAfterPermission = false
            pendingLocalTestAfterPermission = false
            Toast.makeText(context, "নোটিফিকেশন পাঠানোর জন্য পারমিশন প্রয়োজন। অ্যাপের ভেতরে স্থানীয় খবর দেখা অব্যাহত থাকবে।", Toast.LENGTH_SHORT).show()
        }
    }

    val glassStyle = LocalLiquidGlass.current
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = if (headerHeightPx > 0) {
        with(density) { headerHeightPx.toDp() }
    } else {
        112.dp
    }
    val canUseBackdrop = GlassDefaults.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(modifier = Modifier.fillMaxSize()) {
        // Layer 1 (Full-bleed scrolling settings list): recorded as the shared LayerBackdrop source
        // so both the top GlassTopPanel (Layer 2) and bottom NavCapsule blur the scrolling cards.
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (canUseBackdrop && backdrop != null) {
                        Modifier.layerBackdrop(backdrop)
                    } else {
                        Modifier
                    }
                )
                .liquidGlassAmbientBackdrop(baseColor = MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(top = headerHeightDp + 4.dp, bottom = 90.dp)
        ) {
            // 1. চেহারার সেটিংস (Appearance)
            item {
                SectionHeader("চেহারা ও থিম")
            }

            item {
                SettingsGlassSectionCard(glassStyle = glassStyle) {
                    Text("থিম মোড", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsGlassSegmentedRow(
                        options = remember {
                            listOf(
                                "system" to "অটো",
                                "light" to "দিন",
                                "dark" to "রাত"
                            )
                        },
                        selectedKey = appState.themeMode,
                        reducedMotion = reducedMotion,
                        glassStyle = glassStyle,
                        onSelect = { appRepo.setThemeMode(it) }
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("থিম স্টাইল", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsGlassSegmentedRow(
                        options = remember {
                            listOf(
                                "amoled" to "AMOLED কালো",
                                "normal" to "সাধারণ কাগজ",
                                "sepia" to "সেপিয়া"
                            )
                        },
                        selectedKey = appState.themeStyle,
                        reducedMotion = reducedMotion,
                        glassStyle = glassStyle,
                        fontSize = 12.sp,
                        onSelect = { appRepo.setThemeStyle(it) }
                    )

                    val isDynamicColorActive =
                        appState.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { appRepo.setDynamicColor(!appState.dynamicColor) }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Text(
                                    text = "ডাইনামিক ওয়ালপেপার রঙ",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "বর্তমান থিম স্টাইল অক্ষুণ্ণ রেখে ওয়ালপেপারের রঙ ব্যবহার করুন",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = appState.dynamicColor,
                                onCheckedChange = { appRepo.setDynamicColor(it) },
                                modifier = Modifier.testTag("dynamic_color_switch")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    val activeAccentLabel = remember(
                        appState.accent,
                        appState.customAccentArgb,
                        isDynamicColorActive
                    ) {
                        when {
                            isDynamicColorActive -> "ডাইনামিক • ওয়ালপেপার"
                            appState.accent == CUSTOM_ACCENT_INDEX ->
                                String.format("কাস্টম • #%06X", appState.customAccentArgb and 0xFFFFFF)
                            else -> AccentPalettes.getOrElse(appState.accent) { AccentPalettes[0] }.nameBn
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "অ্যাকসেন্ট রঙ",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = activeAccentLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    AccentPaletteGrid(
                        selectedIndex = if (isDynamicColorActive) -1 else appState.accent,
                        customAccentColor = Color(appState.customAccentArgb),
                        glassStyle = glassStyle,
                        reducedMotion = reducedMotion,
                        onSelectPreset = { idx -> appRepo.setAccent(idx) },
                        onOpenCustomPicker = { showCustomAccentDialog = true }
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("রিডিং ডেনসিটি", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SettingsGlassChip(
                                label = "স্বাচ্ছন্দ্য",
                                selected = appState.readingDensity == "comfortable",
                                reducedMotion = reducedMotion,
                                glassStyle = glassStyle,
                                onClick = { appRepo.setReadingDensity("comfortable") }
                            )
                            SettingsGlassChip(
                                label = "কমপ্যাক্ট",
                                selected = appState.readingDensity == "compact",
                                reducedMotion = reducedMotion,
                                glassStyle = glassStyle,
                                onClick = { appRepo.setReadingDensity("compact") }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "অ্যাপ ফন্ট স্কেল: ${BengaliUtils.bnDigits((appState.textScale * 100).toInt())}%",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = appState.textScale,
                        onValueChange = { appRepo.setTextScale(it) },
                        valueRange = 0.85f..1.4f,
                        steps = 11
                    )
                }
            }

            // 2. আমার নিউজ ক্যাটাগরি ব্যবস্থাপনা (Personal Home Section Management)
            item {
                SectionHeader("আমার নিউজ: ক্যাটাগরি নিয়ন্ত্রণ")
            }

            item {
                SettingsGlassSectionCard(glassStyle = glassStyle, contentPadding = 14.dp) {
                    Text(
                        text = "হোম স্ক্রিনের ক্যাটাগরি অন/অফ করুন ও ক্রম সাজান",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    appState.homeCategories.forEachIndexed { index, cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = cat.enabled,
                                    onCheckedChange = { appRepo.toggleHomeCategory(cat.id, it) }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (cat.enabled) FontWeight.Bold else FontWeight.Normal
                                )
                            }

                            Row {
                                IconButton(
                                    onClick = { appRepo.reorderHomeCategories(index, (index - 1).coerceAtLeast(0)) },
                                    enabled = index > 0
                                ) {
                                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "উপরে নিন")
                                }
                                IconButton(
                                    onClick = {
                                        appRepo.reorderHomeCategories(
                                            index,
                                            (index + 1).coerceAtMost(appState.homeCategories.size - 1)
                                        )
                                    },
                                    enabled = index < appState.homeCategories.size - 1
                                ) {
                                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "নিচে নিন")
                                }
                            }
                        }
                    }
                }
            }

            // 3. নোটিফিকেশন নিয়ন্ত্রণ (Notification Control)
            item {
                SectionHeader("নোটিফিকেশন নিয়ন্ত্রণ")
            }

            item {
                SettingsGlassSectionCard(glassStyle = glassStyle) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ব্রেকিং নিউজ অ্যালার্ট (${BengaliUtils.bnDigits(appState.breakingAlertMinPapers)}+ পত্রিকায় প্রকাশিত)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "ট্যাপ করলে সরাসরি ক্লিন রিডার মোডে খবরটি খুলবে",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        val badgeInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .pressScaleEffect(badgeInteraction, pressedScale = 0.94f)
                                .liquidGlassCard(
                                    shape = CircleShape,
                                    style = glassStyle,
                                    containerColor = if (hasNotifPermission) {
                                        glassStyle.activePillContainer
                                    } else {
                                        MaterialTheme.colorScheme.error.copy(
                                            alpha = if (glassStyle.isDark) 0.24f else 0.14f
                                        )
                                    },
                                    borderWidth = 0.8.dp,
                                    specularStrength = 0.85f
                                )
                                .clickable(
                                    interactionSource = badgeInteraction,
                                    indication = LocalIndication.current
                                ) {
                                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                        ) {
                            Text(
                                text = if (hasNotifPermission) "সক্রিয়" else "অনুমতি দিন",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (hasNotifPermission) {
                                    glassStyle.activePillContent
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                        }
                    }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "অ্যালার্ট সীমা (ন্যূনতম পত্রিকা)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SettingsGlassSegmentedRow(
                            options = remember {
                                listOf(
                                    "2" to "২+ পত্রিকা (দ্রুত)",
                                    "3" to "৩+ পত্রিকা (ডিফল্ট)"
                                )
                            },
                            selectedKey = appState.breakingAlertMinPapers.toString(),
                            reducedMotion = reducedMotion,
                            glassStyle = glassStyle,
                            fontSize = 12.5.sp,
                            testTagPrefix = "breaking_threshold",
                            onSelect = { selected ->
                                appRepo.setBreakingAlertMinPapers(selected.toIntOrNull() ?: 3)
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        listOf(
                            Pair("breaking", "ব্রেকিং নিউজ (জরুরি ঘটনা)"),
                            Pair("bd", "বাংলাদেশ"),
                            Pair("intl", "আন্তর্জাতিক"),
                            Pair("tech", "প্রযুক্তি"),
                            Pair("sports", "খেলাধুলা"),
                            Pair("biz", "ব্যবসা ও অর্থনীতি")
                        ).forEach { (key, label) ->
                            val isChecked = appState.notificationTopics.contains(key)
                            val onToggleTopic = {
                                val willEnable = !isChecked
                                appRepo.toggleNotificationTopic(key)
                                if (willEnable && !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleTopic() }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = label, style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = isChecked,
                                    onCheckedChange = { onToggleTopic() }
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = glassStyle.rimBottomEnd.copy(alpha = 0.7f)
                        )

                        OutlinedButton(
                            onClick = {
                                if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    pendingTestAfterPermission = true
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    isTestingNotification = true
                                    scope.launch {
                                        val (_, msg) = BreakingNewsNotifier.checkAndNotifyBreakingNews(
                                            context = context,
                                            appRepo = appRepo,
                                            newsRepo = newsRepo,
                                            forceManualTest = true
                                        )
                                        isTestingNotification = false
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            enabled = !isTestingNotification,
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape
                        ) {
                            if (isTestingNotification) {
                                com.potrikaghor.ui.components.PotrikaGhorLoader(
                                    size = 20.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("ব্রেকিং নিউজ খোঁজা হচ্ছে...")
                            } else {
                                Icon(
                                    Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("ব্রেকিং নিউজ পরীক্ষা করুন (Test Notification)")
                            }
                        }
                }
            }

            // 3.2 আমার এলাকা: পরিমিত স্থানীয় অ্যালার্ট (Moderate Local Area Alerts)
            item {
                val pinnedAreas = remember(appState.primaryPinnedArea, appState.secondaryPinnedAreas) {
                    appState.allPinnedAreas()
                }
                val hasPinnedArea = pinnedAreas.isNotEmpty()
                val toggleLocalAlerts = { nextEnabled: Boolean ->
                    if (hasPinnedArea) {
                        appRepo.setLocalAreaAlertsEnabled(nextEnabled)
                        if (nextEnabled && !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                SettingsGlassSectionCard(glassStyle = glassStyle) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (hasPinnedArea) {
                                    Modifier.clickable { toggleLocalAlerts(!appState.localAreaAlertsEnabled) }
                                } else {
                                    Modifier
                                }
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .liquidGlassCard(
                                        shape = CircleShape,
                                        style = glassStyle,
                                        containerColor = if (appState.localAreaAlertsEnabled && hasPinnedArea) {
                                            glassStyle.activePillContainer
                                        } else {
                                            glassStyle.chipContainer
                                        },
                                        borderWidth = 0.85.dp
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = if (appState.localAreaAlertsEnabled && hasPinnedArea) {
                                        glassStyle.activePillContent
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "আমার এলাকা অ্যালার্ট",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (hasPinnedArea) {
                                        "পিন করা এলাকার নতুন খবরে পরিমিত অ্যালার্ট"
                                    } else {
                                        "চালু করতে আগে একটি এলাকা পিন করুন"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = appState.localAreaAlertsEnabled && hasPinnedArea,
                            enabled = hasPinnedArea,
                            onCheckedChange = { toggleLocalAlerts(it) },
                            modifier = Modifier.testTag("local_area_alerts_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (!hasPinnedArea) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassCard(
                                    shape = RoundedCornerShape(14.dp),
                                    style = glassStyle,
                                    containerColor = glassStyle.chipContainer,
                                    borderWidth = 0.85.dp
                                )
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "এখনও কোনো এলাকা পিন করা হয়নি। আপনার জেলা, বিভাগ বা উপজেলা পিন করলে কেবল সেই এলাকার পরিমিত সংবাদ অ্যালার্ট পাবেন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { showLocalAreaPickerDialog = true },
                                    shape = CircleShape,
                                    modifier = Modifier.testTag("local_alert_pin_area_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("এলাকা পিন করুন")
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "পিন করা এলাকা (${BengaliUtils.bnDigits(pinnedAreas.size)})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(
                                onClick = { showLocalAreaPickerDialog = true },
                                modifier = Modifier.testTag("local_alert_manage_areas_button")
                            ) {
                                Text("পরিবর্তন")
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(pinnedAreas, key = { it.id }) { area ->
                                SettingsGlassChip(
                                    label = if (area.id == appState.primaryPinnedArea?.id) {
                                        "${area.labelBn} (প্রধান)"
                                    } else {
                                        area.labelBn
                                    },
                                    selected = area.id == appState.primaryPinnedArea?.id,
                                    reducedMotion = reducedMotion,
                                    glassStyle = glassStyle,
                                    onClick = { showLocalAreaPickerDialog = true }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "অ্যালার্টের ধরন",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SettingsGlassSegmentedRow(
                            options = remember {
                                listOf(
                                    LocalAreaAlertMode.DIGEST.name to "সারসংক্ষেপ (পরিমিত)",
                                    LocalAreaAlertMode.IMPORTANT.name to "গুরুত্বপূর্ণ ম্যাচ"
                                )
                            },
                            selectedKey = appState.localAreaAlertMode.name,
                            reducedMotion = reducedMotion,
                            glassStyle = glassStyle,
                            fontSize = 12.sp,
                            testTagPrefix = "local_alert_mode",
                            onSelect = { key ->
                                val mode = runCatching { LocalAreaAlertMode.valueOf(key) }
                                    .getOrDefault(LocalAreaAlertMode.DIGEST)
                                appRepo.setLocalAreaAlertMode(mode)
                            }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (appState.localAreaAlertMode == LocalAreaAlertMode.DIGEST) {
                                "৪ ঘণ্টা বিরতিতে আপনার এলাকার নতুন খবরের একটি সংক্ষিপ্ত সারসংক্ষেপ পাঠাবে"
                            } else {
                                "২ ঘণ্টা বিরতিতে একাধিক পত্রিকা বা গুরুত্বপূর্ণ স্থানীয় খবর মিললে জানাবে"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "দৈনিক সর্বোচ্চ সীমা",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1, 2, 3).forEach { cap ->
                                    SettingsGlassChip(
                                        label = "${BengaliUtils.bnDigits(cap)}টি/দিন",
                                        selected = appState.localAreaAlertDailyCap == cap,
                                        reducedMotion = reducedMotion,
                                        glassStyle = glassStyle,
                                        onClick = { appRepo.setLocalAreaAlertDailyCap(cap) }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    appRepo.setLocalAreaAlertQuietHoursEnabled(!appState.localAreaAlertQuietHoursEnabled)
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "রাতের বিশ্রাম (Quiet Hours)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "রাত ১১টা থেকে ভোর ৬টা পর্যন্ত স্থানীয় অ্যালার্ট বন্ধ থাকবে",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = appState.localAreaAlertQuietHoursEnabled,
                                onCheckedChange = { appRepo.setLocalAreaAlertQuietHoursEnabled(it) },
                                modifier = Modifier.testTag("local_area_quiet_hours_switch")
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = glassStyle.rimBottomEnd.copy(alpha = 0.7f)
                        )

                        OutlinedButton(
                            onClick = {
                                if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    pendingLocalTestAfterPermission = true
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    isTestingLocalNotification = true
                                    scope.launch {
                                        val (_, msg) = BreakingNewsNotifier.checkAndNotifyLocalAreaAlerts(
                                            context = context,
                                            appRepo = appRepo,
                                            newsRepo = newsRepo,
                                            forceManualTest = true
                                        )
                                        isTestingLocalNotification = false
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            enabled = !isTestingLocalNotification,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("local_area_alert_test_button"),
                            shape = CircleShape
                        ) {
                            if (isTestingLocalNotification) {
                                com.potrikaghor.ui.components.PotrikaGhorLoader(size = 20.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("এলাকার খবর যাচাই হচ্ছে...")
                            } else {
                                Icon(
                                    Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("স্থানীয় অ্যালার্ট পরীক্ষা করুন")
                            }
                        }
                    }
                }
            }

            // 3.5 কি-ওয়ার্ড মিউট / ফিল্টার (Topic Mute Filter — ২.খ)
            item {
                SectionHeader("কি-ওয়ার্ড মিউট ফিল্টার")
            }

            item {
                SettingsGlassSectionCard(glassStyle = glassStyle) {
                    Text(
                        text = "যে শব্দের খবর ফিডে দেখতে চান না তা যুক্ত করুন",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = muteKeywordInput,
                            onValueChange = { muteKeywordInput = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("শব্দ লিখুন (যেমন: তারকা, গুজব)", fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(20.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = glassStyle.cardContainer,
                                unfocusedContainerColor = glassStyle.chipContainer,
                                unfocusedBorderColor = glassStyle.rimMid,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val kw = muteKeywordInput.trim()
                                if (kw.length >= 2) {
                                    appRepo.addMutedKeyword(kw)
                                    muteKeywordInput = ""
                                } else {
                                    Toast.makeText(context, "অন্তত ২ অক্ষরের শব্দ লিখুন", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = CircleShape
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("যোগ")
                        }
                    }

                    if (appState.mutedKeywords.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(appState.mutedKeywords, key = { it }) { kw ->
                                SettingsGlassChip(
                                    label = kw,
                                    selected = true,
                                    reducedMotion = reducedMotion,
                                    glassStyle = glassStyle,
                                    trailingIcon = Icons.Filled.Close,
                                    trailingIconDescription = "সরান",
                                    onClick = { appRepo.removeMutedKeyword(kw) }
                                )
                            }
                        }
                    }
                }
            }

            // 4. অফলাইন ও ডেটা সাশ্রয় মোড (Offline & Data Saver Mode — ৩.খ & ৪.খ)
            item {
                SectionHeader("অফলাইন ও ডেটা সাশ্রয়")
            }

            item {
                SettingsGlassSectionCard(glassStyle = glassStyle) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = !appState.dataSaverMode
                                    appRepo.setDataSaverMode(next)
                                    newsRepo.dataSaverMode = next
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ডেটা সেভার মোড (Data Saver)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "ফিডে বড় ছবি লোড বন্ধ রেখে মোবাইল ডেটা ও ব্যাটারি সাশ্রয় করে",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = appState.dataSaverMode,
                                onCheckedChange = {
                                    appRepo.setDataSaverMode(it)
                                    newsRepo.dataSaverMode = it
                                }
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = glassStyle.rimBottomEnd.copy(alpha = 0.7f)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { appRepo.setHideAds(!appState.hideAds) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ফিডে বিজ্ঞাপন লুকান",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "হোম ফিডের নেটিভ বিজ্ঞাপন স্লট বন্ধ রাখে",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = appState.hideAds,
                                onCheckedChange = { appRepo.setHideAds(it) }
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = glassStyle.rimBottomEnd.copy(alpha = 0.7f)
                        )

                        listOf(
                            Triple("wifi_only", "শুধু ওয়াই-ফাই থাকলে ডাউনলোড", "ডেটা সাশ্রয় করে স্বয়ংক্রিয়ভাবে অফলাইন ক্যাশ করে"),
                            Triple("auto", "যেকোনো নেটওয়ার্কে ডাউনলোড", "মোবাইল ডেটা বা ওয়াই-ফাই উভয়েই কাজ করবে"),
                            Triple("manual", "ম্যানুয়াল ডাউনলোড", "শুধু বুকমার্ক করার সময় নিজে সেভ করবেন")
                        ).forEach { (mode, title, sub) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { appRepo.setOfflineMode(mode) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = appState.offlineMode == mode,
                                    onClick = { appRepo.setOfflineMode(mode) }
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(text = title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(text = sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                }
            }

            // 5. ব্যাকআপ ও পুনরুদ্ধার (Backup & Restore)
            item {
                SectionHeader("ব্যাকআপ ও পুনরুদ্ধার")
            }

            item {
                SettingsGlassSectionCard(glassStyle = glassStyle) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val code = appRepo.exportBackupJson()
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("potrikaghor_backup", code))
                                    Toast.makeText(context, "ব্যাকআপ কোড কপি হয়েছে!", Toast.LENGTH_SHORT).show()
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text("ব্যাকআপ কোড কপি করুন", fontWeight = FontWeight.Bold)
                                Text("প্রিয়, বুকমার্ক ও সেটিংস একটি কোডে ক্লিপবোর্ডে কপি হবে", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = glassStyle.rimBottomEnd.copy(alpha = 0.7f)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val code = appRepo.exportBackupJson()
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, code)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "ব্যাকআপ পাঠান"))
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text("ব্যাকআপ শেয়ার করুন", fontWeight = FontWeight.Bold)
                                Text("হোয়াটসঅ্যাপ, নোট বা মেসেজে নিজেকে পাঠিয়ে রাখুন", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = glassStyle.rimBottomEnd.copy(alpha = 0.7f)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showRestoreDialog = true }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text("ব্যাকআপ থেকে ফেরান", fontWeight = FontWeight.Bold)
                                Text("আগের কপি করা ব্যাকআপ কোড পেস্ট করুন", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                }
            }

            // 6. ডেটা ও প্রাইভেসি (Privacy & Data Management)
            item {
                SectionHeader("ডেটা ও গোপনীয়তা")
            }

            item {
                SettingsGlassSectionCard(glassStyle = glassStyle) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    try {
                                        val webView = WebView(context)
                                        webView.clearCache(true)
                                        webView.destroy()
                                    } catch (_: Exception) {
                                    }
                                    Toast.makeText(context, "ওয়েব ক্যাশ খালি করা হয়েছে", Toast.LENGTH_SHORT).show()
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text("ওয়েব ক্যাশ মুছুন", fontWeight = FontWeight.Bold)
                                Text("সাময়িক ইন্টারনেট ফাইল সরিয়ে স্টোরেজ খালি করে", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = glassStyle.rimBottomEnd.copy(alpha = 0.7f)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showClearDataDialog = true }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text("সব ইতিহাস ও প্রিয় তালিকা মুছুন", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                Text("পড়ার ইতিহাস এবং সংরক্ষিত তালিকা রিসেট হবে", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                }
            }

            // 7. অ্যাপ সম্পর্কে (About & Play Store Share/Rate — ৪.গ)
            item {
                SectionHeader("সম্পর্কে")
            }

            item {
                SettingsGlassSectionCard(glassStyle = glassStyle) {
                        Text("পত্রিকাঘর — আপনার ব্যক্তিগত সংবাদপত্র", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                        Text("সংস্করণ ${BengaliUtils.bnDigits(BuildConfig.VERSION_NAME)} • সম্পূর্ণ প্রাইভেট ও লোকাল", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "কোনো অ্যাকাউন্ট বা ট্র্যাকিং নেই। সমস্ত ডেটা আপনার নিজের ডিভাইসে নিরাপদ থাকে।",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val playUrl = "https://play.google.com/store/apps/details?id=${context.packageName}"
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "পত্রিকাঘর (PotrikaGhor) — বাংলাদেশের সব প্রধান পত্রিকা, ই-পেপার ও ব্রেকিং নিউজ এক অ্যাপে:\n$playUrl"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "অ্যাপটি শেয়ার করুন"))
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("অ্যাপ শেয়ার", fontSize = 12.5.sp)
                            }

                            Button(
                                onClick = {
                                    val pkg = context.packageName
                                    try {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
                                        )
                                    } catch (_: Exception) {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.StarRate, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("রেটিং দিন", fontSize = 12.5.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = {
                                val privacyUrl = "https://atiq777.github.io/potrikaghor-privacy/"
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl)))
                                } catch (_: Exception) {
                                    Toast.makeText(context, "লিংকটি খোলা যাচ্ছে না", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.Policy, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("প্রাইভেসি পলিসি (Privacy Policy)", fontSize = 12.5.sp)
                        }
                }
            }

            // 8. আইনি ও গোপনীয়তা (Legal & Privacy)
            val showPrivacyLink = LegalLinks.isSet(LegalLinks.PRIVACY_URL)
            val showTakedownLink = LegalLinks.isSet(LegalLinks.TAKEDOWN_URL)
            val showSubmitLink = LegalLinks.isSet(LegalLinks.SUBMIT_PAPER_URL)

            if (showPrivacyLink || showTakedownLink || showSubmitLink) {
                item {
                    SectionHeader("আইনি ও গোপনীয়তা")
                }

                item {
                    SettingsGlassSectionCard(glassStyle = glassStyle) {
                        var renderedBefore = false

                        if (showPrivacyLink) {
                            renderedBefore = true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { LegalLinks.openBrowserUrl(context, LegalLinks.PRIVACY_URL) }
                                    .padding(vertical = 8.dp)
                                    .testTag("legal_privacy_row"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Policy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text("গোপনীয়তা নীতি", fontWeight = FontWeight.Bold)
                                    Text("তথ্য ব্যবহার ও গোপনীয়তার বিবরণ", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        if (showTakedownLink) {
                            if (renderedBefore) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    color = glassStyle.rimBottomEnd.copy(alpha = 0.7f)
                                )
                            }
                            renderedBefore = true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { LegalLinks.openBrowserUrl(context, LegalLinks.TAKEDOWN_URL) }
                                    .padding(vertical = 8.dp)
                                    .testTag("legal_takedown_row"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text("কপিরাইট ও অপসারণ", fontWeight = FontWeight.Bold)
                                    Text("স্বত্ব সংক্রান্ত তথ্য ও অপসারণের অনুরোধ", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        if (showSubmitLink) {
                            if (renderedBefore) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    color = glassStyle.rimBottomEnd.copy(alpha = 0.7f)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { LegalLinks.openMailtoUrl(context, LegalLinks.SUBMIT_PAPER_URL) }
                                    .padding(vertical = 8.dp)
                                    .testTag("legal_submit_paper_row"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text("পত্রিকা জমা দিন", fontWeight = FontWeight.Bold)
                                    Text("ইমেইলে নতুন পত্রিকার তথ্য পাঠান", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    Text(
                        text = "সেটিংস ও পছন্দসমূহ",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif
                    )
                }
            )
        }
    }

    // Restore Backup Dialog
    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("ব্যাকআপ থেকে ফেরান") },
            text = {
                Column {
                    Text("আগে কপি করা ব্যাকআপ কোড এখানে পেস্ট করুন:")
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = restoreCodeInput,
                        onValueChange = { restoreCodeInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        placeholder = { Text("ব্যাকআপ কোড পেস্ট করুন...") },
                        maxLines = 6
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val err = appRepo.importBackupJson(restoreCodeInput)
                        if (err == null) {
                            Toast.makeText(context, "ব্যাকআপ সফলভাবে ফিরিয়ে আনা হয়েছে!", Toast.LENGTH_SHORT).show()
                            showRestoreDialog = false
                            restoreCodeInput = ""
                        } else {
                            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                        }
                    }
                ) {
                    Text("ফেরান")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) {
                    Text("বাতিল")
                }
            }
        )
    }

    // Clear Data Confirmation Dialog
    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text("সব ডেটা মুছে ফেলবেন?") },
            text = { Text("আপনার প্রিয় পত্রিকা, বুকমার্ক ও পড়ার ইতিহাস মুছে যাবে। আপনি কি নিশ্চিত?") },
            confirmButton = {
                Button(
                    onClick = {
                        appRepo.clearUserData()
                        Toast.makeText(context, "ডেটা মোছা হয়েছে", Toast.LENGTH_SHORT).show()
                        showClearDataDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("মুছুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text("বাতিল")
                }
            }
        )
    }

    // Custom Accent Color Dialog
    if (showCustomAccentDialog) {
        CustomAccentColorDialog(
            initialColor = Color(appState.customAccentArgb),
            glassStyle = glassStyle,
            onDismiss = { showCustomAccentDialog = false },
            onApply = { argb ->
                appRepo.setCustomAccent(argb)
                showCustomAccentDialog = false
            }
        )
    }

    // Local Area Picker Dialog
    if (showLocalAreaPickerDialog) {
        val allPinnedAreas = appState.allPinnedAreas()
        val activePinnedArea = appState.activePinnedLocalArea()
        LocalAreaPickerDialog(
            pinnedAreas = allPinnedAreas,
            primaryAreaId = appState.primaryPinnedArea?.id,
            activeAreaId = activePinnedArea?.id,
            glassStyle = glassStyle,
            onSelectAndPinArea = { area ->
                appRepo.pinLocalArea(area = area, makePrimary = true, activateFilter = true)
                showLocalAreaPickerDialog = false
            },
            onTogglePinSecondary = { area ->
                if (appState.isAreaPinned(area.id)) {
                    appRepo.unpinLocalArea(area.id)
                } else {
                    appRepo.pinLocalArea(area = area, makePrimary = false, activateFilter = false)
                }
            },
            onUnpinArea = { areaId ->
                appRepo.unpinLocalArea(areaId)
            },
            onDismiss = { showLocalAreaPickerDialog = false }
        )
    }
}

@Composable
private fun SettingsGlassSectionCard(
    glassStyle: LiquidGlassStyle,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .liquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                style = glassStyle,
                containerColor = glassStyle.cardContainer,
                borderWidth = 0.85.dp
            )
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
private fun SettingsGlassSegmentedRow(
    options: List<Pair<String, String>>,
    selectedKey: String,
    reducedMotion: Boolean,
    glassStyle: LiquidGlassStyle,
    fontSize: TextUnit = 13.sp,
    testTagPrefix: String? = null,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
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
        options.forEach { (key, label) ->
            val isSelected = selectedKey == key
            val tabInteraction = remember(key) { MutableInteractionSource() }
            val tabBg by animateColorAsState(
                targetValue = if (isSelected) glassStyle.activePillContainer else Color.Transparent,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 0 else MotionTokens.NORMAL_MS,
                    easing = FastOutSlowInEasing
                ),
                label = "settingsSegBg"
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
                label = "settingsSegText"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .then(
                        if (testTagPrefix != null) Modifier.testTag("${testTagPrefix}_$key") else Modifier
                    )
                    .semantics { this.selected = isSelected }
                    .pressScaleEffect(tabInteraction, pressedScale = 0.97f)
                    .then(
                        if (isSelected) {
                            Modifier.liquidGlassCard(
                                shape = CircleShape,
                                style = glassStyle,
                                containerColor = tabBg,
                                borderWidth = 0.85.dp,
                                specularStrength = 1.0f
                            )
                        } else {
                            Modifier.clip(CircleShape)
                        }
                    )
                    .clickable(
                        interactionSource = tabInteraction,
                        indication = LocalIndication.current,
                        role = Role.Tab,
                        onClick = { onSelect(key) }
                    )
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = fontSize,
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
private fun SettingsGlassChip(
    label: String,
    selected: Boolean,
    reducedMotion: Boolean,
    glassStyle: LiquidGlassStyle,
    trailingIcon: ImageVector? = null,
    trailingIconDescription: String? = null,
    onClick: () -> Unit
) {
    val chipInteraction = remember { MutableInteractionSource() }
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
        label = "settingsGlassChipBg"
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
        label = "settingsGlassChipText"
    )

    Box(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .semantics { this.selected = selected }
            .pressScaleEffect(chipInteraction, pressedScale = 0.95f)
            .liquidGlassCard(
                shape = CircleShape,
                style = glassStyle,
                containerColor = chipBg,
                borderWidth = 0.85.dp,
                specularStrength = if (selected) 1.0f else 0.85f
            )
            .clickable(
                interactionSource = chipInteraction,
                indication = LocalIndication.current,
                role = Role.Checkbox,
                onClick = onClick
            )
            .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                color = chipText,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingIcon != null) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = trailingIconDescription,
                    tint = chipText,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Serif,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp)
    )
}
