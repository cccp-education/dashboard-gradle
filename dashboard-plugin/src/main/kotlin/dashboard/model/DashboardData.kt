package dashboard.model

import dashboard.CriticalPathRing

public data class DashboardData(
    val boroughs: List<BoroughData>,
    val epics: List<EpicData>,
    val dagNodes: List<DagNode>,
    val sessions: List<SessionActivity> = emptyList(),
    val schemaVersion: String = SCHEMA_VERSION,
    val progress: ProgressSummary = ProgressSummary(),
    val criticalPath: List<CriticalPathRing> = emptyList(),
    /** GBL-002-3 — read-only distribution aggregate (optional input). */
    val distribution: DistributionSummary? = null,
    /** GBL-019 US-5 — deliverable smoke verdicts (`build/smoke/report.json`). */
    val smokes: List<SmokeSummary> = emptyList(),
    /** GBL-033 — read-only release integrity aggregate (workspace-bom authority). */
    val releaseIntegrity: ReleaseIntegritySummary? = null,
    val timestamp: String =
        java.time.Instant
            .now()
            .toString(),
) {
    public companion object {
        public const val SCHEMA_VERSION: String = "1.0"
    }
}

/**
 * GBL-002-3 — read-only distribution aggregate produced by the runner
 * (`campaign-analytics.json`). The dashboard only displays it; it never decides
 * or writes (D4).
 */
public data class DistributionSummary(
    val total: Int = 0,
    val published: Int = 0,
    val degraded: Int = 0,
    val failed: Int = 0,
    val byPlatform: Map<String, Int> = emptyMap(),
    val byLanguage: Map<String, Int> = emptyMap(),
    val publications: List<DistributionPublication> = emptyList(),
)

/**
 * GBL-019 US-5 — one deliverable smoke verdict ingested from a borough's
 * `build/smoke/report.json`. It answers "did the artefact work, and which
 * version produced it?" (the `lockSha` comes from `versions.lockSha`).
 */
public data class SmokeSummary(
    val artifact: String = "",
    val verdict: String = "UNKNOWN",
    val durationMs: Long = 0,
    val plugin: String = "",
    val pluginVersion: String = "",
    val lockSha: String = "",
    val checkCount: Int = 0,
    val failedCount: Int = 0,
)

/**
 * GBL-033 — read-only release integrity aggregate over the `workspace-bom`
 * authority files (train lock, provenance lock, propagation, CVE scan, SBOMs,
 * checksums). ALGER only displays the facts; it never decides or publishes.
 */
public data class ReleaseIntegritySummary(
    val train: String = "",
    val artifactCount: Int = 0,
    val layerCounts: Map<String, Int> = emptyMap(),
    val provenanceRefs: Int = 0,
    val propagatedOk: Int = 0,
    val propagatedTotal: Int = 0,
    val sbomCount: Int = 0,
    val checksumArtifacts: Int = 0,
    val cveComponents: Int = 0,
    val cveVulnerable: Int = 0,
    val cveAdvisories: Int = 0,
    val cveAllowlisted: Int = 0,
    val cveBlocking: Int = 0,
    /** `GREEN` (no check warning), `ATTENTION` (at least one warning). */
    val verdict: String = "EMPTY",
    val checks: List<ReleaseIntegrityCheck> = emptyList(),
)

/** One integrity check line displayed in the Panorama card. */
public data class ReleaseIntegrityCheck(
    val name: String = "",
    val status: String = "ABSENT",
    val detail: String = "",
)

public data class DistributionPublication(
    val campaignKey: String = "",
    val platform: String = "",
    val language: String = "",
    val videoFile: String = "",
    val status: String = "",
    val publishId: String = "",
)

/**
 * Point-based progress of the workspace. `donePoints` counts EPICs whose status
 * is terminal (`TERMINE`); `totalPoints` sums every EPIC's declared points.
 */
public data class ProgressSummary(
    val donePoints: Int = 0,
    val totalPoints: Int = 0,
    val percent: Int = 0,
    val doneEpics: Int = 0,
    val totalEpics: Int = 0,
    val byBorough: List<BoroughProgress> = emptyList(),
)

public data class BoroughProgress(
    val borough: String,
    val project: String,
    val donePoints: Int,
    val totalPoints: Int,
    val percent: Int,
    val doneEpics: Int,
    val totalEpics: Int,
)

public data class SessionActivity(
    val number: String,
    val date: String,
    val type: String,
    val subject: String,
    val borough: String = "",
    val files: String = "",
)

public data class BoroughData(
    val name: String,
    val project: String,
    val dagLevel: String,
    val role: String,
    val session: String,
    val status: BoroughStatus = BoroughStatus.ACTIVE,
)

public enum class BoroughStatus { ACTIVE, VESTIGE, DORMANT }

public data class EpicData(
    val id: String,
    val title: String,
    val borough: String,
    val points: Int = 0,
    val priority: String = "P2",
    val status: EpicStatus = EpicStatus.PLANIFIE,
    val session: String = "",
)

public enum class EpicStatus {
    TERMINE,
    EN_COURS,
    PLANIFIE,
    BLOQUE,
}

public data class DagNode(
    val borough: String,
    val project: String,
    val dagLevel: String,
    val children: List<String> = emptyList(),
)

/** Point totals parsed from a borough `BACKLOG.adoc` (source of truth for %). */
public data class PointTotals(
    val donePoints: Int,
    val totalPoints: Int,
)
