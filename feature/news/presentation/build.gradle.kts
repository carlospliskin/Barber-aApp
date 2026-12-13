plugins { alias(libs.plugins.barberia.android.compose) }

dependencies {
    implementation(project(":feature:news:domain"))
    implementation(project(":core:session")) // quién es el usuario (cada uno lleva su cuenta de vistas)
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem:components"))
    implementation(libs.koin.androidx.compose)

    testImplementation(testFixtures(project(":feature:news:domain")))
    testImplementation(testFixtures(project(":core:session")))
}
