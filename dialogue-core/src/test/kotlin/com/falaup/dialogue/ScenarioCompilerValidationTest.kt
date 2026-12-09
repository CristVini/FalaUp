package com.falaup.dialogue

import com.falaup.dialogue.content.DiagnosticCode
import com.falaup.dialogue.content.FixtureRunner
import com.falaup.dialogue.content.ResourceLimits
import com.falaup.dialogue.content.ScenarioCompiler
import com.falaup.dialogue.feedback.FeedbackRuleRegistry
import com.falaup.dialogue.runtime.RuleBasedDialogueEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

internal fun resolveContentDir(): File {
    val direct = File("content")
    if (direct.isDirectory) return direct
    val parent = File("../content")
    if (parent.isDirectory) return parent
    error("Could not locate content/ directory from ${File(".").absolutePath}")
}

class ScenarioCompilerValidationTest {

    private val minimalValidScenario: String = """
        {
          "schemaVersion": 1,
          "id": "mini_test",
          "version": 1,
          "titlePt": "Mini",
          "category": "daily",
          "level": "A1_A2",
          "persona": {"id": "p", "name": "Pat", "rolePt": "Atendente"},
          "initialNode": "ask",
          "openingReply": "open",
          "fallbackReply": "fallback",
          "facts": {
            "item": {"type": "enum", "values": ["tea", "coffee"]}
          },
          "entities": {
            "item": {
              "tea": ["tea"],
              "coffee": ["coffee"]
            }
          },
          "intents": [
            {"id": "pick", "category": "normal", "patterns": ["{item}", "i want {item}"], "requires": ["item"]},
            {"id": "done", "category": "normal", "patterns": ["yes"], "requires": []}
          ],
          "nodes": [
            {
              "id": "ask",
              "prompt": "ask_prompt",
              "clarifyPrompt": "fallback",
              "suggestions": [{"en": "Tea", "pt": "Chá"}]
            },
            {
              "id": "confirm",
              "prompt": "confirm_reply",
              "clarifyPrompt": "fallback",
              "suggestions": [{"en": "Yes", "pt": "Sim"}]
            },
            {
              "id": "end",
              "terminal": true,
              "prompt": "done_reply"
            }
          ],
          "transitions": [
            {
              "id": "t_pick",
              "from": ["ask"],
              "intent": "pick",
              "priority": 100,
              "actions": [{"op": "set_fact", "key": "item", "entity": "item"}],
              "reply": "confirm_reply",
              "next": "confirm"
            },
            {
              "id": "t_done",
              "from": ["confirm"],
              "intent": "done",
              "priority": 100,
              "when": {"has_fact": "item"},
              "actions": [],
              "reply": "done_reply",
              "next": "end"
            }
          ],
          "responses": {
            "open": [{"id": "o1", "en": "Hi!", "pt": "Oi!"}],
            "ask_prompt": [{"id": "a1", "en": "What drink?", "pt": "Qual bebida?"}],
            "fallback": [{"id": "f1", "en": "Please repeat.", "pt": "Repita, por favor."}],
            "confirm_reply": [{"id": "c1", "en": "One {item}. Ok?", "pt": "Um {item}. Ok?"}],
            "done_reply": [{"id": "d1", "en": "Thanks!", "pt": "Obrigado!"}]
          },
          "labels": {
            "item": {
              "tea": {"en": "tea", "pt": "chá"},
              "coffee": {"en": "coffee", "pt": "café"}
            }
          },
          "missions": [
            {"id": "m_item", "titlePt": "Escolher bebida", "required": true, "when": {"has_fact": "item"}}
          ],
          "feedbackRuleIds": ["style.polite_order"]
        }
    """.trimIndent()

    @Test
    fun `minimal scenario baseline compiles cleanly`() {
        val res = ScenarioCompiler().compile(minimalValidScenario)
        assertTrue("Baseline invalid: ${res.errors}", res.isValid)
    }

    @Test
    fun `validates all 16 declarative scenarios in content_scenarios with shared feedback registry`() {
        val contentDir = resolveContentDir()
        val rulesJson = File(contentDir, "shared/feedback_rules.v1.json").readText()
        val registry = FeedbackRuleRegistry.fromJson(rulesJson)
        assertEquals(12, registry.allRules().size)

        val scenarioFiles = File(contentDir, "scenarios")
            .listFiles { f -> f.isFile && f.extension == "json" }
            ?.sortedBy { it.name }
            .orEmpty()
        assertEquals("Expected 16 scenario JSON files", 16, scenarioFiles.size)

        val compiler = ScenarioCompiler(feedbackRegistry = registry)
        val failures = ArrayList<String>()
        for (file in scenarioFiles) {
            val res = compiler.compile(file.readText())
            if (!res.isValid) {
                failures.add("${file.name}: " + res.errors.joinToString("; ") { "${it.code}@${it.jsonPath}: ${it.message}" })
            }
        }
        assertTrue("Scenario validation failures:\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    @Test
    fun `emits SCHEMA_INVALID on bad schemaVersion and arbitrary regex key`() {
        val compiler = ScenarioCompiler()
        val badVer = compiler.compile(minimalValidScenario.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99"))
        assertTrue(badVer.errors.any { it.code == DiagnosticCode.SCHEMA_INVALID })

        val withRegex = compiler.compile(
            minimalValidScenario.replace("\"patterns\": [\"yes\"]", "\"patterns\": [\"yes\"], \"regex\": \"^yes$\"")
        )
        assertTrue(
            "Expected SCHEMA_INVALID for regex key, got ${withRegex.diagnostics}",
            withRegex.errors.any { it.code == DiagnosticCode.SCHEMA_INVALID }
        )
    }

    @Test
    fun `emits DUPLICATE_ID on duplicate node ids`() {
        val dup = minimalValidScenario.replace("\"id\": \"confirm\",", "\"id\": \"ask\",")
        val res = ScenarioCompiler().compile(dup)
        assertTrue("Expected DUPLICATE_ID, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.DUPLICATE_ID })
    }

    @Test
    fun `emits UNKNOWN_REFERENCE on unknown feedback rule`() {
        val badRule = minimalValidScenario.replace("style.polite_order", "grammar.nonexistent")
        val res = ScenarioCompiler().compile(badRule)
        assertTrue("Expected UNKNOWN_REFERENCE, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.UNKNOWN_REFERENCE })
    }

    @Test
    fun `emits UNREACHABLE_NODE for orphan node`() {
        val withOrphan = minimalValidScenario.replace(
            "\"terminal\": true,\n      \"prompt\": \"done_reply\"",
            "\"terminal\": true,\n      \"prompt\": \"done_reply\"\n    },\n    {\n      \"id\": \"orphan\",\n      \"prompt\": \"ask_prompt\",\n      \"clarifyPrompt\": \"fallback\""
        )
        val res = ScenarioCompiler().compile(withOrphan)
        assertTrue("Expected UNREACHABLE_NODE, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.UNREACHABLE_NODE })
    }

    @Test
    fun `emits NO_TERMINAL_PATH when node is dead-end`() {
        val deadEnd = minimalValidScenario.replace("\"next\": \"end\"", "\"next\": \"confirm\"")
        val res = ScenarioCompiler().compile(deadEnd)
        assertTrue("Expected NO_TERMINAL_PATH, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.NO_TERMINAL_PATH })
    }

    @Test
    fun `emits UNBOUNDED_AUTO_LOOP on auto cycle`() {
        val autoLoop = minimalValidScenario.replace(
            "\"intent\": \"pick\",",
            "\"auto\": true,"
        ).replace(
            "\"actions\": [{\"op\": \"set_fact\", \"key\": \"item\", \"entity\": \"item\"}],",
            "\"actions\": [],"
        ).replace(
            "\"next\": \"confirm\"",
            "\"next\": \"ask\""
        )
        val res = ScenarioCompiler().compile(autoLoop)
        assertTrue("Expected UNBOUNDED_AUTO_LOOP, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.UNBOUNDED_AUTO_LOOP })
    }

    @Test
    fun `emits CONFLICTING_TRANSITION for duplicate priority and intent from same node`() {
        val conflict = minimalValidScenario.replace(
            "\"id\": \"t_done\",",
            "\"id\": \"t_pick_dup\", \"from\": [\"ask\"], \"intent\": \"pick\", \"priority\": 100, \"actions\": [], \"reply\": \"confirm_reply\", \"next\": \"confirm\"}, {\"id\": \"t_done\","
        )
        val res = ScenarioCompiler().compile(conflict)
        assertTrue("Expected CONFLICTING_TRANSITION, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.CONFLICTING_TRANSITION })
    }

    @Test
    fun `emits ALIAS_COLLISION when two canonical values share an alias`() {
        val collision = minimalValidScenario.replace("\"coffee\": [\"coffee\"]", "\"coffee\": [\"tea\"]")
        val res = ScenarioCompiler().compile(collision)
        assertTrue("Expected ALIAS_COLLISION, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.ALIAS_COLLISION })
    }

    @Test
    fun `emits INVALID_FACT_OPERATION when setting invalid enum literal`() {
        val badOp = minimalValidScenario.replace(
            "{\"op\": \"set_fact\", \"key\": \"item\", \"entity\": \"item\"}",
            "{\"op\": \"set_fact\", \"key\": \"item\", \"value\": \"juice\"}"
        )
        val res = ScenarioCompiler().compile(badOp)
        assertTrue("Expected INVALID_FACT_OPERATION, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.INVALID_FACT_OPERATION })
    }

    @Test
    fun `emits MISSING_TRANSLATION when pt translation is empty`() {
        val noPt = minimalValidScenario.replace("\"pt\": \"Oi!\"", "\"pt\": \"\"")
        val res = ScenarioCompiler().compile(noPt)
        assertTrue("Expected MISSING_TRANSLATION, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.MISSING_TRANSLATION })
    }

    @Test
    fun `emits UNBOUND_SLOT when response references unknown slot`() {
        val badSlot = minimalValidScenario.replace("One {item}. Ok?", "One {ghost}. Ok?")
        val res = ScenarioCompiler().compile(badSlot)
        assertTrue("Expected UNBOUND_SLOT, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.UNBOUND_SLOT })
    }

    @Test
    fun `emits MISSING_FALLBACK when fallbackReply is empty or contains slot`() {
        val noFb = minimalValidScenario.replace("\"fallbackReply\": \"fallback\",", "\"fallbackReply\": \"\",")
        val res = ScenarioCompiler().compile(noFb)
        assertTrue("Expected MISSING_FALLBACK, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.MISSING_FALLBACK })

        val slotFb = minimalValidScenario.replace("Please repeat.", "Repeat {item}.")
        val res2 = ScenarioCompiler().compile(slotFb)
        assertTrue(
            "Expected MISSING_FALLBACK or UNBOUND_SLOT on slotted fallback, got ${res2.diagnostics}",
            res2.errors.any { it.code == DiagnosticCode.MISSING_FALLBACK || it.code == DiagnosticCode.UNBOUND_SLOT }
        )
    }

    @Test
    fun `emits MISSION_UNREACHABLE when required mission cannot be satisfied`() {
        val unreachableMission = minimalValidScenario.replace(
            "\"item\": {\"type\": \"enum\", \"values\": [\"tea\", \"coffee\"]}",
            "\"item\": {\"type\": \"enum\", \"values\": [\"tea\", \"coffee\"]},\n    \"ghost\": {\"type\": \"boolean\"}"
        ).replace(
            "{\"id\": \"m_item\", \"titlePt\": \"Escolher bebida\", \"required\": true, \"when\": {\"has_fact\": \"item\"}}",
            "{\"id\": \"m_item\", \"titlePt\": \"Escolher bebida\", \"required\": true, \"when\": {\"has_fact\": \"ghost\"}}"
        )
        val res = ScenarioCompiler().compile(unreachableMission)
        assertTrue("Expected MISSION_UNREACHABLE, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.MISSION_UNREACHABLE })
    }

    @Test
    fun `emits INVALID_TERMINATION when terminal transition lacks required mission guard`() {
        val badTerm = minimalValidScenario.replace(
            "\"when\": {\"has_fact\": \"item\"},",
            ""
        ).replace(
            "\"from\": [\"confirm\"],",
            "\"from\": [\"ask\", \"confirm\"],"
        )
        val res = ScenarioCompiler().compile(badTerm)
        assertTrue("Expected INVALID_TERMINATION, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.INVALID_TERMINATION })
    }

    @Test
    fun `emits RESOURCE_LIMIT when byte budget exceeded`() {
        val tightCompiler = ScenarioCompiler(limits = ResourceLimits(maxBytes = 200))
        val res = tightCompiler.compile(minimalValidScenario)
        assertTrue("Expected RESOURCE_LIMIT, got ${res.diagnostics}", res.errors.any { it.code == DiagnosticCode.RESOURCE_LIMIT })
    }

    @Test
    fun `emits FIXTURE_FAILED when fixture assertion fails`() {
        val compiled = ScenarioCompiler().compile(minimalValidScenario).scenario!!
        val failingFixture = """
            {
              "name": "expected_to_fail",
              "scenarioId": "mini_test",
              "seed": 1,
              "steps": [
                {"input": "tea", "expectNode": "end"}
              ]
            }
        """.trimIndent()
        val results = FixtureRunner.runSuite(compiled, failingFixture, RuleBasedDialogueEngine())
        assertFalse(results.first().passed)
        assertTrue(results.first().diagnostics.any { it.code == DiagnosticCode.FIXTURE_FAILED })
    }
}
