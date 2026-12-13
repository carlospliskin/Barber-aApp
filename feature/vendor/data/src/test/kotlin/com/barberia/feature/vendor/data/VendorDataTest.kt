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
        var fullReads = 0
        var newerThan = mutableListOf<Instant>()
        override suspend fun tenants(): List<Pair<String, Map<String, Any?>>> {
            error?.let { throw it }
            fullReads++
            return tenants
        }
        override suspend fun tenantsCreatedAfter(since: Instant): List<Pair<String, Map<String, Any?>>> {
            error?.let { throw it }
            newerThan += since
            return tenants.filter { (_, t) -> (t["createdAt"] as? Instant)?.isAfter(since) == true }
        }
        override suspend fun history(since: Instant): List<Pair<String, Map<String, Any?>>> {
            this.since = since
            return error?.let { throw it } ?: history
        }
        override suspend fun apply(tenantId: String, license: Map<String, Any?>, entry: Map<String, Any?>) {
            error?.let { throw it }
            written = Triple(tenantId, license, entry)
        }

        var tenantUpdates: List<Triple<String, Map<String, Any?>, Map<String, Any?>?>>? = null
        override suspend fun updateTenants(items: List<Triple<String, Map<String, Any?>, Map<String, Any?>?>>) {
            error?.let { throw it }
            tenantUpdates = items
        }

        var config: Map<String, Any?>? = null
        override suspend fun vendorConfig(): Map<String, Any?>? = config
        override suspend fun saveVendorConfig(data: Map<String, Any?>) {
            error?.let { throw it }
            config = data
        }
    }

    private val gw = FakeGateway()
    private var clockMs = 0L
    private val repo = FirestoreVendorRepository(gw) { clockMs }

    private fun shop(id: String, created: Instant?, status: String = "TRIAL") = id to buildMap<String, Any?> {
        put("name", id)
        created?.let { put("createdAt", it) }
        put("license", mapOf("status" to status, "plan" to "TRIAL", "maxBarbers" to 1L, "expiresAt" to at.plusSeconds(86_400)))
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun ids() = ((repo.shops() as AppResult.Success<*>).value as List<VendorShop>).map { it.id }

    @Test fun `VEN-3 actualizar no vuelve a leer todas las barberias, solo las nuevas`() = runTest {
        gw.tenants = listOf(shop("vieja", null), shop("t1", at), shop("t2", at.plusSeconds(60)))
        assertEquals(listOf("vieja", "t1", "t2"), ids())
        gw.tenants = gw.tenants + shop("t3", at.plusSeconds(120))
        assertEquals(setOf("vieja", "t1", "t2", "t3"), ids().toSet())
        assertEquals(1, gw.fullReads)
        assertEquals(listOf(at.plusSeconds(60)), gw.newerThan) // desde la más nueva que ya tenía
    }

    @Test fun `VEN-3 lo que cambia el CEO se ve sin releer y cada 6 horas se lee todo otra vez`() = runTest {
        gw.tenants = listOf(shop("t1", at))
        ids()
        val paid = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, at.plusSeconds(30L * 86_400))
        repo.apply("t1", paid, VendorRecord(PaymentKind.MONTH))
        @Suppress("UNCHECKED_CAST")
        val after = (repo.shops() as AppResult.Success<*>).value as List<VendorShop>
        assertEquals(paid, after.single().license)
        assertEquals(1, gw.fullReads)
        clockMs += 6 * 60 * 60 * 1000L + 1
        ids()
        assertEquals(2, gw.fullReads) // renombres o barberías cerradas se ven a más tardar aquí
    }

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

    @Test fun `REF-1 se leen los campos de recomendacion`() = runTest {
        gw.tenants = listOf(
            "bea" to
                (
                    shop("bea", at).second +
                        mapOf("referredBy" to "ana", "referralMonths" to 2L, "referralYear" to 2026L, "referralRewarded" to true)
                    )
        )
        val s = ((repo.shops() as AppResult.Success<*>).value as List<*>).first() as VendorShop
        assertEquals("ana", s.referredBy)
        assertEquals(2, s.referralMonths)
        assertEquals(2026, s.referralYear)
        assertEquals(true, s.referralRewarded)
    }

    @Test fun `REF-1 el mes gratis escribe las dos barberias y el historial solo de quien gano dias`() = runTest {
        val lic = com.barberia.feature.license.domain.ShopLicense(
            com.barberia.feature.license.domain.LicenseStatus.ACTIVE,
            com.barberia.feature.license.domain.LicensePlan.BASIC,
            at
        )
        val bea = VendorShop("bea", "Nueva", at, lic, referredBy = "ana")
        val ana = VendorShop("ana", "Gold", at, lic)
        repo.rewardReferral(
            listOf(
                com.barberia.feature.vendor.domain.ReferralGrant(bea, lic, 1, 2026, markRewarded = true),
                com.barberia.feature.vendor.domain.ReferralGrant(ana, null, 6, 2026, markRewarded = false)
            )
        )
        val (b, a) = gw.tenantUpdates!!
        assertEquals("bea", b.first)
        assertEquals(true, b.second["referralRewarded"])
        assertEquals(1L, b.second["referralMonths"])
        assertEquals(2026L, b.second["referralYear"])
        assertEquals("BASIC", (b.second["license"] as Map<*, *>)["plan"])
        assertEquals("REFERRAL", b.third!!["term"])
        assertEquals("Recomendado por Gold", b.third!!["note"])
        assertEquals(mapOf<String, Any?>("referralMonths" to 6L, "referralYear" to 2026L), a.second)
        assertEquals(null, a.third)
    }

    @Test fun `REF-1-c solo el recomendado gana y su historial dice quien lo recomendo`() = runTest {
        val lic = com.barberia.feature.license.domain.ShopLicense(
            com.barberia.feature.license.domain.LicenseStatus.ACTIVE,
            com.barberia.feature.license.domain.LicensePlan.BASIC,
            at
        )
        val bea = VendorShop("bea", "Nueva", at, lic, referredBy = "ana")
        repo.rewardReferral(
            listOf(com.barberia.feature.vendor.domain.ReferralGrant(bea, lic, 1, 2026, markRewarded = true, partner = "Gold"))
        )
        val b = gw.tenantUpdates!!.single()
        assertEquals("Recomendado por Gold", b.third!!["note"])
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
