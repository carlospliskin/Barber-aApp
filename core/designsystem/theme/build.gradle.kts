// DS-1: tokens del sistema de diseño (los 14 colores con nombre de cada tema, tipografía, formas y espacios).
plugins { alias(libs.plugins.barberia.android.compose) }

dependencies {
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.material3)
}
