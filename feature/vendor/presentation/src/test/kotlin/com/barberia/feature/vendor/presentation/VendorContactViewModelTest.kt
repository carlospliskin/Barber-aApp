package com.barberia.feature.vendor.presentation

import com.barberia.feature.license.domain.VendorContact
import com.barberia.feature.vendor.domain.GetVendorContactUseCase
import com.barberia.feature.vendor.domain.SaveVendorContactUseCase
import com.barberia.feature.vendor.domain.VendorFailure
import com.barberia.feature.vendor.domain.testing.FakeVendorRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** LIC-3: el CEO pone su nombre y WhatsApp para los avisos de licencia de los dueños. */
@OptIn(ExperimentalCoroutinesApi::class)
class VendorContactViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val repo = FakeVendorRepository()
    private fun vm() = VendorContactViewModel(GetVendorContactUseCase(repo), SaveVendorContactUseCase(repo))

    @Test fun `muestra el contacto guardado`() {
        repo.contact = VendorContact("Carlos", "525512345678")
        val s = vm().state.value
        assertEquals("Carlos", s.name)
        assertEquals("525512345678", s.whatsapp)
        assertFalse(s.dirty)
    }

    @Test fun `guarda lo escrito y queda guardado`() {
        val vm = vm()
        vm.onIntent(VendorContactIntent.NameChanged("Carlos"))
        vm.onIntent(VendorContactIntent.WhatsappChanged("55 1234 5678"))
        assertTrue(vm.state.value.dirty)
        vm.onIntent(VendorContactIntent.Save)
        assertEquals(VendorContact("Carlos", "525512345678"), repo.contact)
        assertTrue(vm.state.value.saved)
        assertEquals("525512345678", vm.state.value.whatsapp)
    }

    @Test fun `un numero corto se rechaza sin escribir`() {
        val vm = vm()
        vm.onIntent(VendorContactIntent.NameChanged("Carlos"))
        vm.onIntent(VendorContactIntent.WhatsappChanged("123"))
        vm.onIntent(VendorContactIntent.Save)
        assertEquals(VendorFailure.InvalidContact, vm.state.value.failure)
        assertEquals(null, repo.contact)
    }

    @Test fun `PL-1 guarda banco, CLABE y precios y un precio vacio no se guarda`() {
        val vm = vm()
        vm.onIntent(VendorContactIntent.NameChanged("Carlos"))
        vm.onIntent(VendorContactIntent.WhatsappChanged("5512345678"))
        vm.onIntent(VendorContactIntent.BankChanged("BBVA"))
        vm.onIntent(VendorContactIntent.HolderChanged("Carlos P."))
        vm.onIntent(VendorContactIntent.ClabeChanged("012 180 001234567890"))
        vm.onIntent(VendorContactIntent.PriceChanged(com.barberia.feature.license.domain.PlanOffer.ALL[0], "1,200"))
        vm.onIntent(VendorContactIntent.PriceChanged(com.barberia.feature.license.domain.PlanOffer.ALL[1], ""))
        vm.onIntent(VendorContactIntent.Save)
        val saved = repo.contact!!
        assertEquals("012180001234567890", saved.clabe)
        assertEquals(mapOf(com.barberia.feature.license.domain.PlanOffer.ALL[0] to 1200), saved.prices)
        assertTrue(vm.state.value.saved)
    }

    @Test fun `PL-1 muestra los precios guardados`() {
        repo.contact = VendorContact("Carlos", "525512345678", prices = mapOf(com.barberia.feature.license.domain.PlanOffer.ALL[3] to 6000))
        assertEquals("6000", vm().state.value.prices[com.barberia.feature.license.domain.PlanOffer.ALL[3]])
    }
}
