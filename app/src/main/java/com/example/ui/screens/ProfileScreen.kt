package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GamificationRules
import com.example.data.energy.EnergyWalletUiState
import com.example.model.AppUniverse
import com.example.model.BadgeId
import com.example.model.CefrLevel
import com.example.model.ThemePreference
import com.example.model.UserProfile
import com.example.model.VoiceAccent
import com.example.ui.components.EnergyMeter
import com.example.ui.components.RechargeCountdown
import com.example.ui.components.TactileCard
import com.example.ui.components.UniverseMascot
import com.example.ui.components.UniverseOptionCard
import com.example.ui.theme.FalaUpThemeTokens

@Composable
fun ProfileScreen(
    profile: UserProfile,
    savedPhrasesCount: Int,
    energyWallet: EnergyWalletUiState = EnergyWalletUiState(),
    nowWallMs: Long = System.currentTimeMillis(),
    onOpenEnergySheet: () -> Unit = {},
    onUpdateName: (String) -> Unit,
    onUpdateUniverse: (AppUniverse) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onUpdatePreferredLevel: (CefrLevel) -> Unit,
    onUpdateVoice: (VoiceAccent, Float, Boolean) -> Unit,
    onUpdateTheme: (ThemePreference) -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 24.dp),
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val levelInfo = GamificationRules.computeLevel(profile.xpTotal, profile.universe)
    val streak = GamificationRules.effectiveStreak(profile)
    var showNameDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.profile_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
            )
        }

        // Student Identity + Level Progress
        item {
            TactileCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        UniverseMascot(
                            universe = profile.universe,
                            size = 56.dp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Nível ${levelInfo.level} • ${levelInfo.titlePt}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${profile.universe.labelPt} • ${profile.universe.worldNamePt}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showNameDialog = true },
                        modifier = Modifier.testTag("profile_edit_name_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.profile_edit_name),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${profile.xpTotal} XP total",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Próximo nível: ${levelInfo.nextLevelXp} XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { levelInfo.progress },
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.secondaryContainer,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                )
            }
        }

        // Energy Capacity & Progression Card
        item {
            TactileCard(
                onClick = onOpenEnergySheet,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_energy_card")
            ) {
                EnergyMeter(
                    balance = energyWallet.balance,
                    maxCapacity = energyWallet.maxCapacity,
                    universe = profile.universe
                )
                Spacer(Modifier.height(8.dp))
                RechargeCountdown(wallet = energyWallet, nowWallMs = nowWallMs)
                val nextLevelCap = energyWallet.nextLevelMaxCapacity()
                if (nextLevelCap != null && levelInfo.level < GamificationRules.maxLevel) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Nível ${levelInfo.level + 1}: capacidade máxima sobe para $nextLevelCap (+1 energia)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("profile_energy_next_cap")
                    )
                }
            }
        }

        // Stats 2x2
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMiniCard(
                        icon = Icons.Rounded.LocalFireDepartment,
                        value = "$streak",
                        label = "Ofensiva atual",
                        tint = ext.streakFlame,
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniCard(
                        icon = Icons.Rounded.EmojiEvents,
                        value = "${profile.longestStreak}",
                        label = "Melhor ofensiva",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMiniCard(
                        icon = Icons.Rounded.ChatBubble,
                        value = "${profile.totalSessionsCompleted}",
                        label = "Conversas",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniCard(
                        icon = Icons.Rounded.Bookmark,
                        value = "$savedPhrasesCount",
                        label = "Frases salvas",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Thematic Universe Switcher (Heróis / RPG / Espacial)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Escolha sua temática",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    text = "Troque cores, mascote e títulos da sua trilha quando quiser:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                AppUniverse.entries.forEach { uni ->
                    UniverseOptionCard(
                        universe = uni,
                        selected = profile.universe == uni,
                        onClick = { onUpdateUniverse(uni) },
                        modifier = Modifier.testTag("profile_universe_${uni.name.lowercase()}")
                    )
                }
            }
        }

        // Achievements / Badges Wall
        item {
            TactileCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.profile_badges),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${profile.unlockedBadges.size}/${BadgeId.entries.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Spacer(Modifier.height(16.dp))
                val badgeRows = BadgeId.entries.chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    badgeRows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { badge ->
                                val unlocked = badge in profile.unlockedBadges
                                BadgeTile(
                                    badge = badge,
                                    unlocked = unlocked,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Study Preferences
        item {
            TactileCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.profile_daily_goal),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3).forEach { goal ->
                        FilterChip(
                            selected = profile.dailyGoalSessions == goal,
                            onClick = { onUpdateDailyGoal(goal) },
                            label = { Text("$goal ${if (goal == 1) "conversa" else "conversas"}/dia") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("profile_goal_$goal")
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.profile_level),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CefrLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = profile.preferredLevel == lvl,
                            onClick = { onUpdatePreferredLevel(lvl) },
                            label = { Text(lvl.shortLabelPt) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.profile_voice_prefs),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoiceAccent.entries.forEach { acc ->
                        FilterChip(
                            selected = profile.accent == acc,
                            onClick = { onUpdateVoice(acc, profile.speechRate, profile.autoPlayAudio) },
                            label = { Text("${acc.labelPt} (${acc.shortLabel})") }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = profile.speechRate < 0.9f,
                        onClick = { onUpdateVoice(profile.accent, 0.75f, profile.autoPlayAudio) },
                        label = { Text(stringResource(R.string.briefing_speed_slow)) }
                    )
                    FilterChip(
                        selected = profile.speechRate >= 0.9f,
                        onClick = { onUpdateVoice(profile.accent, 1.0f, profile.autoPlayAudio) },
                        label = { Text(stringResource(R.string.briefing_speed_normal)) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.profile_autoplay),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = profile.autoPlayAudio,
                        onCheckedChange = { checked ->
                            onUpdateVoice(profile.accent, profile.speechRate, checked)
                        }
                    )
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.profile_theme),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemePreference.entries.forEach { pref ->
                        FilterChip(
                            selected = profile.themePreference == pref,
                            onClick = { onUpdateTheme(pref) },
                            label = { Text(pref.labelPt) },
                            modifier = Modifier.testTag("profile_theme_${pref.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Local mode & Firebase status info card
        item {
            TactileCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = ext.demoBannerBg,
                borderColor = ext.demoBannerBorder
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.ai_demo_profile_title),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(R.string.ai_demo_profile_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showNameDialog) {
        var draft by remember(profile.displayName) { mutableStateOf(profile.displayName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text(stringResource(R.string.profile_edit_name)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(32) },
                    singleLine = true,
                    label = { Text("Seu nome") }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateName(draft)
                        showNameDialog = false
                    }
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun StatMiniCard(
    icon: ImageVector,
    value: String,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    TactileCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        cornerRadius = 16.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BadgeTile(
    badge: BadgeId,
    unlocked: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val (icon, color) = when (badge) {
        BadgeId.FIRST_CONVERSATION -> Icons.Rounded.Mic to MaterialTheme.colorScheme.primary
        BadgeId.STREAK_3 -> Icons.Rounded.LocalFireDepartment to ext.streakFlame
        BadgeId.STREAK_7 -> Icons.Rounded.Whatshot to MaterialTheme.colorScheme.secondary
        BadgeId.TRAVEL_EXPLORER -> Icons.Rounded.Flight to ext.travel
        BadgeId.CAREER_READY -> Icons.Rounded.Work to ext.work
        BadgeId.PHRASE_COLLECTOR -> Icons.Rounded.Bookmark to ext.daily
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (unlocked) color.copy(alpha = 0.13f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            )
            .border(
                1.dp,
                if (unlocked) color.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 8.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (unlocked) color else MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (unlocked) icon else Icons.Rounded.Lock,
                contentDescription = badge.titlePt,
                tint = if (unlocked) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = badge.titlePt,
            style = MaterialTheme.typography.labelSmall,
            color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}
