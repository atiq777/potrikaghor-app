package com.potrikaghor.model

import kotlinx.serialization.Serializable
import java.net.URI

@Serializable
data class Category(
    val id: String,
    val label: String
)

@Serializable
data class Paper(
    val bn: String,
    val en: String,
    val url: String,
    val cat: String,
    val custom: Boolean = false,
    val fix: String? = null,
    val hidden: Boolean = false
) {
    val openUrl: String
        get() = fix ?: url

    val host: String
        get() = try {
            val h = URI(openUrl).host ?: ""
            if (h.startsWith("www.")) h.substring(4) else h
        } catch (_: Exception) {
            ""
        }

    val logoUrl: String
        get() = if (host.isNotEmpty()) "https://www.google.com/s2/favicons?sz=128&domain=$host" else ""
}

@Serializable
data class Bookmark(
    val url: String,
    val title: String,
    val paperUrl: String,
    val savedAt: Long,
    val folder: String = "পরে পড়ব",
    val offlineContent: String? = null
)

val DefaultBookmarkFolders = listOf(
    "সব",
    "পরে পড়ব",
    "গুরুত্বপূর্ণ",
    "প্রযুক্তি",
    "গবেষণা",
    "অন্যান্য"
)

@Serializable
data class NewsItem(
    val title: String,
    val source: String,
    val sourceUrl: String,
    val link: String,
    val time: Long? = null,
    val categoryId: String = "all",
    val related: List<NewsItem> = emptyList(),
    val snippet: String = "",
    val imageUrl: String? = null,
    val fallbackTime: Long? = null,
    val isEstimatedTime: Boolean = false,
    val feedOrderIndex: Int = -1
) {
    val effectiveSortTime: Long?
        get() = time ?: fallbackTime
}

data class Coverage(
    val items: List<NewsItem>
) {
    val headline: String
        get() = items.firstOrNull()?.title ?: ""

    val count: Int
        get() = items.size

    val latest: Long?
        get() = items.mapNotNull { it.time }.maxOrNull()

    val effectiveSortTime: Long?
        get() = latest ?: items.mapNotNull { it.fallbackTime }.maxOrNull()
}

@Serializable
data class ReadHistoryItem(
    val url: String,
    val title: String,
    val sourceName: String,
    val paperUrl: String,
    val readAt: Long
)

data class LocalRegion(
    val id: String,
    val nameBn: String,
    val query: String,
    val isDivision: Boolean = false
)

@Serializable
data class PinnedLocalArea(
    val id: String,
    val labelBn: String,
    val division: String? = null,
    val district: String? = null,
    val newsQuery: String
) {
    val isDivisionOnly: Boolean
        get() = !division.isNullOrBlank() && district.isNullOrBlank()

    val isCustomArea: Boolean
        get() = district.isNullOrBlank() && division.isNullOrBlank() || id.startsWith("upazila:")
}

data class LocalDivisionOption(
    val divisionId: String,
    val labelBn: String
)

data class LocalDistrictOption(
    val districtId: String,
    val divisionId: String,
    val labelBn: String
)

val BangladeshDivisionLabelsBn: Map<String, String> = linkedMapOf(
    "Dhaka" to "ঢাকা",
    "Chittagong" to "চট্টগ্রাম",
    "Rajshahi" to "রাজশাহী",
    "Khulna" to "খুলনা",
    "Barisal" to "বরিশাল",
    "Sylhet" to "সিলেট",
    "Rangpur" to "রংপুর",
    "Mymensingh" to "ময়মনসিংহ"
)

val BangladeshDistrictLabelsBn: Map<String, String> = linkedMapOf(
    "Bagerhat" to "বাগেরহাট",
    "Bandarban" to "বান্দরবান",
    "Barisal" to "বরিশাল",
    "Bhola" to "ভোলা",
    "Bogra" to "বগুড়া",
    "Brahmanbaria" to "ব্রাহ্মণবাড়িয়া",
    "Chandpur" to "চাঁদপুর",
    "Chapainawabganj" to "চাঁপাইনবাবগঞ্জ",
    "Chittagong" to "চট্টগ্রাম",
    "Chuadanga" to "চুয়াডাঙ্গা",
    "Comilla" to "কুমিল্লা",
    "Cox's Bazar" to "কক্সবাজার",
    "Dhaka" to "ঢাকা",
    "Dinajpur" to "দিনাজপুর",
    "Feni" to "ফেনী",
    "Gaibandha" to "গাইবান্ধা",
    "Gazipur" to "গাজীপুর",
    "Gopalganj" to "গোপালগঞ্জ",
    "Habiganj" to "হবিগঞ্জ",
    "Jamalpur" to "জামালপুর",
    "Jessore" to "যশোর",
    "Jhenaidah" to "ঝিনাইদহ",
    "Khulna" to "খুলনা",
    "Kishoreganj" to "কিশোরগঞ্জ",
    "Kurigram" to "কুড়িগ্রাম",
    "Kushtia" to "কুষ্টিয়া",
    "Lakshmipur" to "লক্ষ্মীপুর",
    "Lalmonirhat" to "লালমনিরহাট",
    "Magura" to "মাগুরা",
    "Meherpur" to "মেহেরপুর",
    "Moulvibazar" to "মৌলভীবাজার",
    "Munshiganj" to "মুন্সিগঞ্জ",
    "Mymensingh" to "ময়মনসিংহ",
    "Naogaon" to "নওগাঁ",
    "Narail" to "নড়াইল",
    "Narayanganj" to "নারায়ণগঞ্জ",
    "Narsingdi" to "নরসিংদী",
    "Natore" to "নাটোর",
    "Netrokona" to "নেত্রকোণা",
    "Nilphamari" to "নীলফামারী",
    "Pabna" to "পাবনা",
    "Panchagarh" to "পঞ্চগড়",
    "Patuakhali" to "পটুয়াখালী",
    "Pirojpur" to "পিরোজপুর",
    "Rajshahi" to "রাজশাহী",
    "Rangamati" to "রাঙ্গামাটি",
    "Rangpur" to "রংপুর",
    "Satkhira" to "সাতক্ষীরা",
    "Shariatpur" to "শরীয়তপুর",
    "Sherpur" to "শেরপুর",
    "Sirajganj" to "সিরাজগঞ্জ",
    "Sunamganj" to "সুনামগঞ্জ",
    "Sylhet" to "সিলেট",
    "Tangail" to "টাঙ্গাইল"
)

val BangladeshDivisionOptions: List<LocalDivisionOption> = BangladeshDivisionLabelsBn.map { (id, bn) ->
    LocalDivisionOption(divisionId = id, labelBn = bn)
}

fun pinnedAreaFromDivision(divisionId: String): PinnedLocalArea {
    val cleanDiv = divisionId.trim()
    val label = BangladeshDivisionLabelsBn[cleanDiv] ?: cleanDiv
    return PinnedLocalArea(
        id = "div:$cleanDiv",
        labelBn = "$label বিভাগ",
        division = cleanDiv,
        district = null,
        newsQuery = "$label সংবাদ"
    )
}

fun pinnedAreaFromDistrict(districtId: String, divisionId: String? = null): PinnedLocalArea {
    val cleanDist = districtId.trim()
    val cleanDiv = divisionId?.trim()?.takeIf { it.isNotEmpty() && it != "all" }
    val label = BangladeshDistrictLabelsBn[cleanDist] ?: cleanDist
    return PinnedLocalArea(
        id = "dist:$cleanDist",
        labelBn = label,
        division = cleanDiv,
        district = cleanDist,
        newsQuery = "$label সংবাদ"
    )
}

fun pinnedAreaFromCustomName(
    areaName: String,
    divisionId: String? = null,
    districtId: String? = null
): PinnedLocalArea? {
    val cleanName = areaName.trim().replace(Regex("\\s+"), " ")
    if (cleanName.length < 2) return null
    val slug = cleanName.lowercase().replace(Regex("\\s+"), "_")
    val cleanDiv = divisionId?.trim()?.takeIf { it.isNotEmpty() && it != "all" }
    val cleanDist = districtId?.trim()?.takeIf { it.isNotEmpty() && it != "all" }
    return PinnedLocalArea(
        id = "upazila:$slug",
        labelBn = cleanName,
        division = cleanDiv,
        district = cleanDist,
        newsQuery = "$cleanName সংবাদ"
    )
}

val BangladeshLocalRegions = listOf(
    LocalRegion("all_local", "সারাদেশ (জেলা)", "জেলা সংবাদ বাংলাদেশ", true),
    // ৮টি বিভাগ (8 Divisions)
    LocalRegion("dhaka", "ঢাকা বিভাগ", "ঢাকা সংবাদ", true),
    LocalRegion("chattogram", "চট্টগ্রাম বিভাগ", "চট্টগ্রাম সংবাদ", true),
    LocalRegion("rajshahi", "রাজশাহী বিভাগ", "রাজশাহী সংবাদ", true),
    LocalRegion("khulna", "খুলনা বিভাগ", "খুলনা সংবাদ", true),
    LocalRegion("barishal", "বরিশাল বিভাগ", "বরিশাল সংবাদ", true),
    LocalRegion("sylhet", "সিলেট বিভাগ", "সিলেট সংবাদ", true),
    LocalRegion("rangpur", "রংপুর বিভাগ", "রংপুর সংবাদ", true),
    LocalRegion("mymensingh", "ময়মনসিংহ বিভাগ", "ময়মনসিংহ সংবাদ", true),
    // প্রধান জেলাসমূহ (Major Districts)
    LocalRegion("cumilla", "কুমিল্লা", "কুমিল্লা সংবাদ"),
    LocalRegion("gazipur", "গাজীপুর", "গাজীপুর সংবাদ"),
    LocalRegion("narayanganj", "নারায়ণগঞ্জ", "নারায়ণগঞ্জ সংবাদ"),
    LocalRegion("bogura", "বগুড়া", "বগুড়া সংবাদ"),
    LocalRegion("coxsbazar", "কক্সবাজার", "কক্সবাজার সংবাদ"),
    LocalRegion("jashore", "যশোর", "যশোর সংবাদ"),
    LocalRegion("faridpur", "ফরিদপুর", "ফরিদপুর সংবাদ"),
    LocalRegion("dinajpur", "দিনাজপুর", "দিনাজপুর সংবাদ"),
    LocalRegion("noakhali", "নোয়াখালী", "নোয়াখালী সংবাদ"),
    LocalRegion("pabna", "পাবনা", "পাবনা সংবাদ"),
    LocalRegion("tangail", "টাঙ্গাইল", "টাঙ্গাইল সংবাদ"),
    LocalRegion("kushtia", "কুষ্টিয়া", "কুষ্টিয়া সংবাদ")
)

@Serializable
data class HomeCategoryPref(
    val id: String,
    val label: String,
    val query: String,
    val enabled: Boolean = true,
    val order: Int = 0
)

val DefaultHomeCategories = listOf(
    HomeCategoryPref("top", "আজকের গুরুত্বপূর্ণ", "", true, 0),
    HomeCategoryPref("bd", "বাংলাদেশ", "বাংলাদেশ", true, 1),
    HomeCategoryPref("intl", "আন্তর্জাতিক", "আন্তর্জাতিক", true, 2),
    HomeCategoryPref("tech", "প্রযুক্তি", "প্রযুক্তি", true, 3),
    HomeCategoryPref("science", "বিজ্ঞান", "বিজ্ঞান", true, 4),
    HomeCategoryPref("biz", "ব্যবসা/অর্থনীতি", "অর্থনীতি", true, 5),
    HomeCategoryPref("jobs", "চাকরি", "চাকরি", true, 6),
    HomeCategoryPref("sports", "খেলাধুলা", "খেলাধুলা", true, 7),
    HomeCategoryPref("ent", "বিনোদন", "বিনোদন", true, 8),
    HomeCategoryPref("health", "স্বাস্থ্য", "স্বাস্থ্য", true, 9),
    HomeCategoryPref("edu", "শিক্ষা", "শিক্ষা", true, 10)
)

@Serializable
enum class HomeFeedMode {
    TOP_STORIES,
    LATEST_NEWS
}

@Serializable
enum class LocalAreaAlertMode {
    DIGEST,
    IMPORTANT
}

