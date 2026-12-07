package com.barberia.feature.catalog.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.catalog.domain.editor.CatalogEditor
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.CatalogFailure
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import com.barberia.feature.catalog.domain.usecase.AddBarberUseCase
import com.barberia.feature.catalog.domain.usecase.SetBarberActiveUseCase
import com.barberia.feature.catalog.domain.usecase.ShopLicenses
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.ShopLicense
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bloque 10: Básico hasta 3 barberos activos, Pro y la prueba hasta 5. Los desactivados no cuentan. */
class BarberLimitTest {
    private val editor = CatalogEditor { "nuevo" }
    private val basic = ShopLicenses { ShopLicense(LicenseStatus.ACTIVE, LicensePlan.BASIC, null) }
    private fun barbers(active: Int, inactive: Int = 0) =
        (1..active).map { Barber("a$it", "Activo $it") } + (1..inactive).map { Barber("i$it", "Inactivo $it", active = false) }

    @Test fun `con lugar en el plan se agrega`() = runTest {
        val repo = FakeCatalogRepository(Catalog(emptyList(), barbers(2), 1))
        assertTrue(AddBarberUseCase(repo, editor, basic)("t1", "Luis") is AppResult.Success)
    }

    @Test fun `el plan basico no pasa de 3 activos y no se guarda nada`() = runTest {
        val repo = FakeCatalogRepository(Catalog(emptyList(), barbers(3, inactive = 2), 4))
        assertEquals(AppResult.Failure(CatalogFailure.BarberLimit(3)), AddBarberUseCase(repo, editor, basic)("t1", "Luis"))
        assertEquals(4, repo.stored.value.version)
    }

    @Test fun `reactivar tambien cuenta, desactivar siempre se puede`() = runTest {
        val repo = FakeCatalogRepository(Catalog(emptyList(), barbers(3, inactive = 1), 1))
        val set = SetBarberActiveUseCase(repo, editor, basic)
        assertEquals(AppResult.Failure(CatalogFailure.BarberLimit(3)), set("t1", "i1", true))
        assertTrue(set("t1", "a1", false) is AppResult.Success)
        assertTrue(set("t1", "i1", true) is AppResult.Success) // ya hay lugar
    }

    @Test fun `pro y la prueba permiten 5`() = runTest {
        val pro = ShopLicenses { ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, null) }
        val repo = FakeCatalogRepository(Catalog(emptyList(), barbers(4), 1))
        assertTrue(AddBarberUseCase(repo, editor, pro)("t1", "Quinto") is AppResult.Success)
        assertEquals(AppResult.Failure(CatalogFailure.BarberLimit(5)), AddBarberUseCase(repo, editor, pro)("t1", "Sexto"))
    }
}
