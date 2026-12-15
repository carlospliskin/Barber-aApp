package com.barberia.feature.auth.domain.usecase

import com.barberia.core.common.AppResult
import com.barberia.core.session.StaffRole
import com.barberia.feature.auth.domain.model.AppMode
import com.barberia.feature.auth.domain.model.AuthFailure
import com.barberia.feature.auth.domain.model.AuthUser
import com.barberia.feature.auth.domain.model.FieldError
import com.barberia.feature.auth.domain.model.SessionDestination
import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.model.SignInMethod
import com.barberia.feature.auth.domain.model.StaffAccess
import com.barberia.feature.auth.domain.model.resolveDestination
import com.barberia.feature.auth.domain.repository.AuthRepository
import com.barberia.feature.auth.domain.repository.AuthResult
import com.barberia.feature.auth.domain.repository.ClientRegistration
import com.barberia.feature.auth.domain.repository.OwnerRegistration
import com.barberia.feature.auth.domain.repository.ProfileCompletion
import com.barberia.feature.auth.domain.repository.SessionRepository
import com.barberia.feature.auth.domain.repository.UserDataEraser
import com.barberia.feature.auth.domain.validation.AuthValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// Un caso de uso = una responsabilidad (SRP). Solo dependen de interfaces del dominio (DIP).

private fun invalid(errors: Set<com.barberia.feature.auth.domain.model.FieldError>) = AppResult.Failure(AuthFailure.Validation(errors))

class SignInUseCase(private val auth: AuthRepository) {
    suspend operator fun invoke(email: String, password: String): AuthResult<Unit> {
        val errors = AuthValidator.signIn(email, password)
        if (errors.isNotEmpty()) return invalid(errors)
        return auth.signIn(email.normalizedEmail(), password)
    }
}

/** BR-2: el dueño recién registrado entra directo a su barbería (no le vuelve a preguntar el modo). */
class RegisterOwnerUseCase(private val auth: AuthRepository, private val session: SessionRepository) {
    suspend operator fun invoke(r: OwnerRegistration): AuthResult<Unit> {
        val errors =
            AuthValidator.ownerRegistration(r.email, r.password, r.ownerName, r.businessName, r.phone) +
                AuthValidator.referral(r.referralCode) +
                AuthValidator.terms(r.acceptedTerms)
        if (errors.isNotEmpty()) return invalid(errors)
        return auth.registerOwner(
            r.copy(
                email = r.email.normalizedEmail(),
                ownerName = r.ownerName.trim(),
                businessName = r.businessName.trim(),
                phone = r.phone?.takeIf { it.isNotBlank() }?.let(AuthValidator::normalizePhone),
                referralCode = AuthValidator.normalizeReferral(r.referralCode)
            )
        ).also { if (it is AppResult.Success) session.saveMode(AppMode.OWNER) }
    }
}

class RegisterClientUseCase(private val auth: AuthRepository) {
    suspend operator fun invoke(r: ClientRegistration): AuthResult<Unit> {
        val errors = AuthValidator.clientRegistration(r.email, r.password, r.name, r.phone)
        if (errors.isNotEmpty()) return invalid(errors)
        return auth.registerClient(
            r.copy(email = r.email.normalizedEmail(), name = r.name.trim(), phone = AuthValidator.normalizePhone(r.phone))
        )
    }
}

/** N6: entrar con Google. El token lo da Credential Manager en la pantalla. */
class SignInWithGoogleUseCase(private val auth: AuthRepository) {
    suspend operator fun invoke(idToken: String): AuthResult<Unit> =
        if (idToken.isBlank()) AppResult.Failure(AuthFailure.GoogleUnavailable) else auth.signInWithGoogle(idToken)
}

/** N6: quien entró con Google elige si es cliente o dueño y completa sus datos. */
class CompleteProfileUseCase(private val auth: AuthRepository, private val session: SessionRepository) {
    suspend operator fun invoke(c: ProfileCompletion): AuthResult<Unit> = when (c) {
        is ProfileCompletion.Client -> {
            val errors = AuthValidator.clientProfile(c.name, c.phone)
            if (errors.isNotEmpty()) {
                invalid(
                    errors
                )
            } else {
                auth.completeProfile(c.copy(name = c.name.trim(), phone = AuthValidator.normalizePhone(c.phone)))
            }
        }

        is ProfileCompletion.Owner -> {
            val errors = AuthValidator.ownerProfile(c.ownerName, c.businessName, c.phone) + AuthValidator.referral(c.referralCode) +
                AuthValidator.terms(c.acceptedTerms)
            if (errors.isNotEmpty()) {
                invalid(errors)
            } else {
                auth.completeProfile(
                    c.copy(
                        ownerName = c.ownerName.trim(),
                        businessName = c.businessName.trim(),
                        phone = c.phone?.takeIf { it.isNotBlank() }?.let(AuthValidator::normalizePhone),
                        referralCode = AuthValidator.normalizeReferral(c.referralCode)
                    )
                ).also { if (it is AppResult.Success) session.saveMode(AppMode.OWNER) } // BR-2
            }
        }
    }
}

class SendPasswordResetUseCase(private val auth: AuthRepository) {
    suspend operator fun invoke(email: String): AuthResult<Unit> {
        val errors = AuthValidator.email(email)
        if (errors.isNotEmpty()) return invalid(errors)
        return auth.sendPasswordReset(email.normalizedEmail())
    }
}

class SelectModeUseCase(private val session: SessionRepository) {
    suspend operator fun invoke(mode: AppMode): AuthResult<Unit> {
        val user = session.currentUser() ?: return AppResult.Failure(AuthFailure.NotSignedIn)
        if (mode !in user.availableModes) return AppResult.Failure(AuthFailure.ModeNotAllowed)
        session.saveMode(mode)
        return AppResult.Success(Unit)
    }
}

/** MODE-1: volver a elegir modo (dueño, barbero o cliente) sin cerrar sesión; solo si tiene más de uno. */
class ChangeModeUseCase(private val session: SessionRepository) {
    suspend operator fun invoke() {
        if ((session.currentUser()?.availableModes?.size ?: 0) > 1) session.saveMode(null)
    }
}

class SignOutUseCase(private val auth: AuthRepository, private val session: SessionRepository) {
    suspend operator fun invoke() {
        session.saveMode(null) // A5: el siguiente usuario no hereda el modo
        auth.signOut()
    }
}

class ResendVerificationEmailUseCase(private val auth: AuthRepository) {
    suspend operator fun invoke(): AuthResult<Unit> = auth.resendVerificationEmail()
}

class CheckEmailVerifiedUseCase(private val auth: AuthRepository) {
    /** `true` si el usuario ya abrió el enlace del correo. */
    suspend operator fun invoke(): AuthResult<Boolean> = auth.reloadUser()
}

/** A7/N6: cómo confirma el usuario que es él antes de borrar: su contraseña o Google. */
sealed interface ReauthProof {
    data class Password(val password: String) : ReauthProof
    data class Google(val idToken: String) : ReauthProof
}

/**
 * A7: eliminar cuenta. Orden: confirmar identidad → borrar datos → borrar cuenta.
 * Si algo falla antes del último paso la cuenta sigue y se puede reintentar (los datos se borran por partes).
 */
class DeleteAccountUseCase(
    private val auth: AuthRepository,
    private val session: SessionRepository,
    private val eraser: UserDataEraser,
    /** REM-2: la cuenta ya no existe: no se vuelve a escribir su correo al iniciar sesión. */
    private val lastEmail: com.barberia.feature.auth.domain.session.LastEmailStore? = null
) {
    suspend operator fun invoke(password: String): AuthResult<Unit> = invoke(ReauthProof.Password(password))

    suspend operator fun invoke(proof: ReauthProof): AuthResult<Unit> {
        val user = session.currentUser() ?: return AppResult.Failure(AuthFailure.NotSignedIn)
        val reauth = when (proof) {
            is ReauthProof.Password -> {
                if (user.signInMethod != SignInMethod.PASSWORD) return AppResult.Failure(AuthFailure.WrongReauth)
                if (proof.password.isBlank()) return invalid(setOf(FieldError.PASSWORD_EMPTY))
                auth.reauthenticate(proof.password)
            }

            is ReauthProof.Google -> {
                if (user.signInMethod != SignInMethod.GOOGLE) return AppResult.Failure(AuthFailure.WrongReauth)
                if (proof.idToken.isBlank()) return AppResult.Failure(AuthFailure.GoogleUnavailable)
                auth.reauthenticateWithGoogle(proof.idToken)
            }
        }
        reauth.let { if (it is AppResult.Failure) return it }
        val owned = user.staffTenantId.takeIf { user.staffRole == StaffRole.OWNER }
        eraser.erase(user.uid, owned).let { if (it is AppResult.Failure) return it }
        // El modo se borra AL FINAL: borrarlo antes navega, destruye la pantalla y cancela esta corrutina a medias.
        return auth.deleteAccount().also {
            if (it is AppResult.Success) {
                lastEmail?.clear()
                session.saveMode(null)
            }
        }
    }
}

/** A7-b/A16: solo los barberos revisan (dueño y cliente no gastan lecturas). */
class CheckStaffAccessUseCase(private val auth: AuthRepository, private val session: SessionRepository) {
    suspend operator fun invoke(): AuthResult<StaffAccess> {
        val user = session.currentUser() ?: return AppResult.Failure(AuthFailure.NotSignedIn)
        val tenant = user.staffTenantId
        if (user.staffRole != StaffRole.BARBER || tenant == null) return AppResult.Success(StaffAccess.ACTIVE)
        return auth.staffAccess(tenant)
    }
}

/** A7-b/A16: dejar de ser barbero. El dueño no puede (su barbería depende de su cuenta). */
class LeaveStaffUseCase(private val auth: AuthRepository, private val session: SessionRepository) {
    suspend operator fun invoke(): AuthResult<Unit> {
        val user = session.currentUser() ?: return AppResult.Failure(AuthFailure.NotSignedIn)
        if (user.staffRole != StaffRole.BARBER) return AppResult.Failure(AuthFailure.ModeNotAllowed)
        // El modo se borra AL FINAL (ver DeleteAccountUseCase): si no, la navegación cancela el cambio a medias.
        return auth.leaveStaff().also { if (it is AppResult.Success) session.saveMode(null) }
    }
}

class ObserveSessionDestinationUseCase(private val session: SessionRepository) {
    operator fun invoke(): Flow<SessionDestination?> =
        combine(session.session, session.selectedMode, ::resolveDestination).distinctUntilChanged()
}

/** N6: datos de quien entró con Google y todavía no completa su registro (null si no aplica). */
class ObservePendingProfileUseCase(private val session: SessionRepository) {
    operator fun invoke(): Flow<SessionState.NeedsProfile?> = session.session.map {
        it as? SessionState.NeedsProfile
    }.distinctUntilChanged()
}

class ObserveCurrentUserUseCase(private val session: SessionRepository) {
    operator fun invoke(): Flow<AuthUser?> = session.session.map { (it as? SessionState.SignedIn)?.user }.distinctUntilChanged()
}

class RetrySessionUseCase(private val session: SessionRepository) {
    operator fun invoke() = session.refresh()
}

/** Firebase Auth guarda el email en minúsculas; el perfil debe coincidir con la cuenta. */
private fun String.normalizedEmail() = trim().lowercase()
