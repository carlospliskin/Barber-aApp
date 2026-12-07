package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.ShopTheme
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.ChangeShopThemeUseCase
import com.barberia.feature.booking.domain.usecase.ObserveShopThemeUseCase
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** T1: el dueño elige los colores de su barbería; su equipo y sus clientes la ven así. */
class ShopThemeTest {
    private val repo = FakeBookingRepository().apply {
        barbershops["t1"] = Barbershop("t1", "Gold", ZoneId.of("America/Mexico_City"), null)
    }
    private val change = ChangeShopThemeUseCase(repo)
    private val observe = ObserveShopThemeUseCase(repo)

    @Test fun `una barberia sin tema elegido es Obsidiana y oro`() = runTest {
        assertEquals(ShopTheme.OBSIDIAN, ShopTheme.DEFAULT)
        assertEquals(ShopTheme.OBSIDIAN, repo.barbershops["t1"]!!.theme)
        assertEquals(ShopTheme.OBSIDIAN, observe("t1").first())
    }

    @Test fun `sin barberia (cliente sin elegir) se usa el tema por defecto`() = runTest {
        assertEquals(ShopTheme.DEFAULT, observe(null).first())
    }

    @Test fun `el dueno cambia el tema y se ve al momento`() = runTest {
        assertEquals(AppResult.Success(Unit), change("t1", ShopTheme.POLE_CLASSIC))
        assertEquals(ShopTheme.POLE_CLASSIC, repo.barbershops["t1"]!!.theme)
        assertEquals(ShopTheme.POLE_CLASSIC, observe("t1").first())
    }

    @Test fun `el mismo tema no escribe nada`() = runTest {
        assertEquals(AppResult.Success(Unit), change("t1", ShopTheme.OBSIDIAN))
        assertEquals(0, repo.themeWrites)
    }

    @Test fun `si falla la escritura se avisa`() = runTest {
        repo.failure = BookingFailure.NoConnection
        assertEquals(AppResult.Failure(BookingFailure.NoConnection), change("t1", ShopTheme.WHISKY))
    }

    @Test fun `una clave desconocida (version vieja o dato roto) cae en el tema por defecto`() {
        assertEquals(ShopTheme.DEFAULT, ShopTheme.fromKey("NEON"))
        assertEquals(ShopTheme.DEFAULT, ShopTheme.fromKey(null))
        assertEquals(ShopTheme.WINE, ShopTheme.fromKey("WINE"))
    }

    @Test fun `la lista de las reglas de Firestore es la misma`() {
        val rules = java.io.File("../../../firebase/firestore.rules").readText()
        val fromRules = Regex("function validTheme\\(t\\) \\{\\s*return t in \\[([^\\]]+)]").find(rules)!!.groupValues[1]
            .split(',').map { it.trim().trim('\'') }.filter { it.isNotEmpty() }
        assertEquals(ShopTheme.entries.map { it.name }, fromRules)
    }
}
