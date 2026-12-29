package dashboard

import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional

public abstract class DashboardExtension {
    @get:Input
    public abstract val configPath: Property<String>

    @get:Input
    public abstract val outputDir: Property<String>

    /** Where `crawlDashboard` writes the JSON pivot (outside the site dir). */
    @get:Input
    public abstract val dataDir: Property<String>

    @get:Input
    @get:Optional
    public abstract val publishDir: Property<String>

    @get:Input
    @get:Optional
    public abstract val boroughs: ListProperty<String>

    /** Optional workspace-root `BACKLOG.adoc` (GBL transverse EPICs). */
    @get:Input
    @get:Optional
    public abstract val workspaceBacklog: Property<String>

    /** MVP0 critical path rings (A1 → A4), rendered in the Panorama vision zone. */
    @get:Input
    @get:Optional
    public abstract val criticalPath: ListProperty<CriticalPathRing>

    /**
     * GBL-002-3 — optional path to `campaign-analytics.json` (runner). When
     * blank, the Panorama omits the distribution card (backward compatible).
     */
    @get:Input
    @get:Optional
    public abstract val distributionAnalytics: Property<String>

    /**
     * GBL-033 — optional path to the workspace-bom authority directory (train
     * lock, provenance lock and release-integrity evidence files). Blank =>
     * `<configPath>/public/workspace-bom`.
     */
    @get:Input
    @get:Optional
    public abstract val workspaceBomDir: Property<String>

    @get:Input
    public abstract val serveHost: Property<String>

    @get:Input
    public abstract val servePort: Property<Int>

    @get:Internal
    public abstract val foundryDir: DirectoryProperty

    init {
        configPath.convention("foundry")
        outputDir.convention("build/dashboard")
        dataDir.convention("build/dashboard-data")
        publishDir.convention("build/dashboard-publish")
        boroughs.convention(emptyList())
        workspaceBacklog.convention("")
        criticalPath.convention(emptyList())
        distributionAnalytics.convention("")
        workspaceBomDir.convention("")
    }
}
