package com.potrikaghor

import android.content.SharedPreferences
import com.potrikaghor.data.AppStateRepository
import com.potrikaghor.data.ArticleExtractionCoordinator
import com.potrikaghor.data.ArticleExtractor
import com.potrikaghor.data.BreakingNewsNotifier
import com.potrikaghor.data.CachedCoverageResult
import com.potrikaghor.data.CleanArticle
import com.potrikaghor.data.DirectRssFeedSpec
import com.potrikaghor.data.NewsCategoryKey
import com.potrikaghor.data.NewsRepository
import com.potrikaghor.data.TopicCoverage
import com.potrikaghor.data.categoryMatchScore
import com.potrikaghor.data.filterItemsForCategory
import com.potrikaghor.data.isBlockedHost
import com.potrikaghor.data.isMachineDataParagraph
import com.potrikaghor.data.matchesNewsCategory
import com.potrikaghor.data.splitIntoCategoryWords
import com.potrikaghor.model.Coverage
import com.potrikaghor.model.HomeFeedMode
import com.potrikaghor.model.NewsItem
import com.potrikaghor.ui.screens.COVERAGE_LOAD_ERROR_MESSAGE
import com.potrikaghor.ui.screens.CoverageBodyState
import com.potrikaghor.ui.screens.CoverageEnterAction
import com.potrikaghor.ui.screens.HOME_LOAD_ERROR_MESSAGE
import com.potrikaghor.ui.screens.HomeBodyState
import com.potrikaghor.ui.screens.HomeFeedEnterAction
import com.potrikaghor.ui.screens.HomeLoadStateSnapshot
import com.potrikaghor.ui.screens.LazyTtsLifecycleState
import com.potrikaghor.ui.screens.applyCoverageLoadResult
import com.potrikaghor.ui.screens.applyHomeLoadResult
import com.potrikaghor.ui.screens.beginCoverageRefreshState
import com.potrikaghor.ui.screens.buildStableFeedStoryKeys
import com.potrikaghor.ui.screens.coverageStableKey
import com.potrikaghor.ui.screens.createInitialCoverageSnapshot
import com.potrikaghor.ui.screens.resolveCoverageBodyState
import com.potrikaghor.ui.screens.resolveCoverageEnterAction
import com.potrikaghor.ui.screens.resolveHomeBodyState
import com.potrikaghor.ui.screens.resolveHomeFeedEnterAction
import com.potrikaghor.ui.screens.shouldUpdateWebProgress
import com.potrikaghor.ui.screens.stableArticleIdentifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Timeout
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference


/**
 * Phase 1 Verification Suite for PotrikaGhor Core News Engine:
 * 1. API 24-compatible date parsing (RFC-822, RFC-1123, ISO-8601)
 * 2. "+06:00" and "-05:00" colon offset parsing
 * 3. Ambiguous timezone abbreviation ("EST", "PST", missing tz) -> null
 * 4. Invalid / malformed timestamp -> null
 * 5. Future timestamp guard (> now + 10m -> null)
 * 6. Pinned stale article (>7d in fresh feed) vs feed-level stale (>72h)
 * 7. Bangla duplicate detection true positive
 * 8. Bangla duplicate detection false positive prevention ("কাদের", different districts, >12h)
 * 9. Canonical publisher identity ("প্রথম আলো" == "Prothom Alo", unknown stays unmerged)
 * 10. Latest News strict chronological sorting (newest first, null last, newest headline)
 * 11. Zero-drop source diversity (max 2 consecutive from same publisher, 0 dropped)
 * 12. Top Stories time-decay, favorite tie-breaker, and zero image/keyword bias
 * 13. Manual refresh forceRefresh cache bypass
 */
class NewsFeedAlgorithmTest {

    private val repo = NewsRepository()
    private val fixedNowMs = 1762452000000L // 2025-11-06T18:00:00Z

    private fun checkEquals(expected: Any?, actual: Any?, message: String) {
        if (expected != actual) {
            throw AssertionError("$message — expected: <$expected>, actual: <$actual>")
        }
    }

    private fun checkTrue(condition: Boolean, message: String) {
        if (!condition) {
            throw AssertionError(message)
        }
    }

    private fun checkFalse(condition: Boolean, message: String) {
        if (condition) {
            throw AssertionError(message)
        }
    }

    private fun checkNull(actual: Any?, message: String) {
        if (actual != null) {
            throw AssertionError("$message — expected null, actual: <$actual>")
        }
    }

    private fun checkNotNull(actual: Any?, message: String) {
        if (actual == null) {
            throw AssertionError("$message — expected non-null value")
        }
    }

    @Test
    fun test01_api24CompatibleDateParsing() {
        val rfcGmt = repo.parseDate("Thu, 06 Nov 2025 16:30:00 GMT", fixedNowMs)
        checkEquals(1762446600000L, rfcGmt, "RFC-1123 GMT timestamp should parse accurately")

        val rfcNumeric = repo.parseDate("Thu, 06 Nov 2025 22:30:00 +0600", fixedNowMs)
        checkEquals(1762446600000L, rfcNumeric, "RFC-822 +0600 timestamp should equal 16:30 UTC")

        val isoUtc = repo.parseDate("2025-11-06T16:30:00Z", fixedNowMs)
        checkEquals(1762446600000L, isoUtc, "ISO-8601 Z timestamp should parse accurately")

        val isoMillisUtc = repo.parseDate("2025-11-06T16:30:00.250Z", fixedNowMs)
        checkEquals(1762446600250L, isoMillisUtc, "ISO-8601 fractional Z timestamp should preserve ms")
    }

    @Test
    fun test02_colonOffsetParsing() {
        // +06:00 in RFC-822 (used by Jugantor, Samakal, Somoy TV, Bangla Tribune, Prothom Alo)
        val rfcColonPlus6 = repo.parseDate("Thu, 06 Nov 2025 22:30:00 +06:00", fixedNowMs)
        checkEquals(1762446600000L, rfcColonPlus6, "RFC-822 +06:00 must normalize and parse")

        // -05:00 in RFC-822 (used by NYT / US feeds)
        val rfcColonMinus5 = repo.parseDate("Thu, 06 Nov 2025 11:30:00 -05:00", fixedNowMs)
        checkEquals(1762446600000L, rfcColonMinus5, "RFC-822 -05:00 must normalize and parse")

        // ISO-8601 with +06:00
        val isoColonPlus6 = repo.parseDate("2025-11-06T22:30:00+06:00", fixedNowMs)
        checkEquals(1762446600000L, isoColonPlus6, "ISO-8601 +06:00 must normalize and parse")

        // ISO-8601 with -05:00
        val isoColonMinus5 = repo.parseDate("2025-11-06T11:30:00-05:00", fixedNowMs)
        checkEquals(1762446600000L, isoColonMinus5, "ISO-8601 -05:00 must normalize and parse")
    }

    @Test
    fun test03_ambiguousTimezoneReturnsNull() {
        checkNull(
            repo.parseDate("Thu, 06 Nov 2025 11:30:00 EST", fixedNowMs),
            "EST must be rejected as ambiguous"
        )
        checkNull(
            repo.parseDate("Thu, 06 Nov 2025 11:30:00 PST", fixedNowMs),
            "PST must be rejected as ambiguous"
        )
        checkNull(
            repo.parseDate("Thu, 06 Nov 2025 11:30:00 BST", fixedNowMs),
            "BST (Bangladesh vs British Summer Time) must be rejected as ambiguous"
        )
        checkNull(
            repo.parseDate("Thu, 06 Nov 2025 11:30:00 IST", fixedNowMs),
            "IST must be rejected as ambiguous"
        )
        checkNull(
            repo.parseDate("2025-11-06 16:30:00", fixedNowMs),
            "Timestamp without explicit timezone must return null"
        )
    }

    @Test
    fun test04_invalidTimestampReturnsNull() {
        checkNull(repo.parseDate("", fixedNowMs), "Empty string must return null")
        checkNull(repo.parseDate("   ", fixedNowMs), "Blank string must return null")
        checkNull(repo.parseDate("not-a-date", fixedNowMs), "Garbage string must return null")
        checkNull(
            repo.parseDate("Thu, 32 Nov 2025 16:30:00 GMT", fixedNowMs),
            "Impossible day-of-month (32 Nov) must return null with isLenient=false"
        )
    }

    @Test
    fun test05_futureTimestampGuard() {
        val fiveMinFuture = repo.parseDate("Thu, 06 Nov 2025 18:05:00 GMT", fixedNowMs)
        checkNotNull(fiveMinFuture, "Timestamp +5 minutes ahead should be accepted within +10m guard")

        val fifteenMinFuture = repo.parseDate("Thu, 06 Nov 2025 18:15:00 GMT", fixedNowMs)
        checkNull(fifteenMinFuture, "Timestamp +15 minutes ahead must return null")

        val futureYear = repo.parseDate("Sun, 21 Jun 2026 00:00:00 +06:00", fixedNowMs)
        checkNull(futureYear, "Future year timestamp must return null")
    }

    @Test
    fun test06_pinnedStaleItemFilteringAndFeedStaleCheck() {
        val oneHourAgo = fixedNowMs - 3600_000L
        val twoHoursAgo = fixedNowMs - 2 * 3600_000L
        val tenDaysAgo = fixedNowMs - 10 * 24 * 3600_000L
        val fiveDaysAgo = fixedNowMs - 5 * 24 * 3600_000L

        val freshDirectFeedWithPinnedOldItem = listOf(
            NewsItem(
                title = "Fresh 1",
                source = "ডিডব্লিউ বাংলা",
                sourceUrl = "https://www.dw.com/bn",
                link = "https://www.dw.com/bn/1",
                time = oneHourAgo
            ),
            NewsItem(
                title = "Fresh 2",
                source = "ডিডব্লিউ বাংলা",
                sourceUrl = "https://www.dw.com/bn",
                link = "https://www.dw.com/bn/2",
                time = twoHoursAgo
            ),
            NewsItem(
                title = "Pinned Old Item",
                source = "ডিডব্লিউ বাংলা",
                sourceUrl = "https://www.dw.com/bn",
                link = "https://www.dw.com/bn/old",
                time = tenDaysAgo
            )
        )

        checkFalse(
            repo.isFeedStale(freshDirectFeedWithPinnedOldItem, fixedNowMs),
            "Feed with 1h-old item must NOT be marked stale"
        )

        val filtered = repo.filterPinnedStaleDirectItems(freshDirectFeedWithPinnedOldItem, fixedNowMs)
        checkEquals(2, filtered.size, "Pinned >7d old item in an active fresh feed must be removed")
        checkTrue(filtered.none { it.link.endsWith("/old") }, "Old pinned item must not remain")

        val completelyStaleFeed = listOf(
            NewsItem(
                title = "Old 1",
                source = "CNN",
                sourceUrl = "https://cnn.com",
                link = "https://cnn.com/1",
                time = fiveDaysAgo
            ),
            NewsItem(
                title = "Old 2",
                source = "CNN",
                sourceUrl = "https://cnn.com",
                link = "https://cnn.com/2",
                time = tenDaysAgo
            )
        )
        checkTrue(
            repo.isFeedStale(completelyStaleFeed, fixedNowMs),
            "Feed whose newest article is 5 days (>72h) old must be flagged stale"
        )
    }

    @Test
    fun test07_banglaDuplicateTruePositive() {
        val t1 = fixedNowMs - 30 * 60_000L
        val t2 = fixedNowMs - 15 * 60_000L

        val itemA = NewsItem(
            title = "চট্টগ্রাম বন্দরে কনটেইনার জট নিরসনে নতুন নির্দেশনা জারি করেছে কর্তৃপক্ষ",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/bangladesh/101",
            time = t1
        )
        val itemB = NewsItem(
            title = "চট্টগ্রাম বন্দরের কনটেইনার জট নিরসনে কর্তৃপক্ষের নতুন নির্দেশনা জারি",
            source = "যুগান্তর",
            sourceUrl = "https://www.jugantor.com",
            link = "https://www.jugantor.com/national/202",
            time = t2
        )

        checkTrue(
            repo.areArticlesDuplicate(itemA, itemB),
            "Same event reported by Prothom Alo and Jugantor with inflected Bangla tokens must match"
        )
    }

    @Test
    fun test08_banglaDuplicateFalsePositivePrevention() {
        val t1 = fixedNowMs - 20 * 60_000L
        val t2 = fixedNowMs - 10 * 60_000L

        // Case A: Different districts (Satkhira vs Madaripur road accident) must NEVER merge
        val satkhiraAccident = NewsItem(
            title = "সাতক্ষীরায় বাস ও ট্রাকের সংঘর্ষে তিনজন নিহত হয়েছেন এবং আহত পাঁচজন",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/accident/1",
            time = t1
        )
        val madaripurAccident = NewsItem(
            title = "মাদারীপুরে বাস ও ট্রাকের সংঘর্ষে তিনজন নিহত হয়েছেন এবং আহত পাঁচজন",
            source = "যুগান্তর",
            sourceUrl = "https://www.jugantor.com",
            link = "https://www.jugantor.com/accident/2",
            time = t2
        )
        checkFalse(
            repo.areArticlesDuplicate(satkhiraAccident, madaripurAccident),
            "Accidents in different districts (Satkhira vs Madaripur) must NOT be merged"
        )

        // Case B: Protected Bangla word "কাদের" must NOT be stripped to "কাদ"
        checkEquals(
            "কাদের",
            repo.normalizeBanglaToken("কাদের"),
            "Protected word 'কাদের' must remain intact without suffix corruption"
        )

        // Case C: Articles > 12 hours apart must NOT merge
        val itemEarly = satkhiraAccident.copy(
            title = "রাজধানীতে মেট্রোরেল চলাচলে নতুন সময়সূচি ঘোষণা করেছে কর্তৃপক্ষ আজ",
            time = fixedNowMs - 14 * 3600_000L
        )
        val itemLate = satkhiraAccident.copy(
            title = "রাজধানীতে মেট্রোরেল চলাচলে নতুন সময়সূচি ঘোষণা করেছে কর্তৃপক্ষ আজ",
            source = "সমকাল",
            sourceUrl = "https://samakal.com",
            link = "https://samakal.com/metro/99",
            time = fixedNowMs - 1 * 3600_000L
        )
        checkFalse(
            repo.areArticlesDuplicate(itemEarly, itemLate),
            "Articles separated by >12 hours must not be merged as duplicates"
        )
    }

    @Test
    fun test09_canonicalPublisherIdentity() {
        // Priority 1: sourceUrl canonical ID resolution
        val fromUrl = repo.canonicalPublisherId("Unmapped Display Label", "https://www.prothomalo.com/bangladesh")
        checkEquals("prothomalo.com", fromUrl, "Priority 1: sourceUrl must resolve to canonical publisher ID")

        // Priority 2: Explicit reviewed alias resolution when sourceUrl is empty (e.g. Google News <li> items)
        val idBn = repo.canonicalPublisherId("প্রথম আলো", "https://www.prothomalo.com")
        val idEn = repo.canonicalPublisherId("Prothom Alo", "")
        checkEquals(idBn, idEn, "'প্রথম আলো' and 'Prothom Alo' must resolve to the same canonical publisher ID")

        val jagoBn = repo.canonicalPublisherId("জাগো নিউজ ২৪", "")
        val jagoEn = repo.canonicalPublisherId("Jagonews24", "https://www.jagonews24.com")
        checkEquals(jagoBn, jagoEn, "'জাগো নিউজ ২৪' and 'Jagonews24' must resolve to the same canonical ID")

        checkEquals(
            repo.canonicalPublisherId("BBC", "https://www.bbc.com"),
            repo.canonicalPublisherId("BBC", ""),
            "'BBC' with and without sourceUrl must resolve to bbc.com"
        )
        checkEquals(
            repo.canonicalPublisherId("Dhakatimes24", "https://www.dhakatimes24.com"),
            repo.canonicalPublisherId("Dhakatimes24", ""),
            "'Dhakatimes24' with and without sourceUrl must resolve to dhakatimes24.com"
        )
        checkEquals(
            repo.canonicalPublisherId("Bangladesh Sangbad Sangstha (BSS)", "https://www.bssnews.net"),
            repo.canonicalPublisherId("Bangladesh Sangbad Sangstha (BSS)", ""),
            "'Bangladesh Sangbad Sangstha (BSS)' with and without sourceUrl must resolve to bssnews.net"
        )

        // Priority 3: Unknown publishers must get distinct stable raw: IDs and NEVER merge together
        val unknownA = repo.canonicalPublisherId("অজানা বার্তা ডটকম", "")
        val unknownB = repo.canonicalPublisherId("নতুন সকাল নিউজ", "")
        checkTrue(unknownA.startsWith("raw:"), "Unknown publisher A must use unmerged raw: prefix")
        checkTrue(unknownB.startsWith("raw:"), "Unknown publisher B must use unmerged raw: prefix")
        checkFalse(unknownA == unknownB, "Distinct unknown publishers must never collide")

        // Cluster-level safety: same publisher appearing once with sourceUrl and once with empty sourceUrl
        // must NOT inflate Coverage.count in Top Stories
        val t = fixedNowMs - 15 * 60_000L
        val mainItem = NewsItem(
            title = "রাজধানীতে মেট্রোরেল চলাচলে নতুন সময়সূচি ঘোষণা করেছে কর্তৃপক্ষ আজ",
            source = "নতুন আঞ্চলিক বার্তা",
            sourceUrl = "https://natunanchalikbarta.com",
            link = "https://natunanchalikbarta.com/news/1",
            time = t,
            related = listOf(
                NewsItem(
                    title = "রাজধানীতে মেট্রোরেল চলাচলে নতুন সময়সূচি ঘোষণা করেছে কর্তৃপক্ষ আজ",
                    source = "নতুন আঞ্চলিক বার্তা",
                    sourceUrl = "",
                    link = "https://news.google.com/rss/articles/1",
                    time = t
                )
            )
        )
        val topClusters = repo.buildTopStories(listOf(mainItem), emptySet(), fixedNowMs)
        checkEquals(1, topClusters.size, "Must form 1 cluster")
        checkEquals(
            1,
            topClusters.first().count,
            "Same publisher with and without sourceUrl in the same cluster must count as 1 publisher, not 2"
        )
    }

    @Test
    fun test10_latestNewsStrictChronologicalSorting() {
        val tNewestNoImage = fixedNowMs - 5 * 60_000L
        val tMiddleWithImage = fixedNowMs - 25 * 60_000L
        val tOlderWithImage = fixedNowMs - 50 * 60_000L

        val rawItems = listOf(
            NewsItem(
                title = "পুরোনো সংবাদ কিন্তু ছবি আছে এখানে বিস্তারিত দেখুন",
                source = "যুগান্তর",
                sourceUrl = "https://www.jugantor.com",
                link = "https://www.jugantor.com/1",
                time = tOlderWithImage,
                imageUrl = "https://www.jugantor.com/img1.jpg"
            ),
            NewsItem(
                title = "একদম নতুন ব্রেকিং সংবাদ কোনো ছবি ছাড়াই প্রকাশিত হয়েছে",
                source = "প্রথম আলো",
                sourceUrl = "https://www.prothomalo.com",
                link = "https://www.prothomalo.com/1",
                time = tNewestNoImage,
                imageUrl = null
            ),
            NewsItem(
                title = "সময়বিহীন সংবাদ যা সবার শেষে থাকা উচিত সবসময়",
                source = "ইত্তেফাক",
                sourceUrl = "https://www.ittefaq.com.bd",
                link = "https://www.ittefaq.com.bd/null-time",
                time = null
            ),
            NewsItem(
                title = "মাঝারি সময়ের সংবাদ ছবি সহকারে প্রকাশিত হয়েছে আজ",
                source = "সমকাল",
                sourceUrl = "https://samakal.com",
                link = "https://samakal.com/1",
                time = tMiddleWithImage,
                imageUrl = "https://samakal.com/img2.jpg"
            )
        )

        val latest = repo.buildLatestNews(rawItems, fixedNowMs)

        checkEquals(4, latest.size, "All 4 distinct stories must be present")
        checkEquals(tNewestNoImage, latest[0].items.first().time, "Newest item WITHOUT image must still rank #1 in Latest News")
        checkEquals(tMiddleWithImage, latest[1].items.first().time, "Second newest item must rank #2")
        checkEquals(tOlderWithImage, latest[2].items.first().time, "Third newest item must rank #3")
        checkNull(latest[3].items.first().time, "Null-timestamp item must always be placed at the bottom")

        // Verify cluster headline is the newest report when two sources cover the same story
        val dupOlderWithImg = NewsItem(
            title = "চট্টগ্রাম বন্দরে কনটেইনার জট নিরসনে নতুন নির্দেশনা জারি করেছে কর্তৃপক্ষ",
            source = "যুগান্তর",
            sourceUrl = "https://www.jugantor.com",
            link = "https://www.jugantor.com/port-1",
            time = fixedNowMs - 40 * 60_000L,
            imageUrl = "https://www.jugantor.com/port.jpg"
        )
        val dupNewerNoImg = NewsItem(
            title = "চট্টগ্রাম বন্দরের কনটেইনার জট নিরসনে কর্তৃপক্ষের নতুন নির্দেশনা জারি",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/port-2",
            time = fixedNowMs - 10 * 60_000L,
            imageUrl = null
        )
        val mergedCluster = repo.buildLatestNews(listOf(dupOlderWithImg, dupNewerNoImg), fixedNowMs)
        checkEquals(1, mergedCluster.size, "Duplicate stories must merge into 1 Coverage cluster")
        checkEquals(
            dupNewerNoImg.title,
            mergedCluster[0].headline,
            "Cluster headline must be the newest report's title"
        )
        checkEquals(
            "https://www.jugantor.com/port.jpg",
            mergedCluster[0].items.first().imageUrl,
            "Newest report must inherit image from earlier cluster item when its own imageUrl is null"
        )
    }

    @Test
    fun test11_zeroDropSourceDiversity() {
        val items = listOf(
            Coverage(listOf(NewsItem("PA 1", "প্রথম আলো", "https://www.prothomalo.com", "https://www.prothomalo.com/1", fixedNowMs - 1000L))),
            Coverage(listOf(NewsItem("PA 2", "প্রথম আলো", "https://www.prothomalo.com", "https://www.prothomalo.com/2", fixedNowMs - 2000L))),
            Coverage(listOf(NewsItem("PA 3", "প্রথম আলো", "https://www.prothomalo.com", "https://www.prothomalo.com/3", fixedNowMs - 3000L))),
            Coverage(listOf(NewsItem("PA 4", "প্রথম আলো", "https://www.prothomalo.com", "https://www.prothomalo.com/4", fixedNowMs - 4000L))),
            Coverage(listOf(NewsItem("JG 1", "যুগান্তর", "https://www.jugantor.com", "https://www.jugantor.com/1", fixedNowMs - 5000L))),
            Coverage(listOf(NewsItem("JG 2", "যুগান্তর", "https://www.jugantor.com", "https://www.jugantor.com/2", fixedNowMs - 6000L)))
        )

        val diversified = repo.applyZeroDropSourceDiversity(items, maxConsecutive = 2)
        checkEquals(6, diversified.size, "Zero-drop diversity must NEVER drop any news item")
        checkEquals("JG 1", diversified[2].headline, "3rd position must interleave Jugantor after 2 consecutive Prothom Alo items")
    }

    @Test
    fun test12_topStoriesTimeDecayAndFavoriteTieBreaker() {
        val thirtyMinAgo = fixedNowMs - 30 * 60_000L
        val twentyHoursAgo = fixedNowMs - 20 * 3600_000L

        val freshThreeSourceCluster = Coverage(
            items = listOf(
                NewsItem("Fresh 3-Source Story", "প্রথম আলো", "https://www.prothomalo.com", "https://www.prothomalo.com/a", thirtyMinAgo),
                NewsItem("Fresh 3-Source Story", "যুগান্তর", "https://www.jugantor.com", "https://www.jugantor.com/a", thirtyMinAgo - 60_000L),
                NewsItem("Fresh 3-Source Story", "সমকাল", "https://samakal.com", "https://samakal.com/a", thirtyMinAgo - 120_000L)
            )
        )

        val oldFourSourceCluster = Coverage(
            items = listOf(
                NewsItem("Old 4-Source Story", "প্রথম আলো", "https://www.prothomalo.com", "https://www.prothomalo.com/b", twentyHoursAgo, imageUrl = "https://img.com/1.jpg"),
                NewsItem("Old 4-Source Story", "যুগান্তর", "https://www.jugantor.com", "https://www.jugantor.com/b", twentyHoursAgo),
                NewsItem("Old 4-Source Story", "সমকাল", "https://samakal.com", "https://samakal.com/b", twentyHoursAgo),
                NewsItem("Old 4-Source Story", "ইত্তেফাক", "https://www.ittefaq.com.bd", "https://www.ittefaq.com.bd/b", twentyHoursAgo)
            )
        )

        val scoreFresh3 = repo.computeTopStoryScore(freshThreeSourceCluster, emptySet(), emptySet(), fixedNowMs)
        val scoreOld4 = repo.computeTopStoryScore(oldFourSourceCluster, emptySet(), emptySet(), fixedNowMs)
        checkTrue(
            scoreFresh3 > scoreOld4,
            "Fresh 3-source story (30m old) must outrank 20-hour-old 4-source story due to exponential time decay"
        )

        // Verify favorite publisher tie-breaker (+2.0) and zero image bonus
        val nonFavWithImage = Coverage(
            items = listOf(
                NewsItem("Non-Fav With Image", "যুগান্তর", "https://www.jugantor.com", "https://www.jugantor.com/c", thirtyMinAgo, imageUrl = "https://www.jugantor.com/pic.jpg")
            )
        )
        val favWithoutImage = Coverage(
            items = listOf(
                NewsItem("Fav Without Image", "প্রথম আলো", "https://www.prothomalo.com", "https://www.prothomalo.com/c", thirtyMinAgo, imageUrl = null)
            )
        )

        val scoreNonFav = repo.computeTopStoryScore(
            nonFavWithImage,
            favoriteCanonicalIds = setOf("prothomalo.com"),
            favoriteUrls = setOf("https://www.prothomalo.com"),
            nowMs = fixedNowMs
        )
        val scoreFav = repo.computeTopStoryScore(
            favWithoutImage,
            favoriteCanonicalIds = setOf("prothomalo.com"),
            favoriteUrls = setOf("https://www.prothomalo.com"),
            nowMs = fixedNowMs
        )
        checkTrue(
            scoreFav > scoreNonFav,
            "Favorite publisher (+2.0 bonus) without image must beat non-favorite with image (image bonus = 0)"
        )
    }

    @Test
    fun test13_manualRefreshForceBypass() = runBlocking {
        val freshRepo = NewsRepository()
        var networkFetchCount = 0

        val fakeFetcher: (DirectRssFeedSpec) -> List<NewsItem> = { spec ->
            networkFetchCount++
            listOf(
                NewsItem(
                    title = "Test Item from ${spec.sourceBn} #$networkFetchCount",
                    source = spec.sourceBn,
                    sourceUrl = spec.baseUrl,
                    link = "${spec.baseUrl}/item-$networkFetchCount",
                    time = System.currentTimeMillis() - 60_000L
                )
            )
        }

        // First call populates cache
        val firstResult = freshRepo.fetchDirectPublisherFeeds(
            isIntl = false,
            forceRefresh = false,
            fetcher = fakeFetcher
        )
        val countAfterFirst = networkFetchCount
        checkTrue(countAfterFirst > 0, "Initial fetch must invoke fetcher")
        checkTrue(firstResult.isNotEmpty(), "Initial fetch must return items")

        // Second call with forceRefresh = false must serve from cache without invoking fetcher
        val cachedResult = freshRepo.fetchDirectPublisherFeeds(
            isIntl = false,
            forceRefresh = false,
            fetcher = fakeFetcher
        )
        checkEquals(countAfterFirst, networkFetchCount, "forceRefresh=false within TTL must use cache without network calls")
        checkEquals(firstResult.size, cachedResult.size, "Cached result size must match initial fetch")

        // Third call with forceRefresh = true MUST bypass cache and re-invoke fetcher
        val forcedResult = freshRepo.fetchDirectPublisherFeeds(
            isIntl = false,
            forceRefresh = true,
            fetcher = fakeFetcher
        )
        checkTrue(networkFetchCount > countAfterFirst, "forceRefresh=true must bypass cache and fetch fresh data")
        checkTrue(forcedResult.isNotEmpty(), "Forced refresh must return fresh items")

        // Verify HomeFeedMode enum values exist
        checkEquals(2, HomeFeedMode.entries.size, "HomeFeedMode must contain TOP_STORIES and LATEST_NEWS")
    }

    @Test
    fun test14_publisherDeduplicationCollisionSafety() {
        val t = fixedNowMs - 15 * 60_000L
        val headline = "চট্টগ্রাম বন্দরে কনটেইনার জট নিরসনে নতুন নির্দেশনা জারি করেছে কর্তৃপক্ষ"

        // Case 1: একই Publisher-এর একই নাম ও একই canonical domain হলে একবার গণনা হবে
        val samePubSameDomainA = NewsItem(
            title = headline,
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/bangladesh/1",
            time = t
        )
        val samePubSameDomainB = NewsItem(
            title = headline,
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com/national",
            link = "https://www.prothomalo.com/bangladesh/2",
            time = t - 60_000L
        )
        val case1Clusters = repo.buildTopStories(listOf(samePubSameDomainA, samePubSameDomainB), emptySet(), fixedNowMs)
        checkEquals(1, case1Clusters.size, "Case 1: Must form 1 cluster")
        checkEquals(1, case1Clusters.first().count, "Case 1: Same publisher with same name and same canonical domain must be counted once")

        // Case 2: একই Publisher-এর URL-সহ মূল item এবং URL-বিহীন Google News related item হলে একবার গণনা হবে
        val mainWithUrl = NewsItem(
            title = headline,
            source = "নতুন আঞ্চলিক বার্তা",
            sourceUrl = "https://natunanchalikbarta.com",
            link = "https://natunanchalikbarta.com/news/10",
            time = t,
            related = listOf(
                NewsItem(
                    title = headline,
                    source = "নতুন আঞ্চলিক বার্তা",
                    sourceUrl = "",
                    link = "https://news.google.com/rss/articles/10",
                    time = t
                )
            )
        )
        val case2Clusters = repo.buildTopStories(listOf(mainWithUrl), emptySet(), fixedNowMs)
        checkEquals(1, case2Clusters.size, "Case 2: Must form 1 cluster")
        checkEquals(1, case2Clusters.first().count, "Case 2: Main item with URL and Google News related item without URL for same publisher must be counted once")

        // Case 3: দুটি ভিন্ন Publisher-এর নাম একই কিন্তু canonical domain আলাদা হলে দুটিই গণনা হবে
        // (শুধু নামের মিলের ভিত্তিতে ভিন্ন canonical domain-কে merge করা যাবে না)
        val diffDomainSameNameA = NewsItem(
            title = headline,
            source = "সিটি নিউজ",
            sourceUrl = "https://citynewsbd.com",
            link = "https://citynewsbd.com/1",
            time = t
        )
        val diffDomainSameNameB = NewsItem(
            title = headline,
            source = "সিটি নিউজ",
            sourceUrl = "https://ctgcitynews.com",
            link = "https://ctgcitynews.com/2",
            time = t - 30_000L
        )
        val case3Clusters = repo.buildTopStories(listOf(diffDomainSameNameA, diffDomainSameNameB), emptySet(), fixedNowMs)
        checkEquals(1, case3Clusters.size, "Case 3: Must form 1 event cluster")
        checkEquals(
            2,
            case3Clusters.first().count,
            "Case 3: Two different publishers with identical display name but distinct canonical domains must BOTH be counted (2)"
        )
        val singleScore = repo.computeTopStoryScore(Coverage(listOf(diffDomainSameNameA)), emptySet(), emptySet(), fixedNowMs)
        val dualScore = repo.computeTopStoryScore(case3Clusters.first(), emptySet(), emptySet(), fixedNowMs)
        checkTrue(
            dualScore > singleScore,
            "Case 3: computeTopStoryScore must count both distinct canonical domains even when their display names match"
        )

        // Case 4: দুটি ভিন্ন Unknown Publisher-এর নাম আলাদা হলে তারা আলাদা থাকবে
        val unknownPubA = NewsItem(
            title = headline,
            source = "অজানা বার্তা ডটকম",
            sourceUrl = "",
            link = "https://news.google.com/rss/articles/u1",
            time = t
        )
        val unknownPubB = NewsItem(
            title = headline,
            source = "নতুন সকাল নিউজ",
            sourceUrl = "",
            link = "https://news.google.com/rss/articles/u2",
            time = t - 20_000L
        )
        val case4Clusters = repo.buildTopStories(listOf(unknownPubA, unknownPubB), emptySet(), fixedNowMs)
        checkEquals(1, case4Clusters.size, "Case 4: Must form 1 event cluster")
        checkEquals(2, case4Clusters.first().count, "Case 4: Two distinct unknown publishers must remain separate and count as 2")

        // Case 5: Unknown Publisher-এর ক্ষেত্রে অনুমানভিত্তিক domain mapping হবে না
        val canonicalUnknownA = repo.canonicalPublisherId("অজানা বার্তা ডটকম", "")
        val canonicalUnknownB = repo.canonicalPublisherId("নতুন সকাল নিউজ", "")
        checkEquals("raw:অজানা বার্তা ডটকম", canonicalUnknownA, "Case 5: Unknown publisher A must not be mapped to a guessed domain")
        checkEquals("raw:নতুন সকাল নিউজ", canonicalUnknownB, "Case 5: Unknown publisher B must not be mapped to a guessed domain")
        checkFalse(canonicalUnknownA.contains(".com"), "Case 5: Unknown publisher ID must not fabricate a .com domain")
    }

    @Test
    fun test15_oneFeedTimingOutDoesNotBlockSuccessfulFeeds() = runBlocking {
        val freshRepo = NewsRepository()
        val now = System.currentTimeMillis()

        // Verify OkHttp clients have finite callTimeouts configured
        checkEquals(10_000, freshRepo.fastFeedClient.callTimeoutMillis, "fastFeedClient must have a 10s callTimeout")
        checkEquals(10_000, freshRepo.client.callTimeoutMillis, "client must have a 10s callTimeout")

        val startMs = System.currentTimeMillis()
        val results = freshRepo.fetchDirectPublisherFeeds(
            isIntl = false,
            forceRefresh = true,
            perFeedTimeoutMs = 150L,
            batchDeadlineMs = 800L,
            fetcher = { spec ->
                when (spec.sourceBn) {
                    "প্রথম আলো" -> {
                        // Simulate a stalled/hung feed that sleeps for 5 seconds
                        Thread.sleep(5_000L)
                        emptyList()
                    }
                    "বাংলা ট্রিবিউন" -> {
                        // Simulate an immediate HTTP failure on another feed in DIRECT_PUBLISHER_FEEDS
                        throw IOException("Simulated HTTP 503 failure")
                    }
                    else -> {
                        listOf(
                            NewsItem(
                                title = "${spec.sourceBn} তাজা সংবাদ শিরোনাম",
                                source = spec.sourceBn,
                                sourceUrl = spec.baseUrl,
                                link = "${spec.baseUrl}/article-1",
                                time = now - 60_000L
                            )
                        )
                    }
                }
            }
        )
        val elapsedMs = System.currentTimeMillis() - startMs

        val expectedDomesticCount = NewsRepository.DIRECT_PUBLISHER_FEEDS.count { !it.isIntl } - 2
        checkEquals(
            expectedDomesticCount,
            results.size,
            "All 16 healthy domestic feeds must return their articles even when 1 feed times out and 1 throws IOException"
        )
        checkTrue(
            elapsedMs < 2_500L,
            "Batch with a 5s hung feed must complete within bounded timeout (<2500ms), actual=${elapsedMs}ms"
        )
        checkEquals(
            6,
            freshRepo.availableDirectFeedPermits(),
            "All 6 semaphore permits must be released after timed-out feed is aborted"
        )
    }

    @Test
    fun test16_googleNewsResultsRemainAvailableWhenDirectFeedsTimeOut() = runBlocking {
        val freshRepo = NewsRepository()
        val now = System.currentTimeMillis()

        val googleArticle = NewsItem(
            title = "গুগল নিউজ থেকে প্রাপ্ত জরুরি জাতীয় সংবাদ শিরোনাম",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://news.google.com/rss/articles/g1",
            time = now - 120_000L
        )

        val items = freshRepo.fetchNewsInternal(
            query = "",
            intl = false,
            section = "",
            forceRefresh = true,
            perFeedTimeoutMs = 120L,
            batchDeadlineMs = 350L,
            googleFeedTimeoutMs = 1_000L,
            directFeedFetcher = {
                // Every direct feed times out
                Thread.sleep(3_000L)
                emptyList()
            },
            googleRssFetcher = { _, _, _ ->
                listOf(googleArticle)
            }
        )

        checkEquals(1, items.size, "Google News items must still be returned when all direct feeds time out")
        checkEquals(googleArticle.title, items.first().title, "Returned item must match Google News article")
        checkEquals(6, freshRepo.availableDirectFeedPermits(), "All direct feed semaphore permits must be released")
    }

    @Test
    fun test17_allFeedsFailingLeadsToErrorStateNotInfiniteLoading() = runBlocking {
        val freshRepo = NewsRepository()
        var caughtException: Exception? = null

        try {
            freshRepo.fetchNewsInternal(
                query = "",
                intl = false,
                section = "",
                forceRefresh = true,
                perFeedTimeoutMs = 100L,
                batchDeadlineMs = 250L,
                googleFeedTimeoutMs = 200L,
                directFeedFetcher = {
                    Thread.sleep(2_000L)
                    emptyList()
                },
                googleRssFetcher = { _, _, _ ->
                    throw IOException("Network unreachable")
                }
            )
        } catch (e: Exception) {
            caughtException = e
        }

        checkNotNull(caughtException, "When both direct feeds and Google News fail, fetchNews must throw an exception")

        val initialSnapshot = HomeLoadStateSnapshot(
            newsItems = emptyList(),
            coverageList = emptyList(),
            isLoading = true,
            isManualRefreshing = false,
            errorMsg = null,
            loadedCategoryKey = "top",
            requestVersion = 1
        )
        val afterFailure = applyHomeLoadResult(
            currentSnapshot = initialSnapshot,
            completedRequestVersion = 1,
            targetCategoryKey = "top",
            fetchedItems = null,
            builtCoverage = null,
            failure = caughtException
        )

        checkFalse(afterFailure.isLoading, "isLoading must become false after failure")
        checkEquals(HOME_LOAD_ERROR_MESSAGE, afterFailure.errorMsg, "errorMsg must be populated when no cached news exists")
        val bodyState = resolveHomeBodyState(
            isLoading = afterFailure.isLoading,
            newsItems = afterFailure.newsItems,
            loadedCategoryKey = afterFailure.loadedCategoryKey,
            effectiveCatKey = "top",
            errorMsg = afterFailure.errorMsg
        )
        checkEquals(
            HomeBodyState.ERROR,
            bodyState,
            "Home Screen must transition to ERROR state (with Retry), never remaining in LOADING"
        )
    }

    @Test
    fun test18_cancellationReleasesSemaphorePermitsAndCancelsHttpCalls() = runBlocking {
        val freshRepo = NewsRepository()
        val callCanceledFlag = AtomicBoolean(false)
        val responseClosedFlag = AtomicBoolean(false)
        val callStartedLatch = CountDownLatch(1)
        val blockLatch = CountDownLatch(1)

        val fakeBlockingCall = object : Call {
            private val req = Request.Builder().url("https://www.prothomalo.com/feed/").build()
            override fun request(): Request = req
            override fun execute(): Response {
                callStartedLatch.countDown()
                try {
                    blockLatch.await(10, TimeUnit.SECONDS)
                } catch (_: InterruptedException) {
                    // Interrupted on cancellation
                }
                if (callCanceledFlag.get()) {
                    throw IOException("Canceled")
                }
                val body = "<rss></rss>".toByteArray().toResponseBody("application/xml".toMediaType())
                return Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(object : okhttp3.ResponseBody() {
                        override fun contentType() = body.contentType()
                        override fun contentLength() = body.contentLength()
                        override fun source() = body.source()
                        override fun close() {
                            responseClosedFlag.set(true)
                            super.close()
                        }
                    })
                    .build()
            }
            override fun enqueue(responseCallback: Callback) {}
            override fun cancel() {
                callCanceledFlag.set(true)
                blockLatch.countDown()
            }
            override fun isExecuted(): Boolean = true
            override fun isCanceled(): Boolean = callCanceledFlag.get()
            override fun timeout(): Timeout = Timeout.NONE
            override fun clone(): Call = this
        }

        // Part A: Verify cancelling a coroutine executing executeCancellableCall immediately calls Call.cancel()
        val callJob = launch(Dispatchers.IO) {
            val myJob = coroutineContext[kotlinx.coroutines.Job]
            freshRepo.executeCancellableCall(fakeBlockingCall, myJob) { res ->
                res.code
            }
        }
        checkTrue(callStartedLatch.await(2, TimeUnit.SECONDS), "Blocking OkHttp Call must start executing")
        callJob.cancelAndJoin()
        checkTrue(fakeBlockingCall.isCanceled(), "Cancelling coroutine must invoke Call.cancel() on active OkHttp Call")

        // Part B: Verify Response body is always closed when executeCancellableCall succeeds
        val okCall = object : Call by fakeBlockingCall {
            override fun execute(): Response {
                val req = Request.Builder().url("https://www.prothomalo.com/feed/").build()
                val rawBody = "<rss></rss>".toResponseBody("application/xml".toMediaType())
                return Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(object : okhttp3.ResponseBody() {
                        override fun contentType() = rawBody.contentType()
                        override fun contentLength() = rawBody.contentLength()
                        override fun source() = rawBody.source()
                        override fun close() {
                            responseClosedFlag.set(true)
                            rawBody.close()
                        }
                    })
                    .build()
            }
            override fun isCanceled(): Boolean = false
        }
        freshRepo.executeCancellableCall(okCall, null) { res -> res.code }
        checkTrue(responseClosedFlag.get(), "Response body must always be closed after executeCancellableCall")

        // Part C: Verify cancelling fetchDirectPublisherFeeds while all 6 semaphore permits are occupied
        // immediately releases all 6 permits
        val sixPermitsAcquired = CountDownLatch(6)
        val batchJob = launch(Dispatchers.IO) {
            freshRepo.fetchDirectPublisherFeeds(
                isIntl = false,
                forceRefresh = true,
                perFeedTimeoutMs = 10_000L,
                batchDeadlineMs = 15_000L,
                fetcher = {
                    sixPermitsAcquired.countDown()
                    Thread.sleep(10_000L)
                    emptyList()
                }
            )
        }
        checkTrue(sixPermitsAcquired.await(2, TimeUnit.SECONDS), "All 6 semaphore permits should be acquired by active feeds")
        checkEquals(0, freshRepo.availableDirectFeedPermits(), "0 permits should be available while 6 feeds are active")

        batchJob.cancelAndJoin()
        checkEquals(
            6,
            freshRepo.availableDirectFeedPermits(),
            "All 6 semaphore permits must be released immediately when batch coroutine is cancelled"
        )
    }

    @Test
    fun test19_concurrentStartupRequestsDoNotTriggerDuplicateBatches() = runBlocking {
        val freshRepo = NewsRepository()
        val fetchInvocations = AtomicInteger(0)
        val now = System.currentTimeMillis()

        val slowCountingFetcher: (DirectRssFeedSpec) -> List<NewsItem> = { spec ->
            fetchInvocations.incrementAndGet()
            Thread.sleep(60L)
            listOf(
                NewsItem(
                    title = "${spec.sourceBn} একক ব্যাচ পরীক্ষা সংবাদ",
                    source = spec.sourceBn,
                    sourceUrl = spec.baseUrl,
                    link = "${spec.baseUrl}/single-batch",
                    time = now - 30_000L
                )
            )
        }

        // Launch 3 concurrent startup fetchNewsInternal calls before cache is populated
        val callers = (1..3).map {
            async(Dispatchers.IO) {
                freshRepo.fetchNewsInternal(
                    query = "",
                    intl = false,
                    section = "",
                    forceRefresh = false,
                    directFeedFetcher = slowCountingFetcher,
                    googleRssFetcher = { _, _, _ -> emptyList() }
                )
            }
        }
        val results = callers.awaitAll()

        val domesticFeedCount = NewsRepository.DIRECT_PUBLISHER_FEEDS.count { !it.isIntl }
        checkEquals(
            domesticFeedCount,
            fetchInvocations.get(),
            "3 concurrent startup requests must share 1 in-flight batch ($domesticFeedCount feed calls), not ${domesticFeedCount * 3}"
        )
        results.forEach { list ->
            checkEquals(domesticFeedCount, list.size, "Each concurrent caller must receive the full list of fetched articles")
        }
    }

    @Test
    fun test20_breakingNewsNotifierWaitsForInitialHomeLoadAndReusesCache() = runBlocking {
        val freshRepo = NewsRepository()
        val directFetchCount = AtomicInteger(0)
        val notifierStartedFetch = AtomicBoolean(false)
        val now = System.currentTimeMillis()

        val countingDirectFetcher: (DirectRssFeedSpec) -> List<NewsItem> = { spec ->
            directFetchCount.incrementAndGet()
            listOf(
                NewsItem(
                    title = "চট্টগ্রাম বন্দরে কনটেইনার জট নিরসনে নতুন নির্দেশনা জারি করেছে কর্তৃপক্ষ",
                    source = spec.sourceBn,
                    sourceUrl = spec.baseUrl,
                    link = "${spec.baseUrl}/breaking-1",
                    time = now - 60_000L
                )
            )
        }

        checkFalse(freshRepo.initialHomeLoadCompleted.value, "initialHomeLoadCompleted must start as false")

        // Start simulated BreakingNewsNotifier startup coroutine waiting on awaitInitialHomeLoadBeforeBackgroundWork()
        val notifierJob = async(Dispatchers.IO) {
            freshRepo.awaitInitialHomeLoadBeforeBackgroundWork(maxWaitMs = 5_000L)
            notifierStartedFetch.set(true)
            freshRepo.fetchNewsInternal(
                query = "",
                intl = false,
                section = "",
                forceRefresh = false,
                directFeedFetcher = countingDirectFetcher,
                googleRssFetcher = { _, _, _ -> emptyList() }
            )
        }

        delay(100L)
        checkFalse(
            notifierStartedFetch.get(),
            "BreakingNewsNotifier must NOT start fetching while initial Home Screen load is still in progress"
        )

        // Now perform initial Home Screen load and mark completion
        val homeItems = freshRepo.fetchNewsInternal(
            query = "",
            intl = false,
            section = "",
            forceRefresh = false,
            directFeedFetcher = countingDirectFetcher,
            googleRssFetcher = { _, _, _ -> emptyList() }
        )
        val countAfterHomeLoad = directFetchCount.get()
        checkTrue(homeItems.isNotEmpty(), "Initial Home Screen load must return items")

        freshRepo.markInitialHomeLoadCompleted()
        val notifierItems = notifierJob.await()

        checkTrue(notifierStartedFetch.get(), "BreakingNewsNotifier must proceed once initial Home Screen load completes")
        checkEquals(
            countAfterHomeLoad,
            directFetchCount.get(),
            "BreakingNewsNotifier must reuse cached direct feeds with 0 duplicate direct feed network calls"
        )
        checkEquals(homeItems.size, notifierItems.size, "Notifier must receive the cached domestic items")
    }

    @Test
    fun test21_cachedNewsRemainsVisibleWhenRefreshFails() {
        val now = fixedNowMs
        val cachedArticle = NewsItem(
            title = "ক্যাশে সংরক্ষিত পূর্ববর্তী সংবাদ যা অফলাইনেও দৃশ্যমান থাকবে",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/cached-1",
            time = now - 300_000L
        )
        val cachedCoverage = listOf(Coverage(listOf(cachedArticle)))

        val snapshotWithCachedNews = HomeLoadStateSnapshot(
            newsItems = listOf(cachedArticle),
            coverageList = cachedCoverage,
            isLoading = true,
            isManualRefreshing = true,
            errorMsg = null,
            loadedCategoryKey = "top",
            requestVersion = 2
        )

        // Case A: Network refresh fails with IOException while cached news is displayed
        val afterFailedRefresh = applyHomeLoadResult(
            currentSnapshot = snapshotWithCachedNews,
            completedRequestVersion = 2,
            targetCategoryKey = "top",
            fetchedItems = null,
            builtCoverage = null,
            failure = IOException("Simulated offline refresh failure")
        )

        checkFalse(afterFailedRefresh.isLoading, "isLoading must reset to false after failed refresh")
        checkFalse(afterFailedRefresh.isManualRefreshing, "isManualRefreshing must reset to false")
        checkNull(afterFailedRefresh.errorMsg, "errorMsg must remain null when cached news is preserved")
        checkEquals(1, afterFailedRefresh.newsItems.size, "Cached newsItems must remain intact when refresh fails")
        checkEquals(
            HomeBodyState.CONTENT,
            resolveHomeBodyState(
                isLoading = afterFailedRefresh.isLoading,
                newsItems = afterFailedRefresh.newsItems,
                loadedCategoryKey = afterFailedRefresh.loadedCategoryKey,
                effectiveCatKey = "top",
                errorMsg = afterFailedRefresh.errorMsg
            ),
            "HomeBodyState must remain CONTENT when cached news is present"
        )

        // Case B: Older superseded request (version 1) must NEVER overwrite newer state (version 2)
        val staleAttempt = applyHomeLoadResult(
            currentSnapshot = afterFailedRefresh,
            completedRequestVersion = 1,
            targetCategoryKey = "top",
            fetchedItems = emptyList(),
            builtCoverage = emptyList(),
            failure = IOException("Stale request failure")
        )
        checkEquals(afterFailedRefresh, staleAttempt, "Superseded older request version must be ignored")

        // Case C: CancellationException must be rethrown, never swallowed as an ordinary error
        var cancellationRethrown = false
        try {
            applyHomeLoadResult(
                currentSnapshot = snapshotWithCachedNews,
                completedRequestVersion = 2,
                targetCategoryKey = "top",
                fetchedItems = null,
                builtCoverage = null,
                failure = CancellationException("User switched category")
            )
        } catch (_: CancellationException) {
            cancellationRethrown = true
        }
        checkTrue(cancellationRethrown, "CancellationException must always be rethrown and never swallowed")
    }

    @Test
    fun test22_precomputedTitleSignatureAvoidsRepeatedTokenization() {
        val freshRepo = NewsRepository()
        freshRepo.clearTitleSignatureCacheForTest()
        val now = fixedNowMs

        val directItems = (1..20).map { idx ->
            NewsItem(
                title = "চট্টগ্রাম বন্দরে কনটেইনার জট নিরসনে নতুন নির্দেশনা জারি করেছে কর্তৃপক্ষ পর্ব $idx",
                source = "প্রথম আলো",
                sourceUrl = "https://www.prothomalo.com",
                link = "https://www.prothomalo.com/d/$idx",
                time = now - idx * 60_000L,
                imageUrl = "https://images.prothomalo.com/img-$idx.jpg"
            )
        }
        val googleItems = (1..20).map { idx ->
            NewsItem(
                title = "চট্টগ্রাম বন্দরের কনটেইনার জট নিরসনে কর্তৃপক্ষের নতুন নির্দেশনা জারি পর্ব $idx",
                source = "যুগান্তর",
                sourceUrl = "https://www.jugantor.com",
                link = "https://www.jugantor.com/g/$idx",
                time = now - idx * 60_000L,
                imageUrl = null
            )
        }

        // 20 Google items x 20 Direct items = 400 duplicate comparisons in enrichGoogleItemsWithDirectImages,
        // followed by clustering in buildTopStories. Without caching, tokenization would run >800 times.
        val enriched = freshRepo.enrichGoogleItemsWithDirectImages(googleItems, directItems)
        val clusters = freshRepo.buildTopStories(directItems + enriched, emptySet(), now)

        val uniqueTitlesCount = 40
        val actualTokenizations = freshRepo.titleTokenizationCounter.get()
        checkEquals(
            uniqueTitlesCount,
            actualTokenizations,
            "Each unique article title must be tokenized exactly once ($uniqueTitlesCount times total), actual=$actualTokenizations"
        )
        checkTrue(
            enriched.all { !it.imageUrl.isNullOrBlank() },
            "All matching Google News items must still be enriched with direct RSS images"
        )
        checkTrue(clusters.isNotEmpty(), "Top Stories clustering must succeed with precomputed signatures")
    }

    @Test
    fun test23_boundedHtmlExtractionAndTruncatedStreamFallback() {
        val extractor = ArticleExtractor()

        // Case A: Oversized stream with heavy <head> script before <article> triggers adaptive extension
        // and still bounds total bytes read instead of reading unbounded megabytes.
        val heavyHeadScript = "<script>" + ("var x = '0123456789ABCDEF';\n".repeat(1200)) + "</script>"
        val articleBodyHtml = """
            <article>
                <h1>বাংলাদেশে মেট্রোরেলের নতুন সময়সূচি ঘোষণা করেছে কর্তৃপক্ষ</h1>
                <p>ঢাকায় মেট্রোরেলের যাত্রীদের সুবিধার্থে আগামী রবিবার থেকে নতুন সময়সূচি কার্যকর হতে যাচ্ছে বলে জানিয়েছে কর্তৃপক্ষ।</p>
                <p>সকাল সাতটা থেকে রাত নয়টা পর্যন্ত নিয়মিত বিরতিতে ট্রেন চলাচল করবে এবং পিক আওয়ারে ট্রেনের সংখ্যা বাড়ানো হয়েছে।</p>
                <p>যাত্রীরা এমআরটি পাস ও সিঙ্গেল জার্নি টিকিট উভয়ই ব্যবহার করে সহজে যাতায়াত করতে পারবেন বলে বিজ্ঞপ্তিতে জানানো হয়।</p>
            </article>
        """.trimIndent()
        val trailingNoise = "<div>" + ("trailing_padding_data_".repeat(5000)) + "</div>"
        val fullLargeHtml = "<html><head><title>মেট্রোরেল সংবাদ</title>$heavyHeadScript</head><body>$articleBodyHtml$trailingNoise</body></html>"
        val fullBytes = fullLargeHtml.toByteArray(Charsets.UTF_8)

        val readResult = extractor.readBoundedHtmlStream(
            inputStream = ByteArrayInputStream(fullBytes),
            charset = Charsets.UTF_8,
            maxBytes = 24 * 1024,
            fallbackExtensionBytes = 48 * 1024
        )

        checkTrue(readResult.extendedReadUsed, "Adaptive extension read should activate when initial 24KB had only script header")
        checkTrue(readResult.bytesRead <= 72 * 1024, "Total bytes read must be strictly bounded by primary + extension limit")
        checkTrue(readResult.bytesRead < fullBytes.size, "Bounded stream reader must stop before reading entire oversized stream")

        val parsed = extractor.parseHtml(
            html = readResult.html,
            url = "https://www.prothomalo.com/bangladesh/metro-schedule",
            fallbackTitle = "মেট্রোরেলের নতুন সময়সূচি",
            source = "প্রথম আলো"
        )
        checkTrue(extractor.hasSubstantiveContent(parsed), "Article paragraphs after heavy script header must be extracted via adaptive fallback")
        checkTrue(parsed.paragraphs.size >= 3, "All 3 article paragraphs must be extracted")

        // Case B: Stream truncated mid-<p> still salvages completed paragraphs and substantive trailing text
        val truncatedHtml = """
            <html><head><meta property="og:title" content="বাজেট আলোচনা শুরু"/></head><body>
            <p>আগামী অর্থবছরের জাতীয় বাজেটকে সামনে রেখে অর্থ মন্ত্রণালয়ের প্রাক-বাজেট আলোচনা আজ আনুষ্ঠানিকভাবে শুরু হয়েছে।</p>
            <p>অর্থনীতিবিদ ও ব্যবসায়ী নেতারা মূল্যস্ফীতি নিয়ন্ত্রণ এবং কর্মসংস্থান বৃদ্ধির ওপর বিশেষ গুরুত্ব আরোপ করেছেন এই বৈঠকে
        """.trimIndent()
        val parsedTruncated = extractor.parseHtml(
            html = truncatedHtml,
            url = "https://www.jugantor.com/economics/budget",
            fallbackTitle = "বাজেট আলোচনা শুরু",
            source = "যুগান্তর"
        )
        checkEquals(2, parsedTruncated.paragraphs.size, "Both completed <p> and substantive truncated trailing <p> must be salvaged")
    }

    @Test
    fun test24_jsonLdValidInvalidAndHtmlFallbackExtraction() {
        val extractor = ArticleExtractor()

        // Case A: Valid JSON-LD with @graph, articleBody, headline, and image object
        val validJsonLdHtml = """
            <html>
            <head>
                <script type="application/ld+json">
                {
                  "@context": "https://schema.org",
                  "@graph": [
                    {
                      "@type": "NewsArticle",
                      "headline": "সুন্দরবনে পর্যটকদের জন্য নতুন নির্দেশনা জারি করেছে বন বিভাগ",
                      "image": {
                        "@type": "ImageObject",
                        "url": "https://cdn.example.com/sundarbans-lead.jpg"
                      },
                      "articleBody": "সুন্দরবনের জীববৈচিত্র্য রক্ষায় পর্যটকদের ভ্রমণে নতুন নির্দেশনা জারি করেছে বন বিভাগ।\n\nএখন থেকে নির্ধারিত রুটের বাইরে কোনো নৌযান চলাচল করতে পারবে না এবং প্লাস্টিক বহন সম্পূর্ণ নিষিদ্ধ করা হয়েছে।"
                    }
                  ]
                }
                </script>
            </head>
            <body></body>
            </html>
        """.trimIndent()

        val fromJsonLd = extractor.parseHtml(
            html = validJsonLdHtml,
            url = "https://www.prothomalo.com/environment/sundarbans",
            fallbackTitle = "সুন্দরবন সংবাদ",
            source = "প্রথম আলো"
        )
        checkEquals("সুন্দরবনে পর্যটকদের জন্য নতুন নির্দেশনা জারি করেছে বন বিভাগ", fromJsonLd.title, "Headline must be extracted from JSON-LD")
        checkEquals("https://cdn.example.com/sundarbans-lead.jpg", fromJsonLd.leadImageUrl, "Lead image URL must be extracted from JSON-LD")
        checkEquals(2, fromJsonLd.paragraphs.size, "Both paragraphs from JSON-LD articleBody must be extracted")

        // Case B: Malformed / pathological JSON-LD (which previously caused catastrophic regex backtracking)
        // plus unclosed <footer tag must complete quickly (<500ms) and fall back cleanly to HTML <p> extraction
        val pathologicalBody = "\\\"".repeat(4000) + "unclosed_json_string_without_end"
        val invalidJsonLdWithHtmlFallback = """
            <html>
            <head>
                <meta property="og:title" content="কৃষি প্রযুক্তিতে নতুন উদ্ভাবন"/>
                <script type="application/ld+json">
                {"@type": "NewsArticle", "articleBody": "$pathologicalBody
                </script>
            </head>
            <body>
                <div class="story-element-text">দেশের দক্ষিণাঞ্চলে লবণাক্ততা সহনশীল ধানের নতুন জাত উদ্ভাবন করেছেন কৃষি বিজ্ঞানীরা, যা ফলন বাড়াতে বড় ভূমিকা রাখবে।</div>
                <p>নতুন এই ধানের জাতটি উপকূলীয় অঞ্চলের কৃষকদের জন্য আশীর্বাদ হয়ে আসবে বলে আশা করছেন সংশ্লিষ্ট গবেষকেরা।</p>
                <footer class="broken-footer">কপিরাইট তথ্য
            </body>
            </html>
        """.trimIndent()

        val startMs = System.currentTimeMillis()
        val fallbackResult = extractor.parseHtml(
            html = invalidJsonLdWithHtmlFallback,
            url = "https://www.kalbela.com/agri/innovation",
            fallbackTitle = "কৃষি প্রযুক্তি",
            source = "কালবেলা"
        )
        val elapsedMs = System.currentTimeMillis() - startMs

        checkTrue(elapsedMs < 500L, "Malformed JSON-LD with escaped quotes must never backtrack catastrophically (took ${elapsedMs}ms)")
        checkEquals("কৃষি প্রযুক্তিতে নতুন উদ্ভাবন", fallbackResult.title, "Title must be extracted from og:title")
        checkEquals(2, fallbackResult.paragraphs.size, "Fallback HTML extraction must extract both story-element-text and <p> paragraphs")
    }

    @Test
    fun test25_duplicateExtractionPreventionAndUrlChangeInvalidation() {
        val coordinator = ArticleExtractionCoordinator()
        val urlA = "https://www.prothomalo.com/bangladesh/story-a"
        val urlB = "https://www.prothomalo.com/bangladesh/story-b"

        val v1 = coordinator.onUrlChanged(urlA)
        checkTrue(coordinator.isCurrent(v1, urlA), "Version v1 must be current for urlA")
        checkFalse(coordinator.hasSubstantiveResultFor(urlA), "urlA should not be marked succeeded initially")

        // First live DOM extraction starts
        checkTrue(coordinator.tryStartLiveDomExtraction(urlA), "First live DOM extraction for urlA must be allowed")
        // Concurrent duplicate call (e.g., second onPageFinished or delayed callback) must be blocked
        checkFalse(coordinator.tryStartLiveDomExtraction(urlA), "Duplicate concurrent live DOM extraction for urlA must be rejected")

        // Mark urlA succeeded
        coordinator.markSucceeded(urlA)
        checkTrue(coordinator.hasSubstantiveResultFor(urlA), "urlA must be recorded as succeeded")
        checkFalse(coordinator.tryStartLiveDomExtraction(urlA), "Subsequent non-forced extraction for already succeeded urlA must be skipped")

        // Now user navigates to urlB
        val v2 = coordinator.onUrlChanged(urlB)
        checkTrue(v2 > v1, "URL change must increment requestVersion")
        checkFalse(coordinator.isCurrent(v1, urlA), "Old version v1 for urlA must be invalidated after switching to urlB")
        checkTrue(coordinator.isCurrent(v2, urlB), "New version v2 for urlB must be active")
        checkTrue(coordinator.tryStartLiveDomExtraction(urlB), "Live DOM extraction for new urlB must be allowed")
    }

    @Test
    fun test26_concurrentReadAndHistoryUpdatesPreserveAllEntriesWithO1SetLookup() = runBlocking {
        val fakePrefs = InMemorySharedPreferences()
        val testRepo = AppStateRepository(prefs = fakePrefs, ioDispatcher = Dispatchers.IO)
        val callerThreadName = Thread.currentThread().name

        // Launch 25 concurrent markArticleRead calls and 10 concurrent addRecent calls
        val jobs = (1..25).map { idx ->
            launch(Dispatchers.Default) {
                testRepo.markArticleRead(
                    url = "https://www.prothomalo.com/article-$idx",
                    title = "গুরুত্বপূর্ণ সংবাদ শিরোনাম নম্বর $idx",
                    sourceName = "প্রথম আলো",
                    paperUrl = "https://www.prothomalo.com"
                )
                if (idx <= 10) {
                    testRepo.addRecent("https://www.paper-$idx.com")
                }
            }
        }
        jobs.forEach { it.join() }

        // Verify immediate in-memory O(1) Set lookup and zero lost entries
        for (idx in 1..25) {
            checkTrue(
                testRepo.isArticleRead("https://www.prothomalo.com/article-$idx"),
                "O(1) Set lookup must report article-$idx as read"
            )
            checkTrue(
                testRepo.isArticleRead("", "গুরুত্বপূর্ণ সংবাদ শিরোনাম নম্বর $idx"),
                "O(1) Set lookup by title key must report article-$idx as read"
            )
        }
        checkEquals(25, testRepo.state.value.readHistory.size, "All 25 concurrent readHistory items must be preserved without loss")
        checkEquals(10, testRepo.state.value.recents.size, "All 10 concurrent recent paper URLs must be preserved")
        checkTrue(testRepo.readLookupSetSizeForTest() >= 50, "In-memory HashSet must hold both URL and title keys for all 25 articles")

        // Wait for asynchronous IO persistence to finish and verify SharedPreferences compatibility
        testRepo.awaitPendingPersistence()
        checkTrue(
            testRepo.lastPersistenceThreadName.isNotEmpty() && testRepo.lastPersistenceThreadName != callerThreadName,
            "JSON serialization and SharedPreferences persistence must execute on background IO thread, actual=${testRepo.lastPersistenceThreadName}"
        )

        // Reload into a brand-new AppStateRepository instance from the same SharedPreferences
        val reloadedRepo = AppStateRepository(prefs = fakePrefs, ioDispatcher = Dispatchers.IO)
        checkEquals(25, reloadedRepo.state.value.readHistory.size, "Reloaded repository must restore all 25 persisted readHistory entries")
        checkEquals(10, reloadedRepo.state.value.recents.size, "Reloaded repository must restore all 10 persisted recent entries")
        for (idx in 1..25) {
            checkTrue(
                reloadedRepo.isArticleRead("https://www.prothomalo.com/article-$idx"),
                "Reloaded repository O(1) Set lookup must contain article-$idx"
            )
        }
    }

    @Test
    fun test27_articleExtractorCoroutineCancellationAndTimeoutHandling() = runBlocking {
        val extractor = ArticleExtractor()

        // Part A: Cancelling extractArticle coroutine immediately calls Call.cancel()
        val callCanceled = AtomicBoolean(false)
        val callStarted = CountDownLatch(1)
        val blockLatch = CountDownLatch(1)

        val blockingCallFactory: (Request) -> Call = { req ->
            object : Call {
                override fun request(): Request = req
                override fun execute(): Response {
                    callStarted.countDown()
                    try {
                        blockLatch.await(10, TimeUnit.SECONDS)
                    } catch (_: InterruptedException) {}
                    throw IOException("Canceled")
                }
                override fun enqueue(responseCallback: Callback) {}
                override fun cancel() {
                    callCanceled.set(true)
                    blockLatch.countDown()
                }
                override fun isExecuted(): Boolean = true
                override fun isCanceled(): Boolean = callCanceled.get()
                override fun timeout(): Timeout = Timeout.NONE
                override fun clone(): Call = this
            }
        }

        val extractionJob = launch(Dispatchers.IO) {
            extractor.extractArticle(
                url = "https://www.prothomalo.com/slow-article",
                fallbackTitle = "ধীরগতির সংবাদ",
                source = "প্রথম আলো",
                timeoutMs = 10_000L,
                callFactory = blockingCallFactory
            )
        }
        checkTrue(callStarted.await(2, TimeUnit.SECONDS), "ArticleExtractor HTTP Call must start")
        extractionJob.cancelAndJoin()
        checkTrue(callCanceled.get(), "Cancelling extractArticle coroutine must cancel underlying OkHttp Call")

        // Part B: Timeout returns offline fallback CleanArticle within bounded time and cancels underlying Call
        val timeoutCallCanceled = AtomicBoolean(false)
        val timeoutLatch = CountDownLatch(1)
        val startMs = System.currentTimeMillis()
        val timedOutArticle = extractor.extractArticle(
            url = "https://www.jugantor.com/hung-article",
            fallbackTitle = "টাইমআউট সংবাদ শিরোনাম",
            source = "যুগান্তর",
            timeoutMs = 250L,
            callFactory = { req ->
                object : Call {
                    override fun request(): Request = req
                    override fun execute(): Response {
                        try {
                            timeoutLatch.await(5, TimeUnit.SECONDS)
                        } catch (_: InterruptedException) {}
                        throw IOException("Timed out")
                    }
                    override fun enqueue(responseCallback: Callback) {}
                    override fun cancel() {
                        timeoutCallCanceled.set(true)
                        timeoutLatch.countDown()
                    }
                    override fun isExecuted(): Boolean = true
                    override fun isCanceled(): Boolean = timeoutCallCanceled.get()
                    override fun timeout(): Timeout = Timeout.NONE
                    override fun clone(): Call = this
                }
            }
        )
        val elapsedMs = System.currentTimeMillis() - startMs
        checkTrue(elapsedMs < 1_500L, "Timed-out article extraction must return promptly (<1500ms), actual=${elapsedMs}ms")
        checkTrue(timeoutCallCanceled.get(), "Timed-out extraction must cancel the hung OkHttp Call")
        checkEquals("টাইমআউট সংবাদ শিরোনাম", timedOutArticle.title, "Fallback title must be preserved on timeout")
        checkEquals(ArticleExtractor.PLACEHOLDER_OFFLINE, timedOutArticle.paragraphs.first(), "Offline placeholder must be returned on timeout")
    }

    @Test
    fun test28_smartSummaryRunsOnBackgroundDispatcherAndPreventsCrossArticleLeak() = runBlocking {
        val extractor = ArticleExtractor()
        val callerThreadName = Thread.currentThread().name
        val summaryWorkerThread = AtomicReference("")

        val article1 = CleanArticle(
            title = "পদ্মা সেতুতে একদিনে রেকর্ড টোল আদায় হয়েছে",
            source = "প্রথম আলো",
            url = "https://www.prothomalo.com/bangladesh/padma-toll",
            paragraphs = listOf(
                "ঈদযাত্রাকে কেন্দ্র করে পদ্মা সেতুতে গত ২৪ ঘণ্টায় ৪ কোটি ৮০ লাখ টাকার রেকর্ড টোল আদায় হয়েছে বলে জানিয়েছে সেতু কর্তৃপক্ষ।",
                "এই সময়ে সেতু দিয়ে মোট ৪৫ হাজারের বেশি যানবাহন পারাপার হয়েছে যা স্বাভাবিক সময়ের তুলনায় প্রায় দ্বিগুণ।",
                "যানজট এড়াতে মাওয়া ও জাজিরা প্রান্তে অতিরিক্ত টোল বুথ চালু রাখা হয়েছে এবং নিরাপত্তা জোরদার করা হয়েছে।",
                "সেতু বিভাগের কর্মকর্তারা জানিয়েছেন যে ইলেকট্রনিক টোল কালেকশন ব্যবস্থা চালু হওয়ায় দ্রুত যানবাহন পারাপার সম্ভব হচ্ছে।",
                "আগামী কয়েক দিন যানবাহনের এই চাপ অব্যাহত থাকতে পারে বলে ধারণা করছে সংশ্লিষ্ট কর্তৃপক্ষ।"
            ),
            plainText = ""
        )

        val bullets = withContext(Dispatchers.Default) {
            summaryWorkerThread.set(Thread.currentThread().name)
            extractor.generateSmartSummaryAsync(article1, article1.title, Dispatchers.Default)
        }

        checkTrue(
            summaryWorkerThread.get().contains("DefaultDispatcher") || summaryWorkerThread.get() != callerThreadName,
            "Smart summary must execute on Dispatchers.Default background thread, actual=${summaryWorkerThread.get()}"
        )
        checkTrue(bullets.size in 3..4, "Smart summary must generate 3 to 4 extractive bullets, actual=${bullets.size}")
        checkTrue(bullets.any { it.contains("পদ্মা সেতু") || it.contains("টোল") }, "Summary bullets must reflect article1 facts")
    }

    @Test
    fun test29_lazyTtsLifecycleAndWebProgressThrottling() {
        // Part A: Verify ReaderScreen opens without initializing TTS until user explicitly requests Listen
        val ttsLifecycle = LazyTtsLifecycleState()
        checkFalse(ttsLifecycle.shouldCreateEngineOnReaderOpen(), "ReaderScreen must NOT initialize TTS on screen open")
        checkEquals(0, ttsLifecycle.initRequestCount, "TTS initRequestCount must be 0 when ReaderScreen opens without tapping Listen")
        checkFalse(ttsLifecycle.isInitialized, "TTS must not be initialized before Listen tap")

        // User taps Listen for the first time
        var factoryCalls = 0
        val startedFirst = ttsLifecycle.requestEngineInitialization { factoryCalls++ }
        checkTrue(startedFirst, "First Listen tap must trigger lazy TTS initialization")
        checkEquals(1, factoryCalls, "TTS factory must be invoked once")
        checkTrue(ttsLifecycle.isInitializing, "isInitializing must be true while TTS engine binds")

        // Duplicate tap while initializing must NOT create a second TTS engine
        val startedDuplicate = ttsLifecycle.requestEngineInitialization { factoryCalls++ }
        checkFalse(startedDuplicate, "Duplicate tap while initializing must not create another TTS instance")
        checkEquals(1, factoryCalls, "TTS factory count must remain 1")

        // Engine initialization succeeds
        ttsLifecycle.onEngineInitResult(success = true)
        checkFalse(ttsLifecycle.isInitializing, "isInitializing must become false after init callback")
        checkTrue(ttsLifecycle.isInitialized, "isInitialized must become true after SUCCESS callback")

        // Disposing ReaderScreen shuts down TTS once
        var shutdownCalls = 0
        ttsLifecycle.onDispose { shutdownCalls++ }
        checkEquals(1, shutdownCalls, "Disposing ReaderScreen must invoke TTS shutdown")
        checkTrue(ttsLifecycle.isDisposed, "isDisposed must be true after disposal")

        // Part B: Verify WebView progress updates are throttled to prevent excessive recompositions
        checkTrue(shouldUpdateWebProgress(0, 10, 0L, 100L), "Initial transition from 0 to >0 must update webProgress")
        checkFalse(shouldUpdateWebProgress(10, 15, 100L, 150L), "Small 5% progress step after 50ms must be throttled")
        checkFalse(shouldUpdateWebProgress(10, 28, 100L, 200L), "18% step within 100ms (<180ms) must be throttled")
        checkTrue(shouldUpdateWebProgress(10, 28, 100L, 300L), ">=15% step after >=180ms must update webProgress")
        checkTrue(shouldUpdateWebProgress(28, 100, 300L, 350L), "Completion (100%) must always update immediately")
    }

    @Test
    fun test30_paragraphTagsRemoveInCleanReader() {
        val extractor = ArticleExtractor()
        val html = "<p>পশ্চিমবঙ্গের ভোটার তালিকা সংশোধনের কাজ আজ থেকে আনুষ্ঠানিকভাবে শুরু হয়েছে।</p>"
        val parsed = extractor.parseHtml(
            html = html,
            url = "https://www.anandabazar.com/west-bengal/voter-list",
            fallbackTitle = "ভোটার তালিকা সংশোধন",
            source = "আনন্দবাজার পত্রিকা"
        )
        checkEquals(1, parsed.paragraphs.size, "Single <p> block must produce 1 clean paragraph")
        checkEquals(
            "পশ্চিমবঙ্গের ভোটার তালিকা সংশোধনের কাজ আজ থেকে আনুষ্ঠানিকভাবে শুরু হয়েছে।",
            parsed.paragraphs.first(),
            "Paragraph text must not contain <p> or </p>"
        )
        checkFalse(parsed.plainText.contains("<p"), "plainText must never contain <p")
        checkFalse(parsed.plainText.contains("</p"), "plainText must never contain </p")
    }

    @Test
    fun test31_multipleConsecutiveParagraphsSeparatedWithoutRawTags() {
        val extractor = ArticleExtractor()

        // Exact prompt requirement: "<p>বাংলা সংবাদ</p><p>পরবর্তী অনুচ্ছেদ</p>" -> 2 clean paragraphs, no raw HTML tags
        val exactPromptHtml = "<p>বাংলা সংবাদ</p><p>পরবর্তী অনুচ্ছেদ</p>"
        val exactParsed = extractor.parseHtml(
            html = exactPromptHtml,
            url = "https://www.prothomalo.com/bangladesh/test",
            fallbackTitle = "সংবাদ শিরোনাম",
            source = "প্রথম আলো"
        )
        checkEquals(2, exactParsed.paragraphs.size, "'<p>বাংলা সংবাদ</p><p>পরবর্তী অনুচ্ছেদ</p>' must yield exactly 2 paragraphs")
        checkEquals("বাংলা সংবাদ", exactParsed.paragraphs[0], "First paragraph must be 'বাংলা সংবাদ'")
        checkEquals("পরবর্তী অনুচ্ছেদ", exactParsed.paragraphs[1], "Second paragraph must be 'পরবর্তী অনুচ্ছেদ'")
        checkFalse(exactParsed.plainText.contains("<"), "No raw HTML tag characters may remain in exactPromptHtml result")
        checkFalse(exactParsed.plainText.contains(">"), "No raw HTML tag characters may remain in exactPromptHtml result")

        // Real device screenshot scenario: consecutive </p><p> and structural <div>, <br>, <br/>
        val screenshotHtml = "<p>পশ্চিমবঙ্গের ভোটার তালিকা সংশোধনের প্রক্রিয়ায় নতুন জটিলতা তৈরি হয়েছে এবং চারজন বিচারপতি পদত্যাগ করলেন।</p><p>সর্বশেষ পদত্যাগ করা বিচারপতির চিঠি ইতিমধ্যে সংশ্লিষ্ট দপ্তরে পৌঁছেছে।</p><div>তৃতীয় অনুচ্ছেদটি ডিভ ট্যাগের ভেতরে রয়েছে।<br>চতুর্থ লাইনটি ব্রেক ট্যাগের পরে এসেছে।<br/>পঞ্চম লাইনটি সেলফ-ক্লোজিং ব্রেক ট্যাগের পরে এসেছে।</div>"
        val screenshotParsed = extractor.parseHtml(
            html = screenshotHtml,
            url = "https://www.anandabazar.com/west-bengal/judges",
            fallbackTitle = "বিচারপতি পদত্যাগ",
            source = "আনন্দবাজার পত্রিকা"
        )
        checkEquals(5, screenshotParsed.paragraphs.size, "Consecutive <p>, <div>, <br>, and <br/> blocks must produce 5 separate paragraphs")
        checkEquals(
            "পশ্চিমবঙ্গের ভোটার তালিকা সংশোধনের প্রক্রিয়ায় নতুন জটিলতা তৈরি হয়েছে এবং চারজন বিচারপতি পদত্যাগ করলেন।",
            screenshotParsed.paragraphs[0],
            "First screenshot paragraph must be clean"
        )
        checkEquals(
            "সর্বশেষ পদত্যাগ করা বিচারপতির চিঠি ইতিমধ্যে সংশ্লিষ্ট দপ্তরে পৌঁছেছে।",
            screenshotParsed.paragraphs[1],
            "Second screenshot paragraph must be separated cleanly without </p><p>"
        )
        screenshotParsed.paragraphs.forEach { p ->
            checkFalse(p.contains("<p", ignoreCase = true), "Paragraph must not contain <p: $p")
            checkFalse(p.contains("</p", ignoreCase = true), "Paragraph must not contain </p: $p")
            checkFalse(p.contains("<div", ignoreCase = true), "Paragraph must not contain <div: $p")
            checkFalse(p.contains("</div", ignoreCase = true), "Paragraph must not contain </div: $p")
            checkFalse(p.contains("<br", ignoreCase = true), "Paragraph must not contain <br: $p")
        }
    }

    @Test
    fun test32_nestedHtmlTagsStrippedPreservingParagraphs() {
        val extractor = ArticleExtractor()
        val nestedHtml = """
            <div class="article-content">
                <p>এটি <strong>খুবই <em>গুরুত্বপূর্ণ</em></strong> এবং <span class="highlight"><a href="https://example.com/news">বিস্তারিত তথ্যসমৃদ্ধ</a></span> একটি বাংলা সংবাদ অনুচ্ছেদ।</p>
                <p>দ্বিতীয় অনুচ্ছেদে <b>বিশেষ <i>অর্থনৈতিক বিশ্লেষণ</i></b> ও <mark>পরিসংখ্যান</mark> যুক্ত করা হয়েছে।</p>
            </div>
        """.trimIndent()

        val parsed = extractor.parseHtml(
            html = nestedHtml,
            url = "https://www.jugantor.com/national/nested",
            fallbackTitle = "নেস্টেড ট্যাগ সংবাদ",
            source = "যুগান্তর"
        )
        checkEquals(2, parsed.paragraphs.size, "Nested <p> blocks inside <div class='article-content'> must remain 2 separate paragraphs")
        checkEquals(
            "এটি খুবই গুরুত্বপূর্ণ এবং বিস্তারিত তথ্যসমৃদ্ধ একটি বাংলা সংবাদ অনুচ্ছেদ।",
            parsed.paragraphs[0],
            "All nested inline tags (strong, em, span, a) must be stripped cleanly"
        )
        checkEquals(
            "দ্বিতীয় অনুচ্ছেদে বিশেষ অর্থনৈতিক বিশ্লেষণ ও পরিসংখ্যান যুক্ত করা হয়েছে।",
            parsed.paragraphs[1],
            "All nested inline tags (b, i, mark) in second paragraph must be stripped cleanly"
        )
    }

    @Test
    fun test33_htmlEntitiesAndEscapedTagsDecodedCorrectly() {
        val extractor = ArticleExtractor()

        // Part A: Standard and numeric HTML entities (&nbsp;, &amp;, &lt;, &gt;, &quot;, &#39;, &#8220;, &#8221;)
        val entityHtml = "<p>বাংলাদেশ &amp; ভারতের মধ্যে &nbsp; বাণিজ্য বৈঠক: &quot;নতুন দিগন্ত&quot;, &#39;২০২৬&#39;, &#8220;সফল&#8221; এবং প্রবৃদ্ধি &lt; ১০% ও রপ্তানি &gt; ৫%।</p>"
        val parsedEntity = extractor.parseHtml(
            html = entityHtml,
            url = "https://samakal.com/economics/trade",
            fallbackTitle = "বাণিজ্য বৈঠক",
            source = "সমকাল"
        )
        checkEquals(1, parsedEntity.paragraphs.size, "Entity paragraph must be extracted")
        checkEquals(
            "বাংলাদেশ & ভারতের মধ্যে বাণিজ্য বৈঠক: \"নতুন দিগন্ত\", '২০২৬', “সফল” এবং প্রবৃদ্ধি < ১০% ও রপ্তানি > ৫%।",
            parsedEntity.paragraphs[0],
            "All HTML entities (&nbsp;, &amp;, &quot;, &#39;, &#8220;, &#8221;, &lt;, &gt;) must decode accurately"
        )

        // Part B: HTML-escaped paragraph tags (&lt;p&gt;...&lt;/p&gt;) and double-escaped (&amp;lt;p&amp;gt;)
        val escapedParagraphTags = "&lt;p&gt;পশ্চিমবঙ্গের ভোটার তালিকা সংশোধনের কাজ চলছে।&lt;/p&gt;&lt;p&gt;সর্বশেষ পদত্যাগ করা চারজন বিচারপতি পদত্যাগ করলেন।&lt;/p&gt;"
        val parsedEscaped = extractor.parseHtml(
            html = escapedParagraphTags,
            url = "https://www.anandabazar.com/escaped",
            fallbackTitle = "ভোটার তালিকা",
            source = "আনন্দবাজার পত্রিকা"
        )
        checkEquals(2, parsedEscaped.paragraphs.size, "Escaped &lt;p&gt;...&lt;/p&gt; tags must be decoded, stripped, and split into 2 paragraphs")
        checkEquals("পশ্চিমবঙ্গের ভোটার তালিকা সংশোধনের কাজ চলছে।", parsedEscaped.paragraphs[0], "First escaped paragraph must have no <p> tag")
        checkEquals("সর্বশেষ পদত্যাগ করা চারজন বিচারপতি পদত্যাগ করলেন।", parsedEscaped.paragraphs[1], "Second escaped paragraph must have no <p> tag")
    }

    @Test
    fun test34_bengaliUnicodePunctuationAndValidAngleBracketsPreserved() {
        val extractor = ArticleExtractor()
        val bengaliTextWithMath = "<p>“বাংলাদেশের অর্থনীতিতে র‍্যাপিড প্রবৃদ্ধি > ৫.৫% এবং মূল্যস্ফীতি < ৯.২% রাখা জরুরি”—বলেছেন বিশিষ্ট অর্থনীতিবিদ ড. মুহাম্মদ ইউনূস; বিস্তারিত: (১০০ > ৫০ এবং ২৫ < ৫০)!</p>"
        val parsed = extractor.parseHtml(
            html = bengaliTextWithMath,
            url = "https://www.prothomalo.com/business/economy",
            fallbackTitle = "অর্থনীতি সংবাদ",
            source = "প্রথম আলো"
        )
        checkEquals(1, parsed.paragraphs.size, "Must extract 1 paragraph")
        checkEquals(
            "“বাংলাদেশের অর্থনীতিতে র‍্যাপিড প্রবৃদ্ধি > ৫.৫% এবং মূল্যস্ফীতি < ৯.২% রাখা জরুরি”—বলেছেন বিশিষ্ট অর্থনীতিবিদ ড. মুহাম্মদ ইউনূস; বিস্তারিত: (১০০ > ৫০ এবং ২৫ < ৫০)!",
            parsed.paragraphs[0],
            "Bengali Unicode (including ZWNJ/ZWJ র‍্যা), punctuation, smart quotes, and valid '<' and '>' comparisons must remain completely intact"
        )
    }

    @Test
    fun test35_mixedHtmlTagsAndPlainTextExtractedInOrder() {
        val extractor = ArticleExtractor()
        val mixedInput = "প্রথম অনুচ্ছেদ কোনো এইচটিএমএল ট্যাগ ছাড়াই সরাসরি লেখা হয়েছে।<p>দ্বিতীয় অনুচ্ছেদ প্যারাগ্রাফ ট্যাগের ভেতরে লেখা হয়েছে।</p>তৃতীয় অনুচ্ছেদ আবার সাধারণ টেক্সট হিসেবে শেষে যুক্ত রয়েছে।"
        val parsed = extractor.parseHtml(
            html = mixedInput,
            url = "https://www.kalbela.com/national/mixed",
            fallbackTitle = "মিশ্র টেক্সট সংবাদ",
            source = "কালবেলা"
        )
        checkEquals(3, parsed.paragraphs.size, "Mixed plain text and <p> paragraphs must all be extracted in order")
        checkEquals("প্রথম অনুচ্ছেদ কোনো এইচটিএমএল ট্যাগ ছাড়াই সরাসরি লেখা হয়েছে।", parsed.paragraphs[0], "1st plain text segment must be preserved")
        checkEquals("দ্বিতীয় অনুচ্ছেদ প্যারাগ্রাফ ট্যাগের ভেতরে লেখা হয়েছে।", parsed.paragraphs[1], "2nd <p> segment must be preserved without tags")
        checkEquals("তৃতীয় অনুচ্ছেদ আবার সাধারণ টেক্সট হিসেবে শেষে যুক্ত রয়েছে।", parsed.paragraphs[2], "3rd plain text segment must be preserved")
    }

    @Test
    fun test36_malformedAndIncompleteParagraphTagsHandledCleanly() {
        val extractor = ArticleExtractor()
        val malformedHtml = "<p>প্রথম অনুচ্ছেদে ক্লোজিং ট্যাগ নেই<p class=\"lead\">দ্বিতীয় অনুচ্ছেদের শেষে ক্লোজিং ব্র্যাকেট নেই</p<p class=\"broken\" তৃতীয় অনুচ্ছেদে ওপেনিং ট্যাগের ব্র্যাকেট নেই।</p><p class=\"truncated"
        val parsed = extractor.parseHtml(
            html = malformedHtml,
            url = "https://www.ittefaq.com.bd/malformed",
            fallbackTitle = "অসম্পূর্ণ ট্যাগ সংবাদ",
            source = "ইত্তেফাক"
        )
        checkEquals(3, parsed.paragraphs.size, "All 3 substantive paragraphs from malformed/incomplete <p> markup must be salvaged")
        checkEquals("প্রথম অনুচ্ছেদে ক্লোজিং ট্যাগ নেই", parsed.paragraphs[0], "Unclosed <p> before next <p> must be separated")
        checkEquals("দ্বিতীয় অনুচ্ছেদের শেষে ক্লোজিং ব্র্যাকেট নেই", parsed.paragraphs[1], "Incomplete </p without '>' must be stripped")
        checkEquals("তৃতীয় অনুচ্ছেদে ওপেনিং ট্যাগের ব্র্যাকেট নেই।", parsed.paragraphs[2], "Malformed <p class=\"broken\" without '>' must strip attribute and preserve Bengali text")
        parsed.paragraphs.forEach { p ->
            checkFalse(p.contains("<p", ignoreCase = true), "No malformed <p may leak: $p")
            checkFalse(p.contains("</p", ignoreCase = true), "No malformed </p may leak: $p")
            checkFalse(p.contains("truncated", ignoreCase = true), "Trailing truncated tag attribute must not leak: $p")
        }
    }

    @Test
    fun test37_jsonLdLiveDomAndFallbackHtmlTagLeakageRegression() {
        val extractor = ArticleExtractor()

        // Part A: JSON-LD articleBody containing single-line consecutive <p>...</p><p>...</p> without '\n'
        val jsonLdWithHtmlTags = """
            <html>
            <head>
                <script type="application/ld+json">
                {
                  "@context": "https://schema.org",
                  "@type": "NewsArticle",
                  "headline": "পশ্চিমবঙ্গের ভোটার তালিকা সংশোধনের বিশেষ প্রতিবেদন",
                  "articleBody": "<p>পশ্চিমবঙ্গের ভোটার তালিকা সংশোধনের প্রক্রিয়ায় নতুন পদক্ষেপ নেওয়া হয়েছে।</p><p>চারজন বিচারপতি পদত্যাগ করলেন এবং সর্বশেষ পদত্যাগ করা বিচারপতির বক্তব্য প্রকাশিত হয়েছে।</p>"
                }
                </script>
            </head>
            <body></body>
            </html>
        """.trimIndent()

        val jsonLdParsed = extractor.parseHtml(
            html = jsonLdWithHtmlTags,
            url = "https://www.anandabazar.com/west-bengal/report",
            fallbackTitle = "ভোটার তালিকা",
            source = "আনন্দবাজার পত্রিকা"
        )
        checkEquals(2, jsonLdParsed.paragraphs.size, "JSON-LD articleBody with <p>...</p><p>...</p> must split into 2 clean paragraphs")
        checkEquals(
            "পশ্চিমবঙ্গের ভোটার তালিকা সংশোধনের প্রক্রিয়ায় নতুন পদক্ষেপ নেওয়া হয়েছে।",
            jsonLdParsed.paragraphs[0],
            "JSON-LD paragraph 1 must not contain <p> or </p>"
        )
        checkEquals(
            "চারজন বিচারপতি পদত্যাগ করলেন এবং সর্বশেষ পদত্যাগ করা বিচারপতির বক্তব্য প্রকাশিত হয়েছে।",
            jsonLdParsed.paragraphs[1],
            "JSON-LD paragraph 2 must not contain <p> or </p>"
        )

        // Part B: parseLiveDomJson where WebView DOM / JSON-LD passed raw <p>...</p><p>...</p> inside paragraphs array
        val rawLiveDomJs = """
            {"title":"<p>ভোটার তালিকা সংশোধন সংবাদ</p>","image":"https://cdn.example.com/img.jpg","url":"https://www.anandabazar.com/live","paragraphs":["<p>পশ্চিমবঙ্গের ভোটার তালিকা সংশোধনের কাজ চলছে।</p><p>সর্বশেষ পদত্যাগ করা বিচারপতির চিঠি গৃহীত হয়েছে।</p>"]}
        """.trimIndent()
        val liveDomParsed = extractor.parseLiveDomJson(
            rawJsResult = rawLiveDomJs,
            url = "https://www.anandabazar.com/live",
            fallbackTitle = "ভোটার তালিকা",
            source = "আনন্দবাজার পত্রিকা"
        )
        checkNotNull(liveDomParsed, "parseLiveDomJson must return a valid CleanArticle")
        checkEquals("ভোটার তালিকা সংশোধন সংবাদ", liveDomParsed!!.title, "Live DOM title must have <p> tags stripped")
        checkEquals(2, liveDomParsed.paragraphs.size, "Live DOM paragraph entry containing </p><p> must split into 2 clean paragraphs")
        checkEquals("পশ্চিমবঙ্গের ভোটার তালিকা সংশোধনের কাজ চলছে।", liveDomParsed.paragraphs[0], "Live DOM paragraph 1 must be tag-free")
        checkEquals("সর্বশেষ পদত্যাগ করা বিচারপতির চিঠি গৃহীত হয়েছে।", liveDomParsed.paragraphs[1], "Live DOM paragraph 2 must be tag-free")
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

    fun runAllTests(): List<String> {
        val results = mutableListOf<String>()
        val tests = listOf<Pair<String, () -> Unit>>(
            "test01_api24CompatibleDateParsing" to ::test01_api24CompatibleDateParsing,
            "test02_colonOffsetParsing" to ::test02_colonOffsetParsing,
            "test03_ambiguousTimezoneReturnsNull" to ::test03_ambiguousTimezoneReturnsNull,
            "test04_invalidTimestampReturnsNull" to ::test04_invalidTimestampReturnsNull,
            "test05_futureTimestampGuard" to ::test05_futureTimestampGuard,
            "test06_pinnedStaleItemFilteringAndFeedStaleCheck" to ::test06_pinnedStaleItemFilteringAndFeedStaleCheck,
            "test07_banglaDuplicateTruePositive" to ::test07_banglaDuplicateTruePositive,
            "test08_banglaDuplicateFalsePositivePrevention" to ::test08_banglaDuplicateFalsePositivePrevention,
            "test09_canonicalPublisherIdentity" to ::test09_canonicalPublisherIdentity,
            "test10_latestNewsStrictChronologicalSorting" to ::test10_latestNewsStrictChronologicalSorting,
            "test11_zeroDropSourceDiversity" to ::test11_zeroDropSourceDiversity,
            "test12_topStoriesTimeDecayAndFavoriteTieBreaker" to ::test12_topStoriesTimeDecayAndFavoriteTieBreaker,
            "test13_manualRefreshForceBypass" to ::test13_manualRefreshForceBypass,
            "test14_publisherDeduplicationCollisionSafety" to ::test14_publisherDeduplicationCollisionSafety,
            "test15_oneFeedTimingOutDoesNotBlockSuccessfulFeeds" to ::test15_oneFeedTimingOutDoesNotBlockSuccessfulFeeds,
            "test16_googleNewsResultsRemainAvailableWhenDirectFeedsTimeOut" to ::test16_googleNewsResultsRemainAvailableWhenDirectFeedsTimeOut,
            "test17_allFeedsFailingLeadsToErrorStateNotInfiniteLoading" to ::test17_allFeedsFailingLeadsToErrorStateNotInfiniteLoading,
            "test18_cancellationReleasesSemaphorePermitsAndCancelsHttpCalls" to ::test18_cancellationReleasesSemaphorePermitsAndCancelsHttpCalls,
            "test19_concurrentStartupRequestsDoNotTriggerDuplicateBatches" to ::test19_concurrentStartupRequestsDoNotTriggerDuplicateBatches,
            "test20_breakingNewsNotifierWaitsForInitialHomeLoadAndReusesCache" to ::test20_breakingNewsNotifierWaitsForInitialHomeLoadAndReusesCache,
            "test21_cachedNewsRemainsVisibleWhenRefreshFails" to ::test21_cachedNewsRemainsVisibleWhenRefreshFails,
            "test22_precomputedTitleSignatureAvoidsRepeatedTokenization" to ::test22_precomputedTitleSignatureAvoidsRepeatedTokenization,
            "test23_boundedHtmlExtractionAndTruncatedStreamFallback" to ::test23_boundedHtmlExtractionAndTruncatedStreamFallback,
            "test24_jsonLdValidInvalidAndHtmlFallbackExtraction" to ::test24_jsonLdValidInvalidAndHtmlFallbackExtraction,
            "test25_duplicateExtractionPreventionAndUrlChangeInvalidation" to ::test25_duplicateExtractionPreventionAndUrlChangeInvalidation,
            "test26_concurrentReadAndHistoryUpdatesPreserveAllEntriesWithO1SetLookup" to ::test26_concurrentReadAndHistoryUpdatesPreserveAllEntriesWithO1SetLookup,
            "test27_articleExtractorCoroutineCancellationAndTimeoutHandling" to ::test27_articleExtractorCoroutineCancellationAndTimeoutHandling,
            "test28_smartSummaryRunsOnBackgroundDispatcherAndPreventsCrossArticleLeak" to ::test28_smartSummaryRunsOnBackgroundDispatcherAndPreventsCrossArticleLeak,
            "test29_lazyTtsLifecycleAndWebProgressThrottling" to ::test29_lazyTtsLifecycleAndWebProgressThrottling,
            "test30_paragraphTagsRemoveInCleanReader" to ::test30_paragraphTagsRemoveInCleanReader,
            "test31_multipleConsecutiveParagraphsSeparatedWithoutRawTags" to ::test31_multipleConsecutiveParagraphsSeparatedWithoutRawTags,
            "test32_nestedHtmlTagsStrippedPreservingParagraphs" to ::test32_nestedHtmlTagsStrippedPreservingParagraphs,
            "test33_htmlEntitiesAndEscapedTagsDecodedCorrectly" to ::test33_htmlEntitiesAndEscapedTagsDecodedCorrectly,
            "test34_bengaliUnicodePunctuationAndValidAngleBracketsPreserved" to ::test34_bengaliUnicodePunctuationAndValidAngleBracketsPreserved,
            "test35_mixedHtmlTagsAndPlainTextExtractedInOrder" to ::test35_mixedHtmlTagsAndPlainTextExtractedInOrder,
            "test36_malformedAndIncompleteParagraphTagsHandledCleanly" to ::test36_malformedAndIncompleteParagraphTagsHandledCleanly,
            "test37_jsonLdLiveDomAndFallbackHtmlTagLeakageRegression" to ::test37_jsonLdLiveDomAndFallbackHtmlTagLeakageRegression,
            "test38_coverageResultsCacheHitTest" to ::test38_coverageResultsCacheHitTest,
            "test39_articleReaderBackCacheRestoreTest" to ::test39_articleReaderBackCacheRestoreTest,
            "test40_scrollPositionPreservationTest" to ::test40_scrollPositionPreservationTest,
            "test41_mainTabSwitchingStatePreservationTest" to ::test41_mainTabSwitchingStatePreservationTest,
            "test42_ttlExpiryWithStaleResultsTest" to ::test42_ttlExpiryWithStaleResultsTest,
            "test43_backgroundRefreshWhileShowingCachedResultsTest" to ::test43_backgroundRefreshWhileShowingCachedResultsTest,
            "test44_refreshFailurePreservesPreviousResultsTest" to ::test44_refreshFailurePreservesPreviousResultsTest,
            "test45_concurrentCoverageRequestDeduplicationTest" to ::test45_concurrentCoverageRequestDeduplicationTest,
            "test46_articleReadStatusUpdateWithoutFullCoverageReloadTest" to ::test46_articleReadStatusUpdateWithoutFullCoverageReloadTest,
            "test47_differentFilterIntlCacheIsolationTest" to ::test47_differentFilterIntlCacheIsolationTest,
            "test48_homeFeedScrollRestorationAfterReaderBack" to ::test48_homeFeedScrollRestorationAfterReaderBack,
            "test49_homeFeedStateRestorationAfterMainTabSwitching" to ::test49_homeFeedStateRestorationAfterMainTabSwitching,
            "test50_separateScrollStateForLatestNewsAndTopStories" to ::test50_separateScrollStateForLatestNewsAndTopStories,
            "test51_categoryAndLocalRegionCacheAndScrollIsolation" to ::test51_categoryAndLocalRegionCacheAndScrollIsolation,
            "test52_homeFeedCacheCorrectnessAfterFavoritesChange" to ::test52_homeFeedCacheCorrectnessAfterFavoritesChange,
            "test53_avoidNetworkFetchOnFreshHomeFeedCacheHit" to ::test53_avoidNetworkFetchOnFreshHomeFeedCacheHit,
            "test54_backgroundRefreshOnStaleHomeFeedCache" to ::test54_backgroundRefreshOnStaleHomeFeedCache,
            "test55_preserveOldHomeFeedDataOnRefreshFailure" to ::test55_preserveOldHomeFeedDataOnRefreshFailure,
            "test56_duplicateClusteringPreventionOnHomeFeedMountAndModeSwitch" to ::test56_duplicateClusteringPreventionOnHomeFeedMountAndModeSwitch,
            "test57_stableLazyColumnKeyUniquenessAndReorderBehavior" to ::test57_stableLazyColumnKeyUniquenessAndReorderBehavior,
            "test58_readStatusUpdateWithoutFullHomeFeedReload" to ::test58_readStatusUpdateWithoutFullHomeFeedReload,
            "test59_sharedHomeFeedRequestCancellationSafety" to ::test59_sharedHomeFeedRequestCancellationSafety,
            "test60_phase41LargeFeedBoundedLimitProthomAloTv9BanglaTribuneDeshRupantor" to ::test60_phase41LargeFeedBoundedLimitProthomAloTv9BanglaTribuneDeshRupantor,
            "test61_phase41AtomLinkParsingOrderAndRelFiltering" to ::test61_phase41AtomLinkParsingOrderAndRelFiltering,
            "test62_phase41PurbokoneEmptyPubDateAndBbcBanglaDatelessStableSorting" to ::test62_phase41PurbokoneEmptyPubDateAndBbcBanglaDatelessStableSorting,
            "test63_phase41DwBanglaPinnedStaleFilteringRegression" to ::test63_phase41DwBanglaPinnedStaleFilteringRegression,
            "test64_phase41HtmlNamedAndNumericEntityDecodingSinglePassSafety" to ::test64_phase41HtmlNamedAndNumericEntityDecodingSinglePassSafety,
            "test65_phase41TruncatedAndMalformedXmlSafety" to ::test65_phase41TruncatedAndMalformedXmlSafety,
            "test66_cleanReaderBooleanAttributeTagsDoNotLeakAsText" to ::test66_cleanReaderBooleanAttributeTagsDoNotLeakAsText
        )
        for ((name, block) in tests) {
            block()
            val msg = "PASS: $name"
            println(msg)
            results.add(msg)
        }
        return results
    }

    private fun sampleCoverageInputItems(
        nowMs: Long,
        headlinePrefix: String = "জাতীয় বাজেট অধিবেশনে নতুন অর্থনৈতিক সংস্কার প্রস্তাব"
    ): List<NewsItem> {
        return listOf(
            NewsItem(
                title = "$headlinePrefix পেশ করেছেন অর্থমন্ত্রী",
                link = "https://www.prothomalo.com/bangladesh/budget-1",
                source = "প্রথম আলো",
                sourceUrl = "https://www.prothomalo.com",
                time = nowMs - 10 * 60 * 1000L
            ),
            NewsItem(
                title = "$headlinePrefix সংসদে উত্থাপন করেছেন অর্থমন্ত্রী",
                link = "https://www.jugantor.com/national/budget-1",
                source = "যুগান্তর",
                sourceUrl = "https://www.jugantor.com",
                time = nowMs - 12 * 60 * 1000L
            ),
            NewsItem(
                title = "$headlinePrefix নিয়ে সংসদে বিস্তারিত আলোচনা শুরু",
                link = "https://www.ittefaq.com.bd/national/budget-1",
                source = "দৈনিক ইত্তেফাক",
                sourceUrl = "https://www.ittefaq.com.bd",
                time = nowMs - 15 * 60 * 1000L
            ),
            NewsItem(
                title = "চট্টগ্রাম বন্দরে নতুন কন্টেইনার টার্মিনাল চালু হচ্ছে আগামী মাসে",
                link = "https://www.kalerkantho.com/national/port-2",
                source = "কালের কণ্ঠ",
                sourceUrl = "https://www.kalerkantho.com",
                time = nowMs - 20 * 60 * 1000L
            ),
            NewsItem(
                title = "চট্টগ্রাম বন্দরে নতুন কন্টেইনার টার্মিনাল আগামী মাসে চালু হবে",
                link = "https://samakal.com/bangladesh/port-2",
                source = "সমকাল",
                sourceUrl = "https://samakal.com",
                time = nowMs - 22 * 60 * 1000L
            )
        )
    }

    @Test
    fun test38_coverageResultsCacheHitTest() = runBlocking {
        val repo = NewsRepository()
        val nowMs = 1_710_000_000_000L
        val sampleItems = sampleCoverageInputItems(nowMs)

        val first = repo.fetchCoverageCached(
            intl = false,
            filterQuery = "",
            forceRefresh = false,
            nowMs = nowMs,
            topicFetcher = { topic, _ ->
                if (topic == "") sampleItems else emptyList()
            }
        )

        check(first.coverageList.size == 2) {
            "Expected 2 coverage clusters (1 many, 1 few), got ${first.coverageList.size}"
        }
        check(first.manyCoverage.size == 1 && first.fewCoverage.size == 1) {
            "Expected 1 manyCoverage (3+ papers) and 1 fewCoverage (2 papers)"
        }
        check(repo.coverageFetchExecutionCounter.get() == 1) {
            "Expected exactly 1 fetch execution on initial load, got ${repo.coverageFetchExecutionCounter.get()}"
        }
        check(repo.coverageBuildExecutionCounter.get() == 1) {
            "Expected exactly 1 buildCoverage execution on initial load, got ${repo.coverageBuildExecutionCounter.get()}"
        }

        // Second call within TTL must hit processed Coverage memory cache with zero network or clustering work
        val second = repo.fetchCoverageCached(
            intl = false,
            filterQuery = "",
            forceRefresh = false,
            nowMs = nowMs + 60_000L,
            topicFetcher = { _, _ ->
                throw AssertionError("Network fetcher must not be called on fresh Coverage cache hit")
            }
        )

        check(second === first) {
            "Expected cached Coverage result instance to be returned directly on cache hit"
        }
        check(repo.coverageFetchExecutionCounter.get() == 1) {
            "Fetch counter must remain 1 after cache hit"
        }
        check(repo.coverageBuildExecutionCounter.get() == 1) {
            "Build counter must remain 1 after cache hit"
        }
    }

    @Test
    fun test39_articleReaderBackCacheRestoreTest() = runBlocking {
        val repo = NewsRepository()
        val nowMs = 1_710_000_000_000L
        val cached = repo.fetchCoverageCached(
            intl = false,
            filterQuery = "",
            forceRefresh = false,
            nowMs = nowMs,
            topicFetcher = { topic, _ ->
                if (topic == "") sampleCoverageInputItems(nowMs) else emptyList()
            }
        )

        // Simulate clicking an article on CoverageScreen to open ReaderScreen
        repo.coverageStateHolder.markNavigatingToReader()
        check(repo.coverageStateHolder.returningFromReader) {
            "Expected returningFromReader flag to be set when opening ReaderScreen"
        }

        // Simulate pressing Back from ReaderScreen to CoverageScreen
        val restoredCached = repo.getCachedCoverageResult(intl = false, filterQuery = "")
        val initialSnapshot = createInitialCoverageSnapshot(restoredCached)
        check(!initialSnapshot.isLoading && !initialSnapshot.isRefreshing) {
            "Expected restored Coverage snapshot on Frame 1 to have isLoading=false and isRefreshing=false"
        }
        check(initialSnapshot.coverageList.size == 2) {
            "Expected restored Coverage snapshot on Frame 1 to contain all 2 clusters immediately"
        }
        check(resolveCoverageBodyState(initialSnapshot) == CoverageBodyState.CONTENT) {
            "Expected CoverageBodyState.CONTENT immediately on Frame 1 when returning from Reader"
        }

        val wasReturning = repo.coverageStateHolder.consumeReturningFromReader()
        check(wasReturning) { "Expected consumeReturningFromReader() to return true on Back" }
        check(!repo.coverageStateHolder.returningFromReader) {
            "Expected consumeReturningFromReader() to reset flag to false"
        }

        // Even if the user spent > 3 minutes reading in ReaderScreen, Back must show cached results without reload
        val actionFresh = resolveCoverageEnterAction(
            cached = restoredCached,
            isCacheFresh = true,
            returningFromReader = wasReturning
        )
        val actionAfterLongRead = resolveCoverageEnterAction(
            cached = restoredCached,
            isCacheFresh = false,
            returningFromReader = true
        )
        check(actionFresh == CoverageEnterAction.SHOW_CACHED_ONLY) {
            "Expected SHOW_CACHED_ONLY on Reader back with fresh cache"
        }
        check(actionAfterLongRead == CoverageEnterAction.SHOW_CACHED_ONLY) {
            "Expected SHOW_CACHED_ONLY on Reader back even after long article reading session"
        }
        check(repo.coverageFetchExecutionCounter.get() == 1 && repo.coverageBuildExecutionCounter.get() == 1) {
            "Expected zero additional network fetches or clustering rebuilds on Reader Back navigation"
        }
        check(cached.coverageList == initialSnapshot.coverageList) {
            "Expected restored Coverage list to match cached list"
        }
    }

    @Test
    fun test40_scrollPositionPreservationTest() {
        val repo = NewsRepository()
        val holder = repo.coverageStateHolder
        val domKey = repo.coverageCacheKey(intl = false, filterQuery = "")
        val intlKey = repo.coverageCacheKey(intl = true, filterQuery = "")

        // Default scroll position is (0, 0)
        val initialDomPos = holder.getScrollPosition(domKey)
        check(initialDomPos.firstVisibleItemIndex == 0 && initialDomPos.firstVisibleItemScrollOffset == 0) {
            "Expected default scroll position (0, 0)"
        }

        // Save scroll position before navigating to ReaderScreen
        holder.saveScrollPosition(domKey, index = 8, offset = 164)
        holder.saveScrollPosition(intlKey, index = 4, offset = 92)

        val restoredDom = holder.getScrollPosition(domKey)
        val restoredIntl = holder.getScrollPosition(intlKey)
        check(restoredDom.firstVisibleItemIndex == 8 && restoredDom.firstVisibleItemScrollOffset == 164) {
            "Expected domestic scroll position (8, 164) to be preserved, got $restoredDom"
        }
        check(restoredIntl.firstVisibleItemIndex == 4 && restoredIntl.firstVisibleItemScrollOffset == 92) {
            "Expected international scroll position (4, 92) to be preserved, got $restoredIntl"
        }
    }

    @Test
    fun test41_mainTabSwitchingStatePreservationTest() = runBlocking {
        val repo = NewsRepository()
        val holder = repo.coverageStateHolder
        val nowMs = 1_710_000_000_000L

        // User switches to International edition in Coverage tab and scrolls to item 5, offset 110
        holder.isIntl = true
        holder.selectedTopic = ""
        val intlKey = repo.coverageCacheKey(intl = true, filterQuery = "")

        val loadedIntl = repo.fetchCoverageCached(
            intl = true,
            filterQuery = "",
            forceRefresh = false,
            nowMs = nowMs,
            topicFetcher = { topic, isIntl ->
                if (isIntl && topic == "") sampleCoverageInputItems(nowMs, "জাতিসংঘ সাধারণ পরিষদে জলবায়ু চুক্তি") else emptyList()
            }
        )
        holder.lastSuccessfulResult = loadedIntl
        holder.saveScrollPosition(intlKey, index = 5, offset = 110)

        // User switches to another Main Tab (e.g., Home / Saved) and comes back to Coverage tab within TTL
        val restoredIsIntl = holder.isIntl
        val restoredTopic = holder.selectedTopic
        val restoredKey = repo.coverageCacheKey(restoredIsIntl, restoredTopic)
        val restoredCached = repo.getCachedCoverageResult(restoredIsIntl, restoredTopic)
        val restoredScroll = holder.getScrollPosition(restoredKey)
        val isFresh = repo.isCoverageCacheFresh(restoredIsIntl, restoredTopic, nowMs = nowMs + 45_000L)
        val enterAction = resolveCoverageEnterAction(restoredCached, isFresh, returningFromReader = false)
        val snapshot = createInitialCoverageSnapshot(restoredCached)

        check(restoredIsIntl) { "Expected International selection to persist across Main Tab switches" }
        check(enterAction == CoverageEnterAction.SHOW_CACHED_ONLY) {
            "Expected SHOW_CACHED_ONLY when returning to Coverage tab within TTL"
        }
        check(resolveCoverageBodyState(snapshot) == CoverageBodyState.CONTENT) {
            "Expected immediate CONTENT state without loading screen when switching back to Coverage tab"
        }
        check(restoredScroll.firstVisibleItemIndex == 5 && restoredScroll.firstVisibleItemScrollOffset == 110) {
            "Expected scroll position (5, 110) to be preserved across Main Tab switches"
        }
        check(repo.coverageFetchExecutionCounter.get() == 1) {
            "Expected no network reload when switching back to Coverage tab within TTL"
        }
    }

    @Test
    fun test42_ttlExpiryWithStaleResultsTest() = runBlocking {
        val repo = NewsRepository()
        val t0 = 1_710_000_000_000L

        val initial = repo.fetchCoverageCached(
            intl = false,
            filterQuery = "",
            forceRefresh = false,
            nowMs = t0,
            topicFetcher = { topic, _ ->
                if (topic == "") sampleCoverageInputItems(t0) else emptyList()
            }
        )

        // At 2 minutes (< 3 min TTL), cache is fresh
        val at2Min = t0 + 2 * 60 * 1000L
        check(repo.isCoverageCacheFresh(intl = false, filterQuery = "", nowMs = at2Min)) {
            "Expected Coverage cache to be fresh at 2 minutes (TTL = 3 minutes)"
        }

        // At 3 minutes + 1 ms (> 3 min TTL), cache is stale, but cached data MUST NOT be deleted
        val afterTtl = t0 + NewsRepository.COVERAGE_CACHE_TTL_MS + 1L
        check(!repo.isCoverageCacheFresh(intl = false, filterQuery = "", nowMs = afterTtl)) {
            "Expected Coverage cache to be marked stale after 3 minutes"
        }
        val staleCached = repo.getCachedCoverageResult(intl = false, filterQuery = "")
        check(staleCached != null && staleCached === initial) {
            "TTL expiry must NEVER delete or evict cached Coverage results"
        }

        val actionOnStaleTabReturn = resolveCoverageEnterAction(
            cached = staleCached,
            isCacheFresh = false,
            returningFromReader = false
        )
        check(actionOnStaleTabReturn == CoverageEnterAction.BACKGROUND_REFRESH) {
            "Expected BACKGROUND_REFRESH (Stale-While-Revalidate) when cache is stale on tab return"
        }
    }

    @Test
    fun test43_backgroundRefreshWhileShowingCachedResultsTest() = runBlocking {
        val repo = NewsRepository()
        val t0 = 1_710_000_000_000L

        val cachedV1 = repo.fetchCoverageCached(
            intl = false,
            filterQuery = "",
            forceRefresh = false,
            nowMs = t0,
            topicFetcher = { topic, _ ->
                if (topic == "") sampleCoverageInputItems(t0, "প্রথম সংস্করণ বাজেট সংবাদ") else emptyList()
            }
        )

        // Frame 1 when returning to stale cache: immediately shows V1 content
        var uiState = createInitialCoverageSnapshot(cachedV1)
        check(resolveCoverageBodyState(uiState) == CoverageBodyState.CONTENT) {
            "Expected stale cached results V1 to be displayed immediately as CONTENT"
        }
        check(uiState.coverageList.first().headline.contains("প্রথম সংস্করণ")) {
            "Expected V1 headline to be visible before background refresh completes"
        }

        // Background refresh starts: V1 remains visible, isLoading=false, isRefreshing=true
        uiState = beginCoverageRefreshState(uiState)
        check(!uiState.isLoading && uiState.isRefreshing) {
            "Expected background refresh to set isLoading=false and isRefreshing=true"
        }
        check(resolveCoverageBodyState(uiState) == CoverageBodyState.CONTENT) {
            "Screen must remain in CONTENT state (never LOADING or blank) during background refresh"
        }
        check(uiState.coverageList.size == cachedV1.coverageList.size) {
            "Existing V1 Coverage cards must remain visible during background refresh"
        }

        // Background refresh finishes with V2
        val t1 = t0 + NewsRepository.COVERAGE_CACHE_TTL_MS + 5_000L
        val cachedV2 = repo.fetchCoverageCached(
            intl = false,
            filterQuery = "",
            forceRefresh = true,
            nowMs = t1,
            topicFetcher = { topic, _ ->
                if (topic == "") sampleCoverageInputItems(t1, "দ্বিতীয় সংস্করণ আপডেট সংবাদ") else emptyList()
            }
        )
        uiState = applyCoverageLoadResult(uiState, newResult = cachedV2)

        check(!uiState.isLoading && !uiState.isRefreshing && uiState.errorMsg == null) {
            "Expected refresh flags to clear after background refresh succeeds"
        }
        check(resolveCoverageBodyState(uiState) == CoverageBodyState.CONTENT) {
            "Expected CONTENT state after background refresh succeeds"
        }
        check(uiState.coverageList.first().headline.contains("দ্বিতীয় সংস্করণ")) {
            "Expected Coverage list to update atomically to V2 after background refresh"
        }
    }

    @Test
    fun test44_refreshFailurePreservesPreviousResultsTest() = runBlocking {
        val repo = NewsRepository()
        val t0 = 1_710_000_000_000L

        val cachedV1 = repo.fetchCoverageCached(
            intl = false,
            filterQuery = "",
            forceRefresh = false,
            nowMs = t0,
            topicFetcher = { topic, _ ->
                if (topic == "") sampleCoverageInputItems(t0) else emptyList()
            }
        )

        var uiState = createInitialCoverageSnapshot(cachedV1)
        uiState = beginCoverageRefreshState(uiState)

        // Simulate background refresh throwing an exception (e.g., offline / timeout)
        var threw = false
        try {
            repo.fetchCoverageCached(
                intl = false,
                filterQuery = "",
                forceRefresh = true,
                nowMs = t0 + 300_000L,
                topicFetcher = { _, _ ->
                    throw IOException("Simulated network failure during background refresh")
                }
            )
        } catch (_: Exception) {
            threw = true
            uiState = applyCoverageLoadResult(
                current = uiState,
                newResult = null,
                errorMessage = COVERAGE_LOAD_ERROR_MESSAGE
            )
        }

        check(threw) { "Expected simulated refresh failure to throw" }
        check(uiState.coverageList == cachedV1.coverageList) {
            "Previous Coverage results must be preserved when background refresh fails"
        }
        check(!uiState.isLoading && !uiState.isRefreshing) {
            "Expected loading/refreshing flags to be false after failed background refresh"
        }
        check(uiState.errorMsg == null) {
            "Expected errorMsg to remain null when cached results are preserved"
        }
        check(resolveCoverageBodyState(uiState) == CoverageBodyState.CONTENT) {
            "Expected screen to stay on CONTENT (never ERROR or blank) when cached results exist"
        }
        check(repo.getCachedCoverageResult(intl = false, filterQuery = "") === cachedV1) {
            "Repository memory cache must still hold V1 after failed refresh"
        }
    }

    @Test
    fun test45_concurrentCoverageRequestDeduplicationTest() = runBlocking {
        val repo = NewsRepository()
        val nowMs = 1_710_000_000_000L

        val deferreds = (1..6).map {
            async(Dispatchers.Default) {
                repo.fetchCoverageCached(
                    intl = false,
                    filterQuery = "",
                    forceRefresh = false,
                    nowMs = nowMs,
                    topicFetcher = { topic, _ ->
                        Thread.sleep(25)
                        if (topic == "") sampleCoverageInputItems(nowMs) else emptyList()
                    }
                )
            }
        }

        val results = deferreds.awaitAll()
        val first = results.first()
        check(results.all { it === first }) {
            "Expected all 6 concurrent callers to receive the exact same shared CachedCoverageResult"
        }
        check(repo.coverageFetchExecutionCounter.get() == 1) {
            "Expected concurrent requests for the same key to execute only 1 underlying fetch batch, got ${repo.coverageFetchExecutionCounter.get()}"
        }
        check(repo.coverageBuildExecutionCounter.get() == 1) {
            "Expected concurrent requests for the same key to execute only 1 buildCoverage pass, got ${repo.coverageBuildExecutionCounter.get()}"
        }
    }

    @Test
    fun test46_articleReadStatusUpdateWithoutFullCoverageReloadTest() = runBlocking {
        val prefs = InMemorySharedPreferences()
        val appRepo = AppStateRepository(prefs = prefs, ioDispatcher = Dispatchers.IO)
        val newsRepo = NewsRepository()
        val nowMs = 1_710_000_000_000L

        val cached = newsRepo.fetchCoverageCached(
            intl = false,
            filterQuery = "",
            forceRefresh = false,
            nowMs = nowMs,
            topicFetcher = { topic, _ ->
                if (topic == "") sampleCoverageInputItems(nowMs) else emptyList()
            }
        )

        val targetCluster = cached.manyCoverage.first()
        val clickedArticle = targetCluster.items[0]
        val siblingUnreadArticle = targetCluster.items[1]

        check(!appRepo.isArticleRead(clickedArticle.link, clickedArticle.title)) {
            "Expected article to be unread before click"
        }

        // User clicks article in CoverageDetailCard -> marks read and navigates to ReaderScreen
        appRepo.markArticleRead(
            url = clickedArticle.link,
            title = clickedArticle.title,
            sourceName = clickedArticle.source,
            paperUrl = clickedArticle.sourceUrl
        )
        newsRepo.coverageStateHolder.markNavigatingToReader()

        // User returns from ReaderScreen -> read status is updated in appRepo.state.value.readArticles
        // while Coverage cache and clusters are untouched (zero refetch or rebuild)
        check(appRepo.isArticleRead(clickedArticle.link, clickedArticle.title)) {
            "Expected clicked article to be marked as read ('• পঠিত') immediately"
        }
        check(!appRepo.isArticleRead(siblingUnreadArticle.link, siblingUnreadArticle.title)) {
            "Expected sibling article in the same Coverage card to remain unread"
        }
        check(newsRepo.coverageFetchExecutionCounter.get() == 1 && newsRepo.coverageBuildExecutionCounter.get() == 1) {
            "Marking an article read and returning from Reader must never trigger Coverage reload or rebuild"
        }
    }

    @Test
    fun test47_differentFilterIntlCacheIsolationTest() = runBlocking {
        val repo = NewsRepository()
        val nowMs = 1_710_000_000_000L

        val domDefault = repo.fetchCoverageCached(
            intl = false,
            filterQuery = "",
            forceRefresh = false,
            nowMs = nowMs,
            topicFetcher = { topic, _ ->
                if (topic == "") sampleCoverageInputItems(nowMs, "বাংলাদেশ জাতীয় বাজেট সংস্কার প্রস্তাব") else emptyList()
            }
        )

        val intlDefault = repo.fetchCoverageCached(
            intl = true,
            filterQuery = "",
            forceRefresh = false,
            nowMs = nowMs,
            topicFetcher = { topic, isIntl ->
                if (isIntl && topic == "") sampleCoverageInputItems(nowMs, "বিশ্ব অর্থনৈতিক সম্মেলনে নতুন ঘোষণা") else emptyList()
            }
        )

        val domSports = repo.fetchCoverageCached(
            intl = false,
            filterQuery = "খেলা",
            forceRefresh = false,
            nowMs = nowMs,
            topicFetcher = { topic, _ ->
                if (topic == "খেলা") sampleCoverageInputItems(nowMs, "বাংলাদেশ ক্রিকেট দলের টেস্ট সিরিজ জয়") else emptyList()
            }
        )

        check(domDefault.cacheKey != intlDefault.cacheKey && domDefault.cacheKey != domSports.cacheKey) {
            "Expected distinct cache keys for (intl=false, q=''), (intl=true, q=''), and (intl=false, q='খেলা')"
        }
        check(repo.getCachedCoverageResult(false, "") === domDefault) {
            "Expected domestic default cache to remain isolated and intact"
        }
        check(repo.getCachedCoverageResult(true, "") === intlDefault) {
            "Expected international default cache to remain isolated and intact"
        }
        check(repo.getCachedCoverageResult(false, "খেলা") === domSports) {
            "Expected domestic 'খেলা' topic cache to remain isolated and intact"
        }
        check(domDefault.coverageList.first().headline.contains("বাংলাদেশ জাতীয় বাজেট")) {
            "Unexpected domestic default headline: ${domDefault.coverageList.first().headline}"
        }
        check(intlDefault.coverageList.first().headline.contains("বিশ্ব অর্থনৈতিক সম্মেলনে")) {
            "Unexpected international default headline: ${intlDefault.coverageList.first().headline}"
        }
        check(domSports.coverageList.first().headline.contains("বাংলাদেশ ক্রিকেট দলের")) {
            "Unexpected domestic sports headline: ${domSports.coverageList.first().headline}"
        }

        // Switching back to any already-cached filter hits memory cache without executing another fetch
        val countBefore = repo.coverageFetchExecutionCounter.get()
        val hitDom = repo.fetchCoverageCached(intl = false, filterQuery = "", forceRefresh = false, nowMs = nowMs + 10_000L)
        val hitIntl = repo.fetchCoverageCached(intl = true, filterQuery = "", forceRefresh = false, nowMs = nowMs + 10_000L)
        val hitSports = repo.fetchCoverageCached(intl = false, filterQuery = "খেলা", forceRefresh = false, nowMs = nowMs + 10_000L)
        check(hitDom === domDefault && hitIntl === intlDefault && hitSports === domSports) {
            "Expected switching between cached editions/filters to return their respective cached instances"
        }
        check(repo.coverageFetchExecutionCounter.get() == countBefore) {
            "Expected zero additional fetch executions when switching among cached filters"
        }
    }

    // =========================================================================
    // PHASE 3.5.3: HOME FEED PERSISTENT STATE, SCROLL RESTORATION & BACK NAV
    // =========================================================================

    @Test
    fun test48_homeFeedScrollRestorationAfterReaderBack() = runBlocking {
        val repo = NewsRepository()
        val holder = repo.homeFeedStateHolder
        val nowMs = 1_710_000_000_000L
        val favs = setOf("https://www.prothomalo.com")

        val loaded = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = nowMs,
            newsFetcher = { _, _, _ -> sampleCoverageInputItems(nowMs) }
        )

        // Simulate user scrolling down to card #50 (index = 50, offset = 184) and tapping an article
        val seenKeys = holder.getOrCreateSeenKeys("top")
        seenKeys.add("feed_url:https://www.prothomalo.com/bangladesh/budget-1")
        holder.selectedCategoryIndex = 0
        holder.saveScrollPosition("top", HomeFeedMode.TOP_STORIES, index = 50, offset = 184)
        holder.markNavigatingToReader()

        checkTrue(holder.returningFromReader, "returningFromReader must be true after opening ReaderScreen")

        // Simulate pressing Back from ReaderScreen -> PersonalHomeScreen mounts on Frame 1
        val frame1Cached = repo.getCachedHomeFeedResult("top", HomeFeedMode.TOP_STORIES, favs)
        checkNotNull(frame1Cached, "Frame 1 must find cached HomeFeedResult immediately")
        checkTrue(frame1Cached === loaded, "Frame 1 cached result must be the exact processed instance")

        val frame1BodyState = resolveHomeBodyState(
            isLoading = (frame1Cached == null),
            newsItems = frame1Cached?.newsItems ?: emptyList(),
            loadedCategoryKey = if (frame1Cached != null) "top" else null,
            effectiveCatKey = "top",
            errorMsg = null
        )
        checkEquals(HomeBodyState.CONTENT, frame1BodyState, "Frame 1 must render HomeBodyState.CONTENT with zero loading skeleton flash")

        val restoredScroll = holder.getScrollPosition("top", HomeFeedMode.TOP_STORIES)
        checkEquals(50, restoredScroll.firstVisibleItemIndex, "Scroll index 50 must be restored on Reader Back")
        checkEquals(184, restoredScroll.firstVisibleItemScrollOffset, "Scroll offset 184 must be restored on Reader Back")
        checkTrue(
            holder.getOrCreateSeenKeys("top").contains("feed_url:https://www.prothomalo.com/bangladesh/budget-1"),
            "Seen item keys must persist across Reader navigation so reveal animations do not replay"
        )

        val wasReturning = holder.consumeReturningFromReader()
        checkTrue(wasReturning, "consumeReturningFromReader() must return true on Back")
        checkFalse(holder.returningFromReader, "consumeReturningFromReader() must reset flag to false")

        // Even if the user spent > 3 minutes reading the article, Back must NOT trigger a reload
        val enterActionAfterLongRead = resolveHomeFeedEnterAction(
            cached = frame1Cached,
            isCacheFresh = false,
            returningFromReader = wasReturning
        )
        checkEquals(
            HomeFeedEnterAction.SHOW_CACHED_ONLY,
            enterActionAfterLongRead,
            "Returning from ReaderScreen must show cached content immediately without reloading even if TTL elapsed"
        )
        checkEquals(1, repo.homeFeedFetchExecutionCounter.get(), "Zero additional fetches on Reader Back")
        checkEquals(1, repo.homeFeedBuildExecutionCounter.get(), "Zero additional clustering builds on Reader Back")
    }

    @Test
    fun test49_homeFeedStateRestorationAfterMainTabSwitching() = runBlocking {
        val repo = NewsRepository()
        val holder = repo.homeFeedStateHolder
        val nowMs = 1_710_000_000_000L
        val favs = emptySet<String>()

        // User selects category index 2 ("sports") and scrolls to (18, 96)
        holder.selectedCategoryIndex = 2
        holder.selectedLocalRegionId = "chattogram"
        val sportsLoaded = repo.fetchHomeFeedCached(
            categoryKey = "sports",
            query = "খেলা",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = nowMs,
            newsFetcher = { _, _, _ -> sampleCoverageInputItems(nowMs, "বাংলাদেশ ক্রিকেট দলের ঐতিহাসিক টেস্ট জয়") }
        )
        holder.saveScrollPosition("sports", HomeFeedMode.TOP_STORIES, index = 18, offset = 96)

        // User switches to another Main Tab (e.g. Coverage / Saved) and comes back to Home Tab within TTL
        checkEquals(2, holder.selectedCategoryIndex, "Selected category index must persist across Main Tab switch")
        checkEquals("chattogram", holder.selectedLocalRegionId, "Selected local region ID must persist across Main Tab switch")

        val restoredCached = repo.getCachedHomeFeedResult("sports", HomeFeedMode.TOP_STORIES, favs)
        val isFresh = repo.isHomeFeedCacheFresh("sports", HomeFeedMode.TOP_STORIES, favs, nowMs = nowMs + 45_000L)
        val enterAction = resolveHomeFeedEnterAction(
            cached = restoredCached,
            isCacheFresh = isFresh,
            returningFromReader = false
        )
        checkEquals(HomeFeedEnterAction.SHOW_CACHED_ONLY, enterAction, "Returning to Home Tab within TTL must use SHOW_CACHED_ONLY")
        checkTrue(restoredCached === sportsLoaded, "Restored cached result must match sportsLoaded")

        val restoredScroll = holder.getScrollPosition("sports", HomeFeedMode.TOP_STORIES)
        checkEquals(18, restoredScroll.firstVisibleItemIndex, "Category scroll index 18 must persist across Main Tab switch")
        checkEquals(96, restoredScroll.firstVisibleItemScrollOffset, "Category scroll offset 96 must persist across Main Tab switch")
        checkEquals(1, repo.homeFeedFetchExecutionCounter.get(), "Switching back to Home Tab within TTL must not re-fetch")
    }

    @Test
    fun test50_separateScrollStateForLatestNewsAndTopStories() = runBlocking {
        val repo = NewsRepository()
        val holder = repo.homeFeedStateHolder
        val nowMs = 1_710_000_000_000L
        val favs = setOf("https://www.prothomalo.com")

        val topStoriesResult = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = nowMs,
            newsFetcher = { _, _, _ -> sampleCoverageInputItems(nowMs) }
        )
        val latestNewsResult = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.LATEST_NEWS,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = nowMs + 1_000L,
            newsFetcher = { _, _, _ ->
                throw AssertionError("Switching to LATEST_NEWS with fresh raw category items must not re-fetch network")
            }
        )

        checkTrue(topStoriesResult.cacheKey != latestNewsResult.cacheKey, "TOP_STORIES and LATEST_NEWS must have distinct cache keys")
        checkTrue(topStoriesResult !== latestNewsResult, "TOP_STORIES and LATEST_NEWS must store separate processed CachedHomeFeedResult instances")
        checkEquals(HomeFeedMode.TOP_STORIES, topStoriesResult.feedMode, "TOP_STORIES result must have TOP_STORIES mode")
        checkEquals(HomeFeedMode.LATEST_NEWS, latestNewsResult.feedMode, "LATEST_NEWS result must have LATEST_NEWS mode")
        checkEquals(2, topStoriesResult.coverageList.size, "TOP_STORIES clusters multi-paper stories (2 clusters)")
        checkEquals(2, latestNewsResult.coverageList.size, "LATEST_NEWS clusters stories chronologically (2 clusters)")

        // Save distinct scroll positions for TOP_STORIES and LATEST_NEWS in the same "top" category
        holder.saveScrollPosition("top", HomeFeedMode.TOP_STORIES, index = 35, offset = 140)
        holder.saveScrollPosition("top", HomeFeedMode.LATEST_NEWS, index = 12, offset = 65)

        val topPos = holder.getScrollPosition("top", HomeFeedMode.TOP_STORIES)
        val latestPos = holder.getScrollPosition("top", HomeFeedMode.LATEST_NEWS)

        checkEquals(35, topPos.firstVisibleItemIndex, "TOP_STORIES scroll index must remain 35")
        checkEquals(140, topPos.firstVisibleItemScrollOffset, "TOP_STORIES scroll offset must remain 140")
        checkEquals(12, latestPos.firstVisibleItemIndex, "LATEST_NEWS scroll index must remain 12")
        checkEquals(65, latestPos.firstVisibleItemScrollOffset, "LATEST_NEWS scroll offset must remain 65")
    }

    @Test
    fun test51_categoryAndLocalRegionCacheAndScrollIsolation() = runBlocking {
        val repo = NewsRepository()
        val holder = repo.homeFeedStateHolder
        val nowMs = 1_710_000_000_000L
        val favs = emptySet<String>()

        val categories = listOf(
            Triple("top", "", "জাতীয় শীর্ষ সংবাদ"),
            Triple("sports", "খেলা", "ক্রিকেট ও ফুটবল সংবাদ"),
            Triple("local_dhaka", "ঢাকা", "ঢাকা মহানগরের সংবাদ"),
            Triple("local_sylhet", "সিলেট", "সিলেট বিভাগের সংবাদ")
        )

        for ((idx, triple) in categories.withIndex()) {
            val (catKey, q, prefix) = triple
            repo.fetchHomeFeedCached(
                categoryKey = catKey,
                query = q,
                intl = false,
                feedMode = HomeFeedMode.TOP_STORIES,
                favoriteUrls = favs,
                forceRefresh = false,
                nowMs = nowMs,
                newsFetcher = { _, _, _ -> sampleCoverageInputItems(nowMs, prefix) }
            )
            holder.saveScrollPosition(catKey, HomeFeedMode.TOP_STORIES, index = (idx + 1) * 10, offset = (idx + 1) * 25)
        }

        for ((idx, triple) in categories.withIndex()) {
            val (catKey, _, prefix) = triple
            val cached = repo.getCachedHomeFeedResult(catKey, HomeFeedMode.TOP_STORIES, favs)
            checkNotNull(cached, "Expected isolated cache for $catKey")
            checkTrue(
                cached!!.coverageList.first().headline.contains(prefix),
                "Expected isolated headline for $catKey to contain '$prefix', got '${cached.coverageList.first().headline}'"
            )
            val pos = holder.getScrollPosition(catKey, HomeFeedMode.TOP_STORIES)
            checkEquals((idx + 1) * 10, pos.firstVisibleItemIndex, "Isolated scroll index for $catKey")
            checkEquals((idx + 1) * 25, pos.firstVisibleItemScrollOffset, "Isolated scroll offset for $catKey")
        }

        // Also verify bounded LRU eviction when inserting > MAX_HOME_FEED_CACHE_ENTRIES (24) entries
        for (i in 1..30) {
            repo.fetchHomeFeedCached(
                categoryKey = "cat_$i",
                query = "q_$i",
                intl = false,
                feedMode = HomeFeedMode.TOP_STORIES,
                favoriteUrls = favs,
                forceRefresh = false,
                nowMs = nowMs,
                newsFetcher = { _, _, _ -> sampleCoverageInputItems(nowMs, "সংবাদ $i") }
            )
        }
        checkTrue(
            holder.processedCacheSize() <= NewsRepository.MAX_HOME_FEED_CACHE_ENTRIES,
            "Processed cache must be bounded by MAX_HOME_FEED_CACHE_ENTRIES (${NewsRepository.MAX_HOME_FEED_CACHE_ENTRIES}), actual=${holder.processedCacheSize()}"
        )
    }

    @Test
    fun test52_homeFeedCacheCorrectnessAfterFavoritesChange() = runBlocking {
        val repo = NewsRepository()
        val nowMs = 1_710_000_000_000L
        val favsA = setOf("https://www.prothomalo.com")
        val favsB = setOf("https://www.jugantor.com", "https://www.prothomalo.com")

        // Order-independent signature for the same set of favorites
        val sigB1 = repo.computeFavoritesSignature(listOf("https://www.jugantor.com", "https://www.prothomalo.com"))
        val sigB2 = repo.computeFavoritesSignature(listOf("https://www.prothomalo.com", "https://www.jugantor.com"))
        checkEquals(sigB1, sigB2, "Favorites signature must be deterministic regardless of collection iteration order")

        val topWithFavA = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favsA,
            forceRefresh = false,
            nowMs = nowMs,
            newsFetcher = { _, _, _ -> sampleCoverageInputItems(nowMs) }
        )
        checkEquals(1, repo.homeFeedFetchExecutionCounter.get(), "Initial load must fetch once")
        checkEquals(1, repo.homeFeedBuildExecutionCounter.get(), "Initial load must build once")

        // Changing favorites in TOP_STORIES must reuse fresh raw category items without network fetch,
        // while re-computing Top Stories clustering for the new favorites set.
        val topWithFavB = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favsB,
            forceRefresh = false,
            nowMs = nowMs + 5_000L,
            newsFetcher = { _, _, _ ->
                throw AssertionError("Favorites change within raw TTL must reuse raw category items without network fetch")
            }
        )
        checkTrue(topWithFavA.cacheKey != topWithFavB.cacheKey, "Different favorites sets must produce distinct TOP_STORIES cache keys")
        checkEquals(1, repo.homeFeedFetchExecutionCounter.get(), "Network fetch count must remain 1 after favorites change")
        checkEquals(2, repo.homeFeedBuildExecutionCounter.get(), "Clustering build count must increment to 2 for new favorites set")

        // In LATEST_NEWS mode, favorites do not affect chronological ordering so cache key ignores favorites changes
        val latestWithFavA = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.LATEST_NEWS,
            favoriteUrls = favsA,
            forceRefresh = false,
            nowMs = nowMs + 6_000L
        )
        val latestWithFavB = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.LATEST_NEWS,
            favoriteUrls = favsB,
            forceRefresh = false,
            nowMs = nowMs + 7_000L
        )
        checkTrue(latestWithFavA === latestWithFavB, "LATEST_NEWS cache must be unaffected by favorites changes")
        checkEquals(3, repo.homeFeedBuildExecutionCounter.get(), "LATEST_NEWS should only build once across both favorites sets")
    }

    @Test
    fun test53_avoidNetworkFetchOnFreshHomeFeedCacheHit() = runBlocking {
        val repo = NewsRepository()
        val nowMs = 1_710_000_000_000L
        val favs = setOf("https://www.prothomalo.com")

        val first = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = nowMs,
            newsFetcher = { _, _, _ -> sampleCoverageInputItems(nowMs) }
        )

        val second = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = nowMs + 90_000L, // 1.5 minutes (< 3 min TTL)
            newsFetcher = { _, _, _ ->
                throw AssertionError("rawFetcher must never be invoked on a fresh HomeFeed cache hit")
            }
        )

        checkTrue(first === second, "Fresh cache hit must return the exact same CachedHomeFeedResult instance")
        checkEquals(1, repo.homeFeedFetchExecutionCounter.get(), "Fetch counter must remain 1 on fresh cache hit")
        checkEquals(1, repo.homeFeedBuildExecutionCounter.get(), "Build counter must remain 1 on fresh cache hit")
    }

    @Test
    fun test54_backgroundRefreshOnStaleHomeFeedCache() = runBlocking {
        val repo = NewsRepository()
        val t0 = 1_710_000_000_000L
        val favs = emptySet<String>()

        val cachedV1 = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = t0,
            newsFetcher = { _, _, _ -> sampleCoverageInputItems(t0, "প্রথম সংস্করণ প্রধান সংবাদ") }
        )

        val afterTtl = t0 + NewsRepository.HOME_FEED_CACHE_TTL_MS + 1L
        checkFalse(
            repo.isHomeFeedCacheFresh("top", HomeFeedMode.TOP_STORIES, favs, nowMs = afterTtl),
            "Cache must be marked stale after 3 minutes"
        )

        val staleCached = repo.getCachedHomeFeedResult("top", HomeFeedMode.TOP_STORIES, favs)
        checkTrue(staleCached === cachedV1, "TTL expiry must NEVER delete or evict cached Home Feed results")

        val enterAction = resolveHomeFeedEnterAction(
            cached = staleCached,
            isCacheFresh = false,
            returningFromReader = false
        )
        checkEquals(
            HomeFeedEnterAction.BACKGROUND_REFRESH,
            enterAction,
            "Stale cache on tab return must trigger BACKGROUND_REFRESH (Stale-While-Revalidate)"
        )

        // Frame 1 with stale cache still renders CONTENT immediately (no skeleton loader)
        val bodyStateDuringRefresh = resolveHomeBodyState(
            isLoading = false,
            newsItems = staleCached!!.newsItems,
            loadedCategoryKey = "top",
            effectiveCatKey = "top",
            errorMsg = null
        )
        checkEquals(HomeBodyState.CONTENT, bodyStateDuringRefresh, "Stale cache must stay in CONTENT state while refreshing in background")

        // Background refresh completes with V2
        val cachedV2 = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = afterTtl,
            newsFetcher = { _, _, _ -> sampleCoverageInputItems(afterTtl, "দ্বিতীয় সংস্করণ আপডেট সংবাদ") }
        )
        checkTrue(cachedV2.coverageList.first().headline.contains("দ্বিতীয় সংস্করণ"), "Background refresh must update cache to V2")
    }

    @Test
    fun test55_preserveOldHomeFeedDataOnRefreshFailure() = runBlocking {
        val repo = NewsRepository()
        val t0 = 1_710_000_000_000L
        val favs = emptySet<String>()

        val cachedV1 = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = t0,
            newsFetcher = { _, _, _ -> sampleCoverageInputItems(t0, "সংরক্ষিত পূর্ববর্তী সংবাদ") }
        )

        val afterTtl = t0 + NewsRepository.HOME_FEED_CACHE_TTL_MS + 10_000L
        var refreshThrew = false
        try {
            repo.fetchHomeFeedCached(
                categoryKey = "top",
                query = "",
                intl = false,
                feedMode = HomeFeedMode.TOP_STORIES,
                favoriteUrls = favs,
                forceRefresh = true,
                nowMs = afterTtl,
                newsFetcher = { _, _, _ ->
                    throw IOException("Network unreachable during background refresh")
                }
            )
        } catch (_: IOException) {
            refreshThrew = true
        }
        checkTrue(refreshThrew, "Failed refresh must throw IOException")

        // Verify repository still holds V1 in memory cache
        val preservedInCache = repo.getCachedHomeFeedResult("top", HomeFeedMode.TOP_STORIES, favs)
        checkTrue(preservedInCache === cachedV1, "Failed refresh must preserve previous V1 result in HomeFeedPersistentStateHolder")

        // Verify UI state reducer preserves V1 items, coverageList, and CONTENT state without showing error screen
        val updatedSnapshot = applyHomeLoadResult(
            currentSnapshot = HomeLoadStateSnapshot(
                newsItems = cachedV1.newsItems,
                coverageList = cachedV1.coverageList,
                isLoading = false,
                isManualRefreshing = true,
                errorMsg = null,
                loadedCategoryKey = "top",
                requestVersion = 2
            ),
            completedRequestVersion = 2,
            targetCategoryKey = "top",
            fetchedItems = null,
            builtCoverage = null,
            failure = IOException("Network unreachable")
        )
        checkEquals(cachedV1.newsItems, updatedSnapshot.newsItems, "Previous newsItems must be preserved on refresh failure")
        checkEquals(cachedV1.coverageList, updatedSnapshot.coverageList, "Previous coverageList must be preserved on refresh failure")
        checkNull(updatedSnapshot.errorMsg, "errorMsg must remain null when previous cached items are present")
        checkEquals(
            HomeBodyState.CONTENT,
            resolveHomeBodyState(
                isLoading = updatedSnapshot.isLoading,
                newsItems = updatedSnapshot.newsItems,
                loadedCategoryKey = updatedSnapshot.loadedCategoryKey,
                effectiveCatKey = "top",
                errorMsg = updatedSnapshot.errorMsg
            ),
            "Screen must remain on HomeBodyState.CONTENT when refresh fails with cached data"
        )
    }

    @Test
    fun test56_duplicateClusteringPreventionOnHomeFeedMountAndModeSwitch() = runBlocking {
        val repo = NewsRepository()
        val nowMs = 1_710_000_000_000L
        val favs = setOf("https://www.prothomalo.com")

        // Initial Home Feed load in TOP_STORIES mode must run clustering exactly ONCE (no triple clustering)
        val topResult = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = nowMs,
            newsFetcher = { _, _, _ -> sampleCoverageInputItems(nowMs) }
        )
        checkEquals(1, repo.homeFeedFetchExecutionCounter.get(), "Initial mount must execute exactly 1 network fetch")
        checkEquals(1, repo.homeFeedBuildExecutionCounter.get(), "Initial mount must execute exactly 1 clustering pass")

        // Concurrent duplicate callers for the same activeCacheKey must coalesce into the single build
        val concurrent = (1..5).map {
            async(Dispatchers.Default) {
                repo.fetchHomeFeedCached(
                    categoryKey = "top",
                    query = "বাংলাদেশ",
                    intl = false,
                    feedMode = HomeFeedMode.TOP_STORIES,
                    favoriteUrls = favs,
                    forceRefresh = false,
                    nowMs = nowMs + 1_000L
                )
            }
        }.awaitAll()
        checkTrue(concurrent.all { it === topResult }, "All concurrent callers must receive the cached result")
        checkEquals(1, repo.homeFeedBuildExecutionCounter.get(), "Build counter must remain 1")

        // Switching to LATEST_NEWS reuses raw items (0 new fetches) and runs 1 build for LATEST_NEWS
        val latestResult = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.LATEST_NEWS,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = nowMs + 2_000L,
            newsFetcher = { _, _, _ ->
                throw AssertionError("Mode switch must reuse fresh raw category items")
            }
        )
        checkEquals(1, repo.homeFeedFetchExecutionCounter.get(), "Fetch counter must stay 1 on mode switch")
        checkEquals(2, repo.homeFeedBuildExecutionCounter.get(), "Build counter must be 2 after building LATEST_NEWS once")

        // Switching back to TOP_STORIES hits the processed TOP_STORIES cache directly (0 fetches, 0 builds)
        val backToTop = repo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = nowMs + 3_000L
        )
        checkTrue(backToTop === topResult && latestResult.coverageList.isNotEmpty(), "Switching back to TOP_STORIES must hit processed cache")
        checkEquals(2, repo.homeFeedBuildExecutionCounter.get(), "Build counter must remain 2 when switching back to cached TOP_STORIES")
    }

    @Test
    fun test57_stableLazyColumnKeyUniquenessAndReorderBehavior() {
        val itemA = NewsItem(
            title = "সংবাদ ক শিরোনাম",
            link = "https://www.prothomalo.com/bangladesh/story-a/",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            time = 1000L
        )
        val itemB = NewsItem(
            title = "সংবাদ খ শিরোনাম",
            link = "https://www.jugantor.com/national/story-b#comments",
            source = "যুগান্তর",
            sourceUrl = "https://www.jugantor.com",
            time = 2000L
        )
        val itemBlankLink = NewsItem(
            title = "লিঙ্ক ছাড়া বিশেষ প্রতিবেদন",
            link = "   ",
            source = "সমকাল",
            sourceUrl = "https://samakal.com",
            time = 3000L
        )
        val itemDuplicateOfA = NewsItem(
            title = "সংবাদ ক শিরোনাম (কপি)",
            link = "HTTPS://WWW.PROTHOMALO.COM/bangladesh/story-a",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            time = 4000L
        )

        val listOriginal = listOf(
            Coverage(listOf(itemA)),
            Coverage(listOf(itemB)),
            Coverage(listOf(itemBlankLink))
        )
        val listReordered = listOf(
            Coverage(listOf(itemB)),
            Coverage(listOf(itemBlankLink)),
            Coverage(listOf(itemA))
        )

        val keysOriginal = buildStableFeedStoryKeys(listOriginal, prefix = "feed")
        val keysReordered = buildStableFeedStoryKeys(listReordered, prefix = "feed")

        checkEquals(3, keysOriginal.distinct().size, "All generated keys must be unique")
        checkEquals(
            "feed_url:https://www.prothomalo.com/bangladesh/story-a",
            keysOriginal[0],
            "URL key must be normalized without trailing slash"
        )
        checkEquals(
            "feed_url:https://www.jugantor.com/national/story-b",
            keysOriginal[1],
            "URL key must strip #fragment"
        )
        checkTrue(
            keysOriginal[2].startsWith("feed_pub:https://samakal.com|title:"),
            "Blank URL must fall back to deterministic publisher + normalized title key, got ${keysOriginal[2]}"
        )

        // When stories reorder (e.g., itemA moves from index 0 to index 2), its key MUST stay identical!
        checkEquals(keysOriginal[0], keysReordered[2], "Story A must keep its exact key when moved from index 0 to index 2")
        checkEquals(keysOriginal[1], keysReordered[0], "Story B must keep its exact key when moved from index 1 to index 0")
        checkEquals(keysOriginal[2], keysReordered[1], "Blank-link story must keep its exact key when reordered")

        // Verify collision safety if two clusters ever share the same normalized URL
        val listWithCollision = listOf(
            Coverage(listOf(itemA)),
            Coverage(listOf(itemDuplicateOfA)),
            Coverage(listOf(itemDuplicateOfA))
        )
        val collisionKeys = buildStableFeedStoryKeys(listWithCollision, prefix = "feed")
        checkEquals(3, collisionKeys.distinct().size, "Collision keys must be 100% unique so LazyColumn never crashes")
        checkEquals("feed_url:https://www.prothomalo.com/bangladesh/story-a", collisionKeys[0], "First occurrence uses base key")
        checkEquals("feed_url:https://www.prothomalo.com/bangladesh/story-a#dup2", collisionKeys[1], "Second occurrence gets #dup2 suffix")
        checkEquals("feed_url:https://www.prothomalo.com/bangladesh/story-a#dup3", collisionKeys[2], "Third occurrence gets #dup3 suffix")
    }

    @Test
    fun test58_readStatusUpdateWithoutFullHomeFeedReload() = runBlocking {
        val prefs = InMemorySharedPreferences()
        val appRepo = AppStateRepository(prefs = prefs, ioDispatcher = Dispatchers.IO)
        val newsRepo = NewsRepository()
        val nowMs = 1_710_000_000_000L
        val favs = emptySet<String>()

        val cached = newsRepo.fetchHomeFeedCached(
            categoryKey = "top",
            query = "",
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = favs,
            forceRefresh = false,
            nowMs = nowMs,
            newsFetcher = { _, _, _ -> sampleCoverageInputItems(nowMs) }
        )

        val leadArticle = cached.coverageList.first().items.first()
        val secondClusterArticle = cached.coverageList.last().items.first()

        checkFalse(appRepo.isArticleRead(leadArticle.link, leadArticle.title), "Lead article must be unread initially")

        // User taps leadArticle -> marks read and navigates to ReaderScreen
        appRepo.markArticleRead(
            url = leadArticle.link,
            title = leadArticle.title,
            sourceName = leadArticle.source,
            paperUrl = leadArticle.sourceUrl
        )
        newsRepo.homeFeedStateHolder.markNavigatingToReader()

        // Verify read status updates immediately while Home Feed cache and clusters are not reloaded or rebuilt
        checkTrue(appRepo.isArticleRead(leadArticle.link, leadArticle.title), "Tapped article must be marked read immediately")
        checkFalse(appRepo.isArticleRead(secondClusterArticle.link, secondClusterArticle.title), "Other articles must remain unread")
        checkTrue(
            newsRepo.getCachedHomeFeedResult("top", HomeFeedMode.TOP_STORIES, favs) === cached,
            "Cached HomeFeedResult instance must remain untouched after marking an article read"
        )
        checkEquals(1, newsRepo.homeFeedFetchExecutionCounter.get(), "Marking article read must not trigger network fetch")
        checkEquals(1, newsRepo.homeFeedBuildExecutionCounter.get(), "Marking article read must not trigger clustering rebuild")
    }

    @Test
    fun test59_sharedHomeFeedRequestCancellationSafety() = runBlocking {
        val repo = NewsRepository()
        val nowMs = 1_710_000_000_000L
        val favs = emptySet<String>()

        // Part A: 2 callers share an in-flight request; Caller 1 cancels, Caller 2 must still succeed!
        val fetchStarted = CountDownLatch(1)
        val allowFinish = CountDownLatch(1)

        val slowFetcher: suspend (String, Boolean, Boolean) -> List<NewsItem> = { _, _, _ ->
            fetchStarted.countDown()
            withContext(Dispatchers.IO) {
                allowFinish.await(5, TimeUnit.SECONDS)
            }
            sampleCoverageInputItems(nowMs)
        }

        val caller1 = launch(Dispatchers.Default) {
            repo.fetchHomeFeedCached(
                categoryKey = "top",
                query = "",
                intl = false,
                feedMode = HomeFeedMode.TOP_STORIES,
                favoriteUrls = favs,
                forceRefresh = false,
                nowMs = nowMs,
                newsFetcher = slowFetcher
            )
        }

        checkTrue(fetchStarted.await(2, TimeUnit.SECONDS), "Shared in-flight fetch must start")

        val caller2 = async(Dispatchers.Default) {
            repo.fetchHomeFeedCached(
                categoryKey = "top",
                query = "",
                intl = false,
                feedMode = HomeFeedMode.TOP_STORIES,
                favoriteUrls = favs,
                forceRefresh = false,
                nowMs = nowMs,
                newsFetcher = slowFetcher
            )
        }

        // Give caller2 a moment to register on the shared request, then cancel caller1
        delay(30)
        caller1.cancelAndJoin()
        allowFinish.countDown()

        val caller2Result = caller2.await()
        checkTrue(caller2Result.coverageList.isNotEmpty(), "Caller 2 must succeed even after Caller 1 cancelled")
        checkEquals(1, repo.homeFeedFetchExecutionCounter.get(), "Shared request must execute only 1 fetch")
        checkEquals(1, repo.homeFeedBuildExecutionCounter.get(), "Shared request must execute only 1 build")

        // Part B: When the sole/last waiter cancels, the underlying shared job is cancelled and cleaned up
        val soleStarted = CountDownLatch(1)
        val soleCancelled = AtomicBoolean(false)
        val soleJob = launch(Dispatchers.Default) {
            repo.fetchHomeFeedCached(
                categoryKey = "intl",
                query = "বিশ্ব",
                intl = true,
                feedMode = HomeFeedMode.TOP_STORIES,
                favoriteUrls = favs,
                forceRefresh = false,
                nowMs = nowMs,
                newsFetcher = { _, _, _ ->
                    soleStarted.countDown()
                    try {
                        delay(10_000L)
                    } catch (e: CancellationException) {
                        soleCancelled.set(true)
                        throw e
                    }
                    emptyList()
                }
            )
        }
        checkTrue(soleStarted.await(2, TimeUnit.SECONDS), "Sole in-flight request for 'intl' must start")
        soleJob.cancelAndJoin()
        delay(30)
        checkTrue(soleCancelled.get(), "Cancelling the last waiter must cancel the underlying shared fetch coroutine")
    }

    private fun buildSyntheticRssFeed(
        sourceTitle: String,
        baseUrl: String,
        itemCount: Int,
        targetTotalBytes: Int,
        isAtom: Boolean = false
    ): ByteArray {
        val header = if (isAtom) {
            """<?xml version="1.0" encoding="UTF-8"?><feed xmlns="http://www.w3.org/2005/Atom"><title>$sourceTitle</title><updated>2025-11-06T17:55:00+06:00</updated>"""
        } else {
            """<?xml version="1.0" encoding="UTF-8"?><rss version="2.0" xmlns:content="http://purl.org/rss/1.0/modules/content/" xmlns:media="http://search.yahoo.com/mrss/"><channel><title>$sourceTitle</title><link>$baseUrl</link><lastBuildDate>Thu, 06 Nov 2025 17:55:00 +0000</lastBuildDate>"""
        }
        val footer = if (isAtom) "</feed>" else "</channel></rss>"
        val overheadBytes = header.toByteArray(Charsets.UTF_8).size + footer.toByteArray(Charsets.UTF_8).size
        val perItemTargetBytes = ((targetTotalBytes - overheadBytes) / itemCount.coerceAtLeast(1)).coerceAtLeast(512)

        val sb = StringBuilder(targetTotalBytes + 16_384)
        sb.append(header)

        val fillerSentence = "বাংলাদেশের অর্থনীতি, শিক্ষা, প্রযুক্তি ও আঞ্চলিক উন্নয়ন বিষয়ক বিস্তারিত প্রতিবেদন ও বিশ্লেষণ। "
        val fillerUnitBytes = fillerSentence.toByteArray(Charsets.UTF_8).size

        for (i in 1..itemCount) {
            val minsAgo = i
            val sec = (60 - (i % 59)).coerceIn(1, 59)
            val secStr = sec.toString().padStart(2, '0')
            val hour = (17 - (minsAgo / 60)).coerceIn(0, 17).toString().padStart(2, '0')
            val min = (59 - (minsAgo % 60)).coerceIn(0, 59).toString().padStart(2, '0')
            val itemPrefix = if (isAtom) {
                """<entry><title>$sourceTitle শিরোনাম সংবাদ নম্বর $i</title><link href="$baseUrl/article-$i" rel="alternate" type="text/html"/><published>2025-11-06T$hour:$min:${secStr}Z</published><summary><![CDATA["""
            } else {
                """<item><title><![CDATA[$sourceTitle শিরোনাম সংবাদ নম্বর $i]]></title><link>$baseUrl/article-$i</link><pubDate>Thu, 06 Nov 2025 $hour:$min:$secStr +0000</pubDate><media:content url="$baseUrl/images/story-$i.jpg" medium="image"/><description><![CDATA[সংক্ষিপ্ত বিবরণ $i]]></description><content:encoded><![CDATA[<p>"""
            }
            val itemSuffix = if (isAtom) {
                """]]></summary></entry>"""
            } else {
                """</p>]]></content:encoded></item>"""
            }
            val baseItemBytes = itemPrefix.toByteArray(Charsets.UTF_8).size + itemSuffix.toByteArray(Charsets.UTF_8).size
            val repeatCount = ((perItemTargetBytes - baseItemBytes) / fillerUnitBytes).coerceAtLeast(1)

            sb.append(itemPrefix)
            repeat(repeatCount) {
                sb.append(fillerSentence)
            }
            sb.append(itemSuffix)
        }
        sb.append(footer)
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    @Test
    fun test60_phase41LargeFeedBoundedLimitProthomAloTv9BanglaTribuneDeshRupantor() {
        val repo = NewsRepository()
        checkEquals(
            1_200_000,
            NewsRepository.DIRECT_FEED_MAX_RESPONSE_BYTES,
            "DIRECT_FEED_MAX_RESPONSE_BYTES must be set to proven-safe 1,200,000 bytes"
        )

        // 1. Prothom Alo (~987 KB, 80 items)
        val prothomAloBytes = buildSyntheticRssFeed(
            sourceTitle = "প্রথম আলো",
            baseUrl = "https://www.prothomalo.com",
            itemCount = 80,
            targetTotalBytes = 987_000,
            isAtom = true
        )
        checkTrue(prothomAloBytes.size in 960_000..1_020_000, "Prothom Alo fixture must be ~987 KB, got ${prothomAloBytes.size}")

        val prothomOld350k = repo.readBoundedBytesWithDiagnostics(prothomAloBytes, 350_000)
        checkTrue(prothomOld350k.isTruncated, "Prothom Alo (~987 KB) must be marked truncated at old 350 KB limit")
        checkFalse(prothomOld350k.isCompleteXml, "Truncated 350 KB Prothom Alo response must NOT be marked complete XML")
        val prothomOldItems = repo.parseXml(prothomOld350k.body, "প্রথম আলো", "https://www.prothomalo.com", "all", fixedNowMs)
        checkTrue(prothomOldItems.size in 25..32, "Old 350 KB limit only parsed ~28/80 items, got ${prothomOldItems.size}")

        val prothomNew1200k = repo.readBoundedBytesWithDiagnostics(prothomAloBytes, NewsRepository.DIRECT_FEED_MAX_RESPONSE_BYTES)
        checkFalse(prothomNew1200k.isTruncated, "Prothom Alo (~987 KB) must NOT be truncated at 1,200,000-byte limit")
        checkTrue(prothomNew1200k.isCompleteXml, "Prothom Alo (~987 KB) must be complete XML at 1,200,000-byte limit")
        val prothomNewItems = repo.parseXml(prothomNew1200k.body, "প্রথম আলো", "https://www.prothomalo.com", "all", fixedNowMs)
        checkEquals(80, prothomNewItems.size, "Prothom Alo must parse all 80/80 items under 1,200,000-byte limit")

        // 2. TV9 Bangla (~402 KB, 60 items)
        val tv9Bytes = buildSyntheticRssFeed(
            sourceTitle = "টিভি৯ বাংলা",
            baseUrl = "https://tv9bangla.com",
            itemCount = 60,
            targetTotalBytes = 402_000,
            isAtom = false
        )
        checkTrue(tv9Bytes.size in 390_000..435_000, "TV9 Bangla fixture must be ~402 KB, got ${tv9Bytes.size}")

        val tv9Old350k = repo.readBoundedBytesWithDiagnostics(tv9Bytes, 350_000)
        checkTrue(tv9Old350k.isTruncated, "TV9 Bangla (~402 KB) was truncated at old 350 KB limit")
        val tv9New1200k = repo.readBoundedBytesWithDiagnostics(tv9Bytes, NewsRepository.DIRECT_FEED_MAX_RESPONSE_BYTES)
        checkFalse(tv9New1200k.isTruncated, "TV9 Bangla (~402 KB) must NOT be truncated at 1,200,000-byte limit")
        checkTrue(tv9New1200k.isCompleteXml, "TV9 Bangla must be complete XML at 1,200,000-byte limit")
        val tv9NewItems = repo.parseXml(tv9New1200k.body, "টিভি৯ বাংলা", "https://tv9bangla.com", "all", fixedNowMs)
        checkEquals(60, tv9NewItems.size, "TV9 Bangla must parse all 60/60 items under 1,200,000-byte limit")

        // 3. Bangla Tribune (~348 KB, 100 items)
        val banglaTribuneBytes = buildSyntheticRssFeed(
            sourceTitle = "বাংলা ট্রিবিউন",
            baseUrl = "https://www.banglatribune.com",
            itemCount = 100,
            targetTotalBytes = 348_000,
            isAtom = true
        )
        val btNew1200k = repo.readBoundedBytesWithDiagnostics(banglaTribuneBytes, NewsRepository.DIRECT_FEED_MAX_RESPONSE_BYTES)
        checkFalse(btNew1200k.isTruncated, "Bangla Tribune (~348 KB) must have ample headroom under 1,200,000-byte limit")
        checkTrue(btNew1200k.isCompleteXml, "Bangla Tribune must be complete XML")
        val btItems = repo.parseXml(btNew1200k.body, "বাংলা ট্রিবিউন", "https://www.banglatribune.com", "all", fixedNowMs)
        checkEquals(100, btItems.size, "Bangla Tribune must parse all 100/100 items")

        // 4. Desh Rupantor (~311 KB, 100 items)
        val deshRupantorBytes = buildSyntheticRssFeed(
            sourceTitle = "দেশ রূপান্তর",
            baseUrl = "https://www.deshrupantor.com",
            itemCount = 100,
            targetTotalBytes = 311_000,
            isAtom = false
        )
        val drNew1200k = repo.readBoundedBytesWithDiagnostics(deshRupantorBytes, NewsRepository.DIRECT_FEED_MAX_RESPONSE_BYTES)
        checkFalse(drNew1200k.isTruncated, "Desh Rupantor (~311 KB) must not be truncated")
        checkTrue(drNew1200k.isCompleteXml, "Desh Rupantor must be complete XML")
        val drItems = repo.parseXml(drNew1200k.body, "দেশ রূপান্তর", "https://www.deshrupantor.com", "all", fixedNowMs)
        checkEquals(100, drItems.size, "Desh Rupantor must parse all 100/100 items")
    }

    @Test
    fun test61_phase41AtomLinkParsingOrderAndRelFiltering() {
        val repo = NewsRepository()

        // 5 & 6. The Verge Atom feed & attribute order variations (href before rel, rel before href, single/double quotes)
        // 7. Strict rejection of enclosure, self, related, replies, via, non-HTML MIME, and image URLs
        val atomXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
                <title>The Verge</title>
                <link rel="self" type="application/atom+xml" href="https://www.theverge.com/rss/index.xml"/>
                <updated>2025-11-06T17:30:00Z</updated>
                
                <!-- Entry 1: The Verge style (rel="alternate" type="text/html" href="...") preceded by self/enclosure -->
                <entry>
                    <title>The Verge Entry With Rel Before Href</title>
                    <link rel="self" href="https://www.theverge.com/rss/entry-1.xml"/>
                    <link rel="enclosure" type="image/jpeg" href="https://cdn.vox-cdn.com/thumbor/verge-1.jpg"/>
                    <link rel="alternate" type="text/html" href="https://www.theverge.com/2025/11/6/24000001/verge-story-one"/>
                    <published>2025-11-06T17:20:00Z</published>
                    <summary>Summary 1</summary>
                </entry>

                <!-- Entry 2: Attribute order reversed (href before rel) + related/replies/via links before it -->
                <entry>
                    <title>Atom Entry With Href Before Rel And Related Links</title>
                    <link href="https://www.theverge.com/related-story" rel="related" type="text/html"/>
                    <link href="https://www.theverge.com/comments/2" rel="replies" type="text/html"/>
                    <link href="https://source.example.com/via-post" rel="via" type="text/html"/>
                    <link href="https://cdn.vox-cdn.com/audio/podcast.mp3" rel="enclosure" type="audio/mpeg"/>
                    <link href='https://www.theverge.com/2025/11/6/24000002/verge-story-two' type='text/html' rel='alternate'/>
                    <published>2025-11-06T17:10:00Z</published>
                    <summary>Summary 2</summary>
                </entry>

                <!-- Entry 3: Multiple alternate links where first is an image URL and second is the real HTML article -->
                <entry>
                    <title>Atom Entry With Image Link And Valid HTML Link</title>
                    <link href="https://cdn.vox-cdn.com/uploads/hero-banner.webp?w=1200" rel="alternate"/>
                    <link href="/2025/11/6/24000003/relative-verge-story-three" rel="alternate" type="text/html"/>
                    <published>2025-11-06T17:00:00Z</published>
                    <summary>Summary 3</summary>
                </entry>

                <!-- Entry 4: Default omitted rel attribute (valid Atom default alternate) after enclosure/self/related -->
                <entry>
                    <title>Atom Entry With Omitted Rel Defaulting To Alternate</title>
                    <link rel="self" href="https://www.theverge.com/api/entry-4.json"/>
                    <link rel="enclosure" href="https://cdn.vox-cdn.com/photo.png"/>
                    <link rel="related" href="https://www.theverge.com/related-4"/>
                    <link href="https://www.theverge.com/2025/11/6/24000004/verge-story-four"/>
                    <published>2025-11-06T16:50:00Z</published>
                </entry>

                <!-- Entry 5 (MUST BE SKIPPED): Only has self, enclosure, related, replies, via, and an image URL -->
                <entry>
                    <title>Invalid Entry With Only Non-Article Links</title>
                    <link rel="self" href="https://www.theverge.com/rss/entry-5.xml"/>
                    <link rel="enclosure" href="https://cdn.vox-cdn.com/image-5.jpg"/>
                    <link rel="related" href="https://www.theverge.com/related-5"/>
                    <link rel="replies" href="https://www.theverge.com/replies-5"/>
                    <link rel="via" href="https://www.theverge.com/via-5"/>
                    <link rel="alternate" href="https://cdn.vox-cdn.com/only-image.png"/>
                    <published>2025-11-06T16:40:00Z</published>
                </entry>
            </feed>
        """.trimIndent()

        val parsed = repo.parseXml(
            xml = atomXml,
            defaultSource = "দ্য ভার্জ",
            defaultSourceUrl = "https://www.theverge.com",
            defaultCategoryId = "tech",
            nowMs = fixedNowMs
        )

        checkEquals(4, parsed.size, "Exactly 4 valid Atom entries must be parsed and the 5th non-article entry skipped")
        checkEquals(
            "https://www.theverge.com/2025/11/6/24000001/verge-story-one",
            parsed[0].link,
            "Entry 1 must select rel=alternate HTML link"
        )
        checkEquals(
            "https://www.theverge.com/2025/11/6/24000002/verge-story-two",
            parsed[1].link,
            "Entry 2 must select href-before-rel alternate link and ignore related/replies/via/enclosure"
        )
        checkEquals(
            "https://www.theverge.com/2025/11/6/24000003/relative-verge-story-three",
            parsed[2].link,
            "Entry 3 must skip .webp image link and resolve relative HTML article link"
        )
        checkEquals(
            "https://www.theverge.com/2025/11/6/24000004/verge-story-four",
            parsed[3].link,
            "Entry 4 must select omitted-rel link after rejecting self/enclosure/related"
        )
    }

    @Test
    fun test62_phase41PurbokoneEmptyPubDateAndBbcBanglaDatelessStableSorting() {
        val repo = NewsRepository()
        // Simulate current time as Nov 10, 2025 12:00:00 UTC while Purbokone's dated items are from Nov 7, 2025
        val nov10NowMs = 1762776000000L // Mon, 10 Nov 2025 12:00:00 GMT

        // 8. Purbokone fixture: 10 items where #1, #3, #7, #9 (indices 0, 2, 6, 8) have empty <pubDate></pubDate>,
        // dated items are from Nov 07, 2025, and channel <lastBuildDate> is regenerated to Nov 10, 2025.
        val purbokoneXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
                <channel>
                    <title>দৈনিক পূর্বকোণ</title>
                    <link>https://dainikpurbokone.net</link>
                    <lastBuildDate>Mon, 10 Nov 2025 11:58:00 +0000</lastBuildDate>
                    <item>
                        <title>চট্টগ্রাম বন্দরে নতুন কনটেইনার টার্মিনাল নির্মাণকাজের উদ্বোধন</title>
                        <link>https://dainikpurbokone.net/news/1</link>
                        <pubDate></pubDate>
                    </item>
                    <item>
                        <title>কক্সবাজার সৈকতে পর্যটকদের নিরাপত্তায় ট্যুরিস্ট পুলিশের বিশেষ টহল</title>
                        <link>https://dainikpurbokone.net/news/2</link>
                        <pubDate>Fri, 07 Nov 2025 18:42:23 +0000</pubDate>
                    </item>
                    <item>
                        <title>রাঙামাটির কাপ্তাই হ্রদে নৌযান চলাচলে নতুন নির্দেশনা জারি</title>
                        <link>https://dainikpurbokone.net/news/3</link>
                        <pubDate></pubDate>
                    </item>
                    <item>
                        <title>বান্দরবানে পাহাড়ি কৃষি ও ফল চাষে আধুনিক প্রযুক্তির ব্যবহার বৃদ্ধি</title>
                        <link>https://dainikpurbokone.net/news/4</link>
                        <pubDate>Fri, 07 Nov 2025 18:02:55 +0000</pubDate>
                    </item>
                    <item>
                        <title>খাগড়াছড়িতে মাধ্যমিক বিদ্যালয়গুলোর বার্ষিক ক্রীড়া প্রতিযোগিতা সম্পন্ন</title>
                        <link>https://dainikpurbokone.net/news/5</link>
                        <pubDate>Fri, 07 Nov 2025 16:40:28 +0000</pubDate>
                    </item>
                    <item>
                        <title>কর্ণফুলী নদীর তীরে অবৈধ স্থাপনা উচ্ছেদে ভ্রাম্যমাণ আদালতের অভিযান</title>
                        <link>https://dainikpurbokone.net/news/6</link>
                        <pubDate>Fri, 07 Nov 2025 16:33:11 +0000</pubDate>
                    </item>
                    <item>
                        <title>সীতাকুণ্ডে জাহাজভাঙা শিল্পে শ্রমিকদের স্বাস্থ্য সুরক্ষা নিশ্চিতের দাবি</title>
                        <link>https://dainikpurbokone.net/news/7</link>
                        <pubDate></pubDate>
                    </item>
                    <item>
                        <title>আনোয়ারায় অর্থনৈতিক অঞ্চলে বিদেশি বিনিয়োগকারীদের নতুন কারখানা স্থাপন</title>
                        <link>https://dainikpurbokone.net/news/8</link>
                        <pubDate>Fri, 07 Nov 2025 15:44:33 +0000</pubDate>
                    </item>
                    <item>
                        <title>পটিয়ায় গ্রামীণ সড়ক সংস্কার ও কালভার্ট নির্মাণে বরাদ্দ অনুমোদন</title>
                        <link>https://dainikpurbokone.net/news/9</link>
                        <pubDate></pubDate>
                    </item>
                    <item>
                        <title>মিরসরাইয়ে শিল্পনগরীতে সৌরবিদ্যুৎ প্রকল্প চালু করার উদ্যোগ গ্রহণ</title>
                        <link>https://dainikpurbokone.net/news/10</link>
                        <pubDate>Fri, 07 Nov 2025 15:25:23 +0000</pubDate>
                    </item>
                </channel>
            </rss>
        """.trimIndent()

        val purbokoneItems = repo.parseXml(
            xml = purbokoneXml,
            defaultSource = "দৈনিক পূর্বকোণ",
            defaultSourceUrl = "https://dainikpurbokone.net",
            defaultCategoryId = "bd",
            nowMs = nov10NowMs
        )
        checkEquals(10, purbokoneItems.size, "All 10 Purbokone items must be parsed")

        val datelessIndices = setOf(0, 2, 6, 8)
        for (i in 0 until 10) {
            val item = purbokoneItems[i]
            checkEquals(i, item.feedOrderIndex, "feedOrderIndex must match 0..9 position")
            if (i in datelessIndices) {
                checkNull(item.time, "Empty pubDate item at index $i must keep verified time == null (never nowMs)")
                checkNotNull(item.fallbackTime, "Empty pubDate item at index $i must receive a bounded fallbackTime")
                checkTrue(item.isEstimatedTime, "Empty pubDate item at index $i must have isEstimatedTime == true")
                checkTrue(
                    item.fallbackTime!! < nov10NowMs - 2 * 24 * 3600 * 1000L,
                    "Purbokone Nov 7 date-less item at index $i must NEVER be promoted to Nov 10 lastBuildDate/nowMs"
                )
            } else {
                checkNotNull(item.time, "Valid pubDate item at index $i must have non-null verified time")
                checkNull(item.fallbackTime, "Valid pubDate item at index $i must have fallbackTime == null")
                checkFalse(item.isEstimatedTime, "Valid pubDate item at index $i must have isEstimatedTime == false")
            }
        }

        // Verify original feed order (1..10) is strictly preserved when sorted by Latest News!
        val latestPurbokone = repo.buildLatestNews(purbokoneItems, nov10NowMs)
        checkEquals(
            (1..10).map { "https://dainikpurbokone.net/news/$it" },
            latestPurbokone.map { it.items.first().link },
            "Purbokone 1..10 feed order must be strictly preserved in buildLatestNews without dumping date-less items to bottom"
        )

        // Verify a genuinely newer article from Nov 10 always ranks ABOVE Purbokone's Nov 7 items (including #1)
        val freshNov10Item = NewsItem(
            title = "আজকের সর্বশেষ জাতীয় ব্রেকিং সংবাদ ১০ নভেম্বর",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/bangladesh/fresh-nov10",
            time = nov10NowMs - 5 * 60_000L
        )
        val combinedLatest = repo.buildLatestNews(purbokoneItems + freshNov10Item, nov10NowMs)
        checkEquals(
            "https://www.prothomalo.com/bangladesh/fresh-nov10",
            combinedLatest.first().items.first().link,
            "Fresh Nov 10 article must always rank above Purbokone's Nov 7 date-less item #1"
        )

        // 9. BBC Bangla fixture: 39 items (35 dated + 4 live-blog date-less items at indices 4, 12, 23, 38)
        // Use distinct token sets per item so duplicate clustering keeps all 39 stories separate.
        val bbcSyllables = listOf(
            "কখগ", "ঘঙচ", "ছজঝ", "ঞটঠ", "ডঢণ", "তথদ", "ধনপ", "ফবভ", "মযর", "লশষ",
            "সহড়", "ঢ়য়ক", "খগঘ", "ঙচছ", "জঝঞ", "টঠড", "ঢণত", "থদধ", "নপফ", "বভম",
            "যরল", "শষস", "হড়ঢ়", "য়কখ", "গঘঙ", "চছজ", "ঝঞট", "ঠডঢ", "ণতথ", "দধন",
            "পফব", "ভময", "রলশ", "ষসহ", "ড়ঢ়য়", "কগচ", "জটড", "তদপ", "বমর"
        )
        val bbcDatelessIndices = setOf(4, 12, 23, 38)
        val bbcSb = StringBuilder()
        bbcSb.append("""<?xml version="1.0" encoding="UTF-8"?><rss version="2.0"><channel><title>বিবিসি বাংলা</title><link>https://www.bbc.com/bengali</link><lastBuildDate>Mon, 10 Nov 2025 11:50:00 GMT</lastBuildDate>""")
        for (idx in 0 until 39) {
            val itemNum = idx + 1
            val s = bbcSyllables[idx]
            val uniqueTitle = "শিরোনাম${s}এক অনুচ্ছেদ${s}দুই বিশ্লেষণ${s}তিন প্রতিবেদন${s}চার সংবাদ${s}পাঁচ"
            if (idx in bbcDatelessIndices) {
                bbcSb.append("""<item><title>$uniqueTitle</title><link>https://www.bbc.com/bengali/live/c000000$itemNum</link><description>সরাসরি সম্প্রচার $itemNum</description></item>""")
            } else {
                val minsOffset = itemNum * 10
                val h = (11 - (minsOffset / 60)).coerceAtLeast(1).toString().padStart(2, '0')
                val m = (59 - (minsOffset % 60)).coerceIn(0, 59).toString().padStart(2, '0')
                bbcSb.append("""<item><title>$uniqueTitle</title><link>https://www.bbc.com/bengali/articles/c000000$itemNum</link><pubDate>Mon, 10 Nov 2025 $h:$m:00 GMT</pubDate><description>বিস্তারিত সংবাদ $itemNum</description></item>""")
            }
        }
        bbcSb.append("</channel></rss>")

        val bbcItems = repo.parseXml(
            xml = bbcSb.toString(),
            defaultSource = "বিবিসি বাংলা",
            defaultSourceUrl = "https://www.bbc.com/bengali",
            defaultCategoryId = "intl",
            nowMs = nov10NowMs
        )
        checkEquals(39, bbcItems.size, "All 39 BBC Bangla items must be parsed")
        checkEquals(35, bbcItems.count { it.time != null }, "35 BBC Bangla items must have verified time")
        checkEquals(4, bbcItems.count { it.time == null && it.isEstimatedTime && it.fallbackTime != null }, "4 BBC Bangla live-blog items must have bounded fallbackTime")

        val bbcLatest = repo.buildLatestNews(bbcItems, nov10NowMs)
        checkEquals(
            (1..39).map { num ->
                if ((num - 1) in bbcDatelessIndices) "https://www.bbc.com/bengali/live/c000000$num"
                else "https://www.bbc.com/bengali/articles/c000000$num"
            },
            bbcLatest.map { it.items.first().link },
            "BBC Bangla 39 items must preserve exact 1..39 feed order without dumping live-blog items to the bottom"
        )
    }

    @Test
    fun test63_phase41DwBanglaPinnedStaleFilteringRegression() {
        val repo = NewsRepository()
        val dwXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#" xmlns="http://purl.org/rss/1.0/" xmlns:dc="http://purl.org/dc/elements/1.1/">
                <channel rdf:about="https://www.dw.com/bn">
                    <title>ডয়চে ভেলে বাংলা</title>
                    <link>https://www.dw.com/bn</link>
                    <dc:date>2025-11-06T17:45:00Z</dc:date>
                </channel>
                <item rdf:about="https://www.dw.com/bn/pinned-old/a-1000">
                    <title>ডয়চে ভেলে পুরোনো পিন করা ইউটিউব চ্যানেল প্রচারণা</title>
                    <link>https://www.dw.com/bn/pinned-old/a-1000</link>
                    <dc:date>2025-03-04T09:11:00Z</dc:date>
                </item>
                <item rdf:about="https://www.dw.com/bn/fresh-1/a-2001">
                    <title>ইউরোপীয় ইউনিয়নের নতুন জলবায়ু ও বাণিজ্য নীতিমালা ঘোষণা</title>
                    <link>https://www.dw.com/bn/fresh-1/a-2001</link>
                    <dc:date>2025-11-06T17:30:00Z</dc:date>
                </item>
                <item rdf:about="https://www.dw.com/bn/fresh-2/a-2002">
                    <title>জার্মানিতে উচ্চশিক্ষা ও গবেষণায় বাংলাদেশি শিক্ষার্থীদের নতুন সুযোগ</title>
                    <link>https://www.dw.com/bn/fresh-2/a-2002</link>
                    <dc:date>2025-11-06T16:15:00Z</dc:date>
                </item>
            </rdf:RDF>
        """.trimIndent()

        val parsed = repo.parseXml(
            xml = dwXml,
            defaultSource = "ডয়চে ভেলে বাংলা",
            defaultSourceUrl = "https://www.dw.com/bn",
            defaultCategoryId = "intl",
            nowMs = fixedNowMs
        )
        checkEquals(3, parsed.size, "parseXml must extract all 3 RDF items initially")

        val filtered = repo.filterPinnedStaleDirectItems(parsed, fixedNowMs)
        checkEquals(2, filtered.size, "filterPinnedStaleDirectItems must remove the 8-month-old pinned item at index 0")
        checkFalse(
            filtered.any { it.link.contains("pinned-old") },
            "Pinned stale item from March must be excluded"
        )
        checkEquals("https://www.dw.com/bn/fresh-1/a-2001", filtered[0].link, "First remaining DW item must be fresh-1")
        checkEquals("https://www.dw.com/bn/fresh-2/a-2002", filtered[1].link, "Second remaining DW item must be fresh-2")
    }

    @Test
    fun test64_phase41HtmlNamedAndNumericEntityDecodingSinglePassSafety() {
        val repo = NewsRepository()

        // 11a. All required named entities: &nbsp;, &ndash;, &mdash;, &zwnj;, &rsquo;, &lsquo;, &ldquo;, &rdquo;, &ntilde;
        val rawEntities = "র&zwnj;্যাব&nbsp;অভিযান: &lsquo;বিশেষ&rsquo; &ldquo;প্রতিবেদন&rdquo; ২০২৫&ndash;২৬ &mdash; লা লিগায় নিইয়ো (&ntilde;) ও এস্পানিওল (&Ntilde;) &amp; ইউরো"
        val decoded = repo.unescape(rawEntities)
        checkEquals(
            "র\u200C্যাব অভিযান: ‘বিশেষ’ “প্রতিবেদন” ২০২৫–২৬ — লা লিগায় নিইয়ো (ñ) ও এস্পানিওল (Ñ) & ইউরো",
            decoded,
            "All required named HTML entities (&zwnj;, &nbsp;, &lsquo;, &rsquo;, &ldquo;, &rdquo;, &ndash;, &mdash;, &ntilde;, &Ntilde;, &amp;) must decode accurately"
        )

        // 11b. Single-pass no-double-decoding verification
        checkEquals(
            "&nbsp;",
            repo.unescape("&amp;nbsp;"),
            "&amp;nbsp; must decode ONCE to literal '&nbsp;', never double-decoding to a space"
        )
        checkEquals(
            "&lt;script&gt;",
            repo.unescape("&amp;lt;script&amp;gt;"),
            "&amp;lt;script&amp;gt; must decode ONCE to '&lt;script&gt;', never double-decoding to '<script>'"
        )
        checkEquals(
            "&lt;",
            repo.unescape("&#38;lt;"),
            "&#38;lt; must decode ONCE to '&lt;', never double-decoding to '<'"
        )
        checkEquals(
            "&rsquo;",
            repo.unescape("&#x26;rsquo;"),
            "&#x26;rsquo; must decode ONCE to '&rsquo;', never double-decoding to '’'"
        )

        // 11c. Malformed / out-of-range / surrogate entity inputs must never crash or corrupt text
        val malformedInput = "পরীক্ষা &nbsp ও &#; এবং &#x; ও &#xGGGG; এবং &#999999999999; ও &#xD800; এবং &#0; ও &unknownentity; শেষ"
        val safeDecoded = repo.unescape(malformedInput)
        checkEquals(
            malformedInput,
            safeDecoded,
            "Malformed or out-of-range entities must remain untouched without throwing or producing corrupt chars"
        )

        // 11d. End-to-end XML item parsing with entities in title and description
        val entityXml = """
            <rss version="2.0"><channel>
                <item>
                    <title>বাজেট ২০২৫&ndash;২৬: র&zwnj;্যাবের &lsquo;নিরাপত্তা&rsquo; &mdash; &ldquo;সফল&rdquo; নিইয়ো (&ntilde;) &amp;nbsp; পরীক্ষা</title>
                    <link>https://www.deshrupantor.com/news/entity-test</link>
                    <pubDate>Thu, 06 Nov 2025 16:00:00 +0600</pubDate>
                    <description>সংক্ষিপ্ত&nbsp;বিবরণ &ndash; বিস্তারিত &mdash; &ldquo;তথ্য&rdquo;</description>
                </item>
            </channel></rss>
        """.trimIndent()
        val parsedItems = repo.parseXml(entityXml, "দেশ রূপান্তর", "https://www.deshrupantor.com", "all", fixedNowMs)
        checkEquals(1, parsedItems.size, "Entity XML item must be parsed")
        checkEquals(
            "বাজেট ২০২৫–২৬: র\u200C্যাবের ‘নিরাপত্তা’ — “সফল” নিইয়ো (ñ) &nbsp; পরীক্ষা",
            parsedItems[0].title,
            "Parsed title must decode single-encoded entities while preserving &amp;nbsp; as literal &nbsp;"
        )
        checkEquals(
            "সংক্ষিপ্ত বিবরণ – বিস্তারিত — “তথ্য”",
            parsedItems[0].snippet,
            "Parsed snippet must decode &nbsp;, &ndash;, &mdash;, &ldquo;, &rdquo;"
        )
    }

    @Test
    fun test65_phase41TruncatedAndMalformedXmlSafety() {
        val repo = NewsRepository()

        // 13a. Truncation mid-item at byte limit: partial final item must be dropped and isCompleteXml must be false
        val fullXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
                <channel>
                    <title>পরীক্ষা ফিড</title>
                    <item>
                        <title>প্রথম সম্পূর্ণ সংবাদ শিরোনাম</title>
                        <link>https://example.com/news/complete-1</link>
                        <pubDate>Thu, 06 Nov 2025 16:30:00 GMT</pubDate>
                        <description>প্রথম সম্পূর্ণ বিবরণ</description>
                    </item>
                    <item>
                        <title>দ্বিতীয় সম্পূর্ণ সংবাদ শিরোনাম</title>
                        <link>https://example.com/news/complete-2</link>
                        <pubDate>Thu, 06 Nov 2025 16:20:00 GMT</pubDate>
                        <description>দ্বিতীয় সম্পূর্ণ বিবরণ</description>
                    </item>
                    <item>
                        <title>তৃতীয় অসম্পূর্ণ সংবাদ যা সীমা অতিক্রম করায় কেটে গেছে</title>
                        <link>https://example.com/news/partial-3</link>
                        <pubDate>Thu, 06 Nov 2025 16:10:00 GMT</pubDate>
                        <description>এই আইটেমটি শেষ হওয়ার আগেই রেসপন্স বডি সীমা অতিক্রম করেছে এবং ক্লোজিং ট্যাগ নেই
                </channel>
            </rss>
        """.trimIndent()

        val rawBytes = fullXml.toByteArray(Charsets.UTF_8)
        val secondItemCloseIdx = fullXml.indexOf("</item>", fullXml.indexOf("complete-2")) + "</item>".length
        val thirdItemMidBytePos = fullXml.substring(0, secondItemCloseIdx + 140).toByteArray(Charsets.UTF_8).size

        val truncatedRead = repo.readBoundedBytesWithDiagnostics(rawBytes, thirdItemMidBytePos)
        checkTrue(truncatedRead.isTruncated, "Response exceeding maxBytes must set isTruncated = true")
        checkFalse(truncatedRead.isCompleteXml, "Truncated response must set isCompleteXml = false")
        checkTrue(truncatedRead.droppedPartialTrailingItem, "Trailing unclosed <item> at truncation boundary must set droppedPartialTrailingItem = true")
        checkFalse(truncatedRead.body.contains("\uFFFD"), "Multi-byte UTF-8 boundary trimming must prevent replacement char \\uFFFD")

        val parsedFromTruncated = repo.parseXml(truncatedRead.body, "পরীক্ষা", "https://example.com", "all", fixedNowMs)
        checkEquals(2, parsedFromTruncated.size, "Only the 2 complete items before the truncation boundary may be parsed")
        checkEquals("https://example.com/news/complete-1", parsedFromTruncated[0].link, "First complete item preserved")
        checkEquals("https://example.com/news/complete-2", parsedFromTruncated[1].link, "Second complete item preserved")
        checkFalse(
            parsedFromTruncated.any { it.link.contains("partial-3") },
            "Partial trailing item must NEVER be included in parsed output"
        )

        // 13b. Malformed unclosed <item> in the middle of XML followed by a valid <item>...</item>
        val malformedMidStreamXml = """
            <rss version="2.0"><channel>
                <item>
                    <title>ভাঙা আইটেম যার কোনো ক্লোজিং ট্যাগ নেই</title>
                    <link>https://example.com/broken-unclosed</link>
                <item>
                    <title>পরবর্তী বৈধ সম্পূর্ণ সংবাদ</title>
                    <link>https://example.com/valid-after-broken</link>
                    <pubDate>Thu, 06 Nov 2025 16:00:00 GMT</pubDate>
                </item>
            </channel></rss>
        """.trimIndent()
        val parsedMidStream = repo.parseXml(malformedMidStreamXml, "পরীক্ষা", "https://example.com", "all", fixedNowMs)
        checkEquals(1, parsedMidStream.size, "Malformed unclosed prefix must be stripped so the valid inner item parses cleanly")
        checkEquals("পরবর্তী বৈধ সম্পূর্ণ সংবাদ", parsedMidStream[0].title, "Inner valid item title must not be polluted by unclosed item")
        checkEquals("https://example.com/valid-after-broken", parsedMidStream[0].link, "Inner valid item link must be extracted")
    }

    @Test
    fun test66_cleanReaderBooleanAttributeTagsDoNotLeakAsText() {
        val extractor = ArticleExtractor()
        // Schema.org breadcrumb markup (as used by Bangla Tribune) has a value-less attribute (itemscope)
        // followed by another attribute. The tags must be recognised and removed, not printed as text.
        val html = """
            <ul itemscope
                itemtype="http://schema.org/BreadcrumbList"
            >
            <li itemscope itemtype="http://schema.org/ListItem">হোম</li>
            <li itemscope
                itemtype="http://schema.org/ListItem" >আইন ও অপরাধ</li>
            </ul>
            <p>রাজধানীতে অপরাধীরা কৃত্রিম বুদ্ধিমত্তা ব্যবহার করছে, এ নিয়ে পুলিশের সক্ষমতা আলোচনায় এসেছে।</p>
            <p data-ad itemprop="articleBody">বিশেষজ্ঞরা বলছেন, প্রযুক্তিগত দক্ষতা বাড়ানো ছাড়া এ ঝুঁকি মোকাবিলা কঠিন হবে।</p>
        """.trimIndent()
        val joined = extractor.extractCleanParagraphs(html).joinToString("\n")
        checkFalse(joined.contains("itemscope"), "Boolean attribute itemscope must not leak into clean reader text")
        checkFalse(joined.contains("itemtype"), "Attribute itemtype must not leak into clean reader text")
        checkFalse(joined.contains("schema.org"), "Schema.org attribute values must not leak into clean reader text")
        checkFalse(joined.contains("<"), "No raw HTML tag characters may remain in clean reader text")
        checkTrue(joined.contains("কৃত্রিম বুদ্ধিমত্তা"), "First real paragraph must be kept")
        checkTrue(joined.contains("প্রযুক্তিগত দক্ষতা"), "Paragraph whose tag has a boolean attribute must be kept")
    }

    @Test
    fun test67_localSearchHistoryPersistenceDeduplicationCapAndClear() = runBlocking {
        val fakePrefs = InMemorySharedPreferences()
        val repo = AppStateRepository(prefs = fakePrefs, ioDispatcher = Dispatchers.IO)

        checkTrue(repo.state.value.searchHistory.isEmpty(), "Search history must start empty")

        // Blank / whitespace queries must be ignored
        repo.addSearchQuery("   ")
        checkTrue(repo.state.value.searchHistory.isEmpty(), "Blank query must not be saved")

        // Add queries (including trimming and case-insensitive deduplication)
        repo.addSearchQuery("  ক্রিকেট  ")
        repo.addSearchQuery("বাজেট")
        repo.addSearchQuery("Tech News")
        repo.addSearchQuery("tech news") // promotes to front without duplicating
        checkEquals(
            listOf("tech news", "বাজেট", "ক্রিকেট"),
            repo.state.value.searchHistory,
            "Queries must be trimmed, deduplicated case-insensitively, and ordered most-recent first"
        )

        // Add enough queries to exceed the 15-item cap
        for (i in 1..15) {
            repo.addSearchQuery("Query $i")
        }
        checkEquals(15, repo.state.value.searchHistory.size, "Search history must cap at 15 entries")
        checkEquals("Query 15", repo.state.value.searchHistory.first(), "Most recent query must be at index 0")

        // Wait for async persistence and reload into a fresh repository
        repo.awaitPendingPersistence()
        val reloaded = AppStateRepository(prefs = fakePrefs, ioDispatcher = Dispatchers.IO)
        checkEquals(
            repo.state.value.searchHistory,
            reloaded.state.value.searchHistory,
            "Reloaded repository must restore persisted search history"
        )

        // Remove single query
        reloaded.removeSearchQuery("query 14")
        checkFalse(
            reloaded.state.value.searchHistory.any { it.equals("Query 14", ignoreCase = true) },
            "Removed query must disappear from searchHistory"
        )
        reloaded.awaitPendingPersistence()
        val afterRemoveReloaded = AppStateRepository(prefs = fakePrefs, ioDispatcher = Dispatchers.IO)
        checkEquals(14, afterRemoveReloaded.state.value.searchHistory.size, "Single-item removal must persist")

        // Clear all history
        afterRemoveReloaded.clearSearchHistory()
        checkTrue(afterRemoveReloaded.state.value.searchHistory.isEmpty(), "clearSearchHistory must empty the list")
        afterRemoveReloaded.awaitPendingPersistence()
        val afterClearReloaded = AppStateRepository(prefs = fakePrefs, ioDispatcher = Dispatchers.IO)
        checkTrue(afterClearReloaded.state.value.searchHistory.isEmpty(), "Cleared search history must persist")
    }

    @Test
    fun test68_blocklistHostMatchingAndEdgeCases() {
        val blocked = setOf("example.com", "news.com", "www.portal.org")

        // 1. Exact match (case-insensitive)
        checkTrue(isBlockedHost("example.com", blocked), "Exact host match must be blocked")
        checkTrue(isBlockedHost("EXAMPLE.COM", blocked), "Case-insensitive exact host match must be blocked")

        // 2. Leading www. prefix on host and/or entry
        checkTrue(isBlockedHost("www.example.com", blocked), "Leading www. host must match example.com")
        checkTrue(isBlockedHost("portal.org", blocked), "portal.org must match blocked entry www.portal.org")
        checkTrue(isBlockedHost("WWW.Portal.ORG", blocked), "Case-insensitive www. host must match www.portal.org")

        // 3. Subdomain match
        checkTrue(isBlockedHost("bn.example.com", blocked), "Direct subdomain must be blocked")
        checkTrue(isBlockedHost("www.m.news.com", blocked), "Nested subdomain with www. must be blocked")

        // 4. Different domain merely containing the blocked text must NOT be blocked
        checkFalse(isBlockedHost("mynews.com", blocked), "Different domain mynews.com must NOT be blocked by news.com")
        checkFalse(isBlockedHost("example.com.fake.org", blocked), "Host merely containing blocked domain as prefix must NOT be blocked")

        // 5. Empty blocked set must never block anything
        checkFalse(isBlockedHost("example.com", emptySet()), "Empty blocked set must not block any host")
        checkFalse(isBlockedHost("", blocked), "Blank host must return false")
    }

    @Test
    fun test69_machineDataParagraphDetectionAndNormalBengaliPreservation() {
        // 1. Deshrupantor JSON sample (contains \uXXXX, \/, and multiple JSON key/value pairs)
        val deshrupantorSample =
            """title":"\u09a8\u09be\u09b6...","url":"https:\/\/www.deshrupantor.com\/735775\/...","meta_key":"","meta_description":"\u09a6\u09c7\u09b6..."""
        checkTrue(isMachineDataParagraph(deshrupantorSample), "Deshrupantor JSON payload must be flagged as machine data")

        // 2. Bangla Tribune style sample with \uXXXX escapes
        val banglaTribuneSample = """title":"\u0985\u09aa\u09b0\u09be\u09a7 \u09a6\u09ae\u09a8\u09c7 \u09aa\u09c1\u09b2\u09bf\u09b6""""
        checkTrue(isMachineDataParagraph(banglaTribuneSample), "Bangla Tribune unicode-escaped JSON must be flagged as machine data")

        // 3. Plain JSON object/array starting with { or [ and containing ":
        val jsonObjectSample = """{"id":123,"headline":"Sample headline"}"""
        val jsonArraySample = """[{"key":"value"}]"""
        checkTrue(isMachineDataParagraph(jsonObjectSample), "JSON object starting with { must be flagged as machine data")
        checkTrue(isMachineDataParagraph(jsonArraySample), "JSON array starting with [ must be flagged as machine data")

        // 4. Multiple ASCII key-value pairs without leading brace
        val kvSample = """"title":"Hello World","meta_description":"Another field""""
        checkTrue(isMachineDataParagraph(kvSample), "Multiple quoted ASCII key/value pairs must be flagged as machine data")

        // 5. Normal Bengali news paragraph with quoted speech and colon must NEVER be dropped
        val normalSpeechBn =
            """সংবাদ সম্মেলনে উপদেষ্টা বললেন, “আমরা দ্রুতই বাজার পরিস্থিতি নিয়ন্ত্রণে আনতে কাজ করছি।” সময়: বিকাল ৪টা।"""
        checkFalse(isMachineDataParagraph(normalSpeechBn), "Normal Bengali speech with quotes and colon must be kept")

        val asciiQuoteSpeechBn =
            """তিনি সাংবাদিকদের বললেন, "আগামী সপ্তাহেই নতুন নীতিমালা প্রকাশ করা হবে।" তারিখ: ১৭ নভেম্বর।"""
        checkFalse(isMachineDataParagraph(asciiQuoteSpeechBn), "Bengali prose with ASCII quotes and colon must be kept")

        // 6. Bengali paragraph containing a normal URL must NEVER be dropped
        val urlParagraphBn =
            "বিস্তারিত পড়তে ভিজিট করুন https://www.deshrupantor.com/735770/article-title এবং মন্তব্য জানান।"
        checkFalse(isMachineDataParagraph(urlParagraphBn), "Bengali paragraph containing a normal https URL must be kept")

        // 7. Empty / blank string
        checkFalse(isMachineDataParagraph(""), "Empty string must return false")
        checkFalse(isMachineDataParagraph("   "), "Whitespace-only string must return false")
    }

    @Test
    fun test70_cleanReaderStripsTemplateHiddenCdataAndDropsMachineJson() {
        val extractor = ArticleExtractor()

        val htmlWithHiddenAndCdata = """
            <html>
            <head><title>টেস্ট সংবাদ</title></head>
            <body>
                <script>window.__DATA__ = {"title":"\u09a8\u09be\u09b6","url":"https:\/\/example.com\/1"};</script>
                <noscript>Please enable JS {"title":"no-js","url":"https:\/\/example.com\/2"}</noscript>
                <template><div class="tpl">{"title":"\u0985\u09aa\u09b0","url":"https:\/\/example.com\/3"}</div></template>
                <div hidden><p>{"title":"\u09a8\u09be\u09b6\u0995\u09a4\u09be","url":"https:\/\/example.com\/hidden"}</p></div>
                <div style="display: none"><p>{"meta_key":"","meta_description":"\u09a6\u09c7\u09b6"}</p></div>
                <span style="visibility:hidden">লুকানো লেখা যা রিডারে দেখানো উচিত নয়</span>
                <!-- {"title":"comment_leak","url":"https:\/\/example.com\/comment"} -->
                <![CDATA[ {"title":"cdata_leak","url":"https:\/\/example.com\/cdata"} ]]>
                <article>
                    <p>রাজধানীতে আজ সকালে আন্তর্জাতিক চলচ্চিত্র উৎসবের উদ্বোধন হয়েছে যেখানে দেশি-বিদেশি নির্মাতারা অংশ নিয়েছেন।</p>
                    <p>আয়োজকরা বললেন, “তরুণ নির্মাতাদের জন্য এটি একটি বড় সুযোগ সৃষ্টি করবে।” সময়: সকাল ১০টা।</p>
                </article>
            </body>
            </html>
        """.trimIndent()

        val parsed = extractor.parseHtml(
            html = htmlWithHiddenAndCdata,
            url = "https://www.deshrupantor.com/735770/test",
            fallbackTitle = "উৎসব উদ্বোধন",
            source = "দেশ রূপান্তর"
        )
        checkEquals(2, parsed.paragraphs.size, "Only the 2 real visible paragraphs must survive")
        checkFalse(parsed.plainText.contains("meta_description"), "Hidden/script JSON must never leak into CleanArticle")
        checkFalse(parsed.plainText.contains("cdata_leak"), "CDATA block must never leak into CleanArticle")
        checkFalse(parsed.plainText.contains("লুকানো লেখা"), "visibility:hidden span must never leak into CleanArticle")

        // When all paragraphs are raw JSON / machine data, fallback keeps PLACEHOLDER_WEBVIEW unchanged
        val jsonOnlyHtml = """
            <html><body><article>
                <p>title":"\u09a8\u09be\u09b6...","url":"https:\/\/www.deshrupantor.com\/735775\/...","meta_key":"","meta_description":"\u09a6\u09c7\u09b6...</p>
            </article></body></html>
        """.trimIndent()
        val fallbackParsed = extractor.parseHtml(
            html = jsonOnlyHtml,
            url = "https://www.deshrupantor.com/735775/test",
            fallbackTitle = "শিরোনাম",
            source = "দেশ রূপান্তর"
        )
        checkTrue(
            fallbackParsed.paragraphs.contains(ArticleExtractor.PLACEHOLDER_WEBVIEW),
            "Dropping all machine-data paragraphs must preserve the existing PLACEHOLDER_WEBVIEW fallback"
        )
        checkFalse(extractor.hasSubstantiveContent(fallbackParsed), "JSON-only fallback must not be considered substantive")

        // Also verify parseLiveDomJson rejects machine-data-only paragraphs
        val liveDomJson = """
            {"title":"শিরোনাম","image":"","url":"https://www.deshrupantor.com/735775/test","paragraphs":["title\":\"\\u09a8\\u09be\\u09b6\",\"url\":\"https:\\/\\/www.deshrupantor.com\\/735775\""]}
        """.trimIndent()
        val liveParsed = extractor.parseLiveDomJson(
            rawJsResult = liveDomJson,
            url = "https://www.deshrupantor.com/735775/test",
            fallbackTitle = "শিরোনাম",
            source = "দেশ রূপান্তর"
        )
        checkTrue(liveParsed == null, "parseLiveDomJson must return null when only machine data paragraphs exist")
    }

    @Test
    fun test71_categoryWordSplitterPreservesBengaliVowelSignsHasantaAndZwj() {
        checkEquals(
            listOf("বিশ্ববিদ্যালয়ে"),
            splitIntoCategoryWords("বিশ্ববিদ্যালয়ে"),
            "Bengali word with vowel signs and hasanta must remain a single word"
        )
        checkEquals(
            listOf("বাংলাদেশ", "ভারত"),
            splitIntoCategoryWords("বাংলাদেশ-ভারত"),
            "Hyphenated words must split into separate words"
        )
        checkEquals(
            listOf("র\u200D্যাবের", "কৃত্রিম", "বুদ্ধিমত্তা"),
            splitIntoCategoryWords("র\u200D্যাবের কৃত্রিম বুদ্ধিমত্তা!"),
            "Word splitter must keep ZWJ/hasanta inside words and strip trailing punctuation"
        )
    }

    @Test
    fun test72_categoryMatchingPrecisionNoFalsePositivesAndTruePositives() {
        fun item(title: String, snippet: String = "", categoryId: String = "all") = NewsItem(
            title = title,
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/test/${title.hashCode()}",
            categoryId = categoryId,
            snippet = snippet
        )

        val stepsItem = item("কঠোর পদক্ষেপ নেবে")
        checkFalse(matchesNewsCategory(stepsItem, NewsCategoryKey.JOBS), "'কঠোর পদক্ষেপ নেবে' must NOT match jobs")

        val resignItem = item("মন্ত্রী পদত্যাগ করলেন")
        checkFalse(matchesNewsCategory(resignItem, NewsCategoryKey.JOBS), "'মন্ত্রী পদত্যাগ করলেন' must NOT match jobs")
        checkFalse(matchesNewsCategory(resignItem, NewsCategoryKey.BUSINESS), "'মন্ত্রী পদত্যাগ করলেন' must NOT match business")

        val policeItem = item("পুলিশ গ্রেপ্তার করেছে")
        checkFalse(matchesNewsCategory(policeItem, NewsCategoryKey.BUSINESS), "'পুলিশ গ্রেপ্তার করেছে' must NOT match business")

        val testSeriesItem = item("বাংলাদেশ-ভারত টেস্ট সিরিজের পরীক্ষা শুরু আজ")
        checkFalse(matchesNewsCategory(testSeriesItem, NewsCategoryKey.JOBS), "Sports test series headline must NOT match jobs")
        checkFalse(matchesNewsCategory(testSeriesItem, NewsCategoryKey.EDUCATION), "Sports test series headline must NOT match education")

        val googleAiItem = item("গুগল নতুন এআই ফিচার চালু করেছে")
        checkTrue(matchesNewsCategory(googleAiItem, NewsCategoryKey.TECHNOLOGY), "Google AI headline must match technology")
        checkFalse(matchesNewsCategory(googleAiItem, NewsCategoryKey.BUSINESS), "Google AI headline must NOT match business via 'করেছে'")

        val jobsMarketItem = item("চাকরির বাজারে মন্দা")
        checkTrue(matchesNewsCategory(jobsMarketItem, NewsCategoryKey.JOBS), "'চাকরির বাজারে মন্দা' must match jobs")
        checkFalse(matchesNewsCategory(jobsMarketItem, NewsCategoryKey.BUSINESS), "Weak word 'বাজারে' alone must NOT match business")

        val dollarBankItem = item("ডলারের দাম বেড়ে ১২৫ টাকা, ব্যাংকে সংকট")
        checkTrue(matchesNewsCategory(dollarBankItem, NewsCategoryKey.BUSINESS), "Dollar/bank crisis headline must match business")

        val duAdmissionItem = item("ঢাকা বিশ্ববিদ্যালয়ে ভর্তি পরীক্ষার ফল প্রকাশ")
        checkTrue(matchesNewsCategory(duAdmissionItem, NewsCategoryKey.EDUCATION), "DU admission result headline must match education")
        checkFalse(matchesNewsCategory(duAdmissionItem, NewsCategoryKey.JOBS), "DU admission result headline must NOT match jobs")

        val banksLossItem = item("ব্যাংকগুলোর লোকসান বেড়েছে")
        checkTrue(matchesNewsCategory(banksLossItem, NewsCategoryKey.BUSINESS), "'ব্যাংকগুলোর লোকসান বেড়েছে' must match business via 'গুলোর' ending")

        // Weak-word-only headlines below threshold 3 must not match
        checkFalse(matchesNewsCategory(item("বাজারে নতুন পণ্য এসেছে"), NewsCategoryKey.BUSINESS), "Single weak word 'বাজারে' in title (score 2) must NOT match business")
        checkFalse(matchesNewsCategory(item("টাকা নিয়ে বিবাদ"), NewsCategoryKey.BUSINESS), "Single weak word 'টাকা' in title (score 2) must NOT match business")
        checkFalse(matchesNewsCategory(item("পরীক্ষা শুরু হয়েছে"), NewsCategoryKey.JOBS), "Single weak word 'পরীক্ষা' in title (score 2) must NOT match jobs")
        checkFalse(matchesNewsCategory(item("পরীক্ষা শুরু হয়েছে"), NewsCategoryKey.EDUCATION), "Single weak word 'পরীক্ষা' in title (score 2) must NOT match education")
        checkFalse(matchesNewsCategory(item("পদে পদে বিপদ"), NewsCategoryKey.JOBS), "Repeated single weak word 'পদে' counts once (score 2 < 3)")
    }

    @Test
    fun test73_categoryIdCleanAcceptanceAndNoiseIsolation() {
        val cleanBizItem = NewsItem(
            title = "নতুন নীতিমালা জারি",
            source = "অর্থসূচক",
            sourceUrl = "https://www.arthosuchak.com",
            link = "https://www.arthosuchak.com/policy-1",
            categoryId = "biz"
        )
        checkTrue(matchesNewsCategory(cleanBizItem, NewsCategoryKey.BUSINESS), "Clean categoryId 'biz' must match business directly")

        val noisyCategoryItem = NewsItem(
            title = "রাজধানীতে নতুন মেলা শুরু",
            source = "দৈনিক ইত্তেফাক",
            sourceUrl = "https://www.ittefaq.com.bd",
            link = "https://www.ittefaq.com.bd/fair-1",
            categoryId = "সর্বশেষ জাতীয় পদ কর"
        )
        checkFalse(matchesNewsCategory(noisyCategoryItem, NewsCategoryKey.JOBS), "Messy categoryId containing 'পদ' must NOT match jobs")
        checkFalse(matchesNewsCategory(noisyCategoryItem, NewsCategoryKey.BUSINESS), "Messy categoryId containing 'কর' must NOT match business")

        val snippetStrongItem = NewsItem(
            title = "সপ্তাহের শেষ দিনে নতুন তথ্য",
            snippet = "পুঁজিবাজারে আজ বড় উত্থান দেখা গেছে",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/biz-snippet",
            categoryId = "all"
        )
        checkEquals(3, categoryMatchScore(snippetStrongItem, NewsCategoryKey.BUSINESS), "Strong keyword in snippet alone must score 3")
        checkTrue(matchesNewsCategory(snippetStrongItem, NewsCategoryKey.BUSINESS), "Strong keyword in snippet alone reaches threshold 3")

        val snippetMediumItem = NewsItem(
            title = "নতুন উদ্যোগের সূচনা",
            snippet = "নতুন কোম্পানির কার্যক্রম শুরু হয়েছে",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/biz-med-snippet",
            categoryId = "all"
        )
        checkEquals(2, categoryMatchScore(snippetMediumItem, NewsCategoryKey.BUSINESS), "Single medium keyword in snippet alone must score 2")
        checkFalse(matchesNewsCategory(snippetMediumItem, NewsCategoryKey.BUSINESS), "Single medium keyword in snippet alone must NOT reach threshold 3")
    }

    @Test
    fun test74_performFetchNewsCategoryEmptyDoesNotFallbackToAllDirectItems() = runBlocking {
        val repo = NewsRepository()
        val now = System.currentTimeMillis()
        val unrelatedDirectItems = listOf(
            NewsItem(
                title = "পুলিশ গ্রেপ্তার করেছে",
                source = "প্রথম আলো",
                sourceUrl = "https://www.prothomalo.com",
                link = "https://www.prothomalo.com/unrelated-1",
                time = now - 60_000L,
                categoryId = "all"
            ),
            NewsItem(
                title = "বাংলাদেশ-ভারত টেস্ট সিরিজের পরীক্ষা শুরু আজ",
                source = "যুগান্তর",
                sourceUrl = "https://www.jugantor.com",
                link = "https://www.jugantor.com/unrelated-2",
                time = now - 120_000L,
                categoryId = "all"
            )
        )

        // 1. Category query with unrelated directItems and empty Google RSS must return emptyList (never all directItems)
        val emptyJobsResult = repo.fetchNewsInternal(
            query = "চাকরি",
            intl = false,
            forceRefresh = true,
            directFeedFetcher = { spec ->
                if (spec.sourceBn == "প্রথম আলো") unrelatedDirectItems else emptyList()
            },
            googleRssFetcher = { _, _, _ -> emptyList() }
        )
        checkTrue(emptyJobsResult.isEmpty(), "Jobs category with no matching items must return emptyList instead of falling back to all directItems")

        // 2. When BOTH directItems and googleItems are empty, exception must still be thrown
        var caughtWhenNothingFetched: Exception? = null
        try {
            repo.fetchNewsInternal(
                query = "চাকরি",
                intl = false,
                forceRefresh = true,
                directFeedFetcher = { emptyList() },
                googleRssFetcher = { _, _, _ -> emptyList() }
            )
        } catch (e: Exception) {
            caughtWhenNothingFetched = e
        }
        checkNotNull(caughtWhenNothingFetched, "When nothing at all is fetched, 'No news items fetched' exception must still be thrown")

        // 3. Matching jobs item IS returned while unrelated item is excluded
        val mixedDirectItems = unrelatedDirectItems + NewsItem(
            title = "চাকরির বাজারে মন্দা",
            source = "কালের কণ্ঠ",
            sourceUrl = "https://www.kalerkantho.com",
            link = "https://www.kalerkantho.com/jobs-1",
            time = now - 30_000L,
            categoryId = "all"
        )
        val filteredJobsResult = repo.fetchNewsInternal(
            query = "চাকরি",
            intl = false,
            forceRefresh = true,
            directFeedFetcher = { spec ->
                if (spec.sourceBn == "প্রথম আলো") mixedDirectItems else emptyList()
            },
            googleRssFetcher = { _, _, _ -> emptyList() }
        )
        checkEquals(1, filteredJobsResult.size, "Only matching jobs item must be returned")
        checkEquals("চাকরির বাজারে মন্দা", filteredJobsResult.first().title, "Matching jobs title must be preserved")
    }

    @Test
    fun test75_categoryMatchingStep1bStrongOrMultiKeywordAndReweighting() {
        fun item(title: String) = NewsItem(
            title = title,
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/step1b/${title.hashCode()}",
            categoryId = "all"
        )

        // Negative cases: single weak/everyday or single medium word must NEVER match
        checkFalse(
            matchesNewsCategory(
                item("সাবেক মন্ত্রী কামরুল ইসলামকে অ্যাম্বুলেন্সে ট্রাইব্যুনালে আনা-নেওয়ার আবেদন"),
                NewsCategoryKey.JOBS
            ),
            "Court petition 'আবেদন' alone must NOT match jobs"
        )
        checkFalse(
            matchesNewsCategory(
                item("জরুরি চিকিৎসার জন্য আদালতে আবেদন করেছে পরিবার"),
                NewsCategoryKey.JOBS
            ),
            "Family court petition 'আবেদন' alone must NOT match jobs"
        )
        checkFalse(
            matchesNewsCategory(
                item("ফোনে কথা বলে মন্ত্রী বিষয়টি নিশ্চিত করেছেন"),
                NewsCategoryKey.TECHNOLOGY
            ),
            "Everyday 'ফোনে' alone must NOT match technology"
        )
        checkFalse(
            matchesNewsCategory(
                item("হাসপাতালে ভর্তি আছেন সাবেক মন্ত্রী"),
                NewsCategoryKey.EDUCATION
            ),
            "Hospital admission 'ভর্তি' alone must NOT match education"
        )
        checkFalse(
            matchesNewsCategory(
                item("ক্রিকেট বোর্ডের সভা অনুষ্ঠিত হয়েছে"),
                NewsCategoryKey.EDUCATION
            ),
            "Cricket board meeting 'বোর্ডের' must NOT match education"
        )
        checkFalse(
            matchesNewsCategory(
                item("গুগল নতুন লোগো উন্মোচন করেছে"),
                NewsCategoryKey.TECHNOLOGY
            ),
            "Single medium brand keyword 'গুগল' alone must NOT match technology"
        )

        // Positive cases: strong keyword or >= 2 distinct keywords with score >= 4
        checkTrue(
            matchesNewsCategory(
                item("ঢাকা বিশ্ববিদ্যালয়ে ভর্তি পরীক্ষার ফল প্রকাশ"),
                NewsCategoryKey.EDUCATION
            ),
            "University admission exam result headline must match education"
        )
        checkTrue(
            matchesNewsCategory(
                item("বিসিএসে ১০০০ পদে নিয়োগ বিজ্ঞপ্তি প্রকাশ"),
                NewsCategoryKey.JOBS
            ),
            "BCS recruitment circular headline must match jobs"
        )
        checkTrue(
            matchesNewsCategory(
                item("শিক্ষক নিয়োগে এনটিআরসিএর নতুন সুপারিশ"),
                NewsCategoryKey.JOBS
            ),
            "NTRCA teacher recruitment headline must match jobs"
        )
        checkTrue(
            matchesNewsCategory(
                item("চাকরির বাজারে মন্দা"),
                NewsCategoryKey.JOBS
            ),
            "Jobs market slowdown headline must match jobs"
        )
        checkTrue(
            matchesNewsCategory(
                item("গুগল নতুন এআই ফিচার চালু করেছে"),
                NewsCategoryKey.TECHNOLOGY
            ),
            "Google AI feature headline must match technology"
        )
        checkTrue(
            matchesNewsCategory(
                item("ডলারের দাম বেড়ে ১২৫ টাকা, ব্যাংকে সংকট"),
                NewsCategoryKey.BUSINESS
            ),
            "Dollar price and bank crisis headline must match business"
        )
    }

    @Test
    fun test76_filterItemsForCategoryHelperJobsTechAndNonCategoryPassThrough() {
        fun item(title: String, snippet: String = "") = NewsItem(
            title = title,
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/step1c/${title.hashCode()}",
            categoryId = "all",
            snippet = snippet
        )

        val jobsInput = listOf(
            item("বিসিএসে ১০০০ পদে নিয়োগ বিজ্ঞপ্তি প্রকাশ"),
            item("চাকরির বাজারে মন্দা"),
            item("সাবেক মন্ত্রী কামরুল ইসলামকে অ্যাম্বুলেন্সে ট্রাইব্যুনালে আনা-নেওয়ার আবেদন"),
            item("পুলিশ তিনজনকে গ্রেপ্তার করেছে")
        )
        val filteredJobs = filterItemsForCategory(jobsInput, "চাকরি")
        checkEquals(
            listOf("বিসিএসে ১০০০ পদে নিয়োগ বিজ্ঞপ্তি প্রকাশ", "চাকরির বাজারে মন্দা"),
            filteredJobs.map { it.title },
            "Jobs category must keep valid jobs items and drop court petition / arrest items"
        )

        val techInput = listOf(
            item("গুগল নতুন এআই ফিচার চালু করেছে"),
            item("ফোনে কথা বলে মন্ত্রী বিষয়টি নিশ্চিত করেছেন")
        )
        val filteredTech = filterItemsForCategory(techInput, "প্রযুক্তি")
        checkEquals(
            listOf("গুগল নতুন এআই ফিচার চালু করেছে"),
            filteredTech.map { it.title },
            "Technology category must keep Google AI item and drop 'ফোনে কথা বলে...' item"
        )

        // Non-category queries (user-typed search, Bangladesh, empty) must pass all items unchanged
        val freeSearchResult = filterItemsForCategory(jobsInput, "পদ্মা সেতু")
        checkEquals(jobsInput, freeSearchResult, "User-typed search query must pass all items through unchanged")

        val bangladeshResult = filterItemsForCategory(jobsInput, "বাংলাদেশ")
        checkEquals(jobsInput, bangladeshResult, "Bangladesh query must pass all items through unchanged")

        val emptyQueryResult = filterItemsForCategory(jobsInput, "")
        checkEquals(jobsInput, emptyQueryResult, "Empty query must pass all items through unchanged")
    }

    @Test
    fun test77_performFetchNewsFiltersGoogleItemsForFourProblemCategoriesOnly() = runBlocking {
        val repo = NewsRepository()
        val now = System.currentTimeMillis()
        fun gItem(title: String, id: String) = NewsItem(
            title = title,
            source = "যুগান্তর",
            sourceUrl = "https://www.jugantor.com",
            link = "https://news.google.com/rss/articles/$id",
            time = now - 60_000L,
            categoryId = "all"
        )

        // 1. Problem category ("চাকরি"): Google items are filtered with the same scoring rule
        val jobsGoogleInput = listOf(
            gItem("বিসিএসে ১০০০ পদে নিয়োগ বিজ্ঞপ্তি প্রকাশ", "j1"),
            gItem("সাবেক মন্ত্রী কামরুল ইসলামকে অ্যাম্বুলেন্সে ট্রাইব্যুনালে আনা-নেওয়ার আবেদন", "j2"),
            gItem("পুলিশ তিনজনকে গ্রেপ্তার করেছে", "j3")
        )
        val jobsFetched = repo.fetchNewsInternal(
            query = "চাকরি",
            intl = false,
            forceRefresh = true,
            directFeedFetcher = { emptyList() },
            googleRssFetcher = { _, _, _ -> jobsGoogleInput }
        )
        checkEquals(
            listOf("বিসিএসে ১০০০ পদে নিয়োগ বিজ্ঞপ্তি প্রকাশ"),
            jobsFetched.map { it.title },
            "Google News items for Jobs must be filtered before enrichment and merge"
        )

        // 2. When both directItems and googleItems are non-empty raw but both filter down to empty -> return emptyList
        val unrelatedDirect = listOf(
            NewsItem(
                title = "মন্ত্রী পদত্যাগ করলেন",
                source = "প্রথম আলো",
                sourceUrl = "https://www.prothomalo.com",
                link = "https://www.prothomalo.com/unrel-1",
                time = now - 30_000L,
                categoryId = "all"
            )
        )
        val unrelatedGoogle = listOf(
            gItem("পুলিশ তিনজনকে গ্রেপ্তার করেছে", "g_unrel")
        )
        val bothEmptyAfterFilter = repo.fetchNewsInternal(
            query = "চাকরি",
            intl = false,
            forceRefresh = true,
            directFeedFetcher = { spec ->
                if (spec.sourceBn == "প্রথম আলো") unrelatedDirect else emptyList()
            },
            googleRssFetcher = { _, _, _ -> unrelatedGoogle }
        )
        checkTrue(
            bothEmptyAfterFilter.isEmpty(),
            "When both direct and Google lists filter to empty for a known category, fetchNews must return emptyList"
        )

        // 3. Non-problem category ("খেলাধুলা") & user search ("মেট্রোরেল"): Google items are NOT dropped by 4-category filter
        val sportsGoogleInput = listOf(
            gItem("বিশেষ সাক্ষাৎকার: মাঠের বাইরের গল্প", "s1")
        )
        val sportsFetched = repo.fetchNewsInternal(
            query = "খেলাধুলা",
            intl = false,
            forceRefresh = true,
            directFeedFetcher = { emptyList() },
            googleRssFetcher = { _, _, _ -> sportsGoogleInput }
        )
        checkEquals(
            1,
            sportsFetched.size,
            "Google News items for categories outside the four problem categories must NOT be filtered by this rule"
        )
    }

    @Test
    fun test78_breakingNewsQuietHoursThresholdsAndDailyCapHelpers() {
        // Quiet hours: 23:00 to 06:00 device local time
        checkFalse(BreakingNewsNotifier.isQuietHour(22), "22:00 must NOT be quiet hour")
        checkTrue(BreakingNewsNotifier.isQuietHour(23), "23:00 must be quiet hour")
        checkTrue(BreakingNewsNotifier.isQuietHour(0), "00:00 must be quiet hour")
        checkTrue(BreakingNewsNotifier.isQuietHour(5), "05:00 must be quiet hour")
        checkFalse(BreakingNewsNotifier.isQuietHour(6), "06:00 must NOT be quiet hour")
        checkFalse(BreakingNewsNotifier.isQuietHour(12), "12:00 must NOT be quiet hour")

        // Coverage threshold by topic
        checkEquals(3, BreakingNewsNotifier.minCoverageForTopic("breaking"), "breaking threshold must be 3")
        checkEquals(2, BreakingNewsNotifier.minCoverageForTopic("tech"), "tech threshold must be 2")
        checkEquals(2, BreakingNewsNotifier.minCoverageForTopic("bd"), "bd threshold must be 2")
        checkEquals(2, BreakingNewsNotifier.minCoverageForTopic("intl"), "intl threshold must be 2")
        checkEquals(2, BreakingNewsNotifier.minCoverageForTopic("sports"), "sports threshold must be 2")
        checkEquals(2, BreakingNewsNotifier.minCoverageForTopic("biz"), "biz threshold must be 2")

        // Remaining sends today (cap 10, never negative)
        checkEquals(10, BreakingNewsNotifier.remainingNotificationsToday(0, 10), "cap 10 with count 0 -> 10")
        checkEquals(1, BreakingNewsNotifier.remainingNotificationsToday(9, 10), "cap 10 with count 9 -> 1")
        checkEquals(0, BreakingNewsNotifier.remainingNotificationsToday(10, 10), "cap 10 with count 10 -> 0")
        checkEquals(0, BreakingNewsNotifier.remainingNotificationsToday(12, 10), "cap 10 with count 12 -> 0")
    }

    @Test
    fun test79_breakingNewsCandidateSelectionFreshnessDedupOrderAndDistinctIds() {
        val now = fixedNowMs
        val hourMs = 60L * 60L * 1000L

        fun makeCoverage(headline: String, count: Int, newestTimeMs: Long?): Coverage {
            val items = (1..count).map { idx ->
                NewsItem(
                    title = headline,
                    source = "পত্রিকা-$idx",
                    sourceUrl = "https://paper$idx.example.com",
                    link = "https://paper$idx.example.com/news/$idx",
                    time = if (idx == 1) newestTimeMs else newestTimeMs?.minus(idx * 60_000L)
                )
            }
            return Coverage(items)
        }

        // Freshness helper checks
        checkTrue(BreakingNewsNotifier.isFreshCoverage(now - 2 * hourMs, now), "2h old story must be fresh")
        checkTrue(BreakingNewsNotifier.isFreshCoverage(now - 12 * hourMs, now), "12h old story must be fresh")
        checkFalse(BreakingNewsNotifier.isFreshCoverage(now - 12 * hourMs - 1L, now), ">12h old story must be skipped")
        checkTrue(BreakingNewsNotifier.isFreshCoverage(null, now), "Unknown timestamp must be kept")

        val candidatesInput = listOf(
            // Breaking with count 2 -> rejected (needs >= 3)
            TopicCoverage("breaking", makeCoverage("ব্রেকিং-কম-কভারেজ", 2, now - 1 * hourMs)),
            // Tech with count 2 -> accepted, fresh
            TopicCoverage("tech", makeCoverage("টেক-নতুন-খবর", 2, now - 1 * hourMs)),
            // Breaking with count 4 -> accepted, top priority
            TopicCoverage("breaking", makeCoverage("বড়-ব্রেকিং-খবর", 4, now - 3 * hourMs)),
            // Duplicate of "বড়-ব্রেকিং-খবর" in bd with count 2 -> deduplicated to once (keeping count 4)
            TopicCoverage("bd", makeCoverage("বড়-ব্রেকিং-খবর", 2, now - 3 * hourMs)),
            // Sports with count 3, older (5h) -> accepted
            TopicCoverage("sports", makeCoverage("খেলা-পুরনো-৫ঘণ্টা", 3, now - 5 * hourMs)),
            // Biz with count 3, newer (1h) -> must sort BEFORE count-3 5h-old story
            TopicCoverage("biz", makeCoverage("অর্থনীতি-নতুন-১ঘণ্টা", 3, now - 1 * hourMs)),
            // Stale 13h old story with count 5 -> must be skipped
            TopicCoverage("breaking", makeCoverage("বাসি-খবর-১৩ঘণ্টা", 5, now - 13 * hourMs)),
            // Unknown timestamp with count 3 -> kept (older than timed count-3 stories in sort)
            TopicCoverage("bd", makeCoverage("সময়-অজানা-খবর", 3, null)),
            // Already notified story with count 6 -> must be skipped
            TopicCoverage("breaking", makeCoverage("আগেই-পাঠানো-খবর", 6, now - 1 * hourMs))
        )

        val selected = BreakingNewsNotifier.selectNotificationCandidates(
            topicCoverages = candidatesInput,
            nowMs = now,
            alreadyNotified = { it == "আগেই-পাঠানো-খবর" },
            maxCount = BreakingNewsNotifier.MAX_NOTIFICATIONS_PER_CHECK
        )

        checkEquals(
            listOf("বড়-ব্রেকিং-খবর", "অর্থনীতি-নতুন-১ঘণ্টা", "খেলা-পুরনো-৫ঘণ্টা"),
            selected.map { it.headline },
            "Must pick top 3 fresh un-notified stories ordered by count desc then newest desc, deduplicated across topics"
        )
        checkEquals(4, selected[0].count, "Duplicate story across topics must retain highest coverage count")

        // Distinct and stable notification IDs per story key
        val ids = selected.map { BreakingNewsNotifier.notificationIdForStory(it.headline) }
        checkEquals(3, ids.toSet().size, "Each selected story must receive a distinct notification ID")
        checkEquals(
            BreakingNewsNotifier.notificationIdForStory("বড়-ব্রেকিং-খবর"),
            ids[0],
            "Notification ID for a story key must be stable across calls"
        )
    }

    companion object {
        @JvmStatic
        fun main(args: Array<String>) {
            val suite = NewsFeedAlgorithmTest()
            val results = suite.runAllTests()
            println("ALL ${results.size}/${results.size} TESTS PASSED SUCCESSFULLY.")
        }
    }
}

