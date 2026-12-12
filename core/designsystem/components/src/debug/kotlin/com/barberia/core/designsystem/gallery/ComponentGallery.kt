package com.barberia.core.designsystem.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.barberia.core.designsystem.component.BarberAlert
import com.barberia.core.designsystem.component.BarberAppointmentRow
import com.barberia.core.designsystem.component.BarberAvatar
import com.barberia.core.designsystem.component.BarberAvatarOption
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberChip
import com.barberia.core.designsystem.component.BarberDangerButton
import com.barberia.core.designsystem.component.BarberDateBadge
import com.barberia.core.designsystem.component.BarberDayTile
import com.barberia.core.designsystem.component.BarberDialogContext
import com.barberia.core.designsystem.component.BarberHaircutTile
import com.barberia.core.designsystem.component.BarberMetricCard
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.component.BarberNoticeCard
import com.barberia.core.designsystem.component.BarberOptionCard
import com.barberia.core.designsystem.component.BarberPill
import com.barberia.core.designsystem.component.BarberProgress
import com.barberia.core.designsystem.component.BarberReceipt
import com.barberia.core.designsystem.component.BarberSegmented
import com.barberia.core.designsystem.component.BarberShiftBar
import com.barberia.core.designsystem.component.BarberStatus
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.component.ReceiptLine
import com.barberia.core.designsystem.component.StatusTone
import com.barberia.core.designsystem.component.Tone
import com.barberia.core.designsystem.theme.BarberPalette
import com.barberia.core.designsystem.theme.BarberTheme

/*
 * R-3: pantalla de componentes, solo en debug (este source set no entra en QA ni en release). Muestra el sistema de
 * diseño en los 6 temas para revisarlo de un vistazo; `ComponentGalleryTest` pasa las revisiones de accesibilidad
 * en cada tema. Los textos son de muestra y no van a strings.xml porque nunca los ve un usuario.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComponentGallery(initial: BarberPalette = BarberPalette.DEFAULT) {
    var palette by rememberSaveable { mutableStateOf(initial) }
    BarberTheme(palette) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            LazyColumn(
                Modifier.testTag("gallery").statusBarsPadding().navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        "Tema: ${palette.name}",
                        Modifier.testTag("gallery-palette"),
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        BarberPalette.entries.forEach { p -> BarberChip(p.name, p == palette, { palette = p }) }
                    }
                }
                gallerySections()
            }
        }
    }
}

private fun LazyListScope.section(title: String, content: @Composable () -> Unit) {
    item(key = title) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.gallerySections() {
    section("Botones") {
        BarberButton("Reservar", {})
        BarberButton("Deshabilitado", {}, enabled = false)
        BarberButton("Cargando", {}, isLoading = true)
        BarberDangerButton("Eliminar cuenta", {})
    }
    section("Campos") {
        var name by rememberSaveable { mutableStateOf("Ana") }
        var pass by rememberSaveable { mutableStateOf("secreta") }
        BarberTextField(name, { name = it }, "Nombre")
        BarberTextField(pass, { pass = it }, "Contraseña", isPassword = true)
        BarberTextField("", {}, "Con error", error = "Escribe tu nombre")
        BarberTextField("Fijo", {}, "Deshabilitado", enabled = false)
    }
    section("Avisos") {
        Tone.entries.forEach { BarberNotice("Aviso ${it.name}", tone = it) }
        Tone.entries.forEach { t -> BarberNoticeCard(tone = t) { Text("Tarjeta ${t.name}") } }
    }
    section("Selección") {
        var chip by rememberSaveable { mutableStateOf(0) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Todos", "Luis", "Pepe").forEachIndexed { i, s -> BarberChip(s, chip == i, { chip = i }) }
            BarberChip("Inactivo", false, {}, enabled = false)
            BarberChip("20:30", true, {}, sub = "Miguel")
        }
        BarberOptionCard("Corte", selected = true, onClick = {}, subtitle = "30 min", trailing = "$150")
        BarberOptionCard("Barba", selected = false, onClick = {}, subtitle = "20 min", trailing = "$90")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BarberDayTile("Lun", "7", "dic", selected = true, onClick = {})
            BarberDayTile("Mar", "8", "dic", selected = false, onClick = {})
            BarberDayTile("Mié", "9", "dic", selected = false, onClick = {}, enabled = false)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BarberAvatarOption("Luis", selected = true, onClick = {})
            BarberAvatarOption("Pepe", selected = false, onClick = {})
            BarberDateBadge("Jue", "10", "dic")
        }
        // En la app van en cuadrícula: aquí, dos por fila.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BarberHaircutTile("Mid fade", null, selected = true, onClick = {}, modifier = Modifier.weight(1f))
            BarberHaircutTile("Clásico", null, selected = false, onClick = {}, modifier = Modifier.weight(1f))
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        }
        BarberPill("En prueba")
    }
    // DS-1: piezas nuevas del lienzo «Sistema de diseño · Componentes».
    section("Estado, citas y métricas") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BarberStatus("Abierto · cierra 23:00", StatusTone.OK)
            BarberStatus("Por aprobar", StatusTone.ACCENT)
            BarberStatus("Comida", StatusTone.NEUTRAL)
            BarberStatus("No vino", StatusTone.DANGER)
        }
        BarberAppointmentRow("18:00", "Diego Ramos", "Corte clásico · con Jorge", status = "Confirmó", tone = StatusTone.OK, onClick = {})
        BarberAppointmentRow("18:30", "Raúl Méndez", "Barba · con Luis", status = "En camino · 8 min", tone = StatusTone.ACCENT)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BarberMetricCard("Citas del día", "12", Modifier.weight(1f), sub = "7 atendidas")
            BarberMetricCard("Pendientes", "5", Modifier.weight(1f), sub = "1 por aprobar")
        }
        BarberProgress(0.58f, start = "Cobrado $1,840", end = "de $3,200")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BarberAvatar("Miguel Ángel", size = 48.dp)
            BarberAvatar("Jorge Ruiz")
            BarberAvatar("Luis", size = 36.dp)
        }
    }
    // DS-2: segmento, aviso y barra del turno.
    section("Segmento, aviso y turno") {
        var kind by rememberSaveable { mutableStateOf("Corte") }
        BarberSegmented(listOf("Corte", "Barba", "Otro"), kind, { kind = it }, label = { it })
        BarberAlert("2 citas sin marcar", "11:00 y 13:30", action = "Revisar", onAction = {}, tone = Tone.WARNING)
        BarberAlert("Cera mate: quedan 2", "Pomada: quedan 3", action = "Surtir", onAction = {})
        var shift by rememberSaveable { mutableStateOf(600 to 1080) }
        BarberShiftBar(shift.first, shift.second, { a, b -> shift = a to b }, "Entra", "Sale", breakStart = 840, breakEnd = 900)
    }
    section("Recibo") {
        BarberDialogContext("JUE", "10", "Corte · Luis", "11:00 – 11:30")
        BarberReceipt(
            listOf(ReceiptLine("Corte", "$150"), ReceiptLine("Cera", "$120"), ReceiptLine("Premio", "−$150", struck = true)),
            "Total",
            "$120"
        )
    }
}
