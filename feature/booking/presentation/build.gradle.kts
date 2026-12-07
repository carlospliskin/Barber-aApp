plugins { alias(libs.plugins.barberia.android.compose) }

dependencies {
    implementation(project(":feature:booking:domain"))
    implementation(project(":feature:catalog:domain"))
    implementation(project(":feature:auth:domain")) // usuario actual (uid, nombre, barbería del dueño)
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem"))
    implementation(libs.koin.androidx.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.zxing.core) // Q-R: genera el QR en el teléfono, sin servidor
    implementation(libs.play.services.code.scanner) // Q-R: escáner de Google, sin permiso de cámara

    testImplementation(testFixtures(project(":feature:booking:domain")))
    testImplementation(testFixtures(project(":feature:catalog:domain")))
    testImplementation(testFixtures(project(":feature:auth:domain")))
    testImplementation(libs.turbine)
}
