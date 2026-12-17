package com.openlattice.chronicle.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.OffsetDateTime

/**
 * Equality compares both operands in full: a non-empty instance never equals an empty one,
 * and the reverse comparison never indexes past the shorter list.
 */
class ChronicleDataEqualityTest {

    private val sample = ChronicleUsageEvent(
        appPackageName = "com.example.app",
        interactionType = "Activity Resumed",
        timestamp = OffsetDateTime.parse("2026-01-01T00:00:00Z"),
        timezone = "UTC",
        user = "u",
        applicationLabel = "Example",
    )

    @Test
    fun aNonEmptyInstanceIsNotEqualToAnEmptyOne() {
        assertNotEquals(ChronicleData(listOf(sample)), ChronicleData(listOf()))
    }

    @Test
    fun anEmptyInstanceIsNotEqualToANonEmptyOne() {
        assertNotEquals(ChronicleData(listOf()), ChronicleData(listOf(sample)))
    }

    @Test
    fun equalContentsRemainEqual() {
        assertEquals(ChronicleData(listOf(sample)), ChronicleData(listOf(sample)))
    }
}
