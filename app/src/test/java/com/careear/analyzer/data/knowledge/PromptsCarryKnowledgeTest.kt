package com.careear.analyzer.data.knowledge

import com.careear.analyzer.data.analysis.AnalysisRepository
import com.careear.analyzer.data.freelance.EmployerProfile
import com.careear.analyzer.data.freelance.FreelanceRepository
import com.careear.analyzer.data.freelance.ProjectInfo
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.ResumeProfile
import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.records.RecordKind
import com.careear.analyzer.data.records.RecordList
import com.careear.analyzer.data.records.RecordsRepository
import com.careear.analyzer.data.resume.ResumeTailor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every AI task that writes or judges for the user sends the knowledge base for the ad's category. */
class PromptsCarryKnowledgeTest {
    private val entries = listOf(
        KnowledgeEntry("1", KnowledgeScope.All, KnowledgeKind.Rule, "قانون‌همگانی: هرگز سابقه نساز"),
        KnowledgeEntry("2", KnowledgeScope.Employment, KnowledgeKind.Criterion, "معیار‌استخدام: فقط دورکاری"),
        KnowledgeEntry("3", KnowledgeScope.Freelance, KnowledgeKind.Tone, "لحن‌فریلنس: صمیمی و کوتاه"),
    )
    private val kb = { c: ProfileCategory -> KnowledgePrompt.block(entries, c) }
    private val jobAd = JobPosting("jobinja", "1", "Android Developer", "شرکت", emptyList(), null, "u")
    private val project = JobPosting("ponisha", "9", "طراحی اپ", "کارفرما", emptyList(), null, "u")
    private val detail = JobDetail("Android Developer", "شرکت", null, listOf(JobDetail.Fact("شهر", "تهران")), listOf(JobDetail.Section("شرح", "Kotlin")))
    private val projectDetail = detail.copy(title = "طراحی اپ", project = ProjectInfo(budget = "۱۰ میلیون"))

    private fun assertEmployment(system: String) {
        assertTrue(system.contains("قانون‌همگانی"))
        assertTrue(system.contains("معیار‌استخدام"))
        assertFalse(system.contains("لحن‌فریلنس"))
    }

    private fun assertFreelance(system: String) {
        assertTrue(system.contains("قانون‌همگانی"))
        assertTrue(system.contains("لحن‌فریلنس"))
        assertFalse(system.contains("معیار‌استخدام"))
    }

    @Test fun analysisOfAJobAd() {
        val category = ProfileCategory.forSite(jobAd.siteId)
        val (p, _) = AnalysisRepository.analysisPrompt(ResumeProfile(targetRole = "اندروید"), jobAd, detail, emptyList(), null, kb(category), "NOTE-1")
        assertEmployment(p.system)
        assertTrue(p.system.startsWith("You are a careful career advisor"))
        assertTrue(p.user.contains("\"resumeNote\":\"NOTE-1\""))
        assertEquals(3_400, p.maxTokens)
    }

    @Test fun analysisOfAProjectUsesTheFreelanceBase() {
        val (p, _) = AnalysisRepository.analysisPrompt(ResumeProfile(targetRole = "طراح"), project, projectDetail, emptyList(), null, kb(ProfileCategory.forSite(project.siteId)))
        assertFreelance(p.system)
        assertFalse(p.user.contains("resumeNote"))
    }

    @Test fun bid() {
        val p = FreelanceRepository.bidPrompt(
            FreelanceRepository.ProfileText("سوابق من", "NOTE-BID"), project, projectDetail,
            EmployerProfile("کارفرما", score = 4.5f, reviewCount = 3), kb(ProfileCategory.Freelance),
        )
        assertFreelance(p.system)
        assertTrue(p.system.startsWith("You help an Iranian freelancer"))
        assertTrue(p.user.startsWith("NOTE-BID"))
        assertTrue(p.user.contains("سوابق من"))
        assertTrue(p.user.contains("Budget: ۱۰ میلیون"))
        assertTrue(p.user.contains("EMPLOYER: score 4.5"))
    }

    @Test fun tailorForAJobAndForAProject() {
        val job = ResumeTailor.tailorPrompt("رزومه", jobAd, detail, ProfileCategory.Employment, kb(ProfileCategory.Employment), "NOTE-T")
        assertEmployment(job.system)
        assertTrue(job.user.startsWith("NOTE-T"))
        assertTrue(job.user.contains("regular job"))
        val free = ResumeTailor.tailorPrompt("رزومه", project, projectDetail, ProfileCategory.Freelance, kb(ProfileCategory.Freelance))
        assertFreelance(free.system)
        assertTrue(free.user.contains("freelance project"))
    }

    @Test fun recordsExplanation() {
        val list = RecordList(RecordKind.Codal, matchedName = "شرکت", items = listOf(RecordList.Item("صورت مالی", "۱۴۰۳")), total = 1)
        val p = RecordsRepository.explainPrompt(list, "شرکت", kb(ProfileCategory.Employment))
        assertEmployment(p.system)
        assertTrue(p.user.contains("صورت مالی"))
    }

    @Test fun withoutAKnowledgeBaseThePromptsAreUnchanged() {
        val empty = KnowledgePrompt.Block.EMPTY
        val (p, _) = AnalysisRepository.analysisPrompt(ResumeProfile(targetRole = "x"), jobAd, detail, emptyList(), null, empty)
        assertFalse(p.system.contains("KNOWLEDGE BASE"))
        assertFalse(FreelanceRepository.bidPrompt(FreelanceRepository.ProfileText("r"), project, projectDetail, null, empty).system.contains("KNOWLEDGE BASE"))
        assertFalse(ResumeTailor.tailorPrompt("r", jobAd, detail, ProfileCategory.Employment, empty).system.contains("KNOWLEDGE BASE"))
    }

    @Test fun profilePromptKnowsTheCategoryButNotTheBase() {
        val job = AnalysisRepository.profilePrompt("متن", ProfileCategory.Employment)
        val free = AnalysisRepository.profilePrompt("متن", ProfileCategory.Freelance)
        assertTrue(job.system.contains("regular jobs"))
        assertTrue(free.system.contains("freelance project work"))
        assertFalse(free.system.contains("KNOWLEDGE BASE"))
        assertTrue(free.user.endsWith("متن"))
    }
}
