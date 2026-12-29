package dashboard

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/** GBL-019 US-5 — the crawl ingests the borough smoke reports into the pivot. */
class CrawlDashboardSmokeTest {
    @TempDir
    lateinit var dir: Path

    @Test
    fun `crawl ingests the smoke verdicts`() {
        val pass =
            dir.resolve("document/build/smoke/report.json").toFile().apply {
                parentFile.mkdirs()
                writeText(
                    """
                    {
                      "artifact": "pdf",
                      "verdict": "PASS",
                      "durationMs": 42,
                      "versions": { "plugin": "document", "pluginVersion": "0.0.47", "lockSha": "abc123" },
                      "checks": [ { "id": "pdf-pages", "passed": true, "detail": "pages=3" } ]
                    }
                    """.trimIndent(),
                )
            }
        val fail =
            dir.resolve("capsule/build/smoke/report.json").toFile().apply {
                parentFile.mkdirs()
                writeText(
                    """
                    { "artifact": "mp4", "verdict": "FAIL", "versions": { "plugin": "capsule" },
                      "checks": [ { "id": "duration", "passed": false, "detail": "1s" } ] }
                    """.trimIndent(),
                )
            }
        val broken =
            dir.resolve("stale/build/smoke/report.json").toFile().apply {
                parentFile.mkdirs()
                writeText("{ not-json")
            }
        val output = dir.resolve("out/dashboard-data.json").toFile()

        val project = ProjectBuilder.builder().withProjectDir(dir.toFile()).build()
        val task =
            project.tasks.register("crawl", dashboard.tasks.CrawlDashboardTask::class.java).get().apply {
                rootDir.set(dir.toFile())
                projectDir.set(dir.toFile())
                governanceFiles.from(emptyList<Any>())
                distributionAnalyticsFiles.from(emptyList<Any>())
                smokeFiles.from(listOf(pass, fail, broken))
                dataFile.set(output)
            }

        task.crawl()

        val json = output.readText()
        assertThat(json).contains("\"smokes\"")
        assertThat(json).contains("\"artifact\" : \"pdf\"")
        assertThat(json).contains("\"verdict\" : \"PASS\"")
        assertThat(json).contains("\"lockSha\" : \"abc123\"")
        assertThat(json).contains("\"verdict\" : \"FAIL\"")
    }
}
