package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ChatMessage
import com.example.model.Scenario
import com.example.model.TipSeverity
import com.example.ui.components.PersonaAvatar

@Composable
internal fun AiMessageBubble(
    message: ChatMessage,
    scenario: Scenario,
    isTranslated: Boolean,
    isSaved: Boolean,
    speakingId: String?,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    onToggleTranslate: () -> Unit,
    onSave: () -> Unit
) {
    val isPlayingNormal = speakingId == message.id
    val isPlayingSlow = speakingId == "${message.id}_slow"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        PersonaAvatar(
            initials = scenario.personaInitials,
            category = scenario.category,
            size = 32.dp,
            modifier = Modifier.padding(top = 4.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.widthIn(max = 320.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            ) {
                Text(
                    text = scenario.personaName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (message.isSampleAi) {
                    Text(
                        text = "• ${stringResource(R.string.ai_demo_badge)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(
                    topStart = 4.dp,
                    topEnd = 16.dp,
                    bottomStart = 16.dp,
                    bottomEnd = 16.dp
                ),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                tonalElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = message.textEn,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    AnimatedVisibility(
                        visible = isTranslated && !message.translationPt.isNullOrBlank(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = message.translationPt.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiniBubbleAction(
                            icon = if (isPlayingNormal) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                            label = stringResource(R.string.roleplay_listen),
                            active = isPlayingNormal,
                            activeColor = MaterialTheme.colorScheme.primary,
                            onClick = onSpeakNormal
                        )
                        MiniBubbleAction(
                            icon = if (isPlayingSlow) Icons.Rounded.Stop else Icons.Rounded.SlowMotionVideo,
                            label = stringResource(R.string.roleplay_listen_slow),
                            active = isPlayingSlow,
                            activeColor = MaterialTheme.colorScheme.tertiary,
                            onClick = onSpeakSlow
                        )
                        if (!message.translationPt.isNullOrBlank()) {
                            MiniBubbleAction(
                                icon = Icons.Rounded.Translate,
                                label = if (isTranslated) {
                                    stringResource(R.string.roleplay_hide_translation)
                                } else {
                                    stringResource(R.string.roleplay_translate)
                                },
                                active = isTranslated,
                                activeColor = MaterialTheme.colorScheme.tertiary,
                                onClick = onToggleTranslate,
                                modifier = Modifier.testTag("translate_btn_${message.id}")
                            )
                        }
                        MiniBubbleAction(
                            icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            label = if (isSaved) "" else "",
                            contentDesc = if (isSaved) {
                                stringResource(R.string.roleplay_saved_phrase)
                            } else {
                                stringResource(R.string.roleplay_save_phrase)
                            },
                            active = isSaved,
                            activeColor = MaterialTheme.colorScheme.secondary,
                            onClick = onSave
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun UserMessageBubble(
    message: ChatMessage,
    isTipExpanded: Boolean,
    isBetterVersionSaved: Boolean,
    speakingId: String?,
    onToggleTip: () -> Unit,
    onSpeakBetterVersion: (String) -> Unit,
    onSaveBetterVersion: (english: String, notePt: String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 4.dp,
                bottomStart = 16.dp,
                bottomEnd = 16.dp
            ),
            color = MaterialTheme.colorScheme.primary
        ) {
            Text(
                text = message.textEn,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }

        // Discrete per-turn tip chip (collapsed by default!)
        val tip = message.tip
        if (tip != null) {
            Spacer(Modifier.height(4.dp))
            if (tip.severity == TipSeverity.NATURAL) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.roleplay_tip_natural),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            } else {
                Column(
                    modifier = Modifier.widthIn(max = 310.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
                                RoundedCornerShape(50)
                            )
                            .clickable(onClick = onToggleTip)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("tip_chip_${message.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (tip.severity == TipSeverity.STYLE_TIP || tip.isStyleOnly) {
                                stringResource(R.string.roleplay_tip_style)
                            } else {
                                stringResource(R.string.roleplay_tip_available)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = if (isTipExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = isTipExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        val tipSpeakId = "tip_${message.id}"
                        Surface(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (tip.severity == TipSeverity.STYLE_TIP || tip.isStyleOnly) {
                                        stringResource(R.string.roleplay_tip_style_label)
                                    } else {
                                        stringResource(R.string.roleplay_tip_better_label)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                                Text(
                                    text = tip.naturalVersionEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = tip.explanationPt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MiniBubbleAction(
                                        icon = if (speakingId == tipSpeakId) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                        label = stringResource(R.string.roleplay_listen),
                                        active = speakingId == tipSpeakId,
                                        activeColor = MaterialTheme.colorScheme.tertiary,
                                        onClick = { onSpeakBetterVersion(tipSpeakId) }
                                    )
                                    MiniBubbleAction(
                                        icon = if (isBetterVersionSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        label = if (isBetterVersionSaved) {
                                            stringResource(R.string.roleplay_saved_phrase)
                                        } else {
                                            stringResource(R.string.roleplay_save_phrase)
                                        },
                                        active = isBetterVersionSaved,
                                        activeColor = MaterialTheme.colorScheme.secondary,
                                        onClick = {
                                            onSaveBetterVersion(tip.naturalVersionEn, tip.explanationPt)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniBubbleAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    contentDesc: String? = null,
    modifier: Modifier = Modifier
) {
    val bg = if (active) activeColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    val fg = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc ?: label.ifEmpty { null },
            tint = fg,
            modifier = Modifier.size(15.dp)
        )
        if (label.isNotEmpty()) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}
