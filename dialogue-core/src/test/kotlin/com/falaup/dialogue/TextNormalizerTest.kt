package com.falaup.dialogue

import com.falaup.dialogue.contract.TurnErrorCode
import com.falaup.dialogue.language.NormalizationResult
import com.falaup.dialogue.language.TextNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextNormalizerTest {

    @Test
    fun `rejects blank and punctuation-only inputs`() {
        val blank = TextNormalizer.normalizeAndValidate("   \t\n  ")
        assertTrue(blank is NormalizationResult.Invalid)
        assertEquals(TurnErrorCode.EMPTY_INPUT, (blank as NormalizationResult.Invalid).errorCode)

        val punctOnly = TextNormalizer.normalizeAndValidate("... !!! ???")
        assertTrue(punctOnly is NormalizationResult.Invalid)
        assertEquals(TurnErrorCode.EMPTY_INPUT, (punctOnly as NormalizationResult.Invalid).errorCode)
    }

    @Test
    fun `rejects inputs exceeding maxChars`() {
        val tooLong = "a".repeat(1001)
        val res = TextNormalizer.normalizeAndValidate(tooLong)
        assertTrue(res is NormalizationResult.Invalid)
        assertEquals(TurnErrorCode.INPUT_TOO_LONG, (res as NormalizationResult.Invalid).errorCode)
    }

    @Test
    fun `rejects inputs with more than 4 sentences`() {
        val fiveSentences = "One. Two. Three. Four. Five."
        val res = TextNormalizer.normalizeAndValidate(fiveSentences)
        assertTrue(res is NormalizationResult.Invalid)
        assertEquals(TurnErrorCode.TOO_MANY_SENTENCES, (res as NormalizationResult.Invalid).errorCode)

        val fourSentences = "Hi. One latte. Large. By card."
        val ok = TextNormalizer.normalizeAndValidate(fourSentences)
        assertTrue(ok is NormalizationResult.Valid)
        assertEquals(4, (ok as NormalizationResult.Valid).normalized.sentenceCount)
    }

    @Test
    fun `normalizes curly apostrophes and preserves exact UTF-16 offsets on rawText`() {
        val raw = "I\u2019d like a caf\u00e9 latte, please!"
        val res = TextNormalizer.normalizeAndValidate(raw) as NormalizationResult.Valid
        assertEquals(raw, res.normalized.rawText)

        for (tok in res.normalized.rawWordTokens) {
            assertTrue("start >= 0", tok.span.start >= 0)
            assertTrue("end <= raw.length", tok.span.endExclusive <= raw.length)
            assertTrue("non-empty span", tok.span.start < tok.span.endExclusive)
            assertEquals(tok.rawText, raw.substring(tok.span.start, tok.span.endExclusive))
        }
    }

    @Test
    fun `expands contextual contractions safely without mis-expanding had`() {
        val wouldCase = TextNormalizer.normalizeAndValidate("I'd like a latte.") as NormalizationResult.Valid
        val wouldWords = wouldCase.normalized.expandedTokens.filter { it.isWord }.map { it.text }
        assertTrue("Expected 'i would like', got $wouldWords", wouldWords.take(3) == listOf("i", "would", "like"))

        val hadCase = TextNormalizer.normalizeAndValidate("I'd been there before.") as NormalizationResult.Valid
        val hadWords = hadCase.normalized.expandedTokens.filter { it.isWord }.map { it.text }
        assertFalse("Must NOT expand I'd been -> would: $hadWords", "would" in hadWords)
    }

    @Test
    fun `preserves negations across unambiguous contractions`() {
        val res = TextNormalizer.normalizeAndValidate("I don't want oat milk.") as NormalizationResult.Valid
        val words = res.normalized.expandedTokens.filter { it.isWord }.map { it.text }
        assertTrue("Expected 'do' and 'not', got $words", listOf("do", "not").all { it in words })
    }

    @Test
    fun `splits clauses on contrast connectors and punctuation`() {
        val res = TextNormalizer.normalizeAndValidate("I asked for a latte, but actually a tea.") as NormalizationResult.Valid
        assertTrue("Expected >= 2 clauses, got ${res.normalized.clauses.size}", res.normalized.clauses.size >= 2)
        assertTrue(
            "Expected a contrast clause",
            res.normalized.clauses.any { it.startsWithContrast }
        )
    }
}
