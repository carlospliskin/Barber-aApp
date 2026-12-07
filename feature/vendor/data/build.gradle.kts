plugins { alias(libs.plugins.barberia.android.library) }

dependencies {
    implementation(project(":feature:vendor:domain"))
    implementation(project(":core:firebase"))
    implementation(libs.coroutines.play.services)
    implementation(libs.koin.android)
}
