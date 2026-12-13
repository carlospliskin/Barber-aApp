package com.barberia.feature.vendor.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.BarberChip
import com.barberia.core.designsystem.component.BarberFormDialog
import com.barberia.core.designsystem.component.BarberSettingsGroup
import com.barberia.core.designsystem.component.BarberSettingsRow
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.component.BarberTopBar
import com.barberia.core.designsystem.component.Tone
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseState
import com.barberia.feature.license.domain.LicenseTerm
import com.barberia.feature.license.domain.PlanPrices
import com.barberia.feature.vendor.domain.Attention
import com.barberia.feature.vendor.domain.VendorFailure
import com.barberia.feature.vendor.domain.VendorFilter
import com.barberia.feature.vendor.domain.VendorShop
import java.text.NumberFormat
import java.util.Locale
import org.koin.androidx.compose.koinViewModel

@Composable
fun VendorRoute(onBack: () -> Unit, onNews: (() -> Unit)? = null, viewModel: VendorViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    VendorScreen(state, viewModel::onIntent, onBack, onNews)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VendorScreen(state: VendorState, onIntent: (VendorIntent) -> Unit, onBack: () -> Unit, onNews: (() -> Unit)? = null) {
    Scaffold(
        topBar = {
            BarberTopBar(stringResource(R.string.vendor_title), onBack) {
                // NEWS-1: escribir noticias para la campanita de clientes y dueños.
                if (state.isVendor && onNews != null) TextButton(onClick = onNews) { Text(stringResource(R.string.vendor_news)) }
                TextButton(onClick = { onIntent(VendorIntent.Refresh) }, enabled = !state.loading) {
                    Text(stringResource(R.string.vendor_refresh))
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.isVendor && !state.loading) {
                Text(stringResource(R.string.vendor_not_allowed), color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            state.failure?.takeIf {
                state.dialog == null
            }?.let { Text(stringResource(it.messageRes()), color = MaterialTheme.colorScheme.tertiary) }
            val panel = state.panel
            if (panel == null) {
                if (state.loading) CircularProgressIndicator()
                return@Column
            }
            val s = panel.stats
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat(money(s.monthIncome), stringResource(R.string.vendor_stat_income), Modifier.weight(1f), accent = true)
                Stat(s.attention.toString(), stringResource(R.string.vendor_stat_attention), Modifier.weight(1f), accent = s.attention > 0)
            }
            Text(
                stringResource(R.string.vendor_stat_line, s.total, s.trial, s.active, s.overdue, s.suspended),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VendorFilter.entries) { f ->
                    BarberChip(text = stringResource(f.labelRes()), selected = f == state.filter, onClick = {
                        onIntent(VendorIntent.SelectFilter(f))
                    })
                }
            }
            if (state.visible.isEmpty()) {
                Text(stringResource(R.string.vendor_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.visible.forEachIndexed { i, shop ->
                if (i > 0) HorizontalDivider()
                ShopRow(shop, state.reasons[shop.id], state, onIntent)
            }
            VendorContactCard(Modifier.padding(top = 12.dp)) // LIC-3
        }
    }
    when (val d = state.dialog) {
        is VendorDialog.Activate -> ActivateDialog(d, state, onIntent)

        is VendorDialog.ConfirmSuspend -> BarberFormDialog(
            title = stringResource(R.string.vendor_suspend_title, state.shop(d.shopId)?.name.orEmpty()),
            onDismiss = { onIntent(VendorIntent.CloseDialog) },
            confirmText = stringResource(R.string.vendor_suspend),
            onConfirm = { onIntent(VendorIntent.ConfirmSuspend) },
            dismissText = stringResource(R.string.vendor_cancel),
            confirmEnabled = !state.busy,
            saving = state.busy,
            confirmTone = Tone.DANGER,
            icon = Icons.Filled.Warning
        ) { Text(stringResource(R.string.vendor_suspend_body), color = MaterialTheme.colorScheme.onSurfaceVariant) }

        null -> Unit
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier, accent: Boolean) {
    OutlinedCard(modifier, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(
                value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShopRow(shop: VendorShop, attention: Attention?, state: VendorState, onIntent: (VendorIntent) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(shop.name.ifBlank { shop.id }, style = MaterialTheme.typography.titleMedium)
        Text(licenseLine(shop, state), color = MaterialTheme.colorScheme.onSurfaceVariant)
        attention?.let { Text(reasonText(it), color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall) }
        // REF-1
        state.referrerName(shop.id)?.let { by ->
            Text(
                stringResource(if (shop.referralRewarded) R.string.vendor_referred_done else R.string.vendor_referred_by, by),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // REF-1-c: cuántos lleva hacia su mes gratis (uno por cada 3 recomendados que pagan).
        state.referralProgress(shop.id).takeIf { it > 0 }?.let { n ->
            Text(
                stringResource(R.string.vendor_referral_progress, n),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (state.referrals.any { it.first.id == shop.id }) {
                TextButton(onClick = { onIntent(VendorIntent.GiveReferralMonth(shop.id)) }, enabled = !state.busy) {
                    Text(stringResource(R.string.vendor_referral_give))
                }
            }
            val st = shop.state(state.now)
            TextButton(onClick = { onIntent(VendorIntent.OpenActivate(shop.id)) }, enabled = !state.busy) {
                Text(
                    stringResource(
                        if (st is LicenseState.Active ||
                            st is LicenseState.Grace
                        ) {
                            R.string.vendor_renew
                        } else {
                            R.string.vendor_activate
                        }
                    )
                )
            }
            if (st == LicenseState.Suspended) {
                TextButton(onClick = {
                    onIntent(VendorIntent.Resume(shop.id))
                }, enabled = !state.busy) { Text(stringResource(R.string.vendor_resume)) }
            } else if (shop.license != null) {
                TextButton(onClick = { onIntent(VendorIntent.AskSuspend(shop.id)) }, enabled = !state.busy) {
                    Text(stringResource(R.string.vendor_suspend), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun licenseLine(shop: VendorShop, state: VendorState): String {
    val plan = shop.license?.plan?.let { stringResource(it.labelRes()) } ?: return stringResource(R.string.vendor_no_license)
    val status = when (val st = shop.state(state.now)) {
        is LicenseState.Trial -> stringResource(R.string.vendor_state_trial, st.daysLeft)

        is LicenseState.Active -> st.daysLeft?.let { stringResource(R.string.vendor_state_active, it) }
            ?: stringResource(R.string.vendor_state_lifetime)

        LicenseState.TrialEnded -> stringResource(R.string.vendor_state_trial_over)

        LicenseState.Expired -> stringResource(R.string.vendor_state_expired)

        is LicenseState.Grace -> stringResource(R.string.vendor_state_grace, st.daysLeft)

        LicenseState.Suspended -> stringResource(R.string.vendor_state_suspended)

        LicenseState.Missing -> stringResource(R.string.vendor_no_license)
    }
    return "$plan · $status"
}

@Composable
private fun reasonText(a: Attention): String = when (a.reason) {
    Attention.Reason.NO_LICENSE -> stringResource(R.string.vendor_reason_no_license)
    Attention.Reason.OVERDUE -> stringResource(R.string.vendor_reason_overdue, a.days ?: 0)
    Attention.Reason.GRACE -> stringResource(R.string.vendor_reason_grace, a.days ?: 0)
    Attention.Reason.TRIAL_OVER -> stringResource(R.string.vendor_reason_trial_over, a.days ?: 0)
    Attention.Reason.TRIAL_ENDING -> stringResource(R.string.vendor_reason_trial_ending, a.days ?: 0)
    Attention.Reason.PAID_ENDING -> stringResource(R.string.vendor_reason_paid_ending, a.days ?: 0)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActivateDialog(d: VendorDialog.Activate, state: VendorState, onIntent: (VendorIntent) -> Unit) {
    val shop = state.shop(d.shopId)
    BarberFormDialog(
        title = stringResource(R.string.vendor_activate_title, shop?.name.orEmpty()),
        onDismiss = { onIntent(VendorIntent.CloseDialog) },
        confirmText = stringResource(R.string.vendor_activate_confirm),
        onConfirm = { onIntent(VendorIntent.ConfirmActivate) },
        dismissText = stringResource(R.string.vendor_cancel),
        confirmEnabled = !state.busy,
        saving = state.busy,
        icon = Icons.Filled.CheckCircle
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.vendor_plan), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlanPrices.PLANS.forEach { p ->
                    BarberChip(text = stringResource(p.labelRes()), selected = p == d.plan, onClick = {
                        onIntent(VendorIntent.PlanChanged(p))
                    })
                }
            }
            Text(stringResource(R.string.vendor_term), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LicenseTerm.entries.forEach { t ->
                    BarberChip(
                        text = stringResource(t.labelRes()),
                        selected = t == d.term,
                        onClick = { onIntent(VendorIntent.TermChanged(t)) }
                    )
                }
            }
            if (d.term == LicenseTerm.YEAR) {
                BarberChip(
                    text = stringResource(R.string.vendor_founder),
                    selected = d.founder,
                    onClick = { onIntent(VendorIntent.FounderChanged(!d.founder)) }
                )
            }
            BarberTextField(
                d.amount,
                { onIntent(VendorIntent.AmountChanged(it)) },
                stringResource(R.string.vendor_amount),
                keyboardType = KeyboardType.Number,
                error = state.failure?.let { stringResource(it.messageRes()) }
            )
            BarberTextField(d.note, { onIntent(VendorIntent.NoteChanged(it)) }, stringResource(R.string.vendor_note))
            if (shop?.state(state.now).let { it is LicenseState.Active || it is LicenseState.Grace } && d.term != LicenseTerm.LIFETIME) {
                Text(
                    stringResource(R.string.vendor_renew_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

/** Entrada al panel en Ajustes: solo la ve quien tiene `vendors/{uid}`. */
@Composable
fun VendorEntryCard(onOpen: () -> Unit, modifier: Modifier = Modifier, viewModel: VendorAccessViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.isVendor) return
    BarberSettingsGroup(null, modifier) {
        BarberSettingsRow(
            Icons.Filled.Build,
            stringResource(R.string.vendor_entry_title),
            onOpen,
            stringResource(R.string.vendor_entry_body)
        )
    }
}

private fun money(pesos: Int): String = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).apply {
    maximumFractionDigits = 0
}.format(pesos)

private fun VendorFilter.labelRes() = when (this) {
    VendorFilter.ATTENTION -> R.string.vendor_filter_attention
    VendorFilter.TRIAL -> R.string.vendor_filter_trial
    VendorFilter.ACTIVE -> R.string.vendor_filter_active
    VendorFilter.OVERDUE -> R.string.vendor_filter_overdue
    VendorFilter.SUSPENDED -> R.string.vendor_filter_suspended
    VendorFilter.ALL -> R.string.vendor_filter_all
}

private fun LicensePlan.labelRes() = when (this) {
    LicensePlan.TRIAL -> R.string.vendor_plan_trial
    LicensePlan.BASIC -> R.string.vendor_plan_basic
    LicensePlan.PRO -> R.string.vendor_plan_pro
    LicensePlan.TEAM -> R.string.vendor_plan_team
}

private fun LicenseTerm.labelRes() = when (this) {
    LicenseTerm.MONTH -> R.string.vendor_term_month
    LicenseTerm.YEAR -> R.string.vendor_term_year
    LicenseTerm.LIFETIME -> R.string.vendor_term_lifetime
}

fun VendorFailure.messageRes() = when (this) {
    VendorFailure.NoConnection -> R.string.vendor_error_connection
    VendorFailure.NotAllowed -> R.string.vendor_error_not_allowed
    VendorFailure.InvalidPayment -> R.string.vendor_error_payment
    VendorFailure.CannotResume -> R.string.vendor_error_resume
    VendorFailure.NoLicense -> R.string.vendor_no_license
    VendorFailure.InvalidContact -> R.string.vendor_error_contact
    VendorFailure.NotEligible -> R.string.vendor_error_referral
    VendorFailure.Unknown -> R.string.vendor_error_unknown
}
