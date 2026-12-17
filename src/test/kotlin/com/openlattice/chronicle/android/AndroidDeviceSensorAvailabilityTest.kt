package com.openlattice.chronicle.android

import com.openlattice.chronicle.collection.TestMappers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The availability report carries the display context that makes pixel coordinates interpretable: resolution,
 * density bucket, rotation, and the exact physical pixels per inch on each axis, from which the screen's physical
 * size follows (width / xdpi by height / ydpi inches).
 */
class AndroidDeviceSensorAvailabilityTest {
    private val json = TestMappers.json()
    private val smile = TestMappers.smile()

    private val report = AndroidDeviceSensorAvailability(
        availableSensors = setOf(AndroidSensorType.accelerometer),
        screenWidthPixels = 1080,
        screenHeightPixels = 2400,
        screenDensityDpi = 420,
        displayRotation = 1,
        screenXdpi = 409.432f,
        screenYdpi = 411.891f,
    )

    @Test
    fun identityIsOnlyOnStudyReads() {
        for (mapper in listOf(json, smile)) {
            val upload = mapper.readTree(mapper.writeValueAsBytes(report))
            val read = mapper.readTree(mapper.writeValueAsBytes(StudySensorAvailability("p1", "d1", report)))
            assertNull(upload.get("participantId"))
            assertNull(upload.get("randomDeviceId"))
            assertEquals("p1", read.path("participantId").textValue())
            assertEquals("d1", read.path("randomDeviceId").textValue())
            assertEquals(upload.size() + 2, read.size())
            upload.fields().forEachRemaining { (key, value) -> assertEquals(value, read.get(key)) }
        }
    }

    @Test
    fun theExactPixelsPerInchSurviveJsonAndSmile() {
        val text = json.writeValueAsString(report)
        val node = json.readTree(text)
        assertEquals(409.432, node.path("screenXdpi").asDouble(), 1e-3)
        assertEquals(411.891, node.path("screenYdpi").asDouble(), 1e-3)
        assertEquals(report, json.readValue(text, AndroidDeviceSensorAvailability::class.java))
        assertEquals(report, smile.readValue(smile.writeValueAsBytes(report), AndroidDeviceSensorAvailability::class.java))
    }

    @Test
    fun aReportFromAnAppWithoutThePixelsPerInchReadsThemAsUnknown() {
        val older = json.readValue(
            """{"participantId":"p1","randomDeviceId":"d1","availableSensors":["accelerometer"],
               "screenWidthPixels":1080,"screenHeightPixels":2400,"screenDensityDpi":420,"displayRotation":0}""",
            AndroidDeviceSensorAvailability::class.java,
        )
        assertEquals(1080, older.screenWidthPixels)
        assertNull(older.screenXdpi)
        assertNull(older.screenYdpi)
    }
}
