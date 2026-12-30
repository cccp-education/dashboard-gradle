package dashboard

import dashboard.publish.PublishDashboardTask
import dashboard.serve.ServeDashboardTask
import dashboard.tasks.CrawlDashboardTask
import dashboard.tasks.GenerateDashboardTask
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Gradle plugin entry point for the workspace dashboard.
 *
 * Registers four tasks:
 * - `crawlDashboard`: scans the workspace governance files and writes the JSON pivot
 * - `generateDashboard`: renders the static Panorama + borough sheets from the pivot
 * - `publishDashboardSite`: copies the generated site to the configured publish directory
 * - `serve`: serves the generated site locally (loopback only) until interrupted
 */
public class DashboardPlugin : Plugin<Project> {
    public override fun apply(project: Project) {
        val extension = project.extensions.create("dashboard", DashboardExtension::class.java)

        extension.serveHost.convention(
            project.providers.gradleProperty("dashboard.serveHost").orElse("localhost"),
        )
        extension.servePort.convention(
            project.providers
                .gradleProperty("dashboard.servePort")
                .map { it.trim().toInt() }
                .orElse(8820),
        )

        val outputDirProvider =
            extension.outputDir.map { path -> project.layout.projectDirectory.dir(path) }

        val crawl =
            project.tasks.register("crawlDashboard", CrawlDashboardTask::class.java) { task ->
                task.group = DashboardConstants.DASHBOARD_GROUP
                task.description = "Crawls the workspace governance files and writes the JSON pivot."
                task.rootDir.set(extension.configPath.map { path -> project.layout.projectDirectory.dir(path) })
                task.projectDir.set(project.layout.projectDirectory)
                task.workspaceBacklogPath.set(extension.workspaceBacklog)
                task.criticalPath.set(extension.criticalPath)
                // GBL-002-3 — optional distribution aggregate (empty when blank).
                task.distributionAnalyticsFiles.from(
                    extension.distributionAnalytics.map { path ->
                        if (path.isBlank()) {
                            emptyList()
                        } else {
                            listOf(project.layout.projectDirectory.file(path))
                        }
                    },
                )
                // GBL-019 US-5 — deliverable smoke reports of the whole workspace.
                task.smokeFiles.from(
                    project.provider {
                        project.fileTree(project.layout.projectDirectory.dir(extension.configPath.get())) { tree ->
                            tree.include("**/build/smoke/report.json")
                        }
                    },
                )
                // GBL-033 — workspace-bom release integrity authority files.
                task.releaseIntegrityFiles.from(
                    project.provider {
                        val explicit =
                            extension.workspaceBomDir
                                .get()
                                .takeIf { it.isNotBlank() }
                                ?.let { path ->
                                    project.layout.projectDirectory
                                        .dir(path)
                                        .asFile
                                }
                        val bomDir =
                            explicit
                                ?: project.layout.projectDirectory
                                    .dir(extension.configPath.get())
                                    .dir("public/workspace-bom")
                                    .asFile
                        project.fileTree(bomDir) { tree ->
                            tree.include(
                                "release/release.lock.yml",
                                "sources.lock.yml",
                                "build/workspace/cve.json",
                                "build/workspace/propagation.json",
                                "build/workspace/checksums-local.yml",
                                "build/workspace/sbom/*.cdx.json",
                            )
                        }
                    },
                )
                task.dataFile.set(
                    extension.dataDir.map { path ->
                        project.layout.projectDirectory
                            .dir(path)
                            .file("dashboard-data.json")
                    },
                )
                task.governanceFiles.from(
                    project.provider {
                        val root =
                            project.projectDir
                                .toPath()
                                .resolve(extension.configPath.get())
                                .toFile()
                        val files = mutableListOf<Any>()
                        files.add(
                            project.fileTree(root).apply {
                                include("**/INDEX.adoc", "**/SESSIONS_HISTORY.adoc", "**/BACKLOG.adoc")
                                exclude(
                                    "**/build/**",
                                    "**/.gradle/**",
                                    "**/.git/**",
                                    "**/.kotlin/**",
                                    "**/.idea/**",
                                    "**/node_modules/**",
                                    "**/out/**",
                                    "**/target/**",
                                    "**/dist/**",
                                    "**/.venv/**",
                                    "**/venv/**",
                                    "**/__pycache__/**",
                                    "**/backup/**",
                                    "**/archives/**",
                                )
                            },
                        )
                        val backlog =
                            extension.workspaceBacklog
                                .get()
                                .takeIf { it.isNotBlank() }
                                ?.let {
                                    project.projectDir
                                        .toPath()
                                        .resolve(it)
                                        .toFile()
                                }
                        if (backlog != null && backlog.isFile) files.add(backlog)
                        files
                    },
                )
            }

        project.tasks.register("generateDashboard", GenerateDashboardTask::class.java) { task ->
            task.group = DashboardConstants.DASHBOARD_GROUP
            task.description = "Generates the static Panorama and borough sheets from the crawled data."
            task.dependsOn(crawl)
            task.dataFile.set(crawl.flatMap { it.dataFile })
            task.outputDir.set(outputDirProvider)
        }

        project.tasks.register("renderDashboard", GenerateDashboardTask::class.java) { task ->
            task.group = DashboardConstants.DASHBOARD_GROUP
            task.description =
                "Renders the static Panorama and borough sheets from a pre-crawled dashboard-data.json " +
                "(-Pdashboard.dataFile=<path>), without crawling the workspace."
            task.dataFile.set(
                project.layout.file(
                    project.provider {
                        val path = project.providers.gradleProperty("dashboard.dataFile").orNull
                        if (path.isNullOrBlank()) {
                            project.layout.buildDirectory
                                .file("dashboard-data/dashboard-data.json")
                                .get()
                                .asFile
                        } else {
                            project.file(path)
                        }
                    },
                ),
            )
            task.outputDir.set(outputDirProvider)
        }

        project.tasks.register("publishDashboardSite", PublishDashboardTask::class.java) { task ->
            task.dependsOn("generateDashboard")
            task.outputDir.set(outputDirProvider)
            task.publishDir.set(
                extension.publishDir.map { path -> project.layout.projectDirectory.dir(path) },
            )
        }

        project.tasks.register("serve", ServeDashboardTask::class.java) { task ->
            task.group = DashboardConstants.DASHBOARD_GROUP
            task.description =
                "Serves the generated dashboard locally (default http://localhost:8820, Ctrl+C to stop)."
            task.dependsOn("generateDashboard")
            task.outputDir.set(outputDirProvider)
            task.host.set(extension.serveHost)
            task.port.set(extension.servePort)
        }
    }
}
