package com.careear.analyzer.data.util

import java.util.Calendar
import java.util.TimeZone

/** Helpers for Persian text: digits, Jalali dates and company-name matching. */
object PersianText {

    private val MONTHS = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )

    /** Persian/Arabic-Indic digits and decimal separator to ASCII. */

    /** "۸ آذر ۱۴۰۵" → epoch millis (UTC midnight), or null if it isn't such a date. */
    fun parseJalaliText(text: String): Long? {
        val m = Regex("""(\d{1,2})\s+(\S+)\s+(\d{4})""").find(toLatinDigits(text)) ?: return null
        val month = MONTHS.indexOf(m.groupValues[2].replace('ي', 'ی')) + 1
        if (month == 0) return null
        return jalaliToEpochMillis(m.groupValues[3].toInt(), month, m.groupValues[1].toInt())
    }

    /**
     * Age in days of a card's posting time as the sites show it: «امروز», «دیروز», «۳ روز پیش»,
     * «۱ هفته قبل», «بیش از ۱ ماه قبل», «More Than a Month», or a date like «۸ آذر ۱۴۰۵».
     * Null when there is no text or it can't be read.
     */
    fun postedAgeDays(text: String?, nowMillis: Long = System.currentTimeMillis()): Int? {
        if (text.isNullOrBlank()) return null
        val t = toLatinDigits(text).lowercase()
        val n = Regex("""\d+""").find(t)?.value?.toIntOrNull() ?: 1
        return when {
            Regex("دقیقه|ساعت|لحظ|امروز|همین الان|today|minute|hour|just now").containsMatchIn(t) -> 0
            Regex("دیروز|yesterday").containsMatchIn(t) -> 1
            Regex("سال|year").containsMatchIn(t) -> 365 * n
            // «بیش از ۱ ماه» / «More Than a Month»: at least a month.
            Regex("ماه|month").containsMatchIn(t) -> 30 * n
            Regex("هفته|week").containsMatchIn(t) -> 7 * n
            Regex("روز|day").containsMatchIn(t) -> n
            else -> parseJalaliText(text)?.let { ((nowMillis - it) / 86_400_000L).toInt().coerceAtLeast(0) }
        }
    }

    /** Jalali (Persian calendar) date → epoch millis at UTC midnight. */
    fun jalaliToEpochMillis(jy: Int, jm: Int, jd: Int): Long {
        val (gy, gm, gd) = jalaliToGregorian(jy, jm, jd)
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).run {
            clear()
            set(gy, gm - 1, gd)
            timeInMillis
        }
    }

    /** Epoch millis → "۲۰ مهر ۱۴۰۵" (Tehran time). */
    fun formatJalali(epochMillis: Long): String {
        val c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran")).apply { timeInMillis = epochMillis }
        val (jy, jm, jd) = gregorianToJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
        return toPersianDigits("$jd ${MONTHS[jm - 1]} $jy")
    }

    private val EN_MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private const val EN_MONTH = """(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\.?"""
    private val FULL_DATE = Regex("""\b$EN_MONTH\s+(\d{1,2}),?\s+((?:19|20)\d\d)\b""", RegexOption.IGNORE_CASE)
    private val MONTH_YEAR = Regex("""\b$EN_MONTH\s+((?:19|20)\d\d)\b""", RegexOption.IGNORE_CASE)
    private val ISO_DATE = Regex("""\b((?:19|20)\d\d)-(\d{1,2})-(\d{1,2})\b""")
    private val ISO_MONTH = Regex("""\b((?:19|20)\d\d)-(\d{1,2})\b""")
    private val BARE_YEAR = Regex("""(?<![\d/.,])((?:19[3-9]|20\d)\d)(?![\d/.,])""")

    private fun enMonth(s: String) = EN_MONTHS.indexOf(s.take(3).lowercase()) + 1

    /** Gregorian year and month → «دی ۱۴۰۲» (by the month's middle day). */
    fun shamsiMonth(gy: Int, gm: Int): String {
        val (jy, jm, _) = gregorianToJalali(gy, gm, 15)
        return toPersianDigits("${MONTHS[jm - 1]} $jy")
    }

    /**
     * The one way the app writes a Gregorian date: every date inside [text] in the solar calendar,
     * digits in Persian. «Jan 2024 - Present» → «دی ۱۴۰۲ - Present», «Dec 18, 2026» → «۲۷ آذر ۱۴۰۵»,
     * «2025-12» → «آذر ۱۴۰۴», a lone year «2018» → «۱۳۹۷» (the solar year most of it falls in).
     * Other words are left as they are.
     */
    fun shamsi(text: String): String {
        var t = FULL_DATE.replace(text) { m ->
            val (jy, jm, jd) = gregorianToJalali(m.groupValues[3].toInt(), enMonth(m.groupValues[1]), m.groupValues[2].toInt())
            "$jd ${MONTHS[jm - 1]} $jy"
        }
        t = MONTH_YEAR.replace(t) { m -> shamsiMonth(m.groupValues[2].toInt(), enMonth(m.groupValues[1])) }
        t = ISO_DATE.replace(t) { m ->
            val (jy, jm, jd) = gregorianToJalali(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            "$jd ${MONTHS[jm - 1]} $jy"
        }
        t = ISO_MONTH.replace(t) { m -> m.groupValues[2].toInt().takeIf { it in 1..12 }?.let { shamsiMonth(m.groupValues[1].toInt(), it) } ?: m.value }
        t = BARE_YEAR.replace(t) { m -> (m.value.toInt() - 621).toString() }
        return toPersianDigits(t)
    }

    private val AGO_LONG = Regex("""(?i)^(?:reposted\s+)?(\d+)\s+(second|minute|hour|day|week|month|year)s?\s+ago$""")
    private val AGO_SHORT = Regex("""^(\d+)\s*(s|m|min|h|d|w|mo|yr|y)\b""")

    /** «2 weeks ago», «4h», «1mo» → «۲ هفته پیش»; anything else is returned unchanged. */
    fun relative(s: String?): String? {
        val t = s?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val (n, u) = AGO_LONG.find(t)?.let { it.groupValues[1] to it.groupValues[2].lowercase() }
            ?: AGO_SHORT.find(t)?.let { it.groupValues[1] to it.groupValues[2] } ?: return t
        val unit = when (u) {
            "second", "s" -> "ثانیه"; "minute", "m", "min" -> "دقیقه"; "hour", "h" -> "ساعت"; "day", "d" -> "روز"
            "week", "w" -> "هفته"; "month", "mo" -> "ماه"; else -> "سال"
        }
        return toPersianDigits("$n $unit پیش")
    }

    /** This year in the solar calendar (Tehran time). */
    fun currentSolarYear(nowMillis: Long = System.currentTimeMillis()): Int {
        val c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran")).apply { timeInMillis = nowMillis }
        return gregorianToJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)).first
    }

    fun toLatinDigits(s: String): String = buildString(s.length) {
        for (c in s) append(
            when (c) { in '۰'..'۹' -> '0' + (c - '۰'); in '٠'..'٩' -> '0' + (c - '٠'); else -> c },
        )
    }

    /**
     * A monthly salary in millions of tomans from how ads write it: «۲۰ تا ۳۰ میلیون تومان»,
     * «حداکثر ۲۵ میلیون», «از ۳۰,۰۰۰,۰۰۰ تومان», «۲۰ - ۳۰ م». Null for «توافقی» or no number.
     * Returns (min, max); a single figure is both.
     */
    fun salaryMillions(text: String): Pair<Float, Float>? {
        val t = toLatinDigits(text).replace("٬", ",").replace("،", " ")
        if (!SALARY_HINT.containsMatchIn(t)) return null
        val nums = NUMBER.findAll(t).mapNotNull { m ->
            val raw = m.value.replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
            val unit = t.substring(m.range.last + 1).trimStart().take(8)
            when {
                unit.startsWith("میلیارد") -> raw * 1000
                unit.startsWith("میلیون") || unit.startsWith("م ") || unit == "م" -> raw
                raw >= 1_000_000 && unit.startsWith("ریال") -> raw / 10_000_000
                raw >= 1_000_000 -> raw / 1_000_000
                raw in 1.0..500.0 -> raw // «۲۰ - ۳۰» next to «میلیون تومان»
                else -> null
            }?.toFloat()
        }.filter { it in 1f..2000f }.toList()
        if (nums.isEmpty()) return null
        return nums.min() to nums.max()
    }

    private val SALARY_HINT = Regex("""تومان|میلیون|ریال|حقوق|دستمزد""")
    private val NUMBER = Regex("""\d[\d,]*(\.\d+)?""")

    fun toPersianDigits(s: String): String = buildString(s.length) {
        for (c in s) append(if (c in '0'..'9') '۰' + (c - '0') else c)
    }

    /** Standard Gregorian → Jalali conversion (same algorithm as jalaali-js). */
    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gDm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 + gd + gDm[gm - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
        val jd = 1 + if (days < 186) days % 31 else (days - 186) % 30
        return Triple(jy, jm, jd)
    }

    /** Standard Jalali → Gregorian conversion (same algorithm as jalaali-js). */
    fun jalaliToGregorian(jy0: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jy = jy0 + 1595
        var days = -355668 + 365 * jy + (jy / 33) * 8 + ((jy % 33) + 3) / 4 + jd +
            if (jm < 7) (jm - 1) * 31 else (jm - 7) * 30 + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            days--
            gy += 100 * (days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val leap = (gy % 4 == 0 && gy % 100 != 0) || gy % 400 == 0
        val monthDays = intArrayOf(0, 31, if (leap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 0
        while (gm < 13 && gd > monthDays[gm]) {
            gd -= monthDays[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    /** Lower-cased, Arabic letters unified, no spaces/ZWNJ/punctuation and no "شرکت"; for name matching. */
    fun normalizeName(s: String): String = s.lowercase()
        .replace(Regex("[\u064B-\u0652\u0670]"), "") // harakat: «رُهام» = «رهام»
        .replace('ي', 'ی').replace('ك', 'ک').replace('ة', 'ه')
        .replace(Regex("""شرکت|گروه|company|co\.|ltd|inc"""), "")
        .replace(Regex("""[\s‌‏\-_.,،|()\[\]"'«»]+"""), "")

    /**
     * Names to look a company up by. Job sites often write "نام فارسی | English Name";
     * each part is tried on its own.
     */
    fun companyNameCandidates(company: String): List<String> =
        (listOf(company) + company.split('|', '/'))
            .map { it.replace(Regex("""\(.*?\)"""), "").trim() }
            .filter { normalizeName(it).length >= 2 }
            .distinctBy(::normalizeName)
            .let { list -> if (list.size > 1) list.drop(1) + list.first() else list }
}
