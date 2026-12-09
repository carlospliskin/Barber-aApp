package com.barberia.feature.shop.presentation.sales

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** PRD-2: el diálogo de venta de mostrador en un teléfono angosto. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxhdpi")
class CounterSaleDialogTest {
    @get:Rule val compose = createComposeRule()

    private val intents = mutableListOf<SalesIntent>()
    private fun text(id: Int) = RuntimeEnvironment.getApplication().getString(id)
    private val products = listOf(Extra("p1", "Cera", Money(12_000)), Extra("p2", "Gel", Money(8_000)))

    private fun show(form: CounterForm = CounterForm("p1", quantity = 2), list: List<Extra> = products) = compose.setContent {
        BarberTheme { CounterSaleDialog(form, list) { intents += it } }
    }

    @Test fun `muestra el total y manda producto, cantidad y vender`() {
        show()
        compose.onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.sales_counter_total, Money(24_000).label))
            .assertIsDisplayed()
        compose.onNodeWithText("Gel · ${Money(8_000).label}").performClick()
        compose.onNodeWithContentDescription(text(R.string.sales_counter_more)).performClick()
        compose.onNodeWithContentDescription(text(R.string.sales_counter_less)).performClick()
        compose.onNodeWithText(text(R.string.sales_counter_confirm)).performClick()
        assertEquals(
            listOf(
                SalesIntent.CounterProductSelected("p2"),
                SalesIntent.CounterQuantityChanged(+1),
                SalesIntent.CounterQuantityChanged(-1),
                SalesIntent.ConfirmCounterSale
            ),
            intents
        )
    }

    @Test fun `sin productos explica donde agregarlos y no ofrece vender`() {
        show(CounterForm(null), emptyList())
        compose.onNodeWithText(text(R.string.sales_counter_no_products)).assertIsDisplayed()
        assertEquals(
            0,
            compose.onAllNodes(androidx.compose.ui.test.hasText(text(R.string.sales_counter_confirm))).fetchSemanticsNodes().size
        )
    }

    // El diálogo vive en otra ventana (dos raíces): assertAccessible() no aplica; los botones − y + tienen nombre (arriba).
}
