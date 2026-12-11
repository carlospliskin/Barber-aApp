package com.barberia.feature.auth.domain.session

/**
 * REM-2: el correo con el que se entró la última vez, guardado en el teléfono para escribirlo solo al volver a
 * iniciar sesión. Nunca la contraseña: esa la guarda (si el usuario quiere) el administrador de contraseñas de Google.
 */
interface LastEmailStore {
    fun get(): String?
    fun save(email: String)
    fun clear()
}
