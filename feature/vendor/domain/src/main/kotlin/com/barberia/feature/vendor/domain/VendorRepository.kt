package com.barberia.feature.vendor.domain

import com.barberia.feature.license.domain.ShopLicense
import java.time.Instant

/** Lo que el panel del CEO necesita de la nube. Las reglas solo se lo permiten a quien tiene `vendors/{uid}`. */
interface VendorRepository {
    /** 1 lectura: ¿existe `vendors/{uid}`? */
    suspend fun isVendor(uid: String): VendorResult<Boolean>

    /** 1 lectura por barbería. */
    suspend fun shops(): VendorResult<List<VendorShop>>

    /** Historial de licencias de todas las barberías desde [since] (una consulta de grupo). */
    suspend fun payments(since: Instant): VendorResult<List<VendorPayment>>

    /** Cambia la licencia y anota [record] en `licenseHistory`, juntos (batch). */
    suspend fun apply(tenantId: String, license: ShopLicense, record: VendorRecord): VendorResult<Unit>
}
