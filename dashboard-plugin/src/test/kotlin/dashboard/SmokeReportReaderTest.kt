package dashboard

import dashboard.model.SmokeReportReader
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** GBL-019 US-5 — the dashboard ingests a borough `build/smoke/report.json`. */
class SmokeReportReaderTest {
    @Test
    fun `reads the artifact, verdict, version and lock sha`() {
        val summary =
            SmokeReportReader.read(
                """
                {
                  "artifact": "pdf",
                  "verdict": "PASS",
                  "durationMs": 1234,
                  "versions": { "conventions": "0.0.49", "plugin": "document", "pluginVersion": "0.0.47", "lockSha": "abc123" },
                  "checks": [
                    { "id": "pdf-pages", "passed": true, "detail": "pages=12" },
                    { "id": "pdf-toc", "passed": true, "detail": "entries=7" }
                  ]
                }
                """.trimIndent(),
            )

        assertThat(summary).isNotNull
        assertThat(summary!!.artifact).isEqualTo("pdf")
        assertThat(summary.verdict).isEqualTo("PASS")
        assertThat(summary.durationMs).isEqualTo(1234)
        assertThat(summary.plugin).isEqualTo("document")
        assertThat(summary.pluginVersion).isEqualTo("0.0.47")
        assertThat(summary.lockSha).isEqualTo("abc123")
        assertThat(summary.checkCount).isEqualTo(2)
        assertThat(summary.failedCount).isZero()
    }

    @Test
    fun `counts the failed checks`() {
        val summary =
            SmokeReportReader.read(
                """
                {
                  "artifact": "mp4",
                  "verdict": "FAIL",
                  "versions": { "plugin": "capsule" },
                  "checks": [
                    { "id": "duration", "passed": false, "detail": "1s" },
                    { "id": "audio", "passed": true, "detail": "ok" }
                  ]
                }
                """.trimIndent(),
            )

        assertThat(summary!!.verdict).isEqualTo("FAIL")
        assertThat(summary.failedCount).isEqualTo(1)
    }

    @Test
    fun `ignores an unknown field and a malformed file`() {
        val tolerant =
            SmokeReportReader.read("""{ "artifact": "pdf", "verdict": "PASS", "unknown": 1 }""")
        assertThat(tolerant!!.artifact).isEqualTo("pdf")

        assertThat(SmokeReportReader.read("not json")).isNull()
        assertThat(SmokeReportReader.read("""{ "verdict": "PASS" }""")).isNull()
    }
}
