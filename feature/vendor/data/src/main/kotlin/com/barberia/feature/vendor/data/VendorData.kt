package com.barberia.feature.vendor.data

import com.barberia.core.common.AppResult
import com.barberia.core.firebase.GatewayError
import com.barberia.core.firebase.firebaseCall
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.ShopLicense
import com.barberia.feature.license.domain.VendorContact
import com.barberia.feature.vendor.domain.PaymentKind
import com.barberia.feature.vendor.domain.VendorFailure
import com.barberia.feature.vendor.domain.VendorPayment
import com.barberia.feature.vendor.domain.VendorRecord
import com.barberia.feature.vendor.domain.VendorRepository
import com.barberia.feature.vendor.domain.VendorResult
import com.barberia.feature.vendor.domain.VendorShop
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.koin.dsl.module

/** Lo mínimo de Firestore para el panel. Las fechas salen ya como [Instant]. */
interface VendorGateway {
    suspend fun vendorExists(uid: String): Boolean
    suspend fun tenants(): List<Pair<String, Map<String, Any?>>>
    suspend fun history(since: Instant): List<Pair<String, Map<String, Any?>>>

    /** Batch: `tenants/{t}.license` + un renglón nuevo en `licenseHistory` (con `by` y `at` del servidor). */
    suspend fun apply(tenantId: String, license: Map<String, Any?>, entry: Map<String, Any?>)

    /** LIC-3: `config/vendor`. */
    suspend fun vendorConfig(): Map<String, Any?>?

    /** LIC-3: escribe `config/vendor` con `updatedAt` del servidor (las reglas lo exigen). */
    suspend fun saveVendorConfig(data: Map<String, Any?>)
}

internal class FirestoreVendorGateway(private val db: FirebaseFirestore, private val uid: () -> String?) : VendorGateway {
    override suspend fun vendorExists(uid: String) = firebaseCall { db.collection("vendors").document(uid).get().await().exists() }

    override suspend fun tenants() = firebaseCall {
        db.collection("tenants").get().await().documents.map { it.id to it.data.orEmpty().instants() }
    }

    override suspend fun history(since: Instant) = firebaseCall {
        db.collectionGroup("licenseHistory").whereGreaterThanOrEqualTo("at", Timestamp(since.epochSecond, since.nano))
            .get().await().documents.mapNotNull { d -> d.reference.parent.parent?.id?.let { it to d.data.orEmpty().instants() } }
    }

    override suspend fun vendorConfig() = firebaseCall { db.collection("config").document("vendor").get().await().data }

    override suspend fun saveVendorConfig(data: Map<String, Any?>) = firebaseCall {
        db.collection("config").document("vendor").set(data + ("updatedAt" to FieldValue.serverTimestamp())).await()
        Unit
    }

    override suspend fun apply(tenantId: String, license: Map<String, Any?>, entry: Map<String, Any?>) = firebaseCall {
        val me = uid() ?: throw GatewayError.PermissionDenied()
        val tenant = db.collection("tenants").document(tenantId)
        val l = license.timestamps()
        db.batch()
            .update(tenant, "license", l)
            .set(
                tenant.collection("licenseHistory").document(),
                entry.timestamps() + mapOf("by" to me, "at" to FieldValue.serverTimestamp())
            )
            .commit().await()
        Unit
    }

    private fun Map<String, Any?>.instants(): Map<String, Any?> = mapValues { (_, v) ->
        when (v) {
            is Timestamp -> v.toInstant()

            is Map<*, *> ->
                @Suppress("UNCHECKED_CAST")
                (v as Map<String, Any?>).instants()

            else -> v
        }
    }

    private fun Map<String, Any?>.timestamps(): Map<String, Any?> = mapValues { (_, v) ->
        if (v is Instant) Timestamp(v.epochSecond, v.nano) else v
    }
}

class FirestoreVendorRepository(private val gateway: VendorGateway) : VendorRepository {
    override suspend fun isVendor(uid: String) = attempt { gateway.vendorExists(uid) }

    override suspend fun shops() = attempt {
        gateway.tenants().map { (id, t) -> VendorShop(id, t["name"] as? String ?: "", t["createdAt"] as? Instant, licenseOf(t["license"])) }
    }

    override suspend fun payments(since: Instant) = attempt {
        gateway.history(since).mapNotNull { (tenantId, h) ->
            val kind = PaymentKind.entries.find { it.name == h["term"] } ?: return@mapNotNull null
            val at = h["at"] as? Instant ?: return@mapNotNull null
            VendorPayment(tenantId, kind, at, (h["amount"] as? Number)?.toInt())
        }
    }

    override suspend fun apply(tenantId: String, license: ShopLicense, record: VendorRecord) = attempt {
        val l = mapOf(
            "status" to license.status.name,
            "plan" to license.plan.name,
            "maxBarbers" to license.maxBarbers.toLong(),
            "expiresAt" to license.expiresAt
        )
        val entry =
            l + mapOf("term" to record.kind.name, "note" to record.note) +
                (record.amount?.let { mapOf("amount" to it.toLong()) } ?: emptyMap())
        gateway.apply(tenantId, l, entry)
    }

    /** Lo que la app no entiende (estado o plan desconocidos) cuenta como sin licencia, igual que en reservas. */
    private fun licenseOf(raw: Any?): ShopLicense? {
        val m = raw as? Map<*, *> ?: return null
        val status = LicenseStatus.entries.find { it.name == m["status"] } ?: return null
        val plan = LicensePlan.entries.find { it.name == m["plan"] } ?: return null
        return ShopLicense(status, plan, m["expiresAt"] as? Instant)
    }

    override suspend fun contact() = attempt {
        gateway.vendorConfig()?.let { VendorContact(it["name"] as? String ?: "", it["whatsapp"] as? String ?: "") }?.takeIf { it.isValid }
    }

    override suspend fun saveContact(contact: VendorContact) = attempt {
        gateway.saveVendorConfig(mapOf("name" to contact.name, "whatsapp" to contact.whatsapp))
    }

    private suspend fun <T> attempt(block: suspend () -> T): VendorResult<T> = try {
        AppResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: GatewayError) {
        AppResult.Failure(
            when (e) {
                is GatewayError.Network -> VendorFailure.NoConnection
                is GatewayError.PermissionDenied -> VendorFailure.NotAllowed
                else -> VendorFailure.Unknown
            }
        )
    }
}

val vendorDataModule = module {
    single<VendorGateway> {
        val auth = get<com.google.firebase.auth.FirebaseAuth>()
        FirestoreVendorGateway(get()) { auth.currentUser?.uid }
    }
    single<VendorRepository> { FirestoreVendorRepository(get()) }
}
