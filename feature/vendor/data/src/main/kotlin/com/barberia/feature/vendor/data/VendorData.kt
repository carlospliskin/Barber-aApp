package com.barberia.feature.vendor.data

import com.barberia.core.common.AppResult
import com.barberia.core.firebase.GatewayError
import com.barberia.core.firebase.firebaseCall
import com.barberia.core.firebase.read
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
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import org.koin.dsl.module

/** Lo mínimo de Firestore para el panel. Las fechas salen ya como [Instant]. */
interface VendorGateway {
    suspend fun vendorExists(uid: String): Boolean
    suspend fun tenants(): List<Pair<String, Map<String, Any?>>>

    /** VEN-3: solo las barberías creadas después de [since] (1 lectura por cada una; mínimo 1). */
    suspend fun tenantsCreatedAfter(since: Instant): List<Pair<String, Map<String, Any?>>>
    suspend fun history(since: Instant): List<Pair<String, Map<String, Any?>>>

    /** Batch: `tenants/{t}.license` + un renglón nuevo en `licenseHistory` (con `by` y `at` del servidor). */
    suspend fun apply(tenantId: String, license: Map<String, Any?>, entry: Map<String, Any?>)

    /** REF-1: varias barberías en un batch: campos de `tenants/{t}` y, si no es null, un renglón de `licenseHistory`. */
    suspend fun updateTenants(items: List<Triple<String, Map<String, Any?>, Map<String, Any?>?>>)

    /** LIC-3: `config/vendor`. */
    suspend fun vendorConfig(): Map<String, Any?>?

    /** LIC-3: escribe `config/vendor` con `updatedAt` del servidor (las reglas lo exigen). */
    suspend fun saveVendorConfig(data: Map<String, Any?>)
}

internal class FirestoreVendorGateway(private val db: FirebaseFirestore, private val uid: () -> String?) : VendorGateway {
    override suspend fun vendorExists(uid: String) = firebaseCall { db.collection("vendors").document(uid).read().exists() }

    override suspend fun tenants() = firebaseCall {
        db.collection("tenants").read().documents.map { it.id to it.data.orEmpty().instants() }
    }

    override suspend fun tenantsCreatedAfter(since: Instant) = firebaseCall {
        db.collection("tenants").whereGreaterThan("createdAt", Timestamp(since.epochSecond, since.nano))
            .read().documents.map { it.id to it.data.orEmpty().instants() }
    }

    override suspend fun history(since: Instant) = firebaseCall {
        db.collectionGroup("licenseHistory").whereGreaterThanOrEqualTo("at", Timestamp(since.epochSecond, since.nano))
            .read().documents.mapNotNull { d -> d.reference.parent.parent?.id?.let { it to d.data.orEmpty().instants() } }
    }

    override suspend fun vendorConfig() = firebaseCall { db.collection("config").document("vendor").read().data }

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

    @Suppress("UNCHECKED_CAST")
    override suspend fun updateTenants(items: List<Triple<String, Map<String, Any?>, Map<String, Any?>?>>) = firebaseCall {
        val me = uid() ?: throw GatewayError.PermissionDenied()
        val batch = db.batch()
        items.forEach { (tenantId, fields, entry) ->
            val tenant = db.collection("tenants").document(tenantId)
            batch.update(tenant, fields.mapValues { (_, v) -> if (v is Map<*, *>) (v as Map<String, Any?>).timestamps() else v })
            entry?.let {
                batch.set(
                    tenant.collection("licenseHistory").document(),
                    it.timestamps() + mapOf("by" to me, "at" to FieldValue.serverTimestamp())
                )
            }
        }
        batch.commit().await()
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

/**
 * VEN-3: las barberías se guardan en memoria (el repositorio es `single`). Leerlas todas cuesta 1 lectura por
 * barbería, así que «Actualizar» solo trae las creadas después de la más nueva que ya se tiene, y lo que cambia
 * el CEO se aplica aquí mismo. Cada [FULL_RELOAD_MS] se leen todas otra vez (renombres o barberías cerradas).
 * No se pagina: «Atender», los filtros y los contadores necesitan todas.
 */
class FirestoreVendorRepository(private val gateway: VendorGateway, private val now: () -> Long = System::currentTimeMillis) :
    VendorRepository {
    private val lock = kotlinx.coroutines.sync.Mutex()
    private var cache: LinkedHashMap<String, VendorShop>? = null
    private var loadedAt = 0L

    override suspend fun isVendor(uid: String) = attempt { gateway.vendorExists(uid) }

    override suspend fun shops() = attempt {
        lock.withLock {
            val c = cache
            val newest = c?.values?.mapNotNull { it.createdAt }?.maxOrNull()
            if (c == null || newest == null || now() - loadedAt > FULL_RELOAD_MS) {
                cache = gateway.tenants().map(::shopOf).associateByTo(LinkedHashMap()) { it.id }
                loadedAt = now()
            } else {
                gateway.tenantsCreatedAfter(newest).map(::shopOf).forEach { c[it.id] = it }
            }
            cache!!.values.toList()
        }
    }

    private fun shopOf(doc: Pair<String, Map<String, Any?>>): VendorShop {
        val (id, t) = doc
        return VendorShop(
            id,
            t["name"] as? String ?: "",
            t["createdAt"] as? Instant,
            licenseOf(t["license"]),
            referredBy = t["referredBy"] as? String,
            referralMonths = (t["referralMonths"] as? Number)?.toInt() ?: 0,
            referralYear = (t["referralYear"] as? Number)?.toInt(),
            referralRewarded = t["referralRewarded"] as? Boolean ?: false
        )
    }

    override suspend fun payments(since: Instant) = attempt {
        gateway.history(since).mapNotNull { (tenantId, h) ->
            val kind = PaymentKind.entries.find { it.name == h["term"] } ?: return@mapNotNull null
            val at = h["at"] as? Instant ?: return@mapNotNull null
            VendorPayment(tenantId, kind, at, (h["amount"] as? Number)?.toInt())
        }
    }

    private fun licenseMap(license: ShopLicense): Map<String, Any?> = mapOf(
        "status" to license.status.name,
        "plan" to license.plan.name,
        "maxBarbers" to license.maxBarbers.toLong(),
        "expiresAt" to license.expiresAt
    )

    override suspend fun rewardReferral(grants: List<com.barberia.feature.vendor.domain.ReferralGrant>) = attempt {
        val items = grants.filter { it.shop.license != null }.map { g ->
            val other = g.partner.ifBlank { grants.firstOrNull { it.shop.id != g.shop.id }?.shop?.name.orEmpty() }
            val fields = buildMap<String, Any?> {
                g.license?.let { put("license", licenseMap(it)) }
                put("referralMonths", g.months.toLong())
                put("referralYear", g.year.toLong())
                if (g.markRewarded) put("referralRewarded", true)
            }
            val note = if (g.markRewarded) "Recomendado por $other" else "Recomendó a $other"
            val entry = g.license?.let {
                licenseMap(it) +
                    mapOf("term" to PaymentKind.REFERRAL.name, "note" to note.take(VendorRecord.MAX_NOTE))
            }
            Triple(g.shop.id, fields, entry)
        }
        gateway.updateTenants(items)
        lock.withLock {
            grants.forEach { g ->
                cache?.get(g.shop.id)?.let {
                    cache!![g.shop.id] = it.copy(
                        license = g.license ?: it.license,
                        referralMonths = g.months,
                        referralYear = g.year,
                        referralRewarded = it.referralRewarded || g.markRewarded
                    )
                }
            }
        }
        Unit
    }

    override suspend fun apply(tenantId: String, license: ShopLicense, record: VendorRecord) = attempt {
        val l = licenseMap(license)
        val entry =
            l + mapOf("term" to record.kind.name, "note" to record.note) +
                (record.amount?.let { mapOf("amount" to it.toLong()) } ?: emptyMap())
        gateway.apply(tenantId, l, entry)
        // VEN-3: el panel ve el cambio sin releer la barbería
        lock.withLock {
            cache?.get(tenantId)?.let { cache!![tenantId] = it.copy(license = license) }
        }
        Unit
    }

    /** Lo que la app no entiende (estado o plan desconocidos) cuenta como sin licencia, igual que en reservas. */
    private fun licenseOf(raw: Any?): ShopLicense? {
        val m = raw as? Map<*, *> ?: return null
        val status = LicenseStatus.entries.find { it.name == m["status"] } ?: return null
        val plan = LicensePlan.entries.find { it.name == m["plan"] } ?: return null
        return ShopLicense(status, plan, m["expiresAt"] as? Instant)
    }

    override suspend fun contact() = attempt {
        gateway.vendorConfig()?.let(VendorContact::fromMap)?.takeIf { it.isValid }
    }

    override suspend fun saveContact(contact: VendorContact) = attempt {
        gateway.saveVendorConfig(contact.toMap())
    }

    companion object {
        /** VEN-3: cada cuánto se vuelven a leer todas. */
        const val FULL_RELOAD_MS = 6 * 60 * 60 * 1000L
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
