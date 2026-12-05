plugins {
    id("java") version "1.9.25" apply false
}

allprojects {
    group = "dev.bedva"
    version = "0.1.0-SNAPSHOT"

    repositories {
        mavenCentral()
        maven("https://maven.minecraftforge.net/")
    }
}
