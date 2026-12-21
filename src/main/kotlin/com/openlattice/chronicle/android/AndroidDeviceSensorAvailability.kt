package com.openlattice.chronicle.android

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import java.time.OffsetDateTime

/** Why Chronicle cannot passively report the participant's exact pointer coordinates. */
public enum class InteractionPointerCaptureCapability {
    /** This OS predates AccessibilityService generic MotionEvent observation (API 34). */
    PLATFORM_API_UNAVAILABLE,

    /** The OS API exists, but selecting the touchscreen source prevents delivery to applications. */
    REQUIRES_INPUT_INTERCEPTION,
}

/**
 * The phone's hardware-sensor list (operational report, POST .../android/sensors/availability), sent only while the
 * study has at least one hardware sensor on. It is no longer a study setting: the screen size, density, exact pixels per
 * inch and rotation it used to carry are Settings History fields (AndroidDeviceSettingsEvent).
 *
 * [availableSensors] lists every modeled [AndroidSensorType] the device has; a type missing from it is one the device
 * lacks.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class AndroidDeviceSensorAvailability(
    val availableSensors: Set<AndroidSensorType> = emptySet(),
    /**
     * Device/API-specific reason exact finger coordinates are unavailable to Chronicle's
     * non-interfering collector. Null on older clients that did not report this capability.
     */
    val interactionPointerCaptureCapability: InteractionPointerCaptureCapability? = null,
    val reportedAt: OffsetDateTime? = null
)

/** Study reads add the identifiers resolved by the server, keeping the dashboard response flat. */
public data class StudySensorAvailability(
    val participantId: String,
    val randomDeviceId: String,
    val availableSensors: Set<AndroidSensorType>,
    val interactionPointerCaptureCapability: InteractionPointerCaptureCapability? = null,
    val reportedAt: OffsetDateTime? = null,
) {
    public constructor(participantId: String, randomDeviceId: String, availability: AndroidDeviceSensorAvailability) :
        this(
            participantId, randomDeviceId, availability.availableSensors,
            availability.interactionPointerCaptureCapability, availability.reportedAt,
        )
}
