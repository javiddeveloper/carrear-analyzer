package com.careear.analyzer.data.analysis

import com.careear.analyzer.data.model.SavedAnalysis
import com.careear.analyzer.data.model.companyScore
import com.careear.analyzer.data.model.overallScore
import com.careear.analyzer.data.util.PersianText

/**
 * An analysis as plain text, for the clipboard or the share sheet: the whole report, or one of its
 * parts (one per report tab). Readable in a chat or a note; empty parts are left out.
 */
object AnalysisText {
    /** The report's parts, in the order of its tabs. */
    enum class Part(val label: String) {
        Summary("خلاصه"), Requirements("نیازمندی‌ها"), Fit("قوت و کمبود"), Company("شرکت"), LinkedIn("لینکدین"), Reviews("تجربه‌ها"), Interview("مصاحبه")
    }

    /** The whole report (without the reviews' full texts, which would bury the rest). */
    fun of(saved: SavedAnalysis, siteName: String? = null): String = build(saved, siteName, null) {
        listOf(Part.Summary, Part.Requirements, Part.Fit, Part.Company, Part.LinkedIn, Part.Interview).forEach { write(it, saved, emptyMap()) }
    }

    /**
     * One part, under the ad's name so it still makes sense on its own. [fullTexts] are reviews'
     * whole texts by link, for analyses that kept only an excerpt.
     */
    fun part(saved: SavedAnalysis, part: Part, siteName: String? = null, fullTexts: Map<String, String> = emptyMap()): String =
        build(saved, siteName, part) { write(part, saved, fullTexts) }

    private class Writer {
        val out = StringBuilder()
        fun line(s: String) { out.append(s).append('\n') }
        fun section(title: String, items: List<String>) {
            val list = items.map { it.trim() }.filter { it.isNotEmpty() }
            if (list.isEmpty()) return
            line(""); line("$title:")
            list.forEach { line("• $it") }
        }
        fun para(title: String, text: String) {
            if (text.isBlank()) return
            line(""); line("$title:"); line(text.trim())
        }
    }

    private fun n(v: Int) = PersianText.toPersianDigits(v.toString())
    private fun n(v: Float) = PersianText.toPersianDigits(if (v % 1f == 0f) v.toInt().toString() else "%.1f".format(java.util.Locale.US, v))

    private fun build(saved: SavedAnalysis, siteName: String?, part: Part?, body: Writer.() -> Unit): String {
        val w = Writer()
        w.line(if (part == null) "تحلیل آگهی: ${saved.job.title}" else "${part.label} · تحلیل آگهی «${saved.job.title}»")
        listOfNotNull(saved.job.company, siteName?.let { "از $it" }).takeIf { it.isNotEmpty() }?.let { w.line(it.joinToString("، ")) }
        w.line("برای «${saved.targetRole}»، ${PersianText.formatJalali(saved.createdAt)}")
        val before = w.out.length
        w.body()
        if (w.out.length == before) { w.line(""); w.line("چیزی در این بخش نیست.") }
        saved.job.url.takeIf { it.isNotBlank() }?.let { w.line(""); w.line("آگهی: $it") }
        return w.out.toString().trimEnd()
    }

    private fun Writer.write(part: Part, saved: SavedAnalysis, fullTexts: Map<String, String>) {
        val a = saved.analysis
        val c = a.company
        when (part) {
            Part.Summary -> {
                line("")
                line("امتیاز کلی: ${n(a.overallScore)}٪")
                a.companyScore?.let { line("تطابق رزومه: ${n(a.score)}٪ · اعتبار شرکت: ${n(it)}٪") }
                a.breakdown?.let { b ->
                    line("مهارت‌ها ${n(b.skills)}٪ · سابقه ${n(b.experience)}٪ · سطح ${n(b.seniority)}٪ · حوزهٔ کاری ${n(b.domain)}٪")
                }
                a.decision?.let { d -> line("پیشنهاد: ${d.label}" + d.reason.trim().takeIf { it.isNotEmpty() }?.let { "؛ $it" }.orEmpty()) }
                a.chance?.let { ch -> line("شانس پاسخ: ${n(ch.score)}٪" + ch.reason.trim().takeIf { it.isNotEmpty() }?.let { "؛ $it" }.orEmpty()) }
                para("جمع‌بندی", a.verdict)
                section("نشانه‌ها", a.signals.map { s -> listOf(s.label, s.text).filter { it.isNotBlank() }.joinToString(": ") })
                para("حقوق پیشنهادی", a.salaryAdvice)
            }
            Part.Requirements -> section("نیازمندی‌ها", a.requirements.map { r ->
                val mark = when (r.status) { "met" -> "✓"; "partial" -> "≈"; else -> "✗" }
                "$mark ${r.item.trim()}" + r.evidence.trim().takeIf { it.isNotEmpty() }?.let { " ($it)" }.orEmpty()
            })
            Part.Fit -> {
                section("نقاط قوت", a.strengths)
                section("کمبودها", a.gaps)
                section("پیشنهاد برای رزومه", a.resumeTips)
            }
            Part.Company -> {
                c.sentiment?.takeIf { it.total > 0 }?.let { s ->
                    line(""); line("نظر کارکنان: ${n(s.positive)} مثبت، ${n(s.neutral)} بی‌طرف، ${n(s.negative)} منفی")
                }
                para("شرکت", c.summary)
                para("دربارهٔ همین نقش", c.forTargetRole)
                para("حقوق از نگاه کارکنان", c.salary)
                para("مصاحبه از نگاه کارکنان", c.interview)
                section("هشدارها", c.redFlags)
            }
            Part.LinkedIn -> a.linkedInReport?.let { lr ->
                if (lr.professionalismScore > 0) {
                    line("")
                    line("سطح حرفه‌ای بودن تیم: ${n(lr.professionalismScore)}٪" + lr.professionalismLevel.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty())
                }
                para("جمع‌بندی لینکدین", lr.overallVerdict)
                para("حرفه‌ای بودن تیم", lr.professionalismSummary)
                section("نشانه‌های حرفه‌ای بودن", lr.professionalismSignals)
                para("روند رشد و استخدام", lr.growthSummary)
                para("افراد تازه‌استخدام‌شده", lr.recentHiresSummary)
                para("سابقه و ماندگاری هم‌گروهی‌ها", lr.tenureSummary)
                para("سیگنال خروج و ماندگاری", lr.turnoverSignal)
                para("روحیات و فضای تیم (از روی کامنت‌ها)", lr.cultureSummary)
                section("نشانه‌های مثبت لینکدین", lr.greenFlags)
                section("هشدارهای لینکدین", lr.redFlags)
            }
            Part.Reviews -> saved.reviews.forEachIndexed { i, r ->
                line("")
                val head = listOfNotNull(
                    r.title?.takeIf { it.isNotBlank() }, r.position?.takeIf { it.isNotBlank() },
                    r.rating?.let { "امتیاز ${n(it)} از ۵" }, r.dateText?.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                line("${n(i + 1)}. ${head.ifBlank { "تجربه" }}")
                val text = r.body.ifBlank { r.url?.let(fullTexts::get) ?: r.snippet }.trim()
                if (text.isNotEmpty()) line(text)
                r.url?.takeIf { it.isNotBlank() }?.let { line(it) }
            }
            Part.Interview -> section("سؤال‌های احتمالی مصاحبه", a.interviewQuestions)
        }
    }
}
