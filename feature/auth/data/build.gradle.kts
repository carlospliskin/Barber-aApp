plugins { alias(libs.plugins.barberia.android.library) }

dependencies {
    implementation(project(":feature:auth:domain"))
    implementation(project(":feature:license:domain")) // Bloque 10: la prueba de 15 días al registrarse
    implementation(project(":core:firebase"))
    implementation(libs.coroutines.play.services)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.koin.android)
}

dependencies {
    androidTestImplementation(project(":core:firebase-testing")) // Q1
}
