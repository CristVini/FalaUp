package com.falaup.economy.contract

interface EconomyClock {
    fun wallTimeMs(): Long
    fun monotonicMs(): Long? = null

    fun snapshot(): TimeSnapshot = TimeSnapshot(
        wallTimeMs = wallTimeMs(),
        monotonicMs = monotonicMs()
    )
}

data class TimeSnapshot(
    val wallTimeMs: Long,
    val monotonicMs: Long? = null
)

enum class MissionTier {
    STANDARD,
    ADVANCED,
    CHAPTER_BOSS
}

enum class ActivityType {
    MISSION_STANDARD,
    MISSION_ADVANCED,
    MISSION_CHAPTER_BOSS,
    RESUME_SESSION,
    REVIEW_VOCABULARY,
    PRACTICE_SAVED_PHRASES,
    REPLAY_AUDIO,
    DAILY_CHALLENGE_FIRST_ATTEMPT
}

enum class EnergyFailureReason {
    INSUFFICIENT_ENERGY,
    WALLET_ALREADY_FULL,
    DAILY_AD_LIMIT_REACHED,
    AD_NOT_COMPLETED,
    SESSION_NOT_FOUND,
    REFUND_ALREADY_ISSUED,
    INVALID_OPERATION,
    POLICY_VIOLATION
}

sealed interface EnergyResult<out T> {
    data class Success<T>(val value: T) : EnergyResult<T>
    data class Failure(
        val reason: EnergyFailureReason,
        val message: String
    ) : EnergyResult<Nothing>
}
