package com.barberia.feature.auth.presentation.google

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CancellationException

/** N6: lo que devolvió Google al tocar "Continuar con Google". */
sealed interface GoogleToken {
    data class Ok(val idToken: String) : GoogleToken

    /** El usuario cerró la hoja de cuentas: no es un error. */
    data object Cancelled : GoogleToken

    /** Sin Play services, sin cuentas, sin red o sin configurar (L1). */
    data object Unavailable : GoogleToken
}

/** N6: de dónde sale el token (Credential Manager en el teléfono; uno de prueba contra los emuladores). */
fun interface GoogleTokenSource {
    /** `context` debe ser el de la Activity (Credential Manager muestra su hoja encima). */
    suspend fun request(context: Context): GoogleToken

    /** BIO-2: tras la huella, la cuenta de Google que ya usó, sin hoja para elegir (si no se puede, la hoja normal). */
    suspend fun requestSilent(context: Context): GoogleToken = request(context)
}

/**
 * N6: flujo del botón "Iniciar sesión con Google" de Credential Manager (lo que recomienda Google desde 2024).
 * `webClientId` es el "ID de cliente web" del proyecto de Firebase (L1); vacío = no disponible.
 */
class CredentialManagerTokenSource(private val webClientId: String) : GoogleTokenSource {
    override suspend fun request(context: Context): GoogleToken =
        ask(context, GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build())

    override suspend fun requestSilent(context: Context): GoogleToken {
        val silent = com.google.android.libraries.identity.googleid.GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .build()
        return ask(context, silent).takeUnless { it == GoogleToken.Unavailable } ?: request(context)
    }

    private suspend fun ask(context: Context, option: androidx.credentials.CredentialOption): GoogleToken {
        if (webClientId.isBlank()) return GoogleToken.Unavailable
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val credential = CredentialManager.create(context).getCredential(context, request).credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                GoogleToken.Ok(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                GoogleToken.Unavailable
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            GoogleToken.Cancelled
        } catch (e: GetCredentialException) {
            GoogleToken.Unavailable
        } catch (e: GoogleIdTokenParsingException) {
            GoogleToken.Unavailable
        }
    }
}

/**
 * N6: SOLO contra los emuladores de Firebase. El emulador de Auth acepta un token de Google sin firmar (JSON),
 * así se prueba todo el flujo sin un proyecto real. Nunca se usa en release (ver AppModule).
 */
class EmulatorGoogleTokenSource(private val email: String = "gina.google@test.com", private val name: String = "Gina Google") :
    GoogleTokenSource {
    override suspend fun request(context: Context): GoogleToken = GoogleToken.Ok(
        """{"sub":"emulator-${email.substringBefore('@')}","email":"$email","email_verified":true,"name":"$name"}"""
    )
}
