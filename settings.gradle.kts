pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.minecraftforge.net/")
    }
}

rootProject.name = "Bedva"

include("bedva-api")
include("bedva-core")
include("bedva-loader")
include("bedva-forge")
