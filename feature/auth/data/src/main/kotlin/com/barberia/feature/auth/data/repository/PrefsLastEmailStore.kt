package com.barberia.feature.auth.data.repository

import android.content.Context
import com.barberia.feature.auth.domain.session.LastEmailStore

/** REM-2: el último correo en las preferencias privadas de la app (no sale del teléfono; sin contraseña). */
internal class PrefsLastEmailStore(context: Context) : LastEmailStore {
    private val prefs = context.getSharedPreferences("last_email", Context.MODE_PRIVATE)

    override fun get(): String? = prefs.getString(KEY, null)?.takeIf { it.isNotBlank() }

    override fun save(email: String) = prefs.edit().putString(KEY, email).apply()

    override fun clear() = prefs.edit().remove(KEY).apply()

    private companion object {
        const val KEY = "email"
    }
}
