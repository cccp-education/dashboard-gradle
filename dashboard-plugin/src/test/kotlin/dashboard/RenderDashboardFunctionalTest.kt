package dashboard

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class RenderDashboardFunctionalTest {
    @TempDir
    lateinit var testDir: Path

    @Test
    fun `renderDashboard renders a pre-crawled pivot without crawling the workspace`() {
        writePluginProject()
        val foundryDir = testDir.resolve("foundry")
        Files.createDirectories(foundryDir.resolve("dashboard"))
        Files.writeString(
            foundryDir.resolve("dashboard/INDEX.adoc"),
            """
            |===
            | Borough | Project | DAG | Role in MVP0 | Session
            | Dashboard | dashboard-gradle | N3 | Vision | S004
            |===
            |===
            | EPIC | Sujet | Pts | Priorite | Statut
            | DSH-0 | Bootstrap | 3 | P0 | ✅ S000
            |===
            """.trimIndent(),
        )

        GradleRunner
            .create()
            .withProjectDir(testDir.toFile())
            .withArguments("crawlDashboard", "--stacktrace")
            .withPluginClasspath()
            .build()

        val pivot = testDir.resolve("build/dashboard-data/dashboard-data.json")
        assertThat(pivot).exists()

        val result =
            GradleRunner
                .create()
                .withProjectDir(testDir.toFile())
                .withArguments("renderDashboard", "-Pdashboard.dataFile=${pivot.toAbsolutePath()}", "--stacktrace")
                .withPluginClasspath()
                .build()

        assertThat(result.output).contains("Dashboard site generated")
        assertThat(testDir.resolve("build/dashboard/index.html")).exists()
        assertThat(testDir.resolve("build/dashboard/borough-dashboard.html")).exists()
        assertThat(testDir.resolve("build/dashboard/styles.css")).exists()
        assertThat(testDir.resolve("build/dashboard/dashboard.js")).exists()
    }

    private fun writePluginProject() {
        Files.writeString(testDir.resolve("settings.gradle.kts"), "rootProject.name = \"test-dashboard-render\"")
        Files.writeString(
            testDir.resolve("build.gradle.kts"),
            """
            plugins {
                id("education.cccp.dashboard")
            }
            dashboard {
                configPath = "foundry"
                outputDir = "build/dashboard"
            }
            """.trimIndent(),
        )
    }
}
