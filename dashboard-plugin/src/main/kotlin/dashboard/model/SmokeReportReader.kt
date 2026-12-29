package dashboard.model

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper

/**
 * GBL-019 US-5 — tolerant reader for a borough `build/smoke/report.json`.
 *
 * The report is owned by `education.cccp.build.smoke` (conventions); the
 * dashboard only ingests it. Unknown fields are ignored and a malformed file is
 * skipped (the crawl must not fail because an old artefact left a broken report).
 */
public object SmokeReportReader {
    private val mapper =
        jacksonObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)

    public fun read(text: String): SmokeSummary? =
        runCatching {
            val root = mapper.readTree(text) ?: return@runCatching null
            val artifact = root.path("artifact").asText("")
            if (artifact.isBlank()) return@runCatching null
            val versions = root.path("versions")
            val checks = root.path("checks")
            SmokeSummary(
                artifact = artifact,
                verdict = root.path("verdict").asText("UNKNOWN").uppercase(),
                durationMs = root.path("durationMs").asLong(0L),
                plugin = versions.path("plugin").asText(""),
                pluginVersion = versions.path("pluginVersion").asText(""),
                lockSha = versions.path("lockSha").asText(""),
                checkCount = if (checks.isArray) checks.size() else 0,
                failedCount = if (checks.isArray) checks.count { !it.path("passed").asBoolean(false) } else 0,
            )
        }.getOrNull()
}
