package com.openlattice.chronicle.collection

import com.openlattice.chronicle.android.AndroidSensorType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The generated per-platform source catalog and what a build may report unavailable. */
class CollectionSourceCatalogTest {

    @Test fun everyIdNamesItsPlatformAndResolvesWithoutAHint() {
        CollectionSource.entries.forEach { source ->
            assertTrue(source.id, source.id.startsWith("${source.platform.name}_"))
            assertSame(source, CollectionSource.fromIdOrNull(source.id))
            assertSame(source, CollectionSource.fromId(source.id))
        }
        AndroidCollectionSource.entries.forEach { assertEquals(CollectionPlatform.android, it.platform) }
        IosCollectionSource.entries.forEach { assertEquals(CollectionPlatform.ios, it.platform) }
        assertEquals(CollectionSource.entries.size, CollectionSource.entries.map { it.id }.toSet().size)
    }

    @Test fun unknownIdsResolveToNothing() {
        assertNull(CollectionSource.fromIdOrNull("usage_events"))
        assertNull(AndroidCollectionSource.fromIdOrNull("ios_battery"))
        assertNull(IosCollectionSource.fromIdOrNull("android_battery"))
        assertThrows { CollectionSource.fromId("battery_telemetry") }
        assertThrows { IosCollectionSource.fromId("android_battery") }
    }

    @Test fun rowProducingSourcesShareAnExportExactlyWhenTheyShareATable() {
        val exported = CollectionSource.entries.filter { it.exportType != null }
        exported.forEach { source ->
            assertTrue(source.id, source.active && source.uploadPath != null && source.table != null)
        }
        exported.groupBy { it.table }.forEach { (table, sources) ->
            assertEquals(table, 1, sources.map { it.exportType }.distinct().size)
        }
        exported.groupBy { it.exportType }.forEach { (export, sources) ->
            assertEquals(export.toString(), 1, sources.map { it.table }.distinct().size)
        }
    }

    @Test fun noUploadPathTableOrExportIsSharedAcrossPlatforms() {
        val android = AndroidCollectionSource.entries
        val ios = IosCollectionSource.entries
        assertTrue(android.mapNotNull { it.uploadPath }.intersect(ios.mapNotNull { it.uploadPath }.toSet()).isEmpty())
        assertTrue(android.mapNotNull { it.table }.intersect(ios.mapNotNull { it.table }.toSet()).isEmpty())
        assertTrue(android.mapNotNull { it.exportType }.intersect(ios.mapNotNull { it.exportType }.toSet()).isEmpty())
        ios.filter { it.uploadPath != null }.forEach {
            assertEquals("one iOS endpoint per source", 1, ios.count { other -> other.uploadPath == it.uploadPath })
            assertTrue(it.uploadPath!!.contains("/participant/{participantId}/ios/"))
        }
    }

    @Test fun reservedSourcesCollectNothing() {
        val reserved = CollectionSource.entries.filterNot { it.active }
        assertEquals(
            setOf("android_app_inventory", "android_accessibility_content", "android_location", "android_call_log",
                "android_sms_log", "ios_healthkit"),
            reserved.map { it.id }.toSet(),
        )
        reserved.forEach { source ->
            assertNull(source.uploadPath)
            assertNull(source.exportType)
            assertFalse(source.defaultEnabled)
        }
        AndroidCollectionSource.entries.filterNot { it.active }.forEach { assertTrue(it.flavours.isEmpty()) }
        IosCollectionSource.entries.filterNot { it.active }.forEach { assertTrue(it.builds.isEmpty()) }
    }

    @Test fun privacySensitiveSourcesAreNeverOnByDefault() {
        CollectionSource.entries.filter { it.defaultEnabled }.forEach { source ->
            assertTrue(source.id, source.privacyClass.defaultEnabled)
        }
        assertEquals(
            setOf("android_usage_events", "android_device_lifecycle", "android_upload_diagnostics",
                "android_questionnaire", "android_battery", "ios_screen_time", "ios_chronicle_diagnostics"),
            CollectionSource.entries.filter { it.defaultEnabled }.map { it.id }.toSet(),
        )
    }

    @Test fun everySensorTypeHasExactlyOneDeviceDependentSource() {
        AndroidSensorType.entries.forEach { type ->
            val source = AndroidCollectionSource.forSensor(type)
            assertEquals(type, source.sensorType)
            assertEquals(CollectionPrivacyClass.PHYSICAL_TELEMETRY, source.privacyClass)
            assertTrue(source.deviceDependent)
            assertEquals(setOf(CollectionSourceOption.SENSOR_POLICY), source.options)
        }
        assertEquals(AndroidSensorType.entries.size, AndroidCollectionSource.entries.count { it.sensorType != null })
    }

    @Test fun optionsBelongToTheSourcesPlatformAndCadenceToIntervalGatedSources() {
        CollectionSource.entries.forEach { source ->
            source.options.forEach { assertEquals(source.id, source.platform, it.platform) }
            assertEquals(source.id, source.intervalGated, CollectionSourceOption.COLLECTION_CADENCE in source.options)
        }
    }

    @Test fun theAppStoreBuildCarriesOnlyScreenTimeAndChronicleDiagnostics() {
        assertEquals(setOf(IosCollectionSource.SCREEN_TIME, IosCollectionSource.CHRONICLE_DIAGNOSTICS),
            IosCollectionSource.entries.filter { IosBuild.app_store in it.builds }.toSet())
        IosCollectionSource.activeSources.forEach { assertTrue(it.id, IosBuild.research in it.builds) }
    }

    @Test fun aBuildMayReportUnavailableOnlyWhatItLacksOrWhatTheDeviceMayLack() {
        // Amazon has no hardware-sensor or research-only sources; research has every Android source.
        assertTrue(DeviceCollectionCapability.mayBeUnavailable(AndroidFlavour.amazon, AndroidCollectionSource.SENSOR_LIGHT))
        assertTrue(DeviceCollectionCapability.mayBeUnavailable(
            AndroidFlavour.open, AndroidCollectionSource.ACCESSIBILITY_INTERACTION))
        assertFalse(DeviceCollectionCapability.mayBeUnavailable(AndroidFlavour.amazon, AndroidCollectionSource.BATTERY))
        // A research phone may still lack a sensor, but never the battery or usage events.
        assertTrue(DeviceCollectionCapability.mayBeUnavailable(AndroidFlavour.research, AndroidCollectionSource.SENSOR_LIGHT))
        assertFalse(DeviceCollectionCapability.mayBeUnavailable(AndroidFlavour.research, AndroidCollectionSource.BATTERY))
        assertFalse(DeviceCollectionCapability.mayBeUnavailable(
            AndroidFlavour.research, AndroidCollectionSource.USAGE_EVENTS))
        // The App Store build lacks everything but Screen Time and Chronicle Diagnostics; the research build may lack device-dependent sources.
        assertTrue(DeviceCollectionCapability.mayBeUnavailable(IosBuild.app_store, IosCollectionSource.BATTERY))
        assertFalse(DeviceCollectionCapability.mayBeUnavailable(IosBuild.app_store, IosCollectionSource.SCREEN_TIME))
        assertTrue(DeviceCollectionCapability.mayBeUnavailable(IosBuild.research, IosCollectionSource.PEDOMETER))
        assertTrue("inactive for now", DeviceCollectionCapability.mayBeUnavailable(IosBuild.research, IosCollectionSource.HEALTHKIT))
        assertFalse(DeviceCollectionCapability.mayBeUnavailable(IosBuild.research, IosCollectionSource.BATTERY))
        assertTrue(DeviceCollectionCapability.collects(AndroidFlavour.open, AndroidCollectionSource.SENSOR_LIGHT))
        assertFalse(DeviceCollectionCapability.collects(IosBuild.app_store, IosCollectionSource.HEALTHKIT))
    }

    /**
     * A study left at its defaults asks the App Store iPhone build (the plain Screen Time app) for nothing it lacks;
     * otherwise that build tells every participant the study also asks for research-version data.
     */
    @Test fun onlySourcesTheAppStoreBuildCollectsStartEnabledOnAnIphone() {
        IosCollectionSource.entries.filter { IosBuild.app_store !in it.builds }.forEach { source ->
            assertFalse(source.id, source.defaultEnabled)
        }
        assertEquals(setOf(IosCollectionSource.SCREEN_TIME, IosCollectionSource.CHRONICLE_DIAGNOSTICS),
            CollectionSettings.defaults().ios.effectiveEnabledSources())
    }

    @Test fun healthConnectRecordTypesHaveStableWireIds() {
        assertEquals(
            listOf("steps", "distance", "heart_rate", "total_calories_burned", "active_calories_burned",
                "floors_climbed", "resting_heart_rate", "oxygen_saturation", "respiratory_rate", "sleep", "exercise",
                "heart_rate_variability", "body_temperature", "skin_temperature"),
            HealthConnectRecordType.entries.map { it.id },
        )
        assertEquals(HealthConnectRecordType.HEART_RATE, HealthConnectRecordType.fromId("heart_rate"))
        assertEquals(IosHealthKitQuantityType.STEP_COUNT,
            IosHealthKitQuantityType.fromIdentifier("HKQuantityTypeIdentifierStepCount"))
    }

    @Test fun cadenceBounds() {
        assertEquals(900L, CollectionCadence().intervalSeconds)
        assertEquals(0L, CollectionCadence().jitterSeconds)
        assertThrows { CollectionCadence(intervalSeconds = 0L) }
        assertThrows { CollectionCadence(intervalSeconds = 100L, jitterSeconds = -1L) }
        assertThrows { CollectionCadence(intervalSeconds = 100L, jitterSeconds = 101L) }
    }

    @Test fun interactionPolicyBounds() {
        val policy = InteractionPolicy()
        assertEquals(4, policy.gridRows)
        assertEquals(3, policy.gridCols)
        assertTrue(policy.captureClicks && policy.captureScrolls && policy.captureElementPosition)
        assertThrows { InteractionPolicy(gridRows = 0) }
        assertThrows { InteractionPolicy(gridCols = 0) }
    }
}

internal fun assertThrows(block: () -> Unit) {
    try {
        block()
    } catch (expected: IllegalArgumentException) {
        return
    }
    throw AssertionError("Expected IllegalArgumentException")
}
