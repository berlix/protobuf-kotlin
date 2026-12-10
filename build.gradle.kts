import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinMultiplatform
import com.vanniktech.maven.publish.MavenPublishBaseExtension
import com.vanniktech.maven.publish.SourcesJar
import java.time.format.DateTimeFormatter
import java.time.Instant
import java.time.ZoneId

plugins {
    kotlin("multiplatform") version "2.5.0" apply false
    kotlin("plugin.serialization") version "2.5.0" apply false
    id("com.google.devtools.ksp") version "2.3.15" apply false
    id("io.kotest") version "6.2.7" apply false
    id("com.vanniktech.maven.publish") version "0.37.0" apply false
    id("io.gitlab.arturbosch.detekt") version "1.23.8"
    id("com.palantir.git-version") version "5.2.0"
    id("org.jetbrains.dokka") version "2.3.1"
}

dependencies {
    subprojects.forEach { dokka(project(it.path)) }
}

buildscript {
    repositories {
        google()
        mavenCentral()
    }
}

@Suppress("UNCHECKED_CAST")
val versionDetails = extra["versionDetails"] as groovy.lang.Closure<com.palantir.gradle.gitversion.VersionDetails>

fun version(): String = versionDetails().run {
    if (commitDistance == 0 && isCleanTag && lastTag.matches(Regex("""\d+\.\d+\.\d+""")))
        version
    else (
            System.getenv("GITHUB_RUN_NUMBER")?.let { "ci-${branchName}-$it-${gitHash}" }
                ?: "dev-${branchName}-${
                    DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZoneId.of("UTC")).format(Instant.now())
                }-${gitHash}"
            )
}

allprojects {
    repositories {
        mavenCentral()
        google()
    }

    group = "pro.felixo"
    version = version()

    apply(plugin = "io.gitlab.arturbosch.detekt")

    detekt {
        source.setFrom(
            "src/commonMain/kotlin",
            "src/commonTest/kotlin",
            "src/jvmMain/kotlin",
            "src/jvmTest/kotlin",
            "src/jsMain/kotlin",
            "src/jsTest/kotlin"
        )
        buildUponDefaultConfig = true
        config.setFrom(files("$rootDir/config/detekt/config.yml"))
    }
}

subprojects {
    apply(plugin = "org.jetbrains.dokka")
    apply(plugin = "com.vanniktech.maven.publish")

    // Credentials and signing key are read from Gradle properties, e.g. set as environment variables:
    // ORG_GRADLE_PROJECT_mavenCentralUsername, ORG_GRADLE_PROJECT_mavenCentralPassword (Central Portal user token),
    // ORG_GRADLE_PROJECT_signingInMemoryKey, ORG_GRADLE_PROJECT_signingInMemoryKeyPassword (ASCII-armored PGP key).
    extensions.configure<MavenPublishBaseExtension> {
        plugins.withId("org.jetbrains.kotlin.multiplatform") {
            configure(
                KotlinMultiplatform(
                    javadocJar = JavadocJar.Dokka("dokkaGeneratePublicationHtml"),
                    sourcesJar = SourcesJar.Sources(),
                )
            )
        }
        publishToMavenCentral()
        if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()

        pom {
            name.set(this@subprojects.name)
            description.set("Protocol Buffers 3 support for Kotlin Multiplatform")
            url.set("https://github.com/berlix/protobuf-kotlin")
            licenses {
                license {
                    name.set("MIT License")
                    url.set("https://opensource.org/license/mit/")
                }
            }
            developers {
                developer {
                    id.set("berlix")
                    name.set("Felix Engelhardt")
                    email.set("pub@felix-engelhardt.de")
                }
            }
            scm {
                connection.set("scm:git:git://github.com/berlix/protobuf-kotlin.git")
                developerConnection.set("scm:git:git@github.com:berlix/protobuf-kotlin.git")
                url.set("https://github.com/berlix/protobuf-kotlin")
            }
        }
    }
}
