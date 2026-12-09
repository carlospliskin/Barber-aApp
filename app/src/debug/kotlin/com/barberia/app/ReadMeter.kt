package com.barberia.app

import android.util.Log
import com.barberia.core.firebase.ReadMeter

/**
 * ESC-1: medir cuántos documentos lee cada pantalla (lo que cobra Firestore). Apagado salvo que se pida con
 * `adb shell setprop log.tag.BarberiaReads DEBUG`; `scripts/lecturas.sh` corre los flujos de Maestro y suma.
 */
fun installReadMeter() {
    ReadMeter.enabled = Log.isLoggable(ReadMeter.TAG, Log.DEBUG)
}
