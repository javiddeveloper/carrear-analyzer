package com.careear.analyzer.data.adapter

import com.careear.analyzer.data.linkedin.LinkedInSession
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test

/** The experience page's text lines, as read from a real profile. */
class LinkedInProfileTest {
    private val lines = listOf(
        "Senior Talent Acquisition Manager & People Programs", "voize · Full-time", "Aug 2025 - Present · 1 yr 5 mos", "Present",
        "Berlin, Germany · Hybrid", "Supercharging professionals with AI speech assistance", "Skills: Talent Sourcing, Recruiting, +3 skills",
        "Team Lead - Talent Attraction", "Octopus Energy · Full-time", "Dec 2024 - Jul 2025 · 8 mos", "Berlin, Germany · Hybrid",
        "Building out a Talent attraction function as Interim Team Lead.", "Talent Sourcing, Team Leadership and +3 skills",
        "Tech Sourcer", "N26", "Apr 2021 - May 2022 · 1 yr 2 mos", "N26 is one of Europe's few tech unicorns, rapidly growing and disrupting the world of banking.",
        "Mid Level + Senior Ruby Developer",
        "Careertrotter", "1 yr 2 mos", "International IT Recruitment Consultant", "Jan 2019 - Jul 2019 · 7 mos", "Greater Dublin",
        "Moved from multilingual recruitment into IT recruitment and developed the Tech Desk in Careertrotter: a long line that keeps going on.",
        "Multilingual Recruiter", "Jun 2018 - Dec 2018 · 7 mos",
    )

    @Test
    fun experience() {
        val e = LinkedInSession.parseExperience(JSONArray(lines))
        assertEquals(5, e.size)
        assertEquals("Senior Talent Acquisition Manager & People Programs", e[0].title)
        assertEquals("voize", e[0].org)
        assertEquals("Berlin, Germany · Hybrid", e[0].place)
        assertEquals("Octopus Energy", e[1].org)
        assertEquals("Tech Sourcer", e[2].title)
        assertEquals("N26", e[2].org)
        assertEquals("International IT Recruitment Consultant", e[3].title)
        assertEquals("Careertrotter", e[3].org)
        assertEquals("Greater Dublin", e[3].place)
        assertEquals("Multilingual Recruiter", e[4].title)
        assertEquals("Careertrotter", e[4].org)
    }

    @Test
    fun roleWords() {
        assertEquals("برنامه‌نویس اندروید", LinkedInSession.roleWords("استخدام برنامه‌نویس اندروید (Kotlin) - تهران"))
        assertEquals("Android Developer", LinkedInSession.roleWords("Senior Android Developer (Remote)"))
        assertEquals("Software Engineer, Android".let { "Software Engineer" }, LinkedInSession.roleWords("Senior Software Engineer, Android, Monetization"))
        assertEquals("کارشناس منابع انسانی", LinkedInSession.roleWords("کارشناس منابع انسانی | دیجی‌کالا"))
    }

    /** A company with several roles whose header is «Full-time · n yrs» and a place, then a second group with only «12 yrs». */
    @Test
    fun groupedCompanyWithTypeAndPlace() {
        val lines = JSONArray(listOf(
            "Experience", "Acme Motors", "Full-time · 6 yrs 5 mos", "Mazandaran Province, Iran",
            "Branding Director", "Jun 2022 - Present · 4 yrs 7 mos", "On-site", "Present", "Skills: Marketing, +2 skills",
            "Marketing Manager", "Aug 2020 - Present · 6 yrs 5 mos", "Present",
            "Brand Director", "Aug 2021 - Jul 2024 · 3 yrs", "Skills: Ads",
            "Digi Market", "12 yrs", "Iran",
            "Founder", "Jan 2015 - Present · 12 yrs", "Present",
            "Consultant", "Wire Co.", "2018 – Present", "Present", "Greater Toronto Area, Canada",
        ))
        val e = LinkedInSession.parseExperience(lines)
        assertEquals(listOf("Branding Director", "Marketing Manager", "Brand Director", "Founder", "Consultant"), e.map { it.title })
        assertEquals(listOf("Acme Motors", "Acme Motors", "Acme Motors", "Digi Market", "Wire Co."), e.map { it.org })
        assertEquals("On-site", e[0].place)
        assertEquals(null, e[2].description)
        assertEquals("Greater Toronto Area, Canada", e[4].place)
    }

    @Test
    fun connectNotesKeepToTheLimit() {
        val long = "Hi Sara, " + "x".repeat(230) + "."
        val json = """{"notes":["Hi Sara, I build Android apps in Kotlin and admire your team's work. Would love to connect.", "$long", "Hi Sara,  same  spaces."]}"""
        val notes = com.careear.analyzer.data.linkedin.ConnectNote.parse(json, 200)
        assertEquals(2, notes.size)
        assertEquals("Hi Sara, same spaces.", notes[1])
        notes.forEach { assert(it.length <= 200) }
    }

    @Test
    fun pastedCompanyLinks() {
        assertEquals("https://www.linkedin.com/company/voize-ai/", LinkedInSession.companyUrl("https://www.linkedin.com/company/voize-ai/about/?viewAsMember=true"))
        assertEquals("https://www.linkedin.com/company/70880952/", LinkedInSession.companyUrl("  linkedin.com/company/70880952 "))
        assertEquals("https://www.linkedin.com/company/digikala/", LinkedInSession.companyUrl("ir.linkedin.com/company/digikala/people/"))
        assertEquals(null, LinkedInSession.companyUrl("https://www.linkedin.com/in/someone/"))
        assertEquals(null, LinkedInSession.companyUrl("digikala"))
    }

    @Test
    fun pastColleaguesNeedTheRoleAtThisCompany() {
        val co = listOf("نگارخودرو | Negarkhodro Co")
        assertEquals(true, LinkedInSession.heldRole("Past: Software Engineer at نگارخودرو | Negarkhodro Co", "Software Engineer", co))
        assertEquals(true, LinkedInSession.heldRole("Past: Software Engineer Intern at نگارخودرو | Negarkhodro Co", "Head software development", co))
        // The word was only in the description.
        assertEquals(false, LinkedInSession.heldRole("Past: Marketing Advertising Specialist at نگارخودرو | Negarkhodro Co - ...company software...", "software", co))
        // The role, but at another company.
        assertEquals(false, LinkedInSession.heldRole("Past: Senior Software Engineer at Digikala", "Software Engineer", co))
        assertEquals(false, LinkedInSession.heldRole("Current: Software Engineer at Dataak", "Software Engineer", co))
        assertEquals(false, LinkedInSession.heldRole(null, "Software Engineer", co))
        // No line: the headline decides.
        assertEquals(true, LinkedInSession.heldRole("", "Head software development", co, "Master’s Student in Automotive Software Engineering"))
        assertEquals(false, LinkedInSession.heldRole("", "Software Engineer", co, "Sales Manager"))
        // The specific word decides.
        assertEquals(false, LinkedInSession.heldRole("", "Android developer", co, "Backend Developer"))
        assertEquals(true, LinkedInSession.heldRole("", "Android developer", co, "Senior Android Engineer"))
        assertEquals(listOf("a", "b"), LinkedInSession.cutFooter(listOf("a", "b", "Accessibility", "Talent Solutions", "Community Guidelines")))
    }
}
