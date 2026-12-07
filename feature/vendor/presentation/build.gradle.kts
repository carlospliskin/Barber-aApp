plugins { alias(libs.plugins.barberia.android.compose) }

dependencies {
    implementation(project(":feature:vendor:domain"))
    implementation(project(":feature:auth:domain")) // quién es el usuario
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem"))
    implementation(libs.koin.androidx.compose)

    testImplementation(testFixtures(project(":feature:vendor:domain")))
    testImplementation(testFixtures(project(":feature:auth:domain")))
}
