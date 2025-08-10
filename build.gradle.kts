import java.util.*
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.intelliJPlugin)
}

group = "dev.sebastiano.rebaser"

version = "1.0.0"

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

dependencies {
    intellijPlatform {
        intellijIdeaCommunity("2025.2")

        pluginVerifier()
        zipSigner()

        bundledPlugin("Git4Idea")

        // Add dependency on Compose and Jewel modules
        bundledModule("intellij.platform.jewel.foundation")
        bundledModule("intellij.platform.jewel.ui")
        bundledModule("intellij.platform.jewel.ideLafBridge")
        bundledModule("intellij.libraries.compose.foundation.desktop")
        bundledModule("intellij.libraries.skiko")
    }
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion { sinceBuild = "252" }

        changeNotes =
            """
            |Initial version
            """
                .trimMargin()
    }

    pluginVerification { ides { recommended() } }

    signing {
        fun signingProperties() =
            Properties().apply { load(rootProject.file("signing.properties").inputStream()) }

        certificateChainFile = rootProject.file("chain.crt")
        privateKeyFile = rootProject.file("private.pem")
        password =
            System.getenv("REBASER_CERT_PASSWORD").takeIf { !it.isNullOrBlank() }
                ?: signingProperties().getProperty("password")
    }
}

tasks {
    // Set the JVM compatibility versions
    withType<JavaCompile> {
        sourceCompatibility = "21"
        targetCompatibility = "21"
    }

    named<Wrapper>("wrapper") {
        gradleVersion = project.property("gradleVersion") as String?
        distributionType = Wrapper.DistributionType.ALL
    }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_21) } }
