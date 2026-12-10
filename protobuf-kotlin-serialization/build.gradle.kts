import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
    id("com.google.devtools.ksp") // must be applied before io.kotest
    id("io.kotest")
}

kotlin {
    explicitApi()

    @OptIn(ExperimentalAbiValidation::class)
    abiValidation()

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_1_8)
        }
    }

    js {
        browser()
        nodejs()
    }

    sourceSets {
        commonMain {
            dependencies {
                api(project(":protobuf-kotlin-wire"))
                api(project(":protobuf-kotlin-schemadocument"))
                api("org.jetbrains.kotlinx:kotlinx-serialization-core:1.13.0")
            }
        }
        commonTest {
            dependencies {
                implementation(project(":protobuf-kotlin-protoscope"))
                implementation("io.kotest:kotest-framework-engine:6.2.7")
                implementation("com.willowtreeapps.assertk:assertk:0.28.1")
            }
        }
        jvmTest {
            dependencies {
                implementation("io.kotest:kotest-runner-junit5:6.2.7")
            }
        }
    }
}

tasks.named<Test>("jvmTest") {
    useJUnitPlatform()
}
