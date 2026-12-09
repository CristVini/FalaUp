package com.example.data.ai

import com.example.model.ChatMessage
import com.example.model.Scenario
import com.example.model.SessionCorrection
import com.example.model.SessionEvaluation
import com.example.model.SuggestedReply
import com.example.model.TipSeverity
import com.example.model.TurnTip
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Placeholder implementation used when Firebase setup is declined.
 * Returns clearly labeled sample responses (`isSampleAi = true`) while keeping
 * every conversation flow, discrete per-turn hint, mission check, and final report interactive.
 */
class SampleAiConversationRepository : AiConversationRepository {

    override val isPlaceholderMode: Boolean = true

    override suspend fun generateTurnReply(
        scenario: Scenario,
        history: List<ChatMessage>,
        userTextEn: String,
        completedMissionIndices: Set<Int>,
        userTurnNumber: Int
    ): TurnEngineResponse {
        delay(550L)

        val normalized = userTextEn.lowercase(Locale.US).trim()
        val tip = analyzeUserUtterance(userTextEn.trim(), normalized)

        val newlyCompleted = mutableSetOf<Int>()
        scenario.missionHintsKeywords.forEachIndexed { index, keywords ->
            if (index !in completedMissionIndices) {
                val matched = keywords.any { kw -> normalized.contains(kw) }
                if (matched) newlyCompleted.add(index)
            }
        }
        // Keep guided demo sessions progressing smoothly even on free-form phrasing
        val stepIndex = (userTurnNumber - 1).coerceAtLeast(0)
        if (newlyCompleted.isEmpty() && stepIndex < scenario.missionsPt.size && stepIndex !in completedMissionIndices && wordCount(normalized) >= 3) {
            newlyCompleted.add(stepIndex)
        }

        val allCompletedAfterTurn = completedMissionIndices + newlyCompleted
        val script = scenario.scriptedTurns
        val shouldWrap = stepIndex >= script.size || allCompletedAfterTurn.size >= scenario.missionsPt.size && stepIndex >= script.lastIndex

        return if (shouldWrap) {
            TurnEngineResponse(
                replyEn = scenario.wrapUpLineEn,
                replyPt = scenario.wrapUpLinePt,
                userTurnTip = tip,
                newlyCompletedMissionIndices = newlyCompleted,
                suggestedReplies = listOf(
                    SuggestedReply("Thank you so much! Have a great day!", "Muito obrigado! Tenha um ótimo dia!"),
                    SuggestedReply("That was super helpful, thanks!", "Ajudou demais, obrigado!")
                ),
                shouldSuggestWrapUp = true,
                isSampleAi = true
            )
        } else {
            val turn = script[stepIndex]
            TurnEngineResponse(
                replyEn = turn.replyEn,
                replyPt = turn.replyPt,
                userTurnTip = tip,
                newlyCompletedMissionIndices = newlyCompleted,
                suggestedReplies = turn.suggestions,
                shouldSuggestWrapUp = false,
                isSampleAi = true
            )
        }
    }

    override suspend fun evaluateSession(
        scenario: Scenario,
        history: List<ChatMessage>,
        completedMissionIndices: Set<Int>
    ): SessionEvaluation {
        delay(650L)

        val userMessages = history.filter { it.isUser }
        val turns = userMessages.size
        val avgWords = if (turns > 0) {
            userMessages.map { wordCount(it.textEn) }.average()
        } else 0.0
        val tipsGiven = userMessages.mapNotNull { msg ->
            val tip = msg.tip
            if (tip != null && tip.severity == TipSeverity.GENTLE_TIP) {
                SessionCorrection(
                    userSaid = msg.textEn,
                    betterVersion = tip.naturalVersionEn,
                    explanationPt = tip.explanationPt
                )
            } else null
        }

        val missionRatio = if (scenario.missionsPt.isNotEmpty()) {
            completedMissionIndices.size.toFloat() / scenario.missionsPt.size.toFloat()
        } else 1f

        val fluency = (58 + (avgWords * 3.2).toInt() + (turns * 4)).coerceIn(55, 96)
        val grammar = (90 - (tipsGiven.size * 7) + if (turns >= 3) 4 else 0).coerceIn(58, 97)
        val uniqueWords = userMessages
            .flatMap { it.textEn.lowercase(Locale.US).split(Regex("[^a-z']+")) }
            .filter { it.length > 2 }
            .toSet()
            .size
        val vocabulary = (56 + uniqueWords * 2).coerceIn(55, 95)
        val naturalness = (62 + (missionRatio * 24).toInt() - (tipsGiven.size * 3)).coerceIn(56, 96)
        val overall = ((fluency + grammar + vocabulary + naturalness) / 4.0).toInt().coerceIn(55, 97)

        val corrections = tipsGiven.take(4).ifEmpty {
            listOf(
                SessionCorrection(
                    userSaid = userMessages.firstOrNull()?.textEn ?: "I want to do this.",
                    betterVersion = scenario.warmupPhrases.firstOrNull()?.english
                        ?: "I'd love to check on this, please.",
                    explanationPt = "Exemplo de dica: usar 'I'd like' ou 'Could I' deixa seu inglês ainda mais natural e educado."
                )
            )
        }

        val summaryPt = buildString {
            append("[Resumo de exemplo] Você completou $turns ")
            append(if (turns == 1) "turno" else "turnos")
            append(" no cenário \"${scenario.titlePt}\" e cumpriu ${completedMissionIndices.size} de ${scenario.missionsPt.size} missões. ")
            if (avgWords >= 7) {
                append("Suas respostas tiveram bom tamanho e ajudaram a manter o diálogo fluido.")
            } else {
                append("Tente expandir um pouco mais suas frases com detalhes ou perguntas de volta.")
            }
        }

        val encouragementPt = when {
            overall >= 85 -> "Excelente ritmo! Você conduziu a situação com clareza e confiança."
            overall >= 70 -> "Muito bem! Com mais algumas expressões naturais, vai soar ainda mais fluente."
            else -> "Ótimo começo! Repetir este cenário mais uma vez vai consolidar suas frases."
        }

        return SessionEvaluation(
            overallScore = overall,
            fluencyScore = fluency,
            grammarScore = grammar,
            vocabularyScore = vocabulary,
            naturalnessScore = naturalness,
            summaryPt = summaryPt,
            encouragementPt = encouragementPt,
            corrections = corrections,
            usefulPhrases = scenario.recommendedPhrases,
            isSampleAi = true
        )
    }

    private fun analyzeUserUtterance(original: String, lower: String): TurnTip {
        val rules: List<Triple<Regex, String, String>> = listOf(
            Triple(
                Regex("\\bi want\\b"),
                original.replace(Regex("(?i)\\bi want\\b"), "I'd like"),
                "Em situações reais, \"I'd like\" soa bem mais educado e natural do que \"I want\"."
            ),
            Triple(
                Regex("\\bi am agree\\b|\\bi'm agree\\b"),
                original.replace(Regex("(?i)\\bi('m| am) agree\\b"), "I agree"),
                "Em inglês \"agree\" já é verbo — diga \"I agree\" (sem \"am\")."
            ),
            Triple(
                Regex("\\bmake a question\\b"),
                original.replace(Regex("(?i)\\bmake a question\\b"), "ask a question"),
                "A combinação natural em inglês é \"ask a question\", e não \"make a question\"."
            ),
            Triple(
                Regex("\\bdepend of\\b"),
                original.replace(Regex("(?i)\\bdepend of\\b"), "depend on"),
                "O verbo \"depend\" sempre usa a preposição \"on\" (\"it depends on…\")."
            ),
            Triple(
                Regex("\\bin vacation\\b"),
                original.replace(Regex("(?i)\\bin vacation\\b"), "on vacation"),
                "Para férias em inglês, use \"on vacation\" (e não \"in vacation\")."
            ),
            Triple(
                Regex("\\bmore better\\b"),
                original.replace(Regex("(?i)\\bmore better\\b"), "much better"),
                "\"Better\" já é comparativo; para intensificar, use \"much better\"."
            ),
            Triple(
                Regex("\\bi have (\\d+) years\\b"),
                original.replace(Regex("(?i)\\bi have (\\d+) years(\\s+old)?\\b"), "I'm $1 years old"),
                "Para idade em inglês, usamos o verbo \"to be\" (\"I'm … years old\")."
            ),
            Triple(
                Regex("\\bexplain me\\b"),
                original.replace(Regex("(?i)\\bexplain me\\b"), "explain to me"),
                "Com \"explain\", inclua \"to\": \"explain to me\"."
            ),
            Triple(
                Regex("\\bcan you give me\\b"),
                original.replace(Regex("(?i)\\bcan you give me\\b"), "Could I have"),
                "\"Could I have…\" soa mais fluido e cortês em lojas, hotéis e restaurantes."
            )
        )

        for ((regex, better, explanation) in rules) {
            if (regex.containsMatchIn(lower)) {
                return TurnTip(
                    severity = TipSeverity.GENTLE_TIP,
                    naturalVersionEn = better,
                    explanationPt = explanation
                )
            }
        }

        if (wordCount(lower) <= 2) {
            return TurnTip(
                severity = TipSeverity.GENTLE_TIP,
                naturalVersionEn = "${original.replaceFirstChar { it.uppercase() }}, please — thanks for asking!",
                explanationPt = "Boa resposta rápida! Tente formar uma frase completa para praticar mais vocabulário."
            )
        }

        return TurnTip(
            severity = TipSeverity.NATURAL,
            naturalVersionEn = original,
            explanationPt = "Frase clara e adequada ao contexto! (Avaliação de exemplo)"
        )
    }

    private fun wordCount(text: String): Int =
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
}
