package com.barberia.core.firebase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** SES-1 (el SDK de Firebase no se crea en JVM: se prueba con el mensaje que manda). Qué errores dicen que la sesión ya no sirve (y hay que volver a entrar). */
class DeadSessionTest {
    @Test fun `token de renovación inválido (cuenta borrada o emulador re-sembrado)`() {
        assertTrue(isDeadSession(Exception("An internal error has occurred. [ INVALID_REFRESH_TOKEN ]")))
    }

    @Test fun `cuenta deshabilitada, borrada o contraseña cambiada en otro teléfono`() {
        assertTrue(isDeadSession(Exception("[ USER_DISABLED ]")))
        assertTrue(isDeadSession(Exception("[ USER_NOT_FOUND ]")))
        assertTrue(isDeadSession(Exception("[ TOKEN_EXPIRED ]")))
    }

    @Test fun `viene envuelto en otro error`() {
        assertTrue(isDeadSession(RuntimeException("stream", Exception("[ INVALID_REFRESH_TOKEN ]"))))
    }

    @Test fun `sin red o un error cualquiera no es sesión muerta`() {
        assertFalse(isDeadSession(Exception("A network error (such as timeout) has occurred.")))
        assertFalse(isDeadSession(Exception("An internal error has occurred.")))
        assertFalse(isDeadSession(RuntimeException("boom")))
    }

    @Test fun `un permiso negado avisa para revisar la sesión, otros errores no`() {
        var suspects = 0
        SessionCheck.onSuspect = { suspects++ }
        try {
            reportIfSuspect(GatewayError.PermissionDenied())
            reportIfSuspect(GatewayError.Network())
            reportIfSuspect(GatewayError.Other())
            assertEquals(1, suspects)
        } finally {
            SessionCheck.onSuspect = {}
        }
    }
}
