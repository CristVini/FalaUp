package com.falaup.economy.policies

import com.falaup.economy.contract.ActivityType
import com.falaup.economy.contract.MissionTier

data class EnergyPolicy(
    val policyVersion: Int = 1,
    val initialCapacity: Int = 5,
    val capacityPerLevel: Int = 1,
    val rechargeIntervalSeconds: Long = 1800L,
    val restoreOnLevelUp: Boolean = true,
    val rewardedAdEnergy: Int = 3,
    val maxRewardedAdsPerDay: Int = 5,
    val allowOverflow: Boolean = false,
    val standardMissionCost: Int = 1,
    val advancedMissionCost: Int = 2,
    val chapterBossMissionCost: Int = 3
) {
    init {
        require(policyVersion >= 1) { "policyVersion must be >= 1" }
        require(initialCapacity >= 1) { "initialCapacity must be >= 1" }
        require(capacityPerLevel >= 0) { "capacityPerLevel must be >= 0" }
        require(rechargeIntervalSeconds >= 1L) { "rechargeIntervalSeconds must be >= 1" }
        require(rewardedAdEnergy >= 1) { "rewardedAdEnergy must be >= 1" }
        require(maxRewardedAdsPerDay >= 0) { "maxRewardedAdsPerDay must be >= 0" }
        require(standardMissionCost >= 0) { "standardMissionCost must be >= 0" }
        require(advancedMissionCost >= 0) { "advancedMissionCost must be >= 0" }
        require(chapterBossMissionCost >= 0) { "chapterBossMissionCost must be >= 0" }
    }

    val rechargeIntervalMs: Long
        get() = rechargeIntervalSeconds * 1000L

    fun maxEnergyForLevel(level: Int): Int {
        val safeLevel = level.coerceAtLeast(1)
        return initialCapacity + ((safeLevel - 1) * capacityPerLevel)
    }

    fun costForTier(
        tier: MissionTier,
        isDailyFirstAttemptFreeEligible: Boolean = false
    ): Int {
        if (isDailyFirstAttemptFreeEligible) return 0
        return when (tier) {
            MissionTier.STANDARD -> standardMissionCost
            MissionTier.ADVANCED -> advancedMissionCost
            MissionTier.CHAPTER_BOSS -> chapterBossMissionCost
        }
    }

    fun costForActivity(
        activity: ActivityType,
        isDailyFirstAttemptFreeEligible: Boolean = false
    ): Int = when (activity) {
        ActivityType.MISSION_STANDARD -> if (isDailyFirstAttemptFreeEligible) 0 else standardMissionCost
        ActivityType.MISSION_ADVANCED -> if (isDailyFirstAttemptFreeEligible) 0 else advancedMissionCost
        ActivityType.MISSION_CHAPTER_BOSS -> if (isDailyFirstAttemptFreeEligible) 0 else chapterBossMissionCost
        ActivityType.RESUME_SESSION,
        ActivityType.REVIEW_VOCABULARY,
        ActivityType.PRACTICE_SAVED_PHRASES,
        ActivityType.REPLAY_AUDIO,
        ActivityType.DAILY_CHALLENGE_FIRST_ATTEMPT -> 0
    }
}

object PolicyDefaults {
    val V1: EnergyPolicy = EnergyPolicy(
        policyVersion = 1,
        initialCapacity = 5,
        capacityPerLevel = 1,
        rechargeIntervalSeconds = 1800L,
        restoreOnLevelUp = true,
        rewardedAdEnergy = 3,
        maxRewardedAdsPerDay = 5,
        allowOverflow = false,
        standardMissionCost = 1,
        advancedMissionCost = 2,
        chapterBossMissionCost = 3
    )
}

/**
 * Dependency-free JSON serializer/parser for [EnergyPolicy] so the policy can be exported,
 * audited, or loaded in pure Kotlin without Android or third-party JSON dependencies.
 */
object EnergyPolicyJson {

    fun toJson(policy: EnergyPolicy): String {
        return buildString {
            append("{\n")
            append("  \"policyVersion\": ${policy.policyVersion},\n")
            append("  \"initialCapacity\": ${policy.initialCapacity},\n")
            append("  \"capacityPerLevel\": ${policy.capacityPerLevel},\n")
            append("  \"rechargeIntervalSeconds\": ${policy.rechargeIntervalSeconds},\n")
            append("  \"restoreOnLevelUp\": ${policy.restoreOnLevelUp},\n")
            append("  \"rewardedAdEnergy\": ${policy.rewardedAdEnergy},\n")
            append("  \"maxRewardedAdsPerDay\": ${policy.maxRewardedAdsPerDay},\n")
            append("  \"allowOverflow\": ${policy.allowOverflow},\n")
            append("  \"missionCosts\": {\n")
            append("    \"standard\": ${policy.standardMissionCost},\n")
            append("    \"advanced\": ${policy.advancedMissionCost},\n")
            append("    \"chapterBoss\": ${policy.chapterBossMissionCost}\n")
            append("  }\n")
            append("}")
        }
    }

    fun fromJson(rawJson: String): EnergyPolicy {
        fun findInt(key: String, default: Int): Int {
            val regex = Regex("\"$key\"\\s*:\\s*(-?\\d+)")
            return regex.find(rawJson)?.groupValues?.get(1)?.toIntOrNull() ?: default
        }

        fun findLong(key: String, default: Long): Long {
            val regex = Regex("\"$key\"\\s*:\\s*(-?\\d+)")
            return regex.find(rawJson)?.groupValues?.get(1)?.toLongOrNull() ?: default
        }

        fun findBoolean(key: String, default: Boolean): Boolean {
            val regex = Regex("\"$key\"\\s*:\\s*(true|false)")
            return regex.find(rawJson)?.groupValues?.get(1)?.toBooleanStrictOrNull() ?: default
        }

        val def = PolicyDefaults.V1
        return EnergyPolicy(
            policyVersion = findInt("policyVersion", def.policyVersion),
            initialCapacity = findInt("initialCapacity", def.initialCapacity),
            capacityPerLevel = findInt("capacityPerLevel", def.capacityPerLevel),
            rechargeIntervalSeconds = findLong("rechargeIntervalSeconds", def.rechargeIntervalSeconds),
            restoreOnLevelUp = findBoolean("restoreOnLevelUp", def.restoreOnLevelUp),
            rewardedAdEnergy = findInt("rewardedAdEnergy", def.rewardedAdEnergy),
            maxRewardedAdsPerDay = findInt("maxRewardedAdsPerDay", def.maxRewardedAdsPerDay),
            allowOverflow = findBoolean("allowOverflow", def.allowOverflow),
            standardMissionCost = findInt("standard", def.standardMissionCost),
            advancedMissionCost = findInt("advanced", def.advancedMissionCost),
            chapterBossMissionCost = findInt("chapterBoss", def.chapterBossMissionCost)
        )
    }
}
