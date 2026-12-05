package com.potrikaghor

import android.content.SharedPreferences
import com.potrikaghor.data.AppStateRepository
import com.potrikaghor.data.DirectoryRepository
import com.potrikaghor.data.NewsRepository
import com.potrikaghor.data.filterCoverageForLocalArea
import com.potrikaghor.data.filterItemsForLocalArea
import com.potrikaghor.data.matchesLocalArea
import com.potrikaghor.model.BangladeshDistrictLabelsBn
import com.potrikaghor.model.BangladeshDivisionLabelsBn
import com.potrikaghor.model.Coverage
import com.potrikaghor.model.HomeFeedMode
import com.potrikaghor.model.NewsItem
import com.potrikaghor.model.pinnedAreaFromCustomName
import com.potrikaghor.model.pinnedAreaFromDistrict
import com.potrikaghor.model.pinnedAreaFromDivision
import com.potrikaghor.ui.screens.HomeBodyState
import com.potrikaghor.ui.screens.HomeLoadStateSnapshot
import com.potrikaghor.ui.screens.applyHomeLoadResult
import com.potrikaghor.ui.screens.resolveHomeBodyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap

class PinnedLocalAreaTest {

    @Test
    fun pinnedAreaFactoriesNormalizeFieldsAndValidateCustomInput() {
        val divArea = pinnedAreaFromDivision("Dhaka")
        assertEquals("div:Dhaka", divArea.id)
        assertEquals("ঢাকা বিভাগ", divArea.labelBn)
        assertEquals("Dhaka", divArea.division)
        assertNull(divArea.district)
        assertEquals("ঢাকা সংবাদ", divArea.newsQuery)
        assertTrue(divArea.isDivisionOnly)

        val distArea = pinnedAreaFromDistrict("Gazipur", "Dhaka")
        assertEquals("dist:Gazipur", distArea.id)
        assertEquals("গাজীপুর", distArea.labelBn)
        assertEquals("Dhaka", distArea.division)
        assertEquals("Gazipur", distArea.district)
        assertEquals("গাজীপুর সংবাদ", distArea.newsQuery)
        assertFalse(distArea.isDivisionOnly)

        assertNull(pinnedAreaFromCustomName(""))
        assertNull(pinnedAreaFromCustomName(" "))
        assertNull(pinnedAreaFromCustomName("স"))

        val customArea = pinnedAreaFromCustomName("  সাভার   উপজেলা ", divisionId = "Dhaka", districtId = "Dhaka")
        assertNotNull(customArea)
        assertEquals("upazila:সাভার_উপজেলা", customArea!!.id)
        assertEquals("সাভার উপজেলা", customArea.labelBn)
        assertEquals("Dhaka", customArea.division)
        assertEquals("Dhaka", customArea.district)
        assertEquals("সাভার উপজেলা সংবাদ", customArea.newsQuery)
        assertTrue(customArea.isCustomArea)
    }

    @Test
    fun directoryRepositoryProvidesAllDistrictOptionsAndParentDivisions() {
        val options = DirectoryRepository.getDistrictOptions()
        assertEquals(BangladeshDistrictLabelsBn.size, options.size)
        assertTrue(options.all { it.divisionId in BangladeshDivisionLabelsBn.keys })
        assertEquals("Dhaka", DirectoryRepository.divisionForDistrict("Gazipur"))
        assertEquals("Chittagong", DirectoryRepository.divisionForDistrict("Cox's Bazar"))
        assertEquals("Sylhet", DirectoryRepository.divisionForDistrict("sylhet"))
        assertNull(DirectoryRepository.divisionForDistrict("   "))
    }

    @Test
    fun appStateRepositoryPersistsPromotesCapsAndUnpinsLocalAreas() {
        val prefs = InMemorySharedPreferences()
        val repo = AppStateRepository(prefs, Dispatchers.Unconfined)

        // Default state
        assertNull(repo.state.value.primaryPinnedArea)
        assertTrue(repo.state.value.secondaryPinnedAreas.isEmpty())
        assertFalse(repo.state.value.localAreaFilterEnabled)
        assertNull(repo.state.value.activeLocalAreaId)

        // Pin primary district + activate filter
        val gazipur = pinnedAreaFromDistrict("Gazipur", "Dhaka")
        repo.pinLocalArea(gazipur, makePrimary = true, activateFilter = true)

        assertEquals(gazipur, repo.state.value.primaryPinnedArea)
        assertTrue(repo.state.value.localAreaFilterEnabled)
        assertEquals(gazipur.id, repo.state.value.activeLocalAreaId)
        assertTrue(repo.state.value.isAreaPinned(gazipur.id))

        // Pin secondary areas without replacing primary (up to MAX_SECONDARY_PINNED_AREAS = 4)
        val secondaryNames = listOf("Sylhet", "Bogra", "Comilla", "Khulna", "Dinajpur")
        secondaryNames.forEach { dist ->
            repo.pinLocalArea(
                area = pinnedAreaFromDistrict(dist, DirectoryRepository.divisionForDistrict(dist)),
                makePrimary = false,
                activateFilter = false
            )
        }
        assertEquals(gazipur.id, repo.state.value.primaryPinnedArea?.id)
        assertEquals(4, repo.state.value.secondaryPinnedAreas.size)
        assertEquals(5, repo.state.value.allPinnedAreas().size)

        // Promote a new primary and verify previous primary moves to secondary
        val savar = pinnedAreaFromCustomName("সাভার", divisionId = "Dhaka")!!
        repo.pinLocalArea(savar, makePrimary = true, activateFilter = true)
        assertEquals(savar.id, repo.state.value.primaryPinnedArea?.id)
        assertEquals(gazipur.id, repo.state.value.secondaryPinnedAreas.first().id)
        assertEquals(savar.id, repo.state.value.activeLocalAreaId)

        // Verify reload from SharedPreferences preserves state
        val reloaded = AppStateRepository(prefs, Dispatchers.Unconfined)
        assertEquals(savar.id, reloaded.state.value.primaryPinnedArea?.id)
        assertEquals(4, reloaded.state.value.secondaryPinnedAreas.size)
        assertTrue(reloaded.state.value.localAreaFilterEnabled)
        assertEquals(savar.id, reloaded.state.value.activeLocalAreaId)

        // Switch active local area filter
        reloaded.setLocalAreaFilter(enabled = true, areaId = gazipur.id)
        assertEquals(gazipur.id, reloaded.state.value.activeLocalAreaId)
        assertEquals(gazipur.id, reloaded.state.value.activePinnedLocalArea()?.id)

        // Unpin current primary promotes first secondary to primary
        reloaded.unpinLocalArea(savar.id)
        assertEquals(gazipur.id, reloaded.state.value.primaryPinnedArea?.id)
        assertTrue(reloaded.state.value.localAreaFilterEnabled)

        // Unpin remaining areas disables filter cleanly
        reloaded.state.value.allPinnedAreas().forEach { reloaded.unpinLocalArea(it.id) }
        assertNull(reloaded.state.value.primaryPinnedArea)
        assertTrue(reloaded.state.value.secondaryPinnedAreas.isEmpty())
        assertFalse(reloaded.state.value.localAreaFilterEnabled)
        assertNull(reloaded.state.value.activeLocalAreaId)
    }

    @Test
    fun backupExportImportAndCacheKeysRoundTripPinnedLocalAreas() {
        val prefs = InMemorySharedPreferences()
        val repo = AppStateRepository(prefs, Dispatchers.Unconfined)

        val dhakaDiv = pinnedAreaFromDivision("Dhaka")
        val sylhetDist = pinnedAreaFromDistrict("Sylhet", "Sylhet")
        val savarUpazila = pinnedAreaFromCustomName("সাভার", divisionId = "Dhaka")!!

        repo.pinLocalArea(sylhetDist, makePrimary = true, activateFilter = false)
        repo.pinLocalArea(dhakaDiv, makePrimary = false, activateFilter = false)
        repo.pinLocalArea(savarUpazila, makePrimary = true, activateFilter = true)

        val backupJson = repo.exportBackupJson()

        val restored = AppStateRepository(InMemorySharedPreferences(), Dispatchers.Unconfined)
        val err = restored.importBackupJson(backupJson)
        assertNull(err)

        assertEquals(savarUpazila, restored.state.value.primaryPinnedArea)
        assertEquals(listOf(sylhetDist, dhakaDiv), restored.state.value.secondaryPinnedAreas)
        assertTrue(restored.state.value.localAreaFilterEnabled)
        assertEquals(savarUpazila.id, restored.state.value.activeLocalAreaId)

        val divKey = repo.localAreaCacheKey(dhakaDiv)
        val distKey = repo.localAreaCacheKey(sylhetDist)
        val upazilaKey = repo.localAreaCacheKey(savarUpazila)
        val anotherUpazilaKey = repo.localAreaCacheKey(pinnedAreaFromCustomName("মিরপুর")!!)

        assertTrue(divKey.matches(Regex("^[a-z0-9_]+$")))
        assertTrue(distKey.matches(Regex("^[a-z0-9_]+$")))
        assertTrue(upazilaKey.matches(Regex("^[a-z0-9_]+$")))
        assertNotEquals(upazilaKey, anotherUpazilaKey)
        assertNotEquals(divKey, distKey)
    }

    @Test
    fun myPapersStateHolderPreservesPinnedLocalDivisionAndDistrictAcrossNavigation() {
        val repo = AppStateRepository(InMemorySharedPreferences(), Dispatchers.Unconfined)
        val holder = repo.myPapersStateHolder
        val gazipur = pinnedAreaFromDistrict("Gazipur", "Dhaka")

        repo.pinLocalArea(gazipur, makePrimary = true, activateFilter = true)
        holder.updateFilters(
            selectedCat = "local",
            selectedDivision = gazipur.division ?: "all",
            selectedDistrict = gazipur.district ?: "all",
            searchQuery = ""
        )
        val key = holder.filterKey(
            selectedCat = holder.selectedCat,
            selectedDivision = holder.selectedDivision,
            selectedDistrict = holder.selectedDistrict,
            searchQuery = holder.searchQuery,
            onlyShowFavorites = false
        )
        holder.saveListScrollPosition(key, index = 7, offset = 96)

        assertEquals("cat=local|div=Dhaka|dist=Gazipur|q=|favOnly=false", key)
        assertEquals("local", holder.selectedCat)
        assertEquals("Dhaka", holder.selectedDivision)
        assertEquals("Gazipur", holder.selectedDistrict)
        assertEquals(7, holder.getListScrollPosition(key).firstVisibleItemIndex)
        assertEquals(96, holder.getListScrollPosition(key).firstVisibleItemScrollOffset)
    }

    @Test
    fun localAreaNewsMatcherMatchesDistrictInflectionsAndRejectsUnrelatedOrSiblingDistricts() {
        val now = System.currentTimeMillis()
        fun news(
            title: String,
            snippet: String = "",
            source: String = "প্রথম আলো",
            sourceUrl: String = "https://www.prothomalo.com",
            link: String = "https://www.prothomalo.com/bangladesh/${title.hashCode()}",
            categoryId: String = "সংবাদ"
        ) = NewsItem(
            title = title,
            snippet = snippet,
            source = source,
            sourceUrl = sourceUrl,
            link = link,
            time = now - 60_000L,
            categoryId = categoryId
        )

        val pirojpur = pinnedAreaFromDistrict("Pirojpur", "Barisal")
        assertTrue(matchesLocalArea(news("পিরোজপুরে নদীর তীর রক্ষা বাঁধে ভাঙন"), pirojpur))
        assertTrue(matchesLocalArea(news("পিরোজপুরের নতুন উন্নয়ন প্রকল্প অনুমোদন"), pirojpur))
        assertTrue(matchesLocalArea(news("Pirojpur launch terminal renovation begins"), pirojpur))
        assertTrue(
            matchesLocalArea(
                news(
                    title = "বলেশ্বর নদের চরে নতুন সেতু",
                    link = "https://www.prothomalo.com/bangladesh/district/pirojpur/bridge-update"
                ),
                pirojpur
            )
        )
        // Must NOT match generic "সংবাদ" / "বাংলাদেশ" or sibling districts in Barisal division
        assertFalse(matchesLocalArea(news("বাংলাদেশের সংবাদ: ঢাকায় নতুন মেট্রোরেল স্টেশন"), pirojpur))
        assertFalse(matchesLocalArea(news("বরিশালে লঞ্চ টার্মিনালে যাত্রীদের ভিড়"), pirojpur))
        assertFalse(matchesLocalArea(news("ভোলার খবর: ইলিশ সংরক্ষণ অভিযান"), pirojpur))

        // Decomposed vs precomposed Bengali characters (য+় vs য়, ড+় vs ড়)
        val narail = pinnedAreaFromDistrict("Narail", "Khulna")
        val decomposedNarail = "ন\u09A1\u09BC\u09BEইলে কৃষি মেলা শুরু"
        assertTrue(matchesLocalArea(news(decomposedNarail), narail))

        val mymensingh = pinnedAreaFromDistrict("Mymensingh", "Mymensingh")
        val decomposedMymensingh = "ম\u09AF\u09BCমনসিংহে নতুন বিশ্ববিদ্যালয় ভবন"
        assertTrue(matchesLocalArea(news(decomposedMymensingh), mymensingh))

        // Division pin includes child districts but excludes other divisions
        val barisalDiv = pinnedAreaFromDivision("Barisal")
        assertTrue(matchesLocalArea(news("বরিশালে বিভাগীয় সমন্বয় সভা"), barisalDiv))
        assertTrue(matchesLocalArea(news("পিরোজপুরে ধান কাটা উৎসব শুরু"), barisalDiv))
        assertTrue(matchesLocalArea(news("ভোলায় গ্যাস সংযোগের দাবি"), barisalDiv))
        assertFalse(matchesLocalArea(news("সিলেটে চা শ্রমিকদের ধর্মঘট"), barisalDiv))

        // Custom upazila stays focused on upazila and does NOT widen to general Dhaka news
        val savar = pinnedAreaFromCustomName("সাভার", divisionId = "Dhaka", districtId = "Dhaka")!!
        assertTrue(matchesLocalArea(news("সাভারে পোশাক কারখানায় কর্মবিরতি"), savar))
        assertFalse(matchesLocalArea(news("ঢাকায় নতুন ফ্লাইওভার উদ্বোধন"), savar))

        // Local geo newspaper in DirectoryRepository matches its district
        val chittagong = pinnedAreaFromDistrict("Chittagong", "Chittagong")
        assertTrue(
            matchesLocalArea(
                news(
                    title = "নতুন বাজারদর প্রকাশ",
                    source = "দৈনিক আজাদী",
                    sourceUrl = "https://dainikazadi.net",
                    link = "https://dainikazadi.net/post/123"
                ),
                chittagong
            )
        )

        // Coverage filtering only retains stories whose primary item matches the local area
        val pirojpurItem = news("পিরোজপুরে কৃষি প্রদর্শনী")
        val unrelatedPrimary = news("ঢাকায় জাতীয় অর্থনৈতিক বৈঠক")
        val filteredCoverage = filterCoverageForLocalArea(
            listOf(
                Coverage(listOf(unrelatedPrimary, pirojpurItem)),
                Coverage(listOf(pirojpurItem))
            ),
            pirojpur
        )
        assertEquals(1, filteredCoverage.size)
        assertEquals(pirojpurItem.title, filteredCoverage.first().items.first().title)
    }

    @Test
    fun fetchNewsInternalWithPinnedLocalAreaFiltersAccuratelyAndNeverFallsBackToNationalNews() = runBlocking {
        val repo = NewsRepository()
        val now = System.currentTimeMillis()
        val pirojpur = pinnedAreaFromDistrict("Pirojpur", "Barisal")

        val nationalDirect = listOf(
            NewsItem(
                title = "বাংলাদেশের আজকের সংবাদ: ঢাকায় নতুন প্রকল্প",
                snippet = "সংবাদ ও সর্বশেষ খবর",
                source = "প্রথম আলো",
                sourceUrl = "https://www.prothomalo.com",
                link = "https://www.prothomalo.com/bangladesh/national-1",
                time = now - 30_000L,
                categoryId = "সংবাদ"
            ),
            NewsItem(
                title = "পিরোজপুরে নতুন সেতুর কাজ শুরু",
                snippet = "স্থানীয় অবকাঠামো উন্নয়ন",
                source = "প্রথম আলো",
                sourceUrl = "https://www.prothomalo.com",
                link = "https://www.prothomalo.com/bangladesh/district/pirojpur-bridge",
                time = now - 25_000L,
                categoryId = "বাংলাদেশ"
            )
        )
        val googleItems = listOf(
            NewsItem(
                title = "চট্টগ্রামে বন্দর কার্যক্রম স্বাভাবিক",
                source = "যুগান্তর",
                sourceUrl = "https://www.jugantor.com",
                link = "https://news.google.com/rss/articles/g_ctg",
                time = now - 20_000L,
                categoryId = "বাংলাদেশ"
            ),
            NewsItem(
                title = "Pirojpur school science fair concludes",
                source = "The Daily Star",
                sourceUrl = "https://www.thedailystar.net",
                link = "https://news.google.com/rss/articles/g_pirojpur",
                time = now - 15_000L,
                categoryId = "all"
            )
        )

        val matched = repo.fetchNewsInternal(
            query = pirojpur.newsQuery,
            intl = false,
            forceRefresh = true,
            pinnedLocalArea = pirojpur,
            directFeedFetcher = { spec ->
                if (spec.sourceBn == "প্রথম আলো") nationalDirect else emptyList()
            },
            googleRssFetcher = { _, _, _ -> googleItems }
        )
        assertEquals(2, matched.size)
        assertTrue(matched.any { it.title.contains("পিরোজপুরে") })
        assertTrue(matched.any { it.title.contains("Pirojpur") })
        assertFalse(matched.any { it.title.contains("ঢাকায় নতুন প্রকল্প") })
        assertFalse(matched.any { it.title.contains("চট্টগ্রামে") })

        // When direct + Google feeds return national articles but ZERO match Pirojpur,
        // fetchNewsInternal MUST return emptyList (not silent fallback to nationalDirect).
        val onlyNationalDirect = listOf(nationalDirect.first())
        val onlyNationalGoogle = listOf(googleItems.first())
        val emptyLocalResult = repo.fetchNewsInternal(
            query = pirojpur.newsQuery,
            intl = false,
            forceRefresh = true,
            pinnedLocalArea = pirojpur,
            directFeedFetcher = { spec ->
                if (spec.sourceBn == "প্রথম আলো") onlyNationalDirect else emptyList()
            },
            googleRssFetcher = { _, _, _ -> onlyNationalGoogle }
        )
        assertTrue(emptyLocalResult.isEmpty())
    }

    @Test
    fun fetchHomeFeedCachedAndUiStateTransitionToEmptyStateOnZeroLocalAreaMatches() = runBlocking {
        val repo = NewsRepository()
        val now = System.currentTimeMillis()
        val pirojpur = pinnedAreaFromDistrict("Pirojpur", "Barisal")
        val unrelatedNational = NewsItem(
            title = "জাতীয় সংবাদ: ঢাকায় মন্ত্রিসভার বৈঠক",
            snippet = "দিনভর নানা খবর",
            source = "প্রথম আলো",
            sourceUrl = "https://www.prothomalo.com",
            link = "https://www.prothomalo.com/bangladesh/cabinet-meeting",
            time = now - 10_000L,
            categoryId = "সংবাদ"
        )

        val fetchedResult = repo.fetchHomeFeedCached(
            categoryKey = "local_dist_pirojpur",
            query = pirojpur.newsQuery,
            intl = false,
            feedMode = HomeFeedMode.TOP_STORIES,
            favoriteUrls = emptySet(),
            forceRefresh = true,
            pinnedLocalArea = pirojpur,
            newsFetcher = { _, _, _ -> listOf(unrelatedNational) }
        )
        assertTrue(fetchedResult.newsItems.isEmpty())
        assertTrue(fetchedResult.coverageList.isEmpty())

        // UI state reducer must transition cleanly to EMPTY (with no errorMsg) when fetch returns 0 matches
        val snapshotBefore = HomeLoadStateSnapshot(
            newsItems = listOf(unrelatedNational),
            coverageList = listOf(Coverage(listOf(unrelatedNational))),
            isLoading = true,
            isManualRefreshing = true,
            errorMsg = null,
            loadedCategoryKey = "local_dist_pirojpur",
            requestVersion = 3
        )
        val snapshotAfter = applyHomeLoadResult(
            currentSnapshot = snapshotBefore,
            completedRequestVersion = 3,
            targetCategoryKey = "local_dist_pirojpur",
            fetchedItems = fetchedResult.newsItems,
            builtCoverage = fetchedResult.coverageList,
            failure = null
        )
        assertTrue(snapshotAfter.newsItems.isEmpty())
        assertNull(snapshotAfter.errorMsg)
        assertFalse(snapshotAfter.isLoading)
        assertEquals(
            HomeBodyState.EMPTY,
            resolveHomeBodyState(
                isLoading = snapshotAfter.isLoading,
                newsItems = snapshotAfter.newsItems,
                loadedCategoryKey = snapshotAfter.loadedCategoryKey,
                effectiveCatKey = "local_dist_pirojpur",
                errorMsg = snapshotAfter.errorMsg
            )
        )
        assertTrue(filterItemsForLocalArea(listOf(unrelatedNational), pirojpur).isEmpty())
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
