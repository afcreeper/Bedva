plugins {
    java
}

dependencies {
    implementation(project(":bedva-api"))
    implementation("com.google.code.gson:gson:2.11.0")

    // GraalJS Community Edition, embedded through the Polyglot API.
    implementation("org.graalvm.polyglot:polyglot:25.3.4.1")
    implementation("org.graalvm.polyglot:js-community:25.3.4.1")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
}
