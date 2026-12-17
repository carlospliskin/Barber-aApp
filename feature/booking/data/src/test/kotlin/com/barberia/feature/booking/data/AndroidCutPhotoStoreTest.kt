package com.barberia.feature.booking.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.barberia.feature.booking.data.local.AndroidCutPhotoStore
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** CUT-2: la foto que llega de la galería o la cámara se lee, se achica a 1600 px y queda como JPEG en la app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AndroidCutPhotoStoreTest {
    private val context = RuntimeEnvironment.getApplication()
    private val store = AndroidCutPhotoStore(context)

    private fun picture(width: Int, height: Int, format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG): Uri {
        val file = File(context.cacheDir, "fuente-$width.png")
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFC9A84C.toInt()) }
        file.outputStream().use { bitmap.compress(format, 90, it) }
        return Uri.fromFile(file)
    }

    @Test fun `una foto grande se guarda achicada a 1600 px`() = runTest {
        val photo = store.save("cli", "a1", picture(3200, 2400).toString())
        assertNotNull(photo) // CUT-2: antes devolvía null porque decodeStream con inJustDecodeBounds siempre da null
        val saved = BitmapFactory.decodeFile(photo!!.path)
        assertEquals(1600, maxOf(saved.width, saved.height))
        assertEquals(setOf("a1"), store.photos("cli", listOf("a1")).keys)
    }

    @Test fun `una foto chica se guarda tal cual`() = runTest {
        val photo = store.save("cli", "a2", picture(800, 600).toString())
        val saved = BitmapFactory.decodeFile(photo!!.path)
        assertEquals(800 to 600, saved.width to saved.height)
    }

    @Test fun `si no es una imagen devuelve null`() = runTest {
        val notImage = File(context.cacheDir, "nota.txt").apply { writeText("hola") }
        assertNull(store.save("cli", "a3", Uri.fromFile(notImage).toString()))
        assertNull(store.save("cli", "a4", "content://no/existe"))
    }

    @Test fun `clear borra las de la cuenta`() = runTest {
        store.save("cli", "a1", picture(400, 300).toString())
        store.clear("cli")
        assertEquals(emptyMap<String, Any>(), store.photos("cli", listOf("a1")))
    }
}
