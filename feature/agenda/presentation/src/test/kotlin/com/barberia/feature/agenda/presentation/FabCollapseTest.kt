package com.barberia.feature.agenda.presentation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.barberia.feature.agenda.presentation.agenda.FabCollapse
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** SMALL-1-b: «+ Agendar cliente» se encoge al bajar la lista y vuelve con texto al subir. */
class FabCollapseTest {
    private fun FabCollapse.scroll(dy: Float) = onPreScroll(Offset(0f, dy), NestedScrollSource.UserInput)

    @Test fun `empieza con texto`() = assertTrue(FabCollapse().expanded)

    @Test fun `al bajar la lista se encoge y al subir vuelve el texto`() {
        val fab = FabCollapse()
        fab.scroll(-30f) // el dedo sube: la lista baja
        assertFalse(fab.expanded)
        fab.scroll(30f)
        assertTrue(fab.expanded)
    }

    @Test fun `un temblor del dedo no lo cambia`() {
        val fab = FabCollapse()
        fab.scroll(-2f)
        assertTrue(fab.expanded)
    }

    @Test fun `no se come el desplazamiento de la lista`() {
        assertTrue(FabCollapse().scroll(-30f) == Offset.Zero)
    }
}
