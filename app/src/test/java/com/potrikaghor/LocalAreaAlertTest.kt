package com.potrikaghor

import android.content.SharedPreferences
import com.potrikaghor.data.AppStateRepository
import com.potrikaghor.data.BreakingNewsNotifier
import com.potrikaghor.model.LocalAreaAlertMode
import com.potrikaghor.model.NewsItem
import com.potrikaghor.model.pinnedAreaFromCustomName
import com.potrikaghor.model.pinnedAreaFromDistrict
import com.potrikaghor.model.pinnedAreaFromDivision
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap

class LocalAreaAlertTest {

    @Test
    fun appStateRepositoryPersistsAndRoundTripsLocalAreaAlertSettings() {
        val prefs = InMemorySharedPreferences()
        val repo = AppStateRepository(prefs, Dispatchers.Unconfined)

        // Safe opt-in default: local area alerts start disabled and cannot be enabled without a pinned area
        assertFalse(repo.state.value.localAreaAlertsEnabled)
        assertEquals(LocalAreaAlertMode.DIGEST, repo.state.value.localAreaAlertMode)
        assertTrue(repo.state.value.localAreaAlertQuietHoursEnabled)
        assertEquals(2, repo.state.value.localAreaAlertDailyCap)

        repo.setLocalAreaAlertsEnabled(true)
        assertFalse(repo.state.value.localAreaAlertsEnabled)

        val pirojpur = pinnedAreaFromDistrict("Pirojpur", "Barisal")
        repo.pinLocalArea(pirojpur, makePrimary = true, activateFilter = true)

        repo.setLocalAreaAlertsEnabled(true)
        repo.setLocalAreaAlertMode(LocalAreaAlertMode.IMPORTANT)
        repo.setLocalAreaAlertQuietHoursEnabled(false)
        repo.setLocalAreaAlertDailyCap(99) // clamped to max 4

        assertTrue(repo.state.value.localAreaAlertsEnabled)
        assertEquals(LocalAreaAlertMode.IMPORTANT, repo.state.value.localAreaAlertMode)
        assertFalse(repo.state.value.localAreaAlertQuietHoursEnabled)
        assertEquals(4, repo.state.value.localAreaAlertDailyCap)

        // Reload from SharedPreferences preserves everything
        val reloaded = AppStateRepository(prefs, Dispatchers.Unconfined)
        assertTrue(reloaded.state.value.localAreaAlertsEnabled)
        assertEquals(LocalAreaAlertMode.IMPORTANT, reloaded.state.value.localAreaAlertMode)
        assertFalse(reloaded.state.value.localAreaAlertQuietHoursEnabled)
        assertEquals(4, reloaded.state.value.localAreaAlertDailyCap)

        // Backup JSON v2 round-trip preserves local alert settings
        val backupJson = reloaded.exportBackupJson()
        val restored = AppStateRepository(InMemorySharedPreferences(), Dispatchers.Unconfined)
        assertNull(restored.importBackupJson(backupJson))
        assertTrue(restored.state.value.localAreaAlertsEnabled)
        assertEquals(LocalAreaAlertMode.IMPORTANT, restored.state.value.localAreaAlertMode)
        assertFalse(restored.state.value.localAreaAlertQuietHoursEnabled)
        assertEquals(4, restored.state.value.localAreaAlertDailyCap)

        // Unpinning the last area cleanly disables local area alerts
        restored.unpinLocalArea(pirojpur.id)
        assertFalse(restored.state.value.localAreaAlertsEnabled)
    }

    @Test
    fun localStoryDeduplicationTracksPerAreaStoriesWithoutClobberingBreakingStories() {
        val prefs = InMemorySharedPreferences()
        val repo = AppStateRepository(prefs, Dispatchers.Unconfined)
        val pirojpur = pinnedAreaFromDistrict("Pirojpur", "Barisal")
        val savar = pinnedAreaFromCustomName("সাভার", divisionId = "Dhaka")!!

        val key1 = BreakingNewsNotifier.localStoryDedupKey(pirojpur, "পিরোজপুরে নতুন সেতু উদ্বোধন")
        val key2 = BreakingNewsNotifier.localStoryDedupKey(savar, "সাভারে মেট্রো সংযোগ আলোচনা")

        assertFalse(repo.isLocalStoryNotified(key1))
        assertFalse(repo.isLocalStoryNotified(key2))

        repo.markLocalStoriesNotified(listOf(key1))
        assertTrue(repo.isLocalStoryNotified(key1))
        assertFalse(repo.isLocalStoryNotified(key2))
        assertFalse(repo.isStoryNotified(key1))

        val reloaded = AppStateRepository(prefs, Dispatchers.Unconfined)
        assertTrue(reloaded.isLocalStoryNotified(key1))
    }

    @Test
    fun selectLocalAreaAlertCandidatesStrictlyMatchesPinnedAreaAndNeverFallsBackToUnrelatedNews() {
        val now = 1_750_000_000_000L
        val pirojpur = pinnedAreaFromDistrict("Pirojpur", "Barisal")
        val unrelatedNational = listOf(
            NewsItem(
                title = "বাংলাদেশের জাতীয় অর্থনৈতিক বৈঠক ঢাকায় সম্পন্ন",
                snippet = "দিনভর নানা সংবাদ",
                source = "প্রথম আলো",
                sourceUrl = "https://www.prothomalo.com",
                link = "https://www.prothomalo.com/bangladesh/dhaka-economy",
                time = now - 30 * 60_000L,
                categoryId = "সংবাদ"
            ),
            NewsItem(
                title = "বরিশালে লঞ্চ টার্মিনালে যাত্রীদের ভিড়",
                snippet = "বিভাগীয় খবর",
                source = "যুগান্তর",
                sourceUrl = "https://www.jugantor.com",
                link = "https://www.jugantor.com/country-news/barisal-launch",
                time = now - 20 * 60_000L,
                categoryId = "বাংলাদেশ"
            )
        )

        val emptyCandidates = BreakingNewsNotifier.selectLocalAreaAlertCandidates(
            areaRawItems = listOf(pirojpur to unrelatedNational),
            mode = LocalAreaAlertMode.DIGEST,
            nowMs = now,
            alreadyNotified = { false },
            maxCount = BreakingNewsNotifier.MAX_LOCAL_NOTIFICATIONS_PER_CHECK
        )
        assertTrue(emptyCandidates.isEmpty())

        val importantEmptyCandidates = BreakingNewsNotifier.selectLocalAreaAlertCandidates(
            areaRawItems = listOf(pirojpur to unrelatedNational),
            mode = LocalAreaAlertMode.IMPORTANT,
            nowMs = now,
            alreadyNotified = { false },
            maxCount = BreakingNewsNotifier.MAX_LOCAL_NOTIFICATIONS_PER_CHECK
        )
        assertTrue(importantEmptyCandidates.isEmpty())
    }

    @Test
    fun selectLocalAreaAlertCandidatesEnforcesDigestVsImportantFreshnessMuteAndDedup() {
        val now = 1_750_000_000_000L
        val hourMs = 60L * 60L * 1000L
        val pirojpur = pinnedAreaFromDistrict("Pirojpur", "Barisal")
        val sylhet = pinnedAreaFromDivision("Sylhet")

        val freshLocalOne = NewsItem(
            title = "পিরোজপুরে নদীর তীর রক্ষা বাঁধ সংস্কার শুরু",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/bangladesh/district/pirojpur-1",
            time = now - 1 * hourMs
        )
        val freshLocalTwo = NewsItem(
            title = "পিরোজপুরের কৃষি মেলায় নতুন ধানের প্রদর্শনী",
            source = "সমকাল",
            sourceUrl = "https://samakal.com",
            link = "https://samakal.com/bangladesh/pirojpur-2",
            time = now - 2 * hourMs
        )
        val mutedLocal = NewsItem(
            title = "পিরোজপুরে গুজব ছড়ানোর অভিযোগে আটক",
            source = "ইত্তেফাক",
            sourceUrl = "https://www.ittefaq.com.bd",
            link = "https://www.ittefaq.com.bd/pirojpur-muted",
            time = now - 30 * 60_000L
        )
        val staleLocal = NewsItem(
            title = "পিরোজপুরে পুরনো সেতুর খবর",
            source = "জনকণ্ঠ",
            sourceUrl = "https://www.dailyjanakantha.com",
            link = "https://www.dailyjanakantha.com/pirojpur-old",
            time = now - 13 * hourMs
        )
        val sylhetLocal = NewsItem(
            title = "সিলেটে চা বাগানে উৎসব",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/bangladesh/sylhet-tea",
            time = now - 1 * hourMs
        )

        val notifiedKeys = mutableSetOf(
            BreakingNewsNotifier.localStoryDedupKey(pirojpur, freshLocalTwo.title)
        )

        // DIGEST mode aggregates remaining fresh unnotified items into at most 1 notification per check
        val digestCandidates = BreakingNewsNotifier.selectLocalAreaAlertCandidates(
            areaRawItems = listOf(
                pirojpur to listOf(freshLocalOne, freshLocalTwo, mutedLocal, staleLocal),
                sylhet to listOf(sylhetLocal)
            ),
            mode = LocalAreaAlertMode.DIGEST,
            nowMs = now,
            alreadyNotified = { it in notifiedKeys },
            maxCount = BreakingNewsNotifier.MAX_LOCAL_NOTIFICATIONS_PER_CHECK,
            isMuted = { title, _ -> title.contains("গুজব") }
        )
        assertEquals(1, digestCandidates.size)
        val digest = digestCandidates.first()
        assertTrue(digest.isDigestSummary)
        assertEquals(pirojpur.id, digest.area.id)
        assertEquals(1, digest.matchingItems.size)
        assertEquals(freshLocalOne.title, digest.leadItem.title)

        // When freshLocalTwo is not notified yet, digest bundles both unnotified fresh matches (2 items)
        notifiedKeys.clear()
        val multiDigest = BreakingNewsNotifier.selectLocalAreaAlertCandidates(
            areaRawItems = listOf(pirojpur to listOf(freshLocalOne, freshLocalTwo, staleLocal)),
            mode = LocalAreaAlertMode.DIGEST,
            nowMs = now,
            alreadyNotified = { it in notifiedKeys },
            maxCount = BreakingNewsNotifier.MAX_LOCAL_NOTIFICATIONS_PER_CHECK,
            isMuted = { title, _ -> title.contains("গুজব") }
        )
        assertEquals(1, multiDigest.size)
        assertEquals(2, multiDigest.first().matchingItems.size)

        // IMPORTANT mode picks single non-digest story and respects multi-paper priority
        val importantCandidates = BreakingNewsNotifier.selectLocalAreaAlertCandidates(
            areaRawItems = listOf(pirojpur to listOf(freshLocalOne, freshLocalTwo)),
            mode = LocalAreaAlertMode.IMPORTANT,
            nowMs = now,
            alreadyNotified = { false },
            maxCount = BreakingNewsNotifier.MAX_LOCAL_NOTIFICATIONS_PER_CHECK
        )
        assertEquals(1, importantCandidates.size)
        assertFalse(importantCandidates.first().isDigestSummary)
        assertEquals(freshLocalOne.title, importantCandidates.first().leadItem.title)
    }

    @Test
    fun localAlertModerationEnforcesDailyCapCooldownAndQuietHours() {
        val now = 1_750_000_000_000L
        val hourMs = 60L * 60L * 1000L

        // Quiet hours reuse 23:00 - 05:59 check
        assertTrue(BreakingNewsNotifier.isQuietHour(23))
        assertTrue(BreakingNewsNotifier.isQuietHour(2))
        assertFalse(BreakingNewsNotifier.isQuietHour(6))
        assertFalse(BreakingNewsNotifier.isQuietHour(18))

        // Daily cap calculation clamps 1..4 and stops at cap
        assertEquals(2, BreakingNewsNotifier.remainingLocalAlertsToday(sentToday = 0, dailyCap = 2))
        assertEquals(1, BreakingNewsNotifier.remainingLocalAlertsToday(sentToday = 1, dailyCap = 2))
        assertEquals(0, BreakingNewsNotifier.remainingLocalAlertsToday(sentToday = 2, dailyCap = 2))
        assertEquals(4, BreakingNewsNotifier.remainingLocalAlertsToday(sentToday = 0, dailyCap = 10))

        // Cooldown window: 4h for DIGEST, 2h for IMPORTANT
        val digestCooldown = BreakingNewsNotifier.cooldownMsForLocalMode(LocalAreaAlertMode.DIGEST)
        val importantCooldown = BreakingNewsNotifier.cooldownMsForLocalMode(LocalAreaAlertMode.IMPORTANT)
        assertEquals(4 * hourMs, digestCooldown)
        assertEquals(2 * hourMs, importantCooldown)

        assertFalse(BreakingNewsNotifier.isWithinLocalAlertCooldown(0L, now, digestCooldown))
        assertTrue(BreakingNewsNotifier.isWithinLocalAlertCooldown(now - 3 * hourMs, now, digestCooldown))
        assertFalse(BreakingNewsNotifier.isWithinLocalAlertCooldown(now - 4 * hourMs, now, digestCooldown))

        assertTrue(BreakingNewsNotifier.isWithinLocalAlertCooldown(now - 1 * hourMs, now, importantCooldown))
        assertFalse(BreakingNewsNotifier.isWithinLocalAlertCooldown(now - 2 * hourMs, now, importantCooldown))
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = ConcurrentHashMap<String, Any>()

        override fun getAll(): MutableMap<String, *> = HashMap(data)
        override fun getString(key: String?, defValue: String?): String? =
            if (key != null) (data[key] as? String) ?: defValue else defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            if (key != null) (data[key] as? MutableSet<String>) ?: defValues else defValues

        override fun getInt(key: String?, defValue: Int): Int =
            if (key != null) (data[key] as? Int) ?: defValue else defValue

        override fun getLong(key: String?, defValue: Long): Long =
            if (key != null) (data[key] as? Long) ?: defValue else defValue

        override fun getFloat(key: String?, defValue: Float): Float =
            if (key != null) (data[key] as? Float) ?: defValue else defValue

        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            if (key != null) (data[key] as? Boolean) ?: defValue else defValue

        override fun contains(key: String?): Boolean = key != null && data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = EditorImpl()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private inner class EditorImpl : SharedPreferences.Editor {
            private val staged = HashMap<String, Any?>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = value
            }

            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = values?.toMutableSet()
            }

            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = value
            }

            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = value
            }

            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = value
            }

            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = value
            }

            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = null
            }

            override fun clear(): SharedPreferences.Editor = apply {
                clearAll = true
            }

            override fun commit(): Boolean {
                apply()
                return true
            }

            override fun apply() {
                if (clearAll) data.clear()
                for ((k, v) in staged) {
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }
    }
}
