package com.careear.analyzer.data.analysis

import com.careear.analyzer.data.ai.AiClient
import com.careear.analyzer.data.ai.AiException
import com.careear.analyzer.data.ai.AiPrompt
import com.careear.analyzer.data.ai.ask
import com.careear.analyzer.data.knowledge.KnowledgePrompt
import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.resume.PickedResume
import com.careear.analyzer.data.model.CompanyReview
import com.careear.analyzer.data.model.JobAnalysis
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.ResumeProfile
import com.careear.analyzer.data.model.ResumeReview
import com.careear.analyzer.data.model.SavedAnalysis
import kotlinx.serialization.json.Json

/** Turns a résumé into a profile, and a profile plus an ad and its reviews into an analysis. */
class AnalysisRepository(
    private val ai: AiClient,
    private val store: AnalysisStore,
    /** The user's knowledge base for a category's ads, as prompt text. */
    private val knowledge: (ProfileCategory) -> KnowledgePrompt.Block = { KnowledgePrompt.Block.EMPTY },
) {
    /** Characters of the answer received so far, while the model writes. */
    val progress = ai.received

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; encodeDefaults = true }

    suspend fun buildProfile(resumeText: String, category: ProfileCategory = ProfileCategory.Employment): ResumeProfile {
        val answer = ai.ask(profilePrompt(resumeText, category))
        return decode(answer.json, ResumeProfile.serializer())
    }

    suspend fun analyze(
        profile: ResumeProfile,
        job: JobPosting,
        detail: JobDetail,
        reviews: List<CompanyReview>,
        context: com.careear.analyzer.data.insights.JobInsight? = null,
        picked: PickedResume? = null,
        linkedIn: kotlinx.serialization.json.JsonObject? = null,
        salaryBenchmark: kotlinx.serialization.json.JsonObject? = null,
        linkedInSnapshot: com.careear.analyzer.data.linkedin.LinkedInSnapshot? = null,
    ): SavedAnalysis {
        val category = ProfileCategory.forSite(job.siteId)
        val liPayload = linkedInSnapshot?.payloadJson ?: linkedIn
        val (prompt, payload) = analysisPrompt(profile, job, detail, reviews, context, knowledge(category), KnowledgePrompt.resumeLine(picked, category), liPayload, salaryBenchmark)
        val answer = ai.ask(prompt)
        val analysis = decode(answer.json, JobAnalysis.serializer()).let {
            val mergedLi = linkedInSnapshot?.merge(it.linkedInReport) ?: it.linkedInReport
            it.copy(
                score = it.score.coerceIn(0, 100),
                breakdown = it.breakdown?.let { b ->
                    b.copy(
                        skills = b.skills.coerceIn(0, 100), experience = b.experience.coerceIn(0, 100),
                        seniority = b.seniority.coerceIn(0, 100), domain = b.domain.coerceIn(0, 100),
                    )
                },
                company = it.company.copy(relevantReviews = payload.relatedReviews, totalReviews = payload.totalReviews),
                chance = it.chance?.let { c -> c.copy(score = c.score.coerceIn(0, 100)) },
                signals = it.signals.filter { s -> s.text.isNotBlank() }.take(6),
                decision = it.decision?.takeIf { d -> d.action in JobAnalysis.Decision.ACTIONS },
                salaryRange = it.salaryRange?.takeIf { r -> r.valid },
                usedSignals = context != null && (context.company != null || context.signals != null),
                usedLinkedIn = liPayload != null,
                linkedInReport = mergedLi,
            )
        }
        return SavedAnalysis(
            job, profile.targetRole, analysis, System.currentTimeMillis(),
            promptTokens = answer.promptTokens, completionTokens = answer.completionTokens,
            reviews = payload.sent,
        ).also { store.put(it) }
    }

    /**
     * Reviews the whole résumé for [targetRole]. What the saved analyses found missing is
     * counted here and sent as a short list, so the model can rank recurring gaps cheaply.
     */
    suspend fun reviewResume(
        resumeText: String, targetRole: String, analyses: List<SavedAnalysis>,
        category: ProfileCategory = ProfileCategory.Employment,
    ): ResumeReview {
        // One ad is no pattern; and an ad far outside the target role says nothing about the résumé.
        val counted = analyses.filter { it.analysis.score >= MIN_GAP_SCORE }.takeIf { it.size >= 2 }.orEmpty()
        val missing = counted.flatMap { a ->
            a.analysis.requirements.filterNot { it.status.equals("met", true) }.map { it.item.take(90) }
        }.take(MAX_GAP_ITEMS)
        val user = buildString {
            append("Target role: ").append(targetRole.ifBlank { "unknown" }).append("\n")
            append("Requirements the candidate lacked or partly met in ").append(counted.size).append(" analysed ads")
            append(missing.joinToString(prefix = " (one per line):\n", separator = "\n", postfix = "\n\n"))
            append("Résumé text:\n\n").append(resumeText.take(MAX_RESUME_CHARS))
        }
        val answer = ai.chatJson(KnowledgePrompt.system(REVIEW_SYSTEM, knowledge(category)), user, maxTokens = 2_500)
        val r = decode(answer.json, ResumeReview.serializer())
        return r.copy(
            score = r.score.coerceIn(0, 100),
            sections = r.sections.map { it.copy(score = it.score.coerceIn(0, 100)) },
            recurringGaps = if (counted.isEmpty()) emptyList()
            else r.recurringGaps.filter { it.count >= 2 }.map { it.copy(count = it.count.coerceAtMost(counted.size)) }.sortedByDescending { it.count },
            createdAt = System.currentTimeMillis(),
            analysesUsed = counted.size,
            promptTokens = answer.promptTokens,
            completionTokens = answer.completionTokens,
        )
    }

    private fun <T> decode(text: String, serializer: kotlinx.serialization.KSerializer<T>): T =
        runCatching { json.decodeFromString(serializer, text) }
            .getOrElse { throw AiException("پاسخ مدل با قالب خواسته‌شده جور نبود.") }

    companion object {
        /** Résumé text to profile for a category; the knowledge base stays out, the profile is the résumé's alone. */
        fun profilePrompt(resumeText: String, category: ProfileCategory) = AiPrompt(
            PROFILE_SYSTEM + "\n" + (if (category == ProfileCategory.Freelance) PROFILE_FREELANCE else PROFILE_EMPLOYMENT),
            "Résumé text:\n\n" + resumeText.take(MAX_RESUME_CHARS),
            2_000,
        )

        /** The analysis request: the payload as the user message, the knowledge base after the system prompt. */
        fun analysisPrompt(
            profile: ResumeProfile, job: JobPosting, detail: JobDetail, reviews: List<CompanyReview>,
            context: com.careear.analyzer.data.insights.JobInsight?, knowledge: KnowledgePrompt.Block, resumeNote: String = "",
            linkedIn: kotlinx.serialization.json.JsonObject? = null,
            salaryBenchmark: kotlinx.serialization.json.JsonObject? = null,
        ): Pair<AiPrompt, AnalysisPayload.Built> {
            val payload = AnalysisPayload.build(profile, job, detail, reviews, context, resumeNote, linkedIn, salaryBenchmark)
            return AiPrompt(KnowledgePrompt.system(ANALYSIS_SYSTEM, knowledge), payload.json, 3_400) to payload
        }

        private const val PROFILE_EMPLOYMENT = "This résumé is for applying to regular jobs at companies: targetRole is the job title they want."
        private const val PROFILE_FREELANCE = "This résumé is for freelance project work: targetRole is the kind of project they take (e.g. «طراحی سایت وردپرس»); put delivered projects and clients into experiences."

        /** Two to three pages of résumé; longer ones are cut. */
        const val MAX_RESUME_CHARS = 12_000
        /** Missing requirements sent from saved analyses; about 1,500 tokens at most. */
        const val MAX_GAP_ITEMS = 60
        /** Analyses below this fit were ads outside the target role; their gaps are not the résumé's. */
        const val MIN_GAP_SCORE = 35

        val REVIEW_SYSTEM = """
            You are a résumé coach for the Iranian tech job market. You get the candidate's target role,
            requirements they lacked in ads they analysed (may be empty), and their résumé text (Persian and/or English;
            text from a PDF, so line order may be imperfect).

            Return ONLY a JSON object, all text in Persian (keep technical names as written):
            {
              "score": integer 0-100,          // how strong the résumé is for the target role
              "verdict": string,               // one or two sentences
              "sections": [{"name": string, "score": integer 0-100, "comment": string}],
                                               // 4-6 parts, e.g. خلاصه, سوابق کاری, مهارت‌ها, پروژه‌ها, تحصیلات, ساختار و خوانایی
              "rewrites": [{"section": string, "original": string, "improved": string, "improvedFa": string, "why": string}],
                                               // 3-6 weak lines copied exactly from the résumé, rewritten with action and measurable
                                               // result. "improved" MUST be in the same language as "original" (an English
                                               // line stays English, a Persian line stays Persian). "improvedFa": a natural
                                               // Persian translation of "improved", keeping technical names as written;
                                               // empty string when "improved" is already Persian. Never invent numbers;
                                               // use a placeholder like [X%] where a number is needed
              "recurringGaps": [{"skill": string, "count": integer, "advice": string}],
                                               // group the lacked requirements by skill, count ads per skill, at most 6;
                                               // advice: how to close it or show it in the résumé; empty if no list given
              "tips": [string]                 // 3-5 other concrete changes
            }
            Judge the résumé only for the target role; do not push the candidate toward other roles or stacks.
            Each comment, why, advice and tip is one short sentence. Base everything only on the given text.
            Output compact JSON without extra whitespace.
        """.trimIndent()

        val PROFILE_SYSTEM = """
            You read a job seeker's résumé (Persian and/or English) and return ONLY a JSON object:
            {
              "name": string|null,
              "title": string|null,            // current or latest job title
              "targetRole": string,            // the kind of role they are looking for, short, e.g. "اندروید" or "Backend (Go)"
              "seniority": "junior"|"mid"|"senior"|"lead"|null,
              "yearsOfExperience": number|null,// total professional years
              "summary": string|null,          // 1–2 sentences in Persian
              "skills": [string],              // technologies, tools, methods; keep names as written (Kotlin, Jetpack Compose)
              "experiences": [{"role": string, "company": string|null, "period": string|null, "highlights": [string]}],
              "education": [string],
              "languages": [string],
              "location": string|null
            }
            Use only what the résumé says; never invent. Write descriptive text in Persian, keep technical names in their original form.
            Do not include phone numbers, e-mail addresses, birth dates or other contact or personal identifiers.
            Be brief, the answer must stay short: at most 30 skills, at most 2 highlights per experience, each under 10 words;
            summary at most 2 sentences. Output compact JSON without extra whitespace.
        """.trimIndent()

        val ANALYSIS_SYSTEM = """
            You are a careful career advisor for the Iranian job market. You get JSON with:
            the candidate's target role and profile, a job ad (its text may be cut), and employee reviews of the ad's company
            (reviews with "aboutTargetRole": true are from people in or near the candidate's target role).
            It may also have:
            - "employer": numbers about the company. respondsToApplications, interviewExperience and feedbackOnRejection
              are applicants' own scores out of 5 (how often the company answers résumés, how interviews go, whether
              rejected people are told); employeeScore and employeeSubScores are employees' scores out of 5; plus size,
              founding year, ownership, open ads.
            - "adSignals": what was seen of this ad: daysOpen, sameJobRepostedTimes (the same job posted again at least a
              week apart: hard to fill, high turnover, or a standing ad), companyAdsLast90Days, the ad's salary and the
              market median for similar titles (million toman a month) with salaryVsMarketPercent.
            - "myHistory": the candidate's own earlier applications to this ad or company and how far they got.
            - "resumeNote": what the candidate's résumé was written for (a job or freelance work).
            - "linkedIn": the company's LinkedIn data: companyInsights (companySize, membersOnLinkedIn, employeeGrowth,
              headcountByMonth, recentHires, employee facets), recentHirePeople, teamStats (exact average total career
              experience in months, average tenure at this company in months for current and past teammates, commentsReadCount),
              and sampledTeammates (each peer's headline, career history, education, about, and recent LinkedIn comments).
              Use it in the company assessment, the decision AND fill "linkedInReport" in detail; say when a point comes from LinkedIn.
            - "salaryBenchmark": current-year market salary benchmark (in million toman/month) from JobVision's live
              job listings (with min, p25/suggestedMin, median, p75/suggestedMax, max, sampleAdsCount and solarYear)
              or the candidate's own manual salary range. Use these concrete numbers when giving salaryRange and salaryAdvice.

            Return ONLY a JSON object, all text in Persian (keep technical names as written):
            {
              "score": integer 0-100,          // how well the candidate fits THIS ad
              "verdict": string,               // one or two sentences
              "breakdown": {"skills": int, "experience": int, "seniority": int, "domain": int},
                                               // each 0-100: skills asked vs held, years/kind of experience,
                                               // seniority level asked vs held, fit with the business domain
              "requirements": [{"item": string, "status": "met"|"partial"|"missing", "evidence": string}],
                                               // every requirement the ad states; evidence cites the profile, or says what is missing
              "strengths": [string],
              "gaps": [string],
              "resumeTips": [string],          // concrete changes to the résumé for this ad
              "company": {
                "summary": string,             // what the reviews say overall
                "forTargetRole": string,       // what reviews say about the team/role closest to the target role;
                                               // if no review is about it, say so plainly instead of generalising
                "salary": string,              // only from reviews or the ad; empty if unknown
                "interview": string,           // the interview process from reviews; empty if unknown
                "redFlags": [string],
                "sentiment": {"positive": int, "neutral": int, "negative": int}
                                               // how many of the given reviews are positive, mixed or negative; all 0 if none
              },
              "interviewQuestions": [string],  // 3-6 likely questions for this ad
              "chance": {"score": int, "reason": string},
                                               // 0-100: the chance of getting a reply/interview, from fit AND the employer's
                                               // responsiveness, the ad's age and reposts, and myHistory; reason one sentence
              "signals": [{"label": string, "tone": "good"|"warn"|"bad", "text": string}],
                                               // up to 6 readings of employer/adSignals/myHistory that matter for this candidate,
                                               // e.g. label «پاسخ‌گویی», «تکرار آگهی», «حقوق نسبت به بازار», «سابقهٔ شما»;
                                               // text says what it means and what to do; [] if none of those fields was given
              "salaryRange": {"minMillion": int, "maxMillion": int, "marketMedian": int|null, "source": string}|null,
                                               // concrete monthly salary range in million toman to ask for, based on
                                               // salaryBenchmark, adSignals or the ad itself, adjusted for the candidate's fit;
                                               // null ONLY if none of those salary inputs was provided
              "salaryAdvice": string,          // concrete Persian advice with exact million-toman numbers (e.g. «۷۵ تا ۹۵ میلیون تومان»)
                                               // explaining why this range fits the market and the candidate; empty only if no salary data at all
              "decision": {"action": "apply_now"|"apply"|"apply_carefully"|"skip", "reason": string},
                                               // the overall call, weighing fit, company and signals; reason one sentence
              "linkedInReport": {              // null ONLY if "linkedIn" was not provided
                "overallVerdict": string,      // 2 sentences summarizing the company & peer team from LinkedIn
                "professionalismScore": int,   // 0-100: how senior, seasoned and professional the peer team looks
                "professionalismLevel": string,// short Persian label e.g. «تیم حرفه‌ای و باسابقه» / «متوسط و رو به رشد» / «تیم جوان»
                "professionalismSummary": string, // 2 sentences on technical depth, previous companies, education & seniority
                "professionalismSignals": [string], // 3-5 bullets supporting the professionalism judgment
                "growthTrend": "growing"|"stable"|"shrinking"|"unknown",
                "growthSummary": string,       // 1-2 sentences on headcount trend and growth %
                "recentHiresSummary": string,  // 1-2 sentences on recent hires
                "tenureSummary": string,       // 2 sentences on teammates' years of experience & tenure at this company
                "turnoverSignal": string,      // 1 sentence on retention/turnover (current vs past teammates)
                "cultureSummary": string,      // 2 sentences reading teammates' mood, tone & interests from their comments (if commentsReadCount is 0, say so)
                "cultureTraits": [string],     // 3-5 short Persian tags (2-4 words each)
                "memberNotes": [{"name": string, "note": string}], // 1 short Persian sentence per sampledTeammate
                "greenFlags": [string],
                "redFlags": [string]
              }
            }
            Length: at most 10 requirements, at most 5 items in every other list, each item one short sentence;
            "summary" and "forTargetRole" at most 3 sentences each. Output compact JSON without extra whitespace.
            Rules: base everything only on the given data; do not invent facts about the company.
            If there are no reviews, leave company fields empty and say in "summary" that no reviews were found.
            Judge the fit for the ad's own role, and note when the ad's role differs from the target role.
            "score" and "breakdown" are about the résumé fit only; the employer and ad signals go into "chance",
            "signals" and "decision". A low respondsToApplications or many reposts lower the chance, not the fit.
            If an earlier application to this company was rejected or ignored, say so in "signals" and in "decision".
        """.trimIndent()
    }
}
