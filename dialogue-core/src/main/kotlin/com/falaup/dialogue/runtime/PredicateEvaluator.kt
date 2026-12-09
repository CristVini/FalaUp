package com.falaup.dialogue.runtime

import com.falaup.dialogue.content.Predicate
import com.falaup.dialogue.contract.FactValue

object PredicateEvaluator {
    private const val MAX_EVAL_DEPTH = 16

    fun evaluate(
        predicate: Predicate,
        facts: Map<String, FactValue>,
        entities: Set<String> = emptySet(),
        intentId: String? = null,
        nodeId: String? = null,
        depth: Int = 0
    ): Boolean {
        if (depth > MAX_EVAL_DEPTH) return false
        return when (predicate) {
            is Predicate.All -> predicate.children.all {
                evaluate(it, facts, entities, intentId, nodeId, depth + 1)
            }

            is Predicate.AnyOf -> predicate.children.any {
                evaluate(it, facts, entities, intentId, nodeId, depth + 1)
            }

            is Predicate.Not -> !evaluate(predicate.child, facts, entities, intentId, nodeId, depth + 1)
            is Predicate.HasFact -> facts.containsKey(predicate.key)
            is Predicate.FactEquals -> facts[predicate.key] == predicate.value
            is Predicate.FactIn -> facts[predicate.key]?.let { it in predicate.values } ?: false
            is Predicate.HasEntity -> predicate.entity in entities
            is Predicate.IntentIs -> intentId != null && intentId == predicate.intentId
            is Predicate.NodeIs -> nodeId != null && nodeId == predicate.nodeId
        }
    }
}
