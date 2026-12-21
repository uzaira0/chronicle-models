package com.openlattice.chronicle.collection

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.openlattice.chronicle.generated.MAX_CAPTURED_ZONE_LENGTH
import com.openlattice.chronicle.study.SharedDeviceUseAnswer
import java.time.OffsetDateTime
import java.util.UUID

/**
 * One uploaded row of an iOS source other than ios_screen_time (whose upload is the ScreenTimeUsageEnvelope). Each
 * class is the [IosCollectionSource.requestSchema] of exactly one source, posted only to that source's upload path.
 *
 * [recordedAt] carries the device time with the device's UTC offset at that moment and [zone] the device's IANA
 * zone id, both exactly as captured; the server stores them as sent.
 */
public sealed interface IosSourceRecord {
    /** Row id the phone assigns once; a retried batch carries the same id and the server stores it once. */
    public val recordId: UUID
    public val recordedAt: OffsetDateTime
    public val zone: String

    /** Collector app version recorded with this row at capture; null when unknown. */
    public val producerVersion: String?

    /** The one source this record belongs to. */
    @get:JsonIgnore
    public val source: IosCollectionSource
}

private fun IosSourceRecord.requireRecordFields() {
    require(zone.isNotBlank() && zone.length <= MAX_CAPTURED_ZONE_LENGTH) { "zone must be a non-blank IANA zone id: '$zone'" }
    requireProducerVersion(producerVersion)
}

/** How an iOS state row was observed: a change notification, or the state read when the app launched or resumed. */
public enum class IosObservation { notification, launch_snapshot }

public enum class IosScreenStateKind { display, lock, monitoring }

public enum class IosScreenState(public val kind: IosScreenStateKind) {
    on(IosScreenStateKind.display),
    off(IosScreenStateKind.display),
    locked(IosScreenStateKind.lock),
    unlocked(IosScreenStateKind.lock),
    started(IosScreenStateKind.monitoring),
    stopped(IosScreenStateKind.monitoring),
}

/**
 * ios_screen_state: a display or lock change from the Darwin notifications `com.apple.iokit.hid.displayStatus` and
 * `com.apple.springboard.lockstate`, cross-checked with protected-data availability. `monitoring` rows mark when
 * observation started and stopped, so coverage gaps are explicit; they carry no [observedBy].
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class IosScreenStateEvent(
    override val recordId: UUID,
    override val recordedAt: OffsetDateTime,
    override val zone: String,
    override val producerVersion: String? = null,
    val kind: IosScreenStateKind,
    val state: IosScreenState,
    /** Absent on monitoring rows; an iPhone leaves the key out rather than sending null. */
    val observedBy: IosObservation? = null,
) : IosSourceRecord {
    @get:JsonIgnore
    override val source: IosCollectionSource get() = IosCollectionSource.SCREEN_STATE

    init {
        requireRecordFields()
        require(state.kind == kind) { "A $kind row cannot have state $state" }
        require((kind == IosScreenStateKind.monitoring) == (observedBy == null)) {
            "observedBy is set for display and lock rows and absent for monitoring rows"
        }
    }
}

public enum class IosMotionConfidence { low, medium, high }

/** ios_motion_activity: one CMMotionActivity from CMMotionActivityManager.queryActivityStarting. */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class IosMotionActivitySample(
    override val recordId: UUID,
    override val recordedAt: OffsetDateTime,
    override val zone: String,
    override val producerVersion: String? = null,
    val startDate: OffsetDateTime,
    val confidence: IosMotionConfidence,
    val stationary: Boolean,
    val walking: Boolean,
    val running: Boolean,
    val automotive: Boolean,
    val cycling: Boolean,
    val unknown: Boolean,
) : IosSourceRecord {
    @get:JsonIgnore
    override val source: IosCollectionSource get() = IosCollectionSource.MOTION_ACTIVITY

    init {
        requireRecordFields()
    }
}

/** ios_pedometer: CMPedometer.queryPedometerData(from:to:) for one bin. Optional measures are null when iOS gives none. */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class IosPedometerBin(
    override val recordId: UUID,
    override val recordedAt: OffsetDateTime,
    override val zone: String,
    override val producerVersion: String? = null,
    val binStart: OffsetDateTime,
    val binEnd: OffsetDateTime,
    val steps: Long,
    val distanceMeters: Double? = null,
    val floorsAscended: Int? = null,
    val floorsDescended: Int? = null,
    /** Seconds per meter (CMPedometerData.averageActivePace). */
    val averageActivePace: Double? = null,
) : IosSourceRecord {
    @get:JsonIgnore
    override val source: IosCollectionSource get() = IosCollectionSource.PEDOMETER

    init {
        requireRecordFields()
        require(binEnd.isAfter(binStart)) { "binEnd must be after binStart" }
        require(steps >= 0) { "steps must be non-negative: $steps" }
        require(distanceMeters == null || distanceMeters >= 0) { "distanceMeters must be non-negative" }
        require(floorsAscended == null || floorsAscended >= 0) { "floorsAscended must be non-negative" }
        require(floorsDescended == null || floorsDescended >= 0) { "floorsDescended must be non-negative" }
        require(averageActivePace == null || averageActivePace >= 0) { "averageActivePace must be non-negative" }
    }
}

public enum class IosBatteryState { unknown, unplugged, charging, full }

/**
 * ios_battery: UIDevice.batteryLevel and batteryState with ProcessInfo.isLowPowerModeEnabled. iOS has no
 * temperature, voltage, health or plug type, so none is recorded.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class IosBatteryEvent(
    override val recordId: UUID,
    override val recordedAt: OffsetDateTime,
    override val zone: String,
    override val producerVersion: String? = null,
    /** UIDevice.batteryLevel in 0..1; absent (null) when iOS reports the level unknown. */
    val level: Double? = null,
    val state: IosBatteryState,
    val lowPowerMode: Boolean,
    val observedBy: IosObservation,
) : IosSourceRecord {
    @get:JsonIgnore
    override val source: IosCollectionSource get() = IosCollectionSource.BATTERY

    init {
        requireRecordFields()
        require(level == null || level in 0.0..1.0) { "level must be in 0..1: $level" }
    }
}

public enum class IosNetworkPathStatus { satisfied, unsatisfied, requiresConnection }

public enum class IosNetworkInterface { wifi, cellular, wiredEthernet, loopback, other }

/** ios_network_path: one NWPathMonitor path update. */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class IosNetworkPathEvent(
    override val recordId: UUID,
    override val recordedAt: OffsetDateTime,
    override val zone: String,
    override val producerVersion: String? = null,
    val status: IosNetworkPathStatus,
    val interfaces: Set<IosNetworkInterface>,
    val isExpensive: Boolean,
    val isConstrained: Boolean,
) : IosSourceRecord {
    @get:JsonIgnore
    override val source: IosCollectionSource get() = IosCollectionSource.NETWORK_PATH

    init {
        requireRecordFields()
    }
}

/** One SNClassifierIdentifier.version1 label and its confidence. */
public data class IosSoundLabel(
    val identifier: String,
    val confidence: Double,
) {
    init {
        require(identifier.isNotBlank() && identifier.length <= 128) { "identifier must be 1-128 characters" }
        require(confidence in 0.0..1.0) { "confidence must be in 0..1: $confidence" }
    }
}

/** ios_sound_classification: SNClassifySoundRequest over one duty-cycled microphone window. No audio is kept. */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class IosSoundClassificationWindow(
    override val recordId: UUID,
    override val recordedAt: OffsetDateTime,
    override val zone: String,
    override val producerVersion: String? = null,
    val windowStart: OffsetDateTime,
    val windowSeconds: Int,
    val labels: List<IosSoundLabel>,
) : IosSourceRecord {
    @get:JsonIgnore
    override val source: IosCollectionSource get() = IosCollectionSource.SOUND_CLASSIFICATION

    init {
        requireRecordFields()
        require(windowSeconds in 1..60) { "windowSeconds must be between 1 and 60: $windowSeconds" }
        require(labels.size <= MAX_SOUND_LABELS) { "at most $MAX_SOUND_LABELS labels per window" }
    }

    public companion object {
        public const val MAX_SOUND_LABELS: Int = 512
    }
}

public enum class IosUserIdentificationTrigger { device_activity_threshold, shortcuts_action, participant }

/**
 * ios_user_identification (Shared Device Use): the in-app question of who is using the phone. [answer] holds the
 * exact English string of [SharedDeviceUseAnswer] in every language; [answer] and [answeredAt] are null exactly when
 * the prompt went unanswered; [thresholdMinutes] is set exactly when DeviceActivityMonitor's threshold triggered the prompt.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class IosUserIdentificationPrompt(
    override val recordId: UUID,
    override val recordedAt: OffsetDateTime,
    override val zone: String,
    override val producerVersion: String? = null,
    val promptedAt: OffsetDateTime,
    /** Raw device wall time, which can precede promptedAt after a clock change. Absent exactly when unanswered. */
    val answeredAt: OffsetDateTime? = null,
    val answer: SharedDeviceUseAnswer? = null,
    val trigger: IosUserIdentificationTrigger,
    /** Absent (null) unless the usage threshold triggered the prompt. */
    val thresholdMinutes: Int? = null,
) : IosSourceRecord {
    @get:JsonIgnore
    override val source: IosCollectionSource get() = IosCollectionSource.USER_IDENTIFICATION

    init {
        requireRecordFields()
        require((answer == null) == (answeredAt == null)) {
            "answer and answeredAt are absent exactly when the prompt went unanswered"
        }
        require((trigger == IosUserIdentificationTrigger.device_activity_threshold) == (thresholdMinutes != null)) {
            "thresholdMinutes is set exactly when the usage threshold triggered the prompt"
        }
        require(thresholdMinutes == null || thresholdMinutes >= 1) { "thresholdMinutes must be positive" }
    }
}

/** ios_healthkit: one HKQuantitySample of a quantity type the study lists. [recordId] is HKSample.uuid. */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class IosHealthKitSample(
    override val recordId: UUID,
    override val recordedAt: OffsetDateTime,
    override val zone: String,
    override val producerVersion: String? = null,
    val typeIdentifier: IosHealthKitQuantityType,
    val startDate: OffsetDateTime,
    val endDate: OffsetDateTime,
    /** The quantity in [unit]. */
    val value: Double,
    /** HKUnit.unitString the value is expressed in. */
    val unit: String,
    /** HKSource.bundleIdentifier of the app or device that wrote the sample. */
    val sourceBundleId: String,
) : IosSourceRecord {
    @get:JsonIgnore
    override val source: IosCollectionSource get() = IosCollectionSource.HEALTHKIT

    init {
        requireRecordFields()
        require(!endDate.isBefore(startDate)) { "endDate must not precede startDate" }
        require(unit.isNotBlank() && unit.length <= 64) { "unit must be 1-64 characters" }
        require(sourceBundleId.isNotBlank() && sourceBundleId.length <= 255) { "sourceBundleId must be 1-255 characters" }
    }
}
