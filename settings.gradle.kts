pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "BarberiaApp"

include(":app")
include(":core:common")
include(":core:session")
include(":core:mvi")
include(":core:firebase")
include(":core:firebase-testing")
include(":core:designsystem:theme")
include(":core:designsystem:icons")
include(":core:designsystem:components")
include(":core:ui-testing")
include(":feature:license:domain")
include(":feature:vendor:domain")
include(":feature:vendor:data")
include(":feature:vendor:presentation")
include(":feature:auth:domain")
include(":feature:auth:data")
include(":feature:auth:presentation")
include(":feature:catalog:domain")
include(":feature:catalog:data")
include(":feature:catalog:presentation")
include(":feature:booking:domain")
include(":feature:booking:data")
include(":feature:booking:presentation")
include(":feature:agenda:presentation")
include(":feature:shop:presentation")
include(":feature:home:presentation")
include(":feature:news:domain")
include(":feature:news:data")
include(":feature:news:presentation")
include(":feature:game:domain")
include(":feature:game:data")
include(":feature:game:presentation")
