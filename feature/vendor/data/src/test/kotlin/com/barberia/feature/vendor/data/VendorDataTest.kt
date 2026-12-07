package com.barberia.feature.vendor.data

import com.barberia.core.common.AppResult
import com.barberia.core.firebase.GatewayError
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.ShopLicense
import com.barberia.feature.license.domain.VendorContact
import com.barberia.feature.vendor.domain.PaymentKind
import com.barberia.feature.vendor.domain.VendorFailure
import com.barberia.feature.vendor.domain.VendorPayment
import com.barberia.feature.vendor.domain.VendorRecord
import com.barberia.feature.vendor.domain.VendorShop
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class VendorDataTest {
    private val at = Instant.parse("2026-12-05T18:00:00Z")

    private class FakeGateway : VendorGateway {
        var vendor = false
        var tenants = listOf<Pair<String, Map<String, Any?>>>()
        var history = listOf<Pair<String, Map<String, Any?>>>()
        var error: GatewayError? = null
        var written: Triple<String, Map<String, Any?>, Map<String, Any?>>? = null
        var since: Instant? = null
        override suspend fun vendorExists(uid: String) = error?.let { throw it } ?: vendor
        override suspend fun tenants() = error?.let { throw it } ?: tenants
        override suspend fun history(since: Instant): List<Pair<String, Map<String, Any?>>> {
            this.since = since
            return error?.let { throw it } ?: history
        }
        override suspend fun apply(tenantId: String, license: Map<String, Any?>, entry: Map<String, Any?>) {
            error?.let { throw it }
            written = Triple(tenantId, license, entry)
        }

        var config: Map<String, Any?>? = null
        override suspend fun vendorConfig(): Map<String, Any?>? = config
        override suspend fun saveVendorConfig(data: Map<String, Any?>) {
            error?.let { throw it }
            config = data
        }
    }

    private val gw = FakeGateway()
    private val repo = FirestoreVendorRepository(gw)

    @Test fun `barberias con su licencia (fechas ya como Instant) y lo que no se entiende queda sin licencia`() = runTest {
        gw.tenants = listOf(
            "t1" to
                mapOf(
                    "name" to "Gold",
                    "createdAt" to at,
                    "license" to mapOf("status" to "ACTIVE", "plan" to "PRO", "maxBarbers" to 5L, "expiresAt" to null)
                ),
            "t2" to mapOf("name" to "Vieja"),
            "t3" to mapOf("name" to "Rara", "license" to mapOf("status" to "GOLD", "plan" to "PRO"))
        )
        val shops = (repo.shops() as AppResult.Success<*>).value as List<*>
        assertEquals(
            listOf(
                VendorShop("t1", "Gold", at, ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, null)),
                VendorShop("t2", "Vieja", null, null),
                VendorShop("t3", "Rara", null, null)
            ),
            shops
        )
    }

    @Test fun `historial a pagos con su barberia y monto`() = runTest {
        gw.history = listOf(
            "t1" to mapOf("term" to "YEAR", "at" to at, "amount" to 1200L),
            "t2" to mapOf("term" to "SUSPEND", "at" to at),
            "t3" to mapOf("term" to "RARO", "at" to at) // se ignora
        )
        assertEquals(
            listOf(VendorPayment("t1", PaymentKind.YEAR, at, 1200), VendorPayment("t2", PaymentKind.SUSPEND, at, null)),
            (repo.payments(at) as AppResult.Success<*>).value
        )
        assertEquals(at, gw.since)
    }

    @Test fun `aplicar escribe la licencia y el renglon del historial como lo piden las reglas`() = runTest {
        val expires = Instant.parse("2027-12-07T18:00:00Z")
        repo.apply("t1", ShopLicense(LicenseStatus.ACTIVE, LicensePlan.BASIC, expires), VendorRecord(PaymentKind.YEAR, "OXXO", 1200))
        val (t, license, entry) = gw.written!!
        assertEquals("t1", t)
        assertEquals(mapOf("status" to "ACTIVE", "plan" to "BASIC", "maxBarbers" to 3L, "expiresAt" to expires), license)
        assertEquals(license + mapOf("term" to "YEAR", "note" to "OXXO", "amount" to 1200L), entry)
    }

    @Test fun `sin monto no se manda el campo`() = runTest {
        repo.apply("t1", ShopLicense(LicenseStatus.REVOKED, LicensePlan.PRO, null), VendorRecord(PaymentKind.SUSPEND))
        assertEquals(false, "amount" in gw.written!!.third)
    }

    @Test fun `sin permiso o sin red`() = runTest {
        gw.error = GatewayError.PermissionDenied()
        assertEquals(AppResult.Failure(VendorFailure.NotAllowed), repo.shops())
        gw.error = GatewayError.Network()
        assertEquals(AppResult.Failure(VendorFailure.NoConnection), repo.isVendor("x"))
    }

    @Test fun `LIC-3 el contacto se guarda como mapa y se lee de vuelta`() = runTest {
        assertEquals(AppResult.Success(Unit), repo.saveContact(VendorContact("Carlos", "525512345678")))
        assertEquals(mapOf("name" to "Carlos", "whatsapp" to "525512345678"), gw.config)
        assertEquals(AppResult.Success(VendorContact("Carlos", "525512345678")), repo.contact())
        gw.config = null
        assertEquals(AppResult.Success(null), repo.contact())
    }
}
