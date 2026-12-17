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
 * A device's reported hardware/display capability profile (the `sensor_availability` module).
 *
 * [availableSensors] lists every modeled [AndroidSensorType] the device has, checked whether or not any sensor module
 * is enabled; a type missing from it is one the device lacks. Besides that list, this report carries the device's **static
 * display context** — screen resolution + density + natural display rotation + exact physical pixels per inch on each
 * axis (so the physical screen size is `screenWidthPixels / screenXdpi` by `screenHeightPixels / screenYdpi` inches,
 * in the reported rotation). That context is
 * what makes raw on-screen pixel coordinates (e.g. from `interaction_events`) and orientation
 * signals (e.g. from `sensor_screen_orientation`) interpretable, so it is captured here **at
 * least once** as a general device-capability report, independent of whether any pixel-capturing
 * module is enabled. The display fields are nullable + additive (older clients omit them; old
 * servers ignore them via `@JsonIgnoreProperties`).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class AndroidDeviceSensorAvailability(
    val availableSensors: Set<AndroidSensorType> = emptySet(),
    /** Display width in pixels at report time (`DisplayMetrics.widthPixels`); null if unavailable. */
    val screenWidthPixels: Int? = null,
    /** Display height in pixels at report time (`DisplayMetrics.heightPixels`); null if unavailable. */
    val screenHeightPixels: Int? = null,
    /** Display density in DPI (`DisplayMetrics.densityDpi`); null if unavailable. */
    val screenDensityDpi: Int? = null,
    /** Display rotation as a `Surface.ROTATION_*` ordinal (0..3); null if unavailable. */
    val displayRotation: Int? = null,
    /**
     * Exact physical pixels per inch along the screen's X axis (`DisplayMetrics.xdpi`), unlike the density bucket in
     * [screenDensityDpi]; null if unavailable or reported by an app that predates it.
     */
    val screenXdpi: Float? = null,
    /** Exact physical pixels per inch along the screen's Y axis (`DisplayMetrics.ydpi`); null if unavailable. */
    val screenYdpi: Float? = null,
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
    val screenWidthPixels: Int? = null,
    val screenHeightPixels: Int? = null,
    val screenDensityDpi: Int? = null,
    val displayRotation: Int? = null,
    val screenXdpi: Float? = null,
    val screenYdpi: Float? = null,
    val interactionPointerCaptureCapability: InteractionPointerCaptureCapability? = null,
    val reportedAt: OffsetDateTime? = null,
) {
    public constructor(participantId: String, randomDeviceId: String, availability: AndroidDeviceSensorAvailability) :
        this(
            participantId, randomDeviceId, availability.availableSensors,
            availability.screenWidthPixels, availability.screenHeightPixels, availability.screenDensityDpi,
            availability.displayRotation, availability.screenXdpi, availability.screenYdpi,
            availability.interactionPointerCaptureCapability, availability.reportedAt,
        )
}
