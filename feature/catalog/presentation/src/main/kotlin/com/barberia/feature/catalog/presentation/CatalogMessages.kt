package com.barberia.feature.catalog.presentation

import androidx.annotation.StringRes
import com.barberia.feature.catalog.domain.model.CatalogError
import com.barberia.feature.catalog.domain.model.CatalogFailure
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@StringRes
fun CatalogError.messageRes(): Int = when (this) {
    CatalogError.NAME_REQUIRED -> R.string.catalog_error_name
    CatalogError.NAME_TOO_LONG -> R.string.catalog_error_name_long
    CatalogError.NAME_DUPLICATED -> R.string.catalog_error_duplicated
    CatalogError.DURATION_INVALID -> R.string.catalog_error_duration
    CatalogError.PRICE_INVALID -> R.string.catalog_error_price
    CatalogError.TOO_MANY_ITEMS -> R.string.catalog_error_too_many
    CatalogError.SCHEDULE_RANGE_INVALID -> R.string.catalog_error_range
    CatalogError.SCHEDULE_OVERLAP -> R.string.catalog_error_overlap
    CatalogError.TIME_OFF_PAST -> R.string.catalog_error_time_off_past
    CatalogError.DATE_INVALID -> R.string.catalog_error_date
    CatalogError.STYLES_INVALID -> R.string.catalog_error_styles
}

@StringRes
fun CatalogFailure.messageRes(): Int = when (this) {
    CatalogFailure.NoConnection -> R.string.catalog_failure_connection
    CatalogFailure.NotOwner -> R.string.catalog_failure_owner
    is CatalogFailure.BarberLimit -> R.string.catalog_failure_barber_limit
    else -> R.string.catalog_failure_unknown
}

/** Bloque 10: lo que va en el texto (el máximo del plan). */
fun CatalogFailure.messageArgs(): Array<Any> = if (this is CatalogFailure.BarberLimit) arrayOf(max) else emptyArray()

private val SPANISH = Locale.forLanguageTag("es-MX")

fun DayOfWeek.label(): String = getDisplayName(TextStyle.FULL, SPANISH).replaceFirstChar { it.uppercase() }
