package com.careear.analyzer.data.knowledge

import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.resume.PickedResume

/**
 * The one place the knowledge base becomes prompt text. Every AI task that writes or judges for
 * the user appends [block] to its system prompt, so the user's rules, criteria and tone reach
 * the model the same way everywhere, within a fixed size.
 */
object KnowledgePrompt {
    /** About 1,000 tokens of Persian at most. */
    const val BUDGET = 2_400

    data class Block(val text: String, val included: Int, val dropped: Int) {
        val isEmpty get() = included == 0

        companion object { val EMPTY = Block("", 0, 0) }
    }

    /**
     * The enabled entries for [category]'s ads (its own and the «همه» ones), rules first, then
     * criteria, tone and facts; within a kind the category's own before the general ones, oldest
     * first. Entries that would pass [budget] are left out and counted in [Block.dropped].
     */
    fun block(entries: List<KnowledgeEntry>, category: ProfileCategory, budget: Int = BUDGET): Block {
        val usable = entries.filter { it.enabled && it.scope.covers(category) && KnowledgeStore.key(it.text).isNotEmpty() }
            .distinctBy { KnowledgeStore.key(it.text) }
        if (usable.isEmpty()) return Block.EMPTY
        val header = header(category)
        var size = header.length
        var dropped = 0
        val chosen = mutableMapOf<KnowledgeKind, MutableList<String>>()
        KnowledgeKind.entries.forEach { kind ->
            usable.filter { it.kind == kind }
                .sortedWith(compareBy<KnowledgeEntry>({ it.scope == KnowledgeScope.All }, { it.createdAt }))
                .forEach { e ->
                    val line = "- " + KnowledgeStore.clean(e.text) + "\n"
                    val title = if (kind in chosen) 0 else kind.english.length + 2
                    if (size + title + line.length > budget) { dropped++; return@forEach }
                    size += title + line.length
                    chosen.getOrPut(kind) { mutableListOf() } += line
                }
        }
        if (chosen.isEmpty()) return Block("", 0, dropped)
        val text = buildString {
            append(header)
            KnowledgeKind.entries.forEach { kind ->
                chosen[kind]?.let { lines -> append(kind.english).append(":\n"); lines.forEach(::append) }
            }
        }.trimEnd()
        return Block(text, chosen.values.sumOf { it.size }, dropped)
    }

    private fun header(category: ProfileCategory) =
        "THE USER'S KNOWLEDGE BASE for ${category.english} — written by the user about themselves and what they want. " +
            "Follow it over your own defaults, but never against the facts given, never inventing experience, " +
            "and always in the JSON format asked above. Entries may be in Persian.\n"

    /** [base] with the block after it; [base] alone when the block is empty. */
    fun system(base: String, block: Block) = if (block.isEmpty) base else base.trimEnd() + "\n\n" + block.text

    /** A line telling the model what the résumé was written for, and when it doesn't match the ad. */
    fun resumeLine(picked: PickedResume?, adCategory: ProfileCategory): String {
        val r = picked?.resume ?: return ""
        return if (picked.exact) "The candidate's résumé below is their ${r.category.english} résumé${r.title.takeIf { it.isNotBlank() }?.let { " («$it»)" }.orEmpty()}."
        else "Note: the candidate has no résumé for ${adCategory.english}; the one below was written for ${r.category.english}. Use its skills and experience, and adapt them to this kind of work."
    }
}
