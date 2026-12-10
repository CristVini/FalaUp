package com.falaup.dialogue

import com.falaup.dialogue.content.ScenarioCompiler
import com.falaup.dialogue.contract.FactValue
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.TurnInput
import com.falaup.dialogue.contract.TurnOutcome
import com.falaup.dialogue.feedback.FeedbackEngine
import com.falaup.dialogue.feedback.FeedbackRuleRegistry
import com.falaup.dialogue.language.CanonicalToken
import com.falaup.dialogue.language.EnglishNumberNormalizer
import com.falaup.dialogue.language.GuidedPhraseMatcher
import com.falaup.dialogue.language.NormalizationResult
import com.falaup.dialogue.language.NumericKind
import com.falaup.dialogue.language.PhraseMatchClassification
import com.falaup.dialogue.language.TextNormalizer
import com.falaup.dialogue.runtime.RuleBasedDialogueEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EnglishNumberNormalizerTest {

    private fun canonicalize(text: String): List<CanonicalToken> {
        val norm = TextNormalizer.normalizeAndValidate(text) as NormalizationResult.Valid
        return norm.normalized.canonicalWords
    }

    private fun loadRegistry(): FeedbackRuleRegistry =
        FeedbackRuleRegistry.fromJson(File(resolveContentDir(), "shared/feedback_rules.v1.json").readText())

    private fun loadScenario(id: String) =
        ScenarioCompiler(feedbackRegistry = loadRegistry())
            .compile(File(resolveContentDir(), "scenarios/$id.json").readText())
            .scenario!!

    @Test
    fun `normalizes cardinals, compounds, hyphenated, hundreds, and thousands deterministically`() {
        val twoWords = canonicalize("I want two coffees")
        val twoDigits = canonicalize("I want 2 coffees")
        assertEquals(twoWords.map { it.text }, twoDigits.map { it.text })
        val twoTok = twoWords.first { it.numericKind == NumericKind.CARDINAL }
        assertEquals("2", twoTok.canonicalNumericValue)

        val compoundSpoken = canonicalize("I am twenty-five years old")
        val compoundSpace = canonicalize("I am twenty five years old")
        val compoundDigits = canonicalize("I am 25 years old")
        assertEquals(listOf("i", "am", "25", "years", "old"), compoundSpoken.map { it.text })
        assertEquals(compoundSpoken.map { it.text }, compoundSpace.map { it.text })
        assertEquals(compoundSpoken.map { it.text }, compoundDigits.map { it.text })

        val hundredAnd = canonicalize("one hundred and fifty")
        val hundredNoAnd = canonicalize("one hundred fifty")
        val hundredDigits = canonicalize("150")
        assertEquals(listOf("150"), hundredAnd.map { it.text })
        assertEquals(hundredAnd.map { it.text }, hundredNoAnd.map { it.text })
        assertEquals(hundredAnd.map { it.text }, hundredDigits.map { it.text })

        val thousandComma = canonicalize("one thousand five hundred")
        val thousandDigits = canonicalize("1,500")
        assertEquals(listOf("1500"), thousandComma.map { it.text })
        assertEquals(thousandComma.map { it.text }, thousandDigits.map { it.text })
    }

    @Test
    fun `normalizes ordinals, money, clock times, and alphanumeric or digit-by-digit identifiers`() {
        val ordWord = canonicalize("The second floor please")
        val ordDigit = canonicalize("The 2nd floor please")
        assertEquals(ordWord.map { it.text }, ordDigit.map { it.text })
        assertEquals(NumericKind.ORDINAL, ordWord.first { it.isNumber }.numericKind)
        assertEquals("2nd", ordWord.first { it.isNumber }.canonicalNumericValue)

        val moneyWords = canonicalize("It costs fifteen dollars")
        val moneySymbol = canonicalize("It costs $15")
        assertEquals(moneyWords.map { it.text }, moneySymbol.map { it.text })
        assertEquals(NumericKind.MONEY, moneyWords.first { it.isNumber }.numericKind)
        assertEquals("USD:1500", moneyWords.first { it.isNumber }.canonicalNumericValue)

        val timeWords = canonicalize("Meet at eight o'clock")
        val timeDigits = canonicalize("Meet at 8:00")
        assertEquals(timeWords.map { it.text }, timeDigits.map { it.text })
        assertEquals(NumericKind.TIME, timeWords.first { it.isNumber }.numericKind)

        val roomWords = canonicalize("I am in room two zero five")
        val roomDigits = canonicalize("I am in room 205")
        assertEquals(roomWords.map { it.text }, roomDigits.map { it.text })
        val roomTok = roomWords.first { it.isNumber }
        assertEquals(NumericKind.IDENTIFIER, roomTok.numericKind)
        assertEquals("205", roomTok.canonicalNumericValue)

        val gateWords = canonicalize("Boarding at gate B five")
        val gateDigits = canonicalize("Boarding at gate B5")
        assertEquals(gateWords.map { it.text }, gateDigits.map { it.text })
        assertEquals(NumericKind.IDENTIFIER, gateWords.last().numericKind)

        val flightWords = canonicalize("flight one zero four")
        val flightDigits = canonicalize("flight 104")
        assertEquals(flightWords.map { it.text }, flightDigits.map { it.text })
    }

    @Test
    fun `strictly blocks false numeric equivalences and out-of-context words`() {
        val coffee = loadScenario("daily_coffee_shop")

        // two != three
        val twoVsThree = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "I'd like two coffees, please.",
            transcript = "I'd like three coffees, please.",
            currentNodeId = coffee.initialNode
        )
        assertEquals(PhraseMatchClassification.MEANING_MISMATCH, twoVsThree.classification)

        // fifteen != fifty
        val fifteenVsFifty = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "fifteen dollars",
            transcript = "fifty dollars",
            currentNodeId = coffee.initialNode
        )
        assertEquals(PhraseMatchClassification.MEANING_MISMATCH, fifteenVsFifty.classification)

        // to / too NEVER treated as 2
        val toWords = canonicalize("I want to order too")
        assertTrue(toWords.none { it.isNumber })

        // Negative vs positive never equivalent
        val negTok = canonicalize("minus five").first { it.isNumber }
        val posTok = canonicalize("5").first { it.isNumber }
        assertTrue(negTok.isNegativeNumber)
        assertFalse(posTok.isNegativeNumber)
        assertNotEquals(negTok.canonicalNumericValue, posTok.canonicalNumericValue)

        // Different currencies never equivalent ($15 != 15 euros)
        val usdMoney = canonicalize("$15").first { it.isNumber }
        val eurMoney = canonicalize("15 euros").first { it.isNumber }
        assertNotEquals(usdMoney.canonicalNumericValue, eurMoney.canonicalNumericValue)

        // Cardinal vs ordinal never equivalent ("2" != "2nd")
        val cardTwo = canonicalize("Take 2").first { it.isNumber }
        val ordSecond = canonicalize("Take the second").first { it.isNumber }
        assertNotEquals(cardTwo.numericKind, ordSecond.numericKind)
        assertNotEquals(cardTwo.canonicalNumericValue, ordSecond.canonicalNumericValue)

        // Time-unit "second" ("wait a second") is NOT ordinal 2nd
        val waitSecond = canonicalize("Wait a second please")
        assertTrue(waitSecond.none { it.numericKind == NumericKind.ORDINAL })

        // Pronoun "one" ("this one") is NOT cardinal 1
        val thisOne = canonicalize("I want this one please")
        assertTrue(thisOne.none { it.numericKind == NumericKind.CARDINAL })
    }

    @Test
    fun `preserves original UTF-16 spans for FeedbackEngine and isolates identifiers from quantity extraction`() {
        val raw = "I need go to room 205 in twenty-five minutes for $15."
        val norm = TextNormalizer.normalizeAndValidate(raw) as NormalizationResult.Valid

        // Every canonical and raw token preserves exact UTF-16 slice in raw
        for (tok in norm.normalized.rawWordTokens) {
            assertEquals(tok.rawText, raw.substring(tok.span.start, tok.span.endExclusive))
        }
        for (ct in norm.normalized.canonicalWords) {
            assertTrue(ct.span.start >= 0 && ct.span.endExclusive <= raw.length)
            assertEquals(ct.rawText, raw.substring(ct.span.start, ct.span.endExclusive))
        }

        // FeedbackEngine receives exact intact evidence span on rawText
        val fb = FeedbackEngine.evaluate(
            rawText = raw,
            activeRuleIds = listOf("grammar.need_to_verb"),
            registry = loadRegistry(),
            turnRecognized = true,
            turnId = "span-check"
        )
        assertTrue(fb.allItems.any { it.ruleId == "grammar.need_to_verb" })
        val item = fb.allItems.first { it.ruleId == "grammar.need_to_verb" }
        assertNotNull(item.evidence)
        assertEquals(item.sourceText, raw.substring(item.evidence.start, item.evidence.endExclusive))

        // Engine quantity fact extraction accepts cardinal "2" / "two" but rejects identifiers / money / ordinals / negatives
        val coffee = loadScenario("daily_coffee_shop")
        val engine = RuleBasedDialogueEngine(loadRegistry())

        val s0 = engine.start(coffee, seed = 1L, sessionId = "qty-ok").state
        val digitTurn = engine.turn(coffee, s0, TurnInput("q1", "I'd like 2 lattes please.", InputSource.TRANSCRIBED))
        assertEquals(TurnOutcome.ACCEPTED, digitTurn.outcome)
        assertEquals(FactValue.IntVal(2), digitTurn.state.facts["quantity"])

        val sRoom = engine.start(coffee, seed = 1L, sessionId = "qty-id").state
        val roomTurn = engine.turn(coffee, sRoom, TurnInput("q2", "I'd like a coffee for room 2 please.", InputSource.TRANSCRIBED))
        assertNull("Room identifier 'room 2' must NOT extract coffee quantity", roomTurn.state.facts["quantity"])

        val sMoney = engine.start(coffee, seed = 1L, sessionId = "qty-money").state
        val moneyTurn = engine.turn(coffee, sMoney, TurnInput("q3", "I have $2 for a coffee please.", InputSource.TRANSCRIBED))
        assertNull("Money '$2' must NOT extract coffee quantity", moneyTurn.state.facts["quantity"])
    }

    @Test
    fun `generates readable English spelled-out display when transcript has digits or currency symbols`() {
        assertEquals(
            "I'd like two coffees",
            EnglishNumberNormalizer.spelledOutDisplay("I'd like 2 coffees")
        )
        assertEquals(
            "fifteen dollars",
            EnglishNumberNormalizer.spelledOutDisplay("$15")
        )
        assertEquals(
            "Room two zero five",
            EnglishNumberNormalizer.spelledOutDisplay("Room 205")
        )
        assertEquals(
            "eight o'clock",
            EnglishNumberNormalizer.spelledOutDisplay("8:00")
        )
        assertNull(EnglishNumberNormalizer.spelledOutDisplay("I'd like two coffees"))
    }
}
