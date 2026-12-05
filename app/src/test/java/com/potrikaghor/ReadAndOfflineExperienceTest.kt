package com.potrikaghor

import android.content.SharedPreferences
import com.potrikaghor.data.AppStateRepository
import com.potrikaghor.data.ArticleExtractor
import com.potrikaghor.data.CleanArticle
import com.potrikaghor.data.OfflineSaveDecision
import com.potrikaghor.data.ReaderSessionStateHolder
import com.potrikaghor.data.evaluateAutoOfflineSavePolicy
import com.potrikaghor.model.Bookmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap

@OptIn(ExperimentalCoroutinesApi::class)
class ReadAndOfflineExperienceTest {

    @Test
    fun offlineTextSanitization_rejectsPlaceholdersAndMachineJson_acceptsRealArticleText() {
        assertNull(ArticleExtractor.sanitizeOfflineArticleText(null))
        assertNull(ArticleExtractor.sanitizeOfflineArticleText(""))
        assertNull(ArticleExtractor.sanitizeOfflineArticleText("   \n  "))
        assertNull(ArticleExtractor.sanitizeOfflineArticleText(ArticleExtractor.PLACEHOLDER_LOADING))
        assertNull(ArticleExtractor.sanitizeOfflineArticleText(ArticleExtractor.PLACEHOLDER_WEBVIEW))
        assertNull(ArticleExtractor.sanitizeOfflineArticleText(ArticleExtractor.PLACEHOLDER_OFFLINE))
        assertNull(ArticleExtractor.sanitizeOfflineArticleText("খুব ছোট লেখা"))
        assertNull(
            ArticleExtractor.sanitizeOfflineArticleText(
                """{"props":{"pageProps":{"articleId":"123","slug":"dhaka-news"}},"query":{"lang":"bn"}}"""
            )
        )

        val validBengaliBody = """
            ${ArticleExtractor.PLACEHOLDER_LOADING}

            ঢাকায় আজ সকাল থেকেই বিভিন্ন গুরুত্বপূর্ণ এলাকায় যান চলাচল স্বাভাবিক রয়েছে এবং যাত্রীদের ভোগান্তি তুলনামূলক কম দেখা গেছে।

            নগর কর্তৃপক্ষ জানিয়েছে নতুন বাস রুট ও ট্রাফিক ব্যবস্থাপনার কারণে প্রধান সড়কগুলোতে গতি বেড়েছে।
        """.trimIndent()

        val sanitized = ArticleExtractor.sanitizeOfflineArticleText(validBengaliBody)
        assertNotNull(sanitized)
        assertFalse(sanitized!!.contains(ArticleExtractor.PLACEHOLDER_LOADING))
        assertTrue(sanitized.contains("ঢাকায় আজ সকাল থেকেই"))
        assertTrue(ArticleExtractor.hasValidOfflineContent(sanitized))
    }

    @Test
    fun hasSubstantiveContent_andBuildOfflineCleanArticle_filterPlaceholderContent() {
        val placeholderOnly = CleanArticle(
            title = "শীর্ষ সংবাদ",
            source = "প্রথম আলো",
            url = "https://example.com/news/1",
            paragraphs = listOf(ArticleExtractor.PLACEHOLDER_OFFLINE),
            plainText = ArticleExtractor.PLACEHOLDER_OFFLINE
        )
        assertFalse(ArticleExtractor.hasSubstantiveContent(placeholderOnly))
        assertNull(ArticleExtractor.extractSubstantiveOfflineText(placeholderOnly))

        val validOffline = ArticleExtractor.buildOfflineCleanArticle(
            savedText = "বাংলাদেশের অর্থনীতিতে রপ্তানি আয় গত প্রান্তিকে উল্লেখযোগ্যভাবে বৃদ্ধি পেয়েছে বলে কেন্দ্রীয় ব্যাংকের প্রতিবেদনে উল্লেখ করা হয়েছে।\n\nশিল্প খাতের উদ্যোক্তারা আশা করছেন আগামী মাসগুলোতেও এই ধারা অব্যাহত থাকবে।",
            title = "রপ্তানি আয়ে ইতিবাচক প্রবৃদ্ধি",
            source = "দ্য ডেইলি স্টার",
            url = "https://example.com/news/2"
        )
        assertNotNull(validOffline)
        assertTrue(ArticleExtractor.hasSubstantiveContent(validOffline))
        assertEquals(2, validOffline!!.paragraphs.size)
        assertEquals("রপ্তানি আয়ে ইতিবাচক প্রবৃদ্ধি", validOffline.title)
    }

    @Test
    fun evaluateAutoOfflineSavePolicy_respectsOfflineModeDataSaverAndConnectivity() {
        assertEquals(
            OfflineSaveDecision.SKIP_NO_NETWORK,
            evaluateAutoOfflineSavePolicy(
                offlineMode = "auto",
                dataSaverMode = false,
                isConnected = false,
                isWifiOrUnmetered = false
            )
        )
        assertEquals(
            OfflineSaveDecision.SKIP_MANUAL_AUTO_DOWNLOAD,
            evaluateAutoOfflineSavePolicy(
                offlineMode = "manual",
                dataSaverMode = false,
                isConnected = true,
                isWifiOrUnmetered = true
            )
        )
        assertEquals(
            OfflineSaveDecision.ALLOW,
            evaluateAutoOfflineSavePolicy(
                offlineMode = "wifi_only",
                dataSaverMode = true,
                isConnected = true,
                isWifiOrUnmetered = true
            )
        )
        assertEquals(
            OfflineSaveDecision.SKIP_WIFI_ONLY_ON_CELLULAR,
            evaluateAutoOfflineSavePolicy(
                offlineMode = "wifi_only",
                dataSaverMode = false,
                isConnected = true,
                isWifiOrUnmetered = false
            )
        )
        assertEquals(
            OfflineSaveDecision.ALLOW,
            evaluateAutoOfflineSavePolicy(
                offlineMode = "auto",
                dataSaverMode = false,
                isConnected = true,
                isWifiOrUnmetered = false
            )
        )
        assertEquals(
            OfflineSaveDecision.SKIP_DATA_SAVER,
            evaluateAutoOfflineSavePolicy(
                offlineMode = "auto",
                dataSaverMode = true,
                isConnected = true,
                isWifiOrUnmetered = false
            )
        )
    }

    @Test
    fun repository_sanitizesLegacyAndUpdatedOfflineBookmarks_andPersistsAcrossReload() {
        val prefs = InMemorySharedPreferences()
        val legacyBookmark = Bookmark(
            url = "https://example.com/legacy-story",
            title = "পুরনো খবর",
            paperUrl = "https://example.com",
            savedAt = 1000L,
            offlineContent = ArticleExtractor.PLACEHOLDER_WEBVIEW
        )
        prefs.edit().putString("bookmarks_json", Json.encodeToString(listOf(legacyBookmark))).apply()

        val repo = AppStateRepository(prefs, Dispatchers.Unconfined)
        assertNull(repo.state.value.bookmarks.first().offlineContent)

        val rejected = repo.saveBookmarkOfflineContent(
            url = "https://example.com/legacy-story",
            content = ArticleExtractor.PLACEHOLDER_OFFLINE
        )
        assertFalse(rejected)
        assertNull(repo.state.value.bookmarks.first().offlineContent)

        val realArticle = "রাজধানীসহ দেশের বিভিন্ন অঞ্চলে আবহাওয়া অফিসের পূর্বাভাস অনুযায়ী হালকা বৃষ্টির সম্ভাবনা রয়েছে এবং তাপমাত্রা সামান্য কমতে পারে।\n\nকৃষি সম্প্রসারণ অধিদপ্তর মাঠ পর্যায়ের কৃষকদের প্রয়োজনীয় প্রস্তুতি নেওয়ার পরামর্শ দিয়েছে।"
        val saved = repo.saveBookmarkOfflineContent(
            url = "https://example.com/resolved-url",
            content = realArticle,
            alternateUrl = "https://example.com/legacy-story"
        )
        assertTrue(saved)

        val reloadedRepo = AppStateRepository(prefs, Dispatchers.Unconfined)
        val reloadedContent = reloadedRepo.state.value.bookmarks.first().offlineContent
        assertNotNull(reloadedContent)
        assertTrue(reloadedContent!!.contains("আবহাওয়া অফিসের পূর্বাভাস"))
    }

    @Test
    fun repository_readTracking_supportsDirectUrlGoogleNewsFallbackAndClearHistory() {
        val prefs = InMemorySharedPreferences()
        val repo = AppStateRepository(prefs, Dispatchers.Unconfined)

        repo.markArticleRead(
            url = "https://news.google.com/rss/articles/CBMiTest123",
            title = "জাতীয় বাজেট নিয়ে নতুন ঘোষণা",
            sourceName = "সমকাল",
            paperUrl = "https://samakal.com"
        )
        repo.markArticleRead(
            url = "https://example.com/direct-article",
            title = "খেলাধুলার বিশেষ প্রতিবেদন",
            sourceName = "যুগান্তর",
            paperUrl = "https://jugantor.com"
        )

        assertTrue(repo.isArticleRead("https://news.google.com/rss/articles/OTHER", "জাতীয় বাজেট নিয়ে নতুন ঘোষণা"))
        assertTrue(repo.isArticleRead("https://example.com/direct-article", "অন্য শিরোনাম"))
        assertFalse(repo.isArticleRead("https://example.com/unread", "অপঠিত সংবাদ"))
        assertEquals(2, repo.state.value.readHistory.size)

        val reloaded = AppStateRepository(prefs, Dispatchers.Unconfined)
        assertTrue(reloaded.isArticleRead("https://example.com/direct-article", ""))
        assertTrue(reloaded.isArticleRead("https://news.google.com/rss/articles/ANY", "জাতীয় বাজেট নিয়ে নতুন ঘোষণা"))

        reloaded.clearReadHistory()
        assertFalse(reloaded.isArticleRead("https://example.com/direct-article", ""))
        assertTrue(reloaded.state.value.readHistory.isEmpty())
    }

    @Test
    fun readerSessionStateHolder_andBackupV2_preserveScrollAndOfflinePreferences() {
        val sessionHolder = ReaderSessionStateHolder()
        sessionHolder.saveScrollOffset(" https://example.com/story-1 ", 640)
        assertEquals(640, sessionHolder.getScrollOffset("https://example.com/story-1"))
        sessionHolder.clear()
        assertEquals(0, sessionHolder.getScrollOffset("https://example.com/story-1"))

        val prefs = InMemorySharedPreferences()
        val repo = AppStateRepository(prefs, Dispatchers.Unconfined)
        repo.setOfflineMode("auto")
        repo.setDataSaverMode(true)
        repo.setPreferCleanReader(false)
        repo.setArticleFontSize(22)
        repo.setArticleLineHeight(1.9f)

        val backupJson = repo.exportBackupJson()

        val freshRepo = AppStateRepository(InMemorySharedPreferences(), Dispatchers.Unconfined)
        assertNull(freshRepo.importBackupJson(backupJson))
        assertEquals("auto", freshRepo.state.value.offlineMode)
        assertTrue(freshRepo.state.value.dataSaverMode)
        assertFalse(freshRepo.state.value.preferCleanReader)
        assertEquals(22, freshRepo.state.value.articleFontSize)
        assertEquals(1.9f, freshRepo.state.value.articleLineHeight, 0.01f)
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
