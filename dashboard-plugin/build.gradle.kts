import build.workspace.WorkspaceCatalogCoordinates

plugins {
    alias(libs.plugins.publish)
    id("education.cccp.build.gradle-plugin")
    id("education.cccp.build.publishing")
    id("education.cccp.build.lint")
    id("education.cccp.build.cucumber")
    // CNV-21-4 — frozen quality policy (warnings-as-errors, explicit API, ABI, locking).
    id("education.cccp.build.quality")
    // CNV-HYG-3 — engineering hygiene convention resolved from the conventions
    // source tree (see `settings.gradle.kts` source substitution).
    id("education.cccp.build.hygiene")
}

// CNV-HYG-3 — `dashboard-plugin/` is the Gradle build directory while the git
// repository root holds `.github/` and `CHANGELOG.md`.
hygieneConventions {
    actionsPinned {
        enabled = true
        rootDir = rootProject.projectDir.parentFile
    }
    changelog {
        enabled = true
        file = "../CHANGELOG.md"
    }
    evals {
        enabled = true
    }
}

group = "education.cccp"
version =
    providers
        .gradleProperty("version")
        .orElse(ws.versions.dashboard.plugin)
        .get()

// PINS-BOM-5 — channel-aware workspace-bom platform derived from the `ws` catalogue.
val workspaceBomVersion: String =
    ws.versions.workspace.bom
        .get()
val workspaceBomPlatform: String =
    WorkspaceCatalogCoordinates.workspaceBomNotation(
        providers.gradleProperty("channel").getOrElse("central"),
        workspaceBomVersion,
    )

dependencies {
    compileOnly(platform(workspaceBomPlatform))
    testImplementation(platform(workspaceBomPlatform))

    implementation(kotlin("stdlib-jdk8"))
    api(libs.bundles.jackson)
    api(libs.thymeleaf)

    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.slf4j.api)
    testRuntimeOnly(libs.logback.classic)
    testImplementation(libs.assertj)
    testImplementation(gradleTestKit())
    testImplementation(libs.bundles.cucumber)
}

// ── Phase 0 prototype (DSH-BOUNDARY-0P) — NEVER published ────
// `src/main/resources/prototype/` is a throwaway design artefact.
// It must not be packaged into the jar nor shipped to Maven Central.
tasks.processResources {
    exclude("prototype/**")
}

// Dashboard-specific: keep the unit-test task cacheable.
tasks.named<Test>("test") {
    outputs.cacheIf { true }
    // Gradle ProjectBuilder needs reflective access to java.lang on JDK 25.
    jvmArgs(
        "--add-opens=java.base/java.lang=ALL-UNNAMED",
        "--add-opens=java.base/java.util=ALL-UNNAMED",
    )
}

// ── Cucumber (convention `cucumber`) ────────────────────────
// The features live in `src/test/features` (not the convention default).
cucumberConventions {
    featuresDir = "src/test/features"
}

gradlePlugin {
    plugins {
        create("dashboard") {
            id = "education.cccp.dashboard"
            implementationClass = "dashboard.DashboardPlugin"
            displayName = "Dashboard Plugin"
            description = "Gradle plugin for workspace vision and progress dashboard."
            tags.set(listOf("dashboard", "workspace", "visualization", "jbake", "thymeleaf"))
        }
    }
    website = "https://github.com/cccp-education/dashboard-gradle"
    vcsUrl = "https://github.com/cccp-education/dashboard-gradle.git"
}

val relocationGroup = project.findProperty("relocationGroup")?.toString()

publishingConventions {
    pomName = gradlePlugin.plugins.getByName("dashboard").displayName
    pomDescription = gradlePlugin.plugins.getByName("dashboard").description
    // Keep the historical developer email of this borough.
    developerEmail = "cccp.edu@gmail.com"
    if (relocationGroup != null) {
        relocationGroupId = relocationGroup
        relocationArtifactId = project.name
    }
}
