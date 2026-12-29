package dashboard

import dashboard.model.DashboardData
import dashboard.model.ReleaseIntegrityCheck
import dashboard.model.ReleaseIntegritySummary
import dashboard.render.DashboardRenderer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/** GBL-033 — the Panorama renders the release integrity card and emits the JSON. */
class DashboardRendererReleaseIntegrityTest {
    @Test
    fun `render displays the release integrity card and writes release-integrity json`(
        @TempDir tempDir: Path,
    ) {
        val integrity =
            ReleaseIntegritySummary(
                train = "0.0.271",
                artifactCount = 29,
                layerCounts = mapOf("N0" to 15, "N1" to 2, "N2" to 12),
                provenanceRefs = 29,
                propagatedOk = 29,
                propagatedTotal = 29,
                sbomCount = 29,
                checksumArtifacts = 3,
                cveComponents = 104,
                cveVulnerable = 5,
                cveAdvisories = 34,
                cveAllowlisted = 34,
                cveBlocking = 0,
                verdict = "GREEN",
                checks =
                    listOf(
                        ReleaseIntegrityCheck("train lock", "PASS", "train 0.0.271 — 29 artefact(s)"),
                        ReleaseIntegrityCheck("propagation", "PASS", "29/29 à 200"),
                    ),
            )
        val data =
            DashboardData(
                boroughs = emptyList(),
                epics = emptyList(),
                dagNodes = emptyList(),
                releaseIntegrity = integrity,
            )

        DashboardRenderer().render(data, tempDir)

        val html = Files.readString(tempDir.resolve("index.html"))
        assertThat(html).contains("Intégrité des releases (GBL-033)")
        assertThat(html).contains("GREEN")
        assertThat(html).contains("train 0.0.271")
        assertThat(html).contains("train lock — train 0.0.271")
        assertThat(tempDir.resolve("release-integrity.json")).exists()
        val json = Files.readString(tempDir.resolve("release-integrity.json"))
        assertThat(json).contains("\"train\" : \"0.0.271\"")
        assertThat(json).contains("\"verdict\" : \"GREEN\"")
    }

    @Test
    fun `render omits the release integrity card and json when absent`(
        @TempDir tempDir: Path,
    ) {
        val data = DashboardData(boroughs = emptyList(), epics = emptyList(), dagNodes = emptyList())

        DashboardRenderer().render(data, tempDir)

        assertThat(Files.readString(tempDir.resolve("index.html"))).doesNotContain("Intégrité des releases (GBL-033)")
        assertThat(tempDir.resolve("release-integrity.json")).doesNotExist()
    }
}
