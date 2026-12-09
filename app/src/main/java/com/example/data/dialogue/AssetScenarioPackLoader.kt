package com.example.data.dialogue

import android.content.res.AssetManager
import com.falaup.dialogue.content.CompiledScenario
import com.falaup.dialogue.content.JsonValue
import com.falaup.dialogue.content.ScenarioCompiler
import com.falaup.dialogue.content.StrictJson
import com.falaup.dialogue.feedback.FeedbackRuleRegistry
import java.util.concurrent.ConcurrentHashMap

data class ScenarioPackEntry(
    val id: String,
    val version: Int,
    val file: String,
    val sha256: String
)

data class LoadedPackManifest(
    val packId: String,
    val contentVersion: String,
    val minEngineVersion: String,
    val sharedRulesVersion: String,
    val scenarios: Map<String, ScenarioPackEntry>
)

/**
 * Loads validated declarative JSON scenario packages bundled inside APK `assets/dialogue/`.
 * Verifies SHA-256 integrity against `manifest.json` before compiling with [ScenarioCompiler].
 * Never falls back to any simulated/placeholder AI repository.
 */
class AssetScenarioPackLoader(
    private val assets: AssetManager,
    private val baseDir: String = "dialogue"
) {
    private val cache = ConcurrentHashMap<String, CompiledScenario>()
    @Volatile
    private var cachedManifest: LoadedPackManifest? = null
    @Volatile
    private var cachedRegistry: FeedbackRuleRegistry? = null

    fun loadFeedbackRegistry(): FeedbackRuleRegistry {
        cachedRegistry?.let { return it }
        synchronized(this) {
            cachedRegistry?.let { return it }
            val raw = readAssetText("$baseDir/feedback_rules.v1.json")
            val reg = FeedbackRuleRegistry.fromJson(raw)
            cachedRegistry = reg
            return reg
        }
    }

    fun loadManifest(): LoadedPackManifest {
        cachedManifest?.let { return it }
        synchronized(this) {
            cachedManifest?.let { return it }
            val raw = readAssetText("$baseDir/manifest.json")
            val root = StrictJson.parse(raw) as? JsonValue.Obj
                ?: error("Manifesto dialogue/manifest.json inválido.")
            val packId = (root["packId"] as? JsonValue.Str)?.value.orEmpty()
            val contentVersion = (root["contentVersion"] as? JsonValue.Str)?.value.orEmpty()
            val minEngine = (root["minEngineVersion"] as? JsonValue.Str)?.value.orEmpty()
            val sharedRules = (root["sharedRulesVersion"] as? JsonValue.Str)?.value.orEmpty()
            val arr = (root["scenarios"] as? JsonValue.Arr)?.items.orEmpty()
            val map = linkedMapOf<String, ScenarioPackEntry>()
            for (item in arr) {
                val obj = item as? JsonValue.Obj ?: continue
                val id = (obj["id"] as? JsonValue.Str)?.value ?: continue
                val version = (obj["version"] as? JsonValue.Num)?.asIntOrNull() ?: 1
                val file = (obj["file"] as? JsonValue.Str)?.value ?: continue
                val sha = (obj["sha256"] as? JsonValue.Str)?.value.orEmpty()
                map[id] = ScenarioPackEntry(id, version, file, sha)
            }
            val manifest = LoadedPackManifest(packId, contentVersion, minEngine, sharedRules, map)
            cachedManifest = manifest
            return manifest
        }
    }

    fun loadScenario(scenarioId: String): CompiledScenario {
        cache[scenarioId]?.let { return it }
        val manifest = loadManifest()
        val entry = manifest.scenarios[scenarioId]
            ?: error("Cenário '$scenarioId' não encontrado no pacote offline '${manifest.packId}'.")
        val raw = readAssetText("$baseDir/${entry.file}")
        val compiler = ScenarioCompiler(feedbackRegistry = loadFeedbackRegistry())
        val compiled = compiler.compile(raw)
        if (!compiled.isValid || compiled.scenario == null) {
            val summary = compiled.errors.joinToString("; ") { "${it.code}@${it.jsonPath}: ${it.message}" }
            error("Cenário '$scenarioId' falhou na validação: $summary")
        }
        val scenario = compiled.scenario!!
        if (entry.sha256.isNotBlank() && scenario.sha256 != entry.sha256) {
            error("Integridade SHA-256 inválida para cenário '$scenarioId'.")
        }
        if (scenario.version != entry.version) {
            error("Versão divergente no manifesto para cenário '$scenarioId' (${scenario.version} != ${entry.version}).")
        }
        cache[scenarioId] = scenario
        return scenario
    }

    fun listScenarioIds(): List<String> = loadManifest().scenarios.keys.toList()

    private fun readAssetText(path: String): String =
        assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
}
