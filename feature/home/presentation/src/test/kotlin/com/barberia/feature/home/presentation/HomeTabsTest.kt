package com.barberia.feature.home.presentation

import org.junit.Assert.assertEquals
import org.junit.Test

/** NAV-3: la barra de abajo del lienzo. */
class HomeTabsTest {
    @Test fun `el dueno tiene las cinco del lienzo`() {
        assertEquals(
            listOf(HomeTab.TODAY, HomeTab.AGENDA, HomeTab.SERVICES, HomeTab.CLIENTS, HomeTab.SETTINGS),
            homeTabs(isOwner = true)
        )
    }

    @Test fun `el barbero sigue con Hoy y Ajustes`() {
        assertEquals(listOf(HomeTab.TODAY, HomeTab.SETTINGS), homeTabs(isOwner = false))
    }

    @Test fun `para el dueno Ajustes se llama Mas y Mis servicios se llama Catalogo`() {
        assertEquals(R.string.home_tab_more, tabLabel(HomeTab.SETTINGS, isOwner = true))
        assertEquals(R.string.home_tab_settings, tabLabel(HomeTab.SETTINGS, isOwner = false))
        assertEquals(R.string.home_tab_catalog, tabLabel(HomeTab.SERVICES, isOwner = true))
        assertEquals(R.string.home_tab_agenda, tabLabel(HomeTab.AGENDA, isOwner = true))
        assertEquals(R.string.home_tab_clients, tabLabel(HomeTab.CLIENTS, isOwner = true))
    }
}
