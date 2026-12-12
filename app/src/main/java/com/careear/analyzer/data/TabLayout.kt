package com.careear.analyzer.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The two halves of the app: job ads (boards and public sources) and freelance projects. */
enum class Section(val label: String, val about: String) {
    Jobs("آگهی‌های استخدام", "جابینجا، جاب‌ویژن، دیوار، تلگرام و بقیهٔ سایت‌های کاریابی"),
    Freelance("پروژه‌های فریلنسری", "پونیشا و کارلنسر؛ اگر فریلنسر نیستید خاموشش کنید"),
    ;

    companion object {
        fun of(kind: SiteKind) = if (kind == SiteKind.Freelance) Freelance else Jobs
    }
}

/** What the user chose for the search tabs: their order, single tabs hidden, whole sections off. */
data class Layout(
    val order: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val sectionsOff: Set<Section> = emptySet(),
) {
    fun sectionOn(kind: SiteKind) = Section.of(kind) !in sectionsOff

    /** Shown in search: the section is on and the tab isn't hidden. */
    fun shows(site: JobSite) = sectionOn(site.kind) && site.id !in hidden

    /** [sites] in the user's order; sites they never moved keep their place after the ordered ones. */
    fun sorted(sites: List<JobSite>): List<JobSite> {
        val rank = order.withIndex().associate { (i, id) -> id to i }
        return sites.withIndex().sortedWith(compareBy({ rank[it.value.id] ?: (order.size + it.index) }, { it.index })).map { it.value }
    }

    /** The search tabs, in order. */
    fun tabs(sites: List<JobSite>) = sorted(sites).filter(::shows)

    /** Moves [id] one place up (-1) or down (+1) within [sites] as currently ordered. */
    fun move(sites: List<JobSite>, id: String, by: Int): Layout {
        val ids = sorted(sites).map { it.id }.toMutableList()
        val from = ids.indexOf(id)
        val to = from + by
        if (from < 0 || to !in ids.indices) return this
        ids.add(to, ids.removeAt(from))
        // Keep ids of sites not in [sites] (e.g. not connected now) where they were.
        return copy(order = ids + order.filterNot { it in ids })
    }
}

/** Stores the search tab [Layout]; edited in settings, read by search and the background checks. */
class TabLayout(context: Context) {
    private val prefs = context.getSharedPreferences("tab_layout", Context.MODE_PRIVATE)
    private val _layout = MutableStateFlow(
        Layout(
            order = prefs.getString(KEY_ORDER, null)?.split(',')?.filter { it.isNotBlank() }.orEmpty(),
            hidden = prefs.getStringSet(KEY_HIDDEN, emptySet())!!.toSet(),
            sectionsOff = prefs.getStringSet(KEY_OFF, emptySet())!!.mapNotNull { s -> Section.entries.firstOrNull { it.name == s } }.toSet(),
        ),
    )
    val layout: StateFlow<Layout> = _layout.asStateFlow()

    fun setSection(section: Section, on: Boolean) = save(_layout.value.let { it.copy(sectionsOff = if (on) it.sectionsOff - section else it.sectionsOff + section) })
    fun setShown(id: String, on: Boolean) = save(_layout.value.let { it.copy(hidden = if (on) it.hidden - id else it.hidden + id) })
    fun move(sites: List<JobSite>, id: String, by: Int) = save(_layout.value.move(sites, id, by))
    fun reset() = save(Layout())

    private fun save(l: Layout) {
        prefs.edit()
            .putString(KEY_ORDER, l.order.joinToString(","))
            .putStringSet(KEY_HIDDEN, l.hidden)
            .putStringSet(KEY_OFF, l.sectionsOff.map { it.name }.toSet())
            .apply()
        _layout.value = l
    }

    private companion object {
        const val KEY_ORDER = "order"
        const val KEY_HIDDEN = "hidden"
        const val KEY_OFF = "sections_off"
    }
}
