plugins { alias(libs.plugins.barberia.android.compose) }

dependencies {
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.material3)
    api(libs.compose.material.icons.core) // flecha de volver y barra inferior
    api(libs.compose.ui.tooling.preview)
}
