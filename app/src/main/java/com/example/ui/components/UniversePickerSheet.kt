package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AppUniverse
import com.example.ui.theme.BangersFontFamily
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.ComicCaptionYellow
import com.example.ui.theme.ComicCobalt
import com.example.ui.theme.ComicCrimson
import com.example.ui.theme.ComicInk
import com.example.ui.theme.ComicNewsprintLight
import com.example.ui.theme.ComicYellow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RpgAmberGold
import com.example.ui.theme.RpgBrassLight
import com.example.ui.theme.RpgForest
import com.example.ui.theme.RpgPlum
import com.example.ui.theme.RpgSepiaInk
import com.example.ui.theme.RpgSepiaMuted
import com.example.ui.theme.RpgSheetLight
import com.example.ui.theme.RpgWaxCrimson
import com.example.ui.theme.SciFiCinemaBg
import com.example.ui.theme.SciFiCinemaBorder
import com.example.ui.theme.SciFiCoral
import com.example.ui.theme.SciFiTealDark
import com.example.ui.theme.SpaceGroteskFontFamily

/**
 * Interactive universe picker where each option card visually morphs into its own real medium:
 * - Heróis: mini Pop-Art Comic Book Panel (Bangers font, halftone dots, hard ink shadow)
 * - RPG: mini Tabletop Parchment Sheet (Cinzel font, antique double-rule border, wax seal dot)
 * - Sci-Fi: mini Dark Streaming Series Poster (Space Grotesk + JetBrains Mono, starfield, play cue)
 */
@Composable
fun UniversePickerDialog(
    currentUniverse: AppUniverse,
    isFirstTime: Boolean,
    onConfirm: (AppUniverse) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember(currentUniverse) { mutableStateOf(currentUniverse) }
    val confirmBg = when (selected) {
        AppUniverse.HEROES -> ComicCobalt
        AppUniverse.RPG -> RpgForest
        AppUniverse.SPACE -> SciFiCoral
    }
    val confirmLedge = when (selected) {
        AppUniverse.HEROES -> ComicInk
        AppUniverse.RPG -> Color(0xFF16472B)
        AppUniverse.SPACE -> Color(0xFFC43A18)
    }

    Dialog(
        onDismissRequest = { if (!isFirstTime) onDismiss() else onConfirm(selected) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.8.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (!isFirstTime) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(48.dp)
                                .testTag("universe_picker_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fechar"
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isFirstTime) 8.dp else 40.dp,
                                vertical = 8.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isFirstTime) "Escolha sua experiência" else "Trocar experiência visual",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Cada universo muda a trilha, as fontes, os cartões e o mascote. Você pode alternar quando quiser!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppUniverse.entries.forEach { universe ->
                        UniverseOptionCard(
                            universe = universe,
                            selected = selected == universe,
                            onClick = { selected = universe },
                            modifier = Modifier.testTag("universe_option_${universe.name.lowercase()}")
                        )
                    }
                }

                TactileButton(
                    text = when (selected) {
                        AppUniverse.HEROES -> if (isFirstTime) "Abrir HQ de Heróis!" else "Usar estilo Quadrinho"
                        AppUniverse.RPG -> if (isFirstTime) "Entrar na Mesa de RPG!" else "Usar estilo RPG de Mesa"
                        AppUniverse.SPACE -> if (isFirstTime) "Iniciar Série Sci-Fi!" else "Usar estilo Série Sci-Fi"
                    },
                    containerColor = confirmBg,
                    ledgeColor = confirmLedge,
                    contentColor = Color.White,
                    leadingIcon = universeIcon(selected),
                    onClick = { onConfirm(selected) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("universe_confirm_button")
                )
            }
        }
    }
}

@Composable
fun UniverseOptionCard(
    universe: AppUniverse,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (universe) {
        AppUniverse.HEROES -> ComicPreviewOptionCard(selected = selected, onClick = onClick, modifier = modifier)
        AppUniverse.RPG -> RpgPreviewOptionCard(selected = selected, onClick = onClick, modifier = modifier)
        AppUniverse.SPACE -> SciFiPreviewOptionCard(selected = selected, onClick = onClick, modifier = modifier)
    }
}

@Composable
private fun ComicPreviewOptionCard(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(6.dp)
    Box(modifier = modifier.fillMaxWidth().padding(end = 4.dp, bottom = 4.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 4.dp)
                .clip(shape)
                .background(if (selected) ComicCrimson else ComicInk)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(ComicNewsprintLight)
                .border(if (selected) 3.dp else 2.2.dp, if (selected) ComicCrimson else ComicInk, shape)
                .clickable(onClick = onClick)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val step = 11.dp.toPx()
                for (r in 0..4) {
                    for (c in 0..6) {
                        drawCircle(
                            color = ComicCobalt.copy(alpha = 0.12f),
                            radius = (1.5f - r * 0.2f).coerceAtLeast(0.6f).dp.toPx(),
                            center = Offset(size.width - c * step - 6.dp.toPx(), r * step + 6.dp.toPx())
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.linearGradient(listOf(ComicCobalt, ComicCrimson)))
                        .border(2.dp, ComicInk, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    UniverseMascot(universe = AppUniverse.HEROES, size = 56.dp, animate = selected)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .background(ComicCaptionYellow, RoundedCornerShape(4.dp))
                            .border(1.3.dp, ComicInk, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = AppUniverse.HEROES.formatLabelPt,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                            color = ComicInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${AppUniverse.HEROES.labelPt.uppercase()} • ${AppUniverse.HEROES.worldNamePt.uppercase()}",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = BangersFontFamily,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 0.9.sp
                        ),
                        color = ComicInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = AppUniverse.HEROES.taglinePt,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF3E4454)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(ComicCobalt, ComicYellow, ComicCrimson).forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(c, RoundedCornerShape(2.dp))
                                    .border(1.dp, ComicInk, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selecionado",
                        tint = ComicCrimson,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RpgPreviewOptionCard(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = CutCornerShape(10.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFFC7B28A))
            .padding(bottom = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(RpgSheetLight)
                .border(if (selected) 2.5.dp else 1.5.dp, if (selected) RpgForest else RpgBrassLight, shape)
                .clickable(onClick = onClick)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val inset = 5.dp.toPx()
                drawRect(
                    color = RpgBrassLight.copy(alpha = 0.45f),
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                    style = Stroke(0.9.dp.toPx())
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CutCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(RpgForest, RpgPlum)))
                        .border(1.8.dp, RpgAmberGold, CutCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    UniverseMascot(universe = AppUniverse.RPG, size = 56.dp, animate = selected)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "✦ ${AppUniverse.RPG.formatLabelPt} ✦",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CinzelFontFamily,
                            letterSpacing = 0.8.sp
                        ),
                        color = RpgWaxCrimson,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${AppUniverse.RPG.labelPt} • ${AppUniverse.RPG.worldNamePt}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CinzelFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = RpgSepiaInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = AppUniverse.RPG.taglinePt,
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = RpgSepiaMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(RpgForest, RpgWaxCrimson, RpgAmberGold).forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CutCornerShape(3.dp))
                                    .background(c)
                            )
                        }
                    }
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selecionado",
                        tint = RpgForest,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SciFiPreviewOptionCard(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.horizontalGradient(listOf(SciFiCinemaBg, Color(0xFF102A4C)))
            )
            .border(
                width = if (selected) 2.2.dp else 1.1.dp,
                color = if (selected) SciFiTealDark else SciFiCinemaBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            listOf(0.25f to 0.2f, 0.55f to 0.16f, 0.82f to 0.28f, 0.72f to 0.76f).forEach { (fx, fy) ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.4f),
                    radius = 1.2.dp.toPx(),
                    center = Offset(size.width * fx, size.height * fy)
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0A192E))
                    .border(1.dp, SciFiTealDark.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                UniverseMascot(universe = AppUniverse.SPACE, size = 56.dp, animate = selected)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "● ${AppUniverse.SPACE.formatLabelPt}  S01–S04",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = SciFiCoral,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${AppUniverse.SPACE.labelPt} • ${AppUniverse.SPACE.worldNamePt}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = AppUniverse.SPACE.taglinePt,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB3C4E0)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(SciFiTealDark, SciFiCoral, Color(0xFF818CF8)).forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(c)
                        )
                    }
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selecionado",
                    tint = SciFiTealDark,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}
