import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.firebase.crashlytics)
    // CR-1: solo para release (`app/src/release/google-services.json`, fuera de git). El plugin de Crashlytics
    // saca de aquí el id de la app para subir el mapa de R8 con un mapping_file_id único por build.
    alias(libs.plugins.google.services)
}

// CR-1: debug y QA usan el emulador y no tienen google-services.json: que no lo pidan.
googleServices { missingGoogleServicesStrategy = com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy.IGNORE }

// Release: valores reales de Firebase en `firebase.properties` (fuera de git). Ver docs/FIREBASE.md.
val firebaseProps = Properties().apply {
    rootProject.file("firebase.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun firebase(key: String) = "\"${firebaseProps.getProperty(key, "")}\""

// L2: firma de release con `keystore.properties` (fuera de git). Sin el archivo, release sale sin firmar.
// Claves: storeFile (ruta relativa a la raíz o absoluta), storePassword, keyAlias, keyPassword. Ver docs/RELEASE.md.
val keystoreProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.barberia.app"
    compileSdk { version = release(37) { minorApiLevel = 1 } } // BOM-1: 37.1, igual que build-logic

    defaultConfig {
        applicationId = "com.barberiashop.app" // el mismo que en Firebase (barberiashop-5c9da); namespace sigue com.barberia.app
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        if (!keystoreProps.isEmpty) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    // Dónde está el Emulator Suite para debug y qa (por defecto la Mac vista desde el emulador de Android).
    val emulatorHost = providers.gradleProperty("firebaseEmulatorHost").orElse("10.0.2.2").get()
        .also { require(it.matches(Regex("[A-Za-z0-9.-]+"))) { "firebaseEmulatorHost inválido: $it" } }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField("boolean", "CRASH_REPORTS", "false")
            // Proyecto demo + Emulator Suite: no existe en la nube, no gasta cuota.
            buildConfigField("String", "FIREBASE_PROJECT_ID", "\"demo-barberia\"")
            buildConfigField("String", "FIREBASE_APP_ID", "\"1:000000000000:android:0000000000000000\"")
            buildConfigField("String", "FIREBASE_API_KEY", "\"demo-api-key\"")
            // 10.0.2.2 = la Mac vista desde el emulador de Android. En teléfono físico:
            // -PfirebaseEmulatorHost=localhost + `adb reverse tcp:9199 tcp:9199` y `tcp:8085 tcp:8085`.
            buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"$emulatorHost\"")
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"\"")
        }
        release {
            isMinifyEnabled = true
            signingConfigs.findByName("release")?.let { signingConfig = it }
            // CR-1: el mapa de R8 se sube solo al compilar release (necesita google-services.json, ver docs/FIREBASE.md).
            (this as ExtensionAware).extensions.configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                mappingFileUploadEnabled = true
            }
            buildConfigField("boolean", "CRASH_REPORTS", "true")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "FIREBASE_PROJECT_ID", firebase("projectId"))
            buildConfigField("String", "FIREBASE_APP_ID", firebase("appId"))
            buildConfigField("String", "FIREBASE_API_KEY", firebase("apiKey"))
            buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"\"")
            // N6: ID de cliente web (OAuth) del proyecto real; Google lo pide para dar el idToken.
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", firebase("webClientId"))
            // AN-1/AN-3: google_app_id, project_id y google_api_key (FirebaseInitProvider crea la app desde recursos
            // antes que Koin) los genera ahora google-services desde `app/src/release/google-services.json` (CR-1).
        }
        // QA: el mismo build que release (R8 activado) pero contra el emulador de Firebase.
        // Sirve para encontrar problemas de R8 antes de publicar.
        create("qa") {
            initWith(getByName("release"))
            applicationIdSuffix = ".qa"
            buildConfigField("boolean", "CRASH_REPORTS", "false")
            (this as ExtensionAware).extensions.configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                mappingFileUploadEnabled = false // initWith no copia esta extensión
            }
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            buildConfigField("String", "FIREBASE_PROJECT_ID", "\"demo-barberia\"")
            buildConfigField("String", "FIREBASE_APP_ID", "\"1:000000000000:android:0000000000000000\"")
            buildConfigField("String", "FIREBASE_API_KEY", "\"demo-api-key\"")
            buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"$emulatorHost\"")
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"\"")
            resValue("string", "google_app_id", "1:000000000000:android:0000000000000000")
            resValue("string", "project_id", "demo-barberia")
            resValue("string", "google_api_key", "demo-api-key")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true // AN-1: google_app_id
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:session"))
    implementation(project(":core:mvi"))
    implementation(project(":core:designsystem:components"))
    implementation(project(":core:designsystem:icons"))
    implementation(project(":core:firebase"))
    implementation(platform(libs.firebase.bom))
    releaseImplementation(libs.firebase.appcheck.playintegrity)
    implementation(project(":feature:auth:domain"))
    implementation(project(":feature:auth:data"))
    implementation(project(":feature:auth:presentation"))
    implementation(project(":feature:catalog:domain"))
    implementation(project(":feature:catalog:data"))
    implementation(project(":feature:catalog:presentation"))
    implementation(project(":feature:booking:domain"))
    implementation(project(":feature:booking:data"))
    implementation(project(":feature:booking:presentation"))
    implementation(project(":feature:agenda:presentation")) // AR3
    implementation(project(":feature:shop:presentation")) // AR3
    implementation(project(":feature:vendor:domain"))
    implementation(project(":feature:vendor:data"))
    implementation(project(":feature:vendor:presentation"))
    implementation(project(":feature:home:presentation")) // AR2
    implementation(project(":feature:news:domain")) // NEWS-1
    implementation(project(":feature:news:data"))
    implementation(project(":feature:news:presentation"))
    implementation(project(":feature:game:domain")) // GAME-1
    implementation(project(":feature:game:data"))
    implementation(project(":feature:game:presentation"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.biometric) // BIO-1: huella, cara o PIN al abrir la app
    implementation(libs.androidx.navigation.compose)
    implementation(libs.serialization.json)
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.installreferrer) // R-12: código de la barbería desde la instalación de Play
}

dependencies {
    testImplementation(libs.junit4)
    testImplementation(libs.coroutines.test)
    testImplementation(testFixtures(project(":feature:booking:domain")))
    testImplementation(testFixtures(project(":feature:auth:domain")))
    testImplementation(project(":core:common"))
    testImplementation(libs.koin.test)
    testImplementation(libs.koin.test.junit4)
}
