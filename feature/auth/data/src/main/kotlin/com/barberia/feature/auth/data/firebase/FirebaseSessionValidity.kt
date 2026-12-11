package com.barberia.feature.auth.data.firebase

import com.barberia.core.firebase.SERVER_CALL_TIMEOUT_MS
import com.barberia.core.firebase.isDeadSession
import com.barberia.feature.auth.domain.session.SessionValidity
import com.barberia.feature.auth.domain.session.SessionValidityCheck
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

/** SES-1: pide a Auth un token nuevo; si la cuenta o la sesión ya no existen, Auth lo rechaza. */
internal class FirebaseSessionValidity(private val auth: FirebaseAuth) : SessionValidityCheck {
    override suspend fun check(): SessionValidity {
        val user = auth.currentUser ?: return SessionValidity.VALID
        return try {
            withTimeout(SERVER_CALL_TIMEOUT_MS) { user.getIdToken(true).await() }
            SessionValidity.VALID
        } catch (e: TimeoutCancellationException) {
            SessionValidity.UNKNOWN
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isDeadSession(e)) SessionValidity.DEAD else SessionValidity.UNKNOWN
        }
    }
}
