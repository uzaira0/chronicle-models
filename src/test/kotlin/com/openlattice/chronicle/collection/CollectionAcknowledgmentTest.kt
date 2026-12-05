package com.openlattice.chronicle.collection

import com.fasterxml.jackson.databind.JsonMappingException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime
import java.util.UUID

/** Per-platform consent snapshots and the researcher-facing trail entry. */
class CollectionAcknowledgmentTest {
    private val json = TestMappers.json()
    private val at = OffsetDateTime.parse("2026-12-03T09:15:00-03:00")

    @Test fun anAndroidSnapshotRoundTripsWithWireIds() {
        val ack = AndroidCollectionAcknowledgment(
            flavour = AndroidFlavour.open,
            acknowledgedSources = setOf(AndroidCollectionSource.USAGE_EVENTS, AndroidCollectionSource.BATTERY),
            declinedSources = setOf(AndroidCollectionSource.SENSOR_LIGHT),
            unavailableSources = setOf(AndroidCollectionSource.SENSOR_GYROSCOPE),
            acknowledgedAt = at,
            trigger = ConsentTrigger.SETTINGS_CHANGE,
            settingsVersion = 4,
            decisionSeq = 7,
        )
        val text = json.writeValueAsString(ack)
        assertTrue(text, text.contains("\"android_usage_events\"") && text.contains("\"flavour\":\"open\""))
        assertEquals(ack, json.readValue(text, AndroidCollectionAcknowledgment::class.java))
        assertEquals(CollectionPlatform.android, ack.platform)
    }

    @Test fun anIosSnapshotRoundTrips() {
        val ack = IosCollectionAcknowledgment(
            build = IosBuild.app_store,
            acknowledgedSources = setOf(IosCollectionSource.SCREEN_TIME),
            unavailableSources = setOf(IosCollectionSource.BATTERY, IosCollectionSource.PEDOMETER),
            acknowledgedAt = at,
        )
        val text = json.writeValueAsString(ack)
        assertTrue(text, text.contains("\"build\":\"app_store\""))
        assertEquals(ack, json.readValue(text, IosCollectionAcknowledgment::class.java))
    }

    @Test fun aSnapshotAcceptsOnlyItsPlatformsIds() {
        val wrong = runCatching {
            json.readValue("""{"flavour":"open","acknowledgedSources":["ios_battery"],"acknowledgedAt":"2026-12-03T09:15:00Z"}""",
                AndroidCollectionAcknowledgment::class.java)
        }.exceptionOrNull()
        assertTrue(wrong.toString(), wrong is JsonMappingException)
        val old = runCatching {
            json.readValue("""{"build":"research","acknowledgedSources":["usage_events"],"acknowledgedAt":"2026-12-03T09:15:00Z"}""",
                IosCollectionAcknowledgment::class.java)
        }.exceptionOrNull()
        assertTrue(old.toString(), old is JsonMappingException)
    }

    @Test fun aSnapshotRecordsSomethingAndNoSourceTwice() {
        assertThrows { AndroidCollectionAcknowledgment(AndroidFlavour.open, emptySet(), at) }
        assertThrows {
            AndroidCollectionAcknowledgment(AndroidFlavour.open, setOf(AndroidCollectionSource.BATTERY), at,
                declinedSources = setOf(AndroidCollectionSource.BATTERY))
        }
        assertThrows {
            IosCollectionAcknowledgment(IosBuild.research, setOf(IosCollectionSource.PEDOMETER), at,
                unavailableSources = setOf(IosCollectionSource.PEDOMETER))
        }
        assertThrows {
            AndroidCollectionAcknowledgment(AndroidFlavour.open, setOf(AndroidCollectionSource.BATTERY), at,
                disclosureVersion = "v1")
        }
        assertThrows {
            AndroidCollectionAcknowledgment(AndroidFlavour.open, setOf(AndroidCollectionSource.BATTERY), at, decisionSeq = 0)
        }
    }

    /** A source the build does not collect is unavailable; it cannot be accepted, declined, or skipped as unavailable. */
    @Test fun theBuildDecidesWhatMayBeUnavailable() {
        // The Amazon build has no hardware-sensor sources: unavailable, never accepted.
        AndroidCollectionAcknowledgment(AndroidFlavour.amazon, emptySet(), at,
            unavailableSources = setOf(AndroidCollectionSource.SENSOR_LIGHT))
        assertThrows {
            AndroidCollectionAcknowledgment(AndroidFlavour.amazon, setOf(AndroidCollectionSource.SENSOR_LIGHT), at)
        }
        assertThrows {
            AndroidCollectionAcknowledgment(AndroidFlavour.amazon, emptySet(), at,
                declinedSources = setOf(AndroidCollectionSource.ACCESSIBILITY_INTERACTION))
        }
        // Every Android build collects the battery, so none may report it unavailable.
        assertThrows {
            AndroidCollectionAcknowledgment(AndroidFlavour.research, emptySet(), at,
                unavailableSources = setOf(AndroidCollectionSource.BATTERY))
        }
        // A research phone may lack a sensor.
        AndroidCollectionAcknowledgment(AndroidFlavour.research, emptySet(), at,
            unavailableSources = setOf(AndroidCollectionSource.SENSOR_PROXIMITY))
        // The App Store build collects only Screen Time.
        assertThrows { IosCollectionAcknowledgment(IosBuild.app_store, setOf(IosCollectionSource.BATTERY), at) }
        assertThrows {
            IosCollectionAcknowledgment(IosBuild.research, emptySet(), at, unavailableSources = setOf(IosCollectionSource.BATTERY))
        }
    }

    @Test fun theTrailEntryKeepsThePlatformBuildAndSources() {
        val ack = IosCollectionAcknowledgment(IosBuild.research, setOf(IosCollectionSource.SCREEN_TIME), at,
            declinedSources = setOf(IosCollectionSource.SOUND_CLASSIFICATION))
        val entry = CollectionAcknowledgmentEntry.from(ack, studyId = UUID.randomUUID(), participantId = "p-1",
            sourceRandomDeviceId = "device-1", recordedAt = OffsetDateTime.parse("2026-12-03T12:16:00Z"))
        assertEquals(CollectionPlatform.ios, entry.platform)
        assertEquals("research", entry.build)
        assertEquals(setOf<CollectionSource>(IosCollectionSource.SCREEN_TIME), entry.acknowledgedSources)
        val text = json.writeValueAsString(entry)
        assertTrue(text, text.contains("\"ios_sound_classification\""))
        assertEquals(entry, json.readValue(text, CollectionAcknowledgmentEntry::class.java))
        // One entry holds one platform's ids and one of that platform's builds.
        assertThrows { entry.copy(acknowledgedSources = setOf(AndroidCollectionSource.BATTERY)) }
        assertThrows { entry.copy(build = "open") }
        assertThrows { entry.copy(platform = CollectionPlatform.android) }
    }
}
