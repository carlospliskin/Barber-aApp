plugins { alias(libs.plugins.barberia.android.compose) }

// AR3: lo del dueño: ajustes de la barbería (código, zona, tema, ubicación, premios, licencia y planes), ventas y
// clientes. Textos y recursos viven en :feature:booking:presentation (se usa su R).
dependencies {
    implementation(project(":feature:booking:presentation"))
    implementation(project(":feature:license:domain"))
    implementation(project(":feature:booking:domain"))
    implementation(project(":feature:catalog:domain"))
    implementation(project(":core:session")) // AR4: quién es el usuario, sin depender de auth
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem:components"))
    implementation(project(":core:designsystem:icons"))
    implementation(libs.koin.androidx.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.zxing.core) // Q-R: cartel con QR

    testImplementation(testFixtures(project(":feature:booking:domain")))
    testImplementation(testFixtures(project(":feature:catalog:domain")))
    testImplementation(testFixtures(project(":core:session")))
    testImplementation(libs.turbine)
}
