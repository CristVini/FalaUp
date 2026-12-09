package com.falaup.dialogue.contract

import com.falaup.dialogue.content.CompiledScenario

object EngineConstants {
    const val ENGINE_VERSION: String = "1.0.0"
    const val SUPPORTED_SCHEMA_VERSION: Int = 1
    const val PRNG_ALGORITHM: String = "splitmix64-v1"
}

/**
 * Pure, deterministic state-transition dialogue engine.
 * Zero I/O, zero network, zero system clock, zero AI/LLM inference.
 */
interface DialogueEngine {
    fun start(
        scenario: CompiledScenario,
        seed: Long,
        sessionId: String = ""
    ): TurnResult

    fun turn(
        scenario: CompiledScenario,
        state: SessionState,
        input: TurnInput
    ): TurnResult

    fun summarize(
        scenario: CompiledScenario,
        state: SessionState
    ): SessionReport
}

enum class InputSource {
    TYPED,
    TRANSCRIBED,
    TRANSCRIBED_EDITED,
    GUIDED_SPOKEN,
    SUGGESTED
}

data class TurnInput(
    val turnId: String,
    val text: String,
    val source: InputSource,
    val expectedPhrase: String? = null,
    val usedGuidedReference: Boolean = false
)

enum class TurnOutcome {
    ACCEPTED,
    CLARIFICATION,
    UNSUPPORTED,
    FINISHED,
    ALREADY_FINISHED,
    INVALID_INPUT
}

enum class SessionStatus {
    ACTIVE,
    COMPLETED,
    ABANDONED
}

enum class FactType {
    ENUM,
    BOOLEAN,
    INTEGER,
    MONEY_MINOR_UNITS,
    SHORT_TEXT
}

/**
 * Strictly typed fact values. Never uses floating point for currency.
 */
sealed interface FactValue {
    data class EnumVal(val value: String) : FactValue
    data class BoolVal(val value: Boolean) : FactValue
    data class IntVal(val value: Long) : FactValue
    data class MoneyMinorVal(val amountMinor: Long, val currency: String) : FactValue
    data class ShortTextVal(val value: String) : FactValue

    fun displayRaw(): String = when (this) {
        is EnumVal -> value
        is BoolVal -> value.toString()
        is IntVal -> value.toString()
        is MoneyMinorVal -> formatMoneyMinor(amountMinor, currency)
        is ShortTextVal -> value
    }

    companion object {
        fun formatMoneyMinor(amountMinor: Long, currency: String): String {
            val negative = amountMinor < 0
            val abs = kotlin.math.abs(amountMinor)
            val major = abs / 100
            val minor = (abs % 100).toString().padStart(2, '0')
            val symbol = when (currency.uppercase()) {
                "GBP" -> "£"
                "USD" -> "$"
                "EUR" -> "€"
                "BRL" -> "R$"
                else -> "$currency "
            }
            return "${if (negative) "-" else ""}$symbol$major.$minor"
        }
    }
}

/**
 * UTF-16 code unit span validated against the original raw user text.
 */
data class TextSpan(
    val start: Int,
    val endExclusive: Int
) {
    init {
        require(start >= 0 && endExclusive >= start) {
            "Invalid TextSpan [$start, $endExclusive)"
        }
    }
}

data class FactEvidence(
    val turnId: String,
    val sourceText: String,
    val span: TextSpan,
    val source: InputSource
)

enum class MissionStatus {
    PENDING,
    ACHIEVED,
    REVOKED
}

data class MissionProgress(
    val id: String,
    val titlePt: String,
    val required: Boolean,
    val status: MissionStatus,
    val evidenceTurnId: String? = null,
    val autonomous: Boolean = false
)

data class PendingClarification(
    val reason: String,
    val nodeId: String,
    val promptKey: String,
    val candidateIntents: List<String> = emptyList(),
    val missingEntities: List<String> = emptyList()
)

data class RenderedReply(
    val replyGroupId: String,
    val variantId: String,
    val textEn: String,
    val textPt: String
) {
    val compositeId: String get() = "$replyGroupId/$variantId"
}

data class SuggestedUtterance(
    val textEn: String,
    val textPt: String
)

enum class FeedbackKind(val wire: String) {
    GRAMMAR("grammar"),
    STYLE("style")
}

enum class FeedbackSeverity(val wire: String) {
    INFO("info"),
    SUGGESTION("suggestion"),
    ERROR("error")
}

enum class FeedbackAssessmentStatus {
    ISSUES_FOUND,
    NO_ISSUE_DETECTED,
    NOT_ASSESSED
}

data class LanguageFeedback(
    val ruleId: String,
    val kind: FeedbackKind,
    val sourceText: String,
    val suggestionEn: String,
    val explanationPt: String,
    val evidence: TextSpan,
    val severity: FeedbackSeverity,
    val turnId: String = ""
)

sealed interface DialogueEvent {
    val type: String

    data class FactSet(
        val key: String,
        val previousValue: FactValue?,
        val newValue: FactValue,
        val turnId: String
    ) : DialogueEvent {
        override val type: String = "FactSet"
    }

    data class FactRemoved(
        val key: String,
        val previousValue: FactValue,
        val turnId: String
    ) : DialogueEvent {
        override val type: String = "FactRemoved"
    }

    data class IntentRecognized(
        val intentId: String,
        val score: Int,
        val turnId: String
    ) : DialogueEvent {
        override val type: String = "IntentRecognized"
    }

    data class ClarificationRequested(
        val reason: String,
        val nodeId: String,
        val consecutiveFailures: Int,
        val turnId: String
    ) : DialogueEvent {
        override val type: String = "ClarificationRequested"
    }

    data class MissionAchieved(
        val missionId: String,
        val titlePt: String,
        val autonomous: Boolean,
        val turnId: String
    ) : DialogueEvent {
        override val type: String = "MissionAchieved"
    }

    data class MissionRevoked(
        val missionId: String,
        val titlePt: String,
        val turnId: String
    ) : DialogueEvent {
        override val type: String = "MissionRevoked"
    }

    data class ReplyRendered(
        val replyGroupId: String,
        val variantId: String,
        val turnId: String
    ) : DialogueEvent {
        override val type: String = "ReplyRendered"
    }

    data class FeedbackDetected(
        val ruleId: String,
        val kind: FeedbackKind,
        val turnId: String
    ) : DialogueEvent {
        override val type: String = "FeedbackDetected"
    }

    data class SessionFinished(
        val requiredAchieved: Int,
        val requiredTotal: Int,
        val turnId: String
    ) : DialogueEvent {
        override val type: String = "SessionFinished"
    }
}

data class TurnRecord(
    val sequence: Int,
    val turnId: String,
    val inputText: String,
    val source: InputSource,
    val outcome: TurnOutcome,
    val recognizedIntents: List<String>,
    val nodeBefore: String,
    val nodeAfter: String,
    val replyIds: List<String>,
    val feedbackRuleIds: List<String>,
    val practicedTerms: List<String>
)

data class SessionState(
    val sessionId: String,
    val scenarioId: String,
    val scenarioVersion: Int,
    val engineVersion: String,
    val seed: Long,
    val rngState: Long,
    val nodeId: String,
    val facts: Map<String, FactValue>,
    val factEvidence: Map<String, FactEvidence>,
    val pendingClarification: PendingClarification?,
    val missionStates: List<MissionProgress>,
    val turns: List<TurnRecord>,
    val feedbackHistory: List<LanguageFeedback>,
    val recentReplyIds: List<String>,
    val consecutiveFailures: Int,
    val status: SessionStatus,
    val processedTurnInputs: Map<String, String>,
    val practicedVocabulary: List<String>
)

data class CandidateScoreDebug(
    val intentId: String,
    val score: Int,
    val matchedPattern: String,
    val eliminatedReason: String? = null
)

data class ExtractedEntityDebug(
    val entityType: String,
    val canonicalValue: String,
    val evidenceText: String,
    val negated: Boolean = false,
    val viaTypoCorrection: Boolean = false
)

data class DebugTrace(
    val input: String,
    val nodeBefore: String,
    val clauses: List<String>,
    val candidates: List<CandidateScoreDebug>,
    val extractedEntities: List<ExtractedEntityDebug>,
    val transitionIds: List<String>,
    val factDiffs: List<String>,
    val missionDiffs: List<String>,
    val nodeAfter: String,
    val responseIds: List<String>,
    val feedbackSummary: String
) {
    fun formatHumanReadable(): String = buildString {
        appendLine("INPUT: $input")
        appendLine("NODE BEFORE: $nodeBefore")
        val candStr = if (candidates.isEmpty()) "nenhum" else candidates.joinToString(", ") { c ->
            if (c.eliminatedReason != null) "${c.intentId}=ELIMINADO(${c.eliminatedReason})"
            else "${c.intentId}=${c.score}"
        }
        appendLine("CANDIDATES: $candStr")
        val entStr = if (extractedEntities.isEmpty()) "nenhuma" else extractedEntities.joinToString(", ") { e ->
            val neg = if (e.negated) " [NEGADA]" else ""
            val typo = if (e.viaTypoCorrection) " [TYPO]" else ""
            "${e.entityType}=${e.canonicalValue} (evidência: ${e.evidenceText})$neg$typo"
        }
        appendLine("ENTITIES: $entStr")
        appendLine("TRANSITION: ${if (transitionIds.isEmpty()) "nenhuma" else transitionIds.joinToString(" -> ")}")
        appendLine("FACT DIFF: ${if (factDiffs.isEmpty()) "nenhuma alteração" else factDiffs.joinToString("; ")}")
        appendLine("MISSION DIFF: ${if (missionDiffs.isEmpty()) "nenhuma alteração" else missionDiffs.joinToString("; ")}")
        appendLine("NODE AFTER: $nodeAfter")
        appendLine("RESPONSE ID: ${if (responseIds.isEmpty()) "nenhuma" else responseIds.joinToString(", ")}")
        append("FEEDBACK: $feedbackSummary")
    }
}

enum class TurnErrorCode {
    EMPTY_INPUT,
    INPUT_TOO_LONG,
    TOO_MANY_SENTENCES,
    DUPLICATE_TURN_ID_CONFLICT,
    SCENARIO_VERSION_MISMATCH
}

data class TurnResult(
    val state: SessionState,
    val outcome: TurnOutcome,
    val replies: List<RenderedReply>,
    val feedback: List<LanguageFeedback>,
    val feedbackStatus: FeedbackAssessmentStatus,
    val events: List<DialogueEvent>,
    val suggestions: List<SuggestedUtterance>,
    val debugTrace: DebugTrace,
    val guidedModeRecommended: Boolean = false,
    val errorCode: TurnErrorCode? = null,
    val errorMessagePt: String? = null
)

enum class NotEvaluatedStatus {
    NOT_EVALUATED
}

/**
 * Honest session report strictly separating observed mission evidence from
 * unmeasured language proficiency (no word-count fluency, no STT pronunciation).
 */
data class SessionReport(
    val scenarioId: String,
    val scenarioVersion: Int,
    val engineVersion: String,
    val status: SessionStatus,
    val requiredMissionsAchieved: Int,
    val requiredMissionsTotal: Int,
    val optionalMissionsAchieved: Int,
    val optionalMissionsTotal: Int,
    val missionStates: List<MissionProgress>,
    /** 0..100 computed purely from required mission attainment. NOT a CEFR score. */
    val missionPerformanceScore: Int,
    /** Autonomous achieved missions / total achieved missions, or null when denominator is 0. */
    val autonomyPercent: Int?,
    val autonomousMissionsCount: Int,
    val achievedMissionsDenominator: Int,
    /** Engine comprehension rate: acceptedTurns / validTurns, or null when no valid turns. */
    val comprehensionPercent: Int?,
    val acceptedTurns: Int,
    val validTurns: Int,
    val totalTurns: Int,
    val feedbackItems: List<LanguageFeedback>,
    val feedbackStatus: FeedbackAssessmentStatus,
    val grammarIssueCount: Int,
    val styleTipCount: Int,
    val practicedVocabulary: List<String>,
    val pronunciationStatus: NotEvaluatedStatus = NotEvaluatedStatus.NOT_EVALUATED,
    val oralFluencyStatus: NotEvaluatedStatus = NotEvaluatedStatus.NOT_EVALUATED,
    val isDeterministicEngine: Boolean = true
)
