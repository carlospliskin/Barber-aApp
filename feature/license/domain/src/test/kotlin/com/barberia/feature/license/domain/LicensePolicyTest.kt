package com.barberia.feature.license.domain

import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bloque 10: prueba de 15 días, planes Básico (3 barberos) y Pro (5), anual o de por vida. */
class LicensePolicyTest {
    private val now = Instant.parse("2026-12-07T18:00:00Z")
    private fun days(n: Long) = Duration.ofDays(n)

    @Test
    fun `una barberia nueva empieza con 15 dias de prueba y 5 barberos`() {
        val l = LicensePolicy.newTrial(now)
        assertEquals(LicenseStatus.TRIAL, l.status)
        assertEquals(LicensePlan.TRIAL, l.plan)
        assertEquals(5, l.maxBarbers)
        assertEquals(now.plus(days(15)), l.expiresAt)
    }

    @Test
    fun `la prueba recien creada dice 15 dias y deja reservar`() {
        val s = LicensePolicy.state(LicensePolicy.newTrial(now), now)
        assertEquals(LicenseState.Trial(15), s)
        assertTrue(s.allowsBooking)
        assertFalse(s.needsAttention)
    }

    @Test
    fun `quedan dias parciales se cuentan completos`() {
        val l = LicensePolicy.newTrial(now)
        assertEquals(LicenseState.Trial(1), LicensePolicy.state(l, l.expiresAt!!.minusSeconds(60)))
    }

    @Test
    fun `desde 5 dias antes de terminar la prueba se avisa`() {
        val l = LicensePolicy.newTrial(now)
        assertTrue(LicensePolicy.state(l, now.plus(days(10))).needsAttention)
        assertFalse(LicensePolicy.state(l, now.plus(days(9))).needsAttention)
    }

    @Test
    fun `la prueba vencida no deja reservar`() {
        val l = LicensePolicy.newTrial(now)
        val s = LicensePolicy.state(l, l.expiresAt!!)
        assertEquals(LicenseState.TrialEnded, s)
        assertFalse(s.allowsBooking)
        assertTrue(s.needsAttention)
    }

    @Test
    fun `de por vida no vence nunca`() {
        val l = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, expiresAt = null)
        val s = LicensePolicy.state(l, now.plus(days(10_000)))
        assertEquals(LicenseState.Active(daysLeft = null), s)
        assertTrue(s.allowsBooking)
        assertFalse(s.needsAttention)
    }

    @Test
    fun `anual vencida y sin gracia no deja reservar y avisa 15 dias antes`() {
        val l = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.BASIC, now.plus(days(20)))
        assertFalse(LicensePolicy.state(l, now).needsAttention)
        assertTrue(LicensePolicy.state(l, now.plus(days(5))).needsAttention)
        assertEquals(LicenseState.Expired, LicensePolicy.state(l, now.plus(days(23))))
        assertFalse(LicensePolicy.state(l, now.plus(days(23))).allowsBooking)
    }

    @Test
    fun `PLN-4 un plan pagado vencido sigue recibiendo reservas 3 dias de gracia`() {
        val expires = now.plus(days(20))
        val l = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.BASIC, expires)
        val s = LicensePolicy.state(l, expires)
        assertEquals(LicenseState.Grace(daysLeft = 3), s)
        assertTrue(s.allowsBooking)
        assertTrue(s.needsAttention)
        assertEquals(LicenseState.Grace(1), LicensePolicy.state(l, expires.plus(days(3)).minusSeconds(60)))
        assertEquals(LicenseState.Expired, LicensePolicy.state(l, expires.plus(days(3))))
    }

    @Test
    fun `PLN-4 la prueba no tiene gracia`() {
        val l = LicensePolicy.newTrial(now)
        assertEquals(LicenseState.TrialEnded, LicensePolicy.state(l, l.expiresAt!!.plusSeconds(60)))
    }

    @Test
    fun `PLN-4 suspendida no tiene gracia`() {
        val l = ShopLicense(LicenseStatus.REVOKED, LicensePlan.PRO, now.minus(days(1)))
        assertEquals(LicenseState.Suspended, LicensePolicy.state(l, now))
    }

    @Test
    fun `PLN-4 renovar en la gracia sigue desde el vencimiento (los dias de gracia no son gratis)`() {
        val current = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, now.minus(days(2)))
        val l = LicensePolicy.activate(LicensePlan.PRO, LicenseTerm.MONTH, now, current)
        assertEquals(now.minus(days(2)).atOffset(ZoneOffset.UTC).plusMonths(1).toInstant(), l.expiresAt)
    }

    @Test
    fun `suspendida no deja reservar aunque no haya vencido`() {
        val l = ShopLicense(LicenseStatus.REVOKED, LicensePlan.PRO, now.plus(days(100)))
        assertEquals(LicenseState.Suspended, LicensePolicy.state(l, now))
        assertFalse(LicenseState.Suspended.allowsBooking)
    }

    @Test
    fun `sin licencia no deja reservar`() {
        assertEquals(LicenseState.Missing, LicensePolicy.state(null, now))
        assertFalse(LicenseState.Missing.allowsBooking)
    }

    @Test
    fun `los planes fijan los barberos`() {
        assertEquals(3, LicensePlan.BASIC.maxBarbers)
        assertEquals(5, LicensePlan.PRO.maxBarbers)
        assertEquals(5, LicensePlan.TRIAL.maxBarbers)
        assertEquals(10, LicensePlan.TEAM.maxBarbers)
    }

    @Test
    fun `PLN-1 activar un mes suma un mes y renovar antes de vencer suma desde el vencimiento`() {
        val first = LicensePolicy.activate(LicensePlan.TEAM, LicenseTerm.MONTH, now, current = LicensePolicy.newTrial(now))
        assertEquals(now.atOffset(ZoneOffset.UTC).plusMonths(1).toInstant(), first.expiresAt)
        val again = LicensePolicy.activate(LicensePlan.TEAM, LicenseTerm.MONTH, now, current = first)
        assertEquals(now.atOffset(ZoneOffset.UTC).plusMonths(2).toInstant(), again.expiresAt)
    }

    @Test
    fun `activar anual desde la prueba cuenta desde hoy`() {
        val l = LicensePolicy.activate(LicensePlan.BASIC, LicenseTerm.YEAR, now, current = LicensePolicy.newTrial(now))
        assertEquals(LicenseStatus.ACTIVE, l.status)
        assertEquals(LicensePlan.BASIC, l.plan)
        assertEquals(now.atOffset(ZoneOffset.UTC).plusYears(1).toInstant(), l.expiresAt)
    }

    @Test
    fun `renovar antes de vencer suma desde el vencimiento`() {
        val current = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, now.plus(days(30)))
        val l = LicensePolicy.activate(LicensePlan.PRO, LicenseTerm.YEAR, now, current)
        assertEquals(now.plus(days(30)).atOffset(ZoneOffset.UTC).plusYears(1).toInstant(), l.expiresAt)
    }

    @Test
    fun `renovar ya vencida (pasada la gracia) cuenta desde hoy`() {
        val current = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, now.minus(days(10)))
        val l = LicensePolicy.activate(LicensePlan.PRO, LicenseTerm.YEAR, now, current)
        assertEquals(now.atOffset(ZoneOffset.UTC).plusYears(1).toInstant(), l.expiresAt)
    }

    @Test
    fun `de por vida no tiene fecha`() {
        val l = LicensePolicy.activate(LicensePlan.BASIC, LicenseTerm.LIFETIME, now, current = null)
        assertNull(l.expiresAt)
        assertEquals(LicenseStatus.ACTIVE, l.status)
    }

    @Test
    fun `se puede agregar barbero mientras haya lugar en el plan`() {
        val basic = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.BASIC, null)
        assertTrue(LicensePolicy.canAddBarber(basic, activeBarbers = 2))
        assertFalse(LicensePolicy.canAddBarber(basic, activeBarbers = 3))
        // Sin licencia (barberías anteriores): el límite de la prueba
        assertTrue(LicensePolicy.canAddBarber(null, activeBarbers = 4))
        assertFalse(LicensePolicy.canAddBarber(null, activeBarbers = 5))
    }
}
