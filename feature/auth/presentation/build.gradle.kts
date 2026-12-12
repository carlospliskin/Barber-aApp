plugins { alias(libs.plugins.barberia.android.compose) }

dependencies {
    implementation(project(":feature:auth:domain"))
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem:components"))
    implementation(libs.koin.androidx.compose)
    // N6: "Continuar con Google" con Credential Manager (lo recomendado por Google; reemplaza a Google Sign-In)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    testImplementation(testFixtures(project(":feature:auth:domain")))
    testImplementation(libs.turbine)
}
