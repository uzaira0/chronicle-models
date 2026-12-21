package com.openlattice.chronicle.collection

import com.openlattice.chronicle.study.SharedDeviceUseAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime
import java.util.UUID

/** One request record per iOS source; device times and zones travel exactly as captured. */
class IosSourceRecordsTest {
    private val json = TestMappers.json()
    private val id = UUID.fromString("7d3f1c2a-0b4e-4f7a-9c11-2b6d8e9f0a13")
    private val at = OffsetDateTime.parse("2026-12-03T22:41:07.250+05:30")
    private val zone = "Asia/Kolkata"

    private inline fun <reified T : Any> roundTrips(record: T): String {
        val text = json.writeValueAsString(record)
        assertEquals(record, json.readValue(text, T::class.java))
        return text
    }

    @Test fun capturedZoneLengthCountsUtf16Units() {
        fun row(name: String) = IosBatteryEvent(id, at, name, state = IosBatteryState.unknown,
            lowPowerMode = false, observedBy = IosObservation.notification)
        for (name in listOf("a".repeat(100), "😀".repeat(50))) {
            roundTrips(row(name))
            assertThrows { row(name + "x") }
        }
    }

    @Test fun recordsKeepTheCapturedOffsetAndZone() {
        val text = roundTrips(IosBatteryEvent(id, at, zone, null, level = 0.42, state = IosBatteryState.charging,
            lowPowerMode = true, observedBy = IosObservation.notification))
        assertTrue(text, text.contains("2026-12-03T22:41:07.25+05:30") && text.contains("\"zone\":\"Asia/Kolkata\""))
    }

    /** Swift's Codable leaves a nil optional out of the JSON; each optional field the spec does not require reads as null. */
    @Test fun anOmittedOptionalFieldReadsAsAbsent() {
        val base = "\"recordId\":\"$id\",\"recordedAt\":\"2026-12-03T22:41:07.25+05:30\",\"zone\":\"$zone\""
        assertEquals(IosBatteryEvent(id, at, zone, state = IosBatteryState.unknown, lowPowerMode = false,
            observedBy = IosObservation.launch_snapshot),
            json.readValue("{$base,\"state\":\"unknown\",\"lowPowerMode\":false,\"observedBy\":\"launch_snapshot\"}",
                IosBatteryEvent::class.java))
        assertEquals(IosScreenStateEvent(id, at, zone, kind = IosScreenStateKind.monitoring, state = IosScreenState.started),
            json.readValue("{$base,\"kind\":\"monitoring\",\"state\":\"started\"}", IosScreenStateEvent::class.java))
        assertEquals(IosUserIdentificationPrompt(id, at, zone, promptedAt = at, answer = null,
            trigger = IosUserIdentificationTrigger.participant),
            json.readValue("{$base,\"promptedAt\":\"2026-12-03T22:41:07.25+05:30\"," +
                "\"trigger\":\"participant\"}", IosUserIdentificationPrompt::class.java))
    }

    @Test fun everyIosSourceHasItsOwnRecordClass() {
        val samples = everyRecord()
        assertEquals("one sample per record class", IosSourceRecord::class.sealedSubclasses.toSet(),
            samples.map { it::class }.toSet())
        samples.filter { it.source.active }.forEach { record ->
            assertEquals(record.source.requestSchema, record::class.java.simpleName)
        }
        // Every active iOS source but Screen Time and Chronicle Diagnostics (each uploads its own envelope) has
        // exactly one record class.
        assertEquals(IosCollectionSource.activeSources - IosCollectionSource.SCREEN_TIME - IosCollectionSource.CHRONICLE_DIAGNOSTICS,
            samples.map { it.source }.filter { it.active }.toSet())
        assertEquals("the planned HealthKit row", setOf(IosCollectionSource.HEALTHKIT),
            samples.map { it.source }.filterNot { it.active }.toSet())
    }

    private fun everyRecord(): List<IosSourceRecord> = listOf(
        IosScreenStateEvent(id, at, zone, null, IosScreenStateKind.display, IosScreenState.on, IosObservation.notification),
        IosMotionActivitySample(id, at, zone, null, at, IosMotionConfidence.low, true, false, false, false, false, false),
        IosPedometerBin(id, at, zone, null, at.minusMinutes(15), at, 10),
        IosBatteryEvent(id, at, zone, null, 0.5, IosBatteryState.unplugged, false, IosObservation.launch_snapshot),
        IosNetworkPathEvent(id, at, zone, null, IosNetworkPathStatus.unsatisfied, emptySet(), false, false),
        IosSoundClassificationWindow(id, at, zone, null, at, 15, emptyList()),
        IosUserIdentificationPrompt(id, at, zone, null, at, null, null,
            IosUserIdentificationTrigger.shortcuts_action, null),
        IosHealthKitSample(id, at, zone, null, IosHealthKitQuantityType.STEP_COUNT, at, at, 1.0, "count", "com.apple.health"),
    )

    @Test fun everyRecordRoundTrips() {
        everyRecord().forEach { assertEquals(it, json.readValue(json.writeValueAsString(it), it::class.java)) }
        roundTrips(IosScreenStateEvent(id, at, zone, "1.0 (7)", IosScreenStateKind.lock, IosScreenState.unlocked,
            IosObservation.launch_snapshot))
        roundTrips(IosMotionActivitySample(id, at, zone, null, startDate = at.minusMinutes(3),
            confidence = IosMotionConfidence.high, stationary = false, walking = true, running = false,
            automotive = false, cycling = false, unknown = false))
        roundTrips(IosPedometerBin(id, at, zone, null, binStart = at.minusMinutes(15), binEnd = at, steps = 1200,
            distanceMeters = 830.5, floorsAscended = null, floorsDescended = null, averageActivePace = 0.71))
        val path = roundTrips(IosNetworkPathEvent(id, at, zone, null, IosNetworkPathStatus.satisfied,
            setOf(IosNetworkInterface.wifi, IosNetworkInterface.other), isExpensive = false, isConstrained = true))
        assertTrue(path, path.contains("\"isExpensive\":false") && path.contains("\"isConstrained\":true"))
        roundTrips(IosSoundClassificationWindow(id, at, zone, null, windowStart = at, windowSeconds = 15,
            labels = listOf(IosSoundLabel("speech", 0.81), IosSoundLabel("music", 0.12))))
        roundTrips(IosUserIdentificationPrompt(id, at, zone, null, promptedAt = at, answeredAt = at.plusSeconds(40),
            answer = SharedDeviceUseAnswer.SOMEONE_ELSE, trigger = IosUserIdentificationTrigger.device_activity_threshold,
            thresholdMinutes = 30))
        val healthKit = roundTrips(IosHealthKitSample(id, at, zone, null, IosHealthKitQuantityType.HEART_RATE,
            startDate = at.minusMinutes(1), endDate = at, value = 64.0, unit = "count/min",
            sourceBundleId = "com.apple.health.81C2"))
        assertTrue(healthKit, healthKit.contains("\"HKQuantityTypeIdentifierHeartRate\""))
        roundTrips(IosScreenStateEvent(id, at, zone, null, IosScreenStateKind.monitoring, IosScreenState.started, null))
        val display = roundTrips(IosScreenStateEvent(id, at, zone, null, IosScreenStateKind.display, IosScreenState.off,
            IosObservation.notification))
        assertTrue(display, display.contains("\"state\":\"off\""))
    }

    @Test fun screenStateRowsPairEachKindWithItsStates() {
        assertThrows { IosScreenStateEvent(id, at, zone, null, IosScreenStateKind.display, IosScreenState.locked, IosObservation.notification) }
        assertThrows { IosScreenStateEvent(id, at, zone, null, IosScreenStateKind.lock, IosScreenState.on, IosObservation.notification) }
        assertThrows { IosScreenStateEvent(id, at, zone, null, IosScreenStateKind.monitoring, IosScreenState.started, IosObservation.notification) }
        assertThrows { IosScreenStateEvent(id, at, zone, null, IosScreenStateKind.lock, IosScreenState.locked, null) }
    }

    @Test fun userIdentificationAnswersAreConsistent() {
        assertThrows {
            IosUserIdentificationPrompt(id, at, zone, null, at, answeredAt = null, answer = SharedDeviceUseAnswer.STUDY_PARTICIPANT,
                trigger = IosUserIdentificationTrigger.participant, thresholdMinutes = null)
        }
        assertThrows {
            IosUserIdentificationPrompt(id, at, zone, null, at, answeredAt = at, answer = null,
                trigger = IosUserIdentificationTrigger.participant, thresholdMinutes = null)
        }
        assertThrows {
            IosUserIdentificationPrompt(id, at, zone, null, at, answeredAt = at, answer = SharedDeviceUseAnswer.STUDY_PARTICIPANT,
                trigger = IosUserIdentificationTrigger.device_activity_threshold, thresholdMinutes = null)
        }
        assertThrows {
            IosUserIdentificationPrompt(id, at, zone, null, at, answeredAt = at, answer = SharedDeviceUseAnswer.STUDY_PARTICIPANT,
                trigger = IosUserIdentificationTrigger.shortcuts_action, thresholdMinutes = 30)
        }
    }

    @Test fun userIdentificationPreservesAReversedWallClockAnswer() {
        val answeredAt = at.minusSeconds(1)
        roundTrips(IosUserIdentificationPrompt(id, answeredAt, zone, null, at, answeredAt,
            SharedDeviceUseAnswer.STUDY_PARTICIPANT, IosUserIdentificationTrigger.participant))
    }

    @Test fun measuresAreBounded() {
        assertThrows { IosBatteryEvent(id, at, zone, null, 1.01, IosBatteryState.full, false, IosObservation.notification) }
        assertThrows { IosPedometerBin(id, at, zone, null, at, at, 0, null, null, null, null) }
        assertThrows { IosPedometerBin(id, at, zone, null, at.minusMinutes(1), at, -1, null, null, null, null) }
        assertThrows { IosHealthKitSample(id, at, zone, null, IosHealthKitQuantityType.STEP_COUNT, at, at.minusSeconds(1), 1.0, "count", "x") }
        assertThrows { IosSoundLabel("speech", 1.5) }
        assertThrows { IosSoundClassificationWindow(id, at, zone, null, at, 0, emptyList()) }
        assertThrows { IosBatteryEvent(id, at, " ", null, null, IosBatteryState.unknown, false, IosObservation.launch_snapshot) }
        assertThrows { IosBatteryEvent(id, at, zone, "", null, IosBatteryState.unknown, false, IosObservation.launch_snapshot) }
    }
}
