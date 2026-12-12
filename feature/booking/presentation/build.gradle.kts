plugins { alias(libs.plugins.barberia.android.compose) }

dependencies {
    implementation(project(":feature:booking:domain"))
    implementation(project(":feature:catalog:domain"))
    implementation(project(":core:session")) // AR4: quién es el usuario, sin depender de auth
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem:components"))
    implementation(project(":core:designsystem:icons"))
    implementation(libs.koin.androidx.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.zxing.core) // Q-R: genera el QR en el teléfono, sin servidor
    implementation(libs.play.services.code.scanner) // Q-R: escáner de Google, sin permiso de cámara

    testImplementation(testFixtures(project(":feature:booking:domain")))
    testImplementation(testFixtures(project(":feature:catalog:domain")))
    testImplementation(testFixtures(project(":core:session")))
    testImplementation(libs.turbine)
}
