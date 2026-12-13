package com.barberia.feature.booking.domain.model

import java.time.Duration
import java.time.Instant

/**
 * Reglas de lealtad y penalización (deben coincidir con firestore.rules: 3 faltas, 14 días).
 * RW-1: las visitas por premio las define cada barbería ([ShopRewards]); 10 si no eligió.
 */
data class LoyaltyPolicy(val visitsPerReward: Int = 10, val noShowsForPenalty: Int = 3, val penaltyDays: Long = 14) {
    fun forShop(rewards: ShopRewards): LoyaltyPolicy = copy(visitsPerReward = rewards.visits)
}

/**
 * RW-1: programa de lealtad de una barbería, lo define el dueño: cuántas visitas y qué premio.
 * `reward` vacío = "corte gratis". Las reglas de Firestore repiten los límites (3–30 visitas, 40 letras).
 */
data class ShopRewards(
    val enabled: Boolean = true,
    val visits: Int = 10,
    val reward: String = "",
    /** REM-1-b: días después de la última visita para el aviso «¿Ya te toca?». */
    val revisitDays: Int = 21,
    /** REF-1: los clientes pueden invitar a un amigo a esta barbería (el dueño lo apaga). */
    val referrals: Boolean = true
) {
    val isValid: Boolean
        get() = visits in MIN_VISITS..MAX_VISITS && reward.trim().length <= MAX_REWARD && revisitDays in MIN_REVISIT..MAX_REVISIT

    fun normalized(): ShopRewards = copy(reward = reward.trim())

    companion object {
        const val MIN_VISITS = 3
        const val MAX_VISITS = 30
        const val MAX_REWARD = 40
        const val MIN_REVISIT = 7
        const val MAX_REVISIT = 60

        /** REM-1-b: lo que el dueño puede elegir (de 2 a 6 semanas). */
        val REVISIT_OPTIONS = listOf(14, 21, 28, 35, 42)
        val DEFAULT = ShopRewards()
    }
}

/** Ficha del cliente en una barbería: `tenants/{t}/clients/{uid}`. */
data class ClientRecord(
    val uid: String,
    val name: String,
    val completed: Int,
    val noShows: Int,
    val rewardsUsed: Int,
    val penaltyUntil: Instant?,
    /** SUG-1-c: la última cita que tocó la ficha (solo se lee; al escribir la pone la operación). */
    val lastAppointmentId: String? = null,
    /** REF-1: sello de bienvenida por ser el amigo invitado; cuenta como visita para el premio. */
    val bonus: Int = 0,
    /** REF-1-c: amigos que invitó y ya vinieron; cada [ClientReferral.FRIENDS_PER_REWARD], un premio (aparte de los sellos). */
    val referred: Int = 0
) {
    private val stamps: Int get() = completed + bonus

    fun availableRewards(p: LoyaltyPolicy): Int =
        (stamps / p.visitsPerReward + referred / ClientReferral.FRIENDS_PER_REWARD - rewardsUsed).coerceAtLeast(0)

    /** REF-1-c: amigos que ya vinieron hacia el siguiente corte gratis (0, 1 o 2). */
    val friendsTowardNext: Int get() = referred % ClientReferral.FRIENDS_PER_REWARD

    fun visitsTowardNext(p: LoyaltyPolicy): Int = stamps % p.visitsPerReward

    fun isPenalized(now: Instant): Boolean = penaltyUntil?.isAfter(now) == true

    /** F7-7: el nombre más reciente (el de la cita); vacío o muy largo no cambia nada (reglas: 1–80). */
    fun withName(latest: String): ClientRecord = latest.trim().takeIf { it.length in 1..80 }?.let { copy(name = it) } ?: this

    /** P3: una visita más. */
    fun afterCompleted(): ClientRecord = copy(completed = completed + 1)

    /** P1: un no-show más; al llegar al límite queda penalizado. */
    fun afterNoShow(now: Instant, p: LoyaltyPolicy): ClientRecord {
        val total = noShows + 1
        // F7-1: cada N faltas (3, 6, 9…). Tras cumplir el castigo se cuenta desde cero; el total se conserva.
        val penalty = if (total % p.noShowsForPenalty == 0) now.plus(Duration.ofDays(p.penaltyDays)) else penaltyUntil
        return copy(noShows = total, penaltyUntil = penalty)
    }

    /** F7-2: se deshace una visita. */
    fun undoCompleted(): ClientRecord = copy(completed = completed - 1)

    /** F7-2: se deshace una falta; si fue la que penalizó (3, 6, 9…), se quita la penalización. */
    fun undoNoShow(p: LoyaltyPolicy): ClientRecord =
        copy(noShows = noShows - 1, penaltyUntil = if (noShows % p.noShowsForPenalty == 0) null else penaltyUntil)

    companion object {
        fun new(uid: String, name: String) = ClientRecord(uid, name, 0, 0, 0, null)
    }
}

/**
 * NS-1: qué tan cumplido es un cliente en ESTA barbería. Solo lo ve el personal; no es una calificación pública.
 * Con faltas: castigo vigente o al menos 1 de cada 5 citas fue falta. Confiable: 3 visitas o más sin eso.
 */
enum class ClientTrust { NEW, RELIABLE, WITH_NO_SHOWS }

fun ClientRecord?.trust(now: Instant): ClientTrust = when {
    this == null -> ClientTrust.NEW
    isPenalized(now) || (noShows > 0 && noShows * NO_SHOW_SHARE >= completed + noShows) -> ClientTrust.WITH_NO_SHOWS
    completed >= RELIABLE_VISITS -> ClientTrust.RELIABLE
    else -> ClientTrust.NEW
}

private const val NO_SHOW_SHARE = 5
private const val RELIABLE_VISITS = 3

/** F7-5: nombre para buscar: sin acentos, sin mayúsculas y con un solo espacio entre palabras. */
fun String.searchKey(): String = java.text.Normalizer.normalize(trim().lowercase(), java.text.Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "")
    .replace(Regex("\\s+"), " ")

/**
 * REF-1: invitación de un cliente a un amigo nuevo (`tenants/{t}/referrals/{friendUid}`). Cuando el amigo ya fue a su
 * primera cita, el dueño le da un sello y a quien invitó le cuenta un amigo (una vez; REF-1-c).
 */
data class ClientReferral(
    val friendUid: String,
    val by: String,
    val rewarded: Boolean = false,
    /** NAV-5-b: cuándo se dieron los sellos (para «Tus sellos» de quien invitó). */
    val rewardedAt: Instant? = null
) {
    fun readyWith(friend: ClientRecord?): Boolean = !rewarded && (friend?.completed ?: 0) >= 1

    companion object {
        /** REF-1-c (decidido 13 dic): 1 corte gratis por cada 3 amigos que reserven y asistan. Igual en firestore.rules. */
        const val FRIENDS_PER_REWARD = 3
    }
}

/** NAV-5-b: un renglón de «Tus sellos» en Premios. */
sealed interface StampEntry {
    val date: java.time.LocalDate

    /** Una visita atendida (el servicio como se guardó en la cita). */
    data class Visit(override val date: java.time.LocalDate, val service: String) : StampEntry

    /** Un amigo invitado que ya fue a su primera cita (sin su nombre: la ficha del amigo no es del cliente). */
    data class Referral(override val date: java.time.LocalDate) : StampEntry
}

/** NAV-5-b: lo más nuevo arriba, cuántos amigos ya vinieron y a cuántos invitó. */
data class StampHistory(val entries: List<StampEntry>, val friendsCame: Int, val friendsInvited: Int) {
    companion object {
        val EMPTY = StampHistory(emptyList(), 0, 0)
    }
}
