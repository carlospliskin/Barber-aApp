package com.barberia.app

import org.junit.Assert.assertEquals
import org.junit.Test

/** R-13: abajo del login se ve qué versión es y contra qué Firebase apunta. */
class BuildLabelTest {
    @Test fun `debug y qa apuntan al emulador`() {
        assertEquals("v1.0.0 (1) · debug · Emulador", BuildLabel.of("1.0.0", 1, "debug", "10.0.2.2"))
        assertEquals("v1.0.0 (1) · qa · Emulador", BuildLabel.of("1.0.0", 1, "qa", "10.0.2.2"))
    }

    @Test fun `release apunta a produccion`() {
        assertEquals("v1.2.0 (7) · release · Producción", BuildLabel.of("1.2.0", 7, "release", ""))
    }
}
