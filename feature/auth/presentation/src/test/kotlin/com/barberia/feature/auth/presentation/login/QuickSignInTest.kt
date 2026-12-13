package com.barberia.feature.auth.presentation.login

import com.barberia.feature.auth.domain.model.SignInMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** BIO-2: «Entrar con huella» después de cerrar sesión; opcional (con «Bloquear con huella» prendido), todos los perfiles. */
class QuickSignInTest {
    private val pass = QuickRecord("u1", "ana@mail.com", SignInMethod.PASSWORD, hasSecret = true)
    private val google = QuickRecord("u2", "gina@gmail.com", SignInMethod.GOOGLE, hasSecret = false)

    @Test fun `con la huella prendida en ese perfil y el telefono con huella se ofrece`() {
        assertEquals(
            QuickAccount("ana@mail.com", SignInMethod.PASSWORD),
            QuickSignInRules.available(pass, {
                it == "u1"
            }, deviceCan = true)
        )
        assertEquals(QuickAccount("gina@gmail.com", SignInMethod.GOOGLE), QuickSignInRules.available(google, { true }, deviceCan = true))
    }

    @Test fun `no se ofrece si el perfil no la quiso, el telefono no tiene huella o falta la contraseña cifrada`() {
        assertNull(QuickSignInRules.available(pass, { false }, deviceCan = true))
        assertNull(QuickSignInRules.available(pass, { true }, deviceCan = false))
        assertNull(QuickSignInRules.available(pass.copy(hasSecret = false), { true }, deviceCan = true))
        assertNull(QuickSignInRules.available(null, { true }, deviceCan = true))
    }

    @Test fun `otra cuenta en el telefono reemplaza a la anterior y su contraseña`() {
        assertEquals(true, QuickSignInRules.keepsSecret(pass, "ana@mail.com"))
        assertEquals(false, QuickSignInRules.keepsSecret(pass, "beto@mail.com"))
    }
}
