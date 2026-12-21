package com.openlattice.chronicle.fixtures

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import com.openlattice.chronicle.collection.AndroidSharedDeviceUseAnswer
import com.openlattice.chronicle.collection.IosUserIdentificationPrompt
import com.openlattice.chronicle.collection.AndroidCollectionSource
import com.openlattice.chronicle.collection.CollectionSource
import com.openlattice.chronicle.collection.IosCollectionSource
import com.openlattice.chronicle.collection.TestMappers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * JVM gates for the canonical payload fixtures
 * (docs/shared-contracts/03-domain-contract-catalog.md "Upload Envelope Schema
 * Versions and Fixture Names").
 *
 * The fixtures under `fixtures/payloads/` are the cross-language parity baseline:
 * Swift, TypeScript, and backend ingestion checks consume the same files. This test proves the JVM baseline: the registry validates, every
 * fixture decodes with the shared Jackson conventions ([TestMappers]), decode ->
 * encode -> decode is stable, and every `invalid-*` fixture is rejected.
 */
class PayloadFixtureTest {

    private val json = TestMappers.json()
    private val repoRoot = resolveRepoRoot()
    private val knownSourceIds = CollectionSource.entries.map { it.id }.toSet()

    // ===== Registry validation =====

    @Test
    fun registryLoadsAndEveryModuleIdFixtureFileAndJvmClassResolves() {
        val registry = FixtureRegistry.load(repoRoot, knownSourceIds)
        assertEquals(FixtureRegistry.SCHEMA_VERSION, registry.schemaVersion)
        assertTrue("registry must declare fixture families", registry.families.isNotEmpty())

        // Module-id membership and fixture-file existence are already enforced by
        // FixtureRegistry.load (it throws on violation); only the checks the loader
        // does NOT perform live here.
        registry.families.forEach { family ->
            family.jvmClass?.let { className ->
                // Must resolve on the models classpath, or the registry is lying.
                Class.forName(className)
            }
            assertTrue(
                "family '${family.family}' must have a valid.json fixture",
                family.fixtureFiles.any { it.endsWith("/valid.json") },
            )
        }
    }

    @Test
    fun registryCoversAllDocRequiredFamilies() {
        val required = setOf(
            "android-sensor-data", "screen-time-usage", "screen-time-usage-v2",
            "android-usage-events", "android-upload-diagnostics", "android-sensor-availability",
            "device-settings", "battery-telemetry", "interaction-events",
            "app-audio-activity", "app-audio-content", "notification-activity",
            "sleep-events", "activity-recognition", "health-metrics",
            "connectivity-state", "app-network-usage",
            "ios-device", "ios-upload-diagnostics", "android-release-diagnostics",
            "ios-screen-state", "ios-motion-activity", "ios-pedometer", "ios-battery", "ios-network-path",
            "ios-sound-classification", "ios-user-identification",
            "android-system-events", "android-in-app-sections", "android-shared-device-use", "android-notifications",
        )
        val families = FixtureRegistry.load(repoRoot, knownSourceIds).families.map { it.family }.toSet()
        assertEquals("registry families must match the doc-03 catalog set", required, families)
    }

    @Test
    fun malformedRegistryEntriesAreRejected() {
        val validFamily = """
            {
              "family": "battery-telemetry",
              "collectionSource": "android_battery",
              "payloadSchemaVersion": 1,
              "jvmClass": "com.openlattice.chronicle.collection.BatterySample",
              "fixtureFiles": ["fixtures/payloads/battery-telemetry/valid.json"],
              "timeSemantics": "OffsetDateTime ISO-8601 with offset",
              "scopingFields": ["studyId", "participantId"],
              "backendHandler": "BatteryTelemetryUploadService",
              "backendTable": "battery_telemetry"
            }
        """.trimIndent()

        fun registryWith(families: String, schemaVersion: String = FixtureRegistry.SCHEMA_VERSION) =
            """{"schemaVersion": "$schemaVersion", "families": [$families]}"""

        val malformed = mapOf(
            "wrong schemaVersion" to registryWith(validFamily, schemaVersion = "bogus/v9"),
            "empty families" to registryWith(""),
            "duplicate family names" to registryWith("$validFamily, $validFamily"),
            "unknown source id" to registryWith(
                validFamily.replace("\"android_battery\",", "\"battery_telemetry\","),
            ),
            "non-kebab-case family" to registryWith(
                validFamily.replace("\"family\": \"battery-telemetry\"", "\"family\": \"Battery_Telemetry\""),
            ),
            "payloadSchemaVersion below 1" to registryWith(
                validFamily.replace("\"payloadSchemaVersion\": 1", "\"payloadSchemaVersion\": 0"),
            ),
            "empty fixtureFiles" to registryWith(
                validFamily.replace(
                    "[\"fixtures/payloads/battery-telemetry/valid.json\"]",
                    "[]",
                ),
            ),
            "fixture file outside family dir" to registryWith(
                validFamily.replace(
                    "fixtures/payloads/battery-telemetry/valid.json",
                    "fixtures/payloads/other-family/valid.json",
                ),
            ),
            "blank backendTable" to registryWith(
                validFamily.replace("\"backendTable\": \"battery_telemetry\"", "\"backendTable\": \"\""),
            ),
            "missing timeSemantics" to registryWith(
                validFamily.replace("\"timeSemantics\": \"OffsetDateTime ISO-8601 with offset\",", ""),
            ),
        )

        malformed.forEach { (reason, registryJson) ->
            try {
                FixtureRegistry.parse(registryJson, knownSourceIds)
                fail("Expected malformed registry to be rejected: $reason")
            } catch (expected: IllegalArgumentException) {
                // expected
            }
        }
    }

    // ===== Round-trip (JVM canonical baseline) =====

    @Test
    fun validFixturesRoundTripSemantically() {
        val registry = FixtureRegistry.load(repoRoot, knownSourceIds)
        var familiesChecked = 0
        registry.families.filter { it.jvmClass != null }.forEach { family ->
            val clazz = Class.forName(family.jvmClass)
            family.fixtureFiles.filterNot { it.contains("/invalid-") }.forEach { path ->
                val first = decodeFixture(json, File(repoRoot, path).readText(), clazz)
                assertTrue("fixture $path decoded to nothing", first.isNotEmpty())
                // A root-level list is written with its element type so polymorphic classes keep their type id.
                val reEncoded = if (first.size == 1) json.writeValueAsString(first.single())
                else json.writerFor(json.typeFactory.constructCollectionType(List::class.java, clazz)).writeValueAsString(first)
                val second = decodeFixture(json, reEncoded, clazz)
                assertEquals("semantic round-trip drift for $path", first, second)
            }
            familiesChecked++
        }
        // Floor, not equality-with-the-filter (which is true by construction): if a
        // registry edit nulls out jvmClass en masse, zero round-trips must FAIL here,
        // not pass vacuously. The registry also includes non-JVM envelopes.
        assertTrue(
            "round-trip coverage collapsed: only $familiesChecked families exercised (expected >= 22)",
            familiesChecked >= 22,
        )
    }

    // ===== Negative fixtures =====

    @Test
    fun immediatePromptsRejectSurveyOnlyAnswers() {
        val prompts = mapOf(
            "android-shared-device-use" to AndroidSharedDeviceUseAnswer::class.java,
            "ios-user-identification" to IosUserIdentificationPrompt::class.java,
        )
        for ((family, type) in prompts) {
            val row = json.readTree(File(repoRoot, "fixtures/payloads/$family/valid.json")).first() as ObjectNode
            json.treeToValue(row, type)
            for (answer in listOf("Study Participant With Someone Else", "I Don't Know")) {
                row.put("answer", answer)
                assertThrows("$family accepted $answer", JacksonException::class.java) { json.treeToValue(row, type) }
            }
        }
    }

    @Test
    fun invalidFixturesFailDecodeOrInitValidation() {
        val registry = FixtureRegistry.load(repoRoot, knownSourceIds)
        val invalidFixtures = registry.families
            .filter { it.jvmClass != null }
            .flatMap { family ->
                family.fixtureFiles.filter { it.contains("/invalid-") }.map { it to family.jvmClass!! }
            }
        assertTrue("expected malformed fixture coverage across families", invalidFixtures.size >= 6)

        invalidFixtures.forEach { (path, className) ->
            val clazz = Class.forName(className)
            try {
                decodeFixture(json, File(repoRoot, path).readText(), clazz)
                fail("Expected invalid fixture to fail decode/validation: $path")
            } catch (expected: JacksonException) {
                // Jackson decode failure, including wrapped init{} require() violations.
            } catch (expected: IllegalArgumentException) {
                // Direct DTO validation failure outside Jackson's wrapping.
            }
        }
    }

    // ===== Active-source coverage =====

    @Test
    fun registryCoversEveryActiveSourceWithABackendUploadTable() {
        // Canonical source -> fixture-family expectation, hardcoded so drift is loud: adding an active source (or an
        // upload table) without a fixture family must break this test until the registry or the exceptions change.
        val sourceToFamily = AndroidCollectionSource.entries.filter { it.sensorType != null }
            .associate { it.id to "android-sensor-data" } + mapOf(
            "android_battery" to "battery-telemetry",
            "android_accessibility_interaction" to "interaction-events",
            "android_audio_activity" to "app-audio-activity",
            "android_audio_content" to "app-audio-content",
            "android_notification_activity" to "notification-activity",
            "android_sleep_segments" to "sleep-events",
            "android_activity_recognition" to "activity-recognition",
            "android_health_connect" to "health-metrics",
            "android_connectivity" to "connectivity-state",
            "android_app_network_usage" to "app-network-usage",
            "android_device_settings" to "device-settings",
            "android_usage_events" to "android-usage-events",
            "android_upload_diagnostics" to "android-upload-diagnostics",
            "android_usage_events_activity_class" to "android-in-app-sections",
            "android_device_lifecycle" to "android-system-events",
            "android_user_identification" to "android-shared-device-use",
            "android_notifications" to "android-notifications",
            "ios_screen_time" to "screen-time-usage-v2",
            "ios_screen_state" to "ios-screen-state",
            "ios_motion_activity" to "ios-motion-activity",
            "ios_pedometer" to "ios-pedometer",
            "ios_battery" to "ios-battery",
            "ios_network_path" to "ios-network-path",
            "ios_sound_classification" to "ios-sound-classification",
            "ios_user_identification" to "ios-user-identification",
            "ios_chronicle_diagnostics" to "ios-upload-diagnostics",
        )

        // Documented exceptions: active sources whose payloads have no fixture family of their own.
        val documentedExceptions = mapOf(
            "android_questionnaire" to "reminders only; answers go through the survey pipeline",
        )

        val activeIds = CollectionSource.entries.filter { it.active }.map { it.id }.toSet()
        assertEquals(
            "every active collection source must be fixture-mapped or a documented exception",
            activeIds,
            sourceToFamily.keys + documentedExceptions.keys,
        )

        val registry = FixtureRegistry.load(repoRoot, knownSourceIds)
        val familiesByName = registry.families.associateBy { it.family }
        sourceToFamily.forEach { (sourceId, familyName) ->
            val family = familiesByName[familyName]
            assertTrue("source '$sourceId' expects registry family '$familyName'", family != null)
            family!!.collectionSource?.let { declared ->
                assertEquals("family '$familyName' declares a different source than expected", sourceId, declared)
            }
            val source = CollectionSource.fromId(sourceId)
            if (family.jvmClass != null && source is IosCollectionSource) {
                assertEquals("family '$familyName' decodes the source's request schema",
                    "com.openlattice.chronicle.collection.${source.requestSchema}", family.jvmClass)
                assertEquals(source.table, family.backendTable)
            }
        }

        // Every non-null collectionSource in the registry must be an ACTIVE source.
        registry.families.mapNotNull { it.collectionSource }.forEach { sourceId ->
            assertTrue("registry family references non-active source id '$sourceId'", sourceId in activeIds)
        }
    }

    companion object {
        /** Decodes a fixture (root array -> element list, root object -> singleton list). */
        private fun decodeFixture(mapper: ObjectMapper, text: String, clazz: Class<*>): List<Any> {
            val root = mapper.readTree(text)
            return if (root.isArray) {
                require(root.size() > 0) { "fixture array must not be empty" }
                root.map { mapper.treeToValue(it, clazz) }
            } else {
                listOf(mapper.treeToValue(root, clazz))
            }
        }

        /**
         * Resolves the chronicle-models repo root. Prefers the `chronicle.models.root`
         * system property (set by build.gradle for all Test tasks) and falls back to
         * walking up from the working directory until `fixtures/payloads/registry.json`
         * is found, so IDE test runs work without Gradle.
         */
        fun resolveRepoRoot(): File {
            System.getProperty("chronicle.models.root")?.let { return File(it) }
            var dir: File? = File(System.getProperty("user.dir")).absoluteFile
            while (dir != null) {
                if (File(dir, "fixtures/payloads/registry.json").isFile) return dir
                dir = dir.parentFile
            }
            error("Unable to locate chronicle-models repo root (fixtures/payloads/registry.json)")
        }
    }
}
