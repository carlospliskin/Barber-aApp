package com.barberia.app.lock

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.barberia.feature.auth.domain.model.AuthUser
import com.barberia.feature.auth.domain.model.SignInMethod
import com.barberia.feature.auth.domain.session.LastEmailStore
import com.barberia.feature.auth.presentation.R
import com.barberia.feature.auth.presentation.login.QuickAccount
import com.barberia.feature.auth.presentation.login.QuickRecord
import com.barberia.feature.auth.presentation.login.QuickSignIn
import com.barberia.feature.auth.presentation.login.QuickSignInRules
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.PublicKey
import java.security.spec.MGF1ParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * BIO-2: «Entrar con huella». La contraseña se cifra con la llave pública de un par RSA del Keystore (sin pedir nada);
 * la privada solo descifra después de la huella (fuerte). Un dedo nuevo en el teléfono invalida la llave: se borra y
 * se vuelve a entrar con contraseña. Nada sale del teléfono.
 */
class KeystoreQuickSignIn(private val context: Context, private val lock: AppLockStore, private val lastEmail: LastEmailStore) :
    QuickSignIn {
    private val prefs = context.getSharedPreferences("quick_sign_in", Context.MODE_PRIVATE)

    private fun record(): QuickRecord? {
        val email = prefs.getString(EMAIL, null) ?: return null
        val uid = prefs.getString(UID, null) ?: return null
        val method = runCatching { SignInMethod.valueOf(prefs.getString(METHOD, null).orEmpty()) }.getOrNull() ?: return null
        return QuickRecord(uid, email, method, prefs.contains(SECRET))
    }

    private fun deviceCan() = BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    override fun account(): QuickAccount? {
        val r = record() ?: return null
        // La cuenta se borró (REM-2 olvida su correo) o entró otra: no se ofrece.
        if (!lastEmail.get().equals(r.email, ignoreCase = true)) return null
        return QuickSignInRules.available(r, lock::isEnabled, deviceCan())
    }

    override fun rememberPassword(email: String, password: String) {
        val secret = try {
            val c = Cipher.getInstance(TRANSFORMATION)
            c.init(Cipher.ENCRYPT_MODE, publicKey(), OAEP)
            Base64.encodeToString(c.doFinal(password.toByteArray()), Base64.NO_WRAP)
        } catch (e: GeneralSecurityException) {
            return // sin llave usable: no se ofrece la huella, se entra con contraseña
        }
        val edit = prefs.edit()
        if (!QuickSignInRules.keepsSecret(record(), email)) edit.remove(UID)
        edit.putString(EMAIL, email).putString(METHOD, SignInMethod.PASSWORD.name).putString(SECRET, secret).apply()
    }

    override fun onUser(user: AuthUser?) {
        user ?: return // cerrar sesión no borra nada: es justo cuando sirve
        val edit = prefs.edit()
        val r = record()
        val sameEmail = prefs.getString(EMAIL, null).equals(user.email, ignoreCase = true)
        if (!sameEmail || user.signInMethod == SignInMethod.GOOGLE || (r != null && !QuickSignInRules.keepsSecret(r, user.email))) {
            edit.remove(SECRET)
        }
        edit.putString(UID, user.uid).putString(EMAIL, user.email).putString(METHOD, user.signInMethod.name).apply()
        lastEmail.save(user.email) // también con Google: al borrar la cuenta REM-2 lo olvida y la huella deja de ofrecerse
    }

    override suspend fun unlock(context: Context): String? {
        val activity = context.findFragmentActivity() ?: return null
        val r = record() ?: return null
        if (r.method == SignInMethod.GOOGLE) return if (prompt(activity, null) != null) "" else null
        val bytes = Base64.decode(prefs.getString(SECRET, null) ?: return null, Base64.NO_WRAP)
        val cipher = try {
            Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.DECRYPT_MODE, privateKey(), OAEP) }
        } catch (e: KeyPermanentlyInvalidatedException) {
            dropKey() // otro dedo en el teléfono: hay que volver a entrar con contraseña
            return null
        } catch (e: GeneralSecurityException) {
            return null
        }
        val ok = prompt(activity, BiometricPrompt.CryptoObject(cipher)) ?: return null
        return try {
            String(ok.cryptoObject?.cipher?.doFinal(bytes) ?: return null)
        } catch (e: GeneralSecurityException) {
            null
        }
    }

    private suspend fun prompt(activity: FragmentActivity, crypto: BiometricPrompt.CryptoObject?): BiometricPrompt.AuthenticationResult? =
        suspendCancellableCoroutine { cont ->
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (cont.isActive) cont.resume(result)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (cont.isActive) cont.resume(null)
                }
            }
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(activity.getString(R.string.auth_quick_prompt))
                .setNegativeButtonText(activity.getString(android.R.string.cancel))
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .build()
            val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
            if (crypto != null) prompt.authenticate(info, crypto) else prompt.authenticate(info)
            cont.invokeOnCancellation { prompt.cancelAuthentication() }
        }

    private fun keyStore() = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun publicKey(): PublicKey {
        val ks = keyStore()
        if (!ks.containsAlias(ALIAS)) generate()
        val key = ks.getCertificate(ALIAS).publicKey
        // La pública del Keystore trae las restricciones de la privada: se usa una copia sin ellas para cifrar.
        return KeyFactory.getInstance(key.algorithm).generatePublic(X509EncodedKeySpec(key.encoded))
    }

    private fun privateKey(): PrivateKey = keyStore().getKey(ALIAS, null) as PrivateKey

    private fun generate() {
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA1)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                }
            }
            .build()
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, KEYSTORE).apply { initialize(spec) }.generateKeyPair()
    }

    private fun dropKey() {
        prefs.edit().remove(SECRET).apply()
        runCatching { keyStore().deleteEntry(ALIAS) }
    }

    private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.findFragmentActivity()
        else -> null
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "quick_sign_in"
        const val TRANSFORMATION = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
        val OAEP = OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA1, PSource.PSpecified.DEFAULT)
        const val UID = "uid"
        const val EMAIL = "email"
        const val METHOD = "method"
        const val SECRET = "secret"
    }
}
