package com.barberia.feature.shop.presentation.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberChip
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberFormDialog
import com.barberia.core.designsystem.component.BarberNoticeCard
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.component.BarberTopBar
import com.barberia.core.designsystem.component.Tone
import com.barberia.core.designsystem.tap.OutlinedButton
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.Inventory
import com.barberia.feature.booking.domain.usecase.ObserveInventoryUseCase
import com.barberia.feature.booking.domain.usecase.SetStockUseCase
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.messageRes
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

/** INV-1: «Piezas que tienes» de un producto (vacío mientras escribe). */
data class StockForm(val productId: String, val count: String, val saving: Boolean = false, val failure: BookingFailure? = null)

data class InventoryState(
    val tenantId: String? = null,
    val isOwner: Boolean = false,
    /** Solo productos (extras de 0 min), activos primero. */
    val products: List<Extra> = emptyList(),
    val inventory: Inventory = Inventory.EMPTY,
    val form: StockForm? = null,
    val failure: BookingFailure? = null
) : UiState {
    val low: List<Pair<Extra, Int>> get() = inventory.low(products)
}

sealed interface InventoryIntent : UiIntent {
    /** Controlar un producto o corregir sus piezas: abre el formulario con lo que hay. */
    data class EditCount(val productId: String) : InventoryIntent
    data class CountChanged(val text: String) : InventoryIntent
    data object SaveCount : InventoryIntent
    data object DismissForm : InventoryIntent

    /** Llegó mercancía: suma sin pisar lo que se vende al mismo tiempo. */
    data class Receive(val productId: String, val quantity: Int) : InventoryIntent
    data class StopTracking(val productId: String) : InventoryIntent
    data object DismissFailure : InventoryIntent
}

sealed interface InventoryEffect : UiEffect

/** INV-1: el dueño ve cuántas piezas tiene de cada producto, las corrige y suma lo que llega. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModel(
    observeUser: ObserveSessionUserUseCase,
    observeCatalog: ObserveCatalogUseCase,
    observeInventory: ObserveInventoryUseCase,
    private val setStock: SetStockUseCase
) : MviViewModel<InventoryState, InventoryIntent, InventoryEffect>(InventoryState()) {

    private val shop = MutableStateFlow<String?>(null)

    init {
        launchInScope {
            observeUser().map { u -> u?.staffTenantId to (u?.staffRole == StaffRole.OWNER) }.distinctUntilChanged().collect { (t, owner) ->
                setState { copy(tenantId = t, isOwner = owner) }
                shop.value = t
            }
        }
        launchInScope {
            shop.flatMapLatest { t -> if (t == null) emptyFlow() else observeCatalog(t).catch { } }
                .collect { c -> setState { copy(products = c.extras.filter { it.isProduct }.sortedByDescending { it.active }) } }
        }
        launchInScope {
            shop.flatMapLatest { t -> if (t == null) emptyFlow() else observeInventory(t).catch { } }
                .collect { inv -> setState { copy(inventory = inv) } }
        }
    }

    override suspend fun handleIntent(intent: InventoryIntent) {
        when (intent) {
            is InventoryIntent.EditCount ->
                setState { copy(form = StockForm(intent.productId, inventory.count(intent.productId)?.coerceAtLeast(0)?.toString() ?: "")) }

            is InventoryIntent.CountChanged ->
                setState { copy(form = form?.copy(count = intent.text.filter(Char::isDigit).take(MAX_DIGITS), failure = null)) }

            InventoryIntent.SaveCount -> saveCount()

            InventoryIntent.DismissForm -> setState { copy(form = null) }

            is InventoryIntent.Receive -> run(setStock::receive, intent.productId, intent.quantity)

            is InventoryIntent.StopTracking -> {
                val t = currentState.tenantId ?: return
                report(setStock(t, intent.productId, null))
            }

            InventoryIntent.DismissFailure -> setState { copy(failure = null) }
        }
    }

    private suspend fun saveCount() {
        val form = currentState.form ?: return
        val t = currentState.tenantId ?: return
        val count = form.count.toIntOrNull() ?: return setState { copy(form = form.copy(failure = BookingFailure.InvalidQuantity)) }
        setState { copy(form = form.copy(saving = true)) }
        when (val r = setStock(t, form.productId, count)) {
            is AppResult.Success -> setState { copy(form = null) }
            is AppResult.Failure -> setState { copy(form = form.copy(saving = false, failure = r.error)) }
        }
    }

    private suspend fun run(
        action: suspend (String, String, Int) -> com.barberia.feature.booking.domain.model.BookingResult<Unit>,
        productId: String,
        quantity: Int
    ) {
        val t = currentState.tenantId ?: return
        report(action(t, productId, quantity))
    }

    private fun report(r: com.barberia.feature.booking.domain.model.BookingResult<Unit>) {
        if (r is AppResult.Failure) setState { copy(failure = r.error) }
    }

    private companion object {
        const val MAX_DIGITS = 5
    }
}

@Composable
fun InventoryRoute(onBack: () -> Unit, viewModel: InventoryViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    InventoryScreen(state, viewModel::onIntent, onBack)
}

@Composable
internal fun InventoryScreen(state: InventoryState, onIntent: (InventoryIntent) -> Unit, onBack: () -> Unit) {
    var receiving by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(topBar = { BarberTopBar(stringResource(R.string.inventory_title), onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.inventory_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.products.isEmpty()) {
                BarberNoticeCard(tone = Tone.INFO) { Text(stringResource(R.string.inventory_empty), Modifier.padding(16.dp)) }
            }
            state.products.forEach { p ->
                ProductStock(p, state.inventory.count(p.id), state.isOwner, onIntent) { receiving = p.id }
            }
        }
    }
    state.form?.let { form ->
        val name = state.products.find { it.id == form.productId }?.name.orEmpty()
        BarberFormDialog(
            title = stringResource(R.string.inventory_count_title, name),
            subtitle = stringResource(R.string.inventory_count_subtitle),
            onDismiss = { onIntent(InventoryIntent.DismissForm) },
            confirmText = stringResource(R.string.inventory_save),
            onConfirm = { onIntent(InventoryIntent.SaveCount) },
            confirmEnabled = form.count.isNotEmpty() && !form.saving,
            saving = form.saving,
            icon = Icons.Filled.ShoppingCart
        ) {
            BarberTextField(
                form.count,
                { onIntent(InventoryIntent.CountChanged(it)) },
                stringResource(R.string.inventory_count_label),
                keyboardType = KeyboardType.Number,
                error = form.failure?.let { stringResource(it.messageRes()) }
            )
        }
    }
    receiving?.let { id ->
        ReceiveDialog(state.products.find { it.id == id }?.name.orEmpty(), onDismiss = { receiving = null }) { qty ->
            receiving = null
            onIntent(InventoryIntent.Receive(id, qty))
        }
    }
    BarberFailureDialog(state.failure, onDismiss = { onIntent(InventoryIntent.DismissFailure) }) { stringResource(it.messageRes()) }
}

@Composable
private fun ProductStock(p: Extra, count: Int?, isOwner: Boolean, onIntent: (InventoryIntent) -> Unit, onReceive: () -> Unit) {
    val low = count != null && count <= Inventory.LOW
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (low) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (p.active) p.price.label else stringResource(R.string.inventory_inactive),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (count != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            count.coerceAtLeast(0).toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (low) {
                                stringResource(
                                    R.string.inventory_low
                                )
                            } else {
                                pluralStringResource(R.plurals.inventory_pieces, count, count)
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    Text(stringResource(R.string.inventory_untracked), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (isOwner) {
                if (count == null) {
                    OutlinedButton(onClick = { onIntent(InventoryIntent.EditCount(p.id)) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.inventory_track))
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onReceive, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.inventory_receive))
                        }
                        OutlinedButton(onClick = { onIntent(InventoryIntent.EditCount(p.id)) }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.inventory_fix))
                        }
                    }
                    TextButton({ onIntent(InventoryIntent.StopTracking(p.id)) }) { Text(stringResource(R.string.inventory_stop)) }
                }
            }
        }
    }
}

/** INV-1: «Llegó mercancía»: cuántas piezas llegaron (atajos de 6, 12 y 24, o escribirlas). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReceiveDialog(name: String, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val qty = text.toIntOrNull()?.takeIf { it in 1..Inventory.MAX_RECEIVED }
    BarberFormDialog(
        title = stringResource(R.string.inventory_receive_title, name),
        subtitle = stringResource(R.string.inventory_receive_subtitle),
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.inventory_receive_confirm),
        onConfirm = { qty?.let(onConfirm) },
        confirmEnabled = qty != null,
        icon = Icons.Filled.ShoppingCart
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(6, 12, 24).forEach { n -> BarberChip("+$n", text == n.toString(), { text = n.toString() }) }
            }
            BarberTextField(
                text,
                { text = it.filter(Char::isDigit).take(3) },
                stringResource(R.string.inventory_receive_label),
                keyboardType = KeyboardType.Number
            )
        }
    }
}
