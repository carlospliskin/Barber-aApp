plugins { alias(libs.plugins.barberia.android.library) }

android { testOptions.unitTests.isIncludeAndroidResources = true }

dependencies {
    implementation(project(":feature:news:domain"))
    implementation(project(":core:firebase"))
    implementation(libs.coroutines.play.services)
    implementation(libs.koin.android)
    implementation(libs.androidx.datastore.preferences)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging) // NEWS-2
    implementation(libs.androidx.core.ktx)

    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
