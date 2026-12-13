package com.barberia.feature.game.presentation

import com.barberia.feature.game.domain.CardFace
import com.barberia.feature.game.domain.MemoryLevel
import com.barberia.feature.game.domain.MemoryScore
import com.barberia.feature.game.domain.SaveScoreUseCase
import com.barberia.feature.game.domain.testing.FakeBestScoreStore
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MemoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private val pool = (1..16).flatMap { c -> (1..3).map { n -> CardFace("c${c}_$n", "Corte $c.$n", "cat$c") } }
    private val store = FakeBestScoreStore()
    private fun vm(seed: Int = 1) =
        MemoryViewModel(memoryDeck(pool, Random(seed)), SaveScoreUseCase(store)) { dispatcher.scheduler.currentTime }

    private fun MemoryViewModel.pairs() = state.value.game!!.cards.indices.groupBy { state.value.game!!.cards[it].face.id }.values.toList()

    private fun MemoryViewModel.send(i: MemoryIntent) {
        onIntent(i)
        scope.runCurrent()
    }

    @Test fun `GAME-1 partida completa - reloj, movimientos, estrellas y record`() {
        val vm = vm()
        vm.send(MemoryIntent.Start(MemoryLevel.EASY))
        assertEquals(12, vm.state.value.game!!.cards.size)
        scope.advanceTimeBy(5_000)
        scope.runCurrent()
        assertEquals(5_000, vm.state.value.elapsedMs)
        vm.pairs().forEach { (a, b) ->
            vm.send(MemoryIntent.Flip(a))
            vm.send(MemoryIntent.Flip(b))
        }
        val r = vm.state.value.result!!
        assertEquals(MemoryScore(6, 5_000), r.score)
        assertEquals(3, r.stars)
        assertTrue(r.newRecord)
        assertEquals(MemoryScore(6, 5_000), kotlinx.coroutines.runBlocking { store.best(MemoryLevel.EASY) })
    }

    @Test fun `GAME-1 dos distintas se ocultan a los 0_8 s y mientras tanto no se voltea otra`() {
        val vm = vm()
        vm.send(MemoryIntent.Start(MemoryLevel.EASY))
        val (a, b, c) = vm.pairs()
        vm.send(MemoryIntent.Flip(a[0]))
        vm.send(MemoryIntent.Flip(b[0]))
        vm.send(MemoryIntent.Flip(c[0]))
        assertFalse(vm.state.value.game!!.cards[c[0]].faceUp)
        scope.advanceTimeBy(799)
        scope.runCurrent()
        assertTrue(vm.state.value.game!!.cards[a[0]].faceUp)
        scope.advanceTimeBy(1)
        scope.runCurrent()
        assertFalse(vm.state.value.game!!.cards[a[0]].faceUp)
        assertEquals(1, vm.state.value.game!!.moves)
    }

    @Test fun `GAME-1 salir de la app pausa el reloj y al volver sigue`() {
        val vm = vm()
        vm.send(MemoryIntent.Start(MemoryLevel.EASY))
        scope.advanceTimeBy(3_000)
        vm.send(MemoryIntent.Pause)
        scope.advanceTimeBy(60_000)
        vm.send(MemoryIntent.Resume)
        scope.advanceTimeBy(2_000)
        scope.runCurrent()
        assertEquals(5_000, vm.state.value.elapsedMs)
    }

    @Test fun `GAME-1 otra vez reparte de nuevo y elegir nivel regresa al menu`() {
        val vm = vm()
        vm.send(MemoryIntent.Start(MemoryLevel.NORMAL))
        val first = vm.state.value.game!!.cards.map { it.face.id }
        vm.pairs().take(1).forEach { (a, b) ->
            vm.send(MemoryIntent.Flip(a))
            vm.send(MemoryIntent.Flip(b))
        }
        vm.send(MemoryIntent.PlayAgain)
        assertEquals(MemoryLevel.NORMAL, vm.state.value.game!!.level)
        assertEquals(0, vm.state.value.game!!.moves)
        assertEquals(0, vm.state.value.elapsedMs)
        assertNotEquals(first, vm.state.value.game!!.cards.map { it.face.id })
        vm.send(MemoryIntent.ChooseLevel)
        assertNull(vm.state.value.game)
    }

    @Test fun `GAME-1 el menu muestra el record de cada nivel`() {
        kotlinx.coroutines.runBlocking { store.save(MemoryLevel.HARD, MemoryScore(20, 70_000)) }
        val vm = vm()
        scope.runCurrent()
        assertEquals(MemoryScore(20, 70_000), vm.state.value.best[MemoryLevel.HARD])
    }
}
