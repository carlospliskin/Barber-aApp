package com.barberia.feature.game.domain

import kotlin.random.Random

/** GAME-1: tablero de cada nivel. Estrellas: ≤ 1.5 movimientos por par ★★★; ≤ 13/6 por par ★★ (Fácil: 9 y 13). */
enum class MemoryLevel(val pairs: Int, val columns: Int) {
    EASY(6, 3),
    NORMAL(8, 4),
    HARD(10, 4);

    val rows: Int get() = pairs * 2 / columns

    fun stars(moves: Int): Int = when {
        moves * 2 <= pairs * 3 -> 3
        moves * 6 <= pairs * 13 + 5 -> 2
        else -> 1
    }
}

/** Lo que muestra una carta: un corte o una barba. Los de la misma [category] se parecen. */
data class CardFace(val id: String, val name: String, val category: String)

data class MemoryCard(val face: CardFace, val faceUp: Boolean = false, val matched: Boolean = false)

/** GAME-1: elige las caras de la partida. Fácil y Normal: una por categoría (nunca dos parecidas). */
object PickCards {
    fun pick(level: MemoryLevel, pool: List<CardFace>, random: Random): List<CardFace> = when (level) {
        MemoryLevel.EASY, MemoryLevel.NORMAL ->
            pool.groupBy { it.category }.values.shuffled(random).take(level.pairs).map { it.random(random) }

        // Difícil: la mitad sale en pares de la misma categoría (Low / Mid / High Fade): hay que fijarse.
        MemoryLevel.HARD -> {
            val alike = pool.groupBy { it.category }.values.filter { it.size >= 2 }.shuffled(random)
                .take(level.pairs / 4).flatMap { it.shuffled(random).take(2) }
            alike + (pool - alike.toSet()).shuffled(random).take(level.pairs - alike.size)
        }
    }.shuffled(random)
}

/**
 * GAME-1: una partida. Inmutable: cada toque regresa la partida nueva (o la misma si el toque no cuenta).
 * Dos cartas distintas a la vista bloquean el tablero hasta [hide].
 */
data class MemoryGame(
    val level: MemoryLevel,
    val cards: List<MemoryCard>,
    val moves: Int = 0,
    /** Las cartas volteadas que aún no forman par (0, 1 o 2). */
    val showing: List<Int> = emptyList(),
    /** El último par encontrado (para vibrar y anunciarlo). */
    val lastMatch: Pair<Int, Int>? = null
) {
    val blocked: Boolean get() = showing.size == 2
    val finished: Boolean get() = cards.all { it.matched }
    val matchedPairs: Int get() = cards.count { it.matched } / 2

    fun flip(index: Int): MemoryGame {
        val card = cards.getOrNull(index) ?: return this
        if (blocked || card.faceUp || card.matched) return this
        val up = cards.toMutableList().also { it[index] = card.copy(faceUp = true) }
        if (showing.isEmpty()) return copy(cards = up, showing = listOf(index))
        val other = showing.single()
        return if (up[other].face.id == card.face.id) {
            up[other] = up[other].copy(matched = true)
            up[index] = up[index].copy(matched = true)
            copy(cards = up, moves = moves + 1, showing = emptyList(), lastMatch = other to index)
        } else {
            copy(cards = up, moves = moves + 1, showing = listOf(other, index))
        }
    }

    /** Voltea de nuevo las dos distintas (después de 0.8 s). */
    fun hide(): MemoryGame {
        if (!blocked) return this
        val down = cards.toMutableList().also { list -> showing.forEach { list[it] = list[it].copy(faceUp = false) } }
        return copy(cards = down, showing = emptyList())
    }

    companion object {
        fun deal(level: MemoryLevel, faces: List<CardFace>, random: Random): MemoryGame {
            require(faces.size == level.pairs) { "El nivel ${level.name} lleva ${level.pairs} pares" }
            return MemoryGame(level, (faces + faces).shuffled(random).map { MemoryCard(it) })
        }
    }
}

/** GAME-1: resultado de una partida. Mejor = menos movimientos; si empatan, menos tiempo. */
data class MemoryScore(val moves: Int, val millis: Long) {
    fun beats(other: MemoryScore?): Boolean = other == null || moves < other.moves || (moves == other.moves && millis < other.millis)
}

/** GAME-1: récord por nivel, solo en el teléfono. */
interface BestScoreStore {
    suspend fun best(level: MemoryLevel): MemoryScore?
    suspend fun save(level: MemoryLevel, score: MemoryScore)
}

/** Guarda el resultado solo si mejora el récord del nivel; dice si fue récord. */
class SaveScoreUseCase(val store: BestScoreStore) {
    suspend operator fun invoke(level: MemoryLevel, score: MemoryScore): Boolean {
        if (!score.beats(store.best(level))) return false
        store.save(level, score)
        return true
    }
}
