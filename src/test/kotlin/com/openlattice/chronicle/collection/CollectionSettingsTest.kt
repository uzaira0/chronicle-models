package com.openlattice.chronicle.collection

import com.openlattice.chronicle.android.AndroidSensorSetting
import com.openlattice.chronicle.android.AndroidSensorType
import com.openlattice.chronicle.study.AppUsageSurveySetting
import com.openlattice.chronicle.study.StudyFeature
import com.openlattice.chronicle.study.StudySetting
import com.openlattice.chronicle.study.StudySettingType
import com.openlattice.chronicle.study.StudySettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The DataCollection setting: an android section and an ios section, each with only its own platform's sources. */
class CollectionSettingsTest {
    private val json = TestMappers.json()

    private fun settings(android: String = "{}", ios: String = "{}"): CollectionSettings = json.readValue(
        """{"@class":"com.openlattice.chronicle.collection.CollectionSettings","version":3,"settingsVersion":4,
           "android":{"sources":$android},"ios":{"sources":$ios}}""",
        CollectionSettings::class.java,
    )

    // ===== Effective settings and defaults =====

    @Test fun existingSurveySettingsKeepIphoneSurveysOffUntilEnabled() {
        val legacy = """{"@class":"com.openlattice.chronicle.study.AppUsageSurveySetting","appUsageFrequency":"HOURLY"}"""
        val survey = json.readValue(legacy, AppUsageSurveySetting::class.java)
        assertFalse(survey.iosEnabled)
        assertEquals("HOURLY", survey.appUsageFrequency.name)
        val enabled = survey.copy(iosEnabled = true)
        assertEquals(enabled, json.readValue(json.writeValueAsString(enabled), AppUsageSurveySetting::class.java))
    }

    @Test fun anOmittedSourceTakesItsOntologyDefault() {
        val defaults = CollectionSettings.defaults()
        assertEquals(AndroidCollectionSource.activeSources, defaults.android.effectiveSources().keys)
        assertEquals(IosCollectionSource.activeSources, defaults.ios.effectiveSources().keys)
        defaults.android.effectiveSources().forEach { (source, setting) ->
            assertEquals(source.id, source.defaultEnabled, setting.enabled)
            assertFalse(source.id, setting.required)
        }
        defaults.ios.effectiveSources().forEach { (source, setting) -> assertEquals(source.id, source.defaultEnabled, setting.enabled) }
        assertEquals(CollectionSettings.CURRENT_VERSION, defaults.version)
        assertEquals(3, CollectionSettings.CURRENT_VERSION)
        assertEquals(CollectionSettings.INITIAL_SETTINGS_VERSION, defaults.settingsVersion)
    }

    @Test fun effectiveSettingsCarryExactlyTheOptionsEachSourceAccepts() {
        val android = CollectionSettings.defaults().android.effectiveSources()
        assertEquals(CollectionCadence.DEFAULT_COLLECTION, android.getValue(AndroidCollectionSource.BATTERY).collectionCadence)
        assertEquals(AndroidSensorSetting(sensors = setOf(AndroidSensorType.light)),
            android.getValue(AndroidCollectionSource.SENSOR_LIGHT).sensorPolicy)
        assertEquals(InteractionPolicy.DEFAULT, android.getValue(AndroidCollectionSource.ACCESSIBILITY_INTERACTION).interactionPolicy)
        assertEquals(emptySet<HealthConnectRecordType>(),
            android.getValue(AndroidCollectionSource.HEALTH_CONNECT).healthConnectRecordTypes)
        val usage = android.getValue(AndroidCollectionSource.USAGE_EVENTS)
        assertNull(usage.collectionCadence)
        assertNull(usage.sensorPolicy)
        assertNull(usage.interactionPolicy)
        assertNull(usage.healthConnectRecordTypes)
        val ios = CollectionSettings.defaults().ios.effectiveSources()
        assertEquals(IosPedometerPolicy(binSeconds = 900), ios.getValue(IosCollectionSource.PEDOMETER).pedometerPolicy)
        assertEquals(IosSoundClassificationPolicy(windowSeconds = 15, periodSeconds = 300),
            ios.getValue(IosCollectionSource.SOUND_CLASSIFICATION).soundClassificationPolicy)
        assertEquals(IosUserIdentificationPolicy(thresholdMinutes = 30),
            ios.getValue(IosCollectionSource.USER_IDENTIFICATION).userIdentificationPolicy)
        assertEquals(true, ios.getValue(IosCollectionSource.SCREEN_STATE).keepRunningWithLocation)
        assertNull(ios.getValue(IosCollectionSource.BATTERY).pedometerPolicy)
        assertNull(ios.getValue(IosCollectionSource.BATTERY).keepRunningWithLocation)
        // ios_healthkit is inactive for now: no device receives it, and its option keeps the planned shape.
        assertFalse(IosCollectionSource.HEALTHKIT in ios.keys)
        assertEquals(emptySet<IosHealthKitQuantityType>(),
            CollectionSettings.defaults().ios.effectiveSettings(IosCollectionSource.HEALTHKIT).healthKitQuantityTypes)
    }

    @Test fun explicitSettingsWinOverDefaults() {
        val parsed = settings(
            android = """{"android_battery":{"enabled":false},"android_sensor_light":{"enabled":true,"required":true,
                "sensorPolicy":{"sensors":["light"],"samplingRateHz":10}}}""",
            ios = """{"ios_pedometer":{"enabled":true,"pedometerPolicy":{"binSeconds":300}},
                "ios_screen_state":{"enabled":true,"keepRunningWithLocation":false}}""",
        )
        assertFalse(parsed.android.effectiveSources().getValue(AndroidCollectionSource.BATTERY).enabled)
        val light = parsed.android.effectiveSources().getValue(AndroidCollectionSource.SENSOR_LIGHT)
        assertTrue(light.enabled && light.required)
        assertEquals(10, light.sensorPolicy!!.samplingRateHz)
        assertEquals(IosPedometerPolicy(300), parsed.ios.effectiveSources().getValue(IosCollectionSource.PEDOMETER).pedometerPolicy)
        assertEquals(false, parsed.ios.effectiveSources().getValue(IosCollectionSource.SCREEN_STATE).keepRunningWithLocation)
        assertEquals(setOf(AndroidCollectionSource.SENSOR_LIGHT), parsed.android.effectiveRequiredSources())
        assertTrue(AndroidCollectionSource.BATTERY !in parsed.android.effectiveEnabledSources())
        assertTrue(AndroidCollectionSource.SENSOR_LIGHT in parsed.android.effectiveEnabledSources())
        assertTrue(parsed.writeErrors().isEmpty())
    }

    // ===== Write-time validation =====

    @Test fun aSectionRejectsTheOtherPlatformsIdsNamingTheIdAndSection() {
        val parsed = settings(android = """{"ios_battery":{"enabled":true}}""", ios = """{"android_battery":{"enabled":true}}""")
        val errors = parsed.writeErrors()
        assertTrue(errors.toString(), errors.any { "ios_battery" in it && "android section" in it })
        assertTrue(errors.toString(), errors.any { "android_battery" in it && "ios section" in it })
        assertThrows { parsed.requireWritable() }
        // A reader still gets a usable setting: the misplaced ids are simply not sources of that section.
        assertTrue(parsed.android.sources.isEmpty() && parsed.ios.sources.isEmpty())
    }

    @Test fun aSectionRejectsUnknownIdsNamingTheIdAndSection() {
        val errors = settings(ios = """{"ios_location":{"enabled":true}}""", android = """{"usage_events":{"enabled":true}}""")
            .writeErrors()
        assertTrue(errors.toString(), errors.any { "ios_location" in it && "ios section" in it })
        assertTrue(errors.toString(), errors.any { "usage_events" in it && "android section" in it })
    }

    @Test fun aSourceAcceptsOnlyTheOptionFieldsTheOntologyListsForIt() {
        val errors = settings(
            android = """{"android_usage_events":{"enabled":true,"collectionCadence":{"intervalSeconds":60}},
                "android_battery":{"enabled":true,"pedometerPolicy":{"binSeconds":300}}}""",
            ios = """{"ios_battery":{"enabled":true,"healthKitQuantityTypes":[]}}""",
        ).writeErrors()
        assertTrue(errors.toString(), errors.any { "android_usage_events" in it && "collectionCadence" in it })
        assertTrue(errors.toString(), errors.any { "android_battery" in it && "pedometerPolicy" in it })
        assertTrue(errors.toString(), errors.any { "ios_battery" in it && "healthKitQuantityTypes" in it })
        assertEquals(3, errors.size)
    }

    @Test fun aReservedSourceCannotBeEnabled() {
        val errors = settings(android = """{"android_location":{"enabled":true}}""").writeErrors()
        assertTrue(errors.toString(), errors.single().contains("android_location"))
        val healthKit = settings(ios = """{"ios_healthkit":{"enabled":true,"healthKitQuantityTypes":["HKQuantityTypeIdentifierStepCount"]}}""")
            .writeErrors()
        assertTrue(healthKit.toString(), healthKit.single().contains("ios_healthkit"))
        assertTrue(settings(android = """{"android_location":{"enabled":false}}""").writeErrors().isEmpty())
    }

    @Test fun aSensorPolicyNamesOnlyItsOwnSensor() {
        val errors = settings(
            android = """{"android_sensor_light":{"enabled":true,"sensorPolicy":{"sensors":["accelerometer"]}}}""",
        ).writeErrors()
        assertTrue(errors.toString(), errors.single().contains("android_sensor_light"))
    }

    @Test fun anAndroidSensorPolicyOutsideTheSafeRangeIsRejectedAtConstruction() {
        listOf(0, AndroidSourceSetting.MAX_SENSOR_SAMPLING_RATE_HZ + 1).forEach { rate ->
            assertThrows { AndroidSourceSetting(enabled = true, sensorPolicy = AndroidSensorSetting(samplingRateHz = rate)) }
        }
        assertThrows {
            AndroidSourceSetting(enabled = true,
                sensorPolicy = AndroidSensorSetting(dutyCycleActiveSeconds = 400, dutyCyclePeriodSeconds = 300))
        }
        assertThrows { AndroidSourceSetting(enabled = true, sensorPolicy = AndroidSensorSetting(dutyCyclePeriodSeconds = 0)) }
    }

    @Test fun iosPoliciesAreBounded() {
        assertThrows { IosPedometerPolicy(binSeconds = 59) }
        assertThrows { IosSoundClassificationPolicy(windowSeconds = 0) }
        assertThrows { IosSoundClassificationPolicy(windowSeconds = 61, periodSeconds = 600) }
        assertThrows { IosSoundClassificationPolicy(windowSeconds = 30, periodSeconds = 59) }
        assertThrows { IosUserIdentificationPolicy(thresholdMinutes = 0) }
        assertThrows { IosUserIdentificationPolicy(thresholdMinutes = 1441) }
    }

    @Test fun writesNeverCarryConsentEpochs() {
        val parsed = settings(android = """{"android_battery":{"enabled":true,"consentEpoch":3}}""")
        assertEquals(1, parsed.withoutConsentEpochs().android.sources.getValue(AndroidCollectionSource.BATTERY).consentEpoch)
    }

    // ===== Device projections =====

    @Test fun eachPlatformReadsOnlyItsOwnProjection() {
        val parsed = settings(android = """{"android_battery":{"enabled":false}}""", ios = """{"ios_battery":{"enabled":false}}""")
        val android = parsed.projection(CollectionPlatform.android) as AndroidCollectionSettings
        assertEquals(4, android.settingsVersion)
        assertEquals(CollectionSettings.CURRENT_VERSION, android.version)
        assertEquals(parsed.android.effectiveSources(), android.sources)
        val ios = parsed.projection(CollectionPlatform.ios) as IosCollectionSettings
        assertEquals(parsed.ios.effectiveSources(), ios.sources)
        val text = json.writeValueAsString(android)
        assertTrue(text, text.contains("\"platform\":\"android\""))
        assertFalse(text, text.contains("ios_"))
        assertEquals(android, json.readValue(text, PlatformCollectionSettings::class.java))
        assertEquals(ios, json.readValue(json.writeValueAsString(ios), PlatformCollectionSettings::class.java))
        assertEquals(android, json.readValue(text, AndroidCollectionSettings::class.java))
    }

    /** The phones read the silence form length and the Original Chronicle switch from their settings response. */
    @Test fun phoneSettingsCarryTheSilenceFormLengthAndTheOriginalChronicleSwitch() {
        val android = AndroidCollectionSettings(3, 2, emptyMap(), silentAfterHours = 48, originalChronicle = true)
        val text = json.writeValueAsString(android)
        assertTrue(text, text.contains("\"silentAfterHours\":48") && text.contains("\"originalChronicle\":true"))
        assertEquals(android, json.readValue(text, PlatformCollectionSettings::class.java))
        val ios = IosCollectionSettings(3, 2, emptyMap(), silentAfterHours = 24, originalChronicle = true)
        assertEquals(ios, json.readValue(json.writeValueAsString(ios), IosCollectionSettings::class.java))
        val plain = json.readValue("""{"platform":"android","version":3,"settingsVersion":2,"sources":{}}""",
            AndroidCollectionSettings::class.java)
        assertNull(plain.silentAfterHours)
        assertFalse(plain.originalChronicle)
        val off = json.writeValueAsString(AndroidCollectionSettings(3, 2, emptyMap()))
        assertFalse("an absent silence form is left out", off.contains("silentAfterHours"))
        assertTrue(off, off.contains("\"originalChronicle\":false"))
    }

    @Test fun aDeviceIgnoresSourcesAndFieldsItDoesNotKnow() {
        val read = json.readValue(
            """{"platform":"android","version":3,"settingsVersion":2,"futureField":1,"sources":{
                "android_battery":{"enabled":true,"consentEpoch":2,"futureOption":{"x":1}},
                "android_future_source":{"enabled":true,"somethingNew":[1,2]}}}""",
            AndroidCollectionSettings::class.java,
        )
        assertEquals(setOf(AndroidCollectionSource.BATTERY), read.sources.keys)
        assertEquals(2, read.sources.getValue(AndroidCollectionSource.BATTERY).consentEpoch)
        val ios = json.readValue(
            """{"platform":"ios","version":3,"settingsVersion":1,"sources":{"ios_future":{"enabled":true},
                "ios_battery":{"enabled":true}}}""",
            PlatformCollectionSettings::class.java,
        ) as IosCollectionSettings
        assertEquals(setOf(IosCollectionSource.BATTERY), ios.sources.keys)
    }

    // ===== Study settings =====

    @Test fun theSettingRoundTripsAsThePolymorphicStudySetting() {
        val parsed = settings(android = """{"android_battery":{"enabled":true,"required":true,
            "collectionCadence":{"intervalSeconds":1800,"jitterSeconds":0}}}""")
        val text = json.writeValueAsString(StudySettings(mapOf(StudySettingType.DataCollection to parsed)))
        assertTrue(text, text.contains("com.openlattice.chronicle.collection.CollectionSettings"))
        val restored = json.readValue(text, StudySettings::class.java)
        assertEquals(parsed, restored.collection())
        assertEquals(parsed, json.readValue(json.writeValueAsString(parsed), StudySetting::class.java))
    }

    @Test fun aMissingSectionIsAnError() {
        val missing = runCatching {
            json.readValue("""{"version":3,"android":{"sources":{}}}""", CollectionSettings::class.java)
        }.exceptionOrNull()
        assertTrue(missing.toString(), missing is com.fasterxml.jackson.databind.JsonMappingException)
    }

    @Test fun studySettingsHoldOnlyCollectionSettingsUnderDataCollection() {
        assertEquals(CollectionSettings.defaults(), StudySettings().collection())
        assertThrows { StudySettings(mapOf(StudySettingType.DataCollection to AppUsageSurveySetting())) }
    }

    @Test fun switchingDataCollectionOffKeepsOnlyOperationalDiagnostics() {
        val all = StudySettings(mapOf(StudySettingType.DataCollection to CollectionSettings.defaults()))
        val off = collectionSettingsForFeatures(all, emptySet()).collection()
        assertEquals(setOf(AndroidCollectionSource.UPLOAD_DIAGNOSTICS), off.android.effectiveEnabledSources())
        assertEquals(setOf(IosCollectionSource.CHRONICLE_DIAGNOSTICS), off.ios.effectiveEnabledSources())
        val on = collectionSettingsForFeatures(all, setOf(StudyFeature.CHRONICLE_DATA_COLLECTION.name)).collection()
        assertEquals(CollectionSettings.defaults().android.effectiveEnabledSources(), on.android.effectiveEnabledSources())
    }
}
