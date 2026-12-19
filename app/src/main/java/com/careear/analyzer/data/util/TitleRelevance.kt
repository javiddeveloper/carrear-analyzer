package com.careear.analyzer.data.util

/**
 * Whether an ad's title is about what was searched. Some sites' search is loose (JobVision answers «android»
 * with «مدیر محصول» and «Product Owner»), so their results keep only ads whose title has every searched word,
 * a word and its other spelling counting as the same («android» and «اندروید», «جاوا» and «java»).
 */
object TitleRelevance {
    /** Sites whose own search returns ads that have nothing to do with the words. */
    val LOOSE_SEARCH = setOf("jobvision")

    fun matches(title: String, query: String): Boolean {
        val words = norm(query).split(' ').filter { it.length >= 2 }
        if (words.isEmpty()) return true
        val t = " " + norm(title) + " "
        return words.all { w -> found(w, t) }
    }

    /** A word, or one of its other spellings, in the (normalised, space-padded) title. Java is not JavaScript. */
    private fun found(word: String, title: String): Boolean {
        if (word in JAVA) return JAVA_RE.containsMatchIn(title)
        val group = ALIASES.firstOrNull { g -> word in g } ?: listOf(word)
        // Short Latin words (qa, ui, ios, net) only as whole words: «ui» is not in «build».
        return group.any { a -> if (a.length <= 3 && a.all { it in 'a'..'z' }) title.contains(" $a ") else title.contains(a) }
    }

    private fun norm(s: String): String = s.lowercase()
        .replace('ي', 'ی').replace('ك', 'ک').replace('\u200c', ' ').replace('-', ' ')
        .replace(Regex("[\\p{Punct}«»،؛]+"), " ")
        .replace(Regex("\\s+"), " ").trim()

    private val JAVA = setOf("java", "جاوا")
    private val JAVA_RE = Regex("""java(?!\s?script)|جاوا(?!\s?اسکریپت)|spring""")

    private val ALIASES: List<List<String>> = listOf(
        listOf("android", "اندروید", "اندرويد"),
        listOf("ios", "آی او اس", "آیاواس", "swift"),
        listOf("flutter", "فلاتر"),
        listOf("python", "پایتون"),
        listOf("php", "پی اچ پی"),
        listOf("react", "ری اکت", "ریاکت"),
        listOf("node", "نود", "nodejs"),
        listOf("kotlin", "کاتلین", "کوتلین"),
        listOf("frontend", "front end", "فرانت", "فرانت اند"),
        listOf("backend", "back end", "بک اند", "بکند"),
        listOf("devops", "دواپس"),
        listOf("qa", "تست", "tester", "تستر"),
        listOf("ui", "ux", "رابط کاربری", "تجربه کاربری"),
        listOf("net", "دات نت"),
        listOf("laravel", "لاراول"),
        listOf("django", "جنگو"),
        listOf("golang", " go ", "گولنگ"),
        listOf("java", "جاوا"),
        listOf("برنامه نویس", "developer", "programmer", "توسعه دهنده", "engineer"),
        listOf("حسابدار", "accountant", "حسابداری"),
        listOf("طراح", "designer", "طراحی"),
    )
}
