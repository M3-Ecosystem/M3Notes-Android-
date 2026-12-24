plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.m3notes.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.m3notes.app"
        minSdk = 30
        targetSdk = 36
        // Version of the app as written in the release notes. CI adds its build number, so
        // every APK has its own increasing versionCode and a name like "0.5.3-b120".
        val baseVersion = "0.5.3"
        val buildNumber = System.getenv("BUILD_NUMBER")?.toIntOrNull()
        versionCode = buildNumber?.let { 1000 + it } ?: 16
        versionName = if (buildNumber != null) "$baseVersion-b$buildNumber" else baseVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // GitHub-ready: never commit the private debug keystore. If the original
    // .signing/debug.keystore is present locally, use it to keep the existing
    // update-compatible signature; otherwise fall back to Android's default debug key.
    //
    // Les mots de passe ne sont plus écrits en dur : une clé dont le mot de passe
    // de clé diffère de celui du keystore aurait échoué silencieusement à la
    // signature. Priorité :
    //   1. -PstorePassword=… / -PkeyPassword=… (ligne de commande)
    //   2. variables d'environnement STORE_PASSWORD / KEY_PASSWORD
    //   3. "android", convention de la clé de debug Android
    val projectDebugKeystore = rootProject.file(".signing/debug.keystore")

    fun secret(name: String, fallback: String): String {
        val env = name.uppercase().replace('-', '_')
        val value = (project.findProperty(name) as String?) ?: System.getenv(env)
        val used = if (value.isNullOrBlank()) fallback else value
        logger.lifecycle("[signing] $name <- ${if (value.isNullOrBlank()) "valeur par défaut" else "secret fourni"} (${used.length} caractères)")
        return used
    }

    signingConfigs {
        getByName("debug") {
            if (projectDebugKeystore.exists()) {
                storeFile = projectDebugKeystore
                storePassword = secret("storePassword", "android")
                keyAlias = secret("keyAlias", "androiddebugkey")
                keyPassword = secret("keyPassword", "android")
            }
        }
    }
    buildTypes {
        debug { signingConfig = signingConfigs.getByName("debug") }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // Non-debuggable fallback when R8 cannot run in a low-memory environment.
        // Still a test build, signed with the project debug key, not a Play release.
        create("evaluation") {
            initWith(getByName("release"))
            isDebuggable = false
            isJniDebuggable = false
            isMinifyEnabled = false
            isShrinkResources = false
            // Optional smaller evaluation APK for an ARM64 phone; default remains universal.
            if (project.findProperty("galaxyArm64") == "true") ndk.abiFilters.add("arm64-v8a")
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
        // Installable test build: release-style R8/resource shrinking, but the existing debug key
        // so users can update 0.1.x/0.2.0 without uninstalling. Not a Play Store release key.
        create("optimized") {
            initWith(getByName("release"))
            isDebuggable = false
            isJniDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = false }
    // Compressed DEX/native libraries keep the universal evaluation package manageable;
    // Android extracts the libraries at install time. No ABI is excluded.
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        jniLibs.useLegacyPackaging = true
        dex.useLegacyPackaging = true
    }
    testOptions { unitTests.all { it.maxHeapSize = "256m"; it.jvmArgs("-XX:ActiveProcessorCount=1") } }
}

dependencies {
    // Design System M3 (sous-module). Il apporte le thème, les tokens et les
    // composants partagés.
    //
    // Note Compose : le DS se construit sur compose-bom-alpha:2025.10.01, plus
    // récent que notre BOM stable. Gradle retient la version la plus haute, donc
    // tout le graphe Compose passera en alpha. C'est accepté ici : application
    // personnelle, jamais publiée, et le thème ReadYou du DS s'appuie sur les
    // API expressives expérimentales. Si une régression apparaît, forcer le
    // stable avec enforcedPlatform("androidx.compose:compose-bom:2025.10.00").
    implementation(project(":m3-design-system"))

    val composeBom = platform("androidx.compose:compose-bom:2025.10.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.navigation:navigation-compose:2.9.5")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("dev.chrisbanes.haze:haze:1.6.10")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation(platform("com.google.firebase:firebase-bom:34.5.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.android.gms:play-services-auth:21.4.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.20.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
