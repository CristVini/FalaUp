package com.falaup.dialogue.content

import com.falaup.dialogue.contract.DialogueEngine
import com.falaup.dialogue.contract.FactValue
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.MissionStatus
import com.falaup.dialogue.contract.SessionStatus
import com.falaup.dialogue.contract.TurnInput
import com.falaup.dialogue.contract.TurnOutcome

data class FixtureRunResult(
    val name: String,
    val passed: Boolean,
    val stepsExecuted: Int,
    val diagnostics: List<ValidationDiagnostic>
)

/**
 * Executes declarative JSON replay/negative/adversarial fixtures (including the exact Section 12.3 format)
 * against a real [DialogueEngine] instance. Supports single-fixture objects or `{ "fixtures": [...] }` suites.
 */
object FixtureRunner {

    fun runSuite(
        scenario: CompiledScenario,
        fixtureJson: String,
        engine: DialogueEngine
    ): List<FixtureRunResult> {
        val root = StrictJson.parse(fixtureJson) as? JsonValue.Obj
            ?: return listOf(
                FixtureRunResult(
                    name = "root",
                    passed = false,
                    stepsExecuted = 0,
                    diagnostics = listOf(
                        ValidationDiagnostic(DiagnosticCode.SCHEMA_INVALID, DiagnosticSeverity.ERROR, "$", "Fixture JSON root must be an object.")
                    )
                )
            )
        val suiteArr = root["fixtures"] as? JsonValue.Arr
        if (suiteArr != null) {
            return suiteArr.items.mapIndexed { idx, item ->
                val obj = item as? JsonValue.Obj
                if (obj == null) {
                    FixtureRunResult(
                        name = "fixture[$idx]",
                        passed = false,
                        stepsExecuted = 0,
                        diagnostics = listOf(
                            ValidationDiagnostic(DiagnosticCode.SCHEMA_INVALID, DiagnosticSeverity.ERROR, "$.fixtures[$idx]", "Fixture item must be an object.")
                        )
                    )
                } else {
                    runSingle(scenario, obj, "$.fixtures[$idx]", engine)
                }
            }
        }
        return listOf(runSingle(scenario, root, "$", engine))
    }

    private fun runSingle(
        scenario: CompiledScenario,
        obj: JsonValue.Obj,
        basePath: String,
        engine: DialogueEngine
    ): FixtureRunResult {
        val name = (obj["name"] as? JsonValue.Str)?.value ?: "${scenario.id}@fixture"
        val diags = ArrayList<ValidationDiagnostic>()
        val targetId = (obj["scenarioId"] as? JsonValue.Str)?.value
        if (targetId != null && targetId != scenario.id) {
            diags.add(fail("$basePath.scenarioId", "Fixture targets '$targetId' but compiled scenario is '${scenario.id}'."))
            return FixtureRunResult(name, false, 0, diags)
        }
        val targetVersion = (obj["scenarioVersion"] as? JsonValue.Num)?.asIntOrNull()
        if (targetVersion != null && targetVersion != scenario.version) {
            diags.add(fail("$basePath.scenarioVersion", "Fixture targets version $targetVersion but scenario is v${scenario.version}."))
            return FixtureRunResult(name, false, 0, diags)
        }
        val seed = (obj["seed"] as? JsonValue.Num)?.asLongOrNull() ?: 42L
        val stepsArr = obj["steps"] as? JsonValue.Arr
        if (stepsArr == null) {
            diags.add(fail("$basePath.steps", "Fixture missing 'steps' array."))
            return FixtureRunResult(name, false, 0, diags)
        }

        var state = engine.start(scenario, seed, sessionId = "fixture-$name").state
        var executed = 0

        stepsArr.items.forEachIndexed { idx, item ->
            val sPath = "$basePath.steps[$idx]"
            val sObj = item as? JsonValue.Obj ?: return@forEachIndexed
            val inputText = (sObj["input"] as? JsonValue.Str)?.value.orEmpty()
            val turnId = (sObj["turnId"] as? JsonValue.Str)?.value ?: "turn_${idx + 1}"
            val sourceStr = (sObj["source"] as? JsonValue.Str)?.value ?: "TYPED"
            val source = runCatching { InputSource.valueOf(sourceStr) }.getOrDefault(InputSource.TYPED)

            val res = engine.turn(scenario, state, TurnInput(turnId, inputText, source))
            state = res.state
            executed++

            (sObj["expectOutcome"] as? JsonValue.Str)?.value?.let { expOut ->
                if (res.outcome.name != expOut) {
                    diags.add(fail("$sPath.expectOutcome", "Step $idx ('$inputText'): expected outcome $expOut, got ${res.outcome.name}."))
                }
            }
            (sObj["expectNode"] as? JsonValue.Str)?.value?.let { expNode ->
                if (state.nodeId != expNode) {
                    diags.add(fail("$sPath.expectNode", "Step $idx ('$inputText'): expected node '$expNode', got '${state.nodeId}' (outcome=${res.outcome})."))
                }
            }
            (sObj["expectFacts"] as? JsonValue.Obj)?.entries?.forEach { (k, expVal) ->
                val actual = state.facts[k]
                if (!factMatchesJson(actual, expVal)) {
                    diags.add(fail("$sPath.expectFacts.$k", "Step $idx ('$inputText'): expected fact $k=$expVal, got ${actual?.displayRaw() ?: "null"}."))
                }
            }
            (sObj["expectAbsentFacts"] as? JsonValue.Arr)?.items?.forEach { aItem ->
                val k = (aItem as? JsonValue.Str)?.value ?: return@forEach
                if (k in state.facts) {
                    diags.add(fail("$sPath.expectAbsentFacts", "Step $idx ('$inputText'): expected fact '$k' to be absent, got ${state.facts[k]?.displayRaw()}."))
                }
            }
            (sObj["expectFeedbackRuleIds"] as? JsonValue.Arr)?.items?.forEach { rItem ->
                val rid = (rItem as? JsonValue.Str)?.value ?: return@forEach
                if (res.feedback.none { it.ruleId == rid }) {
                    diags.add(fail("$sPath.expectFeedbackRuleIds", "Step $idx ('$inputText'): expected feedback rule '$rid', got ${res.feedback.map { it.ruleId }}."))
                }
            }
            (sObj["expectNoFeedbackRuleIds"] as? JsonValue.Arr)?.items?.forEach { rItem ->
                val rid = (rItem as? JsonValue.Str)?.value ?: return@forEach
                if (res.feedback.any { it.ruleId == rid }) {
                    diags.add(fail("$sPath.expectNoFeedbackRuleIds", "Step $idx ('$inputText'): did NOT expect feedback rule '$rid'."))
                }
            }
            (sObj["expectMissionsRevoked"] as? JsonValue.Arr)?.items?.forEach { mItem ->
                val mid = (mItem as? JsonValue.Str)?.value ?: return@forEach
                val actualStatus = state.missionStates.firstOrNull { it.id == mid }?.status
                if (actualStatus != MissionStatus.REVOKED) {
                    diags.add(fail("$sPath.expectMissionsRevoked", "Step $idx ('$inputText'): expected mission '$mid' REVOKED, got $actualStatus."))
                }
            }
        }

        val report = engine.summarize(scenario, state)
        (obj["expectRequiredMissionsAchieved"] as? JsonValue.Num)?.asIntOrNull()?.let { expReq ->
            if (report.requiredMissionsAchieved != expReq) {
                diags.add(
                    fail(
                        "$basePath.expectRequiredMissionsAchieved",
                        "Expected $expReq required missions achieved, got ${report.requiredMissionsAchieved}/${report.requiredMissionsTotal}."
                    )
                )
            }
        }
        (obj["expectStatus"] as? JsonValue.Str)?.value?.let { expStatus ->
            if (state.status.name != expStatus) {
                diags.add(fail("$basePath.expectStatus", "Expected session status $expStatus, got ${state.status.name}."))
            }
        }
        (obj["expectAutonomyPercent"] as? JsonValue.Num)?.asIntOrNull()?.let { expAuto ->
            if (report.autonomyPercent != expAuto) {
                diags.add(fail("$basePath.expectAutonomyPercent", "Expected autonomy $expAuto%, got ${report.autonomyPercent}%."))
            }
        }

        return FixtureRunResult(name, diags.isEmpty(), executed, diags)
    }

    private fun factMatchesJson(actual: FactValue?, expected: JsonValue): Boolean = when (expected) {
        is JsonValue.Null -> actual == null
        is JsonValue.Str -> (actual is FactValue.EnumVal && actual.value == expected.value) ||
            (actual is FactValue.ShortTextVal && actual.value == expected.value)
        is JsonValue.Bool -> actual is FactValue.BoolVal && actual.value == expected.value
        is JsonValue.Num -> actual is FactValue.IntVal && actual.value == expected.asLongOrNull()
        else -> false
    }

    private fun fail(path: String, message: String) =
        ValidationDiagnostic(DiagnosticCode.FIXTURE_FAILED, DiagnosticSeverity.ERROR, path, message)
}
