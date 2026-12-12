package com.barberia.core.designsystem.component

import androidx.annotation.RawRes
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.barberia.core.designsystem.components.R
import kotlinx.coroutines.delay

/** Lo más que se espera a la ráfaga (dura 2 s) antes de avisar que terminó, por si el Lottie no corre. */
private const val MAX_WAIT_MS = 2_600L

/**
 * CONF-1: ráfaga de pelillos (confeti de barbería) que se reproduce una vez sobre la pantalla.
 * Es decorativa: no tiene semántica ni recibe toques. [onFinished] se llama una sola vez, al terminar la
 * animación o, si no carga o las animaciones del sistema están apagadas, al primer momento posible.
 * Los tonos de los pelillos siguen al fondo del tema ([hairConfettiRes]).
 * Fuente: `design/lottie/pelillos_rafaga*.json` (los genera `scripts/lottie_pelillos.py`).
 */
@Composable
fun HairConfetti(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val finish by rememberUpdatedState(onFinished)
    val done = remember { BooleanArray(1) }
    val once = remember {
        {
            if (!done[0]) {
                done[0] = true
                finish()
            }
        }
    }
    val result = rememberLottieComposition(LottieCompositionSpec.RawRes(hairConfettiRes(MaterialTheme.colorScheme.background)))
    val composition by result
    val progress by animateLottieCompositionAsState(composition, iterations = 1)

    LaunchedEffect(Unit) {
        delay(MAX_WAIT_MS)
        once()
    }
    LaunchedEffect(result.isFailure) { if (result.isFailure) once() }
    LaunchedEffect(composition, progress) { if (composition != null && progress >= 1f) once() }

    LottieAnimation(
        composition = composition,
        progress = { progress },
        contentScale = ContentScale.Crop,
        modifier = modifier.fillMaxSize()
    )
}

/** Sobre fondo oscuro, pelillos de tonos claros; sobre fondo claro, los de siempre (todos a 3:1 o más). */
@RawRes
fun hairConfettiRes(background: Color): Int = if (background.luminance() < 0.5f) R.raw.pelillos_rafaga_oscuro else R.raw.pelillos_rafaga
