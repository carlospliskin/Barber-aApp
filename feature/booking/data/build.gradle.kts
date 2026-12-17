plugins { alias(libs.plugins.barberia.android.library) }

android { testOptions.unitTests.isIncludeAndroidResources = true }

dependencies {
    implementation(project(":feature:booking:domain"))
    implementation(project(":core:firebase"))
    implementation(libs.coroutines.play.services)
    implementation(libs.koin.android)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.core.ktx)
    testImplementation(libs.robolectric) // CUT-2: leer y achicar fotos de verdad
    testImplementation(libs.androidx.test.core)
}

dependencies {
    androidTestImplementation(project(":core:firebase-testing")) // Q1
}
