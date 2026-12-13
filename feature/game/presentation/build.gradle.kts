plugins { alias(libs.plugins.barberia.android.compose) }

dependencies {
    implementation(project(":feature:game:domain"))
    implementation(project(":feature:catalog:domain")) // los cortes y barbas (Haircuts)
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem:components"))
    implementation(project(":core:designsystem:icons")) // sus íconos (HaircutIcons)
    implementation(libs.koin.androidx.compose)

    testImplementation(testFixtures(project(":feature:game:domain")))
}
