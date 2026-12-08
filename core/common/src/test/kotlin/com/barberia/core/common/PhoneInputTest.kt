package com.barberia.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneInputTest {
    @Test fun `WI-4 deja solo digitos y corta en 10`() {
        assertEquals("5512345678", PhoneInput.clean("55-1234 5678 99"))
        assertEquals("55", PhoneInput.clean("(55"))
        assertEquals("", PhoneInput.clean("abc"))
    }
}
