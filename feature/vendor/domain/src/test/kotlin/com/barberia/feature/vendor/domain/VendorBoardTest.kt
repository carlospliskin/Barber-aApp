package com.barberia.feature.vendor.domain

import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.ShopLicense
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Bloque 11: el panel del CEO agrupa las barberías, dice a quién atender y suma lo cobrado en el mes. */
class VendorBoardTest {
    private val now = Instant.parse("2026-12-07T18:00:00Z")
    private val zone = ZoneId.of("America/Mexico_City")
    private fun days(n: Long) = now.plus(Duration.ofDays(n))

    private fun shop(id: String, status: LicenseStatus?, plan: LicensePlan = LicensePlan.BASIC, expires: Instant? = null) =
        VendorShop(id, "Barbería $id", createdAt = days(-30), license = status?.let { ShopLicense(it, plan, expires) })

    private val prueba = shop("prueba", LicenseStatus.TRIAL, LicensePlan.TRIAL, days(10))
    private val pruebaPorVencer = shop("prueba2", LicenseStatus.TRIAL, LicensePlan.TRIAL, days(2))
    private val pruebaVencida = shop("prueba3", LicenseStatus.TRIAL, LicensePlan.TRIAL, days(-1))
    private val activa = shop("activa", LicenseStatus.ACTIVE, expires = days(200))
    private val porCobrar = shop("cobrar", LicenseStatus.ACTIVE, LicensePlan.PRO, days(5))
    private val vencida = shop("vencida", LicenseStatus.ACTIVE, expires = days(-3))
    private val vida = shop("vida", LicenseStatus.ACTIVE, expires = null)
    private val suspendida = shop("susp", LicenseStatus.REVOKED, expires = days(100))
    private val sinLicencia = shop("vieja", null)
    private val all = listOf(prueba, pruebaPorVencer, pruebaVencida, activa, porCobrar, vencida, vida, suspendida, sinLicencia)

    @Test fun `grupos por estado de la licencia`() {
        assertEquals(listOf("prueba2", "prueba"), VendorBoard.filter(all, VendorFilter.TRIAL, now).map { it.id })
        assertEquals(setOf("activa", "cobrar", "vida"), VendorBoard.filter(all, VendorFilter.ACTIVE, now).map { it.id }.toSet())
        assertEquals(setOf("prueba3", "vencida", "vieja"), VendorBoard.filter(all, VendorFilter.OVERDUE, now).map { it.id }.toSet())
        assertEquals(listOf("susp"), VendorBoard.filter(all, VendorFilter.SUSPENDED, now).map { it.id })
        assertEquals(all.size, VendorBoard.filter(all, VendorFilter.ALL, now).size)
    }

    @Test fun `atender primero lo vencido y luego lo que vence antes (sin suspendidas)`() {
        val attention = VendorBoard.attention(all, now)
        assertEquals(listOf("vieja", "vencida", "prueba3", "prueba2", "cobrar"), attention.map { it.shop.id })
        assertEquals(Attention.Reason.OVERDUE, attention.first { it.shop.id == "vencida" }.reason)
        assertEquals(Attention.Reason.TRIAL_ENDING, attention.first { it.shop.id == "prueba2" }.reason)
        assertEquals(2, attention.first { it.shop.id == "prueba2" }.days)
        assertEquals(Attention.Reason.PAID_ENDING, attention.first { it.shop.id == "cobrar" }.reason)
        assertEquals(Attention.Reason.NO_LICENSE, attention.first { it.shop.id == "vieja" }.reason)
    }

    @Test fun `PLN-4 la que esta en gracia sale en vencidas y en atender con los dias que le quedan`() {
        val gracia = shop("gracia", LicenseStatus.ACTIVE, LicensePlan.PRO, days(-1))
        val list = listOf(activa, gracia, vencida)
        assertEquals(setOf("gracia", "vencida"), VendorBoard.filter(list, VendorFilter.OVERDUE, now).map { it.id }.toSet())
        assertEquals(listOf("activa"), VendorBoard.filter(list, VendorFilter.ACTIVE, now).map { it.id })
        val a = VendorBoard.attention(list, now)
        assertEquals(listOf("vencida", "gracia"), a.map { it.shop.id })
        assertEquals(Attention.Reason.GRACE, a.last().reason)
        assertEquals(2, a.last().days)
    }

    @Test fun `cifras del panel y lo cobrado este mes (sin suspender ni reanudar)`() {
        val payments = listOf(
            VendorPayment("activa", PaymentKind.YEAR, Instant.parse("2026-12-02T18:00:00Z"), 1_200),
            VendorPayment("vida", PaymentKind.LIFETIME, Instant.parse("2026-12-06T18:00:00Z"), 3_500),
            VendorPayment("cobrar", PaymentKind.YEAR, Instant.parse("2026-11-28T18:00:00Z"), 2_000), // otro mes
            VendorPayment("activa", PaymentKind.MONTH, Instant.parse("2026-12-04T18:00:00Z"), 249), // PLN-1: el mes cuenta
            VendorPayment("susp", PaymentKind.SUSPEND, Instant.parse("2026-12-03T18:00:00Z"), null),
            // 1 dic 05:00 UTC es 30 nov en México: no cuenta
            VendorPayment("prueba", PaymentKind.YEAR, Instant.parse("2026-12-01T05:00:00Z"), 999)
        )
        val s = VendorBoard.stats(all, payments, now, zone)
        assertEquals(VendorStats(total = 9, trial = 2, active = 3, overdue = 3, suspended = 1, attention = 5, monthIncome = 4_949), s)
    }

    @Test fun `suspender conserva plan y vigencia y reanudar la regresa`() {
        val s = VendorBoard.suspend(activa.license!!)
        assertEquals(ShopLicense(LicenseStatus.REVOKED, LicensePlan.BASIC, days(200)), s)
        assertEquals(activa.license, VendorBoard.resume(s, now))
        // una prueba suspendida vuelve a ser prueba
        val p = VendorBoard.suspend(prueba.license!!)
        assertEquals(prueba.license, VendorBoard.resume(p, now))
    }

    @Test fun `no se reanuda lo que ya vencio ni lo que no esta suspendido`() {
        assertNull(VendorBoard.resume(ShopLicense(LicenseStatus.REVOKED, LicensePlan.PRO, days(-1)), now))
        assertNull(VendorBoard.resume(activa.license!!, now))
    }
}
