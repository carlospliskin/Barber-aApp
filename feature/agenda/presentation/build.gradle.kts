plugins { alias(libs.plugins.barberia.android.compose) }

// AR3: lo del personal: agenda del día, panel «Hoy» y «Agendar cliente» (sin app). Textos y recursos viven en
// :feature:booking:presentation (se usa su R), igual que las piezas comunes (StepHeader, etiquetas de días).
dependencies {
    implementation(project(":feature:booking:presentation"))
    implementation(project(":feature:booking:domain"))
    implementation(project(":feature:catalog:domain"))
    implementation(project(":feature:auth:domain"))
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem"))
    implementation(libs.koin.androidx.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)

    testImplementation(testFixtures(project(":feature:booking:domain")))
    testImplementation(testFixtures(project(":feature:catalog:domain")))
    testImplementation(testFixtures(project(":feature:auth:domain")))
    testImplementation(libs.turbine)
}
