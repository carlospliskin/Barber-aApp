package com.barberia.app.lock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BIO-1: la app se bloquea con huella, cara o el PIN del teléfono, si el perfil lo activó. */
class AppLockTest {
    private class MemStore : AppLockStore {
        val on = mutableSetOf<String>()
        val asked = mutableSetOf<String>()
        override fun isEnabled(uid: String) = uid in on
        override fun setEnabled(uid: String, enabled: Boolean) {
            if (enabled) on += uid else on -= uid
        }
        override fun wasAsked(uid: String) = uid in asked
        override fun markAsked(uid: String) {
            asked += uid
        }
    }

    private var now = 0L
    private val store = MemStore()
    private fun lock() = AppLock(store, now = { now }, graceMillis = 60_000)

    @Test fun `al abrir la app con la sesion guardada se bloquea si el perfil lo activo`() {
        store.on += "ana"
        val l = lock()
        l.onUser("ana")
        assertTrue(l.locked.value)
        l.unlock()
        assertFalse(l.locked.value)
    }

    @Test fun `sin activarlo nunca se bloquea`() {
        val l = lock()
        l.onUser("ana")
        l.onBackground()
        now += 10 * 60_000
        l.onForeground()
        assertFalse(l.locked.value)
    }

    @Test fun `el que acaba de iniciar sesion no se bloquea`() {
        store.on += "ana"
        val l = lock()
        l.onUser(null)
        l.onUser("ana")
        assertFalse(l.locked.value)
    }

    @Test fun `vuelve despues de un minuto en segundo plano y se bloquea`() {
        store.on += "ana"
        val l = lock()
        l.onUser("ana")
        l.unlock()
        l.onBackground()
        now += 30_000
        l.onForeground()
        assertFalse("menos de un minuto: no estorba", l.locked.value)
        l.onBackground()
        now += 60_000
        l.onForeground()
        assertTrue(l.locked.value)
    }

    @Test fun `activarlo no bloquea en ese momento y desactivarlo desbloquea`() {
        val l = lock()
        l.onUser("ana")
        l.setEnabled(true)
        assertTrue(l.enabled.value)
        assertFalse(l.locked.value)
        l.onBackground()
        now += 60_000
        l.onForeground()
        assertTrue(l.locked.value)
        l.setEnabled(false)
        assertFalse(l.locked.value)
        assertFalse(store.isEnabled("ana"))
    }

    @Test fun `cada perfil guarda lo suyo y al cerrar sesion se quita el bloqueo`() {
        store.on += "ana"
        val l = lock()
        l.onUser("ana")
        assertTrue(l.enabled.value)
        l.onUser(null)
        assertFalse(l.locked.value)
        assertFalse(l.enabled.value)
        l.onUser("beto")
        assertFalse(l.enabled.value)
        assertFalse(l.locked.value)
    }

    @Test fun `si el telefono ya no tiene bloqueo de pantalla no deja la app trabada`() {
        store.on += "ana"
        val l = lock()
        l.onUser("ana")
        l.deviceCannotAuthenticate()
        assertFalse(l.locked.value)
        assertFalse(l.enabled.value)
    }

    // ── BIO-1b: la app ofrece la huella al entrar (una vez por perfil) ─────────
    @Test fun `al entrar le ofrece activar la huella una sola vez`() {
        val l = lock()
        l.onUser(null)
        l.onUser("ana")
        assertTrue(l.offer.value)
        l.declineOffer()
        assertFalse(l.offer.value)
        l.onUser(null)
        l.onUser("ana")
        assertFalse("ya dijo que ahora no", l.offer.value)
    }

    @Test fun `aceptar la oferta la activa y no vuelve a preguntar`() {
        val l = lock()
        l.onUser("ana")
        assertTrue(l.offer.value)
        l.setEnabled(true)
        assertFalse(l.offer.value)
        assertTrue(store.isEnabled("ana"))
        assertTrue(store.wasAsked("ana"))
    }

    @Test fun `quien ya la tiene o la apago en Ajustes no ve la oferta y cada perfil tiene la suya`() {
        store.on += "ana"
        val l = lock()
        l.onUser("ana")
        assertFalse(l.offer.value)
        l.setEnabled(false)
        assertFalse(l.offer.value)
        l.onUser(null)
        l.onUser("beto")
        assertTrue(l.offer.value)
    }

    @Test fun `sin huella ni PIN en el telefono no se ofrece`() {
        val l = lock()
        l.onUser("ana")
        l.deviceCannotAuthenticate()
        assertFalse(l.offer.value)
    }
}
