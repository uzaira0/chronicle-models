package com.openlattice.chronicle.android

import com.openlattice.chronicle.generated.MAX_CAPTURED_ZONE_LENGTH
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.OffsetDateTime
import java.util.*

public data class AndroidSensorSample(
        @field:NotNull(message = "Sample ID is required")
        val id: UUID,

        @field:NotNull(message = "Sensor type is required")
        val sensor: AndroidSensorType,

        @field:NotNull(message = "Timestamp is required")
        val timestamp: OffsetDateTime,

        @field:NotBlank(message = "Timezone is required")
        @field:Size(max = MAX_CAPTURED_ZONE_LENGTH, message = "Timezone exceeds maximum length")
        val timezone: String,

        val x: Float? = null,
        val y: Float? = null,
        val z: Float? = null,
        val w: Float? = null,
        val accuracy: Int? = null,

        val values: List<Float> = emptyList()
)
