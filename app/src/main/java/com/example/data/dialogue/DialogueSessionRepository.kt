package com.example.data.dialogue

import androidx.room.withTransaction
import com.example.data.GamificationRules
import com.example.data.ScenarioCatalog
import com.example.data.local.DialogueSessionEntity
import com.example.data.local.DialogueTurnEntity
import com.example.data.local.FalaUpDatabase
import com.example.data.local.LearningEvidenceEntity
import com.example.data.local.ReviewScheduleEntity
import com.example.data.local.RewardLedgerEntity
import com.example.data.local.SessionRecordEntity
import com.example.data.local.UserProfileEntity
import com.example.model.AppUniverse
import com.example.model.BadgeId
import com.example.model.CefrLevel
import com.example.model.ChatMessage
import com.example.model.ConversationMode
import com.example.model.RecommendedPhrase
import com.example.model.Scenario
import com.example.model.ScenarioCategory
import com.example.model.SessionCorrection
import com.example.model.SessionSummaryRecord
import com.example.model.SuggestedReply
import com.example.model.ThemePreference
import com.example.model.TipSeverity
import com.example.model.TurnTip
import com.example.model.UserProfile
import com.example.model.VoiceAccent
import com.example.model.XpBreakdown
import com.falaup.dialogue.content.CompiledScenario
import com.falaup.dialogue.content.SessionSnapshotCodec
import com.falaup.dialogue.contract.DialogueEngine
import com.falaup.dialogue.contract.DialogueEvent
import com.falaup.dialogue.contract.EngineConstants
import com.falaup.dialogue.contract.FeedbackAssessmentStatus
import com.falaup.dialogue.contract.FeedbackKind
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.LanguageFeedback
import com.falaup.dialogue.contract.SessionReport
import com.falaup.dialogue.contract.SessionState
import com.falaup.dialogue.contract.SessionStatus
import com.falaup.dialogue.contract.TurnErrorCode
import com.falaup.dialogue.contract.TurnInput
import com.falaup.dialogue.contract.TurnOutcome
import com.falaup.dialogue.contract.TurnResult
import com.example.data.energy.EnergyRepository
import com.example.data.energy.LevelUpEnergyOutcome
import com.falaup.economy.contract.EnergyFailureReason
import com.falaup.economy.contract.EnergyResult
import com.falaup.economy.contract.MissionTier
import com.falaup.economy.contract.TimeSnapshot
import com.falaup.dialogue.learning.PracticeType
import com.falaup.dialogue.learning.ReviewScheduleItem
import com.falaup.dialogue.learning.SpacedRepetition
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ActiveDraftInfo(
    val sessionId: String,
    val scenarioId: String,
    val scenarioVersion: Int,
    val userTurnsCount: Int,
    val updatedAtMs: Long,
    val accent: VoiceAccent,
    val speechRate: Float,
    val isDailyChallenge: Boolean
)

data class LoadedDialogueSession(
    val sessionId: String,
    val revision: Int,
    val scenario: CompiledScenario,
    val engineState: SessionState,
    val messages: List<ChatMessage>,
    val suggestions: List<SuggestedReply>,
    val accent: VoiceAccent,
    val speechRate: Float,
    val isDailyChallenge: Boolean,
    val guidedModeRecommended: Boolean,
    val conversationMode: ConversationMode = ConversationMode.defaultFor(
        CefrLevel.fromNameOrDefault(scenario.level)
    )
)

class InsufficientEnergyException(
    val requiredCost: Int,
    val currentBalance: Int,
    val maxCapacity: Int,
    message: String
) : IllegalStateException(message)

sealed interface StartMissionResult {
    data class Started(
        val session: LoadedDialogueSession,
        val energyCharged: Int,
        val isFreeDailyAttempt: Boolean
    ) : StartMissionResult

    data class InsufficientEnergy(
        val requiredCost: Int,
        val currentBalance: Int,
        val maxCapacity: Int,
        val nextRechargeAtMs: Long?
    ) : StartMissionResult
}

sealed interface PersistedTurnOutcome {
    data class Applied(
        val session: LoadedDialogueSession,
        val turnResult: TurnResult,
        val wasIdempotentReplay: Boolean,
        val newlyAchievedTitlesPt: List<String>,
        val newlyRevokedTitlesPt: List<String>,
        val assistantMessage: ChatMessage?
    ) : PersistedTurnOutcome

    data class Rejected(
        val code: TurnErrorCode,
        val messagePt: String
    ) : PersistedTurnOutcome
}

data class CompletedSessionOutcome(
    val record: SessionSummaryRecord,
    val xpBreakdown: XpBreakdown,
    val report: SessionReport,
    val wasAlreadyAwarded: Boolean,
    val levelUpOutcome: LevelUpEnergyOutcome? = null
)

/**
 * Atomic, idempotent Room v3 persistence layer wrapping the pure offline [DialogueEngine].
 *
 * Guarantees:
 * - Every accepted/clarification turn persists `dialogue_turns`, `dialogue_sessions` (optimistic
 *   `revision`), `learning_evidence`, and `review_schedule` inside a single SQLite transaction.
 * - Retrying the same `(sessionId, turnId)` with identical text returns the persisted state without
 *   duplicating rows or advancing state twice; divergent text returns [TurnErrorCode.DUPLICATE_TURN_ID_CONFLICT].
 * - Completing a session checks `reward_ledger` keys `session:<id>` and `daily_challenge:<yyyy-MM-dd>`
 *   atomically so XP, streaks, and history entries are never double-awarded.
 */
class DialogueSessionRepository(
    private val db: FalaUpDatabase,
    private val engine: DialogueEngine,
    private val energyRepository: EnergyRepository = EnergyRepository(db)
) {
    private val dao = db.dao()

    suspend fun findActiveDraft(scenarioId: String): ActiveDraftInfo? {
        val row = dao.findLatestActiveSession(scenarioId) ?: return null
        val state = runCatching { SessionSnapshotCodec.decodeState(row.snapshotJson) }.getOrNull()
            ?: return null
        return ActiveDraftInfo(
            sessionId = row.sessionId,
            scenarioId = row.scenarioId,
            scenarioVersion = row.scenarioVersion,
            userTurnsCount = state.turns.size,
            updatedAtMs = row.updatedAtMs,
            accent = VoiceAccent.fromNameOrDefault(row.accent),
            speechRate = row.speechRate,
            isDailyChallenge = row.isDailyChallenge
        )
    }

    suspend fun abandonSession(sessionId: String, nowMs: Long = System.currentTimeMillis()) {
        dao.updateDialogueSessionStatus(sessionId, SessionStatus.ABANDONED.name, nowMs)
    }

    suspend fun updateSessionConversationMode(
        sessionId: String,
        mode: ConversationMode,
        nowMs: Long = System.currentTimeMillis()
    ) = db.withTransaction {
        val row = dao.getDialogueSession(sessionId) ?: return@withTransaction
        val decoded = decodeMessagesPayload(row.messagesJson)
        if (decoded.conversationMode == mode) return@withTransaction
        dao.updateDialogueSessionOptimistic(
            sessionId = sessionId,
            expectedRevision = row.revision,
            newRevision = row.revision + 1,
            snapshotJson = row.snapshotJson,
            messagesJson = encodeMessagesPayload(decoded.messages, mode),
            status = row.status,
            updatedAtMs = nowMs
        )
    }

    suspend fun startNewSession(
        compiled: CompiledScenario,
        accent: VoiceAccent,
        speechRate: Float,
        isDailyChallenge: Boolean,
        seed: Long = UUID.randomUUID().mostSignificantBits xor System.nanoTime(),
        sessionId: String = UUID.randomUUID().toString(),
        nowMs: Long = System.currentTimeMillis()
    ): LoadedDialogueSession {
        return when (
            val res = startNewSessionWithEnergy(
                compiled = compiled,
                accent = accent,
                speechRate = speechRate,
                isDailyChallenge = isDailyChallenge,
                tier = MissionTier.STANDARD,
                seed = seed,
                sessionId = sessionId,
                nowMs = nowMs
            )
        ) {
            is StartMissionResult.Started -> res.session
            is StartMissionResult.InsufficientEnergy -> throw InsufficientEnergyException(
                requiredCost = res.requiredCost,
                currentBalance = res.currentBalance,
                maxCapacity = res.maxCapacity,
                message = "Energia insuficiente (${res.currentBalance}/${res.maxCapacity}) para iniciar missão."
            )
        }
    }

    suspend fun startNewSessionWithEnergy(
        compiled: CompiledScenario,
        accent: VoiceAccent,
        speechRate: Float,
        isDailyChallenge: Boolean,
        tier: MissionTier = MissionTier.STANDARD,
        seed: Long = UUID.randomUUID().mostSignificantBits xor System.nanoTime(),
        sessionId: String = UUID.randomUUID().toString(),
        nowMs: Long = System.currentTimeMillis()
    ): StartMissionResult {
        // Initialize runtime engine state BEFORE touching DB or wallet.
        // Any pre-creation failure here leaves energy completely untouched.
        val startRes = engine.start(compiled, seed = seed, sessionId = sessionId)
        val openingMsg = ChatMessage(
            id = "open_$sessionId",
            isUser = false,
            textEn = startRes.replies.joinToString(" ") { it.textEn },
            translationPt = startRes.replies.joinToString(" ") { it.textPt }.ifBlank { null },
            isSampleAi = false,
            timestampMs = nowMs
        )
        val defaultMode = ConversationMode.defaultFor(CefrLevel.fromNameOrDefault(compiled.level))
        val initialMessages = listOf(openingMsg)
        val entity = DialogueSessionEntity(
            sessionId = sessionId,
            scenarioId = compiled.id,
            scenarioVersion = compiled.version,
            engineVersion = EngineConstants.ENGINE_VERSION,
            seed = seed,
            snapshotJson = SessionSnapshotCodec.encodeState(startRes.state),
            messagesJson = encodeMessagesPayload(initialMessages, defaultMode),
            status = startRes.state.status.name,
            revision = 1,
            isDailyChallenge = isDailyChallenge,
            accent = accent.name,
            speechRate = speechRate,
            createdAtMs = nowMs,
            updatedAtMs = nowMs
        )
        val snapshot = TimeSnapshot(wallTimeMs = nowMs, monotonicMs = null)

        return db.withTransaction {
            val energyOutcome = energyRepository.consumeMissionEnergyInCurrentTransaction(
                sessionId = sessionId,
                scenarioId = compiled.id,
                tier = tier,
                isDailyChallenge = isDailyChallenge,
                nowSnapshot = snapshot
            )
            when (energyOutcome) {
                is EnergyResult.Failure -> {
                    val wallet = dao.getEnergyWalletOnce()
                    val required = energyRepository.policy.costForTier(tier, false)
                    StartMissionResult.InsufficientEnergy(
                        requiredCost = required,
                        currentBalance = wallet?.balance ?: 0,
                        maxCapacity = wallet?.maxCapacity ?: energyRepository.policy.initialCapacity,
                        nextRechargeAtMs = wallet?.nextRechargeAtMs
                    )
                }
                is EnergyResult.Success -> {
                    val usage = energyOutcome.value
                    // Abandon any older active draft for the same scenario to keep recovery unambiguous
                    val prev = dao.findLatestActiveSession(compiled.id)
                    if (prev != null && prev.sessionId != sessionId) {
                        dao.updateDialogueSessionStatus(prev.sessionId, SessionStatus.ABANDONED.name, nowMs)
                    }
                    dao.insertDialogueSession(entity)
                    val loaded = LoadedDialogueSession(
                        sessionId = sessionId,
                        revision = 1,
                        scenario = compiled,
                        engineState = startRes.state,
                        messages = initialMessages,
                        suggestions = startRes.suggestions.map { SuggestedReply(it.textEn, it.textPt) },
                        accent = accent,
                        speechRate = speechRate,
                        isDailyChallenge = isDailyChallenge,
                        guidedModeRecommended = false,
                        conversationMode = defaultMode
                    )
                    StartMissionResult.Started(
                        session = loaded,
                        energyCharged = usage.energyCharged,
                        isFreeDailyAttempt = usage.isFreeDailyAttempt
                    )
                }
            }
        }
    }

    suspend fun resumeSession(
        sessionId: String,
        compiled: CompiledScenario
    ): LoadedDialogueSession? {
        val row = dao.getDialogueSession(sessionId) ?: return null
        if (row.scenarioId != compiled.id || row.scenarioVersion != compiled.version) {
            return null
        }
        val state = SessionSnapshotCodec.decodeState(row.snapshotJson)
        val decoded = decodeMessagesPayload(row.messagesJson)
        val resolvedMode = decoded.conversationMode
            ?: ConversationMode.defaultFor(CefrLevel.fromNameOrDefault(compiled.level))
        val node = compiled.nodes[state.nodeId]
        val suggestions = node?.suggestions?.map { SuggestedReply(it.textEn, it.textPt) }.orEmpty()
        return LoadedDialogueSession(
            sessionId = row.sessionId,
            revision = row.revision,
            scenario = compiled,
            engineState = state,
            messages = decoded.messages,
            suggestions = suggestions,
            accent = VoiceAccent.fromNameOrDefault(row.accent),
            speechRate = row.speechRate,
            isDailyChallenge = row.isDailyChallenge,
            guidedModeRecommended = state.consecutiveFailures >= 3,
            conversationMode = resolvedMode
        )
    }

    suspend fun executeTurnAtomically(
        sessionId: String,
        compiled: CompiledScenario,
        input: TurnInput,
        nowMs: Long = System.currentTimeMillis(),
        conversationModeOverride: ConversationMode? = null,
        originalTranscript: String? = null,
        alternatives: List<String> = emptyList(),
        phraseMatchClassification: String? = null
    ): PersistedTurnOutcome = db.withTransaction {
        val row = dao.getDialogueSession(sessionId)
            ?: error("Sessão '$sessionId' não encontrada no banco local.")
        if (row.scenarioId != compiled.id || row.scenarioVersion != compiled.version) {
            return@withTransaction PersistedTurnOutcome.Rejected(
                code = TurnErrorCode.SCENARIO_VERSION_MISMATCH,
                messagePt = "A versão do cenário mudou desde o início desta sessão. Inicie uma nova conversa."
            )
        }

        // Exact idempotency check BEFORE invoking state change
        val existingTurn = dao.findDialogueTurn(sessionId, input.turnId)
        if (existingTurn != null) {
            if (existingTurn.inputText != input.text) {
                return@withTransaction PersistedTurnOutcome.Rejected(
                    code = TurnErrorCode.DUPLICATE_TURN_ID_CONFLICT,
                    messagePt = "Conflito: turno '${input.turnId}' já registrado com texto diferente."
                )
            }
            val persistedState = SessionSnapshotCodec.decodeState(row.snapshotJson)
            val decoded = decodeMessagesPayload(row.messagesJson)
            val persistedMode = conversationModeOverride
                ?: decoded.conversationMode
                ?: ConversationMode.defaultFor(CefrLevel.fromNameOrDefault(compiled.level))
            val node = compiled.nodes[persistedState.nodeId]
            val loaded = LoadedDialogueSession(
                sessionId = row.sessionId,
                revision = row.revision,
                scenario = compiled,
                engineState = persistedState,
                messages = decoded.messages,
                suggestions = node?.suggestions?.map { SuggestedReply(it.textEn, it.textPt) }.orEmpty(),
                accent = VoiceAccent.fromNameOrDefault(row.accent),
                speechRate = row.speechRate,
                isDailyChallenge = row.isDailyChallenge,
                guidedModeRecommended = persistedState.consecutiveFailures >= 3,
                conversationMode = persistedMode
            )
            // Reconstruct a minimal faithful TurnResult for the replayed response
            val stubResult = TurnResult(
                state = persistedState,
                outcome = runCatching { TurnOutcome.valueOf(existingTurn.outcome) }.getOrDefault(TurnOutcome.ACCEPTED),
                replies = emptyList(),
                feedback = emptyList(),
                feedbackStatus = FeedbackAssessmentStatus.NOT_ASSESSED,
                events = emptyList(),
                suggestions = node?.suggestions.orEmpty(),
                debugTrace = com.falaup.dialogue.contract.DebugTrace(
                    input = input.text,
                    nodeBefore = persistedState.nodeId,
                    clauses = emptyList(),
                    candidates = emptyList(),
                    extractedEntities = emptyList(),
                    transitionIds = emptyList(),
                    factDiffs = emptyList(),
                    missionDiffs = emptyList(),
                    nodeAfter = persistedState.nodeId,
                    responseIds = emptyList(),
                    feedbackSummary = "replay idempotente"
                ),
                guidedModeRecommended = persistedState.consecutiveFailures >= 3
            )
            return@withTransaction PersistedTurnOutcome.Applied(
                session = loaded,
                turnResult = stubResult,
                wasIdempotentReplay = true,
                newlyAchievedTitlesPt = emptyList(),
                newlyRevokedTitlesPt = emptyList(),
                assistantMessage = decoded.messages.lastOrNull { !it.isUser }
            )
        }

        val currentState = SessionSnapshotCodec.decodeState(row.snapshotJson)
        val result = engine.turn(compiled, currentState, input)

        // Input validation errors & version conflicts do NOT mutate persisted state
        if (result.outcome == TurnOutcome.INVALID_INPUT && result.errorCode != null) {
            return@withTransaction PersistedTurnOutcome.Rejected(
                code = result.errorCode!!,
                messagePt = result.errorMessagePt ?: "Entrada inválida."
            )
        }

        val decodedCurrent = decodeMessagesPayload(row.messagesJson)
        val currentMessages = decodedCurrent.messages
        val activeMode = conversationModeOverride
            ?: decodedCurrent.conversationMode
            ?: ConversationMode.defaultFor(CefrLevel.fromNameOrDefault(compiled.level))
        val userTip = buildTurnTip(result.feedback, result.feedbackStatus)
        val userMsg = ChatMessage(
            id = "u_${input.turnId}",
            isUser = true,
            textEn = input.text.trim(),
            tip = userTip,
            isSampleAi = false,
            timestampMs = nowMs
        )
        val replyTextEn = result.replies.joinToString(" ") { it.textEn }.trim()
        val replyTextPt = result.replies.joinToString(" ") { it.textPt }.trim()
        val assistantMsg = if (replyTextEn.isNotBlank()) {
            ChatMessage(
                id = "a_${input.turnId}",
                isUser = false,
                textEn = replyTextEn,
                translationPt = replyTextPt.ifBlank { null },
                isSampleAi = false,
                timestampMs = nowMs + 1
            )
        } else null

        val updatedMessages = if (result.outcome == TurnOutcome.ALREADY_FINISHED) {
            currentMessages
        } else {
            buildList {
                addAll(currentMessages)
                add(userMsg)
                if (assistantMsg != null) add(assistantMsg)
            }
        }

        val nextRev = row.revision + 1
        val updatedRows = dao.updateDialogueSessionOptimistic(
            sessionId = sessionId,
            expectedRevision = row.revision,
            newRevision = nextRev,
            snapshotJson = SessionSnapshotCodec.encodeState(result.state),
            messagesJson = encodeMessagesPayload(updatedMessages, activeMode),
            status = result.state.status.name,
            updatedAtMs = nowMs
        )
        if (updatedRows != 1) {
            error("Conflito de revisão otimista ao salvar turno na sessão '$sessionId'.")
        }

        val turnSummaryJson = JSONObject().apply {
            put("outcome", result.outcome.name)
            put("nodeBefore", result.debugTrace.nodeBefore)
            put("nodeAfter", result.debugTrace.nodeAfter)
            put("feedbackStatus", result.feedbackStatus.name)
            put("replyEn", replyTextEn)
            put("replyPt", replyTextPt)
            put("conversationMode", activeMode.name)
            put("usedGuidedReference", input.usedGuidedReference)
            if (!input.expectedPhrase.isNullOrBlank()) put("expectedPhrase", input.expectedPhrase)
            if (!originalTranscript.isNullOrBlank()) put("originalTranscript", originalTranscript)
            if (alternatives.isNotEmpty()) put("alternatives", JSONArray(alternatives))
            if (!phraseMatchClassification.isNullOrBlank()) {
                put("phraseMatchClassification", phraseMatchClassification)
            }
        }.toString()

        dao.insertDialogueTurn(
            DialogueTurnEntity(
                sessionId = sessionId,
                turnId = input.turnId,
                sequence = result.state.turns.size,
                inputText = input.text,
                inputSource = input.source.name,
                outcome = result.outcome.name,
                resultJson = turnSummaryJson,
                eventsJson = SessionSnapshotCodec.encodeEvents(result.events),
                createdAtMs = nowMs
            )
        )

        // Persist learning evidence & update deterministic spaced-repetition schedule
        val todayEpochDay = nowMs / MILLIS_PER_DAY
        val evidenceRows = ArrayList<LearningEvidenceEntity>()
        val autonomousTurn = !input.usedGuidedReference &&
            input.source != InputSource.SUGGESTED &&
            input.source != InputSource.GUIDED_SPOKEN
        val practiceType = if (autonomousTurn) PracticeType.INDEPENDENT_USE else PracticeType.GUIDED_SELECTION

        for (ev in result.events) {
            when (ev) {
                is DialogueEvent.MissionAchieved -> {
                    val key = "${compiled.id}:mission:${ev.missionId}"
                    evidenceRows.add(
                        LearningEvidenceEntity(
                            sessionId = sessionId,
                            turnId = input.turnId,
                            itemType = "mission",
                            itemKey = key,
                            practiceType = practiceType.name,
                            autonomous = ev.autonomous,
                            createdAtMs = nowMs
                        )
                    )
                    advanceReviewSchedule(key, "mission", correct = ev.autonomous, todayEpochDay = todayEpochDay, nowMs = nowMs)
                }
                is DialogueEvent.FeedbackDetected -> {
                    if (ev.kind == FeedbackKind.GRAMMAR) {
                        val key = "rule:${ev.ruleId}"
                        evidenceRows.add(
                            LearningEvidenceEntity(
                                sessionId = sessionId,
                                turnId = input.turnId,
                                itemType = "rule",
                                itemKey = key,
                                practiceType = PracticeType.REVIEW_INCORRECT.name,
                                autonomous = autonomousTurn,
                                createdAtMs = nowMs
                            )
                        )
                        advanceReviewSchedule(key, "rule", correct = false, todayEpochDay = todayEpochDay, nowMs = nowMs)
                    }
                }
                else -> Unit
            }
        }
        val latestTurnRecord = result.state.turns.lastOrNull()
        if (latestTurnRecord != null && latestTurnRecord.practicedTerms.isNotEmpty()) {
            for (term in latestTurnRecord.practicedTerms) {
                val key = "vocab:$term"
                evidenceRows.add(
                    LearningEvidenceEntity(
                        sessionId = sessionId,
                        turnId = input.turnId,
                        itemType = "vocab",
                        itemKey = key,
                        practiceType = practiceType.name,
                        autonomous = autonomousTurn,
                        createdAtMs = nowMs
                    )
                )
                advanceReviewSchedule(key, "vocab", correct = autonomousTurn, todayEpochDay = todayEpochDay, nowMs = nowMs)
            }
        }
        if (evidenceRows.isNotEmpty()) {
            dao.insertLearningEvidence(evidenceRows)
        }

        val achievedTitles = result.events.filterIsInstance<DialogueEvent.MissionAchieved>().map { it.titlePt }
        val revokedTitles = result.events.filterIsInstance<DialogueEvent.MissionRevoked>().map { it.titlePt }

        val loaded = LoadedDialogueSession(
            sessionId = sessionId,
            revision = nextRev,
            scenario = compiled,
            engineState = result.state,
            messages = updatedMessages,
            suggestions = result.suggestions.map { SuggestedReply(it.textEn, it.textPt) },
            accent = VoiceAccent.fromNameOrDefault(row.accent),
            speechRate = row.speechRate,
            isDailyChallenge = row.isDailyChallenge,
            guidedModeRecommended = result.guidedModeRecommended,
            conversationMode = activeMode
        )
        PersistedTurnOutcome.Applied(
            session = loaded,
            turnResult = result,
            wasIdempotentReplay = false,
            newlyAchievedTitlesPt = achievedTitles,
            newlyRevokedTitlesPt = revokedTitles,
            assistantMessage = assistantMsg
        )
    }

    /**
     * Finalizes a session and awards XP idempotently using `reward_ledger`.
     * Incomplete sessions are explicitly flagged (`isIncomplete = true`) and never credit
     * unmet objectives or full completion XP/scenario badge credit.
     */
    suspend fun completeSessionIdempotently(
        sessionId: String,
        catalogScenario: Scenario,
        compiled: CompiledScenario,
        nowMs: Long = System.currentTimeMillis()
    ): CompletedSessionOutcome = db.withTransaction {
        val row = dao.getDialogueSession(sessionId)
            ?: error("Sessão '$sessionId' não encontrada.")
        val state = SessionSnapshotCodec.decodeState(row.snapshotJson)
        val report = engine.summarize(compiled, state)
        val isIncomplete = report.requiredMissionsAchieved < report.requiredMissionsTotal

        val sessionRewardKey = "session:$sessionId"
        val existingReward = dao.findRewardByKey(sessionRewardKey)
        val existingRecord = dao.findSessionRecordByUuid(sessionId)
        if (existingReward != null && existingRecord != null) {
            return@withTransaction CompletedSessionOutcome(
                record = existingRecord.toDomain(),
                xpBreakdown = XpBreakdown(
                    baseXp = existingReward.xpAwarded,
                    missionsBonusXp = 0,
                    dailyChallengeBonusXp = 0,
                    streakBonusXp = 0
                ),
                report = report,
                wasAlreadyAwarded = true
            )
        }

        val today = GamificationRules.todayKey(nowMs)
        val currentEntity = dao.getProfileOnce() ?: UserProfileEntity()
        val currentProfile = currentEntity.toDomain()

        // Guard daily challenge bonus strictly once per calendar day via reward_ledger
        val dailyBonusKey = "daily_challenge:$today"
        val eligibleForDailyBonus = row.isDailyChallenge && !isIncomplete && dao.findRewardByKey(dailyBonusKey) == null

        val nextStreak = if (report.validTurns > 0) {
            GamificationRules.calculateNextStreak(currentProfile, nowMs)
        } else {
            currentProfile.currentStreak
        }
        val nextLongest = maxOf(currentProfile.longestStreak, nextStreak)
        val todayCount = if (currentProfile.todayDate == today) {
            currentProfile.todaySessionsCount + if (!isIncomplete) 1 else 0
        } else {
            if (!isIncomplete) 1 else 0
        }

        val xpBreakdown = if (isIncomplete) {
            // Partial mission progress only — never credit full baseXp or daily challenge on incomplete exit
            XpBreakdown(
                baseXp = 0,
                missionsBonusXp = report.requiredMissionsAchieved * GamificationRules.MISSION_BONUS_XP,
                dailyChallengeBonusXp = 0,
                streakBonusXp = 0
            )
        } else {
            GamificationRules.computeXpBreakdown(
                scenario = catalogScenario,
                missionsCompleted = report.requiredMissionsAchieved,
                isDailyChallenge = eligibleForDailyBonus,
                newStreak = nextStreak
            )
        }

        val insertedSessionReward = dao.insertRewardIgnore(
            RewardLedgerEntity(
                rewardKey = sessionRewardKey,
                sessionId = sessionId,
                xpAwarded = xpBreakdown.totalXp,
                createdAtMs = nowMs
            )
        )
        if (insertedSessionReward != -1L && eligibleForDailyBonus) {
            dao.insertRewardIgnore(
                RewardLedgerEntity(
                    rewardKey = dailyBonusKey,
                    sessionId = sessionId,
                    xpAwarded = GamificationRules.DAILY_CHALLENGE_BONUS_XP,
                    createdAtMs = nowMs
                )
            )
        }

        val nextCompletedIds = if (!isIncomplete) {
            currentProfile.completedScenarioIds + catalogScenario.id
        } else {
            currentProfile.completedScenarioIds
        }
        val nextTotalSessions = currentProfile.totalSessionsCompleted + if (!isIncomplete) 1 else 0
        val phraseCount = dao.getPhraseCount()
        val nextBadges = GamificationRules.evaluateUnlockedBadges(
            existing = currentProfile.unlockedBadges,
            totalSessions = nextTotalSessions,
            currentStreak = nextStreak,
            completedScenarioIds = nextCompletedIds,
            savedPhrasesCount = phraseCount,
            catalog = ScenarioCatalog.all
        )

        val snapshot = TimeSnapshot(wallTimeMs = nowMs, monotonicMs = null)
        energyRepository.ensureWalletInitializedInCurrentTransaction(snapshot)

        val levelBefore = GamificationRules.computeLevel(currentProfile.xpTotal).level
        val nextXpTotal = currentProfile.xpTotal + xpBreakdown.totalXp
        val levelAfter = GamificationRules.computeLevel(nextXpTotal).level

        dao.upsertProfile(
            currentEntity.copy(
                xpTotal = nextXpTotal,
                currentStreak = nextStreak,
                longestStreak = nextLongest,
                lastPracticeDate = if (report.validTurns > 0) today else currentProfile.lastPracticeDate,
                todaySessionsCount = todayCount,
                todayDate = today,
                totalSessionsCompleted = nextTotalSessions,
                unlockedBadgesCsv = nextBadges.joinToString(",") { it.name },
                completedScenarioIdsCsv = nextCompletedIds.joinToString(",")
            )
        )

        val levelUpOutcome = if (levelAfter > levelBefore) {
            energyRepository.applyLevelUpInCurrentTransaction(
                levelBefore = levelBefore,
                levelAfter = levelAfter,
                idempotencyKey = "level_up:$sessionRewardKey:$levelAfter",
                reason = "session_completion_level_up",
                nowSnapshot = snapshot
            )
        } else null

        val finalSessionStatus = if (isIncomplete) SessionStatus.ABANDONED else SessionStatus.COMPLETED
        dao.updateDialogueSessionStatus(sessionId, finalSessionStatus.name, nowMs)

        val corrections = report.feedbackItems.map { fb ->
            SessionCorrection(
                userSaid = fb.sourceText,
                betterVersion = fb.suggestionEn,
                explanationPt = fb.explanationPt,
                kind = fb.kind.wire,
                ruleId = fb.ruleId
            )
        }
        val completedMissionTitles = report.missionStates
            .filter { it.status == com.falaup.dialogue.contract.MissionStatus.ACHIEVED }
            .map { it.titlePt }

        val summaryPt = buildHonestSummaryPt(report, isIncomplete)
        val encouragementPt = buildHonestEncouragementPt(report, isIncomplete)

        val entity = SessionRecordEntity(
            scenarioId = catalogScenario.id,
            scenarioTitlePt = catalogScenario.titlePt,
            category = catalogScenario.category.name,
            level = catalogScenario.level.name,
            overallScore = report.missionPerformanceScore,
            // Zero out legacy fake sub-scores for deterministic records (never displayed as fluency!)
            fluencyScore = 0,
            grammarScore = 0,
            vocabularyScore = 0,
            naturalnessScore = 0,
            xpEarned = xpBreakdown.totalXp,
            missionsCompletedCount = report.requiredMissionsAchieved,
            totalMissions = report.requiredMissionsTotal,
            turnCount = report.totalTurns,
            summaryPt = summaryPt,
            encouragementPt = encouragementPt,
            correctionsJson = encodeCorrections(corrections),
            usefulPhrasesJson = encodeUsefulPhrases(catalogScenario.recommendedPhrases),
            completedMissionTitlesJson = encodeStringList(completedMissionTitles),
            isSampleAi = false,
            createdAtMs = nowMs,
            sessionUuid = sessionId,
            engineVersion = EngineConstants.ENGINE_VERSION,
            scenarioVersion = compiled.version,
            autonomyPercent = report.autonomyPercent ?: -1,
            comprehensionPercent = report.comprehensionPercent ?: -1,
            practicedVocabJson = encodeStringList(report.practicedVocabulary),
            isIncomplete = isIncomplete,
            isLegacySimulated = false
        )
        val insertedId = dao.insertSession(entity)
        CompletedSessionOutcome(
            record = entity.copy(id = insertedId).toDomain(),
            xpBreakdown = xpBreakdown,
            report = report,
            wasAlreadyAwarded = false,
            levelUpOutcome = levelUpOutcome
        )
    }

    private suspend fun advanceReviewSchedule(
        itemKey: String,
        itemType: String,
        correct: Boolean,
        todayEpochDay: Long,
        nowMs: Long
    ) {
        val current = dao.getReviewScheduleItem(itemKey)?.let {
            ReviewScheduleItem(
                itemKey = it.itemKey,
                itemType = it.itemType,
                stage = it.stage,
                nextReviewEpochDay = it.nextReviewEpochDay,
                lastOutcome = it.lastOutcome
            )
        }
        val next = SpacedRepetition.scheduleNext(
            current = current,
            itemKey = itemKey,
            itemType = itemType,
            correct = correct,
            todayEpochDay = todayEpochDay
        )
        dao.upsertReviewScheduleItem(
            ReviewScheduleEntity(
                itemKey = next.itemKey,
                itemType = next.itemType,
                stage = next.stage,
                nextReviewEpochDay = next.nextReviewEpochDay,
                lastOutcome = next.lastOutcome,
                updatedAtMs = nowMs
            )
        )
    }

    companion object {
        private const val MILLIS_PER_DAY = 86_400_000L

        internal fun buildTurnTip(
            feedback: List<LanguageFeedback>,
            status: FeedbackAssessmentStatus
        ): TurnTip? {
            if (feedback.isNotEmpty()) {
                // Prioritize grammar tip over style tip when both occur in the same turn
                val primary = feedback.firstOrNull { it.kind == FeedbackKind.GRAMMAR } ?: feedback.first()
                val isStyle = primary.kind == FeedbackKind.STYLE
                return TurnTip(
                    severity = if (isStyle) TipSeverity.STYLE_TIP else TipSeverity.GENTLE_TIP,
                    naturalVersionEn = primary.suggestionEn,
                    explanationPt = primary.explanationPt,
                    ruleId = primary.ruleId,
                    isStyleOnly = isStyle
                )
            }
            if (status == FeedbackAssessmentStatus.NO_ISSUE_DETECTED) {
                return TurnTip(
                    severity = TipSeverity.NATURAL,
                    naturalVersionEn = "",
                    explanationPt = "Nenhum erro detectado pelas regras verificadas neste turno.",
                    isStyleOnly = false
                )
            }
            return null
        }

        private fun buildHonestSummaryPt(report: SessionReport, isIncomplete: Boolean): String {
            val statusText = if (isIncomplete) {
                "Sessão encerrada como incompleta (${report.requiredMissionsAchieved} de ${report.requiredMissionsTotal} objetivos obrigatórios cumpridos)."
            } else {
                "Você concluiu todos os ${report.requiredMissionsTotal} objetivos obrigatórios deste cenário."
            }
            val autonomyText = report.autonomyPercent?.let {
                " Autonomia nos objetivos cumpridos: $it% (${report.autonomousMissionsCount}/${report.achievedMissionsDenominator})."
            } ?: " Autonomia: indisponível (nenhum objetivo concluído)."
            val compText = report.comprehensionPercent?.let {
                " Compreensão do motor: $it% (${report.acceptedTurns}/${report.validTurns} turnos válidos)."
            } ?: ""
            return statusText + autonomyText + compText
        }

        private fun buildHonestEncouragementPt(report: SessionReport, isIncomplete: Boolean): String = when {
            isIncomplete -> "Objetivos pendentes não foram creditados. Retome quando quiser para completar o diálogo inteiro."
            report.grammarIssueCount == 0 && report.styleTipCount == 0 ->
                "Ótima condução da missão! Nenhum erro foi detectado pelas regras verificadas."
            report.grammarIssueCount == 0 ->
                "Missão concluída sem erros gramaticais detectados! Confira as dicas opcionais de estilo abaixo (não reduzem nota)."
            else ->
                "Missão concluída! Revise abaixo os ${report.grammarIssueCount} ponto(s) gramatical(is) sinalizado(s) com exemplo corrigido."
        }

        private data class DecodedMessagesPayload(
            val messages: List<ChatMessage>,
            val conversationMode: ConversationMode?
        )

        private fun encodeMessagesPayload(
            messages: List<ChatMessage>,
            conversationMode: ConversationMode?
        ): String {
            val arr = JSONArray()
            for (m in messages) {
                arr.put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("isUser", m.isUser)
                        put("textEn", m.textEn)
                        if (m.translationPt != null) put("translationPt", m.translationPt)
                        if (m.tip != null) {
                            put(
                                "tip",
                                JSONObject().apply {
                                    put("severity", m.tip.severity.name)
                                    put("naturalVersionEn", m.tip.naturalVersionEn)
                                    put("explanationPt", m.tip.explanationPt)
                                    put("ruleId", m.tip.ruleId)
                                    put("isStyleOnly", m.tip.isStyleOnly)
                                }
                            )
                        }
                        put("timestampMs", m.timestampMs)
                    }
                )
            }
            return JSONObject().apply {
                put("version", 2)
                if (conversationMode != null) put("conversationMode", conversationMode.name)
                put("messages", arr)
            }.toString()
        }

        private fun decodeMessagesPayload(raw: String): DecodedMessagesPayload = runCatching {
            val trimmed = raw.trim()
            if (trimmed.startsWith("{")) {
                val obj = JSONObject(trimmed)
                val mode = ConversationMode.fromNameOrNull(
                    obj.optString("conversationMode").takeIf { it.isNotBlank() }
                )
                val arr = obj.optJSONArray("messages") ?: JSONArray()
                DecodedMessagesPayload(decodeMessagesArray(arr), mode)
            } else {
                val arr = JSONArray(trimmed)
                DecodedMessagesPayload(decodeMessagesArray(arr), null)
            }
        }.getOrDefault(DecodedMessagesPayload(emptyList(), null))

        private fun decodeMessagesArray(arr: JSONArray): List<ChatMessage> =
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val tipObj = o.optJSONObject("tip")
                val tip = tipObj?.let {
                    TurnTip(
                        severity = runCatching { TipSeverity.valueOf(it.optString("severity", "NATURAL")) }
                            .getOrDefault(TipSeverity.NATURAL),
                        naturalVersionEn = it.optString("naturalVersionEn"),
                        explanationPt = it.optString("explanationPt"),
                        ruleId = it.optString("ruleId"),
                        isStyleOnly = it.optBoolean("isStyleOnly", false)
                    )
                }
                ChatMessage(
                    id = o.optString("id"),
                    isUser = o.optBoolean("isUser"),
                    textEn = o.optString("textEn"),
                    translationPt = o.optString("translationPt").ifBlank { null },
                    tip = tip,
                    isSampleAi = false,
                    timestampMs = o.optLong("timestampMs", 0L)
                )
            }

        private fun encodeCorrections(items: List<SessionCorrection>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("userSaid", item.userSaid)
                        put("betterVersion", item.betterVersion)
                        put("explanationPt", item.explanationPt)
                        put("kind", item.kind)
                        put("ruleId", item.ruleId)
                    }
                )
            }
            return arr.toString()
        }

        private fun decodeCorrections(raw: String): List<SessionCorrection> = runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                SessionCorrection(
                    userSaid = o.optString("userSaid"),
                    betterVersion = o.optString("betterVersion"),
                    explanationPt = o.optString("explanationPt"),
                    kind = o.optString("kind", "grammar"),
                    ruleId = o.optString("ruleId", "")
                )
            }
        }.getOrDefault(emptyList())

        private fun encodeUsefulPhrases(items: List<RecommendedPhrase>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("english", item.english)
                        put("portuguese", item.portuguese)
                        put("contextPt", item.contextPt)
                    }
                )
            }
            return arr.toString()
        }

        private fun decodeUsefulPhrases(raw: String): List<RecommendedPhrase> = runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                RecommendedPhrase(
                    english = o.optString("english"),
                    portuguese = o.optString("portuguese"),
                    contextPt = o.optString("contextPt")
                )
            }
        }.getOrDefault(emptyList())

        private fun encodeStringList(items: List<String>): String {
            val arr = JSONArray()
            items.forEach { arr.put(it) }
            return arr.toString()
        }

        private fun decodeStringList(raw: String): List<String> = runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> arr.optString(i) }
        }.getOrDefault(emptyList())

        private fun UserProfileEntity.toDomain(): UserProfile {
            val badges = unlockedBadgesCsv.split(",")
                .mapNotNull { raw -> BadgeId.entries.firstOrNull { it.name == raw.trim() } }
                .toSet()
            val completed = completedScenarioIdsCsv.split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toSet()
            return UserProfile(
                displayName = displayName,
                preferredLevel = CefrLevel.fromNameOrDefault(preferredLevel),
                dailyGoalSessions = dailyGoalSessions.coerceIn(1, 3),
                accent = VoiceAccent.fromNameOrDefault(accent),
                speechRate = speechRate.coerceIn(0.6f, 1.3f),
                autoPlayAudio = autoPlayAudio,
                themePreference = ThemePreference.fromNameOrDefault(themePreference),
                universe = AppUniverse.fromNameOrDefault(universe),
                hasChosenUniverse = hasChosenUniverse,
                xpTotal = xpTotal,
                currentStreak = currentStreak,
                longestStreak = longestStreak,
                lastPracticeDate = lastPracticeDate,
                todaySessionsCount = todaySessionsCount,
                todayDate = todayDate,
                totalSessionsCompleted = totalSessionsCompleted,
                unlockedBadges = badges,
                completedScenarioIds = completed
            )
        }

        private fun SessionRecordEntity.toDomain(): SessionSummaryRecord = SessionSummaryRecord(
            id = id,
            scenarioId = scenarioId,
            scenarioTitlePt = scenarioTitlePt,
            category = ScenarioCategory.fromNameOrDefault(category),
            level = CefrLevel.fromNameOrDefault(level),
            overallScore = overallScore,
            fluencyScore = fluencyScore,
            grammarScore = grammarScore,
            vocabularyScore = vocabularyScore,
            naturalnessScore = naturalnessScore,
            xpEarned = xpEarned,
            missionsCompletedCount = missionsCompletedCount,
            totalMissions = totalMissions,
            turnCount = turnCount,
            summaryPt = summaryPt,
            encouragementPt = encouragementPt,
            corrections = decodeCorrections(correctionsJson),
            usefulPhrases = decodeUsefulPhrases(usefulPhrasesJson),
            completedMissionTitles = decodeStringList(completedMissionTitlesJson),
            isSampleAi = isSampleAi,
            createdAtMs = createdAtMs,
            sessionUuid = sessionUuid,
            engineVersion = engineVersion,
            scenarioVersion = scenarioVersion,
            autonomyPercent = autonomyPercent.takeIf { it >= 0 },
            comprehensionPercent = comprehensionPercent.takeIf { it >= 0 },
            practicedVocabulary = decodeStringList(practicedVocabJson),
            isIncomplete = isIncomplete,
            isLegacySimulated = isLegacySimulated
        )
    }
}
