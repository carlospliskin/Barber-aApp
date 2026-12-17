package com.barberia.feature.booking.data

import com.barberia.feature.booking.data.local.CutPhotoFiles
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** CUT-2: las fotos del corte en los archivos de la app, una por cita y por cuenta. */
class CutPhotoFilesTest {
    private val root: File = Files.createTempDirectory("cut").toFile()
    private val files = CutPhotoFiles(root)

    @Test fun `guarda, encuentra y borra`() {
        val p = files.write("cli", "a1", byteArrayOf(1, 2, 3))
        assertNotNull(p)
        assertEquals(listOf<Byte>(1, 2, 3), File(p!!.path).readBytes().toList())
        assertEquals(setOf("a1"), files.photos("cli", listOf("a1", "a2")).keys)
        files.delete("cli", "a1")
        assertTrue(files.photos("cli", listOf("a1")).isEmpty())
    }

    @Test fun `reemplazar deja solo la nueva y no deja temporales`() {
        files.write("cli", "a1", byteArrayOf(1))
        files.write("cli", "a1", byteArrayOf(9, 9))
        assertEquals(2, File(files.photos("cli", listOf("a1")).getValue("a1").path).length())
        assertEquals(listOf("a1.jpg"), File(root, "cut_photos/cli").list()!!.toList())
    }

    @Test fun `cada cuenta ve solo las suyas y clear borra solo las suyas`() {
        files.write("cli", "a1", byteArrayOf(1))
        files.write("otro", "a1", byteArrayOf(2))
        files.clear("cli")
        assertTrue(files.photos("cli", listOf("a1")).isEmpty())
        assertEquals(setOf("a1"), files.photos("otro", listOf("a1")).keys)
    }

    @Test fun `un id raro no sale de la carpeta`() {
        assertNull(files.write("cli", "../../fuera", byteArrayOf(1)))
        assertNull(files.write("../x", "a1", byteArrayOf(1)))
        assertNull(files.file("cli", ""))
        assertFalse(File(root.parentFile, "fuera.jpg").exists())
        files.clear("..") // no borra nada fuera de cut_photos
        assertTrue(root.exists())
    }
}
