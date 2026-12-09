package com.example.data

import com.example.model.BadgeId
import com.example.model.Scenario
import com.example.model.ScenarioCategory
import com.example.model.UserLevelInfo
import com.example.model.UserProfile
import com.example.model.XpBreakdown
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object GamificationRules {

    const val DAILY_CHALLENGE_BONUS_XP = 25
    const val MISSION_BONUS_XP = 10
    const val PHRASE_MASTER_XP = 5

    val levelXpFloors = listOf(0, 100, 250, 450, 700, 1000, 1400, 1900)
    val maxLevel: Int
        get() = levelXpFloors.size

    fun computeLevel(
        xpTotal: Int,
        universe: com.example.model.AppUniverse = com.example.model.AppUniverse.HEROES
    ): UserLevelInfo {
        var idx = 0
        for (i in levelXpFloors.indices) {
            if (xpTotal >= levelXpFloors[i]) {
                idx = i
            } else {
                break
            }
        }
        val currentFloor = levelXpFloors[idx]
        val nextCeiling = if (idx < levelXpFloors.lastIndex) {
            levelXpFloors[idx + 1]
        } else {
            currentFloor + 500
        }
        val titles = universe.levelTitlesPt
        val title = titles.getOrElse(idx) { titles.last() }
        return UserLevelInfo(
            level = idx + 1,
            titlePt = title,
            currentLevelXp = currentFloor,
            nextLevelXp = nextCeiling
        ).also {
            it.xpInCurrentLevel = (xpTotal - currentFloor).coerceAtLeast(0)
        }
    }

    fun todayKey(nowMs: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(Date(nowMs))
    }

    fun yesterdayKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(cal.time)
    }

    fun formatShortDatePt(timestampMs: Long): String {
        val formatter = SimpleDateFormat("dd 'de' MMM, HH:mm", Locale("pt", "BR"))
        return formatter.format(Date(timestampMs))
    }

    fun dailyChallengeScenario(scenarios: List<Scenario>, nowMs: Long = System.currentTimeMillis()): Scenario {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val daySeed = cal.get(Calendar.YEAR) * 366 + cal.get(Calendar.DAY_OF_YEAR)
        val index = (daySeed % scenarios.size).coerceAtLeast(0)
        return scenarios[index]
    }

    fun effectiveTodaySessions(profile: UserProfile, nowMs: Long = System.currentTimeMillis()): Int {
        val today = todayKey(nowMs)
        return if (profile.todayDate == today) profile.todaySessionsCount else 0
    }

    fun effectiveStreak(profile: UserProfile, nowMs: Long = System.currentTimeMillis()): Int {
        if (profile.lastPracticeDate.isBlank()) return 0
        val today = todayKey(nowMs)
        val yesterday = yesterdayKey(nowMs)
        return if (profile.lastPracticeDate == today || profile.lastPracticeDate == yesterday) {
            profile.currentStreak
        } else {
            0
        }
    }

    fun calculateNextStreak(profile: UserProfile, nowMs: Long = System.currentTimeMillis()): Int {
        val today = todayKey(nowMs)
        val yesterday = yesterdayKey(nowMs)
        return when (profile.lastPracticeDate) {
            today -> profile.currentStreak.coerceAtLeast(1)
            yesterday -> profile.currentStreak + 1
            else -> 1
        }
    }

    fun computeXpBreakdown(
        scenario: Scenario,
        missionsCompleted: Int,
        isDailyChallenge: Boolean,
        newStreak: Int
    ): XpBreakdown {
        val missionBonus = missionsCompleted * MISSION_BONUS_XP
        val challengeBonus = if (isDailyChallenge) DAILY_CHALLENGE_BONUS_XP else 0
        val streakBonus = if (newStreak >= 2) (newStreak * 3).coerceAtMost(20) else 0
        return XpBreakdown(
            baseXp = scenario.baseXp,
            missionsBonusXp = missionBonus,
            dailyChallengeBonusXp = challengeBonus,
            streakBonusXp = streakBonus
        )
    }

    fun evaluateUnlockedBadges(
        existing: Set<BadgeId>,
        totalSessions: Int,
        currentStreak: Int,
        completedScenarioIds: Set<String>,
        savedPhrasesCount: Int,
        catalog: List<Scenario>
    ): Set<BadgeId> {
        val result = existing.toMutableSet()
        if (totalSessions >= 1) result.add(BadgeId.FIRST_CONVERSATION)
        if (currentStreak >= 3) result.add(BadgeId.STREAK_3)
        if (currentStreak >= 7) result.add(BadgeId.STREAK_7)

        val travelDone = catalog.count {
            it.category == ScenarioCategory.TRAVEL && it.id in completedScenarioIds
        }
        val workDone = catalog.count {
            it.category == ScenarioCategory.WORK && it.id in completedScenarioIds
        }
        if (travelDone >= 2) result.add(BadgeId.TRAVEL_EXPLORER)
        if (workDone >= 2) result.add(BadgeId.CAREER_READY)
        if (savedPhrasesCount >= 5) result.add(BadgeId.PHRASE_COLLECTOR)
        return result
    }
}
