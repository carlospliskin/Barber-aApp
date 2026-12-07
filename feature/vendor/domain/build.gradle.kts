// Módulo Kotlin puro: panel del CEO (bloque 11). Lógica copiada del VendorBoard de la farmacia, con las licencias de barbería.
plugins {
    alias(libs.plugins.barberia.jvm.library)
    `java-test-fixtures`
}

dependencies {
    api(project(":core:common"))
    api(project(":feature:license:domain"))
    api(libs.coroutines.core)
    testFixturesApi(libs.coroutines.core)
}
