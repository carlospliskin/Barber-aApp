package com.barberia.app

import android.content.Context
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import com.barberia.feature.booking.domain.usecase.ShareCodes

/**
 * R-12: quien llega por `unirse.html` y no tiene la app va a Play con `referrer=c=CODIGO`. Al abrir la app por
 * primera vez se lee una sola vez (se guarda que ya se leyó) y el código pasa al home del cliente como si hubiera
 * escaneado el QR. Si Play no responde o la instalación es orgánica, no pasa nada.
 */
object InstallReferrer {
    private const val PREFS = "install_referrer"
    private const val KEY_DONE = "done"

    fun readOnce(context: Context, onCode: (String) -> Unit) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_DONE, false)) return
        val client = runCatching { InstallReferrerClient.newBuilder(context.applicationContext).build() }.getOrNull() ?: return
        runCatching {
            client.startConnection(
                object : InstallReferrerStateListener {
                    override fun onInstallReferrerSetupFinished(responseCode: Int) {
                        when (responseCode) {
                            InstallReferrerClient.InstallReferrerResponse.OK -> {
                                // REF-1: se pasa todo (código y quién invitó); PendingShareCode saca cada cosa
                                runCatching { client.installReferrer.installReferrer }.getOrNull()
                                    ?.takeIf { ShareCodes.fromReferrer(it) != null }
                                    ?.let { java.net.URLDecoder.decode(it, Charsets.UTF_8) }
                                    ?.let(onCode)
                                prefs.edit().putBoolean(KEY_DONE, true).apply()
                            }

                            // Sin Play (emulador sin tienda) o no soportado: no se vuelve a intentar.
                            InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED,
                            InstallReferrerClient.InstallReferrerResponse.PERMISSION_ERROR ->
                                prefs.edit().putBoolean(KEY_DONE, true).apply()

                            else -> Unit // no disponible ahora: se intenta en la siguiente apertura
                        }
                        runCatching { client.endConnection() }
                    }

                    override fun onInstallReferrerServiceDisconnected() = Unit
                }
            )
        }
    }
}
