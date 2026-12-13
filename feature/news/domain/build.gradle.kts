// NEWS-1: noticias del CEO para clientes y dueños (campanita). Kotlin puro.
plugins {
    alias(libs.plugins.barberia.jvm.library)
    `java-test-fixtures`
}

dependencies {
    api(project(":core:common"))
    api(libs.coroutines.core)
    testFixturesApi(libs.coroutines.core)
}
