package com.barberia.feature.shop.presentation.sales

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberChip
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberFormDialog
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.component.BarberNoticeCard
import com.barberia.core.designsystem.component.BarberTopBar
import com.barberia.core.designsystem.component.Tone
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.RepeatableIntent
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.CounterSale
import com.barberia.feature.booking.domain.model.MonthSales
import com.barberia.feature.booking.domain.model.SalesLine
import com.barberia.feature.booking.domain.model.WeekHour
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMonthSalesUseCase
import com.barberia.feature.booking.domain.usecase.SellAtCounterUseCase
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.asBookingFailure
import com.barberia.feature.booking.presentation.common.messageRes
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import java.time.Clock
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

/** VT-1: ventas del mes y horas pico. Lee un solo documento por mes (`stats/{yyyy-MM}`). */
data class SalesState(
    val tenantId: String? = null,
    val month: YearMonth? = null,
    val currentMonth: YearMonth? = null,
    val sales: MonthSales = MonthSales.EMPTY,
    val loading: Boolean = true,
    val noAccess: Boolean = false,
    val failure: BookingFailure? = null,
    /** PRD-2: productos que se pueden vender en mostrador (extras de 0 min activos). */
    val products: List<Extra> = emptyList(),
    val counter: CounterForm? = null,
    /** INV-1: piezas de los productos que se controlan. */
    val inventory: com.barberia.feature.booking.domain.model.Inventory = com.barberia.feature.booking.domain.model.Inventory.EMPTY,
    /** PRD-2: la última venta de mostrador (para el aviso «Vendido»). */
    val sold: CounterSale? = null,
    /** PRD-2-c: la venta que se acaba de deshacer (aviso) y si se está deshaciendo. */
    val undone: CounterSale? = null,
    val undoing: Boolean = false,
    /** PRD-2-b: el barbero solo vende en mostrador; el resumen del mes es del dueño. */
    val sellOnly: Boolean = false,
    /** PRD-2-d: ventas de mostrador de hoy (solo el dueño), la más reciente primero. */
    val today: List<CounterSale> = emptyList(),
    /** PROP-1-b: cierre de hoy (solo el dueño): citas del día + [today]. */
    val dayAppointments: List<com.barberia.feature.booking.domain.model.Appointment> = emptyList(),
    /** Zona de la barbería (para la hora de cada venta). */
    val zone: ZoneId = ZoneId.of("America/Mexico_City"),
    /** RATE-2: estrellas de cada barbero activo (nombre y promedio), solo el dueño. */
    val ratings: List<Pair<String, com.barberia.feature.booking.domain.model.BarberRating>> = emptyList()
) : UiState {
    /** No hay ventas en meses que no han llegado. */
    val canGoNext: Boolean get() = month != null && currentMonth != null && month < currentMonth

    /** PROP-1-b: cobrado hoy, mostrador y propinas por barbero. */
    val dayClose: com.barberia.feature.booking.domain.model.DayClose
        get() = com.barberia.feature.booking.domain.model.DayClose.of(dayAppointments, today)
}

/** PRD-2: diálogo «Venta de mostrador». */
data class CounterForm(val productId: String?, val quantity: Int = 1, val saving: Boolean = false, val failure: BookingFailure? = null)

sealed interface SalesIntent : UiIntent {
    data object PreviousMonth : SalesIntent, RepeatableIntent
    data object NextMonth : SalesIntent, RepeatableIntent

    data object OpenCounterSale : SalesIntent
    data class CounterProductSelected(val productId: String) : SalesIntent

    /** +1 o -1 (de 1 a 99). */
    data class CounterQuantityChanged(val delta: Int) :
        SalesIntent,
        RepeatableIntent
    data object ConfirmCounterSale : SalesIntent
    data object DismissCounterSale : SalesIntent
    data object DismissSold : SalesIntent

    /** PRD-2-c: deshacer la venta del aviso «Vendido» (se hizo por error). */
    data object UndoSold : SalesIntent

    /** PRD-2-d: deshacer una venta de hoy desde la lista (solo el dueño). */
    data class UndoSale(val id: String) : SalesIntent
}

sealed interface SalesEffect : UiEffect

private data class SalesQuery(val tenantId: String, val month: YearMonth)

@OptIn(ExperimentalCoroutinesApi::class)
class SalesViewModel(
    observeUser: ObserveSessionUserUseCase,
    private val getBarbershop: GetBarbershopUseCase,
    observeSales: ObserveMonthSalesUseCase,
    observeCatalog: ObserveCatalogUseCase,
    private val sellAtCounter: SellAtCounterUseCase,
    private val undoCounterSale: com.barberia.feature.booking.domain.usecase.UndoCounterSaleUseCase,
    observeDayCounterSales: com.barberia.feature.booking.domain.usecase.ObserveDayCounterSalesUseCase,
    private val clock: Clock,
    private val publishPopular: com.barberia.feature.booking.domain.usecase.PublishPopularStyleUseCase,
    observeAgenda: com.barberia.feature.booking.domain.usecase.ObserveAgendaUseCase,
    observeInventory: com.barberia.feature.booking.domain.usecase.ObserveInventoryUseCase,
    private val getRatings: com.barberia.feature.booking.domain.usecase.GetBarberRatingsUseCase
) : MviViewModel<SalesState, SalesIntent, SalesEffect>(SalesState()) {

    private val query = MutableStateFlow<SalesQuery?>(null)

    /** PRD-2-b: la barbería del personal (dueño o barbero), para los productos que se venden. */
    private val shop = MutableStateFlow<String?>(null)

    /** PRD-2-d: barbería y día cuyas ventas de mostrador se listan (solo el dueño). */
    private val today = MutableStateFlow<Pair<String, java.time.LocalDate>?>(null)
    private var uid: String? = null

    /** RATE-2: la barbería del dueño (el barbero no ve las estrellas). */
    private val ownerShop = MutableStateFlow<String?>(null)
    private var zone: ZoneId = DEFAULT_ZONE

    init {
        launchInScope {
            observeUser()
                .map { u -> Triple(u?.staffTenantId, u?.staffRole, u?.uid) }
                .distinctUntilChanged()
                .collect { (tenantId, role, userId) ->
                    uid = userId
                    if (tenantId == null || role == null) return@collect
                    zone = (getBarbershop(tenantId) as? AppResult.Success)?.value?.zone ?: DEFAULT_ZONE
                    shop.value = tenantId
                    setState { copy(zone = this@SalesViewModel.zone) }
                    // Las ventas de la barbería son del dueño; el barbero no las ve, pero vende en mostrador (PRD-2-b).
                    if (role != StaffRole.OWNER) {
                        setState {
                            copy(
                                tenantId = tenantId,
                                sellOnly = true,
                                noAccess = false,
                                loading = false,
                                sales = MonthSales.EMPTY,
                                month = null
                            )
                        }
                        query.value = null
                        return@collect
                    }
                    val now = YearMonth.now(clock.withZone(zone))
                    setState { copy(tenantId = tenantId, month = now, currentMonth = now, noAccess = false) }
                    query.value = SalesQuery(tenantId, now)
                    ownerShop.value = tenantId
                    today.value = tenantId to java.time.LocalDate.now(clock.withZone(zone))
                }
        }
        launchInScope {
            query.flatMapLatest { q ->
                if (q == null) {
                    emptyFlow()
                } else {
                    observeSales(q.tenantId, q.month).catch { e ->
                        val f = e.asBookingFailure()
                        setState { copy(failure = f, noAccess = f == BookingFailure.NoAccess, loading = false) }
                    }
                }
            }.collect { s ->
                setState { copy(sales = s, loading = false, failure = null) }
                publishPopularIfNew(s)
            }
        }
        // PRD-2-d: las ventas de mostrador de hoy (una lectura por venta).
        launchInScope {
            today.flatMapLatest { q ->
                if (q == null) emptyFlow() else observeDayCounterSales(q.first, q.second).catch { }
            }.collect { list -> setState { copy(today = list) } }
        }
        // PROP-1-b: las citas de hoy para el cierre (la misma consulta que la agenda del día; casi siempre en caché).
        launchInScope {
            today.flatMapLatest { q ->
                if (q == null) emptyFlow() else observeAgenda(q.first, q.second, null).catch { }
            }.collect { list -> setState { copy(dayAppointments = list) } }
        }
        // PRD-2: los productos del catálogo (1 documento, ya en caché).
        launchInScope {
            shop.flatMapLatest { t ->
                if (t == null) emptyFlow() else observeCatalog(t).catch { }
            }.collect { c -> setState { copy(products = c.bookableExtras.filter { it.isProduct }) } }
        }
        // RATE-2: una consulta de promedio por barbero activo, al abrir y si cambian los barberos (no por mes).
        launchInScope {
            ownerShop.flatMapLatest { t ->
                if (t == null) {
                    emptyFlow()
                } else {
                    observeCatalog(t).catch { }.map { c -> t to c.barbers.filter { it.active }.map { it.id to it.name } }
                }
            }.distinctUntilChanged().collect { (t, barbers) ->
                val r = getRatings(t, barbers.map { it.first })
                if (r is AppResult.Success) setState { copy(ratings = barbers.map { (id, name) -> name to r.value.getValue(id) }) }
            }
        }
        // INV-1: piezas que quedan de cada producto (1 documento; se ven al vender).
        launchInScope {
            shop.flatMapLatest { t -> if (t == null) emptyFlow() else observeInventory(t).catch { } }
                .collect { inv -> setState { copy(inventory = inv) } }
        }
    }

    /** SUG-1-b: lo último publicado (o leído de la barbería) en esta pantalla, para no releer ni reescribir. */
    private var published: com.barberia.feature.booking.domain.model.PopularStyle? = null

    /** SUG-1-b: solo el dueño, del mes en curso y si cambió el más pedido. Un error no estorba a Ventas. */
    private suspend fun publishPopularIfNew(s: MonthSales) {
        val st = currentState
        val tenantId = st.tenantId ?: return
        if (st.sellOnly || st.month == null || st.month != st.currentMonth) return
        val top = s.topStyle ?: return
        if (top == published) return
        val shop = (getBarbershop(tenantId) as? AppResult.Success)?.value ?: return
        if (publishPopular(shop, s) is AppResult.Success) published = top
    }

    override suspend fun handleIntent(intent: SalesIntent) {
        when (intent) {
            SalesIntent.PreviousMonth -> moveTo { it.minusMonths(1) }

            SalesIntent.NextMonth -> if (currentState.canGoNext) moveTo { it.plusMonths(1) }

            SalesIntent.OpenCounterSale -> setState { copy(counter = CounterForm(products.firstOrNull()?.id), sold = null, undone = null) }

            is SalesIntent.CounterProductSelected -> editCounter { copy(productId = intent.productId, failure = null) }

            is SalesIntent.CounterQuantityChanged ->
                editCounter { copy(quantity = (quantity + intent.delta).coerceIn(1, CounterSale.MAX_QUANTITY), failure = null) }

            SalesIntent.ConfirmCounterSale -> sell()

            SalesIntent.DismissCounterSale -> setState { copy(counter = null) }

            SalesIntent.DismissSold -> setState { copy(sold = null, undone = null) }

            SalesIntent.UndoSold -> currentState.sold?.let { undo(it) }

            is SalesIntent.UndoSale -> currentState.today.find { it.id == intent.id && !it.undone }?.let { undo(it) }
        }
    }

    private fun editCounter(change: CounterForm.() -> CounterForm) = setState { copy(counter = counter?.change()) }

    private suspend fun sell() {
        val form = currentState.counter ?: return
        if (form.saving) return
        val tenantId = currentState.tenantId ?: return
        val seller = uid ?: return
        val product = currentState.products.find { it.id == form.productId } ?: return
        editCounter { copy(saving = true, failure = null) }
        when (val r = sellAtCounter(tenantId, seller, product, form.quantity, zone)) {
            is AppResult.Success -> setState { copy(counter = null, sold = r.value) }
            is AppResult.Failure -> editCounter { copy(saving = false, failure = r.error) }
        }
    }

    /** PRD-2-c: el dueño deshace cuando sea; el barbero, en los primeros 15 min (PRD-2-b). */
    private suspend fun undo(sale: CounterSale) {
        if (currentState.undoing) return
        setState { copy(undoing = true, failure = null) }
        when (val r = undoCounterSale(sale, byOwner = !currentState.sellOnly)) {
            // Si era la del aviso «Vendido», el aviso se va.
            is AppResult.Success -> setState { copy(undoing = false, sold = sold?.takeIf { it.id != sale.id }, undone = sale) }

            is AppResult.Failure -> setState { copy(undoing = false, failure = r.error) }
        }
    }

    private fun moveTo(f: (YearMonth) -> YearMonth) {
        val q = query.value ?: return
        val month = f(q.month)
        setState { copy(month = month, sales = MonthSales.EMPTY, loading = true) }
        query.value = q.copy(month = month)
    }

    private companion object {
        val DEFAULT_ZONE: ZoneId = ZoneId.of("America/Mexico_City")
    }
}

@Composable
fun SalesRoute(onBack: () -> Unit, onOpenInventory: () -> Unit = {}, viewModel: SalesViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val title = stringResource(if (state.sellOnly) R.string.sales_counter_title else R.string.sales_title)
    Scaffold(topBar = { BarberTopBar(title, onBack) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.noAccess) {
                BarberNoticeCard(tone = Tone.DANGER) { Text(stringResource(R.string.sales_no_access), Modifier.padding(16.dp)) }
                return@Column
            }
            if (state.sellOnly) {
                // PRD-2-b: el barbero solo vende; lo explica para que no busque el resumen.
                Text(stringResource(R.string.sales_sell_only), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                MonthSelector(state, viewModel::onIntent)
            }
            // PRD-2: vender un producto sin cita.
            BarberButton(stringResource(R.string.sales_counter_open), {
                viewModel.onIntent(SalesIntent.OpenCounterSale)
            }, Modifier.fillMaxWidth())
            // INV-1: el dueño revisa y ajusta sus piezas desde Ventas.
            if (!state.sellOnly) {
                com.barberia.core.designsystem.tap.OutlinedButton(onClick = onOpenInventory, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.inventory_open))
                }
            }
            state.sold?.let { s ->
                BarberNoticeCard(tone = Tone.INFO) {
                    Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 4.dp)) {
                        Text(stringResource(R.string.sales_counter_sold, s.quantity, s.productName, s.total.label))
                        // PRD-2-c: ¿se vendió por error? Se deshace aquí mismo.
                        TextButton(
                            onClick = { viewModel.onIntent(SalesIntent.UndoSold) },
                            enabled = !state.undoing,
                            modifier = Modifier.align(Alignment.End)
                        ) { Text(stringResource(R.string.sales_counter_undo)) }
                    }
                }
            }
            state.undone?.let { s ->
                BarberNoticeCard(tone = Tone.INFO) {
                    Text(
                        stringResource(R.string.sales_counter_undone, s.quantity, s.productName, s.total.label),
                        Modifier.padding(16.dp)
                    )
                }
            }
            state.failure?.let { f ->
                BarberNoticeCard(tone = Tone.WARNING) { Text(stringResource(f.messageRes()), Modifier.padding(16.dp)) }
            }
            if (state.sellOnly) {
                Spacer(Modifier.height(16.dp))
                return@Column
            }
            if (!state.dayClose.isEmpty) DayCloseCard(state.dayClose)
            if (state.today.isNotEmpty()) TodayCounterSales(state, viewModel::onIntent)
            val s = state.sales
            Kpis(s)
            if (s.completed == 0 && s.counterSales == 0 && !state.loading) {
                BarberNoticeCard(tone = Tone.INFO) { Text(stringResource(R.string.sales_empty), Modifier.padding(16.dp)) }
            } else {
                state.month?.let { DailyBars(s, it) }
                PeakHours(s)
                Ranking(stringResource(R.string.sales_top_services), s.topServices)
                Ranking(stringResource(R.string.sales_top_barbers), s.topBarbers)
                TipsRanking(s)
            }
            BarberRatings(state.ratings) // RATE-2: de siempre, aunque el mes no tenga ventas
            Text(
                stringResource(R.string.sales_footnote),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
        }
    }
    state.counter?.let {
        CounterSaleDialog(it, state.products, canEditCatalog = !state.sellOnly, inventory = state.inventory, onIntent = viewModel::onIntent)
    }
}

/** PRD-2-d: las ventas de mostrador de hoy; el dueño deshace la que se hizo por error, aunque no sea la última. */
@Composable
private fun TodayCounterSales(state: SalesState, onIntent: (SalesIntent) -> Unit) {
    Section(stringResource(R.string.sales_today_title), stringResource(R.string.sales_today_hint)) {
        state.today.forEach { sale ->
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.sales_today_line, sale.quantity, sale.productName),
                        color = if (sale.undone) muted else MaterialTheme.colorScheme.onSurface
                    )
                    val time = sale.soldAt?.atZone(state.zone)?.let { com.barberia.core.common.clock12(it.hour * 60 + it.minute) }.orEmpty()
                    Text(
                        listOf(sale.total.label, time).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = muted
                    )
                }
                if (sale.undone) {
                    Text(stringResource(R.string.sales_today_undone), style = MaterialTheme.typography.labelLarge, color = muted)
                } else {
                    TextButton(onClick = { onIntent(SalesIntent.UndoSale(sale.id)) }, enabled = !state.undoing) {
                        Text(stringResource(R.string.sales_counter_undo))
                    }
                }
            }
        }
    }
}

/** PRD-2: elegir el producto (fichas con precio), la cantidad (− n +) y vender. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CounterSaleDialog(
    form: CounterForm,
    products: List<Extra>,
    canEditCatalog: Boolean = true,
    inventory: com.barberia.feature.booking.domain.model.Inventory = com.barberia.feature.booking.domain.model.Inventory.EMPTY,
    onIntent: (SalesIntent) -> Unit
) {
    val product = products.find { it.id == form.productId }
    BarberFormDialog(
        title = stringResource(R.string.sales_counter_title),
        subtitle = stringResource(R.string.sales_counter_subtitle),
        onDismiss = { onIntent(SalesIntent.DismissCounterSale) },
        confirmText = stringResource(R.string.sales_counter_confirm).takeIf { product != null },
        onConfirm = { onIntent(SalesIntent.ConfirmCounterSale) },
        confirmEnabled = product != null && !form.saving,
        saving = form.saving,
        icon = Icons.Filled.ShoppingCart
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (products.isEmpty()) {
                Text(
                    stringResource(if (canEditCatalog) R.string.sales_counter_no_products else R.string.sales_counter_no_products_barber),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }
            Text(stringResource(R.string.sales_counter_product), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                products.forEach { p ->
                    val left = inventory.count(p.id) // INV-1
                    val label = "${p.name} · ${p.price.label}"
                    BarberChip(
                        if (left ==
                            null
                        ) {
                            label
                        } else {
                            stringResource(R.string.sales_counter_left, label, left.coerceAtLeast(0))
                        },
                        p.id == form.productId,
                        {
                            onIntent(SalesIntent.CounterProductSelected(p.id))
                        }
                    )
                }
            }
            Text(stringResource(R.string.sales_counter_quantity), style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                val less = stringResource(R.string.sales_counter_less)
                val more = stringResource(R.string.sales_counter_more)
                OutlinedIconButton(
                    onClick = { onIntent(SalesIntent.CounterQuantityChanged(-1)) },
                    enabled = form.quantity > 1,
                    modifier = Modifier.semantics { contentDescription = less }
                ) {
                    Text("−", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    form.quantity.toString(),
                    Modifier.width(56.dp).semantics { contentDescription = form.quantity.toString() },
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                OutlinedIconButton(
                    onClick = { onIntent(SalesIntent.CounterQuantityChanged(+1)) },
                    enabled = form.quantity < CounterSale.MAX_QUANTITY,
                    modifier = Modifier.semantics { contentDescription = more }
                ) {
                    Text("+", style = MaterialTheme.typography.titleLarge)
                }
            }
            product?.let {
                Text(
                    stringResource(R.string.sales_counter_total, Money(it.price.cents * form.quantity).label),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            BarberFailureDialog(form.failure) { stringResource(it.messageRes()) } // NET-2
        }
    }
}

@Composable
private fun MonthSelector(state: SalesState, onIntent: (SalesIntent) -> Unit) {
    val month = state.month ?: return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onIntent(SalesIntent.PreviousMonth) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.sales_previous_month))
        }
        Text(
            month.label(),
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        IconButton(onClick = { onIntent(SalesIntent.NextMonth) }, enabled = state.canGoNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.sales_next_month))
        }
    }
}

private fun YearMonth.label(): String {
    val name = month.getDisplayName(TextStyle.FULL_STANDALONE, SPANISH)
    return "${name.replaceFirstChar { it.titlecase(SPANISH) }} $year"
}

@Composable
private fun Kpis(s: MonthSales) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Kpi(stringResource(R.string.sales_kpi_revenue), s.revenue.label, Modifier.weight(1f), accent = true)
            Kpi(stringResource(R.string.sales_kpi_completed), s.completed.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Kpi(stringResource(R.string.sales_kpi_ticket), s.averageTicket.label, Modifier.weight(1f))
            Kpi(stringResource(R.string.sales_kpi_no_shows), s.noShows.toString(), Modifier.weight(1f))
        }
        // PRD-2: ventas de mostrador (solo si hubo).
        if (s.counterSales > 0) {
            val count = pluralStringResource(R.plurals.sales_kpi_counter_count, s.counterSales, s.counterSales)
            Kpi("${stringResource(R.string.sales_kpi_counter)} · $count", s.counter.label, Modifier.fillMaxWidth())
        }
        // PROP-1: propinas (no van en lo cobrado: son de los barberos).
        if (s.tips.cents > 0) Kpi(stringResource(R.string.sales_kpi_tips), s.tips.label, Modifier.fillMaxWidth())
        // VT-4: de lo cobrado, cuánto fue de extras (solo si hubo; se cuentan desde esta versión).
        if (s.extras.cents > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Kpi(stringResource(R.string.sales_kpi_services), s.servicesOnly.label, Modifier.weight(1f))
                Kpi(stringResource(R.string.sales_kpi_extras), s.extras.label, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Kpi(label: String, value: String, modifier: Modifier, accent: Boolean = false) {
    val colors = if (accent) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    } else {
        CardDefaults.cardColors()
    }
    Card(modifier, colors = colors) {
        Column(Modifier.padding(14.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (accent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun Section(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

/** Barras por día del mes; la del mejor día va resaltada. */
@Composable
private fun DailyBars(s: MonthSales, month: YearMonth) {
    val max = s.days.values.maxOfOrNull { it.cents }?.takeIf { it > 0 } ?: return
    val best = s.bestDay
    val subtitle = best?.let { stringResource(R.string.sales_best_day, it, s.days.getValue(it).label) }
    Section(stringResource(R.string.sales_by_day), subtitle) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(BAR_HEIGHT.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            for (day in 1..month.lengthOfMonth()) {
                val cents = s.days[day]?.cents ?: 0
                val fraction = (cents.toFloat() / max).coerceAtLeast(if (cents > 0) MIN_BAR else 0f)
                val color = if (day == best) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(fraction.coerceAtLeast(EMPTY_BAR))
                            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                            .background(if (cents > 0) color else MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(1, 15, month.lengthOfMonth()).forEach {
                Text(it.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Mapa de calor: clientes atendidos por día de la semana y hora. */
@Composable
private fun PeakHours(s: MonthSales) {
    val used = s.hours.filterValues { it > 0 }
    if (used.isEmpty()) return
    val max = used.values.max()
    val from = minOf(used.keys.minOf { it.hour }, DEFAULT_OPEN)
    val to = maxOf(used.keys.maxOf { it.hour }, DEFAULT_CLOSE)
    val peak = s.peak
    val subtitle = peak?.let {
        stringResource(R.string.sales_peak, it.dayLabel(TextStyle.FULL), com.barberia.core.common.hour12(it.hour), used.getValue(it))
    }
    Section(stringResource(R.string.sales_peak_hours), subtitle) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            DayOfWeek.entries.forEach { day ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        WeekHour(day, 0).dayLabel(TextStyle.SHORT),
                        Modifier.width(34.dp),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                    for (h in from..to) {
                        val n = used[WeekHour(day, h)] ?: 0
                        val color = if (n == 0) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = MIN_HEAT + (1 - MIN_HEAT) * n / max)
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .height(18.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color)
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 37.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(from, (from + to) / 2, to).forEach {
                    Text(
                        com.barberia.core.common.hour12(it),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun WeekHour.dayLabel(style: TextStyle) = day.getDisplayName(style, SPANISH).replaceFirstChar { it.titlecase(SPANISH) }

/** PROP-1-b: el cierre de hoy para cuadrar la caja; las propinas aparte, por barbero. */
@Composable
private fun DayCloseCard(c: com.barberia.feature.booking.domain.model.DayClose) {
    Section(stringResource(R.string.sales_close_title), stringResource(R.string.sales_close_hint)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Kpi(stringResource(R.string.sales_close_charged), c.charged.label, Modifier.weight(1f), accent = true)
            Kpi(stringResource(R.string.sales_close_tips), c.tips.label, Modifier.weight(1f))
        }
        Text(
            stringResource(R.string.sales_close_breakdown, c.completed, c.services.label, c.counter.label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        c.barbers.forEach { b ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(b.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.sales_close_barber, b.completed, b.charged.label, b.tips.label),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        if (c.pending > 0) {
            Text(
                pluralStringResource(R.plurals.sales_close_pending, c.pending, c.pending),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

/** PROP-1: cuánto se lleva de propina cada barbero este mes. */
@Composable
private fun TipsRanking(s: MonthSales) {
    val lines = s.tipRanking
    if (lines.isEmpty()) return
    Section(stringResource(R.string.sales_tips_by_barber)) {
        lines.forEach { line ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(line.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(line.revenue.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** RATE-2: estrellas de cada barbero (promedio y cuántas) o «Sin calificaciones». */
@Composable
internal fun BarberRatings(ratings: List<Pair<String, com.barberia.feature.booking.domain.model.BarberRating>>) {
    if (ratings.isEmpty()) return
    Section(stringResource(R.string.sales_ratings), stringResource(R.string.sales_ratings_sub)) {
        ratings.forEach { (name, r) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (r.count == 0) {
                        stringResource(R.string.sales_rating_none)
                    } else {
                        androidx.compose.ui.res.pluralStringResource(R.plurals.sales_rating_line, r.count, r.label, r.count)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (r.count == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun Ranking(title: String, lines: List<SalesLine>) {
    if (lines.isEmpty()) return
    val max = lines.first().revenue.cents.coerceAtLeast(1)
    Section(title) {
        lines.take(MAX_RANKING).forEach { line ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(line.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.sales_line, line.count, line.revenue.label),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(line.revenue.cents.toFloat() / max)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

private val SPANISH = Locale.forLanguageTag("es-MX")
private const val BAR_HEIGHT = 90
private const val MIN_BAR = 0.06f
private const val EMPTY_BAR = 0.03f
private const val MIN_HEAT = 0.25f
private const val DEFAULT_OPEN = 9
private const val DEFAULT_CLOSE = 20
private const val MAX_RANKING = 5
