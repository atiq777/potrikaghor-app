package com.potrikaghor

import com.potrikaghor.data.MyPapersPersistentStateHolder
import com.potrikaghor.data.MyPapersScrollPosition
import org.junit.Assert.assertEquals
import org.junit.Test

class MyPapersStateHolderTest {

    @Test
    fun filtersAndSearchQueryPersistAndUpdateLive() {
        val holder = MyPapersPersistentStateHolder()
        assertEquals("all", holder.selectedCat)
        assertEquals("all", holder.selectedDivision)
        assertEquals("all", holder.selectedDistrict)
        assertEquals("", holder.searchQuery)

        holder.updateFilters(selectedCat = "intl")
        assertEquals("intl", holder.selectedCat)
        assertEquals("all", holder.selectedDivision)

        holder.updateFilters(
            selectedCat = "local",
            selectedDivision = "Dhaka",
            selectedDistrict = "Gazipur",
            searchQuery = "গাজীপুর"
        )
        assertEquals("local", holder.selectedCat)
        assertEquals("Dhaka", holder.selectedDivision)
        assertEquals("Gazipur", holder.selectedDistrict)
        assertEquals("গাজীপুর", holder.searchQuery)
    }

    @Test
    fun listGridAndRowScrollPositionsIsolateByFilterKeyAndClampNegatives() {
        val holder = MyPapersPersistentStateHolder()
        val intlKey = holder.filterKey("intl", "Dhaka", "Gazipur", "  bbc  ", false)
        val jobsKey = holder.filterKey("jobs", "all", "all", "", false)
        val localKey = holder.filterKey("local", "Dhaka", "Gazipur", "", true)

        assertEquals("cat=intl|div=all|dist=all|q=bbc|favOnly=false", intlKey)
        assertEquals("cat=jobs|div=all|dist=all|q=|favOnly=false", jobsKey)
        assertEquals("cat=local|div=Dhaka|dist=Gazipur|q=|favOnly=true", localKey)

        holder.saveListScrollPosition(intlKey, 9, 145)
        holder.saveListScrollPosition(jobsKey, -3, -20)
        holder.saveGridScrollPosition(intlKey, 4, 80)

        assertEquals(MyPapersScrollPosition(9, 145), holder.getListScrollPosition(intlKey))
        assertEquals(MyPapersScrollPosition(0, 0), holder.getListScrollPosition(jobsKey))
        assertEquals(MyPapersScrollPosition(4, 80), holder.getGridScrollPosition(intlKey))
        assertEquals(MyPapersScrollPosition(0, 0), holder.getGridScrollPosition(localKey))

        holder.saveCategoryRowScrollPosition(6, 48)
        holder.saveDivisionRowScrollPosition(2, 16)
        holder.saveDistrictRowScrollPosition(5, 32)

        assertEquals(MyPapersScrollPosition(6, 48), holder.categoryRowScrollPosition)
        assertEquals(MyPapersScrollPosition(2, 16), holder.divisionRowScrollPosition)
        assertEquals(MyPapersScrollPosition(5, 32), holder.districtRowScrollPosition)
    }
}
