package com.openlattice.chronicle.android

import com.openlattice.chronicle.collection.TestMappers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The hardware-sensor list is an operational report sent while a hardware sensor is on. It no longer carries the
 * screen: those fields are Settings History (AndroidDeviceSettingsEventTest).
 */
class AndroidDeviceSensorAvailabilityTest {
    private val json = TestMappers.json()
    private val smile = TestMappers.smile()

    private val report = AndroidDeviceSensorAvailability(availableSensors = setOf(AndroidSensorType.accelerometer))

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
    fun theReportCarriesNoScreenFields() {
        val node = json.readTree(json.writeValueAsString(report))
        for (field in listOf("screenWidthPixels", "screenHeightPixels", "screenDensityDpi", "displayRotation", "screenXdpi", "screenYdpi")) {
            assertNull(field, node.get(field))
        }
        assertEquals(report, smile.readValue(smile.writeValueAsBytes(report), AndroidDeviceSensorAvailability::class.java))
    }
}
