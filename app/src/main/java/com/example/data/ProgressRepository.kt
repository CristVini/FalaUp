package com.example.data

import androidx.room.withTransaction
import com.example.data.energy.EnergyRepository
import com.example.data.energy.LevelUpEnergyOutcome
import com.example.data.local.FalaUpDatabase
import com.example.data.local.RewardLedgerEntity
import com.example.data.local.SavedPhraseEntity
import com.example.data.local.SessionRecordEntity
import com.example.data.local.UserProfileEntity
import com.example.model.AppUniverse
import com.example.model.BadgeId
import com.example.model.CefrLevel
import com.example.model.RecommendedPhrase
import com.example.model.SavedPhrase
import com.example.model.Scenario
import com.example.model.ScenarioCategory
import com.example.model.SessionCorrection
import com.example.model.SessionEvaluation
import com.example.model.SessionSummaryRecord
import com.example.model.ThemePreference
import com.example.model.UserProfile
import com.example.model.VoiceAccent
import com.example.model.XpBreakdown
import com.falaup.economy.contract.TimeSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

data class PhraseMasteryOutcome(
    val mastered: Boolean,
    val xpAwarded: Int,
    val levelUpOutcome: LevelUpEnergyOutcome? = null
)

class ProgressRepository(
    private val db: FalaUpDatabase,
    private val energyRepository: EnergyRepository = EnergyRepository(db)
) {
    private val dao = db.dao()

    val profileFlow: Flow<UserProfile> = dao.observeProfile().map { entity ->
        entity?.toDomain() ?: UserProfile()
    }

    val sessionsFlow: Flow<List<SessionSummaryRecord>> = dao.observeSessions().map { list ->
        list.map { it.toDomain() }
    }

    val phrasesFlow: Flow<List<SavedPhrase>> = dao.observePhrases().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun ensureProfileInitialized() {
        db.withTransaction {
            if (dao.getProfileOnce() == null) {
                dao.upsertProfile(UserProfileEntity())
            }
            energyRepository.ensureWalletInitializedInCurrentTransaction()
        }
    }

    suspend fun updateDisplayName(name: String) {
        val clean = name.trim().take(32).ifBlank { "Estudante" }
        val current = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertProfile(current.copy(displayName = clean))
    }

    suspend fun updateDailyGoal(sessionsPerDay: Int) {
        val clamped = sessionsPerDay.coerceIn(1, 3)
        val current = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertProfile(current.copy(dailyGoalSessions = clamped))
    }

    suspend fun updatePreferredLevel(level: CefrLevel) {
        val current = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertProfile(current.copy(preferredLevel = level.name))
    }

    suspend fun updateVoicePreferences(accent: VoiceAccent, speechRate: Float, autoPlay: Boolean) {
        val current = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertProfile(
            current.copy(
                accent = accent.name,
                speechRate = speechRate.coerceIn(0.6f, 1.3f),
                autoPlayAudio = autoPlay
            )
        )
    }

    suspend fun updateTheme(theme: ThemePreference) {
        val current = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertProfile(current.copy(themePreference = theme.name))
    }

    suspend fun updateUniverse(universe: AppUniverse, markChosen: Boolean = true) {
        val current = dao.getProfileOnce() ?: UserProfileEntity()
        dao.upsertProfile(
            current.copy(
                universe = universe.name,
                hasChosenUniverse = if (markChosen) true else current.hasChosenUniverse
            )
        )
    }

    suspend fun recordCompletedSession(
        scenario: Scenario,
        evaluation: SessionEvaluation,
        completedMissionTitles: List<String>,
        turnCount: Int,
        isDailyChallenge: Boolean
    ): Pair<SessionSummaryRecord, XpBreakdown> = db.withTransaction {
        val now = System.currentTimeMillis()
        val snapshot = TimeSnapshot(wallTimeMs = now, monotonicMs = null)
        val today = GamificationRules.todayKey(now)
        val currentEntity = dao.getProfileOnce() ?: UserProfileEntity()
        val currentProfile = currentEntity.toDomain()
        energyRepository.ensureWalletInitializedInCurrentTransaction(snapshot)

        val nextStreak = GamificationRules.calculateNextStreak(currentProfile, now)
        val nextLongest = maxOf(currentProfile.longestStreak, nextStreak)
        val todayCount = if (currentProfile.todayDate == today) {
            currentProfile.todaySessionsCount + 1
        } else {
            1
        }
        val xpBreakdown = GamificationRules.computeXpBreakdown(
            scenario = scenario,
            missionsCompleted = completedMissionTitles.size,
            isDailyChallenge = isDailyChallenge,
            newStreak = nextStreak
        )
        val nextCompletedIds = currentProfile.completedScenarioIds + scenario.id
        val nextTotalSessions = currentProfile.totalSessionsCompleted + 1
        val phraseCount = dao.getPhraseCount()
        val nextBadges = GamificationRules.evaluateUnlockedBadges(
            existing = currentProfile.unlockedBadges,
            totalSessions = nextTotalSessions,
            currentStreak = nextStreak,
            completedScenarioIds = nextCompletedIds,
            savedPhrasesCount = phraseCount,
            catalog = ScenarioCatalog.all
        )

        val levelBefore = GamificationRules.computeLevel(currentProfile.xpTotal).level
        val nextXpTotal = currentProfile.xpTotal + xpBreakdown.totalXp
        val levelAfter = GamificationRules.computeLevel(nextXpTotal).level

        dao.upsertProfile(
            currentEntity.copy(
                xpTotal = nextXpTotal,
                currentStreak = nextStreak,
                longestStreak = nextLongest,
                lastPracticeDate = today,
                todaySessionsCount = todayCount,
                todayDate = today,
                totalSessionsCompleted = nextTotalSessions,
                unlockedBadgesCsv = nextBadges.joinToString(",") { it.name },
                completedScenarioIdsCsv = nextCompletedIds.joinToString(",")
            )
        )

        if (levelAfter > levelBefore) {
            energyRepository.applyLevelUpInCurrentTransaction(
                levelBefore = levelBefore,
                levelAfter = levelAfter,
                idempotencyKey = "level_up:legacy_session:$now:$levelAfter",
                reason = "legacy_session_level_up",
                nowSnapshot = snapshot
            )
        }

        val recordEntity = SessionRecordEntity(
            scenarioId = scenario.id,
            scenarioTitlePt = scenario.titlePt,
            category = scenario.category.name,
            level = scenario.level.name,
            overallScore = evaluation.overallScore,
            fluencyScore = evaluation.fluencyScore,
            grammarScore = evaluation.grammarScore,
            vocabularyScore = evaluation.vocabularyScore,
            naturalnessScore = evaluation.naturalnessScore,
            xpEarned = xpBreakdown.totalXp,
            missionsCompletedCount = completedMissionTitles.size,
            totalMissions = scenario.missionsPt.size,
            turnCount = turnCount,
            summaryPt = evaluation.summaryPt,
            encouragementPt = evaluation.encouragementPt,
            correctionsJson = encodeCorrections(evaluation.corrections),
            usefulPhrasesJson = encodeUsefulPhrases(evaluation.usefulPhrases),
            completedMissionTitlesJson = encodeStringList(completedMissionTitles),
            isSampleAi = evaluation.isSampleAi,
            createdAtMs = now
        )
        val insertedId = dao.insertSession(recordEntity)
        recordEntity.copy(id = insertedId).toDomain() to xpBreakdown
    }

    suspend fun savePhrase(
        englishText: String,
        portugueseText: String,
        notePt: String,
        category: ScenarioCategory,
        sourceScenarioTitlePt: String
    ): Boolean {
        val cleanEn = englishText.trim()
        if (cleanEn.isBlank()) return false
        val existing = dao.findPhraseByEnglish(cleanEn)
        if (existing != null) return false

        dao.insertPhrase(
            SavedPhraseEntity(
                englishText = cleanEn,
                portugueseText = portugueseText.trim(),
                notePt = notePt.trim(),
                category = category.name,
                sourceScenarioTitlePt = sourceScenarioTitlePt.trim()
            )
        )

        val currentEntity = dao.getProfileOnce() ?: UserProfileEntity()
        val currentProfile = currentEntity.toDomain()
        val phraseCount = dao.getPhraseCount()
        val nextBadges = GamificationRules.evaluateUnlockedBadges(
            existing = currentProfile.unlockedBadges,
            totalSessions = currentProfile.totalSessionsCompleted,
            currentStreak = currentProfile.currentStreak,
            completedScenarioIds = currentProfile.completedScenarioIds,
            savedPhrasesCount = phraseCount,
            catalog = ScenarioCatalog.all
        )
        if (nextBadges != currentProfile.unlockedBadges) {
            dao.upsertProfile(
                currentEntity.copy(unlockedBadgesCsv = nextBadges.joinToString(",") { it.name })
            )
        }
        return true
    }

    suspend fun setPhraseMastered(
        phraseId: Long,
        mastered: Boolean,
        awardXp: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): PhraseMasteryOutcome = db.withTransaction {
        val phrase = dao.getPhraseById(phraseId)
            ?: return@withTransaction PhraseMasteryOutcome(mastered = false, xpAwarded = 0)
        dao.updatePhraseMastery(phraseId, mastered)

        val masteryRewardKey = "phrase_mastery:$phraseId"
        if (!mastered || !awardXp || dao.findRewardByKey(masteryRewardKey) != null) {
            return@withTransaction PhraseMasteryOutcome(mastered = mastered, xpAwarded = 0)
        }

        val inserted = dao.insertRewardIgnore(
            RewardLedgerEntity(
                rewardKey = masteryRewardKey,
                sessionId = "phrase:$phraseId",
                xpAwarded = GamificationRules.PHRASE_MASTER_XP,
                createdAtMs = nowMs
            )
        )
        if (inserted == -1L) {
            return@withTransaction PhraseMasteryOutcome(mastered = mastered, xpAwarded = 0)
        }

        val snapshot = TimeSnapshot(wallTimeMs = nowMs, monotonicMs = null)
        val currentEntity = dao.getProfileOnce() ?: UserProfileEntity()
        energyRepository.ensureWalletInitializedInCurrentTransaction(snapshot)

        val levelBefore = GamificationRules.computeLevel(currentEntity.xpTotal).level
        val nextXp = currentEntity.xpTotal + GamificationRules.PHRASE_MASTER_XP
        val levelAfter = GamificationRules.computeLevel(nextXp).level

        dao.upsertProfile(currentEntity.copy(xpTotal = nextXp))

        val levelUpOutcome = if (levelAfter > levelBefore) {
            energyRepository.applyLevelUpInCurrentTransaction(
                levelBefore = levelBefore,
                levelAfter = levelAfter,
                idempotencyKey = "level_up:$masteryRewardKey:$levelAfter",
                reason = "phrase_mastery_level_up",
                nowSnapshot = snapshot
            )
        } else null

        PhraseMasteryOutcome(
            mastered = mastered,
            xpAwarded = GamificationRules.PHRASE_MASTER_XP,
            levelUpOutcome = levelUpOutcome
        )
    }

    suspend fun deletePhrase(phraseId: Long) {
        dao.deletePhraseById(phraseId)
    }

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

    private fun SessionRecordEntity.toDomain(): SessionSummaryRecord {
        return SessionSummaryRecord(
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

    private fun SavedPhraseEntity.toDomain(): SavedPhrase {
        return SavedPhrase(
            id = id,
            englishText = englishText,
            portugueseText = portugueseText,
            notePt = notePt,
            category = ScenarioCategory.fromNameOrDefault(category),
            sourceScenarioTitlePt = sourceScenarioTitlePt,
            mastered = mastered,
            practiceCount = practiceCount,
            createdAtMs = createdAtMs
        )
    }

    private fun encodeCorrections(items: List<SessionCorrection>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("userSaid", item.userSaid)
                    put("betterVersion", item.betterVersion)
                    put("explanationPt", item.explanationPt)
                    put("kind", item.kind)
                    put("ruleId", item.ruleId)
                }
            )
        }
        return array.toString()
    }

    private fun decodeCorrections(raw: String): List<SessionCorrection> = runCatching {
        val array = JSONArray(raw)
        List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            SessionCorrection(
                userSaid = obj.optString("userSaid"),
                betterVersion = obj.optString("betterVersion"),
                explanationPt = obj.optString("explanationPt"),
                kind = obj.optString("kind", "grammar"),
                ruleId = obj.optString("ruleId", "")
            )
        }
    }.getOrDefault(emptyList())

    private fun encodeUsefulPhrases(items: List<RecommendedPhrase>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("english", item.english)
                    put("portuguese", item.portuguese)
                    put("contextPt", item.contextPt)
                }
            )
        }
        return array.toString()
    }

    private fun decodeUsefulPhrases(raw: String): List<RecommendedPhrase> = runCatching {
        val array = JSONArray(raw)
        List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            RecommendedPhrase(
                english = obj.optString("english"),
                portuguese = obj.optString("portuguese"),
                contextPt = obj.optString("contextPt")
            )
        }
    }.getOrDefault(emptyList())

    private fun encodeStringList(items: List<String>): String {
        val array = JSONArray()
        items.forEach { array.put(it) }
        return array.toString()
    }

    private fun decodeStringList(raw: String): List<String> = runCatching {
        val array = JSONArray(raw)
        List(array.length()) { i -> array.optString(i) }
    }.getOrDefault(emptyList())
}
