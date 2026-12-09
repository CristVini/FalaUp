package com.falaup.dialogue.learning

/**
 * Deterministic, configurable spaced-repetition scheduler and auditable scenario recommender.
 * Never reads the system clock; callers supply [todayEpochDay] explicitly.
 */
enum class PracticeType {
    EXPOSURE,
    GUIDED_SELECTION,
    INDEPENDENT_USE,
    REVIEW_CORRECT,
    REVIEW_INCORRECT
}

data class ReviewScheduleItem(
    val itemKey: String,
    val itemType: String, // "mission" | "vocab" | "rule"
    val stage: Int,
    val nextReviewEpochDay: Long,
    val lastOutcome: String
)

data class ScenarioCandidateMeta(
    val scenarioId: String,
    val level: String,
    val missionKeys: Set<String>,
    val ruleIds: Set<String>,
    val vocabTerms: Set<String>
)

data class ScenarioRecommendation(
    val scenarioId: String,
    val priorityScore: Int,
    val dueReviewsMatched: Int,
    val timesCompleted: Int,
    val reasonPt: String
)

object SpacedRepetition {
    val DEFAULT_INTERVALS_DAYS: List<Int> = listOf(1, 3, 7, 14, 30)

    fun scheduleNext(
        current: ReviewScheduleItem?,
        itemKey: String,
        itemType: String,
        correct: Boolean,
        todayEpochDay: Long,
        intervalsDays: List<Int> = DEFAULT_INTERVALS_DAYS
    ): ReviewScheduleItem {
        require(intervalsDays.isNotEmpty() && intervalsDays.all { it > 0 }) {
            "intervalsDays must contain positive day counts."
        }
        val nextStage = if (correct) {
            val prev = current?.stage ?: -1
            (prev + 1).coerceAtMost(intervalsDays.lastIndex)
        } else {
            0
        }
        val interval = intervalsDays[nextStage].toLong()
        return ReviewScheduleItem(
            itemKey = itemKey,
            itemType = itemType,
            stage = nextStage,
            nextReviewEpochDay = todayEpochDay + interval,
            lastOutcome = if (correct) "correct" else "incorrect"
        )
    }

    fun isDue(item: ReviewScheduleItem, todayEpochDay: Long): Boolean =
        item.nextReviewEpochDay <= todayEpochDay

    /**
     * Transparent, auditable next-scenario ranking formula:
     * +30 per due review item matched (capped at +90)
     * +25 if never completed; +10 if completed once
     * +15 if matches user's preferred CEFR level band
     */
    fun recommendScenarios(
        candidates: List<ScenarioCandidateMeta>,
        schedule: List<ReviewScheduleItem>,
        completedCounts: Map<String, Int>,
        preferredLevel: String,
        todayEpochDay: Long
    ): List<ScenarioRecommendation> {
        val dueKeys = schedule.filter { isDue(it, todayEpochDay) }.map { it.itemKey }.toSet()
        return candidates.map { c ->
            val allKeys = c.missionKeys + c.ruleIds + c.vocabTerms
            val dueMatched = allKeys.count { it in dueKeys }
            val completed = completedCounts[c.scenarioId] ?: 0
            val levelMatch = c.level == preferredLevel

            val reviewPts = (dueMatched * 30).coerceAtMost(90)
            val noveltyPts = when (completed) {
                0 -> 25
                1 -> 10
                else -> 0
            }
            val levelPts = if (levelMatch) 15 else 0
            val total = reviewPts + noveltyPts + levelPts

            val reason = when {
                dueMatched > 0 -> "Inclui $dueMatched ${if (dueMatched == 1) "item com revisão vencida" else "itens com revisão vencida"}."
                completed == 0 && levelMatch -> "Cenário ainda não praticado na sua faixa preferida ($preferredLevel)."
                completed == 0 -> "Cenário ainda não praticado."
                levelMatch -> "Bom para reforço na faixa $preferredLevel."
                else -> "Prática adicional recomendada."
            }
            ScenarioRecommendation(
                scenarioId = c.scenarioId,
                priorityScore = total,
                dueReviewsMatched = dueMatched,
                timesCompleted = completed,
                reasonPt = reason
            )
        }.sortedWith(
            compareByDescending<ScenarioRecommendation> { it.priorityScore }
                .thenBy { it.timesCompleted }
                .thenBy { it.scenarioId }
        )
    }
}
