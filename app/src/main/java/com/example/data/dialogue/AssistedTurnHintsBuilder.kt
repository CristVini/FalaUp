package com.example.data.dialogue

import com.falaup.dialogue.content.CompiledScenario
import com.falaup.dialogue.content.IntentCategory
import com.falaup.dialogue.content.PatternToken
import com.falaup.dialogue.contract.FactValue
import com.falaup.dialogue.contract.MissionProgress
import com.falaup.dialogue.contract.MissionStatus
import com.falaup.dialogue.runtime.PredicateEvaluator
import java.util.Locale

data class AssistedTurnHints(
    val goalPt: String,
    val keywords: List<String>,
    val structures: List<String>
)

/**
 * Deterministically builds turn objective, key vocabulary chips, and sentence frames
 * directly from [CompiledScenario] metadata for the current dialogue node.
 */
object AssistedTurnHintsBuilder {

    fun build(
        scenario: CompiledScenario,
        nodeId: String,
        facts: Map<String, FactValue>,
        missions: List<MissionProgress>
    ): AssistedTurnHints {
        val nextMission = missions.firstOrNull { it.required && it.status != MissionStatus.ACHIEVED }
            ?: missions.firstOrNull { it.status != MissionStatus.ACHIEVED }
        val goalPt = if (nextMission != null) {
            "Objetivo atual: ${nextMission.titlePt}"
        } else {
            "Objetivo atual: responda naturalmente para concluir o diálogo."
        }

        val compatibleIntents = scenario.transitions
            .asSequence()
            .filter { t ->
                val pred = t.whenPredicate
                !t.auto &&
                    t.intentId != null &&
                    (CompiledScenario.WILDCARD_FROM in t.fromNodes || nodeId in t.fromNodes) &&
                    (pred == null ||
                        PredicateEvaluator.evaluate(pred, facts, emptySet(), t.intentId, nodeId))
            }
            .mapNotNull { scenario.intents[it.intentId] }
            .filter {
                it.category == IntentCategory.NORMAL ||
                    it.category == IntentCategory.CORRECTION ||
                    it.category == IntentCategory.LATERAL_QUESTION
            }
            .distinctBy { it.id }
            .toList()

        val keywords = LinkedHashSet<String>()
        val structures = LinkedHashSet<String>()

        for (intent in compatibleIntents) {
            for (entityName in intent.requires) {
                val entity = scenario.entities[entityName] ?: continue
                entity.values.keys
                    .filter { it != "none" }
                    .take(3)
                    .forEach { key ->
                        val sampleAlias = entity.values[key]?.firstOrNull()?.takeIf { it.isNotBlank() } ?: key
                        keywords.add(sampleAlias)
                    }
            }
            for (pattern in intent.patterns) {
                val hasVerbOrFrame = pattern.tokens.size >= 3 ||
                    pattern.tokens.any { it is PatternToken.EntitySlot }
                if (hasVerbOrFrame) {
                    val formatted = formatPatternFrame(pattern.tokens)
                    if (formatted.isNotBlank()) {
                        structures.add(formatted)
                    }
                }
                if (structures.size >= 3) break
            }
            intent.auxTokens
                .filter { it.length >= 3 }
                .take(2)
                .forEach { keywords.add(it) }
        }

        if (keywords.isEmpty()) {
            scenario.targetVocabulary.take(5).forEach { keywords.add(it) }
        }

        if (structures.isEmpty()) {
            val node = scenario.nodes[nodeId]
            node?.suggestions?.take(2)?.forEach { s ->
                structures.add(s.textEn)
            }
        }

        return AssistedTurnHints(
            goalPt = goalPt,
            keywords = keywords.take(4).toList(),
            structures = structures.take(1).toList()
        )
    }

    private fun friendlySlotLabel(entityName: String): String = when (entityName) {
        "drink" -> "bebida"
        "size" -> "tamanho"
        "milk" -> "tipo de leite"
        "pastry" -> "acompanhamento"
        "service" -> "para levar ou aqui"
        "payment" -> "pagamento"
        "quantity" -> "quantidade"
        "destination" -> "destino"
        "seat" -> "assento"
        "baggage" -> "bagagem"
        "bedType" -> "tipo de cama"
        "roomPref" -> "preferência de quarto"
        "infoAsked" -> "informação"
        "purpose" -> "motivo da viagem"
        "duration" -> "tempo"
        "lodging" -> "hospedagem"
        "symptom" -> "sintoma"
        "allergy" -> "alergia"
        "field" -> "área de atuação"
        "strength" -> "ponto forte"
        "candidateQuestion" -> "tema da pergunta"
        "activity" -> "atividade"
        "meet_time" -> "horário"
        "backup" -> "plano alternativo"
        else -> "opção"
    }

    private fun formatPatternFrame(tokens: List<PatternToken>): String {
        if (tokens.isEmpty()) return ""
        val joined = tokens.joinToString(" ") { tok ->
            when (tok) {
                is PatternToken.Literal -> when (tok.token) {
                    "i" -> "I"
                    else -> tok.token
                }
                is PatternToken.EntitySlot -> "[${friendlySlotLabel(tok.entityName)}]"
            }
        }.trim()
        if (joined.isBlank()) return ""
        return joined.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
        } + "…"
    }
}
