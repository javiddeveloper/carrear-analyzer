package com.careear.analyzer.data.linkedin

import com.careear.analyzer.data.ai.AiClient
import com.careear.analyzer.data.cache.JsonCache
import com.careear.analyzer.data.knowledge.KnowledgePrompt
import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.linkedin.Career
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlin.math.roundToInt

/** Deterministic career & tenure metrics computed directly from sampled teammates' LinkedIn timelines. */
@Serializable
data class LinkedInTeamStats(
    val sampledCurrent: Int = 0,
    val sampledPast: Int = 0,
    val avgExperienceMonths: Int? = null,
    val avgCurrentTenureMonths: Int? = null,
    val avgPastTenureMonths: Int? = null,
    val commentsRead: Int = 0,
)

/** One sampled teammate with deterministic durations + AI's short reading of their profile/comments. */
@Serializable
data class AnalyzedMember(
    val name: String = "",
    val url: String = "",
    val photo: String? = null,
    val headline: String? = null,
    val isPast: Boolean = false,
    val totalExperienceMonths: Int? = null,
    val companyTenureMonths: Int? = null,
    val commentCount: Int = 0,
    val note: String = "",
)

/** Full AI + deterministic LinkedIn intelligence report for a company & role. */
@Serializable
data class LinkedInTeamReport(
    val companyName: String = "",
    val companyUrl: String = "",
    val role: String = "",
    val overallVerdict: String = "",
    val professionalismScore: Int = 0,
    val professionalismLevel: String = "",
    val professionalismSummary: String = "",
    val professionalismSignals: List<String> = emptyList(),
    val growthTrend: String = "unknown",
    val growthSummary: String = "",
    val recentHiresSummary: String = "",
    val tenureSummary: String = "",
    val turnoverSignal: String = "",
    val cultureSummary: String = "",
    val cultureTraits: List<String> = emptyList(),
    val greenFlags: List<String> = emptyList(),
    val redFlags: List<String> = emptyList(),
    /** Optional per-member notes returned by AI before merging into [members]. */
    val memberNotes: List<MemberNote> = emptyList(),
    val stats: LinkedInTeamStats = LinkedInTeamStats(),
    val members: List<AnalyzedMember> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
) {
    @Serializable
    data class MemberNote(val name: String = "", val note: String = "")
}

/** Deterministic LinkedIn data collected for a company & role before sending to AI. */
data class LinkedInSnapshot(
    val company: LinkedInCompany,
    val role: String,
    val insights: LinkedInInsights?,
    val stats: LinkedInTeamStats,
    val members: List<AnalyzedMember>,
    val payloadJson: JsonObject,
) {
    /** Merges the AI's qualitative LinkedIn report with our exact deterministic stats & clickable members. */
    fun merge(aiReport: LinkedInTeamReport?): LinkedInTeamReport? {
        if (aiReport == null && insights == null && members.isEmpty()) return null
        val base = aiReport ?: LinkedInTeamReport()
        val noteByName = base.memberNotes.associate { PersianText.normalizeName(it.name) to it.note.trim() }
        val mergedMembers = members.map { m ->
            val note = noteByName[PersianText.normalizeName(m.name)]
                ?: noteByName.entries.firstOrNull { (k, _) -> k.isNotEmpty() && PersianText.normalizeName(m.name).contains(k) }?.value
                ?: m.note
            m.copy(note = note)
        }
        return base.copy(
            companyName = insights?.name?.ifBlank { company.name } ?: company.name,
            companyUrl = company.url,
            role = role,
            professionalismScore = base.professionalismScore.coerceIn(0, 100),
            growthTrend = base.growthTrend.lowercase().takeIf { it in setOf("growing", "stable", "shrinking", "unknown") } ?: "unknown",
            professionalismSignals = base.professionalismSignals.filter { it.isNotBlank() }.take(6),
            cultureTraits = base.cultureTraits.filter { it.isNotBlank() }.take(6),
            greenFlags = base.greenFlags.filter { it.isNotBlank() }.take(5),
            redFlags = base.redFlags.filter { it.isNotBlank() }.take(5),
            stats = stats,
            members = mergedMembers,
            memberNotes = emptyList(),
            createdAt = System.currentTimeMillis(),
        )
    }
}

/**
 * Builds a dedicated LinkedIn analysis for a company and role:
 * company growth & hiring trend, recent hires, sampled teammates' experience & tenure at the company,
 * team mood/culture from their comments, and an assessment of how senior/professional the team is.
 */
class LinkedInTeamAnalyzer(
    private val linkedIn: LinkedInSession,
    private val ai: AiClient,
    private val cache: JsonCache,
    private val knowledge: (ProfileCategory) -> KnowledgePrompt.Block = { KnowledgePrompt.Block("", 0, 0) },
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    private fun cacheKey(companyUrl: String, role: String): String =
        "li:team_analysis:${companyUrl.trimEnd('/').lowercase()}:${PersianText.normalizeName(role)}"

    suspend fun cached(companyUrl: String, role: String): LinkedInTeamReport? =
        cache.get(cacheKey(companyUrl, role), LinkedInTeamReport.serializer())?.value

    /**
     * Collects LinkedIn company insights + sampled current/past teammates' experience, tenure and
     * comments into a [LinkedInSnapshot] ready to embed in the main job analysis AI prompt.
     */
    suspend fun collectSnapshot(
        company: LinkedInCompany,
        role: String,
    ): LinkedInSnapshot? {
        if (!linkedIn.isSignedIn()) return null
        val insights = linkedIn.cachedInsights(company)
            ?: runCatching { linkedIn.insights(company) }.getOrNull()

        val companyNames = listOfNotNull(
            insights?.name?.takeIf { it.isNotBlank() },
            company.name.takeIf { it.isNotBlank() },
        ).distinct()

        val roleWords = LinkedInSession.roleWords(role)
        val ids = runCatching { linkedIn.idsOf(company) }.getOrDefault(emptyList())
        val currentList = if (ids.isNotEmpty()) {
            runCatching { linkedIn.searchPeople(PeopleQuery(currentIds = ids, keywords = roleWords), 1).people }.getOrDefault(emptyList())
        } else emptyList()
        val pastList = if (ids.isNotEmpty() && roleWords.isNotBlank()) {
            runCatching {
                linkedIn.searchPeople(PeopleQuery(pastIds = ids, keywords = LinkedInSession.anyRoleWord(roleWords)), 1).people
                    .filter { LinkedInSession.heldRole(it.match, roleWords, companyNames, it.headline) }
            }.getOrDefault(emptyList())
        } else emptyList()

        val targets = currentList.take(4).map { it to false } +
            pastList.filter { p -> currentList.none { it.url == p.url } }.take(2).map { it to true }

        val sampled = mutableListOf<SampledPeer>()
        targets.forEachIndexed { idx, (person, isPast) ->
            val profile = runCatching {
                linkedIn.cachedProfile(person.url) ?: linkedIn.profile(person.url, person.photo)
            }.getOrNull()
            val comments = if (idx < 3) {
                runCatching { linkedIn.comments(person.url).take(4) }.getOrDefault(emptyList())
            } else emptyList()
            val totalMonths = profile?.experience?.mapNotNull { Career.range(it.dates) }?.let { Career.span(it) }
            val companyMonths = profile?.experience
                ?.filter { exp -> matchesCompany(exp.org, companyNames) }
                ?.mapNotNull { Career.range(it.dates) }
                ?.let { Career.span(it) }
            sampled += SampledPeer(person, profile, isPast, totalMonths, companyMonths, comments)
        }

        if (insights == null && sampled.isEmpty()) return null
        val currentSampled = sampled.filterNot { it.isPast }
        val pastSampled = sampled.filter { it.isPast }
        val stats = LinkedInTeamStats(
            sampledCurrent = currentSampled.size,
            sampledPast = pastSampled.size,
            avgExperienceMonths = averageOrNull(currentSampled.mapNotNull { it.totalExperienceMonths }),
            avgCurrentTenureMonths = averageOrNull(currentSampled.mapNotNull { it.companyTenureMonths }),
            avgPastTenureMonths = averageOrNull(pastSampled.mapNotNull { it.companyTenureMonths }),
            commentsRead = sampled.sumOf { it.comments.size },
        )
        val members = sampled.map { sp ->
            AnalyzedMember(
                name = sp.profile?.name?.takeIf { it.isNotBlank() } ?: sp.person.name,
                url = sp.person.url,
                photo = sp.profile?.photo ?: sp.person.photo,
                headline = sp.profile?.headline ?: sp.person.headline,
                isPast = sp.isPast,
                totalExperienceMonths = sp.totalExperienceMonths,
                companyTenureMonths = sp.companyTenureMonths,
                commentCount = sp.comments.size,
            )
        }
        val payload = buildPayload(company, roleWords.ifBlank { role }, insights, stats, sampled)
        return LinkedInSnapshot(company, roleWords.ifBlank { role }, insights, stats, members, payload)
    }

    suspend fun analyze(
        company: LinkedInCompany,
        role: String,
        initialInsights: LinkedInInsights?,
        currentPeers: List<LinkedInPerson>,
        pastPeers: List<LinkedInPerson>,
        onProgress: (String) -> Unit,
    ): LinkedInTeamReport {
        if (!linkedIn.isSignedIn()) throw LinkedInLoginRequired()

        onProgress("در حال خواندن روند رشد و اطلاعات شرکت از لینکدین…")
        val insights = initialInsights
            ?: linkedIn.cachedInsights(company)
            ?: runCatching { linkedIn.insights(company) }.getOrNull()

        val companyNames = listOfNotNull(
            insights?.name?.takeIf { it.isNotBlank() },
            company.name.takeIf { it.isNotBlank() },
        ).distinct()

        // If the tab hasn't loaded peers yet, fetch a quick first page of current peers.
        val currentList = if (currentPeers.isNotEmpty()) currentPeers else {
            onProgress("در حال پیدا کردن هم‌گروهی‌های فعلی در شرکت…")
            runCatching {
                val ids = linkedIn.idsOf(company)
                linkedIn.searchPeople(PeopleQuery(currentIds = ids, keywords = role), 1).people
            }.getOrDefault(emptyList())
        }
        val pastList = pastPeers

        val targets = currentList.take(MAX_CURRENT).map { it to false } +
            pastList.filter { p -> currentList.none { it.url == p.url } }.take(MAX_PAST).map { it to true }

        val sampled = mutableListOf<SampledPeer>()
        targets.forEachIndexed { idx, (person, isPast) ->
            onProgress("در حال بررسی پروفایل هم‌گروهی‌ها (${PersianText.toPersianDigits((idx + 1).toString())} از ${PersianText.toPersianDigits(targets.size.toString())})…")
            val profile = runCatching {
                linkedIn.cachedProfile(person.url) ?: linkedIn.profile(person.url, person.photo)
            }.getOrNull()

            val comments = if (idx < MAX_COMMENTS_PEERS) {
                onProgress("در حال خواندن کامنت‌های ${person.name} (${PersianText.toPersianDigits((idx + 1).toString())} از ${PersianText.toPersianDigits(minOf(targets.size, MAX_COMMENTS_PEERS).toString())})…")
                runCatching { linkedIn.comments(person.url).take(MAX_COMMENTS_PER_PEER) }.getOrDefault(emptyList())
            } else emptyList()

            val totalMonths = profile?.experience?.mapNotNull { Career.range(it.dates) }?.let { Career.span(it) }
            val companyMonths = profile?.experience
                ?.filter { exp -> matchesCompany(exp.org, companyNames) }
                ?.mapNotNull { Career.range(it.dates) }
                ?.let { Career.span(it) }

            sampled += SampledPeer(
                person = person,
                profile = profile,
                isPast = isPast,
                totalExperienceMonths = totalMonths,
                companyTenureMonths = companyMonths,
                comments = comments,
            )
        }

        val currentSampled = sampled.filterNot { it.isPast }
        val pastSampled = sampled.filter { it.isPast }
        val stats = LinkedInTeamStats(
            sampledCurrent = currentSampled.size,
            sampledPast = pastSampled.size,
            avgExperienceMonths = averageOrNull(currentSampled.mapNotNull { it.totalExperienceMonths }),
            avgCurrentTenureMonths = averageOrNull(currentSampled.mapNotNull { it.companyTenureMonths }),
            avgPastTenureMonths = averageOrNull(pastSampled.mapNotNull { it.companyTenureMonths }),
            commentsRead = sampled.sumOf { it.comments.size },
        )

        onProgress("در حال تحلیل هوشمند داده‌های لینکدین…")
        val payload = buildPayload(company, role, insights, stats, sampled)
        val system = KnowledgePrompt.system(SYSTEM_PROMPT, knowledge(ProfileCategory.Employment))
        val answer = try {
            ai.chatJson(system, payload.toString(), maxTokens = 2_400)
        } catch (e: CancellationException) {
            throw e
        }

        val raw = json.decodeFromString(AiResponse.serializer(), answer.json)
        val noteByName = raw.memberNotes.associate { PersianText.normalizeName(it.name) to it.note.trim() }

        val members = sampled.map { sp ->
            val name = sp.profile?.name?.takeIf { it.isNotBlank() } ?: sp.person.name
            val note = noteByName[PersianText.normalizeName(name)]
                ?: noteByName.entries.firstOrNull { (k, _) -> k.isNotEmpty() && PersianText.normalizeName(name).contains(k) }?.value
                ?: ""
            AnalyzedMember(
                name = name,
                url = sp.person.url,
                photo = sp.profile?.photo ?: sp.person.photo,
                headline = sp.profile?.headline ?: sp.person.headline,
                isPast = sp.isPast,
                totalExperienceMonths = sp.totalExperienceMonths,
                companyTenureMonths = sp.companyTenureMonths,
                commentCount = sp.comments.size,
                note = note,
            )
        }

        val report = LinkedInTeamReport(
            companyName = insights?.name?.ifBlank { company.name } ?: company.name,
            role = role,
            overallVerdict = raw.overallVerdict.trim(),
            professionalismScore = raw.professionalismScore.coerceIn(0, 100),
            professionalismLevel = raw.professionalismLevel.trim(),
            professionalismSummary = raw.professionalismSummary.trim(),
            professionalismSignals = raw.professionalismSignals.filter { it.isNotBlank() }.take(6),
            growthTrend = raw.growthTrend.lowercase().takeIf { it in TRENDS } ?: "unknown",
            growthSummary = raw.growthSummary.trim(),
            recentHiresSummary = raw.recentHiresSummary.trim(),
            tenureSummary = raw.tenureSummary.trim(),
            turnoverSignal = raw.turnoverSignal.trim(),
            cultureSummary = raw.cultureSummary.trim(),
            cultureTraits = raw.cultureTraits.filter { it.isNotBlank() }.take(6),
            greenFlags = raw.greenFlags.filter { it.isNotBlank() }.take(5),
            redFlags = raw.redFlags.filter { it.isNotBlank() }.take(5),
            stats = stats,
            members = members,
            createdAt = System.currentTimeMillis(),
        )
        cache.put(cacheKey(company.url, role), LinkedInTeamReport.serializer(), report)
        return report
    }

    private data class SampledPeer(
        val person: LinkedInPerson,
        val profile: LinkedInProfile?,
        val isPast: Boolean,
        val totalExperienceMonths: Int?,
        val companyTenureMonths: Int?,
        val comments: List<LinkedInComment>,
    )

    @Serializable
    private data class AiMemberNote(val name: String = "", val note: String = "")

    @Serializable
    private data class AiResponse(
        val overallVerdict: String = "",
        val professionalismScore: Int = 0,
        val professionalismLevel: String = "",
        val professionalismSummary: String = "",
        val professionalismSignals: List<String> = emptyList(),
        val growthTrend: String = "unknown",
        val growthSummary: String = "",
        val recentHiresSummary: String = "",
        val tenureSummary: String = "",
        val turnoverSignal: String = "",
        val cultureSummary: String = "",
        val cultureTraits: List<String> = emptyList(),
        val memberNotes: List<AiMemberNote> = emptyList(),
        val greenFlags: List<String> = emptyList(),
        val redFlags: List<String> = emptyList(),
    )

    private fun buildPayload(
        company: LinkedInCompany,
        role: String,
        insights: LinkedInInsights?,
        stats: LinkedInTeamStats,
        sampled: List<SampledPeer>,
    ): JsonObject = buildJsonObject {
        put("companyName", JsonPrimitive(insights?.name ?: company.name))
        put("targetRole", JsonPrimitive(role))
        insights?.let { put("companyInsights", LinkedInResume.forAnalysis(it)) }
        if (insights != null && insights.recentHirePeople.isNotEmpty()) {
            put("recentHirePeople", buildJsonArray {
                insights.recentHirePeople.take(8).forEach { h ->
                    add(buildJsonObject {
                        put("name", JsonPrimitive(h.name))
                        h.headline?.let { put("headline", JsonPrimitive(it)) }
                    })
                }
            })
        }
        put("teamStats", buildJsonObject {
            put("sampledCurrentCount", JsonPrimitive(stats.sampledCurrent))
            put("sampledPastCount", JsonPrimitive(stats.sampledPast))
            stats.avgExperienceMonths?.let { put("avgTotalExperienceMonths", JsonPrimitive(it)) }
            stats.avgCurrentTenureMonths?.let { put("avgCurrentTenureAtCompanyMonths", JsonPrimitive(it)) }
            stats.avgPastTenureMonths?.let { put("avgPastTenureAtCompanyMonths", JsonPrimitive(it)) }
            put("commentsReadCount", JsonPrimitive(stats.commentsRead))
        })
        put("sampledTeammates", buildJsonArray {
            sampled.forEach { sp ->
                add(buildJsonObject {
                    put("name", JsonPrimitive(sp.profile?.name ?: sp.person.name))
                    put("status", JsonPrimitive(if (sp.isPast) "past_employee" else "current_employee"))
                    (sp.profile?.headline ?: sp.person.headline)?.let { put("headline", JsonPrimitive(it)) }
                    sp.totalExperienceMonths?.let { put("totalExperienceMonths", JsonPrimitive(it)) }
                    sp.companyTenureMonths?.let { put("tenureAtThisCompanyMonths", JsonPrimitive(it)) }
                    sp.profile?.about?.take(350)?.let { put("about", JsonPrimitive(it)) }
                    if (!sp.profile?.experience.isNullOrEmpty()) {
                        put("experience", buildJsonArray {
                            sp.profile!!.experience.take(5).forEach { e ->
                                add(buildJsonObject {
                                    put("title", JsonPrimitive(e.title))
                                    e.org?.let { put("org", JsonPrimitive(it)) }
                                    e.dates?.let { put("dates", JsonPrimitive(it)) }
                                })
                            }
                        })
                    }
                    if (!sp.profile?.education.isNullOrEmpty()) {
                        put("education", JsonArray(sp.profile!!.education.take(2).map { JsonPrimitive(listOfNotNull(it.school, it.degree).joinToString(" - ")) }))
                    }
                    if (sp.comments.isNotEmpty()) {
                        put("recentComments", buildJsonArray {
                            sp.comments.forEach { cm ->
                                add(buildJsonObject {
                                    put("onPostBy", JsonPrimitive(cm.postAuthor))
                                    cm.postText?.take(160)?.let { put("postSnippet", JsonPrimitive(it)) }
                                    put("comment", JsonPrimitive(cm.text.take(260)))
                                    cm.ago?.let { put("ago", JsonPrimitive(it)) }
                                })
                            }
                        })
                    }
                })
            }
        })
    }

    companion object {
        private const val MAX_CURRENT = 5
        private const val MAX_PAST = 2
        private const val MAX_COMMENTS_PEERS = 4
        private const val MAX_COMMENTS_PER_PEER = 5
        private val TRENDS = setOf("growing", "stable", "shrinking", "unknown")

        internal fun averageOrNull(values: List<Int>): Int? =
            if (values.isEmpty()) null else values.average().roundToInt()

        internal fun matchesCompany(org: String?, companyNames: List<String>): Boolean {
            if (org.isNullOrBlank()) return false
            val o = squash(org)
            if (o.length < 2) return false
            return companyNames.any { c ->
                val cn = squash(c)
                cn.length >= 2 && (o.contains(cn) || cn.contains(o))
            }
        }

        private fun squash(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

        private val SYSTEM_PROMPT = """
            You are an expert technical career & team-culture analyst. You receive real LinkedIn data for a company and
            sampled teammates (current and past) in the target role:
            - "companyInsights": company size, LinkedIn members, employeeGrowth, headcountByMonth (last 12 months),
              recentHires, employee skills/universities/functions.
            - "teamStats": exact computed average total career experience (months), average tenure at this company (months)
              for current and past teammates, and how many comments were read.
            - "sampledTeammates": each sampled person's headline, career history (titles, previous companies, dates),
              education, about text, and recent LinkedIn comments.

            Return ONLY a compact JSON object, ALL text in natural Persian (keep technical names as written):
            {
              "overallVerdict": string,              // 2-3 sentences summarizing the company & team from LinkedIn
              "professionalismScore": int 0-100,     // how senior, seasoned and professional the peer team looks
              "professionalismLevel": string,        // short Persian label e.g. «تیم حرفه‌ای و باسابقه» or «متوسط و رو به رشد» or «تیم جوان / تازه‌کار»
              "professionalismSummary": string,      // 2-3 sentences evaluating technical depth, previous companies, education & seniority
              "professionalismSignals": [string],    // 3-5 concrete bullets supporting the professionalism judgment
              "growthTrend": "growing"|"stable"|"shrinking"|"unknown",
              "growthSummary": string,               // 2 sentences analyzing headcount trend and employee growth %
              "recentHiresSummary": string,          // 1-2 sentences about recent hires (or say none were listed)
              "tenureSummary": string,               // 2 sentences analyzing how many years of experience peers have and how long they stay at this company
              "turnoverSignal": string,              // 1 sentence on retention/turnover comparing current vs past teammates
              "cultureSummary": string,              // 2-3 sentences reading teammates' mindset, tone, interests and team mood from their comments & bios;
                                                     // if commentsReadCount is 0, explicitly state no comments were available and base only on profiles
              "cultureTraits": [string],             // 3-5 short Persian tags (2-4 words each), e.g. «فنی و یادگیرنده», «فعال در کامیونیتی», «محتاط»
              "memberNotes": [{"name": string, "note": string}],
                                                     // 1 short Persian sentence per sampled teammate (exact same "name") noting their seniority, background & vibe
              "greenFlags": [string],                // up to 4 positive signals from LinkedIn
              "redFlags": [string]                   // up to 4 risks/warnings from LinkedIn (e.g. shrinking headcount, very short tenure, junior-heavy team)
            }
            Rules: Never invent facts or numbers not present in the JSON. Be honest when sample size or comments are limited.
        """.trimIndent()
    }
}
