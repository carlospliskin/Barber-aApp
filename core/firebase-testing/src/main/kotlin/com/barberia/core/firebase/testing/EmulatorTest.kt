package com.barberia.core.firebase.testing

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * Q1-c: cuerpo de un test contra el Emulator Suite, con tiempo REAL.
 *
 * No usar `runTest`: su reloj es virtual y, mientras el SDK contesta en otro hilo, salta al siguiente
 * `delay`. El tope de 30 s de `firebaseCall` (PROD-1-c) vencía al instante y todo salía `NoConnection`.
 */
fun emulatorTest(timeout: Duration = 60.seconds, block: suspend CoroutineScope.() -> Unit) {
    runBlocking { withTimeout(timeout, block) }
}
