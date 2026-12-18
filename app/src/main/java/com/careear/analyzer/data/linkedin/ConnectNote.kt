package com.careear.analyzer.data.linkedin

import com.careear.analyzer.data.ai.AiPrompt
import kotlinx.serialization.Serializable
import org.json.JSONObject

/** Why the user reaches out: someone in the ad's role, or HR about the opening. */
@Serializable
data class ConnectContext(val jobTitle: String? = null, val company: String? = null, val kind: String? = null) {
    val isHr get() = kind == "Hr"
}

/**
 * The note sent with a LinkedIn invite, written by the AI from the user's résumé and the person's
 * profile. LinkedIn cuts notes at 200 characters on a free account (300 with Premium), so the
 * prompt states the limit and [parse] drops any note that goes over it.
 */
object ConnectNote {
    fun prompt(resume: String, person: LinkedInProfile, ctx: ConnectContext?, limit: Int, persian: Boolean): AiPrompt {
        val purpose = when {
            ctx?.isHr == true -> "The person works in HR/recruiting at ${ctx.company ?: "the company"}. The user wants to ask about the open \"${ctx.jobTitle ?: "role"}\" position there and be considered."
            ctx?.jobTitle != null -> "The person works (or worked) at ${ctx.company ?: "the company"} in a role like \"${ctx.jobTitle}\", the role the user is applying for. The user wants to connect to learn about the team and the work, without asking for a referral outright."
            else -> "The user wants to connect for career reasons related to the person's field."
        }
        val system = """
            You write LinkedIn connection-request notes for a job seeker. Rules:
            - Each note is at most $limit characters INCLUDING spaces and punctuation; aim for ${limit - 25}–${limit - 5}.
            - Written in ${if (persian) "Persian (Farsi), natural and polite, not formal-stiff" else "English, natural and warm, not salesy"}.
            - Address the person by first name. Mention one concrete, true link between the user's résumé and the person or company (a skill, a domain, a shared background). Never invent facts not in the résumé.
            - No emojis, no hashtags, no links, no "I hope this finds you well", no begging.
            - End with a short, low-pressure reason to connect.
            Return JSON: {"notes":["...","...","..."]} with three different notes (different angles).
        """.trimIndent()
        val user = buildString {
            appendLine("PURPOSE: $purpose")
            appendLine()
            appendLine("PERSON:")
            appendLine("Name: ${person.name}")
            person.headline?.let { appendLine("Headline: $it") }
            person.company?.let { appendLine("Company: $it") }
            person.place?.let { appendLine("Location: $it") }
            person.experience.take(3).forEach { appendLine("Role: ${it.title}${it.org?.let { o -> " at $o" } ?: ""} (${it.dates ?: ""})") }
            person.about?.let { appendLine("About: ${it.take(500)}") }
            appendLine()
            appendLine("USER'S RÉSUMÉ:")
            appendLine(resume.take(3500))
        }
        return AiPrompt(system, user, maxTokens = 700)
    }

    /** The model's notes that fit in [limit], trimmed; an over-long one is cut at its last sentence that fits. */
    fun parse(json: String, limit: Int): List<String> {
        val arr = JSONObject(json).optJSONArray("notes") ?: return emptyList()
        return (0 until arr.length()).map { arr.optString(it).trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() }
            .mapNotNull { n -> if (n.length <= limit) n else shorten(n, limit) }
            .distinct()
    }

    private fun shorten(n: String, limit: Int): String? {
        val cut = n.take(limit)
        val end = cut.lastIndexOfAny(charArrayOf('.', '!', '؟', '?', '。'))
        return if (end >= limit / 2) cut.substring(0, end + 1) else null
    }

    /**
     * Run in LinkedIn's invite page: opens «Add a note» and puts [note] in its box, as typing would,
     * so LinkedIn counts it. It never presses Send; the user does.
     */
    fun fillScript(note: String): String {
        val q = JSONObject.quote(note)
        return """
            (function () {
              var tries = 0;
              function step() {
                tries++;
                var box = document.querySelector('textarea[name="message"], textarea#custom-message, textarea');
                if (!box) {
                  var add = Array.prototype.filter.call(document.querySelectorAll('button'), function (b) { return /Add a note/i.test(b.innerText); })[0];
                  if (add) add.click();
                  if (tries < 30) setTimeout(step, 400);
                  return;
                }
                var set = Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype, 'value').set;
                set.call(box, $q);
                box.dispatchEvent(new Event('input', { bubbles: true }));
                box.focus();
              }
              step();
            })();
        """.trimIndent()
    }
}
