package com.careear.analyzer.data.knowledge

import com.careear.analyzer.data.knowledge.KnowledgeKind.Criterion
import com.careear.analyzer.data.knowledge.KnowledgeKind.Fact
import com.careear.analyzer.data.knowledge.KnowledgeKind.Rule
import com.careear.analyzer.data.knowledge.KnowledgeKind.Tone
import com.careear.analyzer.data.knowledge.KnowledgeScope.All
import com.careear.analyzer.data.knowledge.KnowledgeScope.Employment
import com.careear.analyzer.data.knowledge.KnowledgeScope.Freelance
import com.careear.analyzer.data.model.StoredResume
import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.resume.PickedResume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgePromptTest {
    private var n = 0
    private fun e(scope: KnowledgeScope, kind: KnowledgeKind, text: String, enabled: Boolean = true) =
        KnowledgeEntry("k${n++}", scope, kind, text, enabled, createdAt = (n).toLong())

    @Test fun emptyBaseHasNoBlock() {
        val b = KnowledgePrompt.block(emptyList(), ProfileCategory.Employment)
        assertTrue(b.isEmpty)
        assertEquals("SYS", KnowledgePrompt.system("SYS", b))
    }

    @Test fun onlyEnabledEntriesOfTheAdsCategoryAndGeneralOnes() {
        val list = listOf(
            e(All, Rule, "هرگز سابقه نساز"),
            e(Employment, Criterion, "فقط دورکاری"),
            e(Freelance, Tone, "صمیمی بنویس"),
            e(Employment, Tone, "رسمی بنویس", enabled = false),
        )
        val job = KnowledgePrompt.block(list, ProfileCategory.Employment).text
        assertTrue(job.contains("هرگز سابقه نساز"))
        assertTrue(job.contains("فقط دورکاری"))
        assertFalse(job.contains("صمیمی بنویس"))
        assertFalse("disabled entries are not sent", job.contains("رسمی بنویس"))
        assertTrue(job.contains(ProfileCategory.Employment.english))

        val free = KnowledgePrompt.block(list, ProfileCategory.Freelance).text
        assertTrue(free.contains("هرگز سابقه نساز"))
        assertTrue(free.contains("صمیمی بنویس"))
        assertFalse(free.contains("فقط دورکاری"))
    }

    @Test fun rulesComeFirstThenCriteriaToneFacts() {
        val list = listOf(e(All, Fact, "F1"), e(All, Tone, "T1"), e(All, Criterion, "C1"), e(All, Rule, "R1"))
        val t = KnowledgePrompt.block(list, ProfileCategory.Employment).text
        val idx = listOf("R1", "C1", "T1", "F1").map { t.indexOf(it) }
        assertTrue(idx.all { it >= 0 })
        assertEquals(idx.sorted(), idx)
        KnowledgeKind.entries.forEach { assertTrue(t.contains(it.english)) }
    }

    @Test fun categoryEntriesBeforeGeneralOnesWithinAKind() {
        val list = listOf(e(All, Rule, "GENERAL"), e(Freelance, Rule, "SPECIFIC"))
        val t = KnowledgePrompt.block(list, ProfileCategory.Freelance).text
        assertTrue(t.indexOf("SPECIFIC") < t.indexOf("GENERAL"))
    }

    @Test fun stayWithinBudgetAndCountWhatWasDropped() {
        val list = (1..60).map { e(All, if (it % 2 == 0) Rule else Fact, "مورد شمارهٔ $it " + "ب".repeat(80)) }
        val b = KnowledgePrompt.block(list, ProfileCategory.Employment)
        assertTrue("${b.text.length} chars", b.text.length <= KnowledgePrompt.BUDGET)
        assertEquals(60, b.included + b.dropped)
        assertTrue(b.dropped > 0)
        // Rules outrank facts when room runs out.
        assertTrue(b.text.contains("مورد شمارهٔ 2 "))
        assertFalse(b.text.contains("مورد شمارهٔ 59 "))
    }

    @Test fun aTinyBudgetGivesAnEmptyBlockNotABrokenOne() {
        val b = KnowledgePrompt.block(listOf(e(All, Rule, "x".repeat(200))), ProfileCategory.Employment, budget = 100)
        assertTrue(b.isEmpty)
        assertEquals(1, b.dropped)
        assertEquals("SYS", KnowledgePrompt.system("SYS", b))
    }

    @Test fun duplicatesAndMultiLineEntriesAreCleaned() {
        val list = listOf(e(All, Rule, "رسمی\nبنویس"), e(Employment, Rule, "رسمی  بنویس."))
        val b = KnowledgePrompt.block(list, ProfileCategory.Employment)
        assertEquals(1, b.included)
        assertTrue(b.text.contains("- رسمی بنویس"))
    }

    @Test fun systemPutsTheBlockAfterTheBase() {
        val b = KnowledgePrompt.block(listOf(e(All, Rule, "R")), ProfileCategory.Employment)
        val s = KnowledgePrompt.system("BASE\n", b)
        assertTrue(s.startsWith("BASE\n\nTHE USER'S KNOWLEDGE BASE"))
        assertTrue(s.endsWith("- R"))
    }

    @Test fun resumeLineSaysWhatTheResumeIsFor() {
        val r = StoredResume("", 0, "متن", 0, id = "r1", title = "طراحی", category = ProfileCategory.Freelance)
        assertEquals("", KnowledgePrompt.resumeLine(null, ProfileCategory.Employment))
        val exact = KnowledgePrompt.resumeLine(PickedResume(r, exact = true), ProfileCategory.Freelance)
        assertTrue(exact.contains("freelance") && exact.contains("«طراحی»"))
        val other = KnowledgePrompt.resumeLine(PickedResume(r, exact = false), ProfileCategory.Employment)
        assertTrue(other.startsWith("Note:"))
        assertTrue(other.contains("no résumé for employment"))
    }
}
