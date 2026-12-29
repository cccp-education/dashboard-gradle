package dashboard

import dashboard.model.ReleaseIntegrityReader
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/** GBL-033 — release integrity aggregation over the workspace-bom authority files. */
class ReleaseIntegrityReaderTest {
    private val lockYaml =
        """
        version: 1
        train: 0.0.271
        artifacts:
          conventions-plugin:
            layer: N0
            coordinate: education.cccp.build:conventions-plugin:0.0.59
            tag: v0.0.59
            ref: 85b4f2b62edffd78ac7cb9e436c75b164aa3e1b3
          bakery-plugin:
            layer: N2
            coordinate: education.cccp:bakery-plugin:0.0.85
            tag: v0.0.85
            ref: a41a409b9d18a04d4ad782c29a3aa3f1cab7de72
        """.trimIndent()

    private val sourcesLockYaml =
        """
        version: 1
        artifacts:
          conventions-plugin:
            ref: 85b4f2b62edffd78ac7cb9e436c75b164aa3e1b3
          bakery-plugin:
            ref: a41a409b9d18a04d4ad782c29a3aa3f1cab7de72
        """.trimIndent()

    @Test
    fun `aggregates train lock, provenance, propagation, cve, checksums and sbom count`(
        @TempDir dir: Path,
    ) {
        val lock = dir.resolve("release.lock.yml").toFile().apply { writeText(lockYaml) }
        val sources = dir.resolve("sources.lock.yml").toFile().apply { writeText(sourcesLockYaml) }
        val propagation =
            dir.resolve("propagation.json").toFile().apply {
                writeText(
                    """
                    { "artifacts": [
                        { "alias": "conventions-plugin", "status": 200 },
                        { "alias": "bakery-plugin", "status": 200 }
                    ] }
                    """.trimIndent(),
                )
            }
        val cve =
            dir.resolve("cve.json").toFile().apply {
                writeText(
                    """
                    { "components": 12, "findings": [
                        { "component": "g:a:1.0", "id": "GHSA-1", "allowlisted": true },
                        { "component": "g:b:2.0", "id": "GHSA-2", "allowlisted": true }
                    ] }
                    """.trimIndent(),
                )
            }
        val checksums = dir.resolve("checksums-local.yml").toFile().apply { writeText("artifacts:\n  a:\n    coordinate: g:a:1\n") }
        val sboms =
            (1..2).map { index ->
                dir.resolve("sbom-$index.cdx.json").toFile().apply { writeText("{}") }
            }

        val summary =
            ReleaseIntegrityReader.read(listOf(lock, sources, propagation, cve, checksums) + sboms)

        assertThat(summary).isNotNull
        assertThat(summary!!.train).isEqualTo("0.0.271")
        assertThat(summary.artifactCount).isEqualTo(2)
        assertThat(summary.layerCounts).containsEntry("N0", 1).containsEntry("N2", 1)
        assertThat(summary.provenanceRefs).isEqualTo(2)
        assertThat(summary.propagatedOk).isEqualTo(2)
        assertThat(summary.propagatedTotal).isEqualTo(2)
        assertThat(summary.sbomCount).isEqualTo(2)
        assertThat(summary.checksumArtifacts).isEqualTo(1)
        assertThat(summary.cveComponents).isEqualTo(12)
        assertThat(summary.cveVulnerable).isEqualTo(2)
        assertThat(summary.cveAdvisories).isEqualTo(2)
        assertThat(summary.cveAllowlisted).isEqualTo(2)
        assertThat(summary.cveBlocking).isZero()
        assertThat(summary.verdict).isEqualTo("GREEN")
        assertThat(summary.checks.map { it.name }).containsExactly("train lock", "provenance", "propagation", "checksums", "sbom", "cve")
        assertThat(summary.checks).allMatch { it.status == "PASS" }
    }

    @Test
    fun `missing optional files are ABSENT and a partial propagation warns`() {
        val summary =
            ReleaseIntegrityReader.aggregate(
                lockYaml = lockYaml,
                sourcesLockYaml = null,
                propagationJson = """{ "artifacts": [ { "alias": "a", "status": 200 }, { "alias": "b", "status": 404 } ] }""",
                cveJson = null,
                checksumsYaml = null,
                sbomCount = 1,
            )

        assertThat(summary!!.verdict).isEqualTo("ATTENTION")
        assertThat(summary.propagatedOk).isEqualTo(1)
        assertThat(summary.propagatedTotal).isEqualTo(2)
        assertThat(summary.checks.first { it.name == "provenance" }.status).isEqualTo("ABSENT")
        assertThat(summary.checks.first { it.name == "propagation" }.status).isEqualTo("WARN")
        assertThat(summary.checks.first { it.name == "sbom" }.status).isEqualTo("WARN")
        assertThat(summary.checks.first { it.name == "cve" }.status).isEqualTo("ABSENT")
    }

    @Test
    fun `a non-allowlisted cve warns`() {
        val summary =
            ReleaseIntegrityReader.aggregate(
                lockYaml = lockYaml,
                cveJson =
                    """{ "components": 3, "findings": [
                        { "component": "g:a:1", "id": "GHSA-1", "allowlisted": false }
                    ] }""",
            )

        assertThat(summary!!.verdict).isEqualTo("ATTENTION")
        assertThat(summary.cveBlocking).isEqualTo(1)
        assertThat(summary.checks.first { it.name == "cve" }.status).isEqualTo("WARN")
    }

    @Test
    fun `without a train lock there is no summary`() {
        assertThat(ReleaseIntegrityReader.read(emptyList())).isNull()
        assertThat(ReleaseIntegrityReader.aggregate(lockYaml = "not: [valid")).isNull()
        assertThat(ReleaseIntegrityReader.aggregate(lockYaml = "artifacts: {}")).isNull()
    }
}
