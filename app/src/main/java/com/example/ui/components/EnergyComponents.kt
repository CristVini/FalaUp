package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.energy.EnergyFeedbackEvent
import com.example.data.energy.EnergyWalletUiState
import com.example.data.energy.MissionCostDisplay
import com.example.model.AppUniverse
import com.example.ui.theme.FalaUpSpacing
import com.example.ui.theme.FalaUpThemeTokens
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
fun energyLabelForUniverse(universe: AppUniverse): String = when (universe) {
    AppUniverse.HEROES -> stringResource(R.string.energy_name_heroes)
    AppUniverse.RPG -> stringResource(R.string.energy_name_rpg)
    AppUniverse.SPACE -> stringResource(R.string.energy_name_space)
}

fun energyIconForUniverse(universe: AppUniverse): ImageVector = when (universe) {
    AppUniverse.HEROES -> Icons.Rounded.Bolt
    AppUniverse.RPG -> Icons.Rounded.AutoAwesome
    AppUniverse.SPACE -> Icons.Rounded.BatteryChargingFull
}

fun formatCountdownMmSs(remainingSeconds: Long): String {
    val safe = remainingSeconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

@Composable
fun EnergyIndicator(
    wallet: EnergyWalletUiState,
    universe: AppUniverse,
    nowWallMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FalaUpThemeTokens.colors
    val shape: Shape = when (universe) {
        AppUniverse.HEROES -> RoundedCornerShape(4.dp)
        AppUniverse.RPG -> CutCornerShape(6.dp)
        AppUniverse.SPACE -> RoundedCornerShape(8.dp)
    }
    val empty = wallet.balance <= 0
    val accent = if (empty) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val container = if (empty) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    val onContainer = if (empty) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
    val label = energyLabelForUniverse(universe)
    val cdText = "$label: ${wallet.balance} de ${wallet.maxCapacity}"

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = FalaUpSpacing.touch)
            .clip(shape)
            .background(container)
            .border(
                width = if (universe == AppUniverse.HEROES) 2.dp else 1.2.dp,
                color = if (universe == AppUniverse.HEROES) ext.inkBorder else accent.copy(alpha = 0.55f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = cdText }
            .padding(horizontal = FalaUpSpacing.sm, vertical = FalaUpSpacing.sm)
            .testTag("energy_indicator"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FalaUpSpacing.micro)
    ) {
        Icon(
            imageVector = energyIconForUniverse(universe),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "${wallet.balance}/${wallet.maxCapacity}",
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFamily = if (universe == AppUniverse.SPACE) JetBrainsMonoFontFamily else MaterialTheme.typography.labelLarge.fontFamily
            ),
            color = onContainer,
            maxLines = 1
        )
        val remSec = wallet.remainingSecondsToNext(nowWallMs)
        if (!wallet.isFull && remSec > 0L) {
            Text(
                text = formatCountdownMmSs(remSec),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily
                ),
                color = onContainer.copy(alpha = 0.8f),
                maxLines = 1
            )
        }
    }
}

@Composable
fun EnergyMeter(
    balance: Int,
    maxCapacity: Int,
    universe: AppUniverse,
    modifier: Modifier = Modifier
) {
    val safeMax = maxCapacity.coerceAtLeast(1)
    val safeBalance = balance.coerceIn(0, safeMax)
    val ext = FalaUpThemeTokens.colors
    val label = energyLabelForUniverse(universe)
    val filledColor = if (safeBalance == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val cellShape: Shape = when (universe) {
        AppUniverse.HEROES -> RoundedCornerShape(3.dp)
        AppUniverse.RPG -> CutCornerShape(3.dp)
        AppUniverse.SPACE -> RoundedCornerShape(4.dp)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "$label: $safeBalance de $safeMax" },
        verticalArrangement = Arrangement.spacedBy(FalaUpSpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FalaUpSpacing.sm)
            ) {
                Icon(
                    imageVector = energyIconForUniverse(universe),
                    contentDescription = null,
                    tint = filledColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "$safeBalance / $safeMax",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = if (universe == AppUniverse.SPACE) JetBrainsMonoFontFamily else MaterialTheme.typography.titleMedium.fontFamily
                ),
                color = filledColor
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FalaUpSpacing.micro)
        ) {
            for (i in 0 until safeMax) {
                val active = i < safeBalance
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(12.dp)
                        .clip(cellShape)
                        .background(if (active) filledColor else emptyColor)
                        .then(
                            if (universe == AppUniverse.HEROES) {
                                Modifier.border(1.dp, ext.inkBorder, cellShape)
                            } else Modifier
                        )
                )
            }
        }
    }
}

@Composable
fun RechargeCountdown(
    wallet: EnergyWalletUiState,
    nowWallMs: Long,
    modifier: Modifier = Modifier
) {
    val remSec = wallet.remainingSecondsToNext(nowWallMs)
    val text = if (wallet.isFull || wallet.nextRechargeAtMs == null) {
        stringResource(R.string.energy_full_label)
    } else {
        stringResource(R.string.energy_countdown_label, formatCountdownMmSs(remSec))
    }

    Row(
        modifier = modifier.testTag("energy_countdown"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FalaUpSpacing.sm)
    ) {
        Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = null,
            tint = if (wallet.isFull) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFontFamily
            ),
            color = if (wallet.isFull) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EnergyCostBadge(
    costDisplay: MissionCostDisplay,
    universe: AppUniverse,
    modifier: Modifier = Modifier
) {
    val isFree = costDisplay.cost == 0
    val label = when {
        costDisplay.isResumeFree -> stringResource(R.string.energy_cost_resume_free)
        costDisplay.isFreeDailyAttempt -> stringResource(R.string.energy_cost_daily_free)
        costDisplay.cost == 1 -> stringResource(R.string.energy_cost_standard, 1)
        else -> stringResource(R.string.energy_cost_plural, costDisplay.cost)
    }
    val bg = if (isFree) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val fg = if (isFree) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer

    Row(
        modifier = modifier
            .clip(universeCardShape(universe, fallbackRadius = 10.dp))
            .background(bg)
            .padding(horizontal = FalaUpSpacing.sm, vertical = FalaUpSpacing.micro)
            .testTag("briefing_energy_cost_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FalaUpSpacing.micro)
    ) {
        Icon(
            imageVector = energyIconForUniverse(universe),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EnergyRewardFeedback(
    event: EnergyFeedbackEvent?,
    universe: AppUniverse,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = event != null,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = modifier
    ) {
        if (event != null) {
            val (icon, text) = when (event) {
                is EnergyFeedbackEvent.NaturalRecharge ->
                    Icons.Rounded.Schedule to "+${event.unitsGained} ${energyLabelForUniverse(universe)} recarregada (${event.newBalance}/${event.maxCapacity})"
                is EnergyFeedbackEvent.RewardedAdGranted ->
                    Icons.Rounded.CardGiftcard to "+${event.unitsGained} ${energyLabelForUniverse(universe)} obtida (${event.newBalance}/${event.maxCapacity})"
                is EnergyFeedbackEvent.TechnicalRefundGranted ->
                    Icons.Rounded.Replay to "Estorno técnico: +${event.unitsRestored} energia restaurada (${event.newBalance}/${event.maxCapacity})"
                is EnergyFeedbackEvent.InfoNotice ->
                    energyIconForUniverse(universe) to event.messagePt
            }
            Surface(
                shape = universeCardShape(universe, 12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FalaUpSpacing.md, vertical = FalaUpSpacing.sm)
                    .testTag("energy_feedback_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = FalaUpSpacing.md, vertical = FalaUpSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FalaUpSpacing.sm)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
