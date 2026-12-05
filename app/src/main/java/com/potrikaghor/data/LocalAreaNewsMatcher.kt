package com.potrikaghor.data

import com.potrikaghor.model.BangladeshDistrictLabelsBn
import com.potrikaghor.model.BangladeshDivisionLabelsBn
import com.potrikaghor.model.Coverage
import com.potrikaghor.model.NewsItem
import com.potrikaghor.model.PinnedLocalArea
import java.net.URI
import java.text.Normalizer
import java.util.Locale

private val LOCAL_BENGALI_SUFFIXES: Set<String> = setOf(
    "র", "ের", "ে", "য়", "য়ে", "তে", "কে", "ও", "ই",
    "েও", "য়ও", "য়েও", "টি", "টা", "টির", "গুলো", "গুলোর",
    "দের", "রা", "বাসী", "বাসীর", "বাসীকে", "বাসীরা", "স্থ", "ীয়"
).mapTo(LinkedHashSet()) { normalizeBengaliLocalText(it) }

private val GENERIC_QUERY_STOP_WORDS: Set<String> = setOf(
    "সংবাদ", "খবর", "নিউজ", "বিভাগ", "news", "update", "updates"
).mapTo(LinkedHashSet()) { normalizeBengaliLocalText(it).lowercase(Locale.ROOT) }

private val CUSTOM_AREA_GENERIC_SUFFIXES: List<String> = listOf(
    "উপজেলা", "পৌরসভা", "থানা", "জেলা", "বিভাগ", "সংবাদ", "খবর"
).map { normalizeBengaliLocalText(it) }

private val LOCAL_AREA_ALIASES_BY_CANONICAL: Map<String, List<String>> = mapOf(
    // Divisions & matching districts with alternate Bangla/English spellings
    "Dhaka" to listOf("ঢাকা", "dhaka", "dacca"),
    "Chittagong" to listOf("চট্টগ্রাম", "chittagong", "chattogram", "চাটগাঁ"),
    "Rajshahi" to listOf("রাজশাহী", "রাজশাহি", "rajshahi"),
    "Khulna" to listOf("খুলনা", "khulna"),
    "Barisal" to listOf("বরিশাল", "barisal", "barishal"),
    "Sylhet" to listOf("সিলেট", "sylhet"),
    "Rangpur" to listOf("রংপুর", "rangpur"),
    "Mymensingh" to listOf("ময়মনসিংহ", "mymensingh"),

    // Districts with common alternate spellings
    "Bagerhat" to listOf("বাগেরহাট", "bagerhat"),
    "Bandarban" to listOf("বান্দরবান", "bandarban"),
    "Barguna" to listOf("বরগুনা", "barguna"),
    "Bhola" to listOf("ভোলা", "bhola"),
    "Bogra" to listOf("বগুড়া", "বগুড়া", "bogra", "bogura"),
    "Brahmanbaria" to listOf("ব্রাহ্মণবাড়িয়া", "ব্রাহ্মণবাড়ীয়া", "brahmanbaria"),
    "Chandpur" to listOf("চাঁদপুর", "chandpur"),
    "Chapainawabganj" to listOf("চাঁপাইনবাবগঞ্জ", "চাঁপাই নবাবগঞ্জ", "chapainawabganj", "chapai nawabganj"),
    "Chuadanga" to listOf("চুয়াডাঙ্গা", "chuadanga"),
    "Comilla" to listOf("কুমিল্লা", "comilla", "cumilla"),
    "Cox's Bazar" to listOf("কক্সবাজার", "cox's bazar", "coxsbazar", "coxs bazar", "cox bazar"),
    "Dinajpur" to listOf("দিনাজপুর", "dinajpur"),
    "Faridpur" to listOf("ফরিদপুর", "faridpur"),
    "Feni" to listOf("ফেনী", "ফেনি", "feni"),
    "Gaibandha" to listOf("গাইবান্ধা", "gaibandha"),
    "Gazipur" to listOf("গাজীপুর", "গাজিপুর", "gazipur"),
    "Gopalganj" to listOf("গোপালগঞ্জ", "gopalganj"),
    "Habiganj" to listOf("হবিগঞ্জ", "habiganj"),
    "Jamalpur" to listOf("জামালপুর", "jamalpur"),
    "Jessore" to listOf("যশোর", "jessore", "jashore"),
    "Jhalokati" to listOf("ঝালকাঠি", "ঝালকাঠী", "jhalokati", "jhalakathi"),
    "Jhenaidah" to listOf("ঝিনাইদহ", "jhenaidah", "jhenidah"),
    "Joypurhat" to listOf("জয়পুরহাট", "joypurhat"),
    "Khagrachhari" to listOf("খাগড়াছড়ি", "khagrachhari", "khagrachari"),
    "Kishoreganj" to listOf("কিশোরগঞ্জ", "kishoreganj"),
    "Kurigram" to listOf("কুড়িগ্রাম", "kurigram"),
    "Kushtia" to listOf("কুষ্টিয়া", "কুস্টিয়া", "kushtia"),
    "Lakshmipur" to listOf("লক্ষ্মীপুর", "লক্ষিপুর", "lakshmipur", "laxmipur"),
    "Lalmonirhat" to listOf("লালমনিরহাট", "lalmonirhat"),
    "Madaripur" to listOf("মাদারীপুর", "মাদারিপুর", "madaripur"),
    "Magura" to listOf("মাগুরা", "magura"),
    "Manikganj" to listOf("মানিকগঞ্জ", "manikganj"),
    "Meherpur" to listOf("মেহেরপুর", "meherpur"),
    "Moulvibazar" to listOf("মৌলভীবাজার", "মৌলভিবাজার", "moulvibazar", "maulvibazar"),
    "Munshiganj" to listOf("মুন্সিগঞ্জ", "মুন্সীগঞ্জ", "munshiganj"),
    "Naogaon" to listOf("নওগাঁ", "naogaon"),
    "Narail" to listOf("নড়াইল", "narail"),
    "Narayanganj" to listOf("নারায়ণগঞ্জ", "নারায়নগঞ্জ", "narayanganj"),
    "Narsingdi" to listOf("নরসিংদী", "নরসিংদি", "narsingdi"),
    "Natore" to listOf("নাটোর", "natore"),
    "Netrokona" to listOf("নেত্রকোণা", "নেত্রকোনা", "netrokona", "netrakona"),
    "Nilphamari" to listOf("নীলফামারী", "নিলফামারী", "nilphamari"),
    "Noakhali" to listOf("নোয়াখালী", "নোয়াখালি", "noakhali"),
    "Pabna" to listOf("পাবনা", "pabna"),
    "Panchagarh" to listOf("পঞ্চগড়", "panchagarh"),
    "Patuakhali" to listOf("পটুয়াখালী", "পটুয়াখালি", "patuakhali"),
    "Pirojpur" to listOf("পিরোজপুর", "পিয়োজপুর", "পীরোজপুর", "pirojpur"),
    "Rajbari" to listOf("রাজবাড়ী", "রাজবাড়ি", "rajbari"),
    "Rangamati" to listOf("রাঙ্গামাটি", "রাঙামাটি", "rangamati"),
    "Satkhira" to listOf("সাতক্ষীরা", "সাতক্ষিরা", "satkhira"),
    "Shariatpur" to listOf("শরীয়তপুর", "শরিয়তপুর", "shariatpur"),
    "Sherpur" to listOf("শেরপুর", "sherpur"),
    "Sirajganj" to listOf("সিরাজগঞ্জ", "sirajganj"),
    "Sunamganj" to listOf("সুনামগঞ্জ", "sunamganj"),
    "Tangail" to listOf("টাঙ্গাইল", "tangail"),
    "Thakurgaon" to listOf("ঠাকুরগাঁও", "thakurgaon")
)

private data class DirectoryGeoMeta(
    val division: String?,
    val district: String?
)

internal data class LocalAreaMatchSpec(
    val singleWordTokens: Set<String>,
    val multiWordTokenLists: List<List<String>>,
    val asciiSlugAliases: Set<String>,
    val targetDivision: String?,
    val targetDistrict: String?,
    val allowDirectoryGeoMatch: Boolean
)

private val directoryGeoByHost: Map<String, DirectoryGeoMeta> by lazy {
    val map = HashMap<String, DirectoryGeoMeta>()
    for (entry in DirectoryRepository.allDirectoryEntries) {
        val div = entry.division?.trim()?.takeIf { it.isNotEmpty() }
        val dist = entry.district?.trim()?.takeIf { it.isNotEmpty() }
        if (div == null && dist == null) continue
        val host = extractNormalizedHost(entry.websiteUrl)
        if (host.isNotEmpty()) {
            map[host] = DirectoryGeoMeta(division = div, district = dist)
        }
    }
    map
}

private val directoryGeoBySourceName: Map<String, DirectoryGeoMeta> by lazy {
    val map = HashMap<String, DirectoryGeoMeta>()
    for (entry in DirectoryRepository.allDirectoryEntries) {
        val div = entry.division?.trim()?.takeIf { it.isNotEmpty() }
        val dist = entry.district?.trim()?.takeIf { it.isNotEmpty() }
        if (div == null && dist == null) continue
        val nameKey = normalizeBengaliLocalText(entry.newspaperName).lowercase(Locale.ROOT)
        if (nameKey.isNotEmpty()) {
            map[nameKey] = DirectoryGeoMeta(division = div, district = dist)
        }
    }
    map
}

internal fun normalizeBengaliLocalText(text: String): String {
    if (text.isEmpty()) return ""
    val nfc = Normalizer.normalize(text.trim(), Normalizer.Form.NFC)
    return nfc
        .replace("\u09AF\u09BC", "\u09DF") // য + ় -> য়
        .replace("\u09A1\u09BC", "\u09DC") // ড + ় -> ড়
        .replace("\u09A2\u09BC", "\u09DD") // ঢ + ় -> ঢ়
        .replace(Regex("\\s+"), " ")
        .trim()
}

private fun extractNormalizedHost(url: String): String {
    if (url.isBlank()) return ""
    return try {
        val host = URI(url.trim()).host?.lowercase(Locale.ROOT) ?: return ""
        host.removePrefix("www.")
    } catch (_: Exception) {
        ""
    }
}

private fun isAsciiLocalToken(token: String): Boolean {
    for (ch in token) {
        if (ch.code >= 128) return false
    }
    return true
}

internal fun wordMatchesLocationToken(word: String, targetToken: String): Boolean {
    if (word.isEmpty() || targetToken.isEmpty()) return false
    if (isAsciiLocalToken(targetToken)) {
        return word.equals(targetToken, ignoreCase = true)
    }
    if (word == targetToken) return true
    if (word.length > targetToken.length && word.startsWith(targetToken)) {
        val ending = word.substring(targetToken.length)
        return ending in LOCAL_BENGALI_SUFFIXES
    }
    return false
}

private fun containsLocationTokenSequence(words: List<String>, targetTokens: List<String>): Boolean {
    if (targetTokens.isEmpty() || words.size < targetTokens.size) return false
    if (targetTokens.size == 1) {
        val target = targetTokens[0]
        return words.any { wordMatchesLocationToken(it, target) }
    }
    val maxStart = words.size - targetTokens.size
    for (start in 0..maxStart) {
        var matched = true
        for (j in 0 until targetTokens.lastIndex) {
            val w = words[start + j]
            val t = targetTokens[j]
            val exact = if (isAsciiLocalToken(t)) w.equals(t, ignoreCase = true) else w == t
            if (!exact) {
                matched = false
                break
            }
        }
        if (matched && wordMatchesLocationToken(words[start + targetTokens.lastIndex], targetTokens.last())) {
            return true
        }
    }
    return false
}

internal fun buildLocalAreaMatchSpec(area: PinnedLocalArea): LocalAreaMatchSpec {
    val singleWords = LinkedHashSet<String>()
    val multiWordPhrases = ArrayList<List<String>>()
    val asciiSlugs = LinkedHashSet<String>()

    fun addAlias(rawAlias: String) {
        val normalized = normalizeBengaliLocalText(rawAlias)
        if (normalized.length < 2) return
        val tokens = splitNormalizedLocalWords(normalized)
        if (tokens.isEmpty()) return
        if (tokens.size == 1) {
            singleWords.add(tokens[0])
        } else {
            multiWordPhrases.add(tokens)
        }
        if (isAsciiLocalToken(normalized)) {
            val slug = normalized.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "")
            if (slug.length >= 3) {
                asciiSlugs.add(slug)
            }
        }
    }

    fun addCanonicalWithAliases(canonicalId: String, fallbackBn: String?) {
        LOCAL_AREA_ALIASES_BY_CANONICAL[canonicalId]?.forEach(::addAlias)
        addAlias(canonicalId)
        fallbackBn?.let(::addAlias)
    }

    when {
        area.isCustomArea -> {
            val rawLabel = normalizeBengaliLocalText(area.labelBn)
            addAlias(rawLabel)
            var stripped = rawLabel
            for (suffix in CUSTOM_AREA_GENERIC_SUFFIXES) {
                if (stripped.endsWith(" $suffix") && stripped.length > suffix.length + 2) {
                    stripped = stripped.removeSuffix(" $suffix").trim()
                    addAlias(stripped)
                }
            }
        }

        !area.district.isNullOrBlank() -> {
            val dist = area.district.trim()
            addCanonicalWithAliases(dist, BangladeshDistrictLabelsBn[dist] ?: area.labelBn)
        }

        !area.division.isNullOrBlank() -> {
            val div = area.division.trim()
            addCanonicalWithAliases(div, BangladeshDivisionLabelsBn[div] ?: area.labelBn.removeSuffix(" বিভাগ"))
            // A division-level pin should also match articles from or about districts within that division.
            DirectoryRepository.getDistrictOptions()
                .filter { it.divisionId.equals(div, ignoreCase = true) }
                .forEach { distOpt ->
                    addCanonicalWithAliases(distOpt.districtId, distOpt.labelBn)
                }
        }

        else -> {
            addAlias(area.labelBn)
        }
    }

    return LocalAreaMatchSpec(
        singleWordTokens = singleWords,
        multiWordTokenLists = multiWordPhrases.distinct(),
        asciiSlugAliases = asciiSlugs,
        targetDivision = area.division?.takeIf { it.isNotBlank() && !area.isCustomArea },
        targetDistrict = area.district?.takeIf { it.isNotBlank() && !area.isCustomArea },
        allowDirectoryGeoMatch = !area.isCustomArea && (!area.district.isNullOrBlank() || !area.division.isNullOrBlank())
    )
}

private fun matchesDirectoryGeo(item: NewsItem, spec: LocalAreaMatchSpec): Boolean {
    if (!spec.allowDirectoryGeoMatch) return false
    val sourceHost = extractNormalizedHost(item.sourceUrl)
    val linkHost = extractNormalizedHost(item.link)
    val sourceKey = normalizeBengaliLocalText(item.source).lowercase(Locale.ROOT)
    val meta = directoryGeoByHost[sourceHost]
        ?: directoryGeoByHost[linkHost]
        ?: directoryGeoBySourceName[sourceKey]
        ?: return false

    return when {
        !spec.targetDistrict.isNullOrBlank() ->
            meta.district.equals(spec.targetDistrict, ignoreCase = true)
        !spec.targetDivision.isNullOrBlank() ->
            meta.division.equals(spec.targetDivision, ignoreCase = true)
        else -> false
    }
}

private fun matchesUrlPathAlias(link: String, spec: LocalAreaMatchSpec): Boolean {
    if (link.isBlank() || spec.asciiSlugAliases.isEmpty()) return false
    if (link.contains("news.google.com", ignoreCase = true)) return false
    val path = try {
        URI(link.trim()).path?.lowercase(Locale.ROOT) ?: ""
    } catch (_: Exception) {
        link.lowercase(Locale.ROOT)
    }
    if (path.isEmpty()) return false
    val segments = path.split('/', '-', '_', '.', '?')
    return segments.any { seg -> seg.length >= 3 && seg in spec.asciiSlugAliases }
}

private fun splitNormalizedLocalWords(text: String): List<String> {
    if (text.isBlank()) return emptyList()
    return splitIntoCategoryWords(normalizeBengaliLocalText(text))
        .map { normalizeBengaliLocalText(it).lowercase(Locale.ROOT) }
        .filter { it.isNotEmpty() }
}

private fun matchesSpecInText(text: String, spec: LocalAreaMatchSpec): Boolean {
    if (text.isBlank()) return false
    val words = splitNormalizedLocalWords(text)
    if (words.isEmpty()) return false
    for (target in spec.singleWordTokens) {
        if (words.any { wordMatchesLocationToken(it, target) }) {
            return true
        }
    }
    for (phrase in spec.multiWordTokenLists) {
        if (containsLocationTokenSequence(words, phrase)) {
            return true
        }
    }
    return false
}

internal fun matchesLocalArea(item: NewsItem, area: PinnedLocalArea): Boolean {
    val spec = buildLocalAreaMatchSpec(area)
    return matchesLocalAreaWithSpec(item, spec)
}

private fun matchesLocalAreaWithSpec(item: NewsItem, spec: LocalAreaMatchSpec): Boolean {
    if (matchesDirectoryGeo(item, spec)) return true
    if (matchesSpecInText(item.title, spec)) return true
    if (matchesSpecInText(item.snippet, spec)) return true
    if (matchesSpecInText(item.source, spec)) return true
    if (item.categoryId.isNotBlank() && !item.categoryId.equals("all", ignoreCase = true)) {
        if (matchesSpecInText(item.categoryId, spec)) return true
    }
    if (matchesUrlPathAlias(item.link, spec)) return true
    return false
}

fun filterItemsForLocalArea(items: List<NewsItem>, area: PinnedLocalArea?): List<NewsItem> {
    if (area == null || items.isEmpty()) return items
    val spec = buildLocalAreaMatchSpec(area)
    return items.mapNotNull { item ->
        if (!matchesLocalAreaWithSpec(item, spec)) {
            null
        } else if (item.related.isEmpty()) {
            item
        } else {
            val filteredRelated = item.related.filter { matchesLocalAreaWithSpec(it, spec) }
            if (filteredRelated.size == item.related.size) item else item.copy(related = filteredRelated)
        }
    }
}

fun filterCoverageForLocalArea(coverages: List<Coverage>, area: PinnedLocalArea?): List<Coverage> {
    if (area == null || coverages.isEmpty()) return coverages
    val spec = buildLocalAreaMatchSpec(area)
    return coverages.mapNotNull { cov ->
        val primary = cov.items.firstOrNull() ?: return@mapNotNull null
        if (!matchesLocalAreaWithSpec(primary, spec)) {
            null
        } else if (cov.items.size == 1) {
            cov
        } else {
            val matchedRelated = cov.items.drop(1).filter { matchesLocalAreaWithSpec(it, spec) }
            if (matchedRelated.size == cov.items.size - 1) {
                cov
            } else {
                Coverage(listOf(primary) + matchedRelated)
            }
        }
    }
}

internal fun extractMeaningfulSearchKeywords(query: String): List<String> {
    val rawTokens = splitNormalizedLocalWords(query).filter { it.length >= 2 }
    if (rawTokens.isEmpty()) return emptyList()
    val filtered = rawTokens.filter { tok ->
        tok !in GENERIC_QUERY_STOP_WORDS
    }
    return filtered.ifEmpty { rawTokens }
}

internal fun matchesSearchQueryKeywords(item: NewsItem, keywords: List<String>): Boolean {
    if (keywords.isEmpty()) return true
    val combinedWords = buildList {
        addAll(splitNormalizedLocalWords(item.title))
        addAll(splitNormalizedLocalWords(item.snippet))
        addAll(splitNormalizedLocalWords(item.source))
        if (item.categoryId.isNotBlank() && !item.categoryId.equals("all", ignoreCase = true)) {
            addAll(splitNormalizedLocalWords(item.categoryId))
        }
    }
    if (combinedWords.isEmpty()) return false
    return keywords.all { kw ->
        val target = normalizeBengaliLocalText(kw).lowercase(Locale.ROOT)
        combinedWords.any { wordMatchesLocationToken(it, target) }
    }
}
