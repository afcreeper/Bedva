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

 
// Stage the generated Godot Android plugin AARs into the launcher's v2 addon.
tasks.register<Copy>("stageDebugAar") {
    dependsOn("assembleDebug")
    from(layout.buildDirectory.file("outputs/aar/bridge-debug.aar"))
    into(rootProject.file("../Launcher/addons/cbloader_bridge/bin/debug"))
    rename { "CBLoaderBridge.aar" }
}

tasks.register<Copy>("stageReleaseAar") {
    dependsOn("assembleRelease")
    from(layout.buildDirectory.file("outputs/aar/bridge-release.aar"))
    into(rootProject.file("../Launcher/addons/cbloader_bridge/bin/release"))
    rename { "CBLoaderBridge.aar" }
}
