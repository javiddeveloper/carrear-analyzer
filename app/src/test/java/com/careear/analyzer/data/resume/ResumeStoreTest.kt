package com.careear.analyzer.data.resume

import com.careear.analyzer.data.model.ResumeProfile
import com.careear.analyzer.data.model.ResumeReview
import com.careear.analyzer.data.model.ResumeSource
import com.careear.analyzer.data.model.StoredResume
import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.profiles.ProfileCategory.Employment
import com.careear.analyzer.data.profiles.ProfileCategory.Freelance
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ResumeStoreTest {
    private val text = "توسعه‌دهندهٔ اندروید با پنج سال سابقه در Kotlin و Jetpack Compose، کار در تیم‌های محصول."
    private fun dir(): File = Files.createTempDirectory("resumes").toFile()
    private var now = 1_000L
    private fun store(d: File) = ResumeStore(d) { now++ }

    private fun legacy(d: File, withPdf: Boolean = true): StoredResume {
        val old = StoredResume(
            "my-cv.pdf", 2, text, 500L,
            profile = ResumeProfile(name = "علی", targetRole = "اندروید", skills = listOf("Kotlin")),
            review = ResumeReview(score = 71, verdict = "خوب"),
        )
        File(d, "resume.json").writeText(Json { encodeDefaults = true }.encodeToString(StoredResume.serializer(), old))
        if (withPdf) File(d, "resume.pdf").writeText("%PDF-fake")
        return old
    }

    @Test fun oldSingleResumeBecomesMainEmploymentResume() {
        val d = dir()
        val old = legacy(d)
        val s = store(d)
        val r = s.all.single()
        assertEquals("r1", r.id)
        assertEquals(Employment, r.category)
        assertEquals(ResumeSource.Pdf, r.source)
        assertEquals(old.text, r.text)
        assertEquals(old.profile, r.profile)
        assertEquals(old.review, r.review)
        assertEquals("my-cv.pdf", r.fileName)
        assertEquals("r1", s.library.value.primary[Employment])
        assertEquals("%PDF-fake", s.pdfFile("r1").readText())
        assertFalse(File(d, "resume.pdf").exists())
        assertFalse(File(d, "resume.json").exists())
        assertTrue("old file is kept as a backup", File(d, "resume.json.bak").exists())
        assertEquals("اندروید", r.displayTitle)
    }

    @Test fun migrationRunsOnceAndSurvivesRestart() {
        val d = dir()
        legacy(d)
        store(d)
        val again = store(d)
        assertEquals(1, again.all.size)
        assertEquals("r1", again.all.single().id)
    }

    @Test fun migrationWithoutPdfKeepsText() {
        val d = dir()
        legacy(d, withPdf = false)
        val r = store(d).all.single()
        assertEquals(text, r.text)
        assertEquals(ResumeSource.Pdf, r.source) // the file name says it was a PDF
    }

    @Test fun unreadableOldFileIsLeftAlone() {
        val d = dir()
        File(d, "resume.json").writeText("{not json")
        val s = store(d)
        assertTrue(s.all.isEmpty())
        assertEquals("{not json", File(d, "resume.json").readText())
        assertFalse(File(d, "library.json").exists())
    }

    @Test fun brokenLibraryIsSetAsideNotOverwritten() = runBlocking {
        val d = dir()
        File(d, "library.json").writeText("garbage")
        val s = store(d)
        assertTrue(s.all.isEmpty())
        assertTrue(d.listFiles()!!.any { it.name.startsWith("library.broken-") && it.readText() == "garbage" })
        s.addText(text, Employment)
        assertEquals(1, store(d).all.size)
    }

    @Test fun pastedTextIsCleanedAndTooShortIsRefused() = runBlocking {
        val s = store(dir())
        try { s.addText("  کوتاه  ", Freelance); fail() } catch (e: IllegalArgumentException) { assertTrue(e.message!!.contains("کوتاه")) }
        val r = s.addText("ي ك  $text\r\n\n\n\nپروژه‌ها", Freelance, "  فریلنس  ")
        assertEquals(ResumeSource.Text, r.source)
        assertEquals("فریلنس", r.title)
        assertFalse(r.text.contains('ي') || r.text.contains('ك') || r.text.contains("\n\n\n"))
        assertEquals(Freelance, r.category)
    }

    @Test fun firstResumeOfACategoryIsItsMainOne() = runBlocking {
        val s = store(dir())
        val a = s.addText(text, Employment, "اول")
        val b = s.addText(text + " دوم", Employment, "دوم")
        val f = s.addText(text + " فریلنس", Freelance, "فری")
        assertEquals(a.id, s.library.value.primary[Employment])
        assertEquals(f.id, s.library.value.primary[Freelance])
        s.setPrimary(b.id)
        assertEquals(b.id, s.library.value.primary[Employment])
        assertEquals(f.id, s.library.value.primary[Freelance])
        assertEquals(setOf(a.id, b.id, f.id).size, 3)
    }

    @Test fun pickPrefersAdChoiceThenMainThenOtherCategory() = runBlocking {
        val s = store(dir())
        assertNull(s.pick(Employment))
        val job = s.addText(text, Employment, "job")
        // No freelance résumé: the employment one is used, flagged as not exact.
        s.pick(Freelance)!!.let { assertEquals(job.id, it.resume.id); assertFalse(it.exact) }
        val free = s.addText(text + " ف", Freelance, "free")
        s.pick(Freelance)!!.let { assertEquals(free.id, it.resume.id); assertTrue(it.exact); assertFalse(it.chosenForAd) }
        s.pick(Employment)!!.let { assertEquals(job.id, it.resume.id); assertTrue(it.exact) }
        s.choose("ponisha:9", job.id)
        s.pick(Freelance, "ponisha:9")!!.let { assertEquals(job.id, it.resume.id); assertTrue(it.chosenForAd); assertFalse(it.exact) }
        assertEquals(free.id, s.pick(Freelance, "ponisha:10")!!.resume.id)
        s.choose("ponisha:9", null)
        assertEquals(free.id, s.pick(Freelance, "ponisha:9")!!.resume.id)
        s.choose("ponisha:9", "missing")
        assertTrue(s.library.value.overrides.isEmpty())
    }

    @Test fun deletingTheMainOneHandsOverAndDropsChoices() = runBlocking {
        val d = dir()
        val s = store(d)
        val pdf = File(d, "in.pdf").apply { writeText("x") }
        val a = s.addPdf("a.pdf", 1, text, pdf, Employment)
        assertTrue(s.pdfFile(a.id).exists())
        assertFalse(pdf.exists())
        val b = s.addText(text + " ب", Employment)
        s.choose("jobinja:1", a.id)
        s.delete(a.id)
        assertFalse(s.pdfFile(a.id).exists())
        assertEquals(b.id, s.library.value.primary[Employment])
        assertTrue(s.library.value.overrides.isEmpty())
        s.delete(b.id)
        assertTrue(s.library.value.primary.isEmpty())
    }

    @Test fun changingCategoryMovesTheMainRole() = runBlocking {
        val s = store(dir())
        val a = s.addText(text, Employment)
        val b = s.addText(text + " ب", Employment)
        s.setCategory(a.id, Freelance)
        assertEquals(b.id, s.library.value.primary[Employment])
        assertEquals(a.id, s.library.value.primary[Freelance])
    }

    @Test fun newTextDropsTheOldProfileAndReview() = runBlocking {
        val s = store(dir())
        val a = s.addText(text, Employment)
        s.setProfile(a.id, ResumeProfile(targetRole = "QA"))
        s.setReview(a.id, ResumeReview(score = 50))
        assertNotNull(s.get(a.id)!!.profile)
        val r = s.replaceText(a.id, text + " تازه")!!
        assertNull(r.profile); assertNull(r.review)
        assertTrue(r.text.endsWith("تازه"))
    }

    @Test fun everythingPersists() = runBlocking {
        val d = dir()
        val s = store(d)
        val a = s.addText(text, Freelance, "پروژه‌ای")
        s.setProfile(a.id, ResumeProfile(targetRole = "طراح"))
        s.choose("karlancer:5", a.id)
        val again = store(d)
        assertEquals(s.library.value, again.library.value)
        assertEquals("پروژه‌ای", again.get(a.id)!!.displayTitle)
    }

    @Test fun idsStayUniqueAfterDeletes() = runBlocking {
        val s = store(dir())
        val a = s.addText(text, Employment)
        val b = s.addText(text, Employment)
        s.delete(a.id)
        val c = s.addText(text, Employment)
        assertTrue(c.id != b.id)
        assertEquals(2, s.all.map { it.id }.toSet().size)
    }

    @Test fun choicesPerAdAreCapped() = runBlocking {
        val s = store(dir())
        val a = s.addText(text, Employment)
        repeat(ResumeStore.MAX_OVERRIDES + 20) { s.choose("jobinja:$it", a.id) }
        val o = s.library.value.overrides
        assertEquals(ResumeStore.MAX_OVERRIDES, o.size)
        assertTrue("newest kept", "jobinja:${ResumeStore.MAX_OVERRIDES + 19}" in o)
        assertFalse("oldest dropped", "jobinja:0" in o)
    }

    @Test fun categoryFollowsTheSite() {
        assertEquals(Freelance, ProfileCategory.forSite("ponisha"))
        assertEquals(Freelance, ProfileCategory.forSite("karlancer"))
        assertEquals(Employment, ProfileCategory.forSite("jobinja"))
        assertEquals(Employment, ProfileCategory.forSite("telegram"))
        assertEquals(Employment, ProfileCategory.forSite("divar"))
        assertEquals(Employment, ProfileCategory.forSite(null))
        assertEquals(Employment, ProfileCategory.forSite("unknown"))
    }
}
