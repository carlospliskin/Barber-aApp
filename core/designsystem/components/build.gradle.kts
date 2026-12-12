// DS-1: las piezas del sistema de diseño. Toman sus colores del tema activo (`:core:designsystem:theme`).
plugins { alias(libs.plugins.barberia.android.compose) }

dependencies {
    api(project(":core:designsystem:theme"))
    api(libs.compose.material.icons.core) // flecha de volver y barra inferior
    api(libs.compose.ui.tooling.preview)
    implementation(libs.lottie.compose) // CONF-1: ráfaga de pelillos al reservar
}
