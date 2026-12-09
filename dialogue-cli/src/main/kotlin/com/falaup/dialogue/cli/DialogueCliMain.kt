package com.falaup.dialogue.cli

import com.falaup.dialogue.content.FixtureRunner
import com.falaup.dialogue.content.JsonValue
import com.falaup.dialogue.content.ScenarioCompiler
import com.falaup.dialogue.content.SessionSnapshotCodec
import com.falaup.dialogue.content.StrictJson
import com.falaup.dialogue.contract.EngineConstants
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.TurnInput
import com.falaup.dialogue.feedback.FeedbackRuleRegistry
import com.falaup.dialogue.runtime.RuleBasedDialogueEngine
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    val exitCode = runCli(args)
    if (exitCode != 0) exitProcess(exitCode)
}

fun runCli(args: Array<String>): Int {
    if (args.isEmpty()) {
        printUsage()
        return 1
    }
    return when (args[0]) {
        "validate" -> cmdValidate(args.drop(1))
        "test" -> cmdTest(args.drop(1))
        "simulate" -> cmdSimulate(args.drop(1))
        "build-pack" -> cmdBuildPack(args.drop(1))
        "-h", "--help", "help" -> {
            printUsage()
            0
        }
        else -> {
            System.err.println("Unknown command: ${args[0]}")
            printUsage()
            1
        }
    }
}

private fun loadRegistry(args: List<String>): FeedbackRuleRegistry {
    val idx = args.indexOf("--rules")
    if (idx >= 0 && idx + 1 < args.size) {
        val file = File(args[idx + 1])
        return FeedbackRuleRegistry.fromJson(file.readText(Charsets.UTF_8))
    }
    val defaultShared = File("content/shared/feedback_rules.v1.json")
    return if (defaultShared.isFile) {
        FeedbackRuleRegistry.fromJson(defaultShared.readText(Charsets.UTF_8))
    } else {
        FeedbackRuleRegistry.defaultBuiltIn()
    }
}

private fun cmdValidate(args: List<String>): Int {
    val targetPath = args.firstOrNull { !it.startsWith("--") }
    if (targetPath == null) {
        System.err.println("Usage: validate <scenario.json|directory> [--rules <feedback_rules.json>]")
        return 1
    }
    val registry = loadRegistry(args)
    val compiler = ScenarioCompiler(feedbackRegistry = registry)
    val target = File(targetPath)
    val files = when {
        target.isFile -> listOf(target)
        target.isDirectory -> target.listFiles { f -> f.isFile && f.extension == "json" }?.sortedBy { it.name }.orEmpty()
        else -> {
            System.err.println("File not found: $targetPath")
            return 2
        }
    }
    if (files.isEmpty()) {
        System.err.println("No JSON files found at $targetPath")
        return 2
    }

    var allOk = true
    val resultsJson = ArrayList<JsonValue>()
    for (file in files) {
        val res = compiler.compile(file.readText(Charsets.UTF_8))
        if (!res.isValid) allOk = false
        for (d in res.diagnostics) {
            System.err.println("[${d.severity}] ${file.name} ${d.code} at ${d.jsonPath}: ${d.message}")
        }
        resultsJson.add(
            JsonValue.Obj(
                linkedMapOf(
                    "file" to JsonValue.Str(file.path),
                    "valid" to JsonValue.Bool(res.isValid),
                    "id" to (res.scenario?.id?.let(JsonValue::Str) ?: JsonValue.Null),
                    "version" to (res.scenario?.version?.let { JsonValue.Num(it.toString()) } ?: JsonValue.Null),
                    "sha256" to (res.scenario?.sha256?.let(JsonValue::Str) ?: JsonValue.Null),
                    "errors" to JsonValue.Num(res.errors.size.toString()),
                    "warnings" to JsonValue.Num(res.warnings.size.toString())
                )
            )
        )
    }
    println(StrictJson.stringify(JsonValue.Obj(linkedMapOf("ok" to JsonValue.Bool(allOk), "results" to JsonValue.Arr(resultsJson))), pretty = true))
    return if (allOk) 0 else 3
}

private fun cmdTest(args: List<String>): Int {
    val positional = args.filterIndexed { i, a -> !a.startsWith("--") && (i == 0 || args[i - 1] != "--rules") }
    if (positional.size < 2) {
        System.err.println("Usage: test <scenario.json> <fixture.json> [--rules <feedback_rules.json>]")
        return 1
    }
    val scenarioFile = File(positional[0])
    val fixtureFile = File(positional[1])
    if (!scenarioFile.isFile || !fixtureFile.isFile) {
        System.err.println("Missing scenario or fixture file.")
        return 2
    }
    val registry = loadRegistry(args)
    val compiled = ScenarioCompiler(feedbackRegistry = registry).compile(scenarioFile.readText(Charsets.UTF_8))
    if (!compiled.isValid || compiled.scenario == null) {
        compiled.diagnostics.forEach { System.err.println("[${it.severity}] ${it.code} at ${it.jsonPath}: ${it.message}") }
        return 3
    }
    val engine = RuleBasedDialogueEngine(registry)
    val suiteResults = FixtureRunner.runSuite(compiled.scenario!!, fixtureFile.readText(Charsets.UTF_8), engine)
    val allPassed = suiteResults.all { it.passed }
    for (r in suiteResults) {
        r.diagnostics.forEach { System.err.println("[${it.severity}] ${r.name} ${it.code} at ${it.jsonPath}: ${it.message}") }
    }
    val out = JsonValue.Obj(
        linkedMapOf(
            "ok" to JsonValue.Bool(allPassed),
            "scenarioId" to JsonValue.Str(compiled.scenario!!.id),
            "passed" to JsonValue.Num(suiteResults.count { it.passed }.toString()),
            "total" to JsonValue.Num(suiteResults.size.toString())
        )
    )
    println(StrictJson.stringify(out, pretty = true))
    return if (allPassed) 0 else 4
}

private fun cmdSimulate(args: List<String>): Int {
    val scenarioPath = args.firstOrNull { !it.startsWith("--") }
    if (scenarioPath == null) {
        System.err.println("Usage: simulate <scenario.json> [--seed <N>] [--jsonl] [--rules <feedback_rules.json>]")
        return 1
    }
    val seedIdx = args.indexOf("--seed")
    val seed = if (seedIdx >= 0 && seedIdx + 1 < args.size) args[seedIdx + 1].toLongOrNull() ?: 42L else 42L
    val jsonlMode = "--jsonl" in args

    val scenarioFile = File(scenarioPath)
    if (!scenarioFile.isFile) {
        System.err.println("Scenario file not found: $scenarioPath")
        return 2
    }
    val registry = loadRegistry(args)
    val compiled = ScenarioCompiler(feedbackRegistry = registry).compile(scenarioFile.readText(Charsets.UTF_8))
    if (!compiled.isValid || compiled.scenario == null) {
        compiled.diagnostics.forEach { System.err.println("[${it.severity}] ${it.code} at ${it.jsonPath}: ${it.message}") }
        return 3
    }
    val scenario = compiled.scenario!!
    val engine = RuleBasedDialogueEngine(registry)
    val startRes = engine.start(scenario, seed, sessionId = "cli-sim")
    var state = startRes.state

    if (jsonlMode) {
        println(
            StrictJson.stringify(
                JsonValue.Obj(
                    linkedMapOf(
                        "event" to JsonValue.Str("start"),
                        "scenarioId" to JsonValue.Str(scenario.id),
                        "node" to JsonValue.Str(state.nodeId),
                        "replyEn" to JsonValue.Str(startRes.replies.joinToString(" ") { it.textEn }),
                        "replyPt" to JsonValue.Str(startRes.replies.joinToString(" ") { it.textPt }),
                        "snapshot" to JsonValue.Str(SessionSnapshotCodec.encodeState(state))
                    )
                )
            )
        )
    } else {
        println("=== FalaUp Dialogue Simulator (${scenario.id} v${scenario.version}, seed=$seed) ===")
        startRes.replies.forEach { println("${scenario.persona.name}: ${it.textEn}  [${it.textPt}]") }
    }

    val reader = BufferedReader(InputStreamReader(System.`in`, Charsets.UTF_8))
    var turnSeq = 0
    while (true) {
        val line = reader.readLine() ?: break
        if (line.isBlank()) continue
        turnSeq++
        val (turnId, text, source) = if (jsonlMode && line.trimStart().startsWith("{")) {
            val req = StrictJson.parse(line) as JsonValue.Obj
            val snap = (req["snapshot"] as? JsonValue.Str)?.value
            if (!snap.isNullOrBlank()) state = SessionSnapshotCodec.decodeState(snap)
            Triple(
                (req["turnId"] as? JsonValue.Str)?.value ?: "turn_$turnSeq",
                (req["text"] as? JsonValue.Str)?.value.orEmpty(),
                runCatching { InputSource.valueOf((req["source"] as? JsonValue.Str)?.value ?: "TYPED") }.getOrDefault(InputSource.TYPED)
            )
        } else {
            Triple("turn_$turnSeq", line, InputSource.TYPED)
        }
        val res = engine.turn(scenario, state, TurnInput(turnId, text, source))
        state = res.state
        if (jsonlMode) {
            println(
                StrictJson.stringify(
                    JsonValue.Obj(
                        linkedMapOf(
                            "turnId" to JsonValue.Str(turnId),
                            "outcome" to JsonValue.Str(res.outcome.name),
                            "nodeBefore" to JsonValue.Str(res.debugTrace.nodeBefore),
                            "nodeAfter" to JsonValue.Str(res.debugTrace.nodeAfter),
                            "repliesEn" to JsonValue.Arr(res.replies.map { JsonValue.Str(it.textEn) }),
                            "repliesPt" to JsonValue.Arr(res.replies.map { JsonValue.Str(it.textPt) }),
                            "facts" to JsonValue.Obj(state.facts.mapValues { JsonValue.Str(it.value.displayRaw()) }),
                            "feedbackStatus" to JsonValue.Str(res.feedbackStatus.name),
                            "feedback" to JsonValue.Arr(res.feedback.map { JsonValue.Str("${it.ruleId}:${it.suggestionEn}") }),
                            "trace" to JsonValue.Str(res.debugTrace.formatHumanReadable()),
                            "snapshot" to JsonValue.Str(SessionSnapshotCodec.encodeState(state))
                        )
                    )
                )
            )
        } else {
            println(res.debugTrace.formatHumanReadable())
            res.replies.forEach { println("${scenario.persona.name}: ${it.textEn}") }
            println("---")
        }
    }
    return 0
}

private fun cmdBuildPack(args: List<String>): Int {
    val manifestPath = args.firstOrNull { !it.startsWith("--") }
    val outIdx = args.indexOf("--output")
    val outDirPath = if (outIdx >= 0 && outIdx + 1 < args.size) args[outIdx + 1] else "build/content"
    if (manifestPath == null) {
        System.err.println("Usage: build-pack <release_manifest.json> --output <dir>")
        return 1
    }
    val manifestFile = File(manifestPath)
    if (!manifestFile.isFile) {
        System.err.println("Release manifest not found: $manifestPath")
        return 2
    }
    val root = StrictJson.parse(manifestFile.readText(Charsets.UTF_8)) as JsonValue.Obj
    val packId = (root["packId"] as JsonValue.Str).value
    val contentVersion = (root["contentVersion"] as JsonValue.Str).value
    val rulesPath = (root["feedbackRulesPath"] as? JsonValue.Str)?.value
    val registry = if (rulesPath != null) {
        FeedbackRuleRegistry.fromJson(File(rulesPath).readText(Charsets.UTF_8))
    } else FeedbackRuleRegistry.defaultBuiltIn()

    val compiler = ScenarioCompiler(registry)
    val outDir = File(outDirPath).apply { mkdirs() }
    val scenariosOut = File(outDir, "scenarios").apply { mkdirs() }

    val entries = (root["scenarios"] as JsonValue.Arr).items
    val compiledEntries = ArrayList<JsonValue>()
    var failed = false
    for (item in entries) {
        val eObj = item as JsonValue.Obj
        val srcPath = (eObj["path"] as JsonValue.Str).value
        val srcFile = File(srcPath)
        if (!srcFile.isFile) {
            System.err.println("[ERROR] Missing scenario file: $srcPath")
            failed = true
            continue
        }
        val raw = srcFile.readText(Charsets.UTF_8)
        val res = compiler.compile(raw)
        if (!res.isValid || res.scenario == null) {
            failed = true
            res.diagnostics.forEach { System.err.println("[${it.severity}] ${srcFile.name} ${it.code} at ${it.jsonPath}: ${it.message}") }
            continue
        }
        val sc = res.scenario!!
        File(scenariosOut, "${sc.id}.json").writeText(raw, Charsets.UTF_8)
        compiledEntries.add(
            JsonValue.Obj(
                linkedMapOf(
                    "id" to JsonValue.Str(sc.id),
                    "version" to JsonValue.Num(sc.version.toString()),
                    "file" to JsonValue.Str("scenarios/${sc.id}.json"),
                    "sha256" to JsonValue.Str(sc.sha256)
                )
            )
        )
    }
    if (failed) {
        System.err.println("Pack build aborted due to validation errors.")
        return 3
    }
    if (rulesPath != null) {
        val rf = File(rulesPath)
        File(outDir, "feedback_rules.v1.json").writeText(rf.readText(Charsets.UTF_8), Charsets.UTF_8)
    }
    val builtManifest = JsonValue.Obj(
        linkedMapOf(
            "packId" to JsonValue.Str(packId),
            "schemaVersion" to JsonValue.Num(EngineConstants.SUPPORTED_SCHEMA_VERSION.toString()),
            "contentVersion" to JsonValue.Str(contentVersion),
            "minEngineVersion" to JsonValue.Str(EngineConstants.ENGINE_VERSION),
            "sharedRulesVersion" to JsonValue.Str(registry.libraryVersion),
            "changelog" to (root["changelog"] ?: JsonValue.Str("")),
            "scenarios" to JsonValue.Arr(compiledEntries)
        )
    )
    val manifestOut = File(outDir, "manifest.json")
    manifestOut.writeText(StrictJson.stringify(builtManifest, pretty = true), Charsets.UTF_8)
    println("Built content pack '$packId' (${compiledEntries.size} scenarios) -> ${manifestOut.path}")
    return 0
}

private fun printUsage() {
    println(
        """
        FalaUp Dialogue CLI (engine v${EngineConstants.ENGINE_VERSION}, zero-AI deterministic)
        Commands:
          validate   <scenario.json|dir> [--rules <feedback_rules.json>]
          test       <scenario.json> <fixture.json> [--rules <feedback_rules.json>]
          simulate   <scenario.json> [--seed <N>] [--jsonl] [--rules <feedback_rules.json>]
          build-pack <release_manifest.json> --output <dir>
        """.trimIndent()
    )
}
