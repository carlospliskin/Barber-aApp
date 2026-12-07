package com.barberia.feature.booking.presentation.common

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.catalog.domain.model.Haircut
import com.barberia.feature.catalog.domain.model.Haircuts

/** R-17-c: el corte del catálogo que eligió el cliente (null si no eligió o lo escribió el dueño a mano). */
fun Appointment.haircut(): Haircut? = style?.let(Haircuts::byName)
