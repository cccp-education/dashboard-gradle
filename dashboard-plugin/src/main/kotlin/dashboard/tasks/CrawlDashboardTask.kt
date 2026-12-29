package dashboard.tasks

import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import dashboard.CriticalPathRing
import dashboard.IndexCrawler
import dashboard.model.DistributionSummary
import dashboard.model.ReleaseIntegrityReader
import dashboard.model.SmokeReportReader
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.nio.file.Files

/**
 * Crawls the governance files of the workspace and writes the `dashboard-data.json`
 * pivot.
 *
 * [governanceFiles] is a filtered file collection (`INDEX.adoc`,
 * `SESSIONS_HISTORY.adoc` and the optional workspace `BACKLOG.adoc`) so build
 * outputs, caches and backups never invalidate the task.
 */
@CacheableTask
public abstract class CrawlDashboardTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val governanceFiles: ConfigurableFileCollection

    @get:Internal
    public abstract val rootDir: DirectoryProperty

    @get:Internal
    public abstract val projectDir: DirectoryProperty

    @get:Input
    @get:Optional
    public abstract val workspaceBacklogPath: Property<String>

    @get:Input
    @get:Optional
    public abstract val criticalPath: ListProperty<CriticalPathRing>

    /**
     * GBL-002-3 — optional `campaign-analytics.json` produced by the runner.
     * `@InputFiles` (empty is valid): the dashboard only displays the aggregate.
     */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val distributionAnalyticsFiles: ConfigurableFileCollection

    /**
     * GBL-019 US-5 — deliverable smoke reports (any borough build/smoke/report.json).
     * Optional: an empty tree simply omits the smoke card.
     */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val smokeFiles: ConfigurableFileCollection

    /**
     * GBL-033 — workspace-bom release integrity evidence files (train lock,
     * provenance lock, optional propagation/CVE/checksum/SBOM). Empty tree
     * simply omits the release integrity card.
     */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val releaseIntegrityFiles: ConfigurableFileCollection

    @get:OutputFile
    public abstract val dataFile: RegularFileProperty

    @TaskAction
    public fun crawl() {
        val root = rootDir.get().asFile.toPath()
        val projectRoot = projectDir.get().asFile.toPath()
        val backlog =
            workspaceBacklogPath
                .orNull
                ?.takeIf { it.isNotBlank() }
                ?.let { projectRoot.resolve(it) }
                ?.takeIf { Files.isRegularFile(it) }
        val mapper =
            jacksonObjectMapper().apply {
                enable(SerializationFeature.INDENT_OUTPUT)
            }
        val distribution =
            distributionAnalyticsFiles.files
                .firstOrNull { it.isFile }
                ?.let { file ->
                    try {
                        mapper.readValue(file, DistributionSummary::class.java)
                    } catch (e: Exception) {
                        logger.warn("Ignoring unreadable distribution analytics {}: {}", file.name, e.message)
                        null
                    }
                }
        val smokes =
            smokeFiles.files
                .filter { it.isFile }
                .mapNotNull { file ->
                    SmokeReportReader.read(file.readText())?.let { summary ->
                        // A report written before GBL-019 US-5 has no `plugin`:
                        // fall back to the repository segment of the path.
                        if (summary.plugin.isNotBlank()) {
                            summary
                        } else {
                            summary.copy(plugin = pluginFromPath(file))
                        }
                    }
                }.distinctBy { "${it.plugin}|${it.artifact}" }
                .sortedWith(compareBy({ it.verdict != "PASS" }, { it.plugin }, { it.artifact }))
        val releaseIntegrity = ReleaseIntegrityReader.read(releaseIntegrityFiles.files)
        val startedAt = System.nanoTime()
        val data =
            IndexCrawler()
                .crawlDirectory(root, backlog)
                .copy(
                    criticalPath = criticalPath.getOrElse(emptyList()),
                    distribution = distribution,
                    smokes = smokes,
                    releaseIntegrity = releaseIntegrity,
                )
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000

        val output = dataFile.get().asFile
        output.parentFile?.mkdirs()
        mapper.writeValue(output, data)
        logger.lifecycle(
            "Dashboard data written to $output (${data.boroughs.size} boroughs, ${data.epics.size} epics, " +
                "${data.sessions.size} sessions, ${data.progress.percent}% / " +
                "${data.progress.donePoints}/${data.progress.totalPoints} pts, " +
                "${data.smokes.size} smoke report(s), " +
                "release integrity ${data.releaseIntegrity?.verdict ?: "ABSENT"}) in ${elapsedMs}ms",
        )
    }

    private fun pluginFromPath(file: java.io.File): String =
        file.absolutePath
            .split(java.io.File.separatorChar)
            .firstOrNull { it.endsWith("-gradle") }
            .orEmpty()
}
