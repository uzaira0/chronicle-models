package com.openlattice.chronicle.collection

import com.fasterxml.jackson.core.type.TypeReference
import com.openlattice.chronicle.android.AndroidSensorSetting
import com.openlattice.chronicle.android.AndroidSensorType
import com.openlattice.chronicle.study.StudySetting
import com.openlattice.chronicle.study.StudySettingType
import com.openlattice.chronicle.study.StudySettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime
import java.util.UUID

/**
 * Serialization round-trip and backward-compatibility tests for the collection contracts.
 */
class CollectionSerializationTest {

    private val json = TestMappers.json()
    private val smile = TestMappers.smile()

    private fun <T> roundTrip(value: T, clazz: Class<T>): T {
        val jsonText = json.writeValueAsString(value)
        val fromJson = json.readValue(jsonText, clazz)
        val fromSmile = smile.readValue(smile.writeValueAsBytes(value), clazz)
        assertEquals(fromJson, fromSmile)
        return fromJson
    }

    // ===== DTO round-trip =====

    @Test fun testCadenceRoundTrip() {
        val c = CollectionCadence(intervalSeconds = 120L, jitterSeconds = 30L)
        assertEquals(c, roundTrip(c, CollectionCadence::class.java))
    }

    @Test fun testInteractionPolicyRoundTrip() {
        val p = InteractionPolicy(
            gridRows = 6,
            gridCols = 4,
            captureClicks = true,
            captureScrolls = false,
            captureElementPosition = false,
        )
        assertEquals(p, roundTrip(p, InteractionPolicy::class.java))
        assertEquals(5, json.readTree(json.writeValueAsString(p)).size())
    }

    @Test fun testInteractionEventRoundTrip() {
        val click = AndroidInteractionEvent(
            id = "evt-1",
            timestamp = OffsetDateTime.parse("2026-06-18T12:00:00Z"),
            timezone = "UTC",
            eventType = InteractionEventType.CLICK,
            gridRows = 4,
            gridCols = 3,
            gridRow = 2,
            gridCol = 1,
            elementRole = "android.widget.Button",
            foregroundPackage = "com.example.app",
            positionSource = InteractionPositionSource.ACCESSIBILITY_NODE_BOUNDS,
            nodeBoundsLeft = 500,
            nodeBoundsTop = 900,
            nodeBoundsRight = 542,
            nodeBoundsBottom = 1168,
            displayId = 0,
            rawX = 521,
            rawY = 1034,
            screenWidth = 1080,
            screenHeight = 1920,
            screenDensityDpi = 420,
            normalizedX = 0.4827,
            normalizedY = 0.5391,
        )
        assertEquals(click, roundTrip(click, AndroidInteractionEvent::class.java))

        val scroll = click.copy(
            id = "evt-2",
            eventType = InteractionEventType.SCROLL,
            scrollDeltaX = -30,
            scrollDeltaY = 240,
            eventTimeMillis = 987_654L,
            episodeId = "ep-9",
            dwellMillisSincePrev = 350L,
            orientation = 1,
            screenDensityDpi = 420,
            scrollVelocityX = -85.5,
            scrollVelocityY = 684.0,
            scrollReversed = true,
        )
        assertEquals(scroll, roundTrip(scroll, AndroidInteractionEvent::class.java))

        // Grid-only mode: raw bounds, context, and legacy center fields are all omitted.
        val coarseOnly = click.copy(
            id = "evt-3",
            positionSource = null,
            nodeBoundsLeft = null,
            nodeBoundsTop = null,
            nodeBoundsRight = null,
            nodeBoundsBottom = null,
            displayId = null,
            rawX = null,
            rawY = null,
            screenWidth = null,
            screenHeight = null,
            screenDensityDpi = null,
            normalizedX = null,
            normalizedY = null,
        )
        assertEquals(coarseOnly, roundTrip(coarseOnly, AndroidInteractionEvent::class.java))
    }

    @Test fun testAudioActivityEventRoundTrip() {
        // Full Tier-2 media-session-change sample (attribution + device-audio state).
        val full = AndroidAudioActivityEvent(
            id = "aud-1",
            timestamp = OffsetDateTime.parse("2026-06-19T10:15:30Z"),
            timezone = "America/Chicago",
            eventType = AudioEventType.MEDIA_SESSION_CHANGE,
            audioActive = true,
            audioPackage = "com.spotify.music",
            contentType = AudioContentType.MUSIC,
            playbackState = AudioPlaybackState.PLAYING,
            outputRoute = AudioOutputRoute.BLUETOOTH,
            mediaVolume = 9,
            maxMediaVolume = 15,
            ringerMode = AudioRingerMode.NORMAL,
            dndActive = false,
            callActive = false,
        )
        assertEquals(full, roundTrip(full, AndroidAudioActivityEvent::class.java))

        // Headphone-disconnect route event, Tier-1-only (no listener grant → attribution null).
        val routeEvent = AndroidAudioActivityEvent(
            id = "aud-2",
            timestamp = OffsetDateTime.parse("2026-06-19T10:16:00Z"),
            timezone = "America/Chicago",
            eventType = AudioEventType.ROUTE_CHANGE,
            audioActive = false,
            outputRoute = AudioOutputRoute.WIRED_HEADPHONES,
            routeConnected = false,
            mediaVolume = 0,
            maxMediaVolume = 15,
            ringerMode = AudioRingerMode.VIBRATE,
        )
        assertEquals(routeEvent, roundTrip(routeEvent, AndroidAudioActivityEvent::class.java))
    }

    @Test fun testNotificationActivityEventRoundTrip() {
        val posted = AndroidNotificationActivityEvent(
            id = "notif-1",
            timestamp = OffsetDateTime.parse("2026-06-19T10:15:30Z"),
            timezone = "America/Chicago",
            eventType = NotificationEventType.POSTED,
            packageName = "com.whatsapp",
            category = "msg",
            ongoing = false,
            importance = 3,
        )
        assertEquals(posted, roundTrip(posted, AndroidNotificationActivityEvent::class.java))

        val removed = AndroidNotificationActivityEvent(
            id = "notif-2",
            timestamp = OffsetDateTime.parse("2026-06-19T10:17:00Z"),
            timezone = "America/Chicago",
            eventType = NotificationEventType.REMOVED,
            packageName = "com.google.android.gm",
        )
        assertEquals(removed, roundTrip(removed, AndroidNotificationActivityEvent::class.java))
    }

    @Test fun testAudioContentEventRoundTrip() {
        val content = AndroidAudioContentEvent(
            id = "audc-1",
            timestamp = OffsetDateTime.parse("2026-06-19T10:15:30Z"),
            timezone = "America/Chicago",
            audioPackage = "com.spotify.music",
            title = "Some Track",
            artist = "Some Artist",
            album = "Some Album",
            durationMillis = 213_000L,
            positionMillis = 42_000L,
        )
        assertEquals(content, roundTrip(content, AndroidAudioContentEvent::class.java))

        // Minimal: only the required package; all metadata absent.
        val minimal = AndroidAudioContentEvent(
            id = "audc-2",
            timestamp = OffsetDateTime.parse("2026-06-19T10:16:00Z"),
            timezone = "America/Chicago",
            audioPackage = "com.google.android.youtube",
        )
        assertEquals(minimal, roundTrip(minimal, AndroidAudioContentEvent::class.java))
    }

    @Test fun testSleepEventRoundTrip() {
        val segment = AndroidSleepEvent(
            id = "slp-1",
            timestamp = OffsetDateTime.parse("2026-06-19T07:00:00Z"),
            timezone = "America/Chicago",
            eventType = SleepEventType.SEGMENT,
            segmentStartMillis = 1_750_000_000_000L,
            segmentEndMillis = 1_750_028_800_000L,
            segmentStatus = SleepSegmentStatus.SUCCESSFUL,
        )
        assertEquals(segment, roundTrip(segment, AndroidSleepEvent::class.java))

        val classify = AndroidSleepEvent(
            id = "slp-2",
            timestamp = OffsetDateTime.parse("2026-06-19T03:10:00Z"),
            timezone = "America/Chicago",
            eventType = SleepEventType.CLASSIFY,
            confidence = 87,
            light = 2,
            motion = 0,
        )
        assertEquals(classify, roundTrip(classify, AndroidSleepEvent::class.java))
    }

    @Test fun testActivityRecognitionEventRoundTrip() {
        val periodic = AndroidActivityRecognitionEvent(
            id = "act-1",
            timestamp = OffsetDateTime.parse("2026-06-19T10:15:30Z"),
            timezone = "America/Chicago",
            activityType = DetectedActivityType.WALKING,
            confidence = 72,
        )
        assertEquals(periodic, roundTrip(periodic, AndroidActivityRecognitionEvent::class.java))

        val transition = AndroidActivityRecognitionEvent(
            id = "act-2",
            timestamp = OffsetDateTime.parse("2026-06-19T10:20:00Z"),
            timezone = "America/Chicago",
            activityType = DetectedActivityType.IN_VEHICLE,
            confidence = 95,
            transitionType = ActivityTransitionType.ENTER,
        )
        assertEquals(transition, roundTrip(transition, AndroidActivityRecognitionEvent::class.java))
    }

    @Test fun testHealthMetricEventRoundTrip() {
        val steps = AndroidHealthMetricEvent(
            id = "hc-1",
            timestamp = OffsetDateTime.parse("2026-06-19T10:15:30Z"),
            timezone = "America/Chicago",
            metricType = HealthMetricType.STEPS,
            value = 1234.0,
            unit = "count",
            startMillis = 1_750_000_000_000L,
            endMillis = 1_750_003_600_000L,
            sourcePackage = "com.google.android.apps.fitness",
        )
        assertEquals(steps, roundTrip(steps, AndroidHealthMetricEvent::class.java))

        val hr = AndroidHealthMetricEvent(
            id = "hc-2",
            timestamp = OffsetDateTime.parse("2026-06-19T10:16:00Z"),
            timezone = "America/Chicago",
            metricType = HealthMetricType.HEART_RATE,
            value = 64.0,
            unit = "bpm",
            startMillis = 1_750_003_600_000L,
            endMillis = 1_750_003_600_000L,
        )
        assertEquals(hr, roundTrip(hr, AndroidHealthMetricEvent::class.java))
    }

    @Test fun testConnectivityStateEventRoundTrip() {
        val wifi = AndroidConnectivityStateEvent(
            id = "con-1",
            timestamp = OffsetDateTime.parse("2026-06-19T10:15:30Z"),
            timezone = "America/Chicago",
            eventType = ConnectivityEventType.AVAILABLE,
            transport = NetworkTransport.WIFI,
            connected = true,
            metered = false,
            validated = true,
        )
        assertEquals(wifi, roundTrip(wifi, AndroidConnectivityStateEvent::class.java))

        val lost = AndroidConnectivityStateEvent(
            id = "con-2",
            timestamp = OffsetDateTime.parse("2026-06-19T10:18:00Z"),
            timezone = "America/Chicago",
            eventType = ConnectivityEventType.LOST,
            transport = NetworkTransport.NONE,
            connected = false,
        )
        assertEquals(lost, roundTrip(lost, AndroidConnectivityStateEvent::class.java))
    }

    @Test fun testAppNetworkUsageEventRoundTrip() {
        val usage = AndroidAppNetworkUsageEvent(
            id = "net-1",
            timestamp = OffsetDateTime.parse("2026-06-19T10:15:30Z"),
            timezone = "America/Chicago",
            packageName = "com.google.android.youtube",
            networkType = NetworkUsageType.CELLULAR,
            rxBytes = 41_943_040L,
            txBytes = 524_288L,
            bucketStartMillis = 1_750_000_000_000L,
            bucketEndMillis = 1_750_003_600_000L,
        )
        assertEquals(usage, roundTrip(usage, AndroidAppNetworkUsageEvent::class.java))
    }

    @Test fun testDeviceSettingsEventRoundTrip() {
        val full = AndroidDeviceSettingsEvent(
            id = "set-1",
            timestamp = OffsetDateTime.parse("2026-06-19T10:15:30Z"),
            timezone = "America/Chicago",
            darkMode = true,
            fontScale = 1.15f,
            accessibilityEnabled = false,
            dndActive = true,
            batterySaver = false,
            thermalStatus = ThermalStatus.NONE,
            autoRotate = true,
            locationServicesEnabled = true,
            storageFreeBytes = 12_884_901_888L,
            storageTotalBytes = 128_849_018_880L,
            screenBrightness = 200,
            screenBrightnessAuto = true,
            mediaVolume = 11,
            mediaVolumeMax = 15,
            ringVolume = 3,
            ringVolumeMax = 7,
            notificationVolume = 2,
            notificationVolumeMax = 7,
            alarmVolume = 5,
            alarmVolumeMax = 7,
            ringerMode = RingerMode.NORMAL,
        )
        assertEquals(full, roundTrip(full, AndroidDeviceSettingsEvent::class.java))

        // Partial snapshot: only the required identity fields populated.
        val minimal = AndroidDeviceSettingsEvent(
            id = "set-2",
            timestamp = OffsetDateTime.parse("2026-06-19T10:16:00Z"),
            timezone = "America/Chicago",
        )
        assertEquals(minimal, roundTrip(minimal, AndroidDeviceSettingsEvent::class.java))
    }

    @Test fun testSourceSettingsRoundTripInJsonAndSmile() {
        val android = AndroidSourceSetting(
            enabled = true,
            required = true,
            sensorPolicy = AndroidSensorSetting(sensors = setOf(AndroidSensorType.gyroscope), samplingRateHz = 20),
            consentEpoch = 3,
        )
        assertEquals(android, roundTrip(android, AndroidSourceSetting::class.java))
        val sensorText = json.writeValueAsString(android)
        assertFalse("the spec's AndroidSensorSetting carries no type id: $sensorText", sensorText.contains("@class"))
        val ios = IosSourceSetting(enabled = true, soundClassificationPolicy = IosSoundClassificationPolicy(10, 600))
        assertEquals(ios, roundTrip(ios, IosSourceSetting::class.java))
        val text = json.writeValueAsString(IosSourceSetting(enabled = false))
        assertFalse("absent options are not written: $text", text.contains("Policy") || text.contains("healthKit"))
    }

    @Test fun testCollectionSettingsRoundTripInJsonAndSmile() {
        val settings = CollectionSettings(
            android = AndroidCollectionSection(mapOf(
                AndroidCollectionSource.BATTERY to AndroidSourceSetting(enabled = true, collectionCadence = CollectionCadence(1800)),
                AndroidCollectionSource.HEALTH_CONNECT to AndroidSourceSetting(enabled = true,
                    healthConnectRecordTypes = setOf(HealthConnectRecordType.STEPS)),
            )),
            ios = IosCollectionSection(mapOf(IosCollectionSource.PEDOMETER to IosSourceSetting(enabled = true))),
            settingsVersion = 9,
        )
        assertEquals(settings, roundTrip(settings, CollectionSettings::class.java))
        val text = json.writeValueAsString(settings)
        assertTrue(text, text.contains("\"android_health_connect\"") && text.contains("\"steps\""))
        assertEquals(settings, json.readValue(text, StudySetting::class.java))
        val map = StudySettings(mapOf(StudySettingType.DataCollection to settings))
        assertEquals(map, json.readValue(json.writeValueAsString(map), object : TypeReference<StudySettings>() {}))
    }

    @Test fun testAcknowledgmentsRoundTripInJsonAndSmile() {
        val android = AndroidCollectionAcknowledgment(AndroidFlavour.research, setOf(AndroidCollectionSource.SLEEP_SEGMENTS),
            OffsetDateTime.parse("2026-12-03T08:00:00+01:00"), appVersion = "95")
        assertEquals(android, roundTrip(android, AndroidCollectionAcknowledgment::class.java))
        val entry = CollectionAcknowledgmentEntry.from(android, UUID.randomUUID(), "p", "d",
            recordedAt = OffsetDateTime.parse("2026-12-03T07:00:01Z"))
        assertEquals(entry, roundTrip(entry, CollectionAcknowledgmentEntry::class.java))
    }

    // ===== Validation surfaces through deserialization =====

    @Test
    fun testNegativeCadenceRejectedDuringDeserialization() {
        val payload = """{"intervalSeconds":-1,"jitterSeconds":0}"""
        assertThrows(Exception::class.java) {
            json.readValue(payload, CollectionCadence::class.java)
        }
    }

    @Test
    fun testUnsafeSensorPolicyRejectedDuringDeserialization() {
        listOf(
            """{"enabled":true,"sensorPolicy":{"sensors":[],"samplingRateHz":-10}}""",
            """{"enabled":true,"sensorPolicy":{"sensors":[],"dutyCycleActiveSeconds":500,"dutyCyclePeriodSeconds":300}}""",
        ).forEach { payload ->
            assertThrows(Exception::class.java) { json.readValue(payload, AndroidSourceSetting::class.java) }
        }
    }

    // ===== Secret-leakage guards =====

    @Test fun testSettingDtosNeverSerializeSecretFields() {
        val settings = CollectionSettings.defaults()
        listOf(settings, settings.androidProjection(), settings.iosProjection()).forEach { value ->
            val text = json.writeValueAsString(value).lowercase()
            assertFalse(text.contains("apikey"))
            assertFalse(text.contains("signingsecret"))
            assertFalse(text.contains("participantid"))
            assertFalse(text.contains("password"))
        }
    }
}
