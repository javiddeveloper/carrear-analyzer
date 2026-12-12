package com.careear.analyzer.data.freelance

import com.careear.analyzer.data.JobRepository
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.ai.AiClient
import com.careear.analyzer.data.ai.AiException
import com.careear.analyzer.data.ai.AiPrompt
import com.careear.analyzer.data.ai.ask
import com.careear.analyzer.data.knowledge.KnowledgePrompt
import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.cache.JsonCache
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.ResumeProfile
import com.careear.analyzer.data.remote.WebPageLoader
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

/** Freelance projects: their employer, a bid written for them, and what happened after. */
class FreelanceRepository(
    private val loader: WebPageLoader,
    private val cache: JsonCache,
    private val jobs: JobRepository,
    private val ai: AiClient,
    val bids: BidStore,
    /** The user's knowledge base for a category's ads, as prompt text. */
    private val knowledge: (ProfileCategory) -> KnowledgePrompt.Block = { KnowledgePrompt.Block.EMPTY },
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    /** The employer's profile and freelancers' reviews of them (Ponisha shows these publicly). */
    suspend fun employer(url: String): EmployerProfile? {
        if (!url.contains("ponisha.ir/profile/")) return null
        val key = "employer2:$url" // 2: read after the score block renders
        cache.get(key, EmployerProfile.serializer())?.let { if (System.currentTimeMillis() - it.savedAt < DAY) return it.value }
        val raw = loader.extract(JobSites.PONISHA, url, FreelanceScripts.PONISHA_EMPLOYER)
        return json.decodeFromString(EmployerProfile.serializer(), raw).also { cache.put(key, EmployerProfile.serializer(), it) }
    }

    /**
     * Writes a bid for [job] from the user's résumé: price and delivery against the budget and the
     * other bids, a short pitch in Persian, and the risks worth knowing before sending.
     */
    suspend fun writeBid(profile: ProfileText, job: JobPosting, detail: JobDetail, employer: EmployerProfile?): BidRecord {
        val answer = ai.ask(bidPrompt(profile, job, detail, employer, knowledge(ProfileCategory.forSite(job.siteId))))
        val draft = runCatching { json.decodeFromString(BidDraft.serializer(), answer.json) }
            .getOrElse { throw AiException("پاسخ مدل با قالب خواسته‌شده جور نبود.") }
            .let { it.copy(fit = it.fit.coerceIn(0, 100), days = it.days.coerceAtLeast(1)) }
        val prev = bids.get("${job.siteId}:${job.id}")
        return (prev?.copy(draft = draft) ?: BidRecord(job, draft))
            .copy(promptTokens = answer.promptTokens, completionTokens = answer.completionTokens)
            .also { bids.put(it) }
    }

    /** Re-reads a project's page without asking for a security check (background). */
    suspend fun freshProject(job: JobPosting): ProjectInfo? = jobs.fetchDetail(job).project

    suspend fun cachedDetail(job: JobPosting): JobDetail? = runCatching { jobs.detail(job).first().value }.getOrNull()

    /** The résumé as text for the prompt, and a line on what it was written for. */
    data class ProfileText(val text: String, val note: String = "")

    companion object {
        /** The bid request: résumé, project, rivals and employer; the knowledge base after the system prompt. */
        fun bidPrompt(profile: ProfileText, job: JobPosting, detail: JobDetail, employer: EmployerProfile?, knowledge: KnowledgePrompt.Block): AiPrompt {
            val p = detail.project
            val user = buildString {
                if (profile.note.isNotBlank()) appendLine(profile.note)
                appendLine("FREELANCER RÉSUMÉ:")
                appendLine(profile.text.take(6_000))
                appendLine()
                appendLine("PROJECT (${JobSites.all.firstOrNull { it.id == job.siteId }?.name}): ${detail.title}")
                p?.budget?.let { appendLine("Budget: $it") }
                p?.duration?.let { appendLine("Employer's suggested duration: $it") }
                p?.timeLeft?.let { appendLine("Time left to bid: $it") }
                if (p?.skills?.isNotEmpty() == true) appendLine("Skills: ${p.skills.joinToString(", ")}")
                detail.facts.forEach { appendLine("${it.label}: ${it.value}") }
                detail.sections.forEach { appendLine("${it.title}:\n${it.body.take(3_000)}") }
                p?.competitors?.takeIf { it.isNotEmpty() }?.let { c ->
                    appendLine("OTHER BIDS (${p.bids ?: c.size} in total), delivery days: ${c.mapNotNull { it.days }.joinToString(", ")}")
                    appendLine("Their ratings: ${c.mapNotNull { it.rating }.joinToString(", ")}")
                }
                employer?.let { e ->
                    appendLine("EMPLOYER: score ${e.score ?: "none"} from ${e.reviewCount} reviews; ${e.projects.orEmpty()}; finished ${e.finished ?: "?"}")
                    e.reviews.take(5).forEach { appendLine("- review: ${it.text.take(200)}") }
                }
            }
            val base = if (job.siteId == JobSites.DIVAR.id) BID_SYSTEM + "\n" + DIVAR_NOTE else BID_SYSTEM
            return AiPrompt(KnowledgePrompt.system(base, knowledge), user, 1_600)
        }


        const val DAY = 24 * 60 * 60 * 1000L
        private val BID_SYSTEM = """
            You help an Iranian freelancer bid on a project on a Persian freelance marketplace.
            Read the résumé and the project and answer ONLY with JSON:
            {"amount": tomans as an integer, "days": delivery days as an integer,
             "text": the bid message in natural, polite Persian (120-220 words): open with the employer's actual need,
                     show 2-3 concrete relevant things from the résumé (no invented experience), outline the delivery
                     steps briefly, end with one question; no greetings like «سلام وقت بخیر» clichés, no emoji,
             "fit": 0-100 how well the résumé fits the project,
             "strengths": up to 3 short Persian points why this freelancer fits,
             "risks": up to 3 short Persian points to watch (vague scope, low budget, new employer, many bids, …),
             "questions": up to 3 short Persian questions to ask the employer,
             "priceNote": one Persian sentence on why this price and time, against the budget and the other bids}
            Keep the price inside the budget unless the scope clearly needs more, and say so in priceNote.
        """.trimIndent()

        /** Divar: a classified ad from a person or small shop, answered in Divar's chat. */
        internal val DIVAR_NOTE = """
            This is not a marketplace project but a Divar (classified ads) post, usually a short job for a person or
            a small business; the bid is sent as a Divar chat message. So: "text" is 60-120 words, warm and direct,
            and asks one question to agree on scope or a call; there are no other bids, so don't mention competition.
            If the post gives a monthly salary or no price at all, set "amount" to 0 (meaning: to be agreed) and say in
            priceNote what range is fair for this work in Iran today; "days" is your realistic delivery or start time.
        """.trimIndent()
    }
}
