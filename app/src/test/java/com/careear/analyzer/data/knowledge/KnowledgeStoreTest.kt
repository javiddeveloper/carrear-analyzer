package com.careear.analyzer.data.knowledge

import com.careear.analyzer.data.knowledge.KnowledgeKind.Criterion
import com.careear.analyzer.data.knowledge.KnowledgeKind.Rule
import com.careear.analyzer.data.knowledge.KnowledgeKind.Tone
import com.careear.analyzer.data.knowledge.KnowledgeScope.All
import com.careear.analyzer.data.knowledge.KnowledgeScope.Employment
import com.careear.analyzer.data.knowledge.KnowledgeScope.Freelance
import com.careear.analyzer.data.profiles.ProfileCategory
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.file.Files

class KnowledgeStoreTest {
    private var now = 10L
    private fun file() = File(Files.createTempDirectory("kb").toFile(), "knowledge.json")
    private fun store(f: File = file()) = KnowledgeStore(f) { now++ }

    private inline fun refused(block: () -> Unit): String {
        try { block() } catch (e: KnowledgeException) { return e.message!! }
        fail("expected KnowledgeException"); error("")
    }

    @Test fun addsTrimmedOneLineEntries() = runBlocking {
        val s = store()
        val e = s.add(Employment, Criterion, "  فقط   شرکت‌های\nدانش‌بنیان  ")
        assertEquals("فقط شرکت‌های دانش‌بنیان", e.text)
        assertTrue(e.enabled)
        assertEquals(KnowledgeOrigin.Manual, e.origin)
        assertEquals(listOf(e), s.entries.value)
    }

    @Test fun refusesEmptyPunctuationAndTooLong() = runBlocking {
        val s = store()
        refused { s.add(All, Rule, "   ") }
        refused { s.add(All, Rule, "...!؟") }
        assertTrue(refused { s.add(All, Rule, "ا".repeat(KnowledgeStore.MAX_CHARS + 1)) }.contains("نویسه"))
        s.add(All, Rule, "ا".repeat(KnowledgeStore.MAX_CHARS))
        assertEquals(1, s.entries.value.size)
    }

    @Test fun duplicatesAreFoundDespiteSpellingNoise() = runBlocking {
        val s = store()
        s.add(Freelance, Tone, "رسمی و کوتاه بنویس.")
        // Arabic yeh/kaf, half-space, punctuation, case and spacing do not make it new.
        refused { s.add(Freelance, Tone, "رسمي  و كوتاه بنويس") }
        refused { s.add(Freelance, Rule, "رسمی و کوتاه‌بنویس!") }
        // The same words in another scope are a separate entry.
        s.add(Employment, Tone, "رسمی و کوتاه بنویس.")
        assertEquals(2, s.entries.value.size)
        assertTrue(KnowledgeStore.same("Kotlin ۵ سال", "kotlin 5 سال"))
    }

    @Test fun scopeIsCapped() = runBlocking {
        val s = store()
        repeat(KnowledgeStore.MAX_PER_SCOPE) { s.add(Employment, Criterion, "معیار شمارهٔ $it") }
        assertTrue(refused { s.add(Employment, Criterion, "یکی دیگر") }.contains("حداکثر"))
        s.add(Freelance, Criterion, "یکی دیگر")
        Unit
    }

    @Test fun addAllSkipsDuplicatesAndIsAllOrNothingOnErrors() = runBlocking {
        val s = store()
        s.add(All, Rule, "هرگز سابقه نساز")
        val r = s.addAll(
            listOf(
                KnowledgeStore.Draft(All, Rule, "هرگز سابقه نساز"),
                KnowledgeStore.Draft(Employment, Criterion, "حقوق کمتر از ۴۰ میلیون نه"),
                KnowledgeStore.Draft(Employment, Criterion, "حقوق کمتر از ۴۰ میلیون نه."),
                KnowledgeStore.Draft(Employment, Tone, "  "),
            ),
            KnowledgeOrigin.Interview,
        )
        assertEquals(1, r.added.size)
        assertEquals(3, r.skipped)
        assertEquals(KnowledgeOrigin.Interview, r.added.single().origin)
        val before = s.entries.value
        refused {
            s.addAll(listOf(KnowledgeStore.Draft(All, Tone, "خوب"), KnowledgeStore.Draft(All, Tone, "x".repeat(400))), KnowledgeOrigin.Interview)
        }
        assertEquals("nothing saved when one item fails", before, s.entries.value)
    }

    @Test fun editsToggleAndDeletes() = runBlocking {
        val s = store()
        val a = s.add(Employment, Criterion, "دورکاری")
        val b = s.add(Employment, Criterion, "تهران")
        refused { s.update(b.id, Criterion, "دورکاری") }
        refused { s.update(b.id, Criterion, " ") }
        refused { s.update("nope", Criterion, "x") }
        val e = s.update(a.id, Rule, "فقط دورکاری", Freelance)
        assertEquals(Rule, e.kind); assertEquals(Freelance, e.scope); assertEquals(a.createdAt, e.createdAt)
        assertTrue(e.updatedAt > a.updatedAt)
        s.setEnabled(b.id, false)
        assertFalse(s.entries.value.first { it.id == b.id }.enabled)
        s.delete(a.id)
        assertEquals(listOf(b.id), s.entries.value.map { it.id })
    }

    @Test fun idsAreUniqueEvenAtTheSameMoment() = runBlocking {
        val s = KnowledgeStore(file()) { 5L }
        val r = s.addAll((1..5).map { KnowledgeStore.Draft(All, Rule, "قانون $it") }, KnowledgeOrigin.Manual)
        assertEquals(5, r.added.map { it.id }.toSet().size)
    }

    @Test fun survivesRestartAndBrokenFiles() = runBlocking {
        val f = file()
        val s = store(f)
        s.add(All, Rule, "فارسی بنویس")
        s.add(Freelance, Tone, "صمیمی")
        assertEquals(s.entries.value, store(f).entries.value)
        f.writeText("{broken")
        val fresh = store(f)
        assertTrue(fresh.entries.value.isEmpty())
        assertTrue(f.parentFile.listFiles()!!.any { it.name.startsWith("knowledge.broken-") })
    }

    @Test fun parallelEditsLoseNothing() = runBlocking {
        val f = file()
        val s = KnowledgeStore(f)
        kotlinx.coroutines.coroutineScope {
            (1..40).map { i -> launch(kotlinx.coroutines.Dispatchers.Default) { s.add(KnowledgeScope.Freelance, Rule, "قانون موازی $i") } }
        }
        assertEquals(40, s.entries.value.size)
        assertEquals(40, s.entries.value.map { it.id }.toSet().size)
        assertEquals(40, KnowledgeStore(f).entries.value.size)
    }

    @Test fun scopesCoverTheirCategory() {
        assertTrue(All.covers(ProfileCategory.Employment) && All.covers(ProfileCategory.Freelance))
        assertTrue(Employment.covers(ProfileCategory.Employment))
        assertFalse(Employment.covers(ProfileCategory.Freelance))
        assertTrue(Freelance.covers(ProfileCategory.Freelance))
        assertFalse(Freelance.covers(ProfileCategory.Employment))
        assertEquals(Freelance, KnowledgeScope.of(ProfileCategory.Freelance))
    }
}
