import java.util.Properties

plugins {
    id("com.android.application")
    id("kotlin-android")
    // The Flutter Gradle Plugin must be applied after the Android and Kotlin Gradle plugins.
    id("dev.flutter.flutter-gradle-plugin")
}

// Release signing: the same keystore.properties and key as the Kotlin app, kept outside git at
// the repo root. Without it, release falls back to the debug key (can't update the store app).
val repoRoot = rootProject.projectDir.resolve("../..").canonicalFile
val keystoreProps = Properties().apply {
    val f = repoRoot.resolve("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
// storeFile was written relative to the Kotlin app module (app/); accept repo-root paths too.
fun keystoreFile(path: String) =
    listOf(repoRoot.resolve(path), repoRoot.resolve("app").resolve(path)).firstOrNull { it.exists() }
        ?: repoRoot.resolve(path)

android {
    namespace = "com.mecut.jejak"
    compileSdk = flutter.compileSdkVersion
    ndkVersion = flutter.ndkVersion

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = JavaVersion.VERSION_17.toString()
    }

    defaultConfig {
        // Same id as the Kotlin app, so release 1.0 installs as an update and keeps its data.
        applicationId = "com.mecut.track"
        minSdk = 26 // same as the Kotlin app; adaptive icon only
        targetSdk = flutter.targetSdkVersion
        versionCode = flutter.versionCode
        versionName = flutter.versionName
        manifestPlaceholders["appLabel"] = "Jejak"
    }

    signingConfigs {
        if (keystoreProps.isNotEmpty()) create("release") {
            storeFile = keystoreFile(keystoreProps.getProperty("storeFile"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            // Debug is signed with another key, so it can't replace the real app: install it
            // next to it under its own id and name.
            applicationIdSuffix = ".flutter"
            manifestPlaceholders["appLabel"] = "Jejak Dev"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
}

flutter {
    source = "../.."
}

// Native recorder (stage 3): same libraries and versions as the Kotlin app.
dependencies {
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.lifecycle:lifecycle-service:2.9.4")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
