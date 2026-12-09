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
}
