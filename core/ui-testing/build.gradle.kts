plugins { alias(libs.plugins.barberia.android.library) }

// Q5: ayudas para las pruebas de pantallas (solo testImplementation; nunca entra a la app).
dependencies {
    api(platform(libs.compose.bom))
    api(libs.compose.ui.test.junit4)
    implementation(libs.junit4)
}
