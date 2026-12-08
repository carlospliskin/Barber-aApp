package com.barberia.feature.booking.presentation.owner

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberSheet
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseTerm
import com.barberia.feature.license.domain.PlanOffer
import com.barberia.feature.license.domain.VendorContact

/**
 * PL-1: los planes con su precio y los pasos para pagar por transferencia: elegir, transferir (CLABE que se copia),
 * mandar el comprobante por WhatsApp con el mensaje ya escrito y esperar la activación.
 */
@Composable
internal fun PlansSheet(state: ShopLicenseState, onIntent: (ShopLicenseIntent) -> Unit) {
    BarberSheet({ onIntent(ShopLicenseIntent.ClosePlans) }) { PlansContent(state, onIntent) }
}

/**
 * PL-1b: el contenido va aparte para mostrarlo DENTRO de una hoja que ya está abierta (Ajustes → Tu plan).
 * Dos hojas modales encimadas se peleaban el gesto y la de abajo "temblaba".
 */
@Composable
internal fun PlansContent(state: ShopLicenseState, onIntent: (ShopLicenseIntent) -> Unit) {
    val contact = state.contact
    Column {
        Text(stringResource(R.string.plans_title), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(R.string.plans_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val priced = PlanOffer.ALL.filter { it in contact?.prices.orEmpty() }
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (priced.isEmpty() && !state.contactFailed) {
                Text(stringResource(R.string.plans_no_prices), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            priced.forEach { offer ->
                OfferRow(offer, contact!!.prices.getValue(offer), offer == state.selected) { onIntent(ShopLicenseIntent.Select(offer)) }
            }
        }
        if (contact == null) {
            if (state.contactFailed) Text(stringResource(R.string.plans_offline), color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        val price = state.selected?.let { contact.prices[it] }
        if (contact.canReceiveTransfer) {
            Step(1, stringResource(R.string.plans_step_transfer, price?.let { "$$it" } ?: stringResource(R.string.plans_the_amount)))
            BankCard(contact)
            Step(2, stringResource(R.string.plans_step_receipt))
        } else {
            Step(1, stringResource(R.string.plans_step_ask))
        }
        Step(if (contact.canReceiveTransfer) 3 else 2, stringResource(R.string.plans_step_activate))
        val context = LocalContext.current
        val message = state.selected?.let { o ->
            stringResource(
                if (contact.canReceiveTransfer) R.string.plans_msg_paid else R.string.plans_msg_ask,
                stringResource(o.titleRes()),
                stringResource(o.termRes()),
                price?.let { "$$it" }.orEmpty()
            )
        } ?: stringResource(R.string.license_contact_message)
        BarberButton(
            stringResource(
                if (contact.canReceiveTransfer) R.string.plans_send_receipt else R.string.license_contact_whatsapp,
                contact.name
            ),
            {
                val open = Intent(Intent.ACTION_VIEW, contact.whatsappLink(message).toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(open) }
            },
            Modifier.fillMaxWidth().padding(top = 12.dp)
        )
    }
}

@Composable
private fun OfferRow(offer: PlanOffer, pesos: Int, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) cs.primary.copy(alpha = 0.14f) else cs.surfaceVariant,
        contentColor = cs.onSurface,
        border = BorderStroke(1.dp, if (selected) cs.primary else cs.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(offer.titleRes()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.plans_offer_sub, stringResource(offer.termRes()), offer.plan.maxBarbers),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
            Text("$$pesos", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = cs.primary)
        }
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text("$n", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun BankCard(contact: VendorContact) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().padding(start = 38.dp, bottom = 4.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.plans_bank, contact.bank), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.plans_holder, contact.holder), style = MaterialTheme.typography.bodyMedium)
            Text(
                contact.clabe.chunked(CLABE_GROUP).joinToString(" "),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(contact.clabe))
                copied = true
            }) { Text(stringResource(if (copied) R.string.plans_clabe_copied else R.string.plans_copy_clabe)) }
        }
    }
}

private const val CLABE_GROUP = 3

private fun PlanOffer.titleRes() = if (plan == LicensePlan.PRO) R.string.license_plan_pro else R.string.license_plan_basic

private fun PlanOffer.termRes() = if (term == LicenseTerm.YEAR) R.string.plans_term_year else R.string.plans_term_life
