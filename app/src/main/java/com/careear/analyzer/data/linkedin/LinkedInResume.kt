package com.careear.analyzer.data.linkedin

/**
 * A résumé written from the user's own LinkedIn profile: headline, about, each position with its
 * dates and description, education and skills. Kept in LinkedIn's language (the AI profile and the
 * analyses read it as any other résumé).
 */
object LinkedInResume {
    /**
     * What an ad's analysis gets from the company's LinkedIn pages: size, members, growth and the
     * headcount of the last 12 months, recent hires, and where its people live, studied and what they do.
     */
    fun forAnalysis(i: LinkedInInsights): kotlinx.serialization.json.JsonObject = kotlinx.serialization.json.buildJsonObject {
        fun put(k: String, v: String?) { v?.takeIf { it.isNotBlank() }?.let { put(k, kotlinx.serialization.json.JsonPrimitive(it)) } }
        put("name", i.name); put("industry", i.industry); put("companySize", i.employees); put("membersOnLinkedIn", i.members)
        put("followers", i.followers); put("founded", i.founded); put("employeeGrowth", i.growth); put("recentHires", i.recentHires)
        put("headquarters", i.place)
        if (i.headcount.isNotEmpty()) put("headcountByMonth", kotlinx.serialization.json.buildJsonObject {
            i.headcount.takeLast(12).forEach { put(it.month, kotlinx.serialization.json.JsonPrimitive(it.count)) }
        })
        val keys = mapOf("Where they live" to "employeesLiveIn", "Where they studied" to "employeesStudiedAt", "What they do" to "employeesWorkIn",
            "What they are skilled at" to "employeeSkills", "What they studied" to "employeesStudied")
        i.facets.forEach { f ->
            keys[f.title]?.let { k -> put(k, kotlinx.serialization.json.buildJsonObject { f.items.take(5).forEach { put(it.label, kotlinx.serialization.json.JsonPrimitive(it.count)) } }) }
        }
    }

    fun text(p: LinkedInProfile): String = buildString {
        appendLine(p.name)
        p.headline?.let { appendLine(it) }
        listOfNotNull(p.place, p.url).joinToString(" · ").takeIf { it.isNotBlank() }?.let { appendLine(it) }
        p.about?.takeIf { it.isNotBlank() }?.let { appendLine(); appendLine("Summary"); appendLine(it.trim()) }
        if (p.experience.isNotEmpty()) {
            appendLine(); appendLine("Experience")
            p.experience.forEach { e ->
                appendLine()
                appendLine(listOfNotNull(e.title, e.org).joinToString(" — "))
                listOfNotNull(e.dates, e.place).joinToString(" · ").takeIf { it.isNotBlank() }?.let { appendLine(it) }
                e.description?.takeIf { it.isNotBlank() }?.let { appendLine(it.trim()) }
            }
        }
        if (p.education.isNotEmpty()) {
            appendLine(); appendLine("Education")
            p.education.forEach { e ->
                appendLine(listOfNotNull(e.school, e.degree).joinToString(" — ") + (e.dates?.let { " ($it)" } ?: ""))
            }
        }
        if (p.skills.isNotEmpty()) {
            appendLine(); appendLine("Skills")
            appendLine(p.skills.joinToString(", "))
        }
    }.trim()
}
