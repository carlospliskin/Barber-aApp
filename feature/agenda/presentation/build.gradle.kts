plugins { alias(libs.plugins.barberia.android.compose) }

// AR3: lo del personal: agenda del día, panel «Hoy» y «Agendar cliente» (sin app). Textos y recursos viven en
// :feature:booking:presentation (se usa su R), igual que las piezas comunes (StepHeader, etiquetas de días).
dependencies {
    implementation(project(":feature:booking:presentation"))
    implementation(project(":feature:booking:domain"))
    implementation(project(":feature:catalog:domain"))
    implementation(project(":core:session")) // AR4: quién es el usuario, sin depender de auth
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem:components"))
    implementation(project(":core:designsystem:icons"))
    implementation(libs.koin.androidx.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)

    testImplementation(testFixtures(project(":feature:booking:domain")))
    testImplementation(testFixtures(project(":feature:catalog:domain")))
    testImplementation(testFixtures(project(":core:session")))
    testImplementation(libs.turbine)
}
