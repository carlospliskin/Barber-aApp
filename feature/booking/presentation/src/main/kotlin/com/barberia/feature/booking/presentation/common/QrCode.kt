package com.barberia.feature.booking.presentation.common

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File

/** Q-R: QR negro sobre blanco (así lo leen todas las cámaras, sin importar el tema de la app). */
fun qrBitmap(content: String, size: Int = 720): Bitmap {
    val hints = mapOf(EncodeHintType.MARGIN to 2, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
    val pixels = IntArray(size * size) { i -> if (matrix[i % size, i / size]) BLACK else WHITE }
    return createBitmap(size, size).apply { setPixels(pixels, 0, size, 0, 0, size, size) }
}

/** Q-R: comparte la imagen del QR con el texto del enlace (WhatsApp, imprimir, etc.). */
fun shareQr(context: Context, bitmap: Bitmap, text: String) {
    val dir = File(context.cacheDir, "qr").apply { mkdirs() }
    val file = File(dir, "codigo-barberia.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.qr", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, text)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private const val BLACK = -0x1000000
private const val WHITE = -0x1
