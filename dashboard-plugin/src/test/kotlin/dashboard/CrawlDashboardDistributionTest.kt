package dashboard

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * GBL-002-3 — the crawl ingests the runner's read-only distribution aggregate
 * (`campaign-analytics.json`) into `dashboard-data.json` for the Panorama.
 */
class CrawlDashboardDistributionTest {
    @TempDir
    lateinit var dir: Path

    @Test
    fun `crawl ingests the distribution aggregate`() {
        val analytics =
            dir.resolve("campaign-analytics.json").toFile().apply {
                writeText(
                    """
                    {
                      "total": 2,
                      "published": 1,
                      "degraded": 1,
                      "failed": 0,
                      "byPlatform": { "TIKTOK": 2 },
                      "byLanguage": { "en": 1, "fr": 1 },
                      "publications": [
                        { "campaignKey": "TIKTOK|fr|fr.mp4", "platform": "TIKTOK", "language": "fr", "videoFile": "fr.mp4", "status": "PUBLISHED", "publishId": "p-1" },
                        { "campaignKey": "TIKTOK|en|en.mp4", "platform": "TIKTOK", "language": "en", "videoFile": "en.mp4", "status": "DEGRADED", "publishId": "" }
                      ]
                    }
                    """.trimIndent(),
                )
            }
        val output = dir.resolve("out/dashboard-data.json").toFile()

        val project = ProjectBuilder.builder().withProjectDir(dir.toFile()).build()
        val task =
            project.tasks.register("crawl", dashboard.tasks.CrawlDashboardTask::class.java).get().apply {
                rootDir.set(dir.toFile())
                projectDir.set(dir.toFile())
                governanceFiles.from(emptyList<Any>())
                distributionAnalyticsFiles.from(listOf(analytics))
                dataFile.set(output)
            }

        task.crawl()

        val json = output.readText()
        assertThat(json).contains("\"distribution\"")
        assertThat(json).contains("\"published\" : 1")
        assertThat(json).contains("\"TIKTOK\" : 2")
        assertThat(json).contains("TIKTOK|fr|fr.mp4")
    }
}
