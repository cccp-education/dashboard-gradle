package dashboard

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/** GBL-033 — the crawl ingests the workspace-bom release integrity evidence. */
class CrawlDashboardReleaseIntegrityTest {
    @TempDir
    lateinit var dir: Path

    @Test
    fun `crawl ingests the release integrity evidence`() {
        val lock =
            dir.resolve("bom/release/release.lock.yml").toFile().apply {
                parentFile.mkdirs()
                writeText(
                    """
                    version: 1
                    train: 0.0.271
                    artifacts:
                      conventions-plugin:
                        layer: N0
                        tag: v0.0.59
                        ref: abc
                    """.trimIndent(),
                )
            }
        val sources =
            dir.resolve("bom/sources.lock.yml").toFile().apply {
                writeText("version: 1\nartifacts:\n  conventions-plugin:\n    ref: abc\n")
            }
        val propagation =
            dir.resolve("bom/build/workspace/propagation.json").toFile().apply {
                parentFile.mkdirs()
                writeText("""{ "artifacts": [ { "alias": "conventions-plugin", "status": 200 } ] }""")
            }
        val sbom =
            dir.resolve("bom/build/workspace/sbom/conventions-plugin.cdx.json").toFile().apply {
                parentFile.mkdirs()
                writeText("{}")
            }
        val output = dir.resolve("out/dashboard-data.json").toFile()

        val project = ProjectBuilder.builder().withProjectDir(dir.toFile()).build()
        val task =
            project.tasks.register("crawl", dashboard.tasks.CrawlDashboardTask::class.java).get().apply {
                rootDir.set(dir.toFile())
                projectDir.set(dir.toFile())
                governanceFiles.from(emptyList<Any>())
                distributionAnalyticsFiles.from(emptyList<Any>())
                smokeFiles.from(emptyList<Any>())
                releaseIntegrityFiles.from(listOf(lock, sources, propagation, sbom))
                dataFile.set(output)
            }

        task.crawl()

        val json = output.readText()
        assertThat(json).contains("\"releaseIntegrity\"")
        assertThat(json).contains("\"train\" : \"0.0.271\"")
        assertThat(json).contains("\"verdict\" : \"GREEN\"")
    }

    @Test
    fun `crawl omits release integrity without a train lock`() {
        val output = dir.resolve("out/dashboard-data.json").toFile()
        val project = ProjectBuilder.builder().withProjectDir(dir.toFile()).build()
        val task =
            project.tasks.register("crawl", dashboard.tasks.CrawlDashboardTask::class.java).get().apply {
                rootDir.set(dir.toFile())
                projectDir.set(dir.toFile())
                governanceFiles.from(emptyList<Any>())
                distributionAnalyticsFiles.from(emptyList<Any>())
                smokeFiles.from(emptyList<Any>())
                releaseIntegrityFiles.from(emptyList<Any>())
                dataFile.set(output)
            }

        task.crawl()

        assertThat(output.readText()).contains("\"releaseIntegrity\" : null")
    }
}
