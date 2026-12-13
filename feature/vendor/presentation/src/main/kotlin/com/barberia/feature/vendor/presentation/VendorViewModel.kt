package com.barberia.feature.vendor.presentation

import com.barberia.core.common.AppResult
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseTerm
import com.barberia.feature.license.domain.PlanPrices
import com.barberia.feature.vendor.domain.ActivateLicenseUseCase
import com.barberia.feature.vendor.domain.Attention
import com.barberia.feature.vendor.domain.IsVendorUseCase
import com.barberia.feature.vendor.domain.LoadVendorPanelUseCase
import com.barberia.feature.vendor.domain.ResumeLicenseUseCase
import com.barberia.feature.vendor.domain.SuspendLicenseUseCase
import com.barberia.feature.vendor.domain.VendorBoard
import com.barberia.feature.vendor.domain.VendorFailure
import com.barberia.feature.vendor.domain.VendorFilter
import com.barberia.feature.vendor.domain.VendorPanel
import com.barberia.feature.vendor.domain.VendorResult
import com.barberia.feature.vendor.domain.VendorShop
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

sealed interface VendorDialog {
    data class Activate(
        val shopId: String,
        val plan: LicensePlan = LicensePlan.BASIC,
        val term: LicenseTerm = LicenseTerm.YEAR,
        val amount: String = "",
        val note: String = "",
        /** PLN-1: Fundador (primeras 20 barberías) paga la mitad del primer año. */
        val founder: Boolean = false
    ) : VendorDialog {
        /** PLN-1: al cambiar plan, vigencia o Fundador se propone el monto de la lista; el CEO puede escribir otro. */
        fun withSuggestedAmount(): Activate = copy(amount = PlanPrices.suggested(plan, term, founder)?.toString().orEmpty())
    }

    data class ConfirmSuspend(val shopId: String) : VendorDialog
}

data class VendorState(
    val loading: Boolean = true,
    val isVendor: Boolean = false,
    val panel: VendorPanel? = null,
    val filter: VendorFilter = VendorFilter.ATTENTION,
    val dialog: VendorDialog? = null,
    val busy: Boolean = false,
    val failure: VendorFailure? = null,
    val now: Instant = Instant.EPOCH
) : UiState {
    val visible: List<VendorShop> get() = panel?.let { VendorBoard.filter(it.shops, filter, now) }.orEmpty()

    /** Por qué hay que atender cada barbería (para el renglón). */
    val reasons: Map<String, Attention> get() = panel?.let { p -> VendorBoard.attention(p.shops, now).associateBy { it.shop.id } }.orEmpty()

    fun shop(id: String) = panel?.shops?.find { it.id == id }

    /** REF-1: recomendados que ya pagaron y esperan su mes (con quien los recomendó). */
    val referrals: List<Pair<VendorShop, VendorShop>> get() = panel?.let {
        com.barberia.feature.vendor.domain.Referrals.pending(it.shops)
    }.orEmpty()

    /** REF-1-c: recomendados de [referrerId] que ya pagaron y recibieron su mes, dentro del ciclo de 3 (0, 1 o 2). */
    fun referralProgress(referrerId: String): Int = panel?.let {
        com.barberia.feature.vendor.domain.Referrals.rewardedBy(it.shops, referrerId) %
            com.barberia.feature.vendor.domain.Referrals.PER_MONTH
    }
        ?: 0

    /** REF-1: «Recomendado por …» del renglón. */
    fun referrerName(id: String): String? = shop(id)?.referredBy?.let { shop(it)?.name ?: it }
}

sealed interface VendorIntent : UiIntent {
    data object Refresh : VendorIntent
    data class SelectFilter(val filter: VendorFilter) : VendorIntent
    data class OpenActivate(val shopId: String) : VendorIntent
    data class PlanChanged(val plan: LicensePlan) : VendorIntent
    data class TermChanged(val term: LicenseTerm) : VendorIntent
    data class FounderChanged(val founder: Boolean) : VendorIntent
    data class AmountChanged(val text: String) : VendorIntent
    data class NoteChanged(val text: String) : VendorIntent
    data object ConfirmActivate : VendorIntent
    data class AskSuspend(val shopId: String) : VendorIntent
    data object ConfirmSuspend : VendorIntent
    data class Resume(val shopId: String) : VendorIntent
    data class GiveReferralMonth(val shopId: String) : VendorIntent
    data object CloseDialog : VendorIntent
    data object DismissFailure : VendorIntent
}

sealed interface VendorEffect : UiEffect

/** Bloque 11: panel del CEO. Una lectura por barbería al abrir (y al recargar tras cada cambio). */
class VendorViewModel(
    observeUser: ObserveSessionUserUseCase,
    private val isVendor: IsVendorUseCase,
    private val load: LoadVendorPanelUseCase,
    private val activate: ActivateLicenseUseCase,
    private val suspend: SuspendLicenseUseCase,
    private val resume: ResumeLicenseUseCase,
    private val clock: Clock,
    private val giveReferral: com.barberia.feature.vendor.domain.GiveReferralMonthUseCase
) : MviViewModel<VendorState, VendorIntent, VendorEffect>(VendorState()) {

    init {
        launchInScope {
            observeUser().map { it?.uid }.distinctUntilChanged().collect { uid ->
                val vendor = uid != null && (isVendor(uid) as? AppResult.Success)?.value == true
                setState { VendorState(loading = vendor, isVendor = vendor) }
                if (vendor) reload()
            }
        }
    }

    override suspend fun handleIntent(intent: VendorIntent) {
        when (intent) {
            VendorIntent.Refresh -> reload()

            is VendorIntent.SelectFilter -> setState { copy(filter = intent.filter) }

            is VendorIntent.OpenActivate -> {
                // Renovar propone lo mismo que ya tiene (si es un plan que se vende).
                val plan = currentState.shop(intent.shopId)?.license?.plan?.takeIf { it != LicensePlan.TRIAL } ?: LicensePlan.BASIC
                setState { copy(dialog = VendorDialog.Activate(intent.shopId, plan).withSuggestedAmount(), failure = null) }
            }

            is VendorIntent.PlanChanged -> editActivate { copy(plan = intent.plan).withSuggestedAmount() }

            is VendorIntent.TermChanged -> editActivate { copy(term = intent.term).withSuggestedAmount() }

            is VendorIntent.FounderChanged -> editActivate { copy(founder = intent.founder).withSuggestedAmount() }

            is VendorIntent.AmountChanged -> editActivate { copy(amount = intent.text.filter { !it.isWhitespace() }) }

            is VendorIntent.NoteChanged -> editActivate { copy(note = intent.text) }

            VendorIntent.ConfirmActivate -> confirmActivate()

            is VendorIntent.AskSuspend -> setState { copy(dialog = VendorDialog.ConfirmSuspend(intent.shopId), failure = null) }

            VendorIntent.ConfirmSuspend -> {
                val d = currentState.dialog as? VendorDialog.ConfirmSuspend ?: return
                val shop = currentState.shop(d.shopId) ?: return
                run { suspend(shop) }
            }

            is VendorIntent.Resume -> {
                val shop = currentState.shop(intent.shopId) ?: return
                run { resume(shop) }
            }

            is VendorIntent.GiveReferralMonth -> {
                val (referred, referrer) = currentState.referrals.find { it.first.id == intent.shopId } ?: return
                val before = currentState.panel?.let { com.barberia.feature.vendor.domain.Referrals.rewardedBy(it.shops, referrer.id) } ?: 0
                run { giveReferral(referred, referrer, before) }
            }

            VendorIntent.CloseDialog -> setState { copy(dialog = null, failure = null) }

            VendorIntent.DismissFailure -> setState { copy(failure = null) }
        }
    }

    private fun editActivate(f: VendorDialog.Activate.() -> VendorDialog.Activate) {
        val d = currentState.dialog as? VendorDialog.Activate ?: return
        setState { copy(dialog = d.f(), failure = null) }
    }

    private suspend fun confirmActivate() {
        val d = currentState.dialog as? VendorDialog.Activate ?: return
        val shop = currentState.shop(d.shopId) ?: return
        val amount = if (d.amount.isBlank()) {
            null
        } else {
            d.amount.toIntOrNull()
                ?: return setState { copy(failure = VendorFailure.InvalidPayment) }
        }
        run { activate(shop, d.plan, d.term, amount, d.note) }
    }

    private suspend fun run(action: suspend () -> VendorResult<Unit>) {
        setState { copy(busy = true, failure = null) }
        when (val r = action()) {
            is AppResult.Success -> {
                setState { copy(busy = false, dialog = null) }
                reload()
            }

            is AppResult.Failure -> setState { copy(busy = false, failure = r.error) }
        }
    }

    private suspend fun reload() {
        setState { copy(loading = true) }
        when (val r = load()) {
            is AppResult.Success -> setState { copy(loading = false, panel = r.value, now = clock.instant()) }
            is AppResult.Failure -> setState { copy(loading = false, failure = r.error) }
        }
    }
}

data class VendorAccessState(val isVendor: Boolean = false) : UiState

sealed interface VendorAccessIntent : UiIntent

/** Solo decide si mostrar la entrada al panel (1 lectura de `vendors/{uid}`). */
class VendorAccessViewModel(observeUser: ObserveSessionUserUseCase, private val isVendor: IsVendorUseCase) :
    MviViewModel<VendorAccessState, VendorAccessIntent, VendorEffect>(VendorAccessState()) {
    init {
        launchInScope {
            observeUser().map { it?.uid }.distinctUntilChanged().collect { uid ->
                val vendor = uid != null && (isVendor(uid) as? AppResult.Success)?.value == true
                setState { copy(isVendor = vendor) }
            }
        }
    }

    override suspend fun handleIntent(intent: VendorAccessIntent) = Unit
}
