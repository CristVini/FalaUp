package com.falaup.dialogue

import com.falaup.dialogue.content.CompiledScenario
import com.falaup.dialogue.content.ScenarioCompiler
import com.falaup.dialogue.contract.FactValue
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.MissionStatus
import com.falaup.dialogue.contract.TurnErrorCode
import com.falaup.dialogue.contract.TurnInput
import com.falaup.dialogue.contract.TurnOutcome
import com.falaup.dialogue.feedback.FeedbackRuleRegistry
import com.falaup.dialogue.language.GuidedPhraseMatcher
import com.falaup.dialogue.language.PhraseMatchClassification
import com.falaup.dialogue.runtime.RuleBasedDialogueEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GuidedPhraseMatcherTest {

    private fun loadRegistry(): FeedbackRuleRegistry =
        FeedbackRuleRegistry.fromJson(File(resolveContentDir(), "shared/feedback_rules.v1.json").readText())

    private fun loadScenario(id: String): CompiledScenario {
        val json = File(resolveContentDir(), "scenarios/$id.json").readText()
        val res = ScenarioCompiler(feedbackRegistry = loadRegistry()).compile(json)
        assertTrue("Scenario $id failed compilation: ${res.errors}", res.isValid && res.scenario != null)
        return res.scenario!!
    }

    @Test
    fun `equivalent phrasings with benign articles, contractions, and polite modals classify as EQUIVALENT`() {
        val coffee = loadScenario("daily_coffee_shop")

        val articleRes = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "I want coffee",
            transcript = "I want a coffee",
            currentNodeId = coffee.initialNode
        )
        assertEquals(PhraseMatchClassification.EQUIVALENT, articleRes.classification)

        val politeRes = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "I'd like a latte",
            transcript = "I would like a latte please",
            currentNodeId = coffee.initialNode
        )
        assertEquals(PhraseMatchClassification.EQUIVALENT, politeRes.classification)

        val modalRes = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "Can I have a coffee?",
            transcript = "Could I have a coffee?",
            currentNodeId = coffee.initialNode
        )
        assertEquals(PhraseMatchClassification.EQUIVALENT, modalRes.classification)
    }

    @Test
    fun `exact match classifies as EXACT_MATCH unless partial fallback is flagged`() {
        val coffee = loadScenario("daily_coffee_shop")
        val exact = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "I'd like a large latte with oat milk.",
            transcript = "I'd like a large latte with oat milk.",
            currentNodeId = coffee.initialNode,
            isPartialFallback = false
        )
        assertEquals(PhraseMatchClassification.EXACT_MATCH, exact.classification)

        val partialExact = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "I'd like a large latte with oat milk.",
            transcript = "I'd like a large latte with oat milk.",
            currentNodeId = coffee.initialNode,
            isPartialFallback = true
        )
        assertNotEquals(PhraseMatchClassification.EXACT_MATCH, partialExact.classification)
    }

    @Test
    fun `semantic entity substitution, polarity flip, and lookalike minimal pairs never pass as EQUIVALENT`() {
        val coffee = loadScenario("daily_coffee_shop")

        val swapDrink = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "I want coffee",
            transcript = "I want tea",
            currentNodeId = coffee.initialNode
        )
        assertEquals(PhraseMatchClassification.MEANING_MISMATCH, swapDrink.classification)

        val polarityFlip = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "I want coffee",
            transcript = "I don't want coffee",
            currentNodeId = coffee.initialNode
        )
        assertEquals(PhraseMatchClassification.MEANING_MISMATCH, polarityFlip.classification)

        val minimalPairSingle = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "coffee",
            transcript = "toffee",
            currentNodeId = coffee.initialNode
        )
        assertTrue(
            "Lookalike 'toffee' must never match 'coffee' as EXACT_MATCH or EQUIVALENT (got ${minimalPairSingle.classification})",
            minimalPairSingle.classification == PhraseMatchClassification.UNSUPPORTED ||
                minimalPairSingle.classification == PhraseMatchClassification.REVIEW_REQUIRED ||
                minimalPairSingle.classification == PhraseMatchClassification.MEANING_MISMATCH
        )

        val minimalPairSentence = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "I want coffee",
            transcript = "I want a toffee",
            currentNodeId = coffee.initialNode
        )
        assertNotEquals(PhraseMatchClassification.EQUIVALENT, minimalPairSentence.classification)
        assertNotEquals(PhraseMatchClassification.EXACT_MATCH, minimalPairSentence.classification)
    }

    @Test
    fun `grammar and style feedback remain independent from phrase matching`() {
        val registry = loadRegistry()
        val coffee = loadScenario("daily_coffee_shop")
        val engine = RuleBasedDialogueEngine(registry)
        val s0 = engine.start(coffee, seed = 42L, sessionId = "fb-1").state

        val styleRes = engine.turn(
            coffee,
            s0,
            TurnInput("g1", "I want a large latte with oat milk.", InputSource.TRANSCRIBED_EDITED)
        )
        assertEquals(TurnOutcome.ACCEPTED, styleRes.outcome)
        assertTrue(
            "Expected style tip 'style.polite_order', got ${styleRes.feedback}",
            styleRes.feedback.any { it.ruleId == "style.polite_order" }
        )

        // Semantically equivalent to polite reference, yet style feedback still surfaces independently
        val matchRes = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "I'd like a large latte with oat milk.",
            transcript = "I want a large latte with oat milk.",
            currentNodeId = coffee.initialNode
        )
        assertEquals(PhraseMatchClassification.EQUIVALENT, matchRes.classification)

        // Grammar error 'grammar.need_to_verb' is classified by FeedbackEngine independently of GuidedPhraseMatcher
        val grammarCheck = com.falaup.dialogue.feedback.FeedbackEngine.evaluate(
            rawText = "I need go now.",
            activeRuleIds = listOf("grammar.need_to_verb"),
            registry = registry,
            turnRecognized = true,
            turnId = "g2"
        )
        assertTrue(grammarCheck.allItems.any { it.ruleId == "grammar.need_to_verb" })
    }

    @Test
    fun `guided inputs exclude autonomy credit while autonomous inputs earn 100 percent and turnId stays idempotent`() {
        val coffee = loadScenario("daily_coffee_shop")
        val engine = RuleBasedDialogueEngine(loadRegistry())

        // 1. All turns guided (GUIDED_SPOKEN or usedGuidedReference = true) -> autonomyPercent == 0
        var guidedState = engine.start(coffee, seed = 10L, sessionId = "guided-auto").state
        val guidedInputs = listOf(
            TurnInput("gt1", "I'd like a large latte with oat milk.", InputSource.GUIDED_SPOKEN, "I'd like a large latte with oat milk.", true),
            TurnInput("gt2", "To go, please.", InputSource.SUGGESTED, "To go, please.", true),
            TurnInput("gt3", "By card.", InputSource.TRANSCRIBED_EDITED, "By card.", true),
            TurnInput("gt4", "Yes, that's right.", InputSource.GUIDED_SPOKEN, "Yes, that's right.", true)
        )
        guidedInputs.forEach { inp ->
            val r = engine.turn(coffee, guidedState, inp)
            assertEquals(TurnOutcome.ACCEPTED.takeIf { r.outcome != TurnOutcome.FINISHED } ?: TurnOutcome.FINISHED, r.outcome)
            guidedState = r.state
        }
        val guidedReport = engine.summarize(coffee, guidedState)
        assertEquals(guidedReport.requiredMissionsTotal, guidedReport.requiredMissionsAchieved)
        assertEquals(0, guidedReport.autonomyPercent)
        assertEquals(0, guidedReport.autonomousMissionsCount)

        // 2. All turns autonomous (TRANSCRIBED / TYPED without guided reference) -> autonomyPercent == 100
        var autoState = engine.start(coffee, seed = 10L, sessionId = "free-auto").state
        val freeInputs = listOf(
            TurnInput("ft1", "I'd like a large latte with oat milk.", InputSource.TRANSCRIBED, null, false),
            TurnInput("ft2", "For here.", InputSource.TRANSCRIBED_EDITED, null, false),
            TurnInput("ft3", "In cash.", InputSource.TYPED, null, false),
            TurnInput("ft4", "Yes, thanks.", InputSource.TRANSCRIBED, null, false)
        )
        freeInputs.forEach { inp ->
            autoState = engine.turn(coffee, autoState, inp).state
        }
        val freeReport = engine.summarize(coffee, autoState)
        assertEquals(100, freeReport.autonomyPercent)
        assertEquals(freeReport.achievedMissionsDenominator, freeReport.autonomousMissionsCount)

        // 3. Deterministic idempotency for TRANSCRIBED_EDITED turnId & conflict guard
        val replay = engine.turn(coffee, guidedState, guidedInputs.last())
        assertEquals(guidedState.turns.size, replay.state.turns.size)
        val conflictState = engine.start(coffee, seed = 10L, sessionId = "conf-auto").state
        val afterFirst = engine.turn(
            coffee,
            conflictState,
            TurnInput("c1", "A small tea.", InputSource.TRANSCRIBED_EDITED, "A small tea.", true)
        ).state
        val conflict = engine.turn(
            coffee,
            afterFirst,
            TurnInput("c1", "A large latte.", InputSource.TRANSCRIBED_EDITED, "A large latte.", true)
        )
        assertEquals(TurnOutcome.INVALID_INPUT, conflict.outcome)
        assertEquals(TurnErrorCode.DUPLICATE_TURN_ID_CONFLICT, conflict.errorCode)
        assertNotNull(afterFirst.facts["drink"])
        assertEquals(FactValue.EnumVal("tea"), afterFirst.facts["drink"])
        assertTrue(afterFirst.missionStates.any { it.status == MissionStatus.ACHIEVED })
    }

    @Test
    fun `numeric differences between digits and English words classify as EQUIVALENT and expose spelledOutDisplayEn without technical jargon`() {
        val coffee = loadScenario("daily_coffee_shop")

        val twoRes = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "I'd like two coffees, please.",
            transcript = "I'd like 2 coffees, please.",
            currentNodeId = coffee.initialNode
        )
        assertEquals(PhraseMatchClassification.EQUIVALENT, twoRes.classification)
        assertTrue(twoRes.isNumericOnlyDifference)
        assertEquals("I'd like two coffees, please.", twoRes.spelledOutDisplayEn)

        val moneyRes = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "fifteen dollars",
            transcript = "$15",
            currentNodeId = coffee.initialNode
        )
        assertEquals(PhraseMatchClassification.EQUIVALENT, moneyRes.classification)
        assertTrue(moneyRes.isNumericOnlyDifference)
        assertEquals("fifteen dollars", moneyRes.spelledOutDisplayEn)

        // Different currencies ($15 vs 15 euros) and different quantities (2 vs 3) remain MEANING_MISMATCH
        val currencyMismatch = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "$15",
            transcript = "15 euros",
            currentNodeId = coffee.initialNode
        )
        assertEquals(PhraseMatchClassification.MEANING_MISMATCH, currencyMismatch.classification)
        assertTrue(
            "Student-facing messages must never expose engine keys",
            !currencyMismatch.explanationPt.contains("intentId") &&
                !currencyMismatch.explanationPt.contains("entityKey")
        )

        val ordinalVsCardinal = GuidedPhraseMatcher.compare(
            scenario = coffee,
            expectedPhrase = "The 2nd floor",
            transcript = "The 2 floor",
            currentNodeId = coffee.initialNode
        )
        assertEquals(PhraseMatchClassification.MEANING_MISMATCH, ordinalVsCardinal.classification)
    }
}
