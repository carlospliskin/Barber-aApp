package com.barberia.app

/** R-13: "v1.0.0 (1) · debug · Emulador" abajo del login, para saber qué build es y a dónde apunta. */
object BuildLabel {
    fun of(versionName: String, versionCode: Int, buildType: String, emulatorHost: String): String {
        val target = if (emulatorHost.isNotBlank()) "Emulador" else "Producción"
        return "v$versionName ($versionCode) · $buildType · $target"
    }

    val current: String
        get() = of(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, BuildConfig.BUILD_TYPE, BuildConfig.FIREBASE_EMULATOR_HOST)
}
