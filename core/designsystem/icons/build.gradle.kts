// DS-1: íconos propios y los de cortes y barbas (generados por scripts/haircuts.py; cambian poco y pesan mucho).
plugins { alias(libs.plugins.barberia.android.compose) }

dependencies {
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
}
