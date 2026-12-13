package com.barberia.feature.auth.presentation.login

import android.content.Context
import com.barberia.feature.auth.domain.model.AuthUser
import com.barberia.feature.auth.domain.model.SignInMethod

/** BIO-2: la cuenta que puede entrar con huella (se muestra en el botón). */
data class QuickAccount(val email: String, val method: SignInMethod)

/** BIO-2: lo que el teléfono recuerda de la última cuenta: con qué entró y si tiene su contraseña cifrada. */
data class QuickRecord(val uid: String, val email: String, val method: SignInMethod, val hasSecret: Boolean)

object QuickSignInRules {
    /**
     * Solo si ese perfil prendió «Bloquear con huella» ([lockEnabled]: es opcional), el teléfono tiene huella fuerte y,
     * con correo, la contraseña quedó cifrada al entrar.
     */
    fun available(record: QuickRecord?, lockEnabled: (String) -> Boolean, deviceCan: Boolean): QuickAccount? = record
        ?.takeIf { deviceCan && lockEnabled(it.uid) && (it.method == SignInMethod.GOOGLE || it.hasSecret) }
        ?.let { QuickAccount(it.email, it.method) }

    /** Entrar con otra cuenta en el teléfono borra la contraseña cifrada de la anterior. */
    fun keepsSecret(record: QuickRecord?, email: String): Boolean = record?.email.equals(email, ignoreCase = true)
}

/**
 * BIO-2: entrar con huella después de cerrar sesión. La contraseña (solo cuentas de correo) se guarda cifrada con una
 * llave del teléfono que solo abre la huella; con Google, la huella da paso a Google sin elegir cuenta.
 */
interface QuickSignIn {
    fun account(): QuickAccount?

    /** Tras entrar con correo y contraseña: la cifra (sin pedir la huella) para la próxima vez. */
    fun rememberPassword(email: String, password: String)

    /** Quién tiene sesión (lo avisa la app): guarda con qué entró. */
    fun onUser(user: AuthUser?)

    /** Pide la huella: la contraseña (correo) o "" (Google); null si canceló o falló. */
    suspend fun unlock(context: Context): String?
}

/** Sin huella (pruebas y previews). */
object NoQuickSignIn : QuickSignIn {
    override fun account(): QuickAccount? = null
    override fun rememberPassword(email: String, password: String) = Unit
    override fun onUser(user: AuthUser?) = Unit
    override suspend fun unlock(context: Context): String? = null
}
