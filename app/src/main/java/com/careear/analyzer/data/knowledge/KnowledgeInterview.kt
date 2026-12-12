package com.careear.analyzer.data.knowledge

import com.careear.analyzer.data.ai.AiClient
import com.careear.analyzer.data.ai.AiException
import com.careear.analyzer.data.ai.AiPrompt
import com.careear.analyzer.data.ai.ask
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * «از من بپرس»: the AI asks a few questions about what the user wants, the user answers, the AI
 * turns the answers into knowledge entries, and only the ones the user ticks are saved.
 * Everything that reads the model's answer is a pure function here, so it is unit-tested
 * against good, partial and broken answers.
 */
class KnowledgeInterview(private val ai: AiClient) {

    data class Question(val text: String, val why: String = "", val kind: KnowledgeKind = KnowledgeKind.Criterion, val options: List<String> = emptyList())

    /** One suggested entry; [scope] is where it would be saved. */
    data class Proposal(val scope: KnowledgeScope, val kind: KnowledgeKind, val text: String)

    suspend fun questions(scope: KnowledgeScope, existing: List<KnowledgeEntry>, about: String): List<Question> {
        val answer = ai.ask(questionsPrompt(scope, existing, about))
        return parseQuestions(answer.json).ifEmpty { throw AiException("هوش مصنوعی سؤالی پیشنهاد نداد؛ دوباره امتحان کنید.") }
    }

    suspend fun proposals(scope: KnowledgeScope, answers: List<Pair<Question, String>>, existing: List<KnowledgeEntry>): List<Proposal> {
        val answered = answered(answers)
        if (answered.isEmpty()) throw IllegalArgumentException("دست‌کم به یک سؤال جواب بدهید.")
        val answer = ai.ask(proposalsPrompt(scope, answered, existing))
        return parseProposals(answer.json, scope, existing)
            .ifEmpty { throw AiException("از این جواب‌ها چیز تازه‌ای برای پایگاه دانش درنیامد.") }
    }

    companion object {
        const val MAX_QUESTIONS = 5
        const val MAX_PROPOSALS = 8
        const val MAX_QUESTION_CHARS = 220
        const val MAX_OPTIONS = 4
        const val MAX_OPTION_CHARS = 60
        /** Existing entries sent so the AI doesn't ask or suggest what is already known. */
        private const val EXISTING_CHARS = 1_800

        private val lenient = Json { ignoreUnknownKeys = true; isLenient = true }

        /**
         * What the user confirmed: the ticked suggestions ([selected] by index), each with the
         * user's own edit of its text when there is one. Blank edits drop the item.
         */
        fun drafts(proposals: List<Proposal>, selected: Set<Int>, edits: Map<Int, String>): List<KnowledgeStore.Draft> =
            proposals.mapIndexedNotNull { i, p ->
                if (i !in selected) return@mapIndexedNotNull null
                val text = KnowledgeStore.clean(edits[i] ?: p.text)
                if (KnowledgeStore.key(text).isEmpty()) null else KnowledgeStore.Draft(p.scope, p.kind, text)
            }

        /** A few lines about the user from their résumé profile, so questions fit them. */
        fun about(profile: com.careear.analyzer.data.model.ResumeProfile?): String {
            profile ?: return ""
            return listOfNotNull(
                profile.targetRole.takeIf { it.isNotBlank() }?.let { "Looking for: $it" },
                profile.title?.let { "Current title: $it" },
                profile.seniority?.let { "Seniority: $it" },
                profile.yearsOfExperience?.let { "Years of experience: $it" },
                profile.skills.takeIf { it.isNotEmpty() }?.let { "Skills: " + it.take(15).joinToString(", ") },
                profile.summary,
            ).joinToString("\n")
        }

        fun answered(answers: List<Pair<Question, String>>) =
            answers.map { (q, a) -> q to KnowledgeStore.clean(a) }.filter { KnowledgeStore.key(it.second).isNotEmpty() }

        private fun scopeText(scope: KnowledgeScope) = when (scope) {
            KnowledgeScope.All -> "all of their work (both regular jobs and freelance projects)"
            KnowledgeScope.Employment -> "regular jobs at companies (employment)"
            KnowledgeScope.Freelance -> "freelance project work"
        }

        private fun existingText(existing: List<KnowledgeEntry>): String {
            val sb = StringBuilder()
            for (e in existing.filter { it.enabled }) {
                val line = "- [${e.kind.name.lowercase()}, ${e.scope.name.lowercase()}] ${KnowledgeStore.clean(e.text)}\n"
                if (sb.length + line.length > EXISTING_CHARS) break
                sb.append(line)
            }
            return sb.toString().ifEmpty { "(none yet)\n" }
        }

        fun questionsPrompt(scope: KnowledgeScope, existing: List<KnowledgeEntry>, about: String) = AiPrompt(
            """
            You help an Iranian job seeker build a short knowledge base that an AI assistant will follow when it judges
            job ads and writes résumé changes and bids for them. Ask up to $MAX_QUESTIONS short, friendly questions in simple
            Persian (a 16-year-old must understand them) about $SCOPE_PLACEHOLDER that would most improve that help:
            what matters to them in work (criteria), how texts written for them should sound (tone), hard rules
            (always/never), and facts about them not usually in a résumé. Do not ask about what is already known.
            Answer ONLY with JSON:
            {"questions": [{"text": the question, "why": one short Persian line on how the answer helps,
                            "kind": "criterion" | "tone" | "rule" | "fact",
                            "options": up to $MAX_OPTIONS short example answers in Persian}]}
            """.trimIndent().replace(SCOPE_PLACEHOLDER, scopeText(scope)),
            buildString {
                appendLine("ABOUT THE USER (from their résumé):")
                appendLine(about.take(1_500).ifBlank { "(no résumé yet)" })
                appendLine()
                appendLine("ALREADY IN THE KNOWLEDGE BASE:")
                append(existingText(existing))
            },
            900,
        )

        fun proposalsPrompt(scope: KnowledgeScope, answered: List<Pair<Question, String>>, existing: List<KnowledgeEntry>) = AiPrompt(
            """
            Turn a job seeker's answers into knowledge-base entries an AI assistant will follow for $SCOPE_PLACEHOLDER.
            Each entry is ONE short, self-contained Persian sentence (at most 200 characters), written as an instruction
            or a fact about the user, e.g. «حقوق کمتر از ۴۰ میلیون تومان را پیشنهاد نکن.» or «متن پیشنهادها رسمی و کوتاه باشد.».
            Use only what the answers say; never invent. Skip answers like «نمی‌دانم» or «فرقی ندارد».
            Do not repeat entries already in the knowledge base. At most $MAX_PROPOSALS entries.
            Answer ONLY with JSON:
            {"entries": [{"kind": "rule" | "criterion" | "tone" | "fact", "scope": "all" | "employment" | "freelance", "text": string}]}
            "scope" is where the entry applies; use "${scope.name.lowercase()}" unless the answer clearly says otherwise.
            """.trimIndent().replace(SCOPE_PLACEHOLDER, scopeText(scope)),
            buildString {
                appendLine("QUESTIONS AND ANSWERS:")
                answered.forEachIndexed { i, (q, a) -> appendLine("${i + 1}. Q: ${q.text}"); appendLine("   A: $a") }
                appendLine()
                appendLine("ALREADY IN THE KNOWLEDGE BASE:")
                append(existingText(existing))
            },
            1_000,
        )

        private const val SCOPE_PLACEHOLDER = "{SCOPE}"

        /** «criterion», «Rule», «لحن», … to a kind; null when it means nothing known. */
        fun kindOf(raw: String?): KnowledgeKind? {
            val k = raw?.trim()?.lowercase() ?: return null
            return KnowledgeKind.entries.firstOrNull { it.name.lowercase() == k || it.label == k }
                ?: when (k) {
                    "criteria", "preference", "priority" -> KnowledgeKind.Criterion
                    "style", "voice" -> KnowledgeKind.Tone
                    "rules", "constraint", "must" -> KnowledgeKind.Rule
                    "facts", "info", "about" -> KnowledgeKind.Fact
                    else -> null
                }
        }

        fun scopeOf(raw: String?): KnowledgeScope? {
            val k = raw?.trim()?.lowercase() ?: return null
            return KnowledgeScope.entries.firstOrNull { it.name.lowercase() == k || it.label == k }
                ?: when (k) {
                    "both", "general", "any" -> KnowledgeScope.All
                    "job", "jobs" -> KnowledgeScope.Employment
                    "فریلنسی", "فریلنسری" -> KnowledgeScope.Freelance
                    else -> null
                }
        }

        /** The list under [key], or the answer itself when the model sent a bare array. */
        private fun list(json: String, key: String): List<JsonElement> {
            // AiClient keeps the text from the first «{» to the last «}»: a bare array loses its brackets.
            val root = runCatching { lenient.parseToJsonElement(json) }.getOrNull()
                ?: runCatching { lenient.parseToJsonElement("[$json]") }.getOrNull()
                ?: return emptyList()
            return when (root) {
                is JsonArray -> root
                is JsonObject -> (root[key] as? JsonArray) ?: root.values.firstOrNull { it is JsonArray } as? JsonArray ?: emptyList()
                else -> emptyList()
            }
        }

        private fun JsonElement.str(name: String): String? =
            ((this as? JsonObject)?.get(name) as? JsonPrimitive)?.contentOrNull

        /** Cuts at the last space before [max], so a word is not broken. */
        internal fun shorten(text: String, max: Int): String {
            if (text.length <= max) return text
            val cut = text.take(max - 1)
            val space = cut.lastIndexOf(' ')
            return (if (space > max / 2) cut.take(space) else cut).trimEnd() + "…"
        }

        fun parseQuestions(json: String): List<Question> {
            val seen = mutableSetOf<String>()
            return list(json, "questions").mapNotNull { el ->
                val text = (el as? JsonPrimitive)?.contentOrNull ?: el.str("text") ?: el.str("question") ?: el.str("q")
                val clean = KnowledgeStore.clean(text.orEmpty())
                if (KnowledgeStore.key(clean).isEmpty() || !seen.add(KnowledgeStore.key(clean))) return@mapNotNull null
                val options = ((el as? JsonObject)?.get("options") as? JsonArray).orEmpty()
                    .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.let(KnowledgeStore::clean) }
                    .filter { KnowledgeStore.key(it).isNotEmpty() }
                    .map { shorten(it, MAX_OPTION_CHARS) }
                    .distinctBy(KnowledgeStore::key)
                    .take(MAX_OPTIONS)
                Question(
                    text = shorten(clean, MAX_QUESTION_CHARS),
                    why = shorten(KnowledgeStore.clean(el.str("why").orEmpty()), MAX_QUESTION_CHARS),
                    kind = kindOf(el.str("kind")) ?: KnowledgeKind.Criterion,
                    options = options,
                )
            }.take(MAX_QUESTIONS)
        }

        /**
         * The model's entries, made safe to save: known kinds only, scope kept to [scope] or «همه»,
         * one line within [KnowledgeStore.MAX_CHARS], no repeats among themselves or of what is
         * already saved where it would apply.
         */
        fun parseProposals(json: String, scope: KnowledgeScope, existing: List<KnowledgeEntry>): List<Proposal> {
            val out = mutableListOf<Proposal>()
            list(json, "entries").forEach { el ->
                val kind = kindOf(el.str("kind")) ?: return@forEach
                val text = shorten(KnowledgeStore.clean(el.str("text").orEmpty()), KnowledgeStore.MAX_CHARS)
                if (KnowledgeStore.key(text).isEmpty()) return@forEach
                val asked = scopeOf(el.str("scope")) ?: scope
                val target = if (scope == KnowledgeScope.All || asked == KnowledgeScope.All || asked == scope) asked else scope
                val known = existing.any { e -> KnowledgeStore.same(e.text, text) && (e.scope == target || e.scope == KnowledgeScope.All) }
                val repeated = out.any { KnowledgeStore.same(it.text, text) }
                if (!known && !repeated) out += Proposal(target, kind, text)
            }
            return out.take(MAX_PROPOSALS)
        }
    }
}
