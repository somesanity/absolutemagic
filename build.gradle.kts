plugins {
    `maven-publish`
    id("hytale-mod") version "0.+"
}

group = "com.somesanity"
version = "0.1.0"
val javaVersion = 25

repositories {
    mavenCentral()
    maven("https://maven.hytale-modding.info/releases") {
        name = "HytaleModdingReleases"
    }
}

dependencies {
    compileOnly(files("libs/hytale-server-stripped.jar"))

    compileOnly(libs.jetbrains.annotations)
    compileOnly(libs.jspecify)

    compileOnly("com.github.stephenc.jcip:jcip-annotations:1.0-1")
    compileOnly("com.google.code.findbugs:jsr305:3.0.2")
    compileOnly("com.google.errorprone:error_prone_annotations:2.41.0")
    compileOnly("org.checkerframework:checker-compat-qual:2.5.6")

    compileOnly("com.google.code.gson:gson:2.13.1")
    compileOnly("com.nimbusds:nimbus-jose-jwt:10.6")
    compileOnly("it.unimi.dsi:fastutil:8.5.13")
    compileOnly("org.mongodb:bson:5.3.0")
    compileOnly("com.google.crypto.tink:tink:1.20.0")

    val nettyVersion = "4.2.9.Final"
    val nettyModules = listOf(
        "buffer", "codec", "codec-base", "codec-classes-quic", "codec-compression",
        "codec-http", "codec-http3", "codec-marshalling", "codec-native-quic",
        "codec-protobuf", "common", "handler", "resolver", "transport",
        "transport-classes-epoll", "transport-classes-kqueue", "transport-native-epoll",
        "transport-native-kqueue", "transport-native-unix-common"
    )
    nettyModules.forEach { module ->
        compileOnly("io.netty:netty-$module:$nettyVersion")
    }

    val jlineVersion = "3.30.6"
    val jlineModules = listOf(
        "jansi-core", "jline", "jline-builtins", "jline-native", "jline-reader",
        "jline-remote-ssh", "jline-remote-telnet", "jline-style", "jline-terminal",
        "jline-terminal-ffm", "jline-terminal-jansi", "jline-terminal-jna", "jline-terminal-jni"
    )
    jlineModules.forEach { module ->
        compileOnly("org.jline:$module:$jlineVersion")
    }
    compileOnly("org.fusesource.jansi:jansi:2.4.2")

    compileOnly("com.google.flogger:flogger:0.9")
    compileOnly("com.google.flogger:flogger-system-backend:0.9")
    compileOnly("io.sentry:sentry:8.29.0")

    compileOnly("net.sf.jopt-simple:jopt-simple:5.0.4")
    compileOnly("org.jctools:jctools-core:4.0.5")
    compileOnly("org.bouncycastle:bcprov-jdk18on:1.78.1")
    compileOnly("org.bouncycastle:bcpkix-jdk18on:1.78.1")
    compileOnly("ch.randelshofer:fastdoubleparser:1.0.0")
    compileOnly("com.github.luben:zstd-jni:1.5.7-4")
    compileOnly("org.rocksdb:rocksdbjni:10.4.2")

    testImplementation("junit:junit:3.8.1")
}

hytale {
    // uncomment if you want to add the Assets.zip file to your external libraries;
    // ⚠️ CAUTION, this file is very big and might make your IDE unresponsive for some time!
    //
    // addAssetsDependency = true

    // uncomment if you want to develop your mod against the pre-release version of the game.
    //
    // updateChannel = "pre-release"
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(javaVersion)
    }

    withSourcesJar()
}

tasks.named<ProcessResources>("processResources") {
    var replaceProperties = mapOf(
        "plugin_group" to findProperty("plugin_group"),
        "plugin_maven_group" to project.group,
        "plugin_name" to project.name,
        "plugin_version" to project.version,
        "server_version" to findProperty("server_version"),

        "plugin_description" to findProperty("plugin_description"),
        "plugin_website" to findProperty("plugin_website"),

        "plugin_main_entrypoint" to findProperty("plugin_main_entrypoint"),
        "plugin_author" to findProperty("plugin_author")
    )

    filesMatching("manifest.json") {
        expand(replaceProperties)
    }

    inputs.properties(replaceProperties)
}

tasks.withType<Jar> {
    manifest {
        attributes["Specification-Title"] = rootProject.name
        attributes["Specification-Version"] = version
        attributes["Implementation-Title"] = project.name
        attributes["Implementation-Version"] =
            providers.environmentVariable("COMMIT_SHA_SHORT")
                .map { "${version}-${it}" }
                .getOrElse(version.toString())
    }
}

publishing {
    repositories {
        // This is where you put repositories that you want to publish to.
        // Do NOT put repositories for your dependencies here.
    }

    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }
}

// IDEA no longer automatically downloads sources/javadoc jars for dependencies, so we need to explicitly enable the behavior.
idea {
    module {
        isDownloadSources = true
        isDownloadJavadoc = true
    }
}

val syncAssets = tasks.register<Copy>("syncAssets") {
    group = "hytale"
    description = "Automatically syncs assets from Build back to Source after server stops."

    // Take from the temporary build folder (Where the game saved changes)
    from(layout.buildDirectory.dir("resources/main"))

    // Copy into your actual project source (Where your code lives)
    into("src/main/resources")

    // IMPORTANT: Protect the manifest template from being overwritten
    exclude("manifest.json")

    // If a file exists, overwrite it with the new version from the game
    duplicatesStrategy = DuplicatesStrategy.INCLUDE

    doLast {
        println("✅ Assets successfully synced from Game to Source Code!")
    }
}

afterEvaluate {
    // Now Gradle will find it, because the plugin has finished working
    val targetTask = tasks.findByName("runServer") ?: tasks.findByName("server")

    if (targetTask != null) {
        targetTask.finalizedBy(syncAssets)
        logger.lifecycle("✅ specific task '${targetTask.name}' hooked for auto-sync.")
    } else {
        logger.warn("⚠️ Could not find 'runServer' or 'server' task to hook auto-sync into.")
    }
}
