package com.barberia.feature.booking.presentation.book

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberChip
import com.barberia.core.designsystem.component.BarberTopBar
import com.barberia.core.mvi.CollectEffects
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.messageRes
import com.barberia.feature.booking.presentation.common.shortLabel
import com.barberia.feature.catalog.domain.model.TimeRange
import org.koin.androidx.compose.koinViewModel

@Composable
fun BookingRoute(onDone: () -> Unit, onBack: () -> Unit, viewModel: BookingViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffects(viewModel.effects) { if (it == BookingEffect.Booked) onDone() }
    BookingScreen(state, viewModel::onIntent, onBack)
}

@Composable
fun BookingScreen(state: BookingState, onIntent: (BookingIntent) -> Unit, onBack: () -> Unit) {
    Scaffold(
        topBar = { BarberTopBar(state.shop?.name ?: stringResource(R.string.booking_title), onBack) },
        bottomBar = { Summary(state, onIntent) }
    ) { padding ->
        BookingSteps(state, onIntent, Modifier.padding(padding))
    }
}

/** Lo que eligió el cliente, con el total siempre a la vista, y el botón de confirmar. */
@Composable
private fun Summary(state: BookingState, onIntent: (BookingIntent) -> Unit) {
    val service = state.selectedService ?: return
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${service.name} · ${service.durationMinutes} min", style = MaterialTheme.typography.titleSmall)
                    val barber = state.barbers.find { it.id == state.selectedBarberId }?.name
                    val date = state.selectedDate
                    val slot = state.selectedSlot
                    val detail = listOfNotNull(
                        barber?.let { stringResource(R.string.booking_summary_with, it) },
                        date?.shortLabel(),
                        slot?.let { TimeRange.label(it) }
                    ).joinToString(" · ")
                    if (detail.isNotEmpty()) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        stringResource(R.string.booking_total),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        service.price.label,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            val slot = state.selectedSlot
            val date = state.selectedDate
            BarberButton(
                if (slot != null && date != null) {
                    stringResource(R.string.booking_confirm, date.shortLabel(), TimeRange.label(slot))
                } else {
                    stringResource(R.string.booking_pick_time)
                },
                { onIntent(BookingIntent.Confirm) },
                enabled = slot != null && date != null,
                isLoading = state.isBooking
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookingSteps(state: BookingState, onIntent: (BookingIntent) -> Unit, modifier: Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.shop != null && (state.services.isEmpty() || state.barbers.isEmpty())) {
            Text(stringResource(R.string.booking_no_catalog), color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        Step(stringResource(R.string.booking_step_service)) {
            state.services.forEach { s ->
                BarberChip(
                    text = "${s.name} · ${s.durationMinutes} min · ${s.price.label}",
                    selected = s.id == state.selectedServiceId,
                    onClick = { onIntent(BookingIntent.SelectService(s.id)) }
                )
            }
        }
        Step(stringResource(R.string.booking_step_barber)) {
            state.barbers.forEach { b ->
                BarberChip(
                    text = b.name,
                    selected = b.id == state.selectedBarberId,
                    onClick = { onIntent(BookingIntent.SelectBarber(b.id)) }
                )
            }
        }
        Text(stringResource(R.string.booking_step_day), style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.dates) { d ->
                BarberChip(
                    text = d.shortLabel(),
                    selected = d == state.selectedDate,
                    onClick = { onIntent(BookingIntent.SelectDate(d)) },
                    enabled = state.isSelectable(d) // U2
                )
            }
        }
        if (state.selectedDate != null && state.selectedServiceId != null && state.selectedBarberId != null) {
            Text(stringResource(R.string.booking_step_time), style = MaterialTheme.typography.titleMedium)
            when {
                state.slotsLoading -> CircularProgressIndicator()

                state.slots.isEmpty() ->
                    Text(stringResource(R.string.booking_no_slots), color = MaterialTheme.colorScheme.onSurfaceVariant)

                else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.slots.forEach { m ->
                        BarberChip(
                            text = TimeRange.label(m),
                            selected = m == state.selectedSlot,
                            onClick = { onIntent(BookingIntent.SelectSlot(m)) }
                        )
                    }
                }
            }
        }
        state.failure?.let { Text(stringResource(it.messageRes()), color = MaterialTheme.colorScheme.tertiary) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step(title: String, content: @Composable () -> Unit) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}
