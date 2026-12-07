// Módulo Kotlin puro: reglas del catálogo (servicios, barberos, horarios).
plugins {
    alias(libs.plugins.barberia.jvm.library)
    `java-test-fixtures`
}

dependencies {
    api(project(":core:common"))
    api(project(":feature:license:domain")) // Bloque 10: barberos por plan; booking lo recibe de aquí
    api(libs.coroutines.core)
    testFixturesApi(libs.coroutines.core)
}
