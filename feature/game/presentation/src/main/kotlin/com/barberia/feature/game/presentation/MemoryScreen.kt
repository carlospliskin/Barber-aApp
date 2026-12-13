package com.barberia.feature.game.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberTopBar
import com.barberia.core.designsystem.component.HaircutIcons
import com.barberia.core.designsystem.tap.OutlinedButton
import com.barberia.feature.game.domain.MemoryCard
import com.barberia.feature.game.domain.MemoryLevel
import com.barberia.feature.game.domain.MemoryScore
import org.koin.androidx.compose.koinViewModel

@Composable
fun MemoryRoute(onBack: () -> Unit, viewModel: MemoryViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Salir de la app pausa el reloj; al volver sigue la misma partida.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onIntent(MemoryIntent.Pause) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onIntent(MemoryIntent.Resume) }
    MemoryScreen(state, viewModel::onIntent, onBack)
}

@Composable
fun MemoryScreen(state: MemoryState, onIntent: (MemoryIntent) -> Unit, onBack: () -> Unit) {
    val game = state.game
    // Con una partida abierta, «atrás» regresa al menú de niveles (sin preguntar: solo era un juego).
    val back = if (game == null) onBack else ({ onIntent(MemoryIntent.ChooseLevel) })
    androidx.activity.compose.BackHandler(enabled = game != null) { onIntent(MemoryIntent.ChooseLevel) }
    Scaffold(topBar = { BarberTopBar(stringResource(R.string.memory_title), back) }) { pad ->
        // SMALL-1: alto que queda para el tablero (menos márgenes y el renglón de movimientos), para que quepa sin bajar.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().padding(pad)) {
            val boardHeight = maxHeight - BOARD_RESERVED
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (game == null) {
                    LevelMenu(state.best, onIntent)
                } else {
                    val haptic = LocalHapticFeedback.current
                    LaunchedEffect(game.lastMatch) {
                        if (game.lastMatch !=
                            null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    Text(
                        pluralStringResource(R.plurals.memory_status, game.moves, game.moves, clock(state.elapsedMs)),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Board(game.level, game.cards, boardHeight) { onIntent(MemoryIntent.Flip(it)) }
                    state.result?.let { r ->
                        Text(
                            pluralStringResource(
                                R.plurals.memory_done,
                                r.score.moves,
                                r.score.moves,
                                clock(r.score.millis),
                                "★".repeat(r.stars)
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        if (r.newRecord) Text(stringResource(R.string.memory_new_record), color = MaterialTheme.colorScheme.primary)
                        BarberButton(stringResource(R.string.memory_again), { onIntent(MemoryIntent.PlayAgain) }, Modifier.fillMaxWidth())
                        OutlinedButton(onClick = { onIntent(MemoryIntent.ChooseLevel) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.memory_change_level))
                        }
                        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.memory_exit)) }
                    }
                }
            }
        }
    }
}

/** Márgenes de arriba y abajo (16 + 16), el renglón de movimientos con letra grande y su separación. */
private val BOARD_RESERVED = 96.dp

/** Ancho entre alto de cada carta. */
private const val CARD_RATIO = 0.8f

@Composable
private fun LevelMenu(best: Map<MemoryLevel, MemoryScore>, onIntent: (MemoryIntent) -> Unit) {
    Text(stringResource(R.string.memory_intro), color = MaterialTheme.colorScheme.onSurfaceVariant)
    MemoryLevel.entries.forEach { level ->
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            BarberButton(stringResource(level.label()), { onIntent(MemoryIntent.Start(level)) }, Modifier.fillMaxWidth())
            val b = best[level]
            Text(
                if (b == null) {
                    stringResource(R.string.memory_no_record)
                } else {
                    pluralStringResource(R.plurals.memory_record, b.moves, b.moves, clock(b.millis))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun Board(level: MemoryLevel, cards: List<MemoryCard>, maxHeight: androidx.compose.ui.unit.Dp, onFlip: (Int) -> Unit) {
    // Centrado y con ancho máximo (en tableta no se estira); cada carta mide al menos 64 dp. SMALL-1: el ancho también
    // se limita por el alto, para que las filas quepan en un teléfono chico (4 × 5 en 360 × 640 dp).
    val gap = 8.dp
    val cardHeight = (maxHeight - gap * (level.rows - 1)) / level.rows
    val byHeight = cardHeight * CARD_RATIO * level.columns + gap * (level.columns - 1)
    Column(
        Modifier.widthIn(max = minOf(480.dp, byHeight)).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        cards.chunked(level.columns).forEachIndexed { row, line ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                line.forEachIndexed { col, card ->
                    val index = row * level.columns + col
                    CardTile(index, card, Modifier.weight(1f)) { onFlip(index) }
                }
            }
        }
    }
}

@Composable
private fun CardTile(index: Int, card: MemoryCard, modifier: Modifier, onClick: () -> Unit) {
    val n = index + 1
    val label = when {
        card.matched -> stringResource(R.string.memory_card_found, n, card.face.name)
        card.faceUp -> stringResource(R.string.memory_card_up, n, card.face.name)
        else -> stringResource(R.string.memory_card_down, n)
    }
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.sizeIn(minWidth = 64.dp, minHeight = 64.dp).aspectRatio(CARD_RATIO)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            }
            .clickable(enabled = !card.faceUp && !card.matched, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        // El dorso con el color de la barbería.
        color = if (card.faceUp || card.matched) cs.surfaceContainerHigh else cs.primary,
        border = if (card.matched) BorderStroke(2.dp, cs.primary) else null
    ) {
        if (card.faceUp || card.matched) {
            Column(Modifier.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                HaircutIcons.small(card.face.id)?.let { Image(painterResource(it), null, Modifier.weight(1f)) }
                if (card.matched) {
                    Text(
                        card.face.name,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Box(contentAlignment = Alignment.Center) {
                Text("?", style = MaterialTheme.typography.headlineMedium, color = cs.onPrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** GAME-1: entrada en Perfil → «Jugar memorama» (siempre). */
@Composable
fun MemoryEntryCard(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier.fillMaxWidth().clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.memory_entry), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.memory_entry_sub),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun MemoryLevel.label(): Int = when (this) {
    MemoryLevel.EASY -> R.string.memory_level_easy
    MemoryLevel.NORMAL -> R.string.memory_level_normal
    MemoryLevel.HARD -> R.string.memory_level_hard
}

/** 48 000 ms → «0:48». */
internal fun clock(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}
