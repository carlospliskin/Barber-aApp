package com.barberia.core.firebase

import org.junit.Assert.assertEquals
import org.junit.Test

/** NEWS-2: FCM necesita el número del proyecto (va dentro del appId «1:NÚMERO:android:…»). */
class SenderIdTest {
    @Test fun `sale del appId real`() = assertEquals("123456789012", senderIdOf("1:123456789012:android:abcdef"))

    @Test fun `el proyecto demo y lo raro no tienen remitente`() {
        assertEquals(null, senderIdOf("1:000000000000:android:0000000000000000"))
        assertEquals(null, senderIdOf(""))
        assertEquals(null, senderIdOf("basura"))
    }
}
