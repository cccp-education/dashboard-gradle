package dashboard.model

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import java.io.File

/**
 * GBL-033 — read-only aggregator of the `workspace-bom` release integrity
 * evidence files:
 * - `release/release.lock.yml` (train manifest, committed)
 * - `sources.lock.yml` (provenance refs, committed)
 * - `build/workspace/propagation.json` (optional)
 * - `build/workspace/cve.json` (optional)
 * - `build/workspace/checksums-local.yml` (optional)
 * - `build/workspace/sbom/<artifact>.cdx.json` (optional; counted)
 *
 * The reader is tolerant: a missing/ malformed optional file yields an `ABSENT`
 * check, never a crawl failure. No train lock => [read] returns `null` (no card).
 */
public object ReleaseIntegrityReader {
    private val yaml = YAMLMapper()
    private val json = jacksonObjectMapper()

    public fun read(files: Collection<File>): ReleaseIntegritySummary? {
        val existing = files.filter { it.isFile }
        val lockFile = existing.firstOrNull { it.name == "release.lock.yml" } ?: return null
        val sourcesLock = existing.firstOrNull { it.name == "sources.lock.yml" }
        val propagation = existing.firstOrNull { it.name == "propagation.json" }
        val cve = existing.firstOrNull { it.name == "cve.json" }
        val checksums = existing.firstOrNull { it.name == "checksums-local.yml" }
        val sbomCount = existing.count { it.name.endsWith(".cdx.json") }
        return aggregate(
            lockYaml = lockFile.readText(),
            sourcesLockYaml = sourcesLock?.readText(),
            propagationJson = propagation?.readText(),
            cveJson = cve?.readText(),
            checksumsYaml = checksums?.readText(),
            sbomCount = sbomCount,
        )
    }

    internal fun aggregate(
        lockYaml: String,
        sourcesLockYaml: String? = null,
        propagationJson: String? = null,
        cveJson: String? = null,
        checksumsYaml: String? = null,
        sbomCount: Int = 0,
    ): ReleaseIntegritySummary? {
        val lockRoot = parseYaml(lockYaml) ?: return null
        val train = lockRoot.path("train").asText("").trim()
        val artifacts = lockRoot.path("artifacts")
        if (train.isBlank() || !artifacts.isObject) return null
        val artifactCount = artifacts.size()
        val layerCounts = linkedMapOf<String, Int>()
        artifacts.elements().forEach { node ->
            val layer = node.path("layer").asText("").trim()
            if (layer.isNotBlank()) layerCounts[layer] = (layerCounts[layer] ?: 0) + 1
        }
        val provenanceRefs = parseYaml(sourcesLockYaml)?.path("artifacts")?.let { if (it.isObject) it.size() else 0 } ?: 0
        val propagation = parseJson(propagationJson)?.path("artifacts")
        val propagationNodes =
            if (propagation != null && propagation.isArray) propagation.toList() else emptyList()
        val propagatedTotal = propagationNodes.size
        val propagatedOk = propagationNodes.count { it.path("status").asInt(0) == 200 }
        val cve = parseJson(cveJson)
        val cveComponents = cve?.path("components")?.asInt(0) ?: 0
        val findings = cve?.path("findings")?.let { if (it.isArray) it.toList() else emptyList() }.orEmpty()
        val cveAdvisories = findings.size
        val cveVulnerable = findings.mapNotNull { it.path("component").asText("").takeIf { v -> v.isNotBlank() } }.distinct().size
        val cveAllowlisted = findings.count { it.path("allowlisted").asBoolean(false) }
        val cveBlocking = findings.count { !it.path("allowlisted").asBoolean(false) }
        val checksumArtifacts =
            parseYaml(checksumsYaml)?.path("artifacts")?.let { if (it.isObject) it.size() else 0 } ?: 0

        val checks = mutableListOf<ReleaseIntegrityCheck>()
        checks +=
            ReleaseIntegrityCheck(
                name = "train lock",
                status = "PASS",
                detail =
                    "train $train — $artifactCount artefact(s)" +
                        layerSummary(layerCounts),
            )
        checks +=
            if (provenanceRefs > 0) {
                ReleaseIntegrityCheck("provenance", "PASS", "$provenanceRefs ref(s) pinned")
            } else {
                ReleaseIntegrityCheck("provenance", "ABSENT", "sources.lock.yml absent ou vide")
            }
        checks +=
            when {
                propagatedTotal == 0 -> ReleaseIntegrityCheck("propagation", "ABSENT", "propagation.json absent")
                propagatedOk == propagatedTotal ->
                    ReleaseIntegrityCheck("propagation", "PASS", "$propagatedOk/$propagatedTotal à 200")
                else -> ReleaseIntegrityCheck("propagation", "WARN", "$propagatedOk/$propagatedTotal à 200")
            }
        checks +=
            if (checksumArtifacts > 0) {
                ReleaseIntegrityCheck("checksums", "PASS", "$checksumArtifacts artefact(s) checksummé(s)")
            } else {
                ReleaseIntegrityCheck("checksums", "ABSENT", "checksums-local.yml absent")
            }
        checks +=
            when {
                sbomCount == 0 -> ReleaseIntegrityCheck("sbom", "ABSENT", "aucun SBOM")
                artifactCount > 0 && sbomCount >= artifactCount ->
                    ReleaseIntegrityCheck("sbom", "PASS", "$sbomCount SBOM pour $artifactCount artefacts")
                else -> ReleaseIntegrityCheck("sbom", "WARN", "$sbomCount SBOM pour $artifactCount artefacts")
            }
        checks +=
            when {
                cveComponents == 0 -> ReleaseIntegrityCheck("cve", "ABSENT", "cve.json absent")
                cveBlocking == 0 ->
                    ReleaseIntegrityCheck(
                        "cve",
                        "PASS",
                        "$cveComponents composants, $cveVulnerable vulnérable(s), $cveAdvisories advisory(s), " +
                            "$cveAllowlisted allowlistée(s), 0 bloquant",
                    )
                else ->
                    ReleaseIntegrityCheck(
                        "cve",
                        "WARN",
                        "$cveComponents composants, $cveVulnerable vulnérable(s), $cveAdvisories advisory(s), " +
                            "$cveBlocking bloquant(s)",
                    )
            }
        val verdict = if (checks.any { it.status == "WARN" }) "ATTENTION" else "GREEN"
        return ReleaseIntegritySummary(
            train = train,
            artifactCount = artifactCount,
            layerCounts = layerCounts,
            provenanceRefs = provenanceRefs,
            propagatedOk = propagatedOk,
            propagatedTotal = propagatedTotal,
            sbomCount = sbomCount,
            checksumArtifacts = checksumArtifacts,
            cveComponents = cveComponents,
            cveVulnerable = cveVulnerable,
            cveAdvisories = cveAdvisories,
            cveAllowlisted = cveAllowlisted,
            cveBlocking = cveBlocking,
            verdict = verdict,
            checks = checks,
        )
    }

    private fun layerSummary(layers: Map<String, Int>): String =
        if (layers.isEmpty()) {
            ""
        } else {
            " (" + layers.entries.joinToString(", ") { "${it.key}=${it.value}" } + ")"
        }

    private fun parseYaml(text: String?): JsonNode? =
        text
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { yaml.readTree(it) }.getOrNull() }

    private fun parseJson(text: String?): JsonNode? =
        text
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { json.readTree(it) }.getOrNull() }
}
