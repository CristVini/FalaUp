package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ads.RewardedAdState
import com.example.data.energy.EnergyWalletUiState
import com.example.data.energy.LevelUpEnergyOutcome
import com.example.model.AppUniverse
import com.example.ui.theme.FalaUpSpacing
import com.example.ui.theme.FalaUpThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnergyRechargeSheet(
    wallet: EnergyWalletUiState,
    universe: AppUniverse,
    nowWallMs: Long,
    adState: RewardedAdState,
    isDebugAdSimulation: Boolean,
    onWatchRewardedAd: () -> Unit,
    onPracticeVocabulary: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        EnergyRechargeSheetContent(
            wallet = wallet,
            universe = universe,
            nowWallMs = nowWallMs,
            adState = adState,
            isDebugAdSimulation = isDebugAdSimulation,
            isInsufficientContext = false,
            requiredCost = 0,
            onWatchRewardedAd = onWatchRewardedAd,
            onPracticeVocabulary = onPracticeVocabulary,
            onDismiss = onDismiss
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsufficientEnergySheet(
    wallet: EnergyWalletUiState,
    universe: AppUniverse,
    nowWallMs: Long,
    requiredCost: Int,
    adState: RewardedAdState,
    isDebugAdSimulation: Boolean,
    onWatchRewardedAd: () -> Unit,
    onPracticeVocabulary: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        EnergyRechargeSheetContent(
            wallet = wallet,
            universe = universe,
            nowWallMs = nowWallMs,
            adState = adState,
            isDebugAdSimulation = isDebugAdSimulation,
            isInsufficientContext = true,
            requiredCost = requiredCost,
            onWatchRewardedAd = onWatchRewardedAd,
            onPracticeVocabulary = onPracticeVocabulary,
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun EnergyRechargeSheetContent(
    wallet: EnergyWalletUiState,
    universe: AppUniverse,
    nowWallMs: Long,
    adState: RewardedAdState,
    isDebugAdSimulation: Boolean,
    isInsufficientContext: Boolean,
    requiredCost: Int,
    onWatchRewardedAd: () -> Unit,
    onPracticeVocabulary: () -> Unit,
    onDismiss: () -> Unit
) {
    val rechargeMinutes = (wallet.rechargeIntervalSeconds / 60L).toInt().coerceAtLeast(1)
    val effectiveGain = wallet.effectiveAdGain
    val gainWord = if (effectiveGain == 1) "energia" else "energias"
    val adBusy = adState is RewardedAdState.Loading || adState is RewardedAdState.Showing
    val canOfferAd = !wallet.isFull &&
        wallet.remainingAdsToday > 0 &&
        effectiveGain > 0 &&
        adState !is RewardedAdState.Unavailable

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = FalaUpSpacing.md)
            .padding(bottom = FalaUpSpacing.lg)
            .testTag(if (isInsufficientContext) "insufficient_energy_sheet" else "energy_recharge_sheet"),
        verticalArrangement = Arrangement.spacedBy(FalaUpSpacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FalaUpSpacing.micro)) {
                Text(
                    text = if (isInsufficientContext) {
                        stringResource(R.string.energy_insufficient_title)
                    } else {
                        stringResource(R.string.energy_sheet_title)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isInsufficientContext) {
                    Text(
                        text = stringResource(R.string.energy_insufficient_body, requiredCost),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(FalaUpSpacing.touch)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close)
                )
            }
        }

        TactileCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ) {
            EnergyMeter(
                balance = wallet.balance,
                maxCapacity = wallet.maxCapacity,
                universe = universe
            )
            Spacer(Modifier.height(FalaUpSpacing.sm))
            RechargeCountdown(wallet = wallet, nowWallMs = nowWallMs)
            Spacer(Modifier.height(FalaUpSpacing.sm))
            Text(
                text = stringResource(R.string.energy_sheet_recharge_rule, rechargeMinutes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Ad status & rewarded recharge action (never shown when energy is full!)
        if (!wallet.isFull) {
            Column(verticalArrangement = Arrangement.spacedBy(FalaUpSpacing.sm)) {
                Text(
                    text = stringResource(
                        R.string.energy_sheet_ads_quota,
                        wallet.remainingAdsToday,
                        wallet.maxAdsPerDay
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (adState is RewardedAdState.Unavailable) {
                    AdStatusNoticeBox(
                        text = adState.reasonPt,
                        isError = false
                    )
                } else if (adState is RewardedAdState.Failed) {
                    AdStatusNoticeBox(
                        text = adState.reasonPt,
                        isError = true
                    )
                } else if (adState is RewardedAdState.Cancelled) {
                    AdStatusNoticeBox(
                        text = "Anúncio cancelado antes da conclusão.",
                        isError = false
                    )
                }

                if (wallet.remainingAdsToday <= 0) {
                    AdStatusNoticeBox(
                        text = stringResource(R.string.energy_sheet_ad_limit),
                        isError = false
                    )
                } else if (adState !is RewardedAdState.Unavailable) {
                    if (isDebugAdSimulation) {
                        Text(
                            text = stringResource(R.string.energy_sheet_ad_debug_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    if (adBusy) {
                        Surface(
                            shape = universeCardShape(universe, 12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("energy_ad_loading_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = FalaUpSpacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(FalaUpSpacing.sm))
                                Text(
                                    text = if (adState is RewardedAdState.Showing) {
                                        stringResource(R.string.energy_sheet_ad_showing)
                                    } else {
                                        stringResource(R.string.energy_sheet_ad_loading)
                                    },
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                        }
                    } else if (canOfferAd) {
                        TactileButton(
                            text = stringResource(R.string.energy_sheet_watch_ad_cta, effectiveGain, gainWord),
                            leadingIcon = Icons.Rounded.SmartDisplay,
                            containerColor = MaterialTheme.colorScheme.secondary,
                            ledgeColor = FalaUpThemeTokens.colors.secondaryLedge,
                            onClick = onWatchRewardedAd,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("energy_watch_ad_button")
                        )
                    }
                }
            }
        } else {
            AdStatusNoticeBox(
                text = "Capacidade no máximo! Você pode iniciar qualquer missão disponível.",
                isError = false,
                icon = Icons.Rounded.CheckCircle
            )
        }

        // Free vocabulary shortcut always available
        OutlinedButton(
            onClick = onPracticeVocabulary,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(FalaUpSpacing.touch)
                .testTag("energy_vocab_shortcut_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Bookmark,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(FalaUpSpacing.sm))
            Text(stringResource(R.string.energy_sheet_vocab_cta))
        }
    }
}

@Composable
private fun AdStatusNoticeBox(
    text: String,
    isError: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.ErrorOutline
) {
    val bg = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(FalaUpSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FalaUpSpacing.sm)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = fg
        )
    }
}

@Composable
fun LevelUpEnergyCelebration(
    outcome: LevelUpEnergyOutcome,
    universe: AppUniverse,
    onDismiss: () -> Unit
) {
    val ext = FalaUpThemeTokens.colors
    val energyName = energyLabelForUniverse(universe)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = universeCardShape(universe, 24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (universe == AppUniverse.HEROES) 2.5.dp else 1.5.dp,
                    color = ext.inkBorder,
                    shape = universeCardShape(universe, 24.dp)
                )
                .testTag("level_up_energy_dialog")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(colors = listOf(ext.bannerStart, ext.bannerEnd))
                        )
                        .padding(FalaUpSpacing.lg),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(FalaUpSpacing.sm)
                    ) {
                        UniverseMascot(universe = universe, size = 80.dp, showVoiceAura = true)
                        Text(
                            text = stringResource(R.string.energy_level_up_title, outcome.newLevel),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FalaUpSpacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(FalaUpSpacing.md)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FalaUpSpacing.sm)
                    ) {
                        Icon(
                            imageVector = energyIconForUniverse(universe),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "$energyName restaurada: ${outcome.restoredBalance}/${outcome.newMaxCapacity}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.energy_level_up_capacity,
                            outcome.previousMaxCapacity,
                            outcome.newMaxCapacity
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    TactileButton(
                        text = stringResource(R.string.energy_level_up_cta),
                        leadingIcon = Icons.Rounded.PlayArrow,
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("level_up_dismiss_button")
                    )
                }
            }
        }
    }
}
