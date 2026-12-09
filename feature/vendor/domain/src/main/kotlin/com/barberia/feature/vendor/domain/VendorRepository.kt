package com.barberia.feature.vendor.domain

import com.barberia.feature.license.domain.ShopLicense
import com.barberia.feature.license.domain.VendorContact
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

    /** REF-1: las dos barberías juntas (batch); cada una con su renglón `REFERRAL` en el historial si ganó días. */
    suspend fun rewardReferral(grants: List<ReferralGrant>): VendorResult<Unit>

    /** LIC-3: `config/vendor` (1 lectura). */
    suspend fun contact(): VendorResult<VendorContact?>

    /** LIC-3: guarda el contacto que ven los dueños en los avisos. */
    suspend fun saveContact(contact: VendorContact): VendorResult<Unit>
}
