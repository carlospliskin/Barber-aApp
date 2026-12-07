package com.barberia.feature.catalog.presentation

import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.model.StaffRole
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.testing.user
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.model.SetupStep
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Primeros pasos en el inicio del dueño: se actualiza en vivo con el catálogo. */
@OptIn(ExperimentalCoroutinesApi::class)
class FirstStepsViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val repo = FakeCatalogRepository()

    private fun vm(role: StaffRole?) = FirstStepsViewModel(
        ObserveCurrentUserUseCase(FakeSessionRepository(SessionState.SignedIn(user(role)))),
        ObserveCatalogUseCase(repo)
    )

    @Test fun `el duenio ve lo que le falta y se actualiza al agregar`() {
        val vm = vm(StaffRole.OWNER)
        assertEquals(SetupStep.SERVICES, vm.state.value.progress?.next)
        repo.stored.value = Catalog(listOf(Service("s", "Corte", 30, Money(1))), emptyList(), 1)
        assertEquals(listOf(SetupStep.BARBERS, SetupStep.SCHEDULES), vm.state.value.progress?.pending)
    }

    @Test fun `un barbero no ve primeros pasos`() {
        assertNull(vm(StaffRole.BARBER).state.value.progress)
    }
}
