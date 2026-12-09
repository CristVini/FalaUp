package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GamificationRules
import com.example.data.ScenarioCatalog
import com.example.data.energy.EnergyWalletUiState
import com.example.model.AppUniverse
import com.example.model.Scenario
import com.example.model.ScenarioCategory
import com.example.model.SessionSummaryRecord
import com.example.model.UserProfile
import com.example.ui.components.ComicBookPageTrail
import com.example.ui.components.ComicDailyStrip
import com.example.ui.components.ComicHeroSplash
import com.example.ui.components.ComicIssueHeader
import com.example.ui.components.EnergyIndicator
import com.example.ui.components.RpgActScrollHeader
import com.example.ui.components.RpgCharacterSheetHero
import com.example.ui.components.RpgTavernQuestBoard
import com.example.ui.components.SciFiEpisodeTimeline
import com.example.ui.components.SciFiMissionBriefBar
import com.example.ui.components.SciFiSeasonHeader
import com.example.ui.components.SciFiSeasonSelector
import com.example.ui.components.SciFiSpotlightHero
import com.example.ui.components.StarRatingRow
import com.example.ui.components.StreakPill
import com.example.ui.components.TabletopMapTrail
import com.example.ui.components.TactileCard
import com.example.ui.components.UniverseSwitchPill
import com.example.ui.components.XpPill
import com.example.ui.components.categoryAccentColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    profile: UserProfile,
    dailyChallenge: Scenario,
    bestScores: Map<String, Int>,
    lastSession: SessionSummaryRecord?,
    energyWallet: EnergyWalletUiState = EnergyWalletUiState(),
    nowWallMs: Long = System.currentTimeMillis(),
    onOpenEnergySheet: () -> Unit = {},
    onOpenScenario: (Scenario, Boolean) -> Unit,
    onSelectCategory: (ScenarioCategory) -> Unit,
    onOpenUniversePicker: () -> Unit,
    onOpenSessionRecord: (SessionSummaryRecord) -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 24.dp),
    modifier: Modifier = Modifier
) {
    val universe = profile.universe
    val levelInfo = GamificationRules.computeLevel(profile.xpTotal, universe)
    val effectiveStreak = GamificationRules.effectiveStreak(profile)
    val todayCount = GamificationRules.effectiveTodaySessions(profile)

    val nextScenario = remember(profile.completedScenarioIds, dailyChallenge) {
        ScenarioCatalog.all.firstOrNull { it.id !in profile.completedScenarioIds }
            ?: dailyChallenge
    }
    val nextEpisodeCode = remember(nextScenario) {
        val seasonIdx = ScenarioCategory.entries.indexOf(nextScenario.category).coerceAtLeast(0) + 1
        val epList = ScenarioCatalog.all.filter { it.category == nextScenario.category }
        val epIdx = epList.indexOfFirst { it.id == nextScenario.id }.coerceAtLeast(0) + 1
        "S0${seasonIdx}E0$epIdx"
    }

    // Sci-Fi streaming season filter (null = show all seasons T1..T4)
    var selectedSeasonName by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedSeason = selectedSeasonName?.let { ScenarioCategory.fromNameOrDefault(it) }

    val visibleCategories = if (universe == AppUniverse.SPACE && selectedSeason != null) {
        listOf(selectedSeason)
    } else {
        ScenarioCategory.entries
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
            // ── Top Adaptive HUD Bar ─────────────────────────────────────────
            item(key = "hud_bar") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UniverseSwitchPill(
                        universe = universe,
                        onClick = onOpenUniversePicker,
                        modifier = Modifier.testTag("home_universe_switch_pill")
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EnergyIndicator(
                            wallet = energyWallet,
                            universe = universe,
                            nowWallMs = nowWallMs,
                            onClick = onOpenEnergySheet
                        )
                        StreakPill(
                            streak = effectiveStreak,
                            modifier = Modifier.testTag("home_streak_pill")
                        )
                        XpPill(
                            xpTotal = profile.xpTotal,
                            modifier = Modifier.testTag("home_xp_pill")
                        )
                    }
                }
            }

            // ── Hero Banner (Medium-Specific!) ───────────────────────────────
            item(key = "hero_${universe.name}") {
                when (universe) {
                    AppUniverse.HEROES -> ComicHeroSplash(
                        profile = profile,
                        levelInfo = levelInfo
                    )
                    AppUniverse.RPG -> RpgCharacterSheetHero(
                        profile = profile,
                        levelInfo = levelInfo,
                        effectiveStreak = effectiveStreak
                    )
                    AppUniverse.SPACE -> SciFiSpotlightHero(
                        profile = profile,
                        levelInfo = levelInfo,
                        nextScenario = nextScenario,
                        nextEpisodeCode = nextEpisodeCode,
                        onContinueNext = {
                            onOpenScenario(nextScenario, nextScenario.id == dailyChallenge.id)
                        }
                    )
                }
            }

            // ── Daily Goal + Daily Challenge (Medium-Specific!) ──────────────
            item(key = "daily_${universe.name}") {
                when (universe) {
                    AppUniverse.HEROES -> ComicDailyStrip(
                        todayCount = todayCount,
                        dailyGoal = profile.dailyGoalSessions,
                        dailyChallenge = dailyChallenge,
                        onStartDaily = { onOpenScenario(dailyChallenge, true) }
                    )
                    AppUniverse.RPG -> RpgTavernQuestBoard(
                        todayCount = todayCount,
                        dailyGoal = profile.dailyGoalSessions,
                        dailyChallenge = dailyChallenge,
                        onStartDaily = { onOpenScenario(dailyChallenge, true) }
                    )
                    AppUniverse.SPACE -> SciFiMissionBriefBar(
                        todayCount = todayCount,
                        dailyGoal = profile.dailyGoalSessions,
                        dailyChallenge = dailyChallenge,
                        onStartDaily = { onOpenScenario(dailyChallenge, true) }
                    )
                }
            }

            // ── Optional Last Session Resume Card ────────────────────────────
            if (lastSession != null) {
                item(key = "last_session") {
                    LastSessionResumeCard(
                        universe = universe,
                        lastSession = lastSession,
                        onClick = { onOpenSessionRecord(lastSession) }
                    )
                }
            }

            // ── Season Selector Pills (Sci-Fi Series mode only) ──────────────
            if (universe == AppUniverse.SPACE) {
                item(key = "scifi_season_selector") {
                    SciFiSeasonSelector(
                        selectedSeason = selectedSeason,
                        onSelectSeason = { chosen -> selectedSeasonName = chosen?.name }
                    )
                }
            }

            // ── Unique Signature Mission Trail per Universe ──────────────────
            visibleCategories.forEach { category ->
                val unitIdx = ScenarioCategory.entries.indexOf(category)
                val unitScenarios = ScenarioCatalog.all.filter { it.category == category }
                val doneCount = unitScenarios.count { it.id in profile.completedScenarioIds }
                val unitTitle = universe.categoryUnitNamesPt[category] ?: category.labelPt

                when (universe) {
                    AppUniverse.HEROES -> {
                        item(key = "hq_header_${category.name}") {
                            ComicIssueHeader(
                                issueNumber = unitIdx + 1,
                                title = unitTitle,
                                categoryLabel = category.labelPt,
                                doneCount = doneCount,
                                totalCount = unitScenarios.size,
                                category = category,
                                onClickCatalog = { onSelectCategory(category) },
                                modifier = Modifier.testTag("home_unit_${category.name.lowercase()}")
                            )
                        }
                        item(key = "hq_page_${category.name}") {
                            ComicBookPageTrail(
                                scenarios = unitScenarios,
                                category = category,
                                completedIds = profile.completedScenarioIds,
                                nextScenarioId = nextScenario.id,
                                dailyChallengeId = dailyChallenge.id,
                                bestScores = bestScores,
                                unitIdx = unitIdx,
                                onOpenScenario = onOpenScenario
                            )
                        }
                    }

                    AppUniverse.RPG -> {
                        item(key = "rpg_header_${category.name}") {
                            RpgActScrollHeader(
                                actIndex = unitIdx,
                                title = unitTitle,
                                categoryLabel = category.labelPt,
                                doneCount = doneCount,
                                totalCount = unitScenarios.size,
                                category = category,
                                onClickCatalog = { onSelectCategory(category) },
                                modifier = Modifier.testTag("home_unit_${category.name.lowercase()}")
                            )
                        }
                        item(key = "rpg_map_${category.name}") {
                            TabletopMapTrail(
                                scenarios = unitScenarios,
                                category = category,
                                completedIds = profile.completedScenarioIds,
                                nextScenarioId = nextScenario.id,
                                dailyChallengeId = dailyChallenge.id,
                                bestScores = bestScores,
                                unitIdx = unitIdx,
                                onOpenScenario = onOpenScenario
                            )
                        }
                    }

                    AppUniverse.SPACE -> {
                        item(key = "scifi_header_${category.name}") {
                            SciFiSeasonHeader(
                                seasonNumber = unitIdx + 1,
                                title = unitTitle,
                                categoryLabel = category.labelPt,
                                doneCount = doneCount,
                                totalCount = unitScenarios.size,
                                category = category,
                                onClickCatalog = { onSelectCategory(category) },
                                modifier = Modifier.testTag("home_unit_${category.name.lowercase()}")
                            )
                        }
                        item(key = "scifi_eps_${category.name}") {
                            SciFiEpisodeTimeline(
                                seasonNumber = unitIdx + 1,
                                scenarios = unitScenarios,
                                category = category,
                                completedIds = profile.completedScenarioIds,
                                nextScenarioId = nextScenario.id,
                                dailyChallengeId = dailyChallenge.id,
                                bestScores = bestScores,
                                onOpenScenario = onOpenScenario
                            )
                        }
                    }
                }
            }
        }
}

@Composable
private fun LastSessionResumeCard(
    universe: AppUniverse,
    lastSession: SessionSummaryRecord,
    onClick: () -> Unit
) {
    val label = when (universe) {
        AppUniverse.HEROES -> "ÚLTIMO QUADRO LIDO"
        AppUniverse.RPG -> "ÚLTIMO ENCONTRO"
        AppUniverse.SPACE -> "ASSISTIDO RECENTEMENTE"
    }
    TactileCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_last_session_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = categoryAccentColor(lastSession.category)
                )
                Text(
                    text = lastSession.scenarioTitlePt,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StarRatingRow(stars = lastSession.stars, starSize = 16.dp)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${lastSession.overallScore}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}
