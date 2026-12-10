package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.ShopLocation
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.ChangeShopLocationUseCase
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** LOC-1: el dueño escribe la dirección (o usa su ubicación) y el cliente abre «Cómo llegar» en Google Maps. */
class ShopLocationTest {
    private val repo = FakeBookingRepository().apply {
        barbershops["t1"] = Barbershop("t1", "Gold", ZoneId.of("America/Mexico_City"), null)
    }
    private val change = ChangeShopLocationUseCase(repo)

    @Test fun `LOC-1 una direccion valida tiene de 5 a 160 letras y coordenadas en rango o ninguna`() {
        assertTrue(ShopLocation("Av. Juárez 12, Centro").isValid)
        assertTrue(ShopLocation("Av. Juárez 12", 19.43, -99.13).isValid)
        assertFalse(ShopLocation("Av").isValid)
        assertFalse(ShopLocation("x".repeat(161)).isValid)
        assertFalse(ShopLocation("Av. Juárez 12", 91.0, -99.13).isValid)
        assertFalse(ShopLocation("Av. Juárez 12", 19.43, -181.0).isValid)
        assertFalse(ShopLocation("Av. Juárez 12", 19.43, null).isValid) // las dos o ninguna
    }

    @Test fun `LOC-1 Como llegar usa las coordenadas si las hay y si no la direccion`() {
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=19.43,-99.13",
            ShopLocation("Av. Juárez 12", 19.43, -99.13).directionsUrl()
        )
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=Av.+Ju%C3%A1rez+12%2C+Centro",
            ShopLocation("Av. Juárez 12, Centro").directionsUrl()
        )
    }

    @Test fun `MAP-1 ver el local en el mapa (no como llegar)`() {
        assertEquals(
            "https://www.google.com/maps/search/?api=1&query=19.43,-99.13",
            ShopLocation("Av. Juárez 12", 19.43, -99.13).mapUrl()
        )
        assertEquals(
            "https://www.google.com/maps/search/?api=1&query=Av.+Ju%C3%A1rez+12%2C+Centro",
            ShopLocation("Av. Juárez 12, Centro").mapUrl()
        )
    }

    @Test fun `LOC-1 el dueno guarda la direccion limpia`() = runTest {
        assertEquals(AppResult.Success(Unit), change("t1", ShopLocation("  Av. Juárez 12  ")))
        assertEquals(ShopLocation("Av. Juárez 12"), repo.barbershops["t1"]!!.location)
    }

    @Test fun `LOC-1 una direccion invalida no se guarda`() = runTest {
        assertEquals(AppResult.Failure(BookingFailure.InvalidLocation), change("t1", ShopLocation("Av")))
        assertNull(repo.barbershops["t1"]!!.location)
        assertEquals(0, repo.locationWrites)
    }

    @Test fun `LOC-1 si no cambio no se escribe`() = runTest {
        repo.barbershops["t1"] = repo.barbershops["t1"]!!.copy(location = ShopLocation("Av. Juárez 12"))
        assertEquals(AppResult.Success(Unit), change("t1", ShopLocation("Av. Juárez 12 ")))
        assertEquals(0, repo.locationWrites)
    }
}
