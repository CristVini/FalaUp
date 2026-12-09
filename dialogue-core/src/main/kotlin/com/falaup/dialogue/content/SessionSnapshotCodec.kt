package com.falaup.dialogue.content

import com.falaup.dialogue.contract.DialogueEvent
import com.falaup.dialogue.contract.FactEvidence
import com.falaup.dialogue.contract.FactValue
import com.falaup.dialogue.contract.FeedbackKind
import com.falaup.dialogue.contract.FeedbackSeverity
import com.falaup.dialogue.contract.InputSource
import com.falaup.dialogue.contract.LanguageFeedback
import com.falaup.dialogue.contract.MissionProgress
import com.falaup.dialogue.contract.MissionStatus
import com.falaup.dialogue.contract.PendingClarification
import com.falaup.dialogue.contract.SessionState
import com.falaup.dialogue.contract.SessionStatus
import com.falaup.dialogue.contract.TextSpan
import com.falaup.dialogue.contract.TurnOutcome
import com.falaup.dialogue.contract.TurnRecord

/**
 * Deterministic, pure-Kotlin JSON snapshot serializer/deserializer for [SessionState] and [DialogueEvent].
 * Zero Android / org.json dependency.
 */
object SessionSnapshotCodec {

    fun encodeState(state: SessionState): String {
        val obj = JsonValue.Obj(
            linkedMapOf(
                "sessionId" to JsonValue.Str(state.sessionId),
                "scenarioId" to JsonValue.Str(state.scenarioId),
                "scenarioVersion" to JsonValue.Num(state.scenarioVersion.toString()),
                "engineVersion" to JsonValue.Str(state.engineVersion),
                "seed" to JsonValue.Num(state.seed.toString()),
                "rngState" to JsonValue.Num(state.rngState.toString()),
                "nodeId" to JsonValue.Str(state.nodeId),
                "facts" to JsonValue.Obj(state.facts.mapValues { (_, v) -> encodeFactValue(v) }),
                "factEvidence" to JsonValue.Obj(state.factEvidence.mapValues { (_, ev) ->
                    JsonValue.Obj(
                        linkedMapOf(
                            "turnId" to JsonValue.Str(ev.turnId),
                            "sourceText" to JsonValue.Str(ev.sourceText),
                            "start" to JsonValue.Num(ev.span.start.toString()),
                            "endExclusive" to JsonValue.Num(ev.span.endExclusive.toString()),
                            "source" to JsonValue.Str(ev.source.name)
                        )
                    )
                }),
                "pendingClarification" to (state.pendingClarification?.let { pc ->
                    JsonValue.Obj(
                        linkedMapOf(
                            "reason" to JsonValue.Str(pc.reason),
                            "nodeId" to JsonValue.Str(pc.nodeId),
                            "promptKey" to JsonValue.Str(pc.promptKey),
                            "candidateIntents" to JsonValue.Arr(pc.candidateIntents.map(JsonValue::Str)),
                            "missingEntities" to JsonValue.Arr(pc.missingEntities.map(JsonValue::Str))
                        )
                    )
                } ?: JsonValue.Null),
                "missionStates" to JsonValue.Arr(state.missionStates.map { m ->
                    JsonValue.Obj(
                        linkedMapOf(
                            "id" to JsonValue.Str(m.id),
                            "titlePt" to JsonValue.Str(m.titlePt),
                            "required" to JsonValue.Bool(m.required),
                            "status" to JsonValue.Str(m.status.name),
                            "evidenceTurnId" to (m.evidenceTurnId?.let(JsonValue::Str) ?: JsonValue.Null),
                            "autonomous" to JsonValue.Bool(m.autonomous)
                        )
                    )
                }),
                "turns" to JsonValue.Arr(state.turns.map { t ->
                    JsonValue.Obj(
                        linkedMapOf(
                            "sequence" to JsonValue.Num(t.sequence.toString()),
                            "turnId" to JsonValue.Str(t.turnId),
                            "inputText" to JsonValue.Str(t.inputText),
                            "source" to JsonValue.Str(t.source.name),
                            "outcome" to JsonValue.Str(t.outcome.name),
                            "recognizedIntents" to JsonValue.Arr(t.recognizedIntents.map(JsonValue::Str)),
                            "nodeBefore" to JsonValue.Str(t.nodeBefore),
                            "nodeAfter" to JsonValue.Str(t.nodeAfter),
                            "replyIds" to JsonValue.Arr(t.replyIds.map(JsonValue::Str)),
                            "feedbackRuleIds" to JsonValue.Arr(t.feedbackRuleIds.map(JsonValue::Str)),
                            "practicedTerms" to JsonValue.Arr(t.practicedTerms.map(JsonValue::Str))
                        )
                    )
                }),
                "feedbackHistory" to JsonValue.Arr(state.feedbackHistory.map(::encodeFeedback)),
                "recentReplyIds" to JsonValue.Arr(state.recentReplyIds.map(JsonValue::Str)),
                "consecutiveFailures" to JsonValue.Num(state.consecutiveFailures.toString()),
                "status" to JsonValue.Str(state.status.name),
                "processedTurnInputs" to JsonValue.Obj(state.processedTurnInputs.mapValues { JsonValue.Str(it.value) }),
                "practicedVocabulary" to JsonValue.Arr(state.practicedVocabulary.map(JsonValue::Str))
            )
        )
        return StrictJson.stringify(obj)
    }

    fun decodeState(rawJson: String): SessionState {
        val root = StrictJson.parse(rawJson) as JsonValue.Obj
        val factsObj = root["facts"] as? JsonValue.Obj ?: JsonValue.Obj(emptyMap())
        val evObj = root["factEvidence"] as? JsonValue.Obj ?: JsonValue.Obj(emptyMap())
        val pcObj = root["pendingClarification"] as? JsonValue.Obj
        val missionsArr = root["missionStates"] as? JsonValue.Arr ?: JsonValue.Arr(emptyList())
        val turnsArr = root["turns"] as? JsonValue.Arr ?: JsonValue.Arr(emptyList())
        val fbArr = root["feedbackHistory"] as? JsonValue.Arr ?: JsonValue.Arr(emptyList())
        val recentArr = root["recentReplyIds"] as? JsonValue.Arr ?: JsonValue.Arr(emptyList())
        val procObj = root["processedTurnInputs"] as? JsonValue.Obj ?: JsonValue.Obj(emptyMap())
        val vocabArr = root["practicedVocabulary"] as? JsonValue.Arr ?: JsonValue.Arr(emptyList())

        return SessionState(
            sessionId = (root["sessionId"] as JsonValue.Str).value,
            scenarioId = (root["scenarioId"] as JsonValue.Str).value,
            scenarioVersion = (root["scenarioVersion"] as JsonValue.Num).asIntOrNull() ?: 1,
            engineVersion = (root["engineVersion"] as JsonValue.Str).value,
            seed = (root["seed"] as JsonValue.Num).asLongOrNull() ?: 0L,
            rngState = (root["rngState"] as JsonValue.Num).asLongOrNull() ?: 0L,
            nodeId = (root["nodeId"] as JsonValue.Str).value,
            facts = factsObj.entries.mapValues { (_, v) -> decodeFactValue(v as JsonValue.Obj) },
            factEvidence = evObj.entries.mapValues { (_, v) ->
                val o = v as JsonValue.Obj
                FactEvidence(
                    turnId = (o["turnId"] as JsonValue.Str).value,
                    sourceText = (o["sourceText"] as JsonValue.Str).value,
                    span = TextSpan(
                        start = (o["start"] as JsonValue.Num).asIntOrNull() ?: 0,
                        endExclusive = (o["endExclusive"] as JsonValue.Num).asIntOrNull() ?: 0
                    ),
                    source = InputSource.valueOf((o["source"] as JsonValue.Str).value)
                )
            },
            pendingClarification = pcObj?.let { o ->
                PendingClarification(
                    reason = (o["reason"] as JsonValue.Str).value,
                    nodeId = (o["nodeId"] as JsonValue.Str).value,
                    promptKey = (o["promptKey"] as JsonValue.Str).value,
                    candidateIntents = (o["candidateIntents"] as? JsonValue.Arr)?.items?.map { (it as JsonValue.Str).value }.orEmpty(),
                    missingEntities = (o["missingEntities"] as? JsonValue.Arr)?.items?.map { (it as JsonValue.Str).value }.orEmpty()
                )
            },
            missionStates = missionsArr.items.map { item ->
                val o = item as JsonValue.Obj
                MissionProgress(
                    id = (o["id"] as JsonValue.Str).value,
                    titlePt = (o["titlePt"] as JsonValue.Str).value,
                    required = (o["required"] as JsonValue.Bool).value,
                    status = MissionStatus.valueOf((o["status"] as JsonValue.Str).value),
                    evidenceTurnId = (o["evidenceTurnId"] as? JsonValue.Str)?.value,
                    autonomous = (o["autonomous"] as? JsonValue.Bool)?.value ?: false
                )
            },
            turns = turnsArr.items.map { item ->
                val o = item as JsonValue.Obj
                TurnRecord(
                    sequence = (o["sequence"] as JsonValue.Num).asIntOrNull() ?: 0,
                    turnId = (o["turnId"] as JsonValue.Str).value,
                    inputText = (o["inputText"] as JsonValue.Str).value,
                    source = InputSource.valueOf((o["source"] as JsonValue.Str).value),
                    outcome = TurnOutcome.valueOf((o["outcome"] as JsonValue.Str).value),
                    recognizedIntents = (o["recognizedIntents"] as JsonValue.Arr).items.map { (it as JsonValue.Str).value },
                    nodeBefore = (o["nodeBefore"] as JsonValue.Str).value,
                    nodeAfter = (o["nodeAfter"] as JsonValue.Str).value,
                    replyIds = (o["replyIds"] as JsonValue.Arr).items.map { (it as JsonValue.Str).value },
                    feedbackRuleIds = (o["feedbackRuleIds"] as JsonValue.Arr).items.map { (it as JsonValue.Str).value },
                    practicedTerms = (o["practicedTerms"] as JsonValue.Arr).items.map { (it as JsonValue.Str).value }
                )
            },
            feedbackHistory = fbArr.items.map { decodeFeedback(it as JsonValue.Obj) },
            recentReplyIds = recentArr.items.map { (it as JsonValue.Str).value },
            consecutiveFailures = (root["consecutiveFailures"] as JsonValue.Num).asIntOrNull() ?: 0,
            status = SessionStatus.valueOf((root["status"] as JsonValue.Str).value),
            processedTurnInputs = procObj.entries.mapValues { (_, v) -> (v as JsonValue.Str).value },
            practicedVocabulary = vocabArr.items.map { (it as JsonValue.Str).value }
        )
    }

    fun encodeEvents(events: List<DialogueEvent>): String {
        val arr = JsonValue.Arr(events.map { ev ->
            val m = linkedMapOf<String, JsonValue>("type" to JsonValue.Str(ev.type))
            when (ev) {
                is DialogueEvent.FactSet -> {
                    m["key"] = JsonValue.Str(ev.key)
                    m["value"] = encodeFactValue(ev.newValue)
                    m["turnId"] = JsonValue.Str(ev.turnId)
                }
                is DialogueEvent.FactRemoved -> {
                    m["key"] = JsonValue.Str(ev.key)
                    m["turnId"] = JsonValue.Str(ev.turnId)
                }
                is DialogueEvent.IntentRecognized -> {
                    m["intentId"] = JsonValue.Str(ev.intentId)
                    m["score"] = JsonValue.Num(ev.score.toString())
                    m["turnId"] = JsonValue.Str(ev.turnId)
                }
                is DialogueEvent.ClarificationRequested -> {
                    m["reason"] = JsonValue.Str(ev.reason)
                    m["nodeId"] = JsonValue.Str(ev.nodeId)
                    m["consecutiveFailures"] = JsonValue.Num(ev.consecutiveFailures.toString())
                    m["turnId"] = JsonValue.Str(ev.turnId)
                }
                is DialogueEvent.MissionAchieved -> {
                    m["missionId"] = JsonValue.Str(ev.missionId)
                    m["autonomous"] = JsonValue.Bool(ev.autonomous)
                    m["turnId"] = JsonValue.Str(ev.turnId)
                }
                is DialogueEvent.MissionRevoked -> {
                    m["missionId"] = JsonValue.Str(ev.missionId)
                    m["turnId"] = JsonValue.Str(ev.turnId)
                }
                is DialogueEvent.ReplyRendered -> {
                    m["replyGroupId"] = JsonValue.Str(ev.replyGroupId)
                    m["variantId"] = JsonValue.Str(ev.variantId)
                    m["turnId"] = JsonValue.Str(ev.turnId)
                }
                is DialogueEvent.FeedbackDetected -> {
                    m["ruleId"] = JsonValue.Str(ev.ruleId)
                    m["kind"] = JsonValue.Str(ev.kind.wire)
                    m["turnId"] = JsonValue.Str(ev.turnId)
                }
                is DialogueEvent.SessionFinished -> {
                    m["requiredAchieved"] = JsonValue.Num(ev.requiredAchieved.toString())
                    m["requiredTotal"] = JsonValue.Num(ev.requiredTotal.toString())
                    m["turnId"] = JsonValue.Str(ev.turnId)
                }
            }
            JsonValue.Obj(m)
        })
        return StrictJson.stringify(arr)
    }

    private fun encodeFactValue(v: FactValue): JsonValue.Obj = when (v) {
        is FactValue.EnumVal -> JsonValue.Obj(linkedMapOf("t" to JsonValue.Str("enum"), "v" to JsonValue.Str(v.value)))
        is FactValue.BoolVal -> JsonValue.Obj(linkedMapOf("t" to JsonValue.Str("bool"), "v" to JsonValue.Bool(v.value)))
        is FactValue.IntVal -> JsonValue.Obj(linkedMapOf("t" to JsonValue.Str("int"), "v" to JsonValue.Num(v.value.toString())))
        is FactValue.MoneyMinorVal -> JsonValue.Obj(
            linkedMapOf(
                "t" to JsonValue.Str("money"),
                "v" to JsonValue.Num(v.amountMinor.toString()),
                "c" to JsonValue.Str(v.currency)
            )
        )
        is FactValue.ShortTextVal -> JsonValue.Obj(linkedMapOf("t" to JsonValue.Str("text"), "v" to JsonValue.Str(v.value)))
    }

    private fun decodeFactValue(o: JsonValue.Obj): FactValue = when ((o["t"] as JsonValue.Str).value) {
        "enum" -> FactValue.EnumVal((o["v"] as JsonValue.Str).value)
        "bool" -> FactValue.BoolVal((o["v"] as JsonValue.Bool).value)
        "int" -> FactValue.IntVal((o["v"] as JsonValue.Num).asLongOrNull() ?: 0L)
        "money" -> FactValue.MoneyMinorVal(
            amountMinor = (o["v"] as JsonValue.Num).asLongOrNull() ?: 0L,
            currency = (o["c"] as JsonValue.Str).value
        )
        else -> FactValue.ShortTextVal((o["v"] as JsonValue.Str).value)
    }

    private fun encodeFeedback(fb: LanguageFeedback): JsonValue.Obj = JsonValue.Obj(
        linkedMapOf(
            "ruleId" to JsonValue.Str(fb.ruleId),
            "kind" to JsonValue.Str(fb.kind.wire),
            "sourceText" to JsonValue.Str(fb.sourceText),
            "suggestionEn" to JsonValue.Str(fb.suggestionEn),
            "explanationPt" to JsonValue.Str(fb.explanationPt),
            "evidence" to JsonValue.Obj(
                linkedMapOf(
                    "start" to JsonValue.Num(fb.evidence.start.toString()),
                    "endExclusive" to JsonValue.Num(fb.evidence.endExclusive.toString())
                )
            ),
            "severity" to JsonValue.Str(fb.severity.wire),
            "turnId" to JsonValue.Str(fb.turnId)
        )
    )

    private fun decodeFeedback(o: JsonValue.Obj): LanguageFeedback {
        val ev = o["evidence"] as JsonValue.Obj
        val kindStr = (o["kind"] as JsonValue.Str).value
        val sevStr = (o["severity"] as JsonValue.Str).value
        return LanguageFeedback(
            ruleId = (o["ruleId"] as JsonValue.Str).value,
            kind = if (kindStr == "style") FeedbackKind.STYLE else FeedbackKind.GRAMMAR,
            sourceText = (o["sourceText"] as JsonValue.Str).value,
            suggestionEn = (o["suggestionEn"] as JsonValue.Str).value,
            explanationPt = (o["explanationPt"] as JsonValue.Str).value,
            evidence = TextSpan(
                start = (ev["start"] as JsonValue.Num).asIntOrNull() ?: 0,
                endExclusive = (ev["endExclusive"] as JsonValue.Num).asIntOrNull() ?: 0
            ),
            severity = when (sevStr) {
                "info" -> FeedbackSeverity.INFO
                "error" -> FeedbackSeverity.ERROR
                else -> FeedbackSeverity.SUGGESTION
            },
            turnId = (o["turnId"] as? JsonValue.Str)?.value.orEmpty()
        )
    }
}
