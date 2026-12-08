plugins { alias(libs.plugins.barberia.android.library) }

dependencies {
    api(platform(libs.firebase.bom))
    api(libs.firebase.auth)
    api(libs.firebase.firestore)
    api(libs.firebase.crashlytics)
    api(libs.firebase.analytics) // AN-1
    implementation(libs.koin.android)
}

dependencies {
    implementation(libs.coroutines.core)
}
