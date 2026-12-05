package com.potrikaghor.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.potrikaghor.MainActivity
import com.potrikaghor.R
import com.potrikaghor.model.Coverage
import com.potrikaghor.model.LocalAreaAlertMode
import com.potrikaghor.model.NewsItem
import com.potrikaghor.model.PinnedLocalArea
import com.potrikaghor.ui.util.BengaliUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

import java.util.Calendar
import java.util.Locale

data class TopicCoverage(
    val topic: String,
    val coverage: Coverage
)

data class LocalAreaAlertCandidate(
    val area: PinnedLocalArea,
    val leadItem: NewsItem,
    val matchingItems: List<NewsItem>,
    val coverageCount: Int,
    val isDigestSummary: Boolean
)

object BreakingNewsNotifier {
    const val CHANNEL_ID = "breaking_news_channel"
    const val LOCAL_AREA_CHANNEL_ID = "local_area_alerts_channel"
    const val EXTRA_NOTIFICATION_URL = "extra_notification_url"
    const val EXTRA_NOTIFICATION_SOURCE = "extra_notification_source"
    const val EXTRA_NOTIFICATION_TITLE = "extra_notification_title"
    const val EXTRA_NOTIFICATION_IS_LOCAL_ALERT = "extra_notification_is_local_alert"
    const val EXTRA_NOTIFICATION_LOCAL_AREA_ID = "extra_notification_local_area_id"

    const val MAX_NOTIFICATIONS_PER_CHECK = 3
    const val DAILY_NOTIFICATION_CAP = 10
    const val MAX_STORY_AGE_MS: Long = 12L * 60L * 60L * 1000L
    const val MIN_BREAKING_COVERAGE_OPTION = 2
    const val DEFAULT_BREAKING_MIN_COVERAGE = 3

    const val MAX_LOCAL_NOTIFICATIONS_PER_CHECK = 1
    const val MIN_LOCAL_DAILY_CAP = 1
    const val MAX_LOCAL_DAILY_CAP = 4
    const val DEFAULT_LOCAL_DAILY_CAP = 2
    const val LOCAL_DIGEST_COOLDOWN_MS: Long = 4L * 60L * 60L * 1000L
    const val LOCAL_IMPORTANT_COOLDOWN_MS: Long = 2L * 60L * 60L * 1000L
    const val MAX_LOCAL_STORY_AGE_MS: Long = 12L * 60L * 60L * 1000L

    private const val PREFS_LIMITS_NAME = "potrika_notif_limits"
    private const val KEY_LIMIT_DAY = "day"
    private const val KEY_LIMIT_COUNT = "count"
    private const val KEY_LOCAL_LIMIT_DAY = "local_day"
    private const val KEY_LOCAL_LIMIT_COUNT = "local_count"
    private const val KEY_LOCAL_LAST_SENT_MS = "local_last_sent_ms"

    private const val MSG_QUIET_HOURS = "রাতের বিশ্রামের সময়, নোটিফিকেশন বন্ধ"
    private const val MSG_DAILY_CAP_REACHED = "আজকের সীমা পূর্ণ হয়েছে"
    private const val MSG_LOCAL_DAILY_CAP_REACHED = "আজকের স্থানীয় অ্যালার্টের সীমা পূর্ণ হয়েছে"
    private const val MSG_LOCAL_COOLDOWN = "সম্প্রতি স্থানীয় অ্যালার্ট পাঠানো হয়েছে, বিরতির পর আবার যাচাই হবে"
    private fun noNewStoriesMessage(minPapers: Int): String {
        return "এই মুহূর্তে ${BengaliUtils.bnDigits(minPapers)}+ পত্রিকায় প্রকাশিত নতুন কোনো ব্রেকিং নিউজ পাওয়া যায়নি।"
    }

    private val limitsLock = Any()

    private data class TopicFetchSpec(
        val topic: String,
        val query: String,
        val isIntl: Boolean
    )

    private val coveragePriorityComparator =
        compareByDescending<Coverage> { it.count }
            .thenByDescending { it.latest ?: it.effectiveSortTime ?: Long.MIN_VALUE }

    fun isQuietHour(hourOfDay: Int): Boolean {
        return hourOfDay >= 23 || hourOfDay < 6
    }

    fun minCoverageForTopic(
        topic: String,
        breakingThreshold: Int = DEFAULT_BREAKING_MIN_COVERAGE
    ): Int {
        val normalized = topic.trim()
        return if (normalized.isEmpty() || normalized.equals("breaking", ignoreCase = true)) {
            breakingThreshold.coerceIn(MIN_BREAKING_COVERAGE_OPTION, DEFAULT_BREAKING_MIN_COVERAGE)
        } else {
            2
        }
    }

    fun remainingNotificationsToday(
        sentToday: Int,
        dailyCap: Int = DAILY_NOTIFICATION_CAP
    ): Int {
        return (dailyCap - sentToday.coerceAtLeast(0)).coerceAtLeast(0)
    }

    fun isFreshCoverage(
        newestItemTimeMs: Long?,
        nowMs: Long = System.currentTimeMillis(),
        maxAgeMs: Long = MAX_STORY_AGE_MS
    ): Boolean {
        if (newestItemTimeMs == null) return true
        return (nowMs - newestItemTimeMs) <= maxAgeMs
    }

    fun notificationIdForStory(storyKey: String): Int {
        val hash = storyKey.hashCode()
        return if (hash == 0) 1 else hash
    }

    internal fun selectNotificationCandidates(
        topicCoverages: List<TopicCoverage>,
        nowMs: Long,
        alreadyNotified: (String) -> Boolean,
        maxCount: Int,
        breakingThreshold: Int = DEFAULT_BREAKING_MIN_COVERAGE
    ): List<Coverage> {
        if (maxCount <= 0) return emptyList()
        return topicCoverages
            .asSequence()
            .filter { tc ->
                tc.coverage.items.isNotEmpty() &&
                    tc.coverage.headline.isNotBlank() &&
                    tc.coverage.count >= minCoverageForTopic(tc.topic, breakingThreshold) &&
                    isFreshCoverage(tc.coverage.latest, nowMs)
            }
            .map { it.coverage }
            .sortedWith(coveragePriorityComparator)
            .distinctBy { it.headline }
            .filter { !alreadyNotified(it.headline) }
            .take(maxCount)
            .toList()
    }

    internal fun localStoryDedupKey(area: PinnedLocalArea, headline: String): String {
        val normTitle = normalizeBengaliLocalText(headline).lowercase(Locale.ROOT)
        return "local:${area.id}|$normTitle"
    }

    fun cooldownMsForLocalMode(mode: LocalAreaAlertMode): Long {
        return when (mode) {
            LocalAreaAlertMode.DIGEST -> LOCAL_DIGEST_COOLDOWN_MS
            LocalAreaAlertMode.IMPORTANT -> LOCAL_IMPORTANT_COOLDOWN_MS
        }
    }

    fun isWithinLocalAlertCooldown(
        lastSentMs: Long,
        nowMs: Long,
        cooldownMs: Long
    ): Boolean {
        if (lastSentMs <= 0L || cooldownMs <= 0L) return false
        val elapsed = nowMs - lastSentMs
        return elapsed in 0L until cooldownMs
    }

    fun remainingLocalAlertsToday(
        sentToday: Int,
        dailyCap: Int = DEFAULT_LOCAL_DAILY_CAP
    ): Int {
        val clampedCap = dailyCap.coerceIn(MIN_LOCAL_DAILY_CAP, MAX_LOCAL_DAILY_CAP)
        return (clampedCap - sentToday.coerceAtLeast(0)).coerceAtLeast(0)
    }

    internal fun selectLocalAreaAlertCandidates(
        areaRawItems: List<Pair<PinnedLocalArea, List<NewsItem>>>,
        mode: LocalAreaAlertMode,
        nowMs: Long,
        alreadyNotified: (String) -> Boolean,
        maxCount: Int = MAX_LOCAL_NOTIFICATIONS_PER_CHECK,
        isMuted: (String, String) -> Boolean = { _, _ -> false },
        clusterBuilder: (List<NewsItem>) -> List<Coverage> = { items -> items.map { Coverage(listOf(it)) } }
    ): List<LocalAreaAlertCandidate> {
        if (maxCount <= 0 || areaRawItems.isEmpty()) return emptyList()
        val candidates = ArrayList<LocalAreaAlertCandidate>()

        for ((area, rawItems) in areaRawItems) {
            if (rawItems.isEmpty()) continue
            // Strictly match items for this pinned local area; never fall back to unrelated news.
            val strictMatches = filterItemsForLocalArea(rawItems, area)
            if (strictMatches.isEmpty()) continue

            val freshUnnotified = strictMatches.filter { item ->
                item.title.isNotBlank() &&
                    item.link.isNotBlank() &&
                    !isMuted(item.title, item.snippet) &&
                    isFreshCoverage(item.effectiveSortTime, nowMs, MAX_LOCAL_STORY_AGE_MS) &&
                    !alreadyNotified(localStoryDedupKey(area, item.title))
            }
            if (freshUnnotified.isEmpty()) continue

            val coverages = clusterBuilder(freshUnnotified)
                .filter { it.items.isNotEmpty() && it.headline.isNotBlank() }
                .sortedWith(coveragePriorityComparator)
            if (coverages.isEmpty()) continue

            when (mode) {
                LocalAreaAlertMode.IMPORTANT -> {
                    val topCoverage = coverages.first()
                    val lead = topCoverage.items.first()
                    candidates.add(
                        LocalAreaAlertCandidate(
                            area = area,
                            leadItem = lead,
                            matchingItems = topCoverage.items,
                            coverageCount = topCoverage.count,
                            isDigestSummary = false
                        )
                    )
                }
                LocalAreaAlertMode.DIGEST -> {
                    val digestItems = coverages
                        .map { it.items.first() }
                        .distinctBy { normalizeBengaliLocalText(it.title).lowercase(Locale.ROOT) }
                        .take(5)
                    if (digestItems.isNotEmpty()) {
                        candidates.add(
                            LocalAreaAlertCandidate(
                                area = area,
                                leadItem = digestItems.first(),
                                matchingItems = digestItems,
                                coverageCount = digestItems.size,
                                isDigestSummary = true
                            )
                        )
                    }
                }
            }
        }

        return when (mode) {
            LocalAreaAlertMode.IMPORTANT -> candidates.sortedWith(
                compareByDescending<LocalAreaAlertCandidate> { it.coverageCount }
                    .thenByDescending { it.leadItem.effectiveSortTime ?: Long.MIN_VALUE }
            )
            LocalAreaAlertMode.DIGEST -> candidates.sortedWith(
                compareByDescending<LocalAreaAlertCandidate> { it.matchingItems.size }
                    .thenByDescending { it.leadItem.effectiveSortTime ?: Long.MIN_VALUE }
            )
        }.take(maxCount)
    }

    private fun currentLocalDayKey(calendar: Calendar = Calendar.getInstance()): String {
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d%02d%02d", year, month, day)
    }

    private fun getTodaySentCount(context: Context, todayKey: String): Int {
        synchronized(limitsLock) {
            val prefs = context.getSharedPreferences(PREFS_LIMITS_NAME, Context.MODE_PRIVATE)
            val storedDay = prefs.getString(KEY_LIMIT_DAY, null)
            if (storedDay != todayKey) {
                prefs.edit()
                    .putString(KEY_LIMIT_DAY, todayKey)
                    .putInt(KEY_LIMIT_COUNT, 0)
                    .apply()
                return 0
            }
            return prefs.getInt(KEY_LIMIT_COUNT, 0).coerceAtLeast(0)
        }
    }

    private fun incrementTodaySentCount(context: Context, todayKey: String, delta: Int) {
        if (delta <= 0) return
        synchronized(limitsLock) {
            val prefs = context.getSharedPreferences(PREFS_LIMITS_NAME, Context.MODE_PRIVATE)
            val storedDay = prefs.getString(KEY_LIMIT_DAY, null)
            val current = if (storedDay == todayKey) {
                prefs.getInt(KEY_LIMIT_COUNT, 0).coerceAtLeast(0)
            } else {
                0
            }
            prefs.edit()
                .putString(KEY_LIMIT_DAY, todayKey)
                .putInt(KEY_LIMIT_COUNT, current + delta)
                .apply()
        }
    }

    private fun getTodayLocalSentCount(context: Context, todayKey: String): Int {
        synchronized(limitsLock) {
            val prefs = context.getSharedPreferences(PREFS_LIMITS_NAME, Context.MODE_PRIVATE)
            val storedDay = prefs.getString(KEY_LOCAL_LIMIT_DAY, null)
            if (storedDay != todayKey) {
                prefs.edit()
                    .putString(KEY_LOCAL_LIMIT_DAY, todayKey)
                    .putInt(KEY_LOCAL_LIMIT_COUNT, 0)
                    .apply()
                return 0
            }
            return prefs.getInt(KEY_LOCAL_LIMIT_COUNT, 0).coerceAtLeast(0)
        }
    }

    private fun getLastLocalSentMs(context: Context): Long {
        synchronized(limitsLock) {
            val prefs = context.getSharedPreferences(PREFS_LIMITS_NAME, Context.MODE_PRIVATE)
            return prefs.getLong(KEY_LOCAL_LAST_SENT_MS, 0L).coerceAtLeast(0L)
        }
    }

    private fun recordLocalAlertSent(context: Context, todayKey: String, sentAtMs: Long, delta: Int) {
        if (delta <= 0) return
        synchronized(limitsLock) {
            val prefs = context.getSharedPreferences(PREFS_LIMITS_NAME, Context.MODE_PRIVATE)
            val storedDay = prefs.getString(KEY_LOCAL_LIMIT_DAY, null)
            val current = if (storedDay == todayKey) {
                prefs.getInt(KEY_LOCAL_LIMIT_COUNT, 0).coerceAtLeast(0)
            } else {
                0
            }
            prefs.edit()
                .putString(KEY_LOCAL_LIMIT_DAY, todayKey)
                .putInt(KEY_LOCAL_LIMIT_COUNT, current + delta)
                .putLong(KEY_LOCAL_LAST_SENT_MS, sentAtMs)
                .apply()
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val breakingChannel = NotificationChannel(
                CHANNEL_ID,
                "ব্রেকিং নিউজ ও জরুরি খবর",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "৩ বা তার বেশি পত্রিকায় প্রকাশিত গুরুত্বপূর্ণ ব্রেকিং নিউজের অ্যালার্ট"
                enableVibration(true)
            }
            val localChannel = NotificationChannel(
                LOCAL_AREA_CHANNEL_ID,
                "আমার এলাকা: স্থানীয় খবর",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "পিন করা জেলা, বিভাগ বা উপজেলার পরিমিত স্থানীয় সংবাদের অ্যালার্ট"
                enableVibration(true)
            }
            manager.createNotificationChannel(breakingChannel)
            manager.createNotificationChannel(localChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun sendBreakingNotification(
        context: Context,
        title: String,
        source: String,
        url: String,
        coverageCount: Int,
        notificationId: Int? = null
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_URL, url)
            putExtra(EXTRA_NOTIFICATION_SOURCE, source)
            putExtra(EXTRA_NOTIFICATION_TITLE, title)
        }

        val notifId = notificationId ?: url.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val countBadge = if (coverageCount >= 2) {
            "ব্রেকিং নিউজ • ${BengaliUtils.bnDigits(coverageCount)}টি পত্রিকায় প্রকাশিত"
        } else {
            "ব্রেকিং নিউজ • $source"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_small)
            .setContentTitle(countBadge)
            .setContentText(title)
            .setSubText(source)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(title)
                    .setBigContentTitle(countBadge)
                    .setSummaryText("$source সহ একাধিক শীর্ষ গণমাধ্যমে প্রকাশিত")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setColor(0xFFFF6E6E.toInt())
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun sendLocalAreaNotification(
        context: Context,
        candidate: LocalAreaAlertCandidate,
        notificationId: Int? = null
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val lead = candidate.leadItem
        val area = candidate.area
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_URL, lead.link)
            putExtra(EXTRA_NOTIFICATION_SOURCE, lead.source)
            putExtra(EXTRA_NOTIFICATION_TITLE, lead.title)
            putExtra(EXTRA_NOTIFICATION_IS_LOCAL_ALERT, true)
            putExtra(EXTRA_NOTIFICATION_LOCAL_AREA_ID, area.id)
        }

        val dedupSeed = localStoryDedupKey(area, lead.title)
        val notifId = notificationId ?: notificationIdForStory(dedupSeed)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentTitle = when {
            candidate.isDigestSummary && candidate.matchingItems.size > 1 ->
                "আমার এলাকা (${area.labelBn}) • ${BengaliUtils.bnDigits(candidate.matchingItems.size)}টি নতুন খবর"
            !candidate.isDigestSummary && candidate.coverageCount >= 2 ->
                "আমার এলাকা (${area.labelBn}) • ${BengaliUtils.bnDigits(candidate.coverageCount)}টি পত্রিকায়"
            else -> "আমার এলাকা • ${area.labelBn}"
        }

        val bigBody = if (candidate.isDigestSummary && candidate.matchingItems.size > 1) {
            val extra = candidate.matchingItems.drop(1).take(2).joinToString("\n• ") { it.title }
            "${lead.title}\n• $extra"
        } else {
            lead.title
        }

        val summaryLine = if (candidate.isDigestSummary && candidate.matchingItems.size > 1) {
            "${area.labelBn} অঞ্চলের পরিমিত সংবাদ সারসংক্ষেপ"
        } else {
            "${lead.source} • ${area.labelBn} এর স্থানীয় খবর"
        }

        val notification = NotificationCompat.Builder(context, LOCAL_AREA_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_small)
            .setContentTitle(contentTitle)
            .setContentText(lead.title)
            .setSubText(area.labelBn)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(bigBody)
                    .setBigContentTitle(contentTitle)
                    .setSummaryText(summaryLine)
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setColor(0xFF00897B.toInt())
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    suspend fun checkAndNotifyBreakingNews(
        context: Context,
        appRepo: AppStateRepository,
        newsRepo: NewsRepository,
        forceManualTest: Boolean = false
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!hasNotificationPermission(context)) {
            return@withContext false to "নোটিফিকেশন পারমিশন দেওয়া নেই। অনুগ্রহ করে পারমিশন অন করুন।"
        }

        val enabledTopics = appRepo.state.value.notificationTopics
        val breakingThreshold = appRepo.state.value.breakingAlertMinPapers
            .coerceIn(MIN_BREAKING_COVERAGE_OPTION, DEFAULT_BREAKING_MIN_COVERAGE)
        if (enabledTopics.isEmpty() && !forceManualTest) {
            return@withContext false to "কোনো নোটিফিকেশন ক্যাটাগরি নির্বাচন করা নেই।"
        }

        val nowCalendar = Calendar.getInstance()
        val todayKey = currentLocalDayKey(nowCalendar)
        val remainingToday = if (forceManualTest) {
            1
        } else {
            if (isQuietHour(nowCalendar.get(Calendar.HOUR_OF_DAY))) {
                return@withContext false to MSG_QUIET_HOURS
            }
            val sentToday = getTodaySentCount(context, todayKey)
            val remaining = remainingNotificationsToday(sentToday)
            if (remaining <= 0) {
                return@withContext false to MSG_DAILY_CAP_REACHED
            }
            remaining
        }

        val topicsToFetch = buildList {
            if (enabledTopics.contains("breaking") || forceManualTest) {
                add(TopicFetchSpec(topic = "breaking", query = "", isIntl = false))
            }
            if (enabledTopics.contains("bd")) {
                add(TopicFetchSpec(topic = "bd", query = "বাংলাদেশ", isIntl = false))
            }
            if (enabledTopics.contains("intl")) {
                add(TopicFetchSpec(topic = "intl", query = "WORLD", isIntl = true))
            }
            if (enabledTopics.contains("tech")) {
                add(TopicFetchSpec(topic = "tech", query = "প্রযুক্তি", isIntl = false))
            }
            if (enabledTopics.contains("sports")) {
                add(TopicFetchSpec(topic = "sports", query = "খেলাধুলা", isIntl = false))
            }
            if (enabledTopics.contains("biz")) {
                add(TopicFetchSpec(topic = "biz", query = "অর্থনীতি", isIntl = false))
            }
        }.distinctBy { it.topic }

        val topicCoverages: List<TopicCoverage> = try {
            coroutineScope {
                val primaryDomesticTopic = topicsToFetch.firstOrNull { !it.isIntl && it.topic == "breaking" }
                    ?: topicsToFetch.firstOrNull { !it.isIntl }
                val primaryIntlTopic = topicsToFetch.firstOrNull { it.isIntl }
                val primaryTopics = listOfNotNull(primaryDomesticTopic, primaryIntlTopic)
                val secondaryTopics = topicsToFetch.filterNot { it in primaryTopics }

                suspend fun fetchTopicCoverage(spec: TopicFetchSpec, force: Boolean): List<TopicCoverage> {
                    val items: List<NewsItem> = try {
                        if (spec.isIntl) {
                            newsRepo.fetchNews(intl = true, section = spec.query, forceRefresh = force)
                        } else {
                            newsRepo.fetchNews(query = spec.query, forceRefresh = force)
                        }
                    } catch (_: Exception) {
                        emptyList()
                    }
                    val coverages = if (items.isNotEmpty()) {
                        newsRepo.buildCoverage(items)
                    } else {
                        emptyList()
                    }
                    return coverages.map { TopicCoverage(topic = spec.topic, coverage = it) }
                }

                // Refresh primary breaking/top (domestic & intl) with forceRefresh = true first
                // so breaking alerts never wait on stale direct-feed cache, while secondary domestic
                // topics reuse that newly refreshed direct RSS batch without multiplying publisher hits.
                val primaryResults = primaryTopics.map { spec ->
                    async { fetchTopicCoverage(spec, force = true) }
                }.awaitAll().flatten()

                val secondaryResults = if (secondaryTopics.isNotEmpty()) {
                    secondaryTopics.map { spec ->
                        async { fetchTopicCoverage(spec, force = false) }
                    }.awaitAll().flatten()
                } else {
                    emptyList()
                }

                primaryResults + secondaryResults
            }
        } catch (_: Exception) {
            emptyList()
        }

        if (forceManualTest) {
            val allCoverages = topicCoverages
                .map { it.coverage }
                .filter { it.items.isNotEmpty() }
                .sortedWith(coveragePriorityComparator)
                .distinctBy { it.headline }
            val multiPaperStories = allCoverages.filter { it.count >= breakingThreshold }
            val candidateCoverage: Coverage? =
                multiPaperStories.firstOrNull { !appRepo.isStoryNotified(it.headline) }
                    ?: multiPaperStories.firstOrNull()
                    ?: allCoverages.firstOrNull()

            if (candidateCoverage != null) {
                val mainItem = candidateCoverage.items.first()
                val sent = sendBreakingNotification(
                    context = context,
                    title = mainItem.title,
                    source = mainItem.source,
                    url = mainItem.link,
                    coverageCount = candidateCoverage.count.coerceAtLeast(breakingThreshold),
                    notificationId = notificationIdForStory(candidateCoverage.headline)
                )
                if (sent) {
                    appRepo.markStoryNotified(candidateCoverage.headline)
                    return@withContext true to "ব্রেকিং নিউজ নোটিফিকেশন পাঠানো হয়েছে: \"${mainItem.title.take(45)}...\""
                }
            } else {
                // Fallback if offline during manual test
                val fallbackPaper = PapersData.builtInPapers.first()
                val sent = sendBreakingNotification(
                    context = context,
                    title = "দেশের শীর্ষ সংবাদপত্রগুলোতে প্রকাশিত আজকের বিশেষ ব্রেকিং শিরোনাম",
                    source = fallbackPaper.bn,
                    url = fallbackPaper.url,
                    coverageCount = 5
                )
                if (sent) {
                    return@withContext true to "টেস্ট ব্রেকিং নিউজ নোটিফিকেশন পাঠানো হয়েছে!"
                }
            }
            return@withContext false to noNewStoriesMessage(breakingThreshold)
        }

        val nowMs = System.currentTimeMillis()
        val maxToSend = minOf(MAX_NOTIFICATIONS_PER_CHECK, remainingToday)
        val candidates = selectNotificationCandidates(
            topicCoverages = topicCoverages,
            nowMs = nowMs,
            alreadyNotified = { storyKey -> appRepo.isStoryNotified(storyKey) },
            maxCount = maxToSend,
            breakingThreshold = breakingThreshold
        )

        var sentCount = 0
        var firstSentTitle: String? = null
        val sentKeysThisRun = HashSet<String>()

        for (coverage in candidates) {
            val storyKey = coverage.headline
            if (!sentKeysThisRun.add(storyKey)) continue
            val mainItem = coverage.items.firstOrNull() ?: continue
            val sent = sendBreakingNotification(
                context = context,
                title = mainItem.title,
                source = mainItem.source,
                url = mainItem.link,
                coverageCount = coverage.count,
                notificationId = notificationIdForStory(storyKey)
            )
            if (sent) {
                appRepo.markStoryNotified(storyKey)
                incrementTodaySentCount(context, todayKey, 1)
                sentCount++
                if (firstSentTitle == null) {
                    firstSentTitle = mainItem.title
                }
            }
        }

        if (sentCount > 0) {
            val preview = (firstSentTitle ?: "").take(45)
            val summary = if (sentCount == 1) {
                "ব্রেকিং নিউজ নোটিফিকেশন পাঠানো হয়েছে: \"$preview...\""
            } else {
                "${BengaliUtils.bnDigits(sentCount)}টি ব্রেকিং নিউজ নোটিফিকেশন পাঠানো হয়েছে: \"$preview...\""
            }
            return@withContext true to summary
        }

        false to noNewStoriesMessage(breakingThreshold)
    }

    suspend fun checkAndNotifyLocalAreaAlerts(
        context: Context,
        appRepo: AppStateRepository,
        newsRepo: NewsRepository,
        forceManualTest: Boolean = false
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val appState = appRepo.state.value
        val pinnedAreas = appState.allPinnedAreas()
        if (pinnedAreas.isEmpty()) {
            return@withContext false to "কোনো এলাকা পিন করা নেই। আগে 'আমার এলাকা' পিন করুন।"
        }
        if (!appState.localAreaAlertsEnabled && !forceManualTest) {
            return@withContext false to "আমার এলাকা অ্যালার্ট বন্ধ আছে।"
        }
        if (!hasNotificationPermission(context)) {
            return@withContext false to "নোটিফিকেশন পারমিশন দেওয়া নেই। অনুগ্রহ করে পারমিশন অন করুন।"
        }

        val mode = appState.localAreaAlertMode
        val nowCalendar = Calendar.getInstance()
        val nowMs = nowCalendar.timeInMillis
        val todayKey = currentLocalDayKey(nowCalendar)

        val remainingToday = if (forceManualTest) {
            1
        } else {
            if (appState.localAreaAlertQuietHoursEnabled && isQuietHour(nowCalendar.get(Calendar.HOUR_OF_DAY))) {
                return@withContext false to MSG_QUIET_HOURS
            }
            val dailyCap = appState.localAreaAlertDailyCap.coerceIn(MIN_LOCAL_DAILY_CAP, MAX_LOCAL_DAILY_CAP)
            val sentToday = getTodayLocalSentCount(context, todayKey)
            val remaining = remainingLocalAlertsToday(sentToday, dailyCap)
            if (remaining <= 0) {
                return@withContext false to MSG_LOCAL_DAILY_CAP_REACHED
            }
            val lastSentMs = getLastLocalSentMs(context)
            val cooldownMs = cooldownMsForLocalMode(mode)
            if (isWithinLocalAlertCooldown(lastSentMs, nowMs, cooldownMs)) {
                return@withContext false to MSG_LOCAL_COOLDOWN
            }
            remaining
        }

        val areaRawItems: List<Pair<PinnedLocalArea, List<NewsItem>>> = try {
            coroutineScope {
                pinnedAreas.mapIndexed { idx, area ->
                    async {
                        val items = try {
                            newsRepo.fetchNews(
                                query = area.newsQuery,
                                intl = false,
                                forceRefresh = (idx == 0),
                                pinnedLocalArea = area
                            )
                        } catch (_: Exception) {
                            emptyList()
                        }
                        area to items
                    }
                }.awaitAll()
            }
        } catch (_: Exception) {
            emptyList()
        }

        val maxToSend = minOf(MAX_LOCAL_NOTIFICATIONS_PER_CHECK, remainingToday)
        var candidates = selectLocalAreaAlertCandidates(
            areaRawItems = areaRawItems,
            mode = mode,
            nowMs = nowMs,
            alreadyNotified = { key -> appRepo.isLocalStoryNotified(key) },
            maxCount = maxToSend,
            isMuted = { title, snippet -> appRepo.isMuted(title, snippet) },
            clusterBuilder = { items -> newsRepo.buildCoverage(items) }
        )

        if (candidates.isEmpty() && forceManualTest) {
            // Manual test may re-surface an already-seen fresh local match for the pinned area,
            // but NEVER falls back to unrelated national or other-area news.
            candidates = selectLocalAreaAlertCandidates(
                areaRawItems = areaRawItems,
                mode = mode,
                nowMs = nowMs,
                alreadyNotified = { false },
                maxCount = 1,
                isMuted = { title, snippet -> appRepo.isMuted(title, snippet) },
                clusterBuilder = { items -> newsRepo.buildCoverage(items) }
            )
        }

        val selected = candidates.firstOrNull()
        if (selected == null) {
            val primaryLabel = pinnedAreas.first().labelBn
            return@withContext false to "$primaryLabel-এর জন্য এই মুহূর্তে নতুন কোনো স্থানীয় খবর পাওয়া যায়নি।"
        }

        val sent = sendLocalAreaNotification(
            context = context,
            candidate = selected,
            notificationId = notificationIdForStory(localStoryDedupKey(selected.area, selected.leadItem.title))
        )
        if (!sent) {
            return@withContext false to "স্থানীয় নোটিফিকেশন পাঠানো যায়নি।"
        }

        val dedupKeys = selected.matchingItems.map { item ->
            localStoryDedupKey(selected.area, item.title)
        }
        appRepo.markLocalStoriesNotified(dedupKeys)
        if (!forceManualTest) {
            recordLocalAlertSent(context, todayKey, nowMs, 1)
        }

        val preview = selected.leadItem.title.take(45)
        return@withContext true to "${selected.area.labelBn} অ্যালার্ট পাঠানো হয়েছে: \"$preview...\""
    }
}
