plugins {
    id("org.jetbrains.kotlin.jvm") version "2.0.0"
    id("org.jetbrains.intellij.platform") version "2.3.0"
}

group = "ai.documentationfirst"
version = "1.0.3"

kotlin {
    jvmToolchain(17)
}

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    implementation("com.networknt:json-schema-validator:1.5.6")
    implementation("org.snakeyaml:snakeyaml-engine:2.9")
    intellijPlatform {
        intellijIdeaCommunity("2024.3")
        pluginVerifier()
        zipSigner()
    }
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("io.mockk:mockk:1.13.10")
}

intellijPlatform {
    buildSearchableOptions = false
    pluginConfiguration {
        name = "Documentation First - DDD2"
        version = "1.0.3"
        description = """
            Make your documentation a superpower contextual memory for your AI agent.
            Documentation-Driven Development v2 for agentic AI: auto-detects .ai_context/,
            scaffolds templates per stack, and provides a DDD tool window
            to manage all your context files.
        """.trimIndent()

        ideaVersion {
            sinceBuild = "243"
            untilBuild = provider { null }
        }

        vendor {
            name = "Documentation First"
            url = "https://documentationfirst.ai"
            email = "contact@documentationfirst.ai"
        }
    }

    pluginVerification {
        ides {
            ide("IC", "2024.3")
        }
    }

    signing {
        certificateChain = providers.environmentVariable("CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("PRIVATE_KEY")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }

    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
    }
}

tasks.test {
    useJUnitPlatform()
}

