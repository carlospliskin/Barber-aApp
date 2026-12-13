package com.barberia.feature.game.presentation

import androidx.lifecycle.viewModelScope
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.feature.game.domain.CardFace
import com.barberia.feature.game.domain.MemoryGame
import com.barberia.feature.game.domain.MemoryLevel
import com.barberia.feature.game.domain.MemoryScore
import com.barberia.feature.game.domain.PickCards
import com.barberia.feature.game.domain.SaveScoreUseCase
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class MemoryResult(val score: MemoryScore, val stars: Int, val newRecord: Boolean)

data class MemoryState(
    val game: MemoryGame? = null,
    val elapsedMs: Long = 0,
    val result: MemoryResult? = null,
    /** Récord de cada nivel (para el menú). */
    val best: Map<MemoryLevel, MemoryScore> = emptyMap()
) : UiState

sealed interface MemoryIntent : UiIntent {
    data class Start(val level: MemoryLevel) : MemoryIntent
    data class Flip(val index: Int) : MemoryIntent
    data object PlayAgain : MemoryIntent
    data object ChooseLevel : MemoryIntent

    /** La app se fue al fondo: el reloj se detiene. */
    data object Pause : MemoryIntent
    data object Resume : MemoryIntent
}

sealed interface MemoryEffect : UiEffect

/** GAME-1: de dónde salen las cartas y el azar (fijo en debug/QA para Maestro). */
interface MemoryDeck {
    val pool: List<CardFace>
    val random: Random
}

fun memoryDeck(pool: List<CardFace>, random: Random): MemoryDeck = object : MemoryDeck {
    override val pool = pool
    override val random = random
}

/** GAME-1: reloj monótono en ms (en el teléfono, `SystemClock.elapsedRealtime`). */
fun interface GameClock {
    fun now(): Long
}

/**
 * GAME-1: el memorama. El tiempo se cuenta con [clock] (monótono, inyectado) solo mientras la app está al frente.
 * Girar la pantalla no pierde nada: el estado vive en el ViewModel.
 */
class MemoryViewModel(private val deck: MemoryDeck, private val saveScore: SaveScoreUseCase, private val clock: GameClock) :
    MviViewModel<MemoryState, MemoryIntent, MemoryEffect>(MemoryState()) {

    private var accumulated = 0L
    private var runningSince: Long? = null
    private var paused = false
    private var ticker: Job? = null
    private var hider: Job? = null

    init {
        launchInScope { loadBest() }
    }

    private suspend fun loadBest() {
        val store = saveScore.store
        val best = MemoryLevel.entries.mapNotNull { l -> store.best(l)?.let { l to it } }.toMap()
        setState { copy(best = best) }
    }

    override suspend fun handleIntent(intent: MemoryIntent) {
        when (intent) {
            is MemoryIntent.Start -> start(intent.level)

            MemoryIntent.PlayAgain -> currentState.game?.level?.let { start(it) }

            MemoryIntent.ChooseLevel -> {
                stopClock()
                hider?.cancel()
                setState { copy(game = null, result = null, elapsedMs = 0) }
            }

            is MemoryIntent.Flip -> flip(intent.index)

            MemoryIntent.Pause -> {
                paused = true
                runningSince?.let { accumulated += clock.now() - it }
                runningSince = null
            }

            MemoryIntent.Resume -> {
                paused = false
                val g = currentState.game
                if (g != null && !g.finished && runningSince == null) runningSince = clock.now()
            }
        }
    }

    private fun start(level: MemoryLevel) {
        hider?.cancel()
        val game = MemoryGame.deal(level, PickCards.pick(level, deck.pool, deck.random), deck.random)
        accumulated = 0
        runningSince = if (paused) null else clock.now()
        setState { copy(game = game, result = null, elapsedMs = 0) }
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (true) {
                delay(TICK_MS)
                if (runningSince != null) setState { copy(elapsedMs = elapsed()) }
            }
        }
    }

    private fun elapsed(): Long = accumulated + (runningSince?.let { clock.now() - it } ?: 0)

    private fun stopClock() {
        accumulated = elapsed()
        runningSince = null
        ticker?.cancel()
    }

    private suspend fun flip(index: Int) {
        val g = currentState.game ?: return
        val next = g.flip(index)
        if (next === g) return
        setState { copy(game = next) }
        if (next.blocked) {
            hider = viewModelScope.launch {
                delay(HIDE_MS)
                setState { copy(game = game?.hide()) }
            }
        }
        if (next.finished) {
            stopClock()
            val score = MemoryScore(next.moves, accumulated)
            val record = saveScore(next.level, score)
            setState { copy(elapsedMs = score.millis, result = MemoryResult(score, next.level.stars(next.moves), record)) }
            loadBest()
        }
    }

    private companion object {
        const val TICK_MS = 1_000L
        const val HIDE_MS = 800L
    }
}
