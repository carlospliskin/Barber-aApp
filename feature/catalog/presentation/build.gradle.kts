plugins { alias(libs.plugins.barberia.android.compose) }

dependencies {
    implementation(project(":feature:catalog:domain"))
    implementation(project(":core:session")) // AR4: quién es el usuario, sin depender de auth
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem:components"))
    implementation(project(":core:designsystem:icons"))
    implementation(libs.koin.androidx.compose)

    testImplementation(testFixtures(project(":feature:catalog:domain")))
    testImplementation(testFixtures(project(":core:session")))
    testImplementation(libs.turbine)
}
