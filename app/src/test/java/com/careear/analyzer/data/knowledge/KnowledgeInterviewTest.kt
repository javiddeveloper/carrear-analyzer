package com.careear.analyzer.data.knowledge

import com.careear.analyzer.data.knowledge.KnowledgeInterview.Companion.parseProposals
import com.careear.analyzer.data.knowledge.KnowledgeInterview.Companion.parseQuestions
import com.careear.analyzer.data.knowledge.KnowledgeInterview.Proposal
import com.careear.analyzer.data.knowledge.KnowledgeInterview.Question
import com.careear.analyzer.data.model.ResumeProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeInterviewTest {
    @Test fun readsWellFormedQuestions() {
        val qs = parseQuestions("""{"questions":[{"text":"حقوق دلخواهت چقدر است؟","why":"برای قضاوت آگهی","kind":"criterion","options":["۳۰ میلیون","۵۰ میلیون"]},
            {"text":"متن‌ها رسمی باشند یا صمیمی؟","kind":"tone","options":[]}]}""")
        assertEquals(2, qs.size)
        assertEquals(KnowledgeKind.Criterion, qs[0].kind)
        assertEquals(listOf("۳۰ میلیون", "۵۰ میلیون"), qs[0].options)
        assertEquals(KnowledgeKind.Tone, qs[1].kind)
        assertEquals("", qs[1].why)
    }

    @Test fun questionsSurviveSloppyAnswers() {
        val qs = parseQuestions("""{"items":[{"question":"  سؤال   یک "},{"q":"سؤال یک"},{"text":""},"سؤال دو",{"text":"سه","kind":"???","options":["a","a"," ","b","c","d","e"]}]}""")
        assertEquals(listOf("سؤال یک", "سؤال دو", "سه"), qs.map { it.text })
        assertEquals(KnowledgeKind.Criterion, qs[2].kind)
        assertEquals(listOf("a", "b", "c", "d"), qs[2].options)
    }

    @Test fun questionsAreCappedAndShortened() {
        val many = (1..9).joinToString(",") { """{"text":"سؤال $it ${"خیلی ".repeat(80)}"}""" }
        val qs = parseQuestions("""{"questions":[$many]}""")
        assertEquals(KnowledgeInterview.MAX_QUESTIONS, qs.size)
        assertTrue(qs.all { it.text.length <= KnowledgeInterview.MAX_QUESTION_CHARS && it.text.endsWith("…") })
    }

    @Test fun brokenOrEmptyAnswersGiveNothing() {
        assertTrue(parseQuestions("not json").isEmpty())
        assertTrue(parseQuestions("{}").isEmpty())
        assertTrue(parseQuestions("""{"questions":"x"}""").isEmpty())
        assertTrue(parseProposals("{oops", KnowledgeScope.All, emptyList()).isEmpty())
        assertTrue(parseProposals("""{"entries":[]}""", KnowledgeScope.All, emptyList()).isEmpty())
    }

    @Test fun aBareArrayStrippedByTheClientStillParses() {
        // AiClient.extractJson cuts «[{..},{..}]» down to «{..},{..}».
        val qs = parseQuestions("""{"text":"یک"},{"text":"دو"}""")
        assertEquals(listOf("یک", "دو"), qs.map { it.text })
    }

    @Test fun proposalsAreValidated() {
        val ps = parseProposals(
            """{"entries":[
              {"kind":"rule","scope":"freelance","text":"قیمت را زیر بودجه نده."},
              {"kind":"criterion","scope":"employment","text":"فقط دورکاری"},
              {"kind":"tone","scope":"all","text":"رسمی و کوتاه"},
              {"kind":"wish","text":"نامعلوم"},
              {"kind":"fact","text":"   "},
              {"kind":"Rule","text":"قیمت را زیر بودجه نده"}
            ]}""",
            KnowledgeScope.Freelance, emptyList(),
        )
        assertEquals(
            listOf(
                Proposal(KnowledgeScope.Freelance, KnowledgeKind.Rule, "قیمت را زیر بودجه نده."),
                // Asked for employment inside a freelance interview: kept in the interview's scope.
                Proposal(KnowledgeScope.Freelance, KnowledgeKind.Criterion, "فقط دورکاری"),
                Proposal(KnowledgeScope.All, KnowledgeKind.Tone, "رسمی و کوتاه"),
            ),
            ps,
        )
    }

    @Test fun generalInterviewMayAimAtACategory() {
        val ps = parseProposals("""{"entries":[{"kind":"criterion","scope":"employment","text":"شرکت بزرگ"},{"kind":"tone","text":"صمیمی"}]}""", KnowledgeScope.All, emptyList())
        assertEquals(KnowledgeScope.Employment, ps[0].scope)
        assertEquals("missing scope falls back to the interview's", KnowledgeScope.All, ps[1].scope)
    }

    @Test fun knownEntriesAreNotSuggestedAgain() {
        val existing = listOf(
            KnowledgeEntry("1", KnowledgeScope.All, KnowledgeKind.Rule, "هرگز سابقه نساز"),
            KnowledgeEntry("2", KnowledgeScope.Employment, KnowledgeKind.Criterion, "فقط تهران"),
        )
        val ps = parseProposals(
            """{"entries":[{"kind":"rule","text":"هرگز سابقه نساز."},{"kind":"criterion","text":"فقط تهران"},{"kind":"tone","text":"تازه"}]}""",
            KnowledgeScope.Freelance, existing,
        )
        // «فقط تهران» is only known for employment, so for freelance it is new.
        assertEquals(listOf("فقط تهران", "تازه"), ps.map { it.text })
    }

    @Test fun longProposalsFitTheStore() {
        val ps = parseProposals("""{"entries":[{"kind":"fact","text":"${"کلمه ".repeat(120)}"}]}""", KnowledgeScope.All, emptyList())
        assertTrue(ps.single().text.length <= KnowledgeStore.MAX_CHARS)
        assertTrue(ps.single().text.endsWith("…"))
    }

    @Test fun proposalsAreCapped() {
        val many = (1..20).joinToString(",") { """{"kind":"fact","text":"دانستنی $it"}""" }
        assertEquals(KnowledgeInterview.MAX_PROPOSALS, parseProposals("""{"entries":[$many]}""", KnowledgeScope.All, emptyList()).size)
    }

    @Test fun kindsAndScopesAreReadLeniently() {
        assertEquals(KnowledgeKind.Tone, KnowledgeInterview.kindOf("لحن"))
        assertEquals(KnowledgeKind.Tone, KnowledgeInterview.kindOf(" Style "))
        assertEquals(KnowledgeKind.Criterion, KnowledgeInterview.kindOf("criteria"))
        assertEquals(null, KnowledgeInterview.kindOf("hmm"))
        assertEquals(null, KnowledgeInterview.kindOf(null))
        assertEquals(KnowledgeScope.All, KnowledgeInterview.scopeOf("both"))
        assertEquals(KnowledgeScope.Freelance, KnowledgeInterview.scopeOf("فریلنسر"))
        assertEquals(null, KnowledgeInterview.scopeOf("x"))
        // The label is now «فریلنسر»; the model may still write the older words.
        assertEquals(KnowledgeScope.Freelance, KnowledgeInterview.scopeOf("فریلنسر"))
        assertEquals(KnowledgeScope.Freelance, KnowledgeInterview.scopeOf("فریلنسی"))
        assertEquals(KnowledgeScope.Freelance, KnowledgeInterview.scopeOf("فریلنسری"))
    }

    @Test fun onlyTickedAndNonBlankSuggestionsAreSavedWithEdits() {
        val ps = listOf(
            Proposal(KnowledgeScope.All, KnowledgeKind.Rule, "یک"),
            Proposal(KnowledgeScope.All, KnowledgeKind.Tone, "دو"),
            Proposal(KnowledgeScope.Freelance, KnowledgeKind.Fact, "سه"),
        )
        val d = KnowledgeInterview.drafts(ps, setOf(0, 2, 7), mapOf(0 to "  یکِ ویرایش‌شده ", 2 to "  "))
        assertEquals(listOf(KnowledgeStore.Draft(KnowledgeScope.All, KnowledgeKind.Rule, "یکِ ویرایش‌شده")), d)
        assertTrue(KnowledgeInterview.drafts(ps, emptySet(), emptyMap()).isEmpty())
    }

    @Test fun onlyAnsweredQuestionsAreSent() {
        val q = Question("س")
        val answered = KnowledgeInterview.answered(listOf(q to " ", q to "...", q to " بله "))
        assertEquals(listOf(q to "بله"), answered)
        val p = KnowledgeInterview.proposalsPrompt(KnowledgeScope.Freelance, answered, listOf(KnowledgeEntry("1", KnowledgeScope.All, KnowledgeKind.Rule, "موجود")))
        assertTrue(p.user.contains("Q: س") && p.user.contains("A: بله"))
        assertTrue(p.user.contains("موجود"))
        assertTrue(p.system.contains("freelance project work"))
        assertTrue(p.system.contains("use \"freelance\""))
        assertFalse(p.system.contains("{SCOPE}"))
    }

    @Test fun questionsPromptSendsTheProfileAndWhatIsKnown() {
        val about = KnowledgeInterview.about(ResumeProfile(targetRole = "اندروید", skills = listOf("Kotlin"), summary = "خلاصه"))
        assertTrue(about.contains("Looking for: اندروید") && about.contains("Kotlin") && about.contains("خلاصه"))
        assertEquals("", KnowledgeInterview.about(null))
        val p = KnowledgeInterview.questionsPrompt(KnowledgeScope.Employment, listOf(KnowledgeEntry("1", KnowledgeScope.All, KnowledgeKind.Tone, "رسمی", enabled = false)), about)
        assertTrue(p.user.contains("اندروید"))
        assertTrue("disabled entries are not listed as known", p.user.contains("(none yet)"))
        assertTrue(p.system.contains("regular jobs at companies"))
        assertFalse(p.system.contains("{SCOPE}"))
        assertTrue(KnowledgeInterview.questionsPrompt(KnowledgeScope.All, emptyList(), "").user.contains("(no résumé yet)"))
    }
}
