package com.barberia.core.firebase

import android.util.Log
import com.google.firebase.firestore.AggregateQuery
import com.google.firebase.firestore.AggregateQuerySnapshot
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.tasks.await

/**
 * ESC-1: cuenta las lecturas que cobra Firestore, por colección, para medir cada pantalla.
 * Apagado siempre; debug y QA lo encienden si se pide (`adb shell setprop log.tag.BarberiaReads DEBUG`).
 * Escribe en logcat solo el nombre de la colección y cuántos documentos, nunca datos.
 */
object ReadMeter {
    @Volatile var enabled: Boolean = false

    fun add(collection: String, docs: Int) {
        if (enabled && docs > 0) Log.d(TAG, "read $collection $docs")
    }

    /** Un listener cobra lo que llega del servidor (la caché no cuesta). */
    fun listened(snapshot: QuerySnapshot?) {
        if (snapshot == null || snapshot.metadata.isFromCache) return
        add(snapshot.documents.firstOrNull()?.reference?.parent?.id ?: "query", snapshot.documentChanges.size)
    }

    fun listened(snapshot: DocumentSnapshot?) {
        if (snapshot == null || snapshot.metadata.isFromCache || snapshot.metadata.hasPendingWrites()) return
        add(snapshot.reference.parent.id, 1)
    }

    const val TAG = "BarberiaReads"
}

/** Un documento: 1 lectura (exista o no). */
suspend fun DocumentReference.read(): DocumentSnapshot = get().await().also { ReadMeter.add(parent.id, 1) }

/** Una consulta: 1 por documento; sin resultados también cobra 1. */
suspend fun Query.read(): QuerySnapshot = get().await().also { s ->
    ReadMeter.add(s.documents.firstOrNull()?.reference?.parent?.id ?: "query", maxOf(1, s.size()))
}

/** Un conteo: 1 lectura por cada 1000 documentos contados (mínimo 1). */
suspend fun AggregateQuery.read(source: AggregateSource = AggregateSource.SERVER): AggregateQuerySnapshot =
    get(source).await().also { ReadMeter.add("count", 1 + (it.count / 1000).toInt()) }

fun Transaction.read(ref: DocumentReference): DocumentSnapshot = get(ref).also { ReadMeter.add(ref.parent.id, 1) }
