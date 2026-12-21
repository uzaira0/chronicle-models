package com.openlattice.chronicle.collection

import com.openlattice.chronicle.android.ChronicleUsageEventType
import com.openlattice.chronicle.android.fromInteractionType
import com.openlattice.chronicle.android.originalChronicleInteractionType
import com.openlattice.chronicle.android.usageInteractionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Each supported Android usage event belongs to one data type. Unknown events must never inherit consent. */
class UsageEventRoutingTest {
    @Test fun userInteractionAndChooserActionAreAppUsage() {
        assertEquals(AndroidCollectionSource.USAGE_EVENTS, usageLogSource(7, originalChronicle = false))
        assertEquals(AndroidCollectionSource.USAGE_EVENTS, usageLogSource(9, originalChronicle = false))
    }

    @Test fun unknownTypesAreNotStored() {
        for (type in listOf(-1, 32, 33, 64, 999, 0x10001, Int.MAX_VALUE)) {
            assertNull("type $type", usageLogSource(type, originalChronicle = false))
            assertNull("type $type under Original Chronicle", usageLogSource(type, originalChronicle = true))
        }
    }

    @Test fun notificationSeenAndInterruptionAreNotifications() {
        assertEquals(AndroidCollectionSource.NOTIFICATIONS, usageLogSource(10, originalChronicle = false))
        assertEquals(AndroidCollectionSource.NOTIFICATIONS, usageLogSource(12, originalChronicle = false))
    }

    @Test fun foregroundServiceClassIsAbsentUnderOriginalChronicle() {
        for (type in listOf(19, 20)) {
            assertEquals(AndroidCollectionSource.USAGE_EVENTS, usageLogSource(type, originalChronicle = true))
            assertNull(appUsageServiceClass(type, "org.example.PlaybackService", originalChronicle = true))
            assertEquals("org.example.PlaybackService", appUsageServiceClass(type, "org.example.PlaybackService", originalChronicle = false))
        }
        assertNull("only 19 and 20 keep a class on App Usage rows", appUsageServiceClass(1, "org.example.Main", false))
    }

    @Test fun originalChronicleKeepsEveryUsageLogTypeInAppUsage() {
        for (type in 0..31) assertEquals("type $type", AndroidCollectionSource.USAGE_EVENTS, usageLogSource(type, true))
    }

    @Test fun inAppSectionsNamesOnlyActivityRowsWhileOn() {
        for (type in listOf(1, 2, 23)) {
            assertEquals("org.example.Main", inAppSection(type, "org.example.Main", inAppSectionsOn = true))
            assertNull(inAppSection(type, "org.example.Main", inAppSectionsOn = false))
        }
        assertNull(inAppSection(19, "org.example.PlaybackService", inAppSectionsOn = true))
        assertNull(inAppSection(1, "", inAppSectionsOn = true))
    }

    @Test fun rowModelsAgreeWithTheRouting() {
        val log = (0..31).groupBy { usageLogSource(it, originalChronicle = false) }
        assertEquals(AndroidSystemEvent.USAGE_LOG_TYPES, log.getValue(AndroidCollectionSource.DEVICE_LIFECYCLE).toSet())
        assertEquals(AndroidNotificationEntry.USAGE_LOG_TYPES, log.getValue(AndroidCollectionSource.NOTIFICATIONS).toSet())
        assertEquals(setOf(5), log.getValue(AndroidCollectionSource.DEVICE_SETTINGS).toSet())
        assertEquals(
            AndroidSystemEvent.CHRONICLE_CODES,
            ChronicleUsageEventType.entries.map { it.value }
                .filter { usageSnapshotSource("android", it) == AndroidCollectionSource.DEVICE_LIFECYCLE }.toSet(),
        )
        assertEquals(setOf(1, 2, 23), ACTIVITY_CLASS_USAGE_LOG_TYPES)
        assertEquals(setOf(19, 20), SERVICE_CLASS_USAGE_LOG_TYPES)
        assertEquals(setOf(11), STANDBY_BUCKET_USAGE_LOG_TYPES)
    }

    @Test fun combinedFileCarriesUsageLogAndChangeRowsButNotLowMemoryOrNewSystemRows() {
        val combined = COMBINED_FILE_ROW_TYPES.values.flatten().toSet()
        assertEquals((0..31).toSet(), combined.filter { it < 0x10000 }.toSet())
        val chronicleRows = ChronicleUsageEventType.entries.map { it.value }.filter { it >= 0x10000 }
        for (code in chronicleRows) {
            val owner = usageSnapshotSource("android", code)
            val expected = owner in setOf(AndroidCollectionSource.BATTERY, AndroidCollectionSource.CONNECTIVITY,
                AndroidCollectionSource.DEVICE_SETTINGS)
            assertEquals("code $code of $owner", expected, code in combined)
        }
    }

    /** Upstream chronicle-android e31f21b UsageEventsChronicleSensor.mapImportance, line for line. */
    @Test fun originalChronicleFileUsesPreviousChronicleSpellings() {
        val upstream = mapOf(
            2 to "Activity Paused", 1 to "Activity Resumed", 23 to "Activity Stopped", 17 to "Keyguard Shown",
            18 to "Keyguard Hidden", 19 to "Foreground Service Start", 20 to "Foreground Service Stop",
            7 to "User Interaction", 15 to "Screen Interactive", 16 to "Screen Non-interactive",
            8 to "Shortcut Invocation", 26 to "Device Shutdown", 27 to "Device Startup", 5 to "Configuration Change",
            0 to "None",
        )
        for (type in 0..31) {
            val expected = upstream[type] ?: "Unknown importance: $type"
            assertEquals("type $type", expected, originalChronicleInteractionType(type))
            assertEquals(type, fromInteractionType(originalChronicleInteractionType(type)))
        }
    }

    @Test fun interactionNamesRoundTrip() {
        val types = (0..31) + ChronicleUsageEventType.entries.map { it.value }.filter { it >= 0x10000 }
        for (type in types) assertEquals(usageInteractionType(type), type, fromInteractionType(usageInteractionType(type)))
        assertEquals("Unknown importance: 40", usageInteractionType(40))
        assertEquals(40, fromInteractionType("Unknown importance: 40"))
    }
}

@RunWith(Parameterized::class)
class UsageEventConsentTest(private val type: Int, private val expected: AndroidCollectionSource) {
    @Test fun ownsThisUsageLogEntry() {
        assertEquals(expected, usageLogSource(type, originalChronicle = false))
        assertNull("usage-log types are not Chronicle rows", usageSnapshotSource("android", type))
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "type {0} belongs to {1}")
        fun cases(): List<Array<Any>> = buildList {
            fun expect(source: AndroidCollectionSource, vararg types: Int) {
                types.forEach { add(arrayOf(it, source)) }
            }
            expect(AndroidCollectionSource.USAGE_EVENTS, 1, 2, 23, 19, 20, 7, 9, 0, 6, 11, 13, 14, 8)
            expect(AndroidCollectionSource.USAGE_EVENTS, 3, 4, 21, 22, 24, 25, 30, 31)
            expect(AndroidCollectionSource.DEVICE_LIFECYCLE, 15, 16, 17, 18, 26, 27, 28, 29)
            expect(AndroidCollectionSource.DEVICE_SETTINGS, 5)
            expect(AndroidCollectionSource.NOTIFICATIONS, 10, 12)
        }
    }
}

@RunWith(Parameterized::class)
class UsageSnapshotSourceTest(private val type: ChronicleUsageEventType, private val owner: AndroidCollectionSource) {
    @Test fun eachChronicleRowHasOneOwner() {
        assertEquals(owner, usageSnapshotSource("android", type.value))
        assertNull(usageSnapshotSource("other.app", type.value))
        assertNull("Chronicle rows are not usage-log entries", usageLogSource(type.value, originalChronicle = false))
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} belongs to {1}")
        fun cases(): List<Array<Any>> = listOf(
            arrayOf(ChronicleUsageEventType.BATTERY_CHARGING, AndroidCollectionSource.BATTERY),
            arrayOf(ChronicleUsageEventType.BATTERY_DISCHARGING, AndroidCollectionSource.BATTERY),
            arrayOf(ChronicleUsageEventType.BATTERY_LOW, AndroidCollectionSource.BATTERY),
            arrayOf(ChronicleUsageEventType.BATTERY_OKAY, AndroidCollectionSource.BATTERY),
            arrayOf(ChronicleUsageEventType.NETWORK_CONNECTED, AndroidCollectionSource.CONNECTIVITY),
            arrayOf(ChronicleUsageEventType.NETWORK_DISCONNECTED, AndroidCollectionSource.CONNECTIVITY),
            arrayOf(ChronicleUsageEventType.AIRPLANE_MODE_ON, AndroidCollectionSource.CONNECTIVITY),
            arrayOf(ChronicleUsageEventType.AIRPLANE_MODE_OFF, AndroidCollectionSource.CONNECTIVITY),
            arrayOf(ChronicleUsageEventType.POWER_SAVE_MODE_ON, AndroidCollectionSource.DEVICE_SETTINGS),
            arrayOf(ChronicleUsageEventType.POWER_SAVE_MODE_OFF, AndroidCollectionSource.DEVICE_SETTINGS),
            arrayOf(ChronicleUsageEventType.LOW_MEMORY, AndroidCollectionSource.DEVICE_LIFECYCLE),
            arrayOf(ChronicleUsageEventType.USER_BACKGROUND, AndroidCollectionSource.DEVICE_LIFECYCLE),
            arrayOf(ChronicleUsageEventType.USER_FOREGROUND, AndroidCollectionSource.DEVICE_LIFECYCLE),
            arrayOf(ChronicleUsageEventType.WORK_PROFILE_AVAILABLE, AndroidCollectionSource.DEVICE_LIFECYCLE),
            arrayOf(ChronicleUsageEventType.WORK_PROFILE_UNAVAILABLE, AndroidCollectionSource.DEVICE_LIFECYCLE),
            arrayOf(ChronicleUsageEventType.CLOCK_SET_MANUALLY, AndroidCollectionSource.DEVICE_LIFECYCLE),
            arrayOf(ChronicleUsageEventType.DOZE_ENTERED, AndroidCollectionSource.DEVICE_LIFECYCLE),
            arrayOf(ChronicleUsageEventType.DOZE_EXITED, AndroidCollectionSource.DEVICE_LIFECYCLE),
            arrayOf(ChronicleUsageEventType.ANDROID_UPDATED, AndroidCollectionSource.DEVICE_LIFECYCLE),
        )
    }
}
