package com.falaup.dialogue

import com.falaup.dialogue.content.ScenarioCompiler
import com.falaup.dialogue.contract.FeedbackAssessmentStatus
import com.falaup.dialogue.contract.FeedbackKind
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.TurnInput
import com.falaup.dialogue.feedback.FeedbackEngine
import com.falaup.dialogue.feedback.FeedbackRuleRegistry
import com.falaup.dialogue.learning.ScenarioCandidateMeta
import com.falaup.dialogue.learning.SpacedRepetition
import com.falaup.dialogue.runtime.RuleBasedDialogueEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FeedbackAndLearningTest {

    @Test
    fun `every rule in feedback_rules_v1 passes its own positive and negative examples with valid UTF-16 spans`() {
        val raw = File(resolveContentDir(), "shared/feedback_rules.v1.json").readText()
        val registry = FeedbackRuleRegistry.fromJson(raw)
        assertEquals(12, registry.allRules().size)

        for (rule in registry.allRules()) {
            assertTrue("${rule.id} must have positiveExamples", rule.positiveExamples.isNotEmpty())
            assertTrue("${rule.id} must have negativeExamples", rule.negativeExamples.isNotEmpty())

            for (pos in rule.positiveExamples) {
                val ev = FeedbackEngine.evaluate(
                    rawText = pos,
                    activeRuleIds = listOf(rule.id),
                    registry = registry,
                    turnRecognized = true,
                    turnId = "pos"
                )
                assertEquals(
                    "Rule ${rule.id} should fire on '$pos'",
                    FeedbackAssessmentStatus.ISSUES_FOUND,
                    ev.status
                )
                val item = ev.allItems.first { it.ruleId == rule.id }
                assertEquals(
                    "UTF-16 slice mismatch for ${rule.id} on '$pos'",
                    item.sourceText,
                    pos.substring(item.evidence.start, item.evidence.endExclusive)
                )
            }

            for (neg in rule.negativeExamples) {
                val ev = FeedbackEngine.evaluate(
                    rawText = neg,
                    activeRuleIds = listOf(rule.id),
                    registry = registry,
                    turnRecognized = true,
                    turnId = "neg"
                )
                assertTrue(
                    "Rule ${rule.id} must NOT fire on '$neg', got ${ev.allItems}",
                    ev.allItems.none { it.ruleId == rule.id }
                )
            }
        }
    }

    @Test
    fun `unrecognized turns without matched issues return NOT_ASSESSED rather than NO_ISSUE_DETECTED`() {
        val registry = FeedbackRuleRegistry.defaultBuiltIn()
        val rec = FeedbackEngine.evaluate("A tea please.", listOf("grammar.agree_be"), registry, turnRecognized = true, turnId = "t1")
        assertEquals(FeedbackAssessmentStatus.NO_ISSUE_DETECTED, rec.status)

        val unrec = FeedbackEngine.evaluate("Quantum bananas.", listOf("grammar.agree_be"), registry, turnRecognized = false, turnId = "t2")
        assertEquals(FeedbackAssessmentStatus.NOT_ASSESSED, unrec.status)
    }

    @Test
    fun `style tips do not lower missionPerformanceScore or count as grammar issues`() {
        val registry = FeedbackRuleRegistry.fromJson(File(resolveContentDir(), "shared/feedback_rules.v1.json").readText())
        val coffee = ScenarioCompiler(feedbackRegistry = registry)
            .compile(File(resolveContentDir(), "scenarios/daily_coffee_shop.json").readText())
            .scenario!!
        val engine = RuleBasedDialogueEngine(registry)

        var state = engine.start(coffee, seed = 42L, sessionId = "style-1").state
        val t1 = engine.turn(coffee, state, TurnInput("t1", "I want a large latte with oat milk.", InputSource.TYPED))
        assertTrue(t1.feedback.any { it.ruleId == "style.polite_order" && it.kind == FeedbackKind.STYLE })
        state = t1.state
        state = engine.turn(coffee, state, TurnInput("t2", "For here.", InputSource.TYPED)).state
        state = engine.turn(coffee, state, TurnInput("t3", "By card.", InputSource.TYPED)).state
        state = engine.turn(coffee, state, TurnInput("t4", "Yes.", InputSource.TYPED)).state

        val report = engine.summarize(coffee, state)
        assertEquals(100, report.missionPerformanceScore)
        assertEquals(0, report.grammarIssueCount)
        assertTrue(report.styleTipCount >= 1)
    }

    @Test
    fun `spaced repetition follows 1 3 7 14 30 intervals deterministically and resets on incorrect`() {
        val baseDay = 20_000L
        var item = SpacedRepetition.scheduleNext(null, "rule:grammar.agree_be", "rule", correct = true, todayEpochDay = baseDay)
        assertEquals(0, item.stage)
        assertEquals(baseDay + 1, item.nextReviewEpochDay)

        val expectedDays = listOf(3, 7, 14, 30, 30)
        var currentDay = item.nextReviewEpochDay
        for ((idx, delta) in expectedDays.withIndex()) {
            item = SpacedRepetition.scheduleNext(item, item.itemKey, "rule", correct = true, todayEpochDay = currentDay)
            assertEquals(minOf(idx + 1, 4), item.stage)
            assertEquals(currentDay + delta, item.nextReviewEpochDay)
            currentDay = item.nextReviewEpochDay
        }

        // Incorrect resets to stage 0 (+1 day)
        val reset = SpacedRepetition.scheduleNext(item, item.itemKey, "rule", correct = false, todayEpochDay = currentDay)
        assertEquals(0, reset.stage)
        assertEquals(currentDay + 1, reset.nextReviewEpochDay)
        assertEquals("incorrect", reset.lastOutcome)
        assertFalse(SpacedRepetition.isDue(reset, currentDay))
        assertTrue(SpacedRepetition.isDue(reset, currentDay + 1))
    }

    @Test
    fun `recommendScenarios prioritizes due reviews over uncompleted novelty and level match`() {
        val today = 20_100L
        val dueItem = SpacedRepetition.scheduleNext(null, "rule:grammar.depend_on", "rule", false, today - 2)
        val candidates = listOf(
            ScenarioCandidateMeta("s_novel_match", "A1_A2", setOf("m1"), emptySet(), emptySet()),
            ScenarioCandidateMeta("s_due_review", "B1_B2", setOf("m2"), setOf("rule:grammar.depend_on"), emptySet()),
            ScenarioCandidateMeta("s_completed_other", "B1_B2", setOf("m3"), emptySet(), emptySet())
        )
        val ranked = SpacedRepetition.recommendScenarios(
            candidates = candidates,
            schedule = listOf(dueItem),
            completedCounts = mapOf("s_due_review" to 1, "s_completed_other" to 3),
            preferredLevel = "A1_A2",
            todayEpochDay = today
        )
        // s_due_review: 30 (due) + 10 (completed once) = 40; s_novel_match: 25 + 15 = 40 -> tie broken by timesCompleted (0 < 1)
        assertEquals(listOf("s_novel_match", "s_due_review", "s_completed_other"), ranked.map { it.scenarioId })
        assertEquals(1, ranked.first { it.scenarioId == "s_due_review" }.dueReviewsMatched)
    }
}
