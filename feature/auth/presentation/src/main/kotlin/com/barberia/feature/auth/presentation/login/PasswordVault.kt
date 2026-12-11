package com.barberia.feature.auth.presentation.login

import android.content.Context
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPasswordOption
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialException
import kotlin.coroutines.cancellation.CancellationException

/**
 * REM-2: correo y contraseña en el administrador de contraseñas de Google (Credential Manager). La app no guarda la
 * contraseña: Android la guarda, la protege con la huella o el PIN del teléfono y la devuelve al iniciar sesión.
 */
interface PasswordVault {
    /** La cuenta guardada que el usuario eligió (Android pide su huella); null si no hay o la cerró. */
    suspend fun pick(context: Context): Pair<String, String>?

    /** Android pregunta «¿Guardar contraseña?»; si dice que no, no pasa nada. */
    suspend fun save(context: Context, email: String, password: String)
}

class CredentialManagerPasswordVault : PasswordVault {
    override suspend fun pick(context: Context): Pair<String, String>? = try {
        val request = GetCredentialRequest.Builder().addCredentialOption(GetPasswordOption()).build()
        (CredentialManager.create(context).getCredential(context, request).credential as? PasswordCredential)
            ?.let { it.id to it.password }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialException) {
        null // sin contraseñas guardadas o la cerró: se escribe a mano
    }

    override suspend fun save(context: Context, email: String, password: String) {
        try {
            CredentialManager.create(context).createCredential(context, CreatePasswordRequest(email, password))
        } catch (e: CancellationException) {
            throw e
        } catch (e: CreateCredentialException) {
            // «Ahora no» o sin administrador de contraseñas: no es un error para el usuario.
        }
    }
}
