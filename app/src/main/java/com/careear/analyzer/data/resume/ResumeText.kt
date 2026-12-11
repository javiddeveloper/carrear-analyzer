package com.careear.analyzer.data.resume

import java.text.Normalizer

/** Cleans text pulled out of a PDF so Persian reads as normal text. */
object ResumeText {
    // Bidi marks and embeddings PDFs leave behind; ZWNJ (U+200C) is kept, Persian needs it.
    private val BIDI_CONTROLS = Regex("[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]")
    private val SPACES = Regex("[ \\t\\u00A0]+")
    private val BLANK_LINES = Regex("\\n{3,}")

    /**
     * The letters one glyph stands for, when it is an Arabic-script ligature: a lam-alef
     * presentation form (ﻻ ﻼ ﻷ …), or a glyph whose text is several Arabic letters. Else null.
     */
    fun ligatureLetters(unicode: String?): String? {
        if (unicode.isNullOrEmpty()) return null
        if (unicode.length == 1 && unicode[0] in '\uFEF5'..'\uFEFC') return Normalizer.normalize(unicode, Normalizer.Form.NFKC)
        return unicode.takeIf { it.length >= 2 && it.all { c -> c in '\u0600'..'\u06FF' } }
    }

    fun normalize(raw: String): String {
        // NFKC turns joined presentation forms («ﻣﻬﻨﺪﺱ») back into ordinary letters.
        val text = Normalizer.normalize(raw, Normalizer.Form.NFKC)
            .replace('ي', 'ی') // Arabic yeh
            .replace('ى', 'ی') // alef maksura
            .replace('ك', 'ک') // Arabic kaf
            .replace('\u06BE', 'ه') // two-eyed heh: some fonts' medial heh maps to it
            .replace("\r\n", "\n").replace('\r', '\n')
            .replace(BIDI_CONTROLS, "")
        return text.lines()
            .joinToString("\n") { it.replace(SPACES, " ").trim() }
            .replace(BLANK_LINES, "\n\n")
            .trim()
    }
}
