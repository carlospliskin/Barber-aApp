package com.barberia.feature.booking.presentation.common

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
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

/**
 * R-11: manda el mensaje con el enlace directo a WhatsApp (lo que más usan los clientes en México). Si no está
 * instalado, abre el menú normal de compartir.
 */
fun shareWhatsApp(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val whatsapp = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
        runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess
    }
    val intent = if (whatsapp != null) Intent(send).setPackage(whatsapp) else Intent.createChooser(send, null)
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun copyLink(context: Context, link: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("barberia", link))
}

/**
 * R-11: cartel vertical (1080×1350, sirve para imprimir y para estados): nombre de la barbería, título, QR
 * grande y el código. Blanco y negro para que salga bien en cualquier impresora.
 */
fun posterBitmap(qr: Bitmap, shopName: String, code: String, title: String, hint: String): Bitmap {
    val w = 1080
    val h = 1350
    val bmp = createBitmap(w, h)
    val canvas = Canvas(bmp)
    canvas.drawColor(WHITE)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = BLACK
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val cx = w / 2f
    if (shopName.isNotBlank()) {
        paint.textSize = 72f
        canvas.drawText(shopName.take(MAX_NAME), cx, 150f, paint)
    }
    paint.textSize = 52f
    paint.typeface = Typeface.DEFAULT
    canvas.drawText(title, cx, 240f, paint)
    val side = 760
    val left = (w - side) / 2
    canvas.drawBitmap(qr, null, Rect(left, 290, left + side, 290 + side), null)
    paint.textSize = 96f
    paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    paint.letterSpacing = 0.2f
    canvas.drawText(code, cx, 1170f, paint)
    paint.textSize = 40f
    paint.letterSpacing = 0f
    paint.typeface = Typeface.DEFAULT
    canvas.drawText(hint, cx, 1250f, paint)
    return bmp
}

private const val MAX_NAME = 24
private const val BLACK = -0x1000000
private const val WHITE = -0x1
