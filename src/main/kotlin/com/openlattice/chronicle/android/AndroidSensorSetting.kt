package com.openlattice.chronicle.android

import com.openlattice.chronicle.generated.CollectionDefaultValues

/**
 * Sampling policy of one hardware-sensor source (the `sensorPolicy` of an android_sensor_* [com.openlattice.chronicle.collection.AndroidSourceSetting]).
 * It is a plain nested object on the wire, with no `@class` type id; it is not a study setting of its own.
 */
public data class AndroidSensorSetting(
        val sensors: Set<AndroidSensorType> = emptySet(),
        val samplingRateHz: Int = CollectionDefaultValues.SENSOR_RATE_HZ,
        val dutyCycleActiveSeconds: Int = CollectionDefaultValues.SENSOR_DUTY_ACTIVE_SECONDS,
        val dutyCyclePeriodSeconds: Int = CollectionDefaultValues.SENSOR_DUTY_PERIOD_SECONDS
) {
    public companion object {
        public val NO_SENSORS: AndroidSensorSetting = AndroidSensorSetting()
    }
}
