plugins { alias(libs.plugins.barberia.android.compose) }

// AR2: el home (pestañas Hoy, Clientes y Ajustes del personal; inicio del cliente). Junta tarjetas de los demás
// módulos de presentación; la navegación la decide :app con los callbacks de HomeRoute.
dependencies {
    implementation(project(":feature:auth:domain"))
    implementation(project(":feature:auth:presentation"))
    implementation(project(":feature:booking:domain"))
    implementation(project(":feature:booking:presentation"))
    implementation(project(":feature:agenda:presentation")) // AR3
    implementation(project(":feature:shop:presentation")) // AR3
    implementation(project(":feature:catalog:presentation"))
    implementation(project(":feature:vendor:presentation"))
    implementation(project(":feature:news:domain")) // NEWS-1: la campanita
    implementation(project(":feature:news:presentation"))
    implementation(project(":feature:game:presentation")) // GAME-1
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem:components"))
    implementation(project(":core:designsystem:icons"))
    implementation(libs.koin.androidx.compose)

    testImplementation(testFixtures(project(":feature:auth:domain")))
    testImplementation(libs.turbine)
}
