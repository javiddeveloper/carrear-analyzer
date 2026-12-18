package com.careear.analyzer.data.filters

import android.content.Context
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.SourceSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** One choice of a site's own search filter; [value] "" is the site's default. */
data class FilterOption(val value: String, val label: String)

/** A filter the site's own search has (sent to the site, so it changes what the search returns). */
data class FilterGroup(val key: String, val title: String, val options: List<FilterOption>, val note: String? = null)

/**
 * The filters each site's search offers, shown in that tab's filter sheet above the filters every
 * tab shares. A site with none here only gets the shared ones.
 */
object SiteFilterSpecs {
    val LINKEDIN = listOf(
        FilterGroup("content", "جستجو در", listOf(FilterOption("", "آگهی‌ها و پست‌ها"), FilterOption("jobs", "فقط آگهی‌ها"), FilterOption("posts", "فقط پست‌های استخدام")),
            note = "پست‌ها فقط با ورود به لینکدین می‌آیند."),
        FilterGroup("place", "مکان آگهی‌ها", listOf(
            FilterOption("", "همه‌جا"), FilterOption("Germany", "آلمان"), FilterOption("Netherlands", "هلند"),
            FilterOption("United Arab Emirates", "امارات"), FilterOption("Turkey", "ترکیه"), FilterOption("Canada", "کانادا"),
            FilterOption("United Kingdom", "انگلستان"), FilterOption("United States", "آمریکا"),
        ), note = "لینکدین آگهی با محل ایران ندارد. مکان دیگر را در «منابع جستجو» بنویسید."),
        FilterGroup("workplace", "محل کار", listOf(FilterOption("", "پیش‌فرض"), FilterOption("2", "دورکاری"), FilterOption("3", "ترکیبی"), FilterOption("1", "حضوری")),
            note = "«پیش‌فرض»: با «همه‌جا» فقط دورکاری، با یک کشور همه."),
        FilterGroup("time", "زمان انتشار", listOf(FilterOption("", "هر زمان"), FilterOption("r86400", "۲۴ ساعت اخیر"), FilterOption("r604800", "هفتهٔ اخیر"), FilterOption("r2592000", "ماه اخیر"))),
        FilterGroup("level", "سطح تجربه", listOf(
            FilterOption("", "همه"), FilterOption("1", "کارآموزی"), FilterOption("2", "تازه‌کار"), FilterOption("3", "کاردان"),
            FilterOption("4", "میانی و ارشد"), FilterOption("5", "مدیر"), FilterOption("6", "مدیر ارشد"),
        )),
        FilterGroup("type", "نوع همکاری", listOf(
            FilterOption("", "همه"), FilterOption("F", "تمام‌وقت"), FilterOption("P", "پاره‌وقت"), FilterOption("C", "قراردادی"),
            FilterOption("T", "موقت"), FilterOption("I", "کارآموزی"),
        )),
    )

    fun of(siteId: String): List<FilterGroup> = when (siteId) {
        JobSites.LINKEDIN.id -> LINKEDIN
        else -> emptyList()
    }
}

/** What the user picked in each site's own filters; LinkedIn's place is the one the sources settings keep. */
class SiteFilterStore(context: Context, private val sources: SourceSettings) {
    private val prefs = context.getSharedPreferences("site_filters", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), MapSerializer(String.serializer(), String.serializer()))
    private val _values = MutableStateFlow(prefs.getString(KEY, null)?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() } ?: emptyMap())
    val values: StateFlow<Map<String, Map<String, String>>> = _values.asStateFlow()

    private val _version = MutableStateFlow(0)
    /** Bumped on every change, LinkedIn's place included. */
    val version: StateFlow<Int> = _version.asStateFlow()

    /** The site's choices, defaults left out. */
    fun of(siteId: String): Map<String, String> {
        val own = _values.value[siteId].orEmpty()
        val all = if (siteId == JobSites.LINKEDIN.id) own + ("place" to sources.linkedinLocation.value) else own
        return all.filterValues { it.isNotEmpty() }
    }

    fun set(siteId: String, key: String, value: String) {
        if (siteId == JobSites.LINKEDIN.id && key == "place") sources.setLinkedinLocation(value)
        else {
            val site = _values.value[siteId].orEmpty().let { if (value.isEmpty()) it - key else it + (key to value) }
            val next = if (site.isEmpty()) _values.value - siteId else _values.value + (siteId to site)
            _values.value = next
            prefs.edit().putString(KEY, json.encodeToString(serializer, next)).apply()
        }
        _version.value++
    }

    fun clear(siteId: String) = SiteFilterSpecs.of(siteId).forEach { set(siteId, it.key, "") }

    private companion object { const val KEY = "values" }
}
