package com.barberia.feature.vendor.domain.testing

import com.barberia.core.common.AppResult
import com.barberia.feature.license.domain.ShopLicense
import com.barberia.feature.license.domain.VendorContact
import com.barberia.feature.vendor.domain.VendorFailure
import com.barberia.feature.vendor.domain.VendorPayment
import com.barberia.feature.vendor.domain.VendorRecord
import com.barberia.feature.vendor.domain.VendorRepository
import com.barberia.feature.vendor.domain.VendorResult
import com.barberia.feature.vendor.domain.VendorShop
import java.time.Instant

class FakeVendorRepository : VendorRepository {
    val vendors = mutableSetOf<String>()
    val shops = mutableListOf<VendorShop>()
    val payments = mutableListOf<VendorPayment>()
    val applied = mutableMapOf<String, Pair<ShopLicense, VendorRecord>>()
    var paymentsSince: Instant? = null
    var failure: VendorFailure? = null

    override suspend fun isVendor(uid: String): VendorResult<Boolean> =
        failure?.let { AppResult.Failure(it) } ?: AppResult.Success(uid in vendors)

    override suspend fun shops(): VendorResult<List<VendorShop>> =
        failure?.let { AppResult.Failure(it) } ?: AppResult.Success(shops.toList())

    override suspend fun payments(since: Instant): VendorResult<List<VendorPayment>> {
        paymentsSince = since
        return failure?.let { AppResult.Failure(it) } ?: AppResult.Success(payments.filter { !it.at.isBefore(since) })
    }

    override suspend fun apply(tenantId: String, license: ShopLicense, record: VendorRecord): VendorResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        applied[tenantId] = license to record
        shops.replaceAll { if (it.id == tenantId) it.copy(license = license) else it }
        return AppResult.Success(Unit)
    }

    val referralGrants = mutableListOf<com.barberia.feature.vendor.domain.ReferralGrant>()

    override suspend fun rewardReferral(grants: List<com.barberia.feature.vendor.domain.ReferralGrant>): VendorResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        referralGrants += grants
        shops.replaceAll { s ->
            grants.find { it.shop.id == s.id }?.let { g ->
                s.copy(
                    license = g.license ?: s.license,
                    referralMonths = g.months,
                    referralYear = g.year,
                    referralRewarded = s.referralRewarded || g.markRewarded
                )
            } ?: s
        }
        return AppResult.Success(Unit)
    }

    var contact: VendorContact? = null

    override suspend fun contact(): VendorResult<VendorContact?> = failure?.let { AppResult.Failure(it) } ?: AppResult.Success(contact)

    override suspend fun saveContact(contact: VendorContact): VendorResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        this.contact = contact
        return AppResult.Success(Unit)
    }
}
