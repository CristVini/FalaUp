package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.energy.EnergyWalletUiState
import com.example.model.AppUniverse
import com.example.model.CefrLevel
import com.example.model.Scenario
import com.example.model.ScenarioCategory
import com.example.ui.components.EnergyIndicator
import com.example.ui.components.LevelBadgePill
import com.example.ui.components.PersonaAvatar
import com.example.ui.components.TactileButton
import com.example.ui.components.TactileCard
import com.example.ui.components.categoryAccentColor
import com.example.ui.components.categorySoftColor
import com.example.ui.viewmodel.CatalogFilterState

@Composable
fun ScenariosScreen(
    scenarios: List<Scenario>,
    filterState: CatalogFilterState,
    dailyChallengeId: String,
    bestScores: Map<String, Int>,
    universe: AppUniverse = AppUniverse.HEROES,
    energyWallet: EnergyWalletUiState = EnergyWalletUiState(),
    nowWallMs: Long = System.currentTimeMillis(),
    onOpenEnergySheet: () -> Unit = {},
    onSelectCategory: (ScenarioCategory?) -> Unit,
    onSelectLevel: (CefrLevel?) -> Unit,
    onSearchChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onOpenScenario: (Scenario, Boolean) -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 24.dp),
    modifier: Modifier = Modifier
) {
    val filtered by remember(scenarios, filterState) {
        derivedStateOf {
            val q = filterState.searchQuery.trim().lowercase()
            scenarios.filter { item ->
                val catOk = filterState.selectedCategory == null || item.category == filterState.selectedCategory
                val lvlOk = filterState.selectedLevel == null || item.level == filterState.selectedLevel
                val queryOk = q.isBlank() ||
                    item.titlePt.lowercase().contains(q) ||
                    item.subtitlePt.lowercase().contains(q) ||
                    item.personaName.lowercase().contains(q) ||
                    item.category.labelPt.lowercase().contains(q)
                catOk && lvlOk && queryOk
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("scenarios_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.scenarios_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.scenarios_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                EnergyIndicator(
                    wallet = energyWallet,
                    universe = universe,
                    nowWallMs = nowWallMs,
                    onClick = onOpenEnergySheet
                )
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = filterState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.scenarios_search_hint),
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (filterState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scenarios_search_input")
            )
        }

        // Category chips
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    CategoryFilterPill(
                        label = stringResource(R.string.scenarios_filter_all),
                        selected = filterState.selectedCategory == null,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onSelectCategory(null) },
                        modifier = Modifier.testTag("filter_cat_all")
                    )
                }
                items(ScenarioCategory.entries) { cat ->
                    CategoryFilterPill(
                        label = cat.labelPt,
                        selected = filterState.selectedCategory == cat,
                        accent = categoryAccentColor(cat),
                        onClick = {
                            onSelectCategory(if (filterState.selectedCategory == cat) null else cat)
                        },
                        modifier = Modifier.testTag("filter_cat_${cat.name.lowercase()}")
                    )
                }
            }
        }

        // CEFR level chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterState.selectedLevel == null,
                        onClick = { onSelectLevel(null) },
                        label = { Text("Todos os níveis") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("filter_level_all")
                    )
                }
                items(CefrLevel.entries) { lvl ->
                    FilterChip(
                        selected = filterState.selectedLevel == lvl,
                        onClick = {
                            onSelectLevel(if (filterState.selectedLevel == lvl) null else lvl)
                        },
                        label = { Text(lvl.labelPt) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        modifier = Modifier.testTag("filter_level_${lvl.name.lowercase()}")
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                TactileCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(24.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SearchOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = stringResource(R.string.scenarios_empty_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.scenarios_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        TactileButton(
                            text = stringResource(R.string.scenarios_clear_filters),
                            onClick = onClearFilters,
                            height = 48.dp,
                            modifier = Modifier.testTag("scenarios_clear_filters_btn")
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { scenario ->
                val best = bestScores[scenario.id]
                val isDaily = scenario.id == dailyChallengeId
                ScenarioListCard(
                    scenario = scenario,
                    bestScore = best,
                    isDailyChallenge = isDaily,
                    onClick = { onOpenScenario(scenario, isDaily) },
                    modifier = Modifier.testTag("scenario_card_${scenario.id}")
                )
            }
        }
    }
}

@Composable
private fun CategoryFilterPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) accent else MaterialTheme.colorScheme.surface)
            .border(
                1.5.dp,
                if (selected) accent else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ScenarioListCard(
    scenario: Scenario,
    bestScore: Int?,
    isDailyChallenge: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccentColor(scenario.category)
    val soft = categorySoftColor(scenario.category)

    TactileCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        borderColor = if (isDailyChallenge) MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
        else MaterialTheme.colorScheme.outline,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 88.dp, height = 88.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(soft)
            ) {
                Image(
                    painter = painterResource(id = scenario.category.bannerRes),
                    contentDescription = scenario.titlePt,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.92f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = scenario.defaultAccent.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = scenario.category.labelPt.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    if (isDailyChallenge) {
                        Text(
                            text = "• DESAFIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (bestScore != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "$bestScore%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Text(
                    text = scenario.titlePt,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = scenario.subtitlePt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PersonaAvatar(
                        initials = scenario.personaInitials,
                        category = scenario.category,
                        size = 24.dp
                    )
                    Text(
                        text = scenario.personaName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LevelBadgePill(level = scenario.level)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${scenario.estimatedMinutes}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "+${scenario.baseXp}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}
