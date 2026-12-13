package com.barberia.feature.game.presentation

import android.os.SystemClock
import com.barberia.core.designsystem.component.HaircutIcons
import com.barberia.feature.catalog.domain.model.Haircuts
import com.barberia.feature.game.domain.CardFace
import com.barberia.feature.game.domain.SaveScoreUseCase
import kotlin.random.Random
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** GAME-1: las cartas salen de los cortes y barbas que ya trae la app (con su ícono). */
object MemoryFaces {
    fun pool(): List<CardFace> = Haircuts.categories.flatMap { cat ->
        Haircuts.cutsOf(cat).filter { HaircutIcons.small(it.id) != null }.map { CardFace(it.id, it.name, cat.id) }
    }.distinctBy { it.id }
}

/**
 * @param fixedSeed en debug/QA un reparto fijo (Maestro sabe dónde está cada par); en release, al azar.
 */
fun gamePresentationModule(fixedSeed: Int? = null) = module {
    factory { SaveScoreUseCase(get()) }
    factory<MemoryDeck> { memoryDeck(MemoryFaces.pool(), fixedSeed?.let(::Random) ?: Random.Default) }
    single<GameClock> { GameClock { SystemClock.elapsedRealtime() } }
    viewModelOf(::MemoryViewModel)
}
