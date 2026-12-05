plugins {
    java
}

description = "Java 8-bytecode BEDVA bootstrap for the Minecraft 1.16.5 launch smoke test"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(8)
}

tasks.jar {
    archiveBaseName.set("bedva-loader")
    manifest {
        attributes["Main-Class"] = "dev.bedva.loader.BedvaBootstrap"
        attributes["Implementation-Title"] = "BEDVA Loader Bootstrap"
        attributes["Implementation-Version"] = project.version.toString()
    }
}
