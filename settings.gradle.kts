rootProject.name = "newdex"

include("lib:newdex-block-plugin-engine")
include("lib:newdex-block-plugin-sdk")
include("lib:newdex-block-plugin-sandbox")
include("lib:newdex-block-problem")
include("lib:newdex-block-test")
include("lib:newdex-block-test-sdk")
include("lib:newdex-block-test-task-generator-example")
include("lib:newdex-block-html")
include("lib:newdex-block-lti")
include("lib:newdex-block-pdf")

include("lib:csv-data-tools")

include("lib:services-common")
include("lib:external-grading-integration-sdk")
include("lib:test-grading-integration")

include("lib:contract:common")
include("lib:contract:grading")
include("lib:contract:course")
include("lib:contract:lm")
include("lib:contract:nbp")
include("lib:contract:gateway")
include("lib:contract:conference")
include("lib:contract:notification")
include("lib:contract:notification-broker")
include("lib:contract:scheduler")
include("lib:contract:keycloak-users-sidecar")
include("lib:contract:file")

include("lib:lti-consumer")

include("services:nbp-service")
include("services:file-service")
include("services:course-service")
include("services:api-gateway-service")
include("services:grading-service")
include("services:lm-service")
include("services:conference-service")
include("services:notification-service")
include("services:semantic-search-adapter")

// auxiliary
include("services:notification-broker")
include("services:scheduler")
include("services:keycloak-users-sidecar")

pluginManagement {
    val kotlinVersion: String by settings
    val springBootVersion: String by settings

    repositories {
        gradlePluginPortal()
    }

    resolutionStrategy {
        eachPlugin {
            when (requested.id.id) {
                "org.jetbrains.kotlin.jvm" -> useVersion(kotlinVersion)
                "org.jetbrains.kotlin.plugin.spring" -> useVersion(kotlinVersion)
                "org.jetbrains.kotlin.plugin.jpa" -> useVersion(kotlinVersion)
                "org.jetbrains.kotlin.plugin.allopen" -> useVersion(kotlinVersion)
                "org.jetbrains.kotlin.plugin.noarg" -> useVersion(kotlinVersion)
                "org.jetbrains.kotlin.kapt" -> useVersion(kotlinVersion)

                "org.springframework.boot" -> useVersion(springBootVersion)
                "io.spring.dependency-management" -> useVersion("1.0.14.RELEASE")
            }
        }
    }
    plugins {
        kotlin("jvm") version "2.3.20"
    }
}

buildCache {
    local {
        directory = File(rootDir, ".gradle/caches")
    }
}
