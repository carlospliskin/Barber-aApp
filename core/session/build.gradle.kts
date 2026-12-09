// AR4: quién es el usuario, sin depender de auth. Kotlin puro.
plugins {
    alias(libs.plugins.barberia.jvm.library)
    `java-test-fixtures`
}

dependencies {
    api(libs.coroutines.core)
    testFixturesApi(libs.coroutines.core)
}
