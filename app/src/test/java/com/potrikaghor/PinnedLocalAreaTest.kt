package com.potrikaghor

import android.content.SharedPreferences
import com.potrikaghor.data.AppStateRepository
import com.potrikaghor.data.DirectoryRepository
import com.potrikaghor.model.BangladeshDistrictLabelsBn
import com.potrikaghor.model.BangladeshDivisionLabelsBn
import com.potrikaghor.model.pinnedAreaFromCustomName
import com.potrikaghor.model.pinnedAreaFromDistrict
import com.potrikaghor.model.pinnedAreaFromDivision
import kotlinx.coroutines.Dispatchers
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
