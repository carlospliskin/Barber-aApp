package com.barberia.app.lock

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** BIO-1: si cada perfil (uid) pidió bloquear la app. Se queda en el teléfono; no va a Firestore. */
interface AppLockStore {
    fun isEnabled(uid: String): Boolean
    fun setEnabled(uid: String, enabled: Boolean)

    /** BIO-1b: ya se le ofreció la huella a este perfil (dijo que sí, que ahora no, o la cambió en Ajustes). */
    fun wasAsked(uid: String): Boolean
    fun markAsked(uid: String)
}

class PrefsAppLockStore(context: Context) : AppLockStore {
    private val prefs = context.getSharedPreferences("app_lock", Context.MODE_PRIVATE)
    override fun isEnabled(uid: String) = prefs.getBoolean(uid, false)
    override fun setEnabled(uid: String, enabled: Boolean) = prefs.edit().putBoolean(uid, enabled).apply()
    override fun wasAsked(uid: String) = prefs.getBoolean(ASKED + uid, false)
    override fun markAsked(uid: String) = prefs.edit().putBoolean(ASKED + uid, true).apply()

    private companion object {
        const val ASKED = "asked_"
    }
}

/**
 * BIO-1: bloqueo con huella, cara o el PIN del teléfono. La sesión de Firebase sigue abierta; esto solo
 * tapa la app hasta que el dueño del teléfono se identifica. No se guarda ninguna contraseña.
 * - Se bloquea al abrir la app con la sesión guardada y al volver tras [graceMillis] en segundo plano.
 * - Quien acaba de iniciar sesión (escribió su contraseña) no se bloquea.
 * - Cada perfil decide lo suyo; al cerrar sesión se quita.
 * - BIO-1b: al entrar, si el perfil no ha decidido, la app le ofrece activarla ([offer]) una sola vez.
 */
class AppLock(
    private val store: AppLockStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val graceMillis: Long = GRACE_MILLIS
) {
    private var started = false
    private var uid: String? = null
    private var backgroundAt: Long? = null

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private val _offer = MutableStateFlow(false)

    /** BIO-1b: preguntarle «¿Proteger la app con tu huella?». */
    val offer: StateFlow<Boolean> = _offer.asStateFlow()

    /** Quién tiene sesión: `null` = nadie. La primera vez es el arranque de la app. */
    fun onUser(uid: String?) {
        val coldStart = !started
        started = true
        if (uid == this.uid && !coldStart) return
        this.uid = uid
        _enabled.value = uid != null && store.isEnabled(uid)
        _locked.value = coldStart && _enabled.value
        _offer.value = uid != null && !_enabled.value && !store.wasAsked(uid)
        backgroundAt = null
    }

    /** «Ahora no»: no se vuelve a preguntar; queda el interruptor en Ajustes. */
    fun declineOffer() {
        uid?.let(store::markAsked)
        _offer.value = false
    }

    fun onBackground() {
        if (!_locked.value) backgroundAt = now()
    }

    fun onForeground() {
        val since = backgroundAt ?: return
        backgroundAt = null
        if (_enabled.value && now() - since >= graceMillis) _locked.value = true
    }

    fun unlock() {
        backgroundAt = null
        _locked.value = false
    }

    fun setEnabled(enabled: Boolean) {
        val u = uid ?: return
        store.setEnabled(u, enabled)
        store.markAsked(u)
        _offer.value = false
        _enabled.value = enabled
        if (!enabled) _locked.value = false
    }

    /** El teléfono ya no tiene huella ni PIN: se apaga para no dejar a nadie fuera de su app. */
    fun deviceCannotAuthenticate() {
        setEnabled(false)
        unlock()
    }

    companion object {
        const val GRACE_MILLIS = 60_000L
    }
}
