package dashboard.render

import dashboard.model.DistributionSummary
import dashboard.model.EpicData
import dashboard.model.ProgressSummary
import dashboard.model.ReleaseIntegritySummary
import dashboard.model.SessionActivity
import dashboard.model.SmokeSummary
import dashboard.timeline.Milestone

/**
 * Thymeleaf model for the Panorama homepage (3 zones: vision / progress /
 * structure).
 */
public data class DashboardPage(
    val title: String,
    val stats: DashboardStats,
    val progress: ProgressSummary,
    val sessionCount: Int,
    val rings: List<CriticalPathRingView>,
    val milestones: List<Milestone>,
    val boroughBars: List<BoroughProgressView>,
    val dagLevels: List<StructureLevel>,
    val distribution: DistributionSummary? = null,
    /** GBL-019 US-5 — deliverable smoke verdicts (PASS first). */
    val smokes: List<SmokeSummary> = emptyList(),
    /** GBL-033 — release integrity aggregate (optional). */
    val releaseIntegrity: ReleaseIntegritySummary? = null,
) {
    public val smokePassCount: Int get() = smokes.count { it.verdict == "PASS" }

    public val smokeFailCount: Int get() = smokes.count { it.verdict != "PASS" }
}

public data class DashboardStats(
    val boroughCount: Int,
    val epicCount: Int,
    val doneCount: Int,
    val inProgressCount: Int,
    val plannedCount: Int,
    val blockedCount: Int,
)

public data class CriticalPathRingView(
    val ring: String,
    val label: String,
    val state: String,
    val percent: Int,
    val donePoints: Int,
    val totalPoints: Int,
    val projects: String,
)

public data class BoroughProgressView(
    val name: String,
    val project: String,
    val dagLevel: String,
    val slugFile: String,
    val percent: Int,
    val donePoints: Int,
    val totalPoints: Int,
    val doneEpics: Int,
    val totalEpics: Int,
) {
    public val hasPoints: Boolean get() = totalPoints > 0
}

public data class StructureLevel(
    val level: String,
    val nodes: List<StructureNode>,
)

public data class StructureNode(
    val name: String,
    val project: String,
    val slugFile: String,
    val percent: Int,
)

/**
 * Thymeleaf model for a borough sheet (level 1 page).
 */
public data class BoroughPage(
    val title: String,
    val name: String,
    val project: String,
    val dagLevel: String,
    val role: String,
    val status: String,
    val percent: Int,
    val donePoints: Int,
    val totalPoints: Int,
    val doneEpics: Int,
    val totalEpics: Int,
    val epics: List<EpicData>,
    val sessions: List<SessionActivity>,
) {
    public val hasPoints: Boolean get() = totalPoints > 0
}

/** Grouping used by the historical EPIC matrix (kept for the BDD suite). */
public data class BoroughGroup(
    val name: String,
    val dagLevel: String,
    val project: String,
    val status: String,
    val epics: List<EpicData>,
    val donePoints: Int,
    val totalPoints: Int,
    val percent: Int,
)
