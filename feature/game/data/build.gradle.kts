// GAME-1: récord del memorama en DataStore (sin Firebase).
plugins { alias(libs.plugins.barberia.android.library) }

android { testOptions.unitTests.isIncludeAndroidResources = true }

dependencies {
    implementation(project(":feature:game:domain"))
    implementation(libs.koin.android)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.coroutines.core)

    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
