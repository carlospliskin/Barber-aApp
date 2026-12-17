package com.barberia.feature.booking.presentation.client

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.barberia.core.designsystem.tap.Button
import com.barberia.core.designsystem.tap.OutlinedButton
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.repository.CutPhoto
import com.barberia.feature.booking.presentation.R
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * CUT-2: la foto del corte que quiere, en la tarjeta de su cita. La toma con la cámara o la elige de la galería
 * (el selector de fotos del sistema: no pide permisos) y se queda **solo en su teléfono** para enseñarla en la silla.
 */
@Composable
internal fun CutPhotoSection(a: Appointment, state: ClientHomeState, onIntent: (ClientHomeIntent) -> Unit) {
    if (!state.acceptsCutPhoto(a)) return
    val context = LocalContext.current
    val photo = state.cutPhotos[a.id]
    var choosing by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf(false) }
    // La cámara escribe en un archivo nuestro (cache/cut) y luego se copia achicado a los archivos de la app.
    var capture by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = capture
        if (ok && uri != null) onIntent(ClientHomeIntent.CutPhotoPicked(a.id, uri))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onIntent(ClientHomeIntent.CutPhotoPicked(a.id, it.toString())) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when {
            state.cutPhotoSaving == a.id -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(
                    stringResource(R.string.cut_photo_saving),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }

            photo != null -> PhotoRow(photo, onView = { viewing = true }, onRemove = { onIntent(ClientHomeIntent.RemoveCutPhoto(a.id)) })

            else -> OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cut_photo_add))
            }
        }
        if (state.cutPhotoFailed == a.id) {
            Text(
                stringResource(R.string.cut_photo_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(R.string.cut_photo_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.cut_photo_hint))
                    Button(onClick = {
                        choosing = false
                        val uri = captureUri(context)
                        capture = uri.toString()
                        try {
                            camera.launch(uri)
                        } catch (_: ActivityNotFoundException) {
                            onIntent(ClientHomeIntent.CutPhotoUnavailable(a.id))
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.cut_photo_camera)) }
                    OutlinedButton(onClick = {
                        choosing = false
                        try {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } catch (_: ActivityNotFoundException) {
                            onIntent(ClientHomeIntent.CutPhotoUnavailable(a.id))
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.cut_photo_gallery)) }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.cut_photo_cancel)) } }
        )
    }
    if (viewing && photo != null) FullPhoto(photo) { viewing = false }
}

@Composable
private fun PhotoRow(photo: CutPhoto, onView: () -> Unit, onRemove: () -> Unit) {
    val thumb by rememberPhoto(photo, maxSide = 256)
    val description = stringResource(R.string.cut_photo_view)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onView)
                .semantics {
                    contentDescription = description
                    role = Role.Button
                }
        ) {
            thumb?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(stringResource(R.string.cut_photo_saved), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.cut_photo_show),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onRemove) { Text(stringResource(R.string.cut_photo_remove)) }
    }
}

/** Grande, sobre negro, para enseñársela al barbero; se cierra con un toque. */
@Composable
private fun FullPhoto(photo: CutPhoto, onClose: () -> Unit) {
    val image by rememberPhoto(photo, maxSide = 1600)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).clickable(onClick = onClose)) {
            image?.let {
                Image(
                    it,
                    contentDescription = stringResource(R.string.cut_photo_title),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                Text(stringResource(R.string.cut_photo_close), color = Color.White)
            }
        }
    }
}

/** Lee el JPEG fuera del hilo principal, ya achicado a [maxSide]; se vuelve a leer si la foto cambia. */
@Composable
private fun rememberPhoto(photo: CutPhoto, maxSide: Int) = produceState<ImageBitmap?>(null, photo.path, photo.version) {
    value = withContext(Dispatchers.IO) { decode(File(photo.path), maxSide)?.asImageBitmap() }
}

private fun decode(file: File, maxSide: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()

/** Archivo temporal para la cámara, compartido por el FileProvider de la app (`res/xml/qr_paths.xml`, carpeta cut/). */
private fun captureUri(context: Context): Uri {
    val dir = File(context.cacheDir, "cut").apply { mkdirs() }
    val file = File(dir, "captura.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.qr", file)
}
