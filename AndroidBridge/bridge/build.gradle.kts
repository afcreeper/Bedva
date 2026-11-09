plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

val godotVersion: String = providers.gradleProperty("godotVersion")
    .orElse("4.7.0.stable")
    .get()

android {
    namespace = "com.afcreeper.cbloader.bridge"
    compileSdk = 35

    defaultConfig {
        minSdk = 23
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // Align this with the Godot version used by the Android export templates.
    implementation("org.godotengine:godot:${godotVersion}")
    implementation("androidx.core:core:1.13.1")
}
