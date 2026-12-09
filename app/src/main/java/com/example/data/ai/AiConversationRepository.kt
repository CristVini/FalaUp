package com.example.data.ai

import com.example.model.ChatMessage
import com.example.model.Scenario
import com.example.model.SessionEvaluation
import com.example.model.SuggestedReply
import com.example.model.TurnTip

data class TurnEngineResponse(
    val replyEn: String,
    val replyPt: String,
    val userTurnTip: TurnTip,
    val newlyCompletedMissionIndices: Set<Int>,
    val suggestedReplies: List<SuggestedReply>,
    val shouldSuggestWrapUp: Boolean,
    val isSampleAi: Boolean
)

/**
 * Single AI conversation boundary for FalaUp.
 *
 * When Firebase AI Logic is enabled, replace [SampleAiConversationRepository]
 * with a `FirebaseAiConversationRepository` backed by `Firebase.ai`.
 */
interface AiConversationRepository {
    val isPlaceholderMode: Boolean

    suspend fun generateTurnReply(
        scenario: Scenario,
        history: List<ChatMessage>,
        userTextEn: String,
        completedMissionIndices: Set<Int>,
        userTurnNumber: Int
    ): TurnEngineResponse

    suspend fun evaluateSession(
        scenario: Scenario,
        history: List<ChatMessage>,
        completedMissionIndices: Set<Int>
    ): SessionEvaluation
}
