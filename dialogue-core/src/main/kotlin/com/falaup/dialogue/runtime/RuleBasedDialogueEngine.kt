package com.falaup.dialogue.runtime

import com.falaup.dialogue.content.CompiledScenario
import com.falaup.dialogue.content.IntentCategory
import com.falaup.dialogue.content.TransitionAction
import com.falaup.dialogue.content.TransitionDef
import com.falaup.dialogue.contract.DebugTrace
import com.falaup.dialogue.contract.DialogueEngine
import com.falaup.dialogue.contract.DialogueEvent
import com.falaup.dialogue.contract.EngineConstants
import com.falaup.dialogue.contract.FactEvidence
import com.falaup.dialogue.contract.FactType
import com.falaup.dialogue.contract.FactValue
import com.falaup.dialogue.contract.FeedbackAssessmentStatus
import com.falaup.dialogue.contract.FeedbackKind
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.MissionProgress
import com.falaup.dialogue.contract.MissionStatus
import com.falaup.dialogue.contract.NotEvaluatedStatus
import com.falaup.dialogue.contract.PendingClarification
import com.falaup.dialogue.contract.RenderedReply
import com.falaup.dialogue.contract.SessionReport
import com.falaup.dialogue.contract.SessionState
import com.falaup.dialogue.contract.SessionStatus
import com.falaup.dialogue.contract.SuggestedUtterance
import com.falaup.dialogue.contract.TextSpan
import com.falaup.dialogue.contract.TurnErrorCode
import com.falaup.dialogue.contract.TurnInput
import com.falaup.dialogue.contract.TurnOutcome
import com.falaup.dialogue.contract.TurnRecord
import com.falaup.dialogue.contract.TurnResult
import com.falaup.dialogue.feedback.FeedbackEngine
import com.falaup.dialogue.feedback.FeedbackRuleRegistry
import com.falaup.dialogue.language.ExtractedEntity
import com.falaup.dialogue.language.IntentAndEntityMatcher
import com.falaup.dialogue.language.IntentMatch
import com.falaup.dialogue.language.NormalizationResult
import com.falaup.dialogue.language.TextNormalizer
import kotlin.math.roundToInt

class RuleBasedDialogueEngine(
    private val feedbackRegistry: FeedbackRuleRegistry = FeedbackRuleRegistry.defaultBuiltIn(),
    private val maxFeedbackPerTurn: Int = 2
) : DialogueEngine {

    override fun start(
        scenario: CompiledScenario,
        seed: Long,
        sessionId: String
    ): TurnResult {
        val initialMissions = scenario.missions.map { m ->
            MissionProgress(
                id = m.id,
                titlePt = m.titlePt,
                required = m.required,
                status = MissionStatus.PENDING,
                evidenceTurnId = null,
                autonomous = false
            )
        }
        val composed = ResponseComposer.compose(
            scenario = scenario,
            replyGroupId = scenario.openingReply,
            facts = emptyMap(),
            nodeId = scenario.initialNode,
            intentId = null,
            rngState = seed,
            recentReplyIds = emptyList()
        )
        val initialState = SessionState(
            sessionId = sessionId,
            scenarioId = scenario.id,
            scenarioVersion = scenario.version,
            engineVersion = EngineConstants.ENGINE_VERSION,
            seed = seed,
            rngState = composed.nextRngState,
            nodeId = scenario.initialNode,
            facts = emptyMap(),
            factEvidence = emptyMap(),
            pendingClarification = null,
            missionStates = initialMissions,
            turns = emptyList(),
            feedbackHistory = emptyList(),
            recentReplyIds = composed.nextRecentReplyIds,
            consecutiveFailures = 0,
            status = SessionStatus.ACTIVE,
            processedTurnInputs = emptyMap(),
            practicedVocabulary = emptyList()
        )
        val openingEvent = DialogueEvent.ReplyRendered(
            replyGroupId = composed.reply.replyGroupId,
            variantId = composed.reply.variantId,
            turnId = "opening"
        )
        val startNode = scenario.nodes[scenario.initialNode]
        return TurnResult(
            state = initialState,
            outcome = TurnOutcome.ACCEPTED,
            replies = listOf(composed.reply),
            feedback = emptyList(),
            feedbackStatus = FeedbackAssessmentStatus.NOT_ASSESSED,
            events = listOf(openingEvent),
            suggestions = startNode?.suggestions.orEmpty(),
            debugTrace = DebugTrace(
                input = "<start>",
                nodeBefore = scenario.initialNode,
                clauses = emptyList(),
                candidates = emptyList(),
                extractedEntities = emptyList(),
                transitionIds = emptyList(),
                factDiffs = emptyList(),
                missionDiffs = emptyList(),
                nodeAfter = scenario.initialNode,
                responseIds = listOf(composed.reply.compositeId),
                feedbackSummary = "abertura da sessão"
            )
        )
    }

    override fun turn(
        scenario: CompiledScenario,
        state: SessionState,
        input: TurnInput
    ): TurnResult {
        // Guard scenario version pinning (Section 11.1)
        if (state.scenarioId != scenario.id || state.scenarioVersion != scenario.version) {
            return invalidResult(
                state = state,
                input = input.text,
                code = TurnErrorCode.SCENARIO_VERSION_MISMATCH,
                messagePt = "Versão do cenário incompatível com a sessão ativa (${state.scenarioId} v${state.scenarioVersion})."
            )
        }

        // Guard idempotency conflict if same turnId is re-sent with divergent text
        val previousInput = state.processedTurnInputs[input.turnId]
        if (previousInput != null && previousInput != input.text) {
            return invalidResult(
                state = state,
                input = input.text,
                code = TurnErrorCode.DUPLICATE_TURN_ID_CONFLICT,
                messagePt = "Identificador de turno '${input.turnId}' já utilizado com outra entrada."
            )
        }

        // Guard already-finished sessions
        if (state.status == SessionStatus.COMPLETED) {
            val doneReply = RenderedReply(
                replyGroupId = "system_finished",
                variantId = "done",
                textEn = "This conversation is already finished! You can review your session summary.",
                textPt = "Esta conversa já foi concluída! Você pode ver o resumo da sua sessão."
            )
            return TurnResult(
                state = state,
                outcome = TurnOutcome.ALREADY_FINISHED,
                replies = listOf(doneReply),
                feedback = emptyList(),
                feedbackStatus = FeedbackAssessmentStatus.NOT_ASSESSED,
                events = emptyList(),
                suggestions = emptyList(),
                debugTrace = DebugTrace(
                    input = input.text,
                    nodeBefore = state.nodeId,
                    clauses = emptyList(),
                    candidates = emptyList(),
                    extractedEntities = emptyList(),
                    transitionIds = emptyList(),
                    factDiffs = emptyList(),
                    missionDiffs = emptyList(),
                    nodeAfter = state.nodeId,
                    responseIds = listOf(doneReply.compositeId),
                    feedbackSummary = "sessão já encerrada"
                )
            )
        }

        // 1. Validate & normalize input (no silent truncation!)
        val normResult = TextNormalizer.normalizeAndValidate(
            rawText = input.text,
            maxChars = scenario.limits.maxInputChars,
            maxSentences = scenario.limits.maxSentencesPerTurn
        )
        if (normResult is NormalizationResult.Invalid) {
            return invalidResult(state, input.text, normResult.errorCode, normResult.messagePt)
        }
        val normalized = (normResult as NormalizationResult.Valid).normalized

        // 2. Determine node-compatible intents before matching
        val compatibleIntentIds = findNodeCompatibleIntents(scenario, state.nodeId, state.facts)

        // 3. Interpret clauses, extract entities, handle negations/corrections & ordinal scores
        val interp = IntentAndEntityMatcher.interpret(
            scenario = scenario,
            normalized = normalized,
            currentNodeId = state.nodeId,
            compatibleIntentIds = compatibleIntentIds
        )

        val events = ArrayList<DialogueEvent>()
        val transitionIds = ArrayList<String>()
        val factDiffs = ArrayList<String>()
        val missionDiffs = ArrayList<String>()

        // 4. Handle ambiguity or unrecognized/out-of-domain input WITHOUT mutating facts or missions
        if (interp.ambiguousBetween.isNotEmpty() || interp.acceptedIntents.isEmpty()) {
            return buildClarificationTurn(
                scenario = scenario,
                state = state,
                input = input,
                clauses = normalized.clauses.map { it.rawText },
                interp = interp,
                reason = when {
                    interp.ambiguousBetween.isNotEmpty() ->
                        "ambiguous_intents:${interp.ambiguousBetween.joinToString(",")}"
                    interp.missingRequiredEntities.isNotEmpty() ->
                        "missing_entity:${interp.missingRequiredEntities.joinToString(",")}"
                    else -> "out_of_coverage"
                },
                outcome = if (interp.ambiguousBetween.isNotEmpty() || interp.missingRequiredEntities.isNotEmpty()) {
                    TurnOutcome.CLARIFICATION
                } else {
                    TurnOutcome.UNSUPPORTED
                }
            )
        }

        // 5. Execute transitions on a defensive COPY of facts/node/evidence
        val workingFacts = LinkedHashMap(state.facts)
        val workingEvidence = LinkedHashMap(state.factEvidence)
        var workingNode = state.nodeId
        var workingRng = state.rngState
        var workingRecent = state.recentReplyIds
        val renderedReplies = ArrayList<RenderedReply>()
        var explicitClarification: PendingClarification? = null
        var finishRequested = false
        var anyTransitionApplied = false
        val appliedIntentIds = ArrayList<String>()
        var greetingOnly = interp.acceptedIntents.all { it.category == IntentCategory.GREETING }

        for (match in interp.acceptedIntents) {
            // If turn has both greeting + primary intent ("Hi, I'd like a latte"), execute primary without letting greeting block it
            if (match.category == IntentCategory.GREETING && !greetingOnly) {
                events.add(DialogueEvent.IntentRecognized(match.intentId, match.score, input.turnId))
                appliedIntentIds.add(match.intentId)
                continue
            }

            val eligible = findEligibleTransitions(
                scenario = scenario,
                nodeId = workingNode,
                intentId = match.intentId,
                facts = workingFacts,
                entities = match.entities.keys
            )

            if (eligible.isEmpty()) {
                continue
            }

            // Detect unresolvable runtime priority tie between incompatible transitions
            if (eligible.size >= 2) {
                val top = eligible[0]
                val second = eligible[1]
                val topSpec = top.whenPredicate?.specificity() ?: 0
                val secSpec = second.whenPredicate?.specificity() ?: 0
                if (top.priority == second.priority && topSpec == secSpec &&
                    (top.next != second.next || top.actions != second.actions)
                ) {
                    return buildClarificationTurn(
                        scenario = scenario,
                        state = state,
                        input = input,
                        clauses = normalized.clauses.map { it.rawText },
                        interp = interp,
                        reason = "conflicting_transitions:${top.id},${second.id}",
                        outcome = TurnOutcome.CLARIFICATION
                    )
                }
            }

            val chosen = eligible.first()
            events.add(DialogueEvent.IntentRecognized(match.intentId, match.score, input.turnId))
            appliedIntentIds.add(match.intentId)
            transitionIds.add(chosen.id)
            anyTransitionApplied = true

            // Execute actions atomically on working copy
            val execOk = applyTransitionActions(
                scenario = scenario,
                transition = chosen,
                match = match,
                input = input,
                workingFacts = workingFacts,
                workingEvidence = workingEvidence,
                factDiffs = factDiffs,
                events = events,
                onNodeChange = { nextNode -> workingNode = nextNode },
                onClarify = { clar -> explicitClarification = clar },
                onRenderReply = { groupId ->
                    val comp = ResponseComposer.compose(
                        scenario = scenario,
                        replyGroupId = groupId,
                        facts = workingFacts,
                        nodeId = workingNode,
                        intentId = match.intentId,
                        rngState = workingRng,
                        recentReplyIds = workingRecent
                    )
                    renderedReplies.add(comp.reply)
                    workingRng = comp.nextRngState
                    workingRecent = comp.nextRecentReplyIds
                    events.add(DialogueEvent.ReplyRendered(comp.reply.replyGroupId, comp.reply.variantId, input.turnId))
                },
                onFinish = { finishRequested = true }
            )
            if (!execOk) {
                // Rollback: invalid fact operation encountered; never commit partial copy!
                return buildClarificationTurn(
                    scenario = scenario,
                    state = state,
                    input = input,
                    clauses = normalized.clauses.map { it.rawText },
                    interp = interp,
                    reason = "invalid_fact_value",
                    outcome = TurnOutcome.CLARIFICATION
                )
            }

            // Transition destination resolution
            val nodeBeforeDest = workingNode
            when (chosen.next) {
                CompiledScenario.RESERVED_NEXT_MISSING -> {
                    workingNode = resolveNextMissingNode(scenario, workingFacts) ?: workingNode
                }

                CompiledScenario.RESERVED_STAY -> Unit
                else -> {
                    if (chosen.next in scenario.nodes) {
                        workingNode = chosen.next
                    }
                }
            }

            // Optional transition-specific reply (e.g., lateral answer like price or acknowledgement)
            if (chosen.replyGroupId != null) {
                val comp = ResponseComposer.compose(
                    scenario = scenario,
                    replyGroupId = chosen.replyGroupId,
                    facts = workingFacts,
                    nodeId = workingNode,
                    intentId = match.intentId,
                    rngState = workingRng,
                    recentReplyIds = workingRecent
                )
                renderedReplies.add(comp.reply)
                workingRng = comp.nextRngState
                workingRecent = comp.nextRecentReplyIds
                events.add(DialogueEvent.ReplyRendered(comp.reply.replyGroupId, comp.reply.variantId, input.turnId))
            }

            // If this transition explicitly requests keeping prompt after lateral answer, defer prompt render
            if (chosen.next == CompiledScenario.RESERVED_STAY && chosen.replyGroupId != null && chosen.alsoPromptCurrentNode) {
                val promptKey = scenario.nodes[nodeBeforeDest]?.prompt
                if (promptKey != null) {
                    val comp = ResponseComposer.compose(
                        scenario = scenario,
                        replyGroupId = promptKey,
                        facts = workingFacts,
                        nodeId = workingNode,
                        intentId = match.intentId,
                        rngState = workingRng,
                        recentReplyIds = workingRecent
                    )
                    renderedReplies.add(comp.reply)
                    workingRng = comp.nextRngState
                    workingRecent = comp.nextRecentReplyIds
                    events.add(DialogueEvent.ReplyRendered(comp.reply.replyGroupId, comp.reply.variantId, input.turnId))
                }
            }
        }

        // If recognized intent was valid in scenario globally (e.g. "yes" on first node `ask_order`)
        // but NO transition was eligible from the current node -> do NOT advance or finish!
        if (!anyTransitionApplied) {
            return buildClarificationTurn(
                scenario = scenario,
                state = state,
                input = input,
                clauses = normalized.clauses.map { it.rawText },
                interp = interp,
                reason = "intent_not_allowed_in_node:${state.nodeId}",
                outcome = TurnOutcome.CLARIFICATION
            )
        }

        // Guarded auto-transitions (Section 6.3 step 6)
        var autoSteps = 0
        while (autoSteps < scenario.limits.maxAutoTransitionsPerTurn) {
            val autoTrans = scenario.transitions
                .filter { t ->
                    t.auto &&
                        (CompiledScenario.WILDCARD_FROM in t.fromNodes || workingNode in t.fromNodes) &&
                        (t.whenPredicate == null || PredicateEvaluator.evaluate(t.whenPredicate, workingFacts, emptySet(), null, workingNode))
                }
                .sortedWith(
                    compareByDescending<TransitionDef> { it.priority }
                        .thenByDescending { it.whenPredicate?.specificity() ?: 0 }
                )
                .firstOrNull() ?: break

            autoSteps++
            transitionIds.add("${autoTrans.id}[auto]")
            when (autoTrans.next) {
                CompiledScenario.RESERVED_NEXT_MISSING -> {
                    val resolved = resolveNextMissingNode(scenario, workingFacts)
                    if (resolved == null || resolved == workingNode) break
                    workingNode = resolved
                }

                CompiledScenario.RESERVED_STAY -> break
                else -> {
                    if (autoTrans.next == workingNode || autoTrans.next !in scenario.nodes) break
                    workingNode = autoTrans.next
                }
            }
        }

        // 6. Recalculate ALL missions and detect achievements AND revocations!
        val isAutonomousTurn = !input.usedGuidedReference &&
            input.source != InputSource.SUGGESTED &&
            input.source != InputSource.GUIDED_SPOKEN
        val nextMissions = scenario.missions.mapIndexed { idx, mDef ->
            val prev = state.missionStates.getOrNull(idx)
            val satisfied = PredicateEvaluator.evaluate(
                predicate = mDef.whenPredicate,
                facts = workingFacts,
                entities = interp.activeEntities.keys,
                intentId = appliedIntentIds.firstOrNull(),
                nodeId = workingNode
            )
            when {
                satisfied && prev?.status != MissionStatus.ACHIEVED -> {
                    events.add(DialogueEvent.MissionAchieved(mDef.id, mDef.titlePt, isAutonomousTurn, input.turnId))
                    missionDiffs.add("${mDef.id}: ${prev?.status ?: MissionStatus.PENDING} -> ACHIEVED")
                    MissionProgress(
                        id = mDef.id,
                        titlePt = mDef.titlePt,
                        required = mDef.required,
                        status = MissionStatus.ACHIEVED,
                        evidenceTurnId = input.turnId,
                        autonomous = isAutonomousTurn
                    )
                }

                !satisfied && prev?.status == MissionStatus.ACHIEVED -> {
                    events.add(DialogueEvent.MissionRevoked(mDef.id, mDef.titlePt, input.turnId))
                    missionDiffs.add("${mDef.id}: ACHIEVED -> REVOKED")
                    MissionProgress(
                        id = mDef.id,
                        titlePt = mDef.titlePt,
                        required = mDef.required,
                        status = MissionStatus.REVOKED,
                        evidenceTurnId = null,
                        autonomous = false
                    )
                }

                else -> prev ?: MissionProgress(mDef.id, mDef.titlePt, mDef.required, MissionStatus.PENDING)
            }
        }

        // 7. Enforce terminal invariant: session finishes ONLY if ALL required missions are ACHIEVED!
        val allRequiredAchieved = nextMissions.filter { it.required }.all { it.status == MissionStatus.ACHIEVED }
        val targetNodeDef = scenario.nodes[workingNode]
        val shouldFinish = (targetNodeDef?.terminal == true || finishRequested) && allRequiredAchieved
        if ((targetNodeDef?.terminal == true || finishRequested) && !allRequiredAchieved) {
            // Never falsely finish if a required objective is still missing!
            workingNode = resolveNextMissingNode(scenario, workingFacts) ?: state.nodeId
        }

        // 8. Compose node prompt reply if none rendered yet (or if a greeting/change transitioned to a new node without prompt)
        val hasPrimaryTransitionWithNodePrompt = interp.acceptedIntents.any { it.category == IntentCategory.NORMAL || it.category == IntentCategory.CORRECTION || it.category == IntentCategory.CANCEL }
        val finalNodeDef = scenario.nodes[workingNode]
        if (renderedReplies.isEmpty()) {
            val promptGroup = finalNodeDef?.prompt ?: scenario.fallbackReply
            val comp = ResponseComposer.compose(
                scenario = scenario,
                replyGroupId = promptGroup,
                facts = workingFacts,
                nodeId = workingNode,
                intentId = appliedIntentIds.firstOrNull(),
                rngState = workingRng,
                recentReplyIds = workingRecent
            )
            renderedReplies.add(comp.reply)
            workingRng = comp.nextRngState
            workingRecent = comp.nextRecentReplyIds
            events.add(DialogueEvent.ReplyRendered(comp.reply.replyGroupId, comp.reply.variantId, input.turnId))
        } else if (hasPrimaryTransitionWithNodePrompt && finalNodeDef != null &&
            renderedReplies.none { it.replyGroupId == finalNodeDef.prompt } &&
            shouldFinish
        ) {
            val comp = ResponseComposer.compose(
                scenario = scenario,
                replyGroupId = finalNodeDef.prompt,
                facts = workingFacts,
                nodeId = workingNode,
                intentId = appliedIntentIds.firstOrNull(),
                rngState = workingRng,
                recentReplyIds = workingRecent
            )
            renderedReplies.add(comp.reply)
            workingRng = comp.nextRngState
            workingRecent = comp.nextRecentReplyIds
            events.add(DialogueEvent.ReplyRendered(comp.reply.replyGroupId, comp.reply.variantId, input.turnId))
        }

        // 9. Evaluate reviewed linguistic feedback on UNMODIFIED raw user text
        val fbEval = FeedbackEngine.evaluate(
            rawText = input.text,
            activeRuleIds = scenario.feedbackRuleIds,
            registry = feedbackRegistry,
            turnRecognized = true,
            turnId = input.turnId,
            maxPerTurn = maxFeedbackPerTurn
        )
        fbEval.allItems.forEach { fb ->
            events.add(DialogueEvent.FeedbackDetected(fb.ruleId, fb.kind, input.turnId))
        }

        val outcome = if (shouldFinish) TurnOutcome.FINISHED else TurnOutcome.ACCEPTED
        val nextStatus = if (shouldFinish) SessionStatus.COMPLETED else SessionStatus.ACTIVE
        if (shouldFinish) {
            val req = nextMissions.filter { it.required }
            events.add(
                DialogueEvent.SessionFinished(
                    requiredAchieved = req.count { it.status == MissionStatus.ACHIEVED },
                    requiredTotal = req.size,
                    turnId = input.turnId
                )
            )
        }

        val turnRecord = TurnRecord(
            sequence = state.turns.size + 1,
            turnId = input.turnId,
            inputText = input.text,
            source = input.source,
            outcome = outcome,
            recognizedIntents = appliedIntentIds,
            nodeBefore = state.nodeId,
            nodeAfter = workingNode,
            replyIds = renderedReplies.map { it.compositeId },
            feedbackRuleIds = fbEval.allItems.map { it.ruleId },
            practicedTerms = interp.practicedTerms
        )

        val nextVocab = (state.practicedVocabulary + interp.practicedTerms).distinct()
        val nextState = state.copy(
            rngState = workingRng,
            nodeId = workingNode,
            facts = workingFacts.toMap(),
            factEvidence = workingEvidence.toMap(),
            pendingClarification = explicitClarification,
            missionStates = nextMissions,
            turns = state.turns + turnRecord,
            feedbackHistory = state.feedbackHistory + fbEval.allItems,
            recentReplyIds = workingRecent,
            consecutiveFailures = 0, // Reset on comprehension (Section 6.5)
            status = nextStatus,
            processedTurnInputs = state.processedTurnInputs + (input.turnId to input.text),
            practicedVocabulary = nextVocab
        )

        val feedbackSummary = when (fbEval.status) {
            FeedbackAssessmentStatus.ISSUES_FOUND -> fbEval.allItems.joinToString(", ") { "${it.ruleId} (${it.kind.wire})" }
            FeedbackAssessmentStatus.NO_ISSUE_DETECTED -> "nenhum problema detectado"
            FeedbackAssessmentStatus.NOT_ASSESSED -> "não avaliado"
        }

        return TurnResult(
            state = nextState,
            outcome = outcome,
            replies = renderedReplies,
            feedback = fbEval.prioritizedTurnItems,
            feedbackStatus = fbEval.status,
            events = events,
            suggestions = if (shouldFinish) emptyList() else finalNodeDef?.suggestions.orEmpty(),
            debugTrace = DebugTrace(
                input = input.text,
                nodeBefore = state.nodeId,
                clauses = normalized.clauses.map { it.rawText },
                candidates = interp.candidateDebug,
                extractedEntities = interp.allEntityDebug,
                transitionIds = transitionIds,
                factDiffs = factDiffs,
                missionDiffs = missionDiffs,
                nodeAfter = workingNode,
                responseIds = renderedReplies.map { it.compositeId },
                feedbackSummary = feedbackSummary
            )
        )
    }

    override fun summarize(
        scenario: CompiledScenario,
        state: SessionState
    ): SessionReport {
        val required = state.missionStates.filter { it.required }
        val optional = state.missionStates.filter { !it.required }
        val reqAchieved = required.count { it.status == MissionStatus.ACHIEVED }
        val reqTotal = required.size
        val optAchieved = optional.count { it.status == MissionStatus.ACHIEVED }
        val optTotal = optional.size

        // Mission performance 0..100 based strictly on required objective attainment (Section 8.3)
        val missionPerformance = if (reqTotal > 0) {
            ((reqAchieved.toDouble() / reqTotal.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else 0

        val allAchieved = state.missionStates.filter { it.status == MissionStatus.ACHIEVED }
        val autonomousAchieved = allAchieved.count { it.autonomous }
        val autonomyPercent = if (allAchieved.isNotEmpty()) {
            ((autonomousAchieved.toDouble() / allAchieved.size.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else null

        val validTurns = state.turns.filter {
            it.outcome != TurnOutcome.INVALID_INPUT && it.outcome != TurnOutcome.ALREADY_FINISHED
        }
        val acceptedTurns = validTurns.count {
            it.outcome == TurnOutcome.ACCEPTED || it.outcome == TurnOutcome.FINISHED
        }
        val comprehensionPercent = if (validTurns.isNotEmpty()) {
            ((acceptedTurns.toDouble() / validTurns.size.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else null

        val grammarCount = state.feedbackHistory.count { it.kind == FeedbackKind.GRAMMAR }
        val styleCount = state.feedbackHistory.count { it.kind == FeedbackKind.STYLE }
        val overallFbStatus = when {
            state.feedbackHistory.isNotEmpty() -> FeedbackAssessmentStatus.ISSUES_FOUND
            acceptedTurns > 0 -> FeedbackAssessmentStatus.NO_ISSUE_DETECTED
            else -> FeedbackAssessmentStatus.NOT_ASSESSED
        }

        return SessionReport(
            scenarioId = scenario.id,
            scenarioVersion = scenario.version,
            engineVersion = state.engineVersion,
            status = state.status,
            requiredMissionsAchieved = reqAchieved,
            requiredMissionsTotal = reqTotal,
            optionalMissionsAchieved = optAchieved,
            optionalMissionsTotal = optTotal,
            missionStates = state.missionStates,
            missionPerformanceScore = missionPerformance,
            autonomyPercent = autonomyPercent,
            autonomousMissionsCount = autonomousAchieved,
            achievedMissionsDenominator = allAchieved.size,
            comprehensionPercent = comprehensionPercent,
            acceptedTurns = acceptedTurns,
            validTurns = validTurns.size,
            totalTurns = state.turns.size,
            feedbackItems = state.feedbackHistory,
            feedbackStatus = overallFbStatus,
            grammarIssueCount = grammarCount,
            styleTipCount = styleCount,
            practicedVocabulary = state.practicedVocabulary,
            pronunciationStatus = NotEvaluatedStatus.NOT_EVALUATED,
            oralFluencyStatus = NotEvaluatedStatus.NOT_EVALUATED,
            isDeterministicEngine = true
        )
    }

    private fun buildClarificationTurn(
        scenario: CompiledScenario,
        state: SessionState,
        input: TurnInput,
        clauses: List<String>,
        interp: com.falaup.dialogue.language.InterpretationResult,
        reason: String,
        outcome: TurnOutcome
    ): TurnResult {
        val nextFailures = state.consecutiveFailures + 1
        val currentNode = scenario.nodes[state.nodeId]
        val promptKey = currentNode?.clarifyPrompt ?: scenario.fallbackReply

        val comp = ResponseComposer.compose(
            scenario = scenario,
            replyGroupId = promptKey,
            facts = state.facts,
            nodeId = state.nodeId,
            intentId = null,
            rngState = state.rngState,
            recentReplyIds = state.recentReplyIds
        )

        // Escalating guidance policy (Section 6.5):
        // 1st failure: specific clarification
        // 2nd failure: highlight 2-3 valid phrases
        // 3rd+ failure: guided mode recommended + option to end incomplete without crediting unmet objectives
        val suggestions = currentNode?.suggestions.orEmpty().take(3)
        val guidedRecommended = nextFailures >= 3
        val escalatedReply = when {
            nextFailures == 2 && suggestions.isNotEmpty() -> {
                val examples = suggestions.take(2).joinToString("\" / \"") { it.textEn }
                comp.reply.copy(
                    textEn = "${comp.reply.textEn} For example, you can say: \"$examples\".",
                    textPt = "${comp.reply.textPt} Por exemplo, você pode tentar: \"$examples\"."
                )
            }

            nextFailures >= 3 -> comp.reply.copy(
                textEn = "${comp.reply.textEn} You can pick one of the suggested phrases below or tap Evaluate to finish as incomplete.",
                textPt = "${comp.reply.textPt} Você pode escolher uma das frases sugeridas abaixo ou encerrar agora como tentativa incompleta (sem contabilizar objetivos não cumpridos)."
            )

            else -> comp.reply
        }

        // Still run reviewed high-precision feedback rules (e.g., "I am agree." -> `grammar.agree_be`!)
        // without advancing objectives!
        val fbEval = FeedbackEngine.evaluate(
            rawText = input.text,
            activeRuleIds = scenario.feedbackRuleIds,
            registry = feedbackRegistry,
            turnRecognized = false,
            turnId = input.turnId,
            maxPerTurn = maxFeedbackPerTurn
        )

        val events = ArrayList<DialogueEvent>()
        events.add(DialogueEvent.ClarificationRequested(reason, state.nodeId, nextFailures, input.turnId))
        events.add(DialogueEvent.ReplyRendered(escalatedReply.replyGroupId, escalatedReply.variantId, input.turnId))
        fbEval.allItems.forEach { fb ->
            events.add(DialogueEvent.FeedbackDetected(fb.ruleId, fb.kind, input.turnId))
        }

        val pending = PendingClarification(
            reason = reason,
            nodeId = state.nodeId,
            promptKey = promptKey,
            candidateIntents = interp.ambiguousBetween,
            missingEntities = interp.missingRequiredEntities
        )
        val turnRecord = TurnRecord(
            sequence = state.turns.size + 1,
            turnId = input.turnId,
            inputText = input.text,
            source = input.source,
            outcome = outcome,
            recognizedIntents = emptyList(),
            nodeBefore = state.nodeId,
            nodeAfter = state.nodeId,
            replyIds = listOf(escalatedReply.compositeId),
            feedbackRuleIds = fbEval.allItems.map { it.ruleId },
            practicedTerms = emptyList()
        )
        val nextState = state.copy(
            rngState = comp.nextRngState,
            pendingClarification = pending,
            turns = state.turns + turnRecord,
            feedbackHistory = state.feedbackHistory + fbEval.allItems,
            recentReplyIds = comp.nextRecentReplyIds,
            consecutiveFailures = nextFailures,
            processedTurnInputs = state.processedTurnInputs + (input.turnId to input.text)
        )
        val fbSummary = when (fbEval.status) {
            FeedbackAssessmentStatus.ISSUES_FOUND -> fbEval.allItems.joinToString(", ") { "${it.ruleId} (${it.kind.wire})" }
            else -> "não avaliado (entrada não reconhecida)"
        }
        return TurnResult(
            state = nextState,
            outcome = outcome,
            replies = listOf(escalatedReply),
            feedback = fbEval.prioritizedTurnItems,
            feedbackStatus = fbEval.status,
            events = events,
            suggestions = suggestions,
            debugTrace = DebugTrace(
                input = input.text,
                nodeBefore = state.nodeId,
                clauses = clauses,
                candidates = interp.candidateDebug,
                extractedEntities = interp.allEntityDebug,
                transitionIds = emptyList(),
                factDiffs = emptyList(),
                missionDiffs = emptyList(),
                nodeAfter = state.nodeId,
                responseIds = listOf(escalatedReply.compositeId),
                feedbackSummary = fbSummary
            ),
            guidedModeRecommended = guidedRecommended
        )
    }

    private fun invalidResult(
        state: SessionState,
        input: String,
        code: TurnErrorCode,
        messagePt: String
    ): TurnResult {
        return TurnResult(
            state = state, // Zero state mutation on invalid input!
            outcome = TurnOutcome.INVALID_INPUT,
            replies = emptyList(),
            feedback = emptyList(),
            feedbackStatus = FeedbackAssessmentStatus.NOT_ASSESSED,
            events = emptyList(),
            suggestions = emptyList(),
            debugTrace = DebugTrace(
                input = input.take(120),
                nodeBefore = state.nodeId,
                clauses = emptyList(),
                candidates = emptyList(),
                extractedEntities = emptyList(),
                transitionIds = emptyList(),
                factDiffs = emptyList(),
                missionDiffs = emptyList(),
                nodeAfter = state.nodeId,
                responseIds = emptyList(),
                feedbackSummary = "entrada inválida: $code"
            ),
            errorCode = code,
            errorMessagePt = messagePt
        )
    }

    private fun findNodeCompatibleIntents(
        scenario: CompiledScenario,
        nodeId: String,
        facts: Map<String, FactValue>
    ): Set<String> {
        val ids = LinkedHashSet<String>()
        for (t in scenario.transitions) {
            if (t.auto || t.intentId == null) continue
            if (CompiledScenario.WILDCARD_FROM !in t.fromNodes && nodeId !in t.fromNodes) continue
            if (t.whenPredicate == null || PredicateEvaluator.evaluate(t.whenPredicate, facts, emptySet(), t.intentId, nodeId)) {
                ids.add(t.intentId)
            }
        }
        return ids
    }

    private fun findEligibleTransitions(
        scenario: CompiledScenario,
        nodeId: String,
        intentId: String,
        facts: Map<String, FactValue>,
        entities: Set<String>
    ): List<TransitionDef> {
        return scenario.transitions.filter { t ->
            !t.auto &&
                t.intentId == intentId &&
                (CompiledScenario.WILDCARD_FROM in t.fromNodes || nodeId in t.fromNodes) &&
                (t.whenPredicate == null || PredicateEvaluator.evaluate(t.whenPredicate, facts, entities, intentId, nodeId))
        }.sortedWith(
            compareByDescending<TransitionDef> { it.priority }
                .thenByDescending { it.whenPredicate?.specificity() ?: 0 }
                .thenBy { it.id }
        )
    }

    private fun applyTransitionActions(
        scenario: CompiledScenario,
        transition: TransitionDef,
        match: IntentMatch,
        input: TurnInput,
        workingFacts: MutableMap<String, FactValue>,
        workingEvidence: MutableMap<String, FactEvidence>,
        factDiffs: MutableList<String>,
        events: MutableList<DialogueEvent>,
        onNodeChange: (String) -> Unit,
        onClarify: (PendingClarification) -> Unit,
        onRenderReply: (String) -> Unit,
        onFinish: () -> Unit
    ): Boolean {
        for (action in transition.actions) {
            when (action) {
                is TransitionAction.SetFactLiteral -> {
                    val def = scenario.facts[action.key] ?: return false
                    if (!def.isCompatible(action.value)) return false
                    val prev = workingFacts[action.key]
                    workingFacts[action.key] = action.value
                    workingEvidence[action.key] = FactEvidence(
                        turnId = input.turnId,
                        sourceText = input.text.take(120),
                        span = TextSpan(0, input.text.length),
                        source = input.source
                    )
                    if (prev != action.value) {
                        factDiffs.add("${action.key} ${prev?.displayRaw() ?: "∅"} -> ${action.value.displayRaw()}")
                        events.add(DialogueEvent.FactSet(action.key, prev, action.value, input.turnId))
                    }
                }

                is TransitionAction.SetFactFromEntity -> {
                    val def = scenario.facts[action.key] ?: return false
                    val extracted = match.entities[action.entity]
                    if (extracted == null) {
                        if (action.optional) continue else return false
                    }
                    val typed = convertEntityToFactValue(def.type, extracted, def.currency) ?: return false
                    if (!def.isCompatible(typed)) return false
                    val prev = workingFacts[action.key]
                    workingFacts[action.key] = typed
                    workingEvidence[action.key] = FactEvidence(
                        turnId = input.turnId,
                        sourceText = extracted.evidenceText,
                        span = extracted.span,
                        source = input.source
                    )
                    if (prev != typed) {
                        factDiffs.add("${action.key} ${prev?.displayRaw() ?: "∅"} -> ${typed.displayRaw()}")
                        events.add(DialogueEvent.FactSet(action.key, prev, typed, input.turnId))
                    }
                }

                is TransitionAction.ClearFact -> {
                    val prev = workingFacts.remove(action.key)
                    workingEvidence.remove(action.key)
                    if (prev != null) {
                        factDiffs.add("${action.key} ${prev.displayRaw()} -> ∅")
                        events.add(DialogueEvent.FactRemoved(action.key, prev, input.turnId))
                    }
                }

                is TransitionAction.SetNode -> {
                    if (action.nodeId in scenario.nodes) onNodeChange(action.nodeId)
                }

                is TransitionAction.SelectNextMissing -> {
                    resolveNextMissingNode(scenario, workingFacts)?.let(onNodeChange)
                }

                is TransitionAction.RequestClarification -> {
                    onClarify(
                        PendingClarification(
                            reason = action.reason,
                            nodeId = transition.fromNodes.firstOrNull().orEmpty(),
                            promptKey = action.promptKey
                        )
                    )
                }

                is TransitionAction.RenderReply -> onRenderReply(action.replyGroupId)
                is TransitionAction.Finish -> onFinish()
            }
        }
        return true
    }

    private fun convertEntityToFactValue(
        type: FactType,
        extracted: ExtractedEntity,
        currency: String
    ): FactValue? = when (type) {
        FactType.ENUM -> FactValue.EnumVal(extracted.canonicalValue)
        FactType.BOOLEAN -> when (extracted.canonicalValue.lowercase()) {
            "true", "yes" -> FactValue.BoolVal(true)
            "false", "no" -> FactValue.BoolVal(false)
            else -> null
        }

        FactType.INTEGER -> extracted.canonicalValue.toLongOrNull()?.let { FactValue.IntVal(it) }
        FactType.MONEY_MINOR_UNITS -> extracted.canonicalValue.toLongOrNull()?.let { FactValue.MoneyMinorVal(it, currency) }
        FactType.SHORT_TEXT -> FactValue.ShortTextVal(extracted.canonicalValue.take(80))
    }

    private fun resolveNextMissingNode(
        scenario: CompiledScenario,
        facts: Map<String, FactValue>
    ): String? {
        for (entry in scenario.nextMissing) {
            if (!facts.containsKey(entry.factKey)) {
                return entry.nodeId
            }
        }
        return scenario.whenAllPresent
    }
}
