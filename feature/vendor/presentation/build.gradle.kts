plugins { alias(libs.plugins.barberia.android.compose) }

dependencies {
    implementation(project(":feature:vendor:domain"))
    implementation(project(":core:session")) // AR4: quién es el usuario, sin depender de auth
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem:components"))
    implementation(libs.koin.androidx.compose)

    testImplementation(testFixtures(project(":feature:vendor:domain")))
    testImplementation(testFixtures(project(":core:session")))
}
