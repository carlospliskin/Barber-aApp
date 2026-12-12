package com.barberia.feature.booking.presentation.client

import com.barberia.feature.booking.presentation.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** NAV-5: la barra de abajo del cliente como en el lienzo. */
class ClientTabsTest {
    @Test fun `el cliente tiene las cinco del lienzo`() {
        assertEquals(
            listOf(ClientTab.HOME, ClientTab.BOOK, ClientTab.APPOINTMENTS, ClientTab.REWARDS, ClientTab.PROFILE),
            clientTabs(rewardsEnabled = true)
        )
    }

    @Test fun `si la barberia apago los premios no hay pestana Premios (NAV-5-b)`() {
        assertEquals(
            listOf(ClientTab.HOME, ClientTab.BOOK, ClientTab.APPOINTMENTS, ClientTab.PROFILE),
            clientTabs(rewardsEnabled = false)
        )
    }

    @Test fun `los nombres son Inicio, Reservar, Mis citas, Premios y Perfil`() {
        assertEquals(
            listOf(
                R.string.client_tab_home,
                R.string.client_tab_book,
                R.string.client_tab_appointments,
                R.string.client_tab_rewards,
                R.string.client_tab_profile
            ),
            ClientTab.entries.map { clientTabLabel(it) }
        )
    }

    @Test fun `Reservar abre el flujo de reserva en vez de quedarse como pestana`() {
        assertTrue(ClientTab.BOOK.opensBooking)
        assertFalse(ClientTab.entries.filter { it != ClientTab.BOOK }.any { it.opensBooking })
    }
}
