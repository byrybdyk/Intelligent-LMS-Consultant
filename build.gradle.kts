import org.gradle.testing.jacoco.tasks.JacocoReport

repositories {
    mavenCentral()
    maven {
        name = "tuneitNexus"
        url = uri("https://nexus.tune-it.ru/repository/tuneit-public-repo/")
    }
}

plugins {
    id ("jacoco")
    id ("org.sonarqube") version "4.4.0.3356"
}

sonar {
    properties {
        property("sonar.projectKey", "edu-platform_newdex_newdex-backend_4938b433-f475-45dc-874d-9263f70e7b0d")
        property("sonar.projectName", "newdex-backend")
        property("sonar.qualitygate.wait", true)
        property(
            "sonar.coverage.jacoco.xmlReportPaths",
            "build/reports/jacoco/test/jacocoTestReport.xml"
        )
    }
}

tasks.register<JacocoReport>("jacocoTestReport") {
    description = "Creates reports for jacoco"
    group = JavaBasePlugin.DOCUMENTATION_GROUP
    dependsOn(subprojects.map { it.tasks.matching { it.name == "jacocoTestReport" } })

    classDirectories.setFrom(files(subprojects.map { file("${it.buildDir}/classes/kotlin/main") }))
    sourceDirectories.setFrom(files(subprojects.map { file("${it.projectDir}/src/main/kotlin") }))
    executionData.setFrom(files(subprojects.map { file("${it.buildDir}/jacoco/test.exec") }))

    reports {
        xml.required.set(true)
    }
}

