package com.falaup.dialogue.content

import com.falaup.dialogue.contract.FactType
import com.falaup.dialogue.contract.FactValue
import com.falaup.dialogue.contract.SuggestedUtterance

data class ResourceLimits(
    val maxBytes: Int = 256 * 1024,
    val maxJsonDepth: Int = 24,
    val maxNodes: Int = 64,
    val maxTransitions: Int = 256,
    val maxIntents: Int = 128,
    val maxPatternsPerIntent: Int = 80,
    val maxAliasesPerEntityValue: Int = 50,
    val maxPredicateDepth: Int = 8,
    val maxPredicateNodes: Int = 32,
    val maxActionsPerTransition: Int = 16,
    val maxAutoTransitionsPerTurn: Int = 4,
    val maxInputChars: Int = 1000,
    val maxSentencesPerTurn: Int = 4,
    val maxStateExplorationBudget: Int = 2000
)

enum class DiagnosticSeverity {
    ERROR,
    WARNING
}

enum class DiagnosticCode {
    SCHEMA_INVALID,
    DUPLICATE_ID,
    UNKNOWN_REFERENCE,
    UNREACHABLE_NODE,
    NO_TERMINAL_PATH,
    UNBOUNDED_AUTO_LOOP,
    CONFLICTING_TRANSITION,
    ALIAS_COLLISION,
    INVALID_FACT_OPERATION,
    MISSING_TRANSLATION,
    UNBOUND_SLOT,
    MISSING_FALLBACK,
    MISSION_UNREACHABLE,
    INVALID_TERMINATION,
    RESOURCE_LIMIT,
    FIXTURE_FAILED
}

data class ValidationDiagnostic(
    val code: DiagnosticCode,
    val severity: DiagnosticSeverity,
    val jsonPath: String,
    val message: String,
    val context: String = ""
)

data class CompilationResult(
    val scenario: CompiledScenario?,
    val diagnostics: List<ValidationDiagnostic>
) {
    val errors: List<ValidationDiagnostic>
        get() = diagnostics.filter { it.severity == DiagnosticSeverity.ERROR }

    val warnings: List<ValidationDiagnostic>
        get() = diagnostics.filter { it.severity == DiagnosticSeverity.WARNING }

    val isValid: Boolean
        get() = scenario != null && errors.isEmpty()
}

data class PersonaDef(
    val id: String,
    val name: String,
    val rolePt: String,
    val formality: String = "polite",
    val preferredVariantIds: Set<String> = emptySet()
)

data class FactDef(
    val key: String,
    val type: FactType,
    val enumValues: Set<String> = emptySet(),
    val minInt: Long? = null,
    val maxInt: Long? = null,
    val currency: String = "USD",
    val maxLength: Int = 80
) {
    fun isCompatible(value: FactValue): Boolean = when (type) {
        FactType.ENUM -> value is FactValue.EnumVal && value.value in enumValues
        FactType.BOOLEAN -> value is FactValue.BoolVal
        FactType.INTEGER -> value is FactValue.IntVal &&
            (minInt == null || value.value >= minInt) &&
            (maxInt == null || value.value <= maxInt)
        FactType.MONEY_MINOR_UNITS -> value is FactValue.MoneyMinorVal &&
            value.currency.equals(currency, ignoreCase = true)
        FactType.SHORT_TEXT -> value is FactValue.ShortTextVal &&
            value.value.isNotBlank() && value.value.length <= maxLength
    }
}

data class EntityAliasEntry(
    val canonicalValue: String,
    val normalizedAliasTokens: List<String>,
    val rawAlias: String,
    val isAbsenceAlias: Boolean = false
)

data class EntityDef(
    val name: String,
    val values: Map<String, List<String>>,
    /** Sorted longest token sequence first for greedy token-boundary matching. */
    val compiledAliases: List<EntityAliasEntry>
)

sealed interface PatternToken {
    data class Literal(val token: String) : PatternToken
    data class EntitySlot(val entityName: String) : PatternToken
}

data class CompiledPattern(
    val raw: String,
    val tokens: List<PatternToken>,
    val referencedEntities: Set<String>,
    val literalCount: Int
)

enum class IntentCategory {
    NORMAL,
    GREETING,
    LATERAL_QUESTION,
    HELP,
    CORRECTION,
    CANCEL
}

data class IntentDef(
    val id: String,
    val patterns: List<CompiledPattern>,
    val requires: List<String>,
    val auxTokens: Set<String> = emptySet(),
    val category: IntentCategory = IntentCategory.NORMAL,
    val conflictsWith: Set<String> = emptySet()
)

data class NodeDef(
    val id: String,
    val prompt: String,
    val terminal: Boolean = false,
    val clarifyPrompt: String? = null,
    val suggestions: List<SuggestedUtterance> = emptyList(),
    val autoTransition: Boolean = false
)

sealed interface Predicate {
    data class All(val children: List<Predicate>) : Predicate
    data class AnyOf(val children: List<Predicate>) : Predicate
    data class Not(val child: Predicate) : Predicate
    data class HasFact(val key: String) : Predicate
    data class FactEquals(val key: String, val value: FactValue) : Predicate
    data class FactIn(val key: String, val values: Set<FactValue>) : Predicate
    data class HasEntity(val entity: String) : Predicate
    data class IntentIs(val intentId: String) : Predicate
    data class NodeIs(val nodeId: String) : Predicate

    fun specificity(): Int = when (this) {
        is All -> children.sumOf { it.specificity() }
        is AnyOf -> 1 + (children.minOfOrNull { it.specificity() } ?: 0)
        is Not -> 1 + child.specificity()
        is FactEquals -> 3
        is FactIn -> 2
        is HasFact, is HasEntity, is IntentIs, is NodeIs -> 1
    }

    fun canonicalKey(): String = when (this) {
        is All -> "all(${children.map { it.canonicalKey() }.sorted().joinToString(",")})"
        is AnyOf -> "any(${children.map { it.canonicalKey() }.sorted().joinToString(",")})"
        is Not -> "not(${child.canonicalKey()})"
        is HasFact -> "has_fact($key)"
        is FactEquals -> "fact_eq($key=${value.displayRaw()})"
        is FactIn -> "fact_in($key=${values.map { it.displayRaw() }.sorted().joinToString("|")})"
        is HasEntity -> "has_ent($entity)"
        is IntentIs -> "intent($intentId)"
        is NodeIs -> "node($nodeId)"
    }
}

sealed interface TransitionAction {
    data class SetFactLiteral(val key: String, val value: FactValue) : TransitionAction
    data class SetFactFromEntity(val key: String, val entity: String, val optional: Boolean = false) : TransitionAction
    data class ClearFact(val key: String) : TransitionAction
    data class SetNode(val nodeId: String) : TransitionAction
    data object SelectNextMissing : TransitionAction
    data class RequestClarification(val promptKey: String, val reason: String) : TransitionAction
    data class RenderReply(val replyGroupId: String) : TransitionAction
    data object Finish : TransitionAction
}

data class TransitionDef(
    val id: String,
    val fromNodes: Set<String>,
    val intentId: String?,
    val auto: Boolean = false,
    val priority: Int = 100,
    val whenPredicate: Predicate? = null,
    val actions: List<TransitionAction>,
    val next: String, // nodeId, "next_missing", or "stay"
    val replyGroupId: String? = null,
    val alsoPromptCurrentNode: Boolean = false
)

data class NextMissingEntry(
    val factKey: String,
    val nodeId: String
)

data class ResponseVariant(
    val id: String,
    val en: String,
    val pt: String,
    val whenPredicate: Predicate? = null,
    val slotsEn: Set<String> = emptySet(),
    val slotsPt: Set<String> = emptySet()
)

data class LocalizedLabel(
    val en: String,
    val pt: String
)

data class MissionDef(
    val id: String,
    val titlePt: String,
    val required: Boolean,
    val whenPredicate: Predicate
)

data class CompiledScenario(
    val schemaVersion: Int,
    val id: String,
    val version: Int,
    val sha256: String,
    val titlePt: String,
    val category: String,
    val level: String,
    val persona: PersonaDef,
    val initialNode: String,
    val openingReply: String,
    val fallbackReply: String,
    val facts: Map<String, FactDef>,
    val contextValues: Map<String, FactValue>,
    val entities: Map<String, EntityDef>,
    val intents: Map<String, IntentDef>,
    val nodes: Map<String, NodeDef>,
    val transitions: List<TransitionDef>,
    val nextMissing: List<NextMissingEntry>,
    val whenAllPresent: String?,
    val responses: Map<String, List<ResponseVariant>>,
    val labels: Map<String, Map<String, LocalizedLabel>>,
    val missions: List<MissionDef>,
    val feedbackRuleIds: List<String>,
    val targetVocabulary: Set<String>,
    val limits: ResourceLimits = ResourceLimits()
) {
    companion object {
        const val RESERVED_NEXT_MISSING = "next_missing"
        const val RESERVED_STAY = "stay"
        const val WILDCARD_FROM = "*"
    }
}
