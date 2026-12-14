package com.careear.analyzer.data.analysis

import com.careear.analyzer.data.model.JobAnalysis
import com.careear.analyzer.data.model.SavedAnalysis
import com.careear.analyzer.data.model.companyScore
import com.careear.analyzer.data.model.overallScore
import com.careear.analyzer.data.util.PersianText

/** An analysis as plain text, for the clipboard: readable in a chat or a note, empty parts left out. */
object AnalysisText {
    fun of(saved: SavedAnalysis, siteName: String? = null): String {
        val a = saved.analysis
        val c = a.company
        fun n(v: Int) = PersianText.toPersianDigits(v.toString())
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

        line("تحلیل آگهی: ${saved.job.title}")
        listOfNotNull(saved.job.company, siteName?.let { "از $it" }).takeIf { it.isNotEmpty() }?.let { line(it.joinToString("، ")) }
        line("برای «${saved.targetRole}»، ${PersianText.formatJalali(saved.createdAt)}")
        line("")
        line("امتیاز کلی: ${n(a.overallScore)}٪")
        a.companyScore?.let { line("تطابق رزومه: ${n(a.score)}٪ · اعتبار شرکت: ${n(it)}٪") }
        a.breakdown?.let { b ->
            line("مهارت‌ها ${n(b.skills)}٪ · سابقه ${n(b.experience)}٪ · سطح ${n(b.seniority)}٪ · حوزهٔ کاری ${n(b.domain)}٪")
        }
        a.decision?.let { d -> line("پیشنهاد: ${d.label}" + d.reason.trim().takeIf { it.isNotEmpty() }?.let { "؛ $it" }.orEmpty()) }
        a.chance?.let { ch -> line("شانس پاسخ: ${n(ch.score)}٪" + ch.reason.trim().takeIf { it.isNotEmpty() }?.let { "؛ $it" }.orEmpty()) }
        para("جمع‌بندی", a.verdict)

        section("نیازمندی‌ها", a.requirements.map { r ->
            val mark = when (r.status) { "met" -> "✓"; "partial" -> "≈"; else -> "✗" }
            "$mark ${r.item.trim()}" + r.evidence.trim().takeIf { it.isNotEmpty() }?.let { " ($it)" }.orEmpty()
        })
        section("نقاط قوت", a.strengths)
        section("کمبودها", a.gaps)
        section("پیشنهاد برای رزومه", a.resumeTips)
        section("نشانه‌ها", a.signals.map { s -> listOf(s.label, s.text).filter { it.isNotBlank() }.joinToString(": ") })
        para("حقوق", a.salaryAdvice)

        para("شرکت", c.summary)
        para("دربارهٔ همین نقش", c.forTargetRole)
        para("حقوق از نگاه کارکنان", c.salary)
        para("مصاحبه از نگاه کارکنان", c.interview)
        section("هشدارها", c.redFlags)
        section("سؤال‌های احتمالی مصاحبه", a.interviewQuestions)

        saved.job.url.takeIf { it.isNotBlank() }?.let { line(""); line("آگهی: $it") }
        return out.toString().trimEnd()
    }

}
