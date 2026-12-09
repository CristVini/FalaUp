package com.falaup.dialogue

import com.falaup.dialogue.content.ScenarioCompiler
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.SessionState
import com.falaup.dialogue.contract.SessionStatus
import com.falaup.dialogue.contract.TurnInput
import com.falaup.dialogue.contract.TurnOutcome
import com.falaup.dialogue.feedback.FeedbackRuleRegistry
import com.falaup.dialogue.language.GuidedPhraseMatcher
import com.falaup.dialogue.language.PhraseMatchClassification
import com.falaup.dialogue.runtime.RuleBasedDialogueEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ScenarioSuggestionsAuditTest {

    private fun contentDir(): File {
        val candidates = listOf(File("../content"), File("content"))
        return candidates.first { it.exists() && it.isDirectory }
    }

    private fun loadRegistry(): FeedbackRuleRegistry {
        val rulesJson = File(contentDir(), "shared/feedback_rules.v1.json").readText()
        return FeedbackRuleRegistry.fromJson(rulesJson)
    }

    @Test
    fun `every reachable non-terminal node across all 16 scenarios has bilingual suggestions accepted by the engine`() {
        val dir = File(contentDir(), "scenarios")
        val files = dir.listFiles { f -> f.extension == "json" }?.sortedBy { it.name }.orEmpty()
        assertEquals(16, files.size)

        val registry = loadRegistry()
        val compiler = ScenarioCompiler(feedbackRegistry = registry)
        val engine = RuleBasedDialogueEngine(registry)
        val errors = ArrayList<String>()

        for (file in files) {
            val res = compiler.compile(file.readText())
            assertTrue("Compile failed for ${file.name}: ${res.errors}", res.isValid && res.scenario != null)
            val scenario = res.scenario!!
            val startState = engine.start(scenario, seed = 42L, sessionId = "bfs_${scenario.id}").state

            val visitedNodes = HashSet<String>()
            val queue = ArrayDeque<SessionState>()
            queue.add(startState)
            val stateVisitedKeys = HashSet<String>()
            stateVisitedKeys.add("${startState.nodeId}:${startState.facts.keys.sorted()}")

            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                val node = scenario.nodes[cur.nodeId] ?: continue
                if (node.terminal || cur.status == SessionStatus.COMPLETED) continue
                visitedNodes.add(cur.nodeId)

                if (node.suggestions.isEmpty()) {
                    errors.add("${scenario.id} [${cur.nodeId}]: terminal=false but suggestions list is empty")
                    continue
                }

                for ((idx, sug) in node.suggestions.withIndex()) {
                    if (sug.textEn.isBlank() || sug.textPt.isBlank()) {
                        errors.add("${scenario.id} [${cur.nodeId}]#$idx: blank textEn or textPt")
                        continue
                    }

                    val turnRes = engine.turn(
                        scenario = scenario,
                        state = cur,
                        input = TurnInput(
                            turnId = "bfs_${cur.nodeId}_${idx}_${stateVisitedKeys.size}",
                            text = sug.textEn,
                            source = InputSource.GUIDED_SPOKEN,
                            expectedPhrase = sug.textEn,
                            usedGuidedReference = true
                        )
                    )
                    if (turnRes.outcome != TurnOutcome.ACCEPTED && turnRes.outcome != TurnOutcome.FINISHED) {
                        errors.add(
                            "${scenario.id} [${cur.nodeId}]#$idx '${sug.textEn}' failed with outcome=${turnRes.outcome} " +
                                "(reason=${turnRes.state.pendingClarification?.reason}, facts=${cur.facts.keys})"
                        )
                    } else {
                        val nextKey = "${turnRes.state.nodeId}:${turnRes.state.facts.keys.sorted()}"
                        if (stateVisitedKeys.add(nextKey) && stateVisitedKeys.size < 40) {
                            queue.add(turnRes.state)
                        }
                    }

                    val match = GuidedPhraseMatcher.compare(
                        scenario = scenario,
                        expectedPhrase = sug.textEn,
                        transcript = sug.textEn,
                        currentNodeId = cur.nodeId,
                        facts = cur.facts
                    )
                    if (match.classification != PhraseMatchClassification.EXACT_MATCH) {
                        errors.add("${scenario.id} [${cur.nodeId}]#$idx self-match returned ${match.classification}")
                    }
                }
            }

            // Ensure every non-terminal node in the scenario was covered!
            val nonTerminalIds = scenario.nodes.filterValues { !it.terminal }.keys
            val uncovered = nonTerminalIds - visitedNodes
            if (uncovered.isNotEmpty()) {
                errors.add("${scenario.id}: unreachable via suggestions: $uncovered")
            }
        }

        assertTrue(
            "Found ${errors.size} suggestion audit errors:\n${errors.joinToString("\n")}",
            errors.isEmpty()
        )
    }

    @Test
    fun `every scenario can advance cleanly end-to-end when following guided suggestions`() {
        val dir = File(contentDir(), "scenarios")
        val files = dir.listFiles { f -> f.extension == "json" }?.sortedBy { it.name }.orEmpty()
        assertEquals(16, files.size)

        val registry = loadRegistry()
        val compiler = ScenarioCompiler(feedbackRegistry = registry)
        val engine = RuleBasedDialogueEngine(registry)
        val errors = ArrayList<String>()

        for (file in files) {
            val scenario = compiler.compile(file.readText()).scenario!!
            var state = engine.start(scenario, seed = 99L, sessionId = "walk_${scenario.id}").state
            var step = 0
            while (state.status == SessionStatus.ACTIVE && step < 12) {
                step++
                val node = scenario.nodes[state.nodeId]
                val firstSug = node?.suggestions?.firstOrNull()
                if (firstSug == null) {
                    errors.add("${scenario.id}: stuck at '${state.nodeId}' with no suggestion at step $step")
                    break
                }
                val res = engine.turn(
                    scenario = scenario,
                    state = state,
                    input = TurnInput(
                        turnId = "walk_$step",
                        text = firstSug.textEn,
                        source = InputSource.GUIDED_SPOKEN,
                        expectedPhrase = firstSug.textEn,
                        usedGuidedReference = true
                    )
                )
                if (res.outcome != TurnOutcome.ACCEPTED && res.outcome != TurnOutcome.FINISHED) {
                    errors.add("${scenario.id}: step $step at '${state.nodeId}' failed with '${firstSug.textEn}' -> ${res.outcome}")
                    break
                }
                state = res.state
            }
            if (state.status != SessionStatus.COMPLETED) {
                errors.add("${scenario.id}: did not reach COMPLETED using guided suggestions (ended at node '${state.nodeId}', facts=${state.facts.keys})")
            }
        }

        assertTrue(
            "Guided end-to-end walkthrough errors:\n${errors.joinToString("\n")}",
            errors.isEmpty()
        )
    }
}
