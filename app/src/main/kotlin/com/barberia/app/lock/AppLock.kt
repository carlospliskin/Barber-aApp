package com.barberia.app.lock

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** BIO-1: si cada perfil (uid) pidió bloquear la app. Se queda en el teléfono; no va a Firestore. */
interface AppLockStore {
    fun isEnabled(uid: String): Boolean
    fun setEnabled(uid: String, enabled: Boolean)
}

class PrefsAppLockStore(context: Context) : AppLockStore {
    private val prefs = context.getSharedPreferences("app_lock", Context.MODE_PRIVATE)
    override fun isEnabled(uid: String) = prefs.getBoolean(uid, false)
    override fun setEnabled(uid: String, enabled: Boolean) = prefs.edit().putBoolean(uid, enabled).apply()
}

/**
 * BIO-1: bloqueo con huella, cara o el PIN del teléfono. La sesión de Firebase sigue abierta; esto solo
 * tapa la app hasta que el dueño del teléfono se identifica. No se guarda ninguna contraseña.
 * - Se bloquea al abrir la app con la sesión guardada y al volver tras [graceMillis] en segundo plano.
 * - Quien acaba de iniciar sesión (escribió su contraseña) no se bloquea.
 * - Cada perfil decide lo suyo; al cerrar sesión se quita.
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

    /** Quién tiene sesión: `null` = nadie. La primera vez es el arranque de la app. */
    fun onUser(uid: String?) {
        val coldStart = !started
        started = true
        if (uid == this.uid && !coldStart) return
        this.uid = uid
        _enabled.value = uid != null && store.isEnabled(uid)
        _locked.value = coldStart && _enabled.value
        backgroundAt = null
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
