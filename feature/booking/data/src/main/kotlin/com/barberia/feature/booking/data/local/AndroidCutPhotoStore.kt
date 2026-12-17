package com.barberia.feature.booking.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.barberia.feature.booking.domain.repository.CutPhoto
import com.barberia.feature.booking.domain.repository.CutPhotoStore
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * CUT-2: lee la foto de la cámara o de la galería, la endereza (la cámara la guarda acostada y lo dice en el EXIF),
 * la achica a [MAX_SIDE] px y la guarda como JPEG en los archivos de la app. Una foto de 12 MP queda en ~300 KB.
 */
internal class AndroidCutPhotoStore(private val context: Context) : CutPhotoStore {
    private val files = CutPhotoFiles(context.filesDir)

    override suspend fun photos(uid: String, appointmentIds: Collection<String>) =
        withContext(Dispatchers.IO) { files.photos(uid, appointmentIds) }

    override suspend fun save(uid: String, appointmentId: String, source: String): CutPhoto? = withContext(Dispatchers.IO) {
        runCatching { jpeg(Uri.parse(source)) }
            .onFailure { android.util.Log.w(TAG, "No se pudo leer la foto del corte", it) }
            .getOrNull()?.let { files.write(uid, appointmentId, it) }
    }

    override suspend fun delete(uid: String, appointmentId: String) = withContext(Dispatchers.IO) { files.delete(uid, appointmentId) }

    override suspend fun clear(uid: String) = withContext(Dispatchers.IO) { files.clear(uid) }

    private fun jpeg(uri: Uri): ByteArray? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // Con inJustDecodeBounds decodeStream devuelve null a propósito: lo que dice si se pudo abrir es el stream.
        val stream = resolver.openInputStream(uri) ?: return null
        stream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val rotation = resolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(decoded.width, decoded.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(rotation)
        }
        val ready = if (scale < 1f || rotation != 0f) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also { if (it !== decoded) decoded.recycle() }
        } else {
            decoded
        }
        return ByteArrayOutputStream().use { out ->
            ready.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
            ready.recycle()
            out.toByteArray()
        }
    }

    private companion object {
        const val TAG = "CutPhoto"
        const val MAX_SIDE = 1600
        const val QUALITY = 85
    }
}
