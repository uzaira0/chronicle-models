package com.openlattice.chronicle.collection

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import com.openlattice.chronicle.android.AndroidSensorSetting
import com.openlattice.chronicle.generated.CollectionDefaultValues

/**
 * One source's entry in a platform section of [CollectionSettings]. Besides [enabled], [required] and
 * [consentEpoch] an entry carries only the option fields its source lists in the ontology `options`
 * ([CollectionSource.options]); [CollectionSettings.writeErrors] rejects any other. Device readers ignore fields
 * they do not know, so a newer server can add options.
 */
public sealed interface SourceSetting {
    /** Whether the source collects. A privacy-sensitive source is never enabled implicitly. */
    public val enabled: Boolean

    /**
     * Meaningful only when [enabled]: a required source must be accepted to take part, and an explicit decline of
     * it halts the participant's collection. An optional source is the participant's to accept or decline.
     */
    public val required: Boolean

    /** Server-derived: the settings revision that last reset consent for this source. Ignored on writes. */
    public val consentEpoch: Int

    /** The option fields this entry sets. */
    public fun presentOptions(): Set<CollectionSourceOption>

    public fun withEnabled(enabled: Boolean): SourceSetting

    public fun withConsentEpoch(consentEpoch: Int): SourceSetting
}

/** One Android source's entry in the android section. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public data class AndroidSourceSetting(
    override val enabled: Boolean,
    override val required: Boolean = false,
    /** Collection interval; only interval-gated sources accept it. */
    val collectionCadence: CollectionCadence? = null,
    /** Sampling rate and duty cycle of the source's one hardware sensor; only android_sensor_* sources accept it. */
    val sensorPolicy: AndroidSensorSetting? = null,
    /** Which accessibility interactions are recorded; only android_accessibility_interaction accepts it. */
    val interactionPolicy: InteractionPolicy? = null,
    /** Health Connect record types the study reads; only android_health_connect accepts it. Empty reads nothing. */
    val healthConnectRecordTypes: Set<HealthConnectRecordType>? = null,
    override val consentEpoch: Int = CollectionSettings.INITIAL_SETTINGS_VERSION,
) : SourceSetting {
    init {
        require(consentEpoch > 0) { "consentEpoch must be positive: $consentEpoch" }
        sensorPolicy?.let { policy ->
            require(policy.samplingRateHz in 1..MAX_SENSOR_SAMPLING_RATE_HZ) {
                "sensorPolicy.samplingRateHz must be between 1 and $MAX_SENSOR_SAMPLING_RATE_HZ: ${policy.samplingRateHz}"
            }
            require(policy.dutyCycleActiveSeconds >= 0) {
                "sensorPolicy.dutyCycleActiveSeconds must be non-negative: ${policy.dutyCycleActiveSeconds}"
            }
            require(policy.dutyCyclePeriodSeconds > 0) {
                "sensorPolicy.dutyCyclePeriodSeconds must be positive: ${policy.dutyCyclePeriodSeconds}"
            }
            require(policy.dutyCycleActiveSeconds <= policy.dutyCyclePeriodSeconds) {
                "sensorPolicy.dutyCycleActiveSeconds (${policy.dutyCycleActiveSeconds}) must not exceed " +
                    "dutyCyclePeriodSeconds (${policy.dutyCyclePeriodSeconds})"
            }
        }
    }

    override fun presentOptions(): Set<CollectionSourceOption> =
        listOfNotNull(
            CollectionSourceOption.COLLECTION_CADENCE.takeIf { collectionCadence != null },
            CollectionSourceOption.SENSOR_POLICY.takeIf { sensorPolicy != null },
            CollectionSourceOption.INTERACTION_POLICY.takeIf { interactionPolicy != null },
            CollectionSourceOption.HEALTH_CONNECT_RECORD_TYPES.takeIf { healthConnectRecordTypes != null },
        ).toSet()

    override fun withEnabled(enabled: Boolean): AndroidSourceSetting = copy(enabled = enabled)

    override fun withConsentEpoch(consentEpoch: Int): AndroidSourceSetting = copy(consentEpoch = consentEpoch)

    /** This entry as [source] runs it: every option the source accepts filled in, every other option dropped. */
    public fun effectiveFor(source: AndroidCollectionSource): AndroidSourceSetting {
        val options = source.options
        return copy(
            collectionCadence = if (CollectionSourceOption.COLLECTION_CADENCE in options) {
                collectionCadence ?: CollectionCadence.DEFAULT_COLLECTION
            } else null,
            sensorPolicy = if (CollectionSourceOption.SENSOR_POLICY in options) {
                sensorPolicy ?: AndroidSensorSetting(sensors = setOfNotNull(source.sensorType))
            } else null,
            interactionPolicy = if (CollectionSourceOption.INTERACTION_POLICY in options) {
                interactionPolicy ?: InteractionPolicy.DEFAULT
            } else null,
            healthConnectRecordTypes = if (CollectionSourceOption.HEALTH_CONNECT_RECORD_TYPES in options) {
                healthConnectRecordTypes ?: emptySet()
            } else null,
        )
    }

    public companion object {
        /** Android's normal-rate sensor ceiling; prevents zero-period/max-speed collection. */
        public const val MAX_SENSOR_SAMPLING_RATE_HZ: Int = 200

        /** The setting a study that omits [source] gets. */
        @JvmStatic
        public fun defaultFor(source: AndroidCollectionSource): AndroidSourceSetting =
            AndroidSourceSetting(enabled = source.defaultEnabled).effectiveFor(source)
    }
}

/** One iOS source's entry in the ios section. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public data class IosSourceSetting(
    override val enabled: Boolean,
    override val required: Boolean = false,
    /** Pedometer bin length; only ios_pedometer accepts it. */
    val pedometerPolicy: IosPedometerPolicy? = null,
    /** Microphone window and period; only ios_sound_classification accepts it. */
    val soundClassificationPolicy: IosSoundClassificationPolicy? = null,
    /** Usage threshold that triggers the prompt; only ios_user_identification accepts it. */
    val userIdentificationPolicy: IosUserIdentificationPolicy? = null,
    /** HealthKit quantity types the study reads; only ios_healthkit accepts it. Empty reads nothing. */
    val healthKitQuantityTypes: Set<IosHealthKitQuantityType>? = null,
    /**
     * Only ios_screen_state accepts it: keep the app running with background location so screen and lock changes are
     * seen while the app is not in use. Every position is discarded in the location callback and never stored,
     * queued, logged or uploaded. Off, changes are seen only while the app runs and monitoring rows mark the gaps.
     */
    val keepRunningWithLocation: Boolean? = null,
    override val consentEpoch: Int = CollectionSettings.INITIAL_SETTINGS_VERSION,
) : SourceSetting {
    init {
        require(consentEpoch > 0) { "consentEpoch must be positive: $consentEpoch" }
    }

    override fun presentOptions(): Set<CollectionSourceOption> =
        listOfNotNull(
            CollectionSourceOption.PEDOMETER_POLICY.takeIf { pedometerPolicy != null },
            CollectionSourceOption.SOUND_CLASSIFICATION_POLICY.takeIf { soundClassificationPolicy != null },
            CollectionSourceOption.USER_IDENTIFICATION_POLICY.takeIf { userIdentificationPolicy != null },
            CollectionSourceOption.HEALTH_KIT_QUANTITY_TYPES.takeIf { healthKitQuantityTypes != null },
            CollectionSourceOption.KEEP_RUNNING_WITH_LOCATION.takeIf { keepRunningWithLocation != null },
        ).toSet()

    override fun withEnabled(enabled: Boolean): IosSourceSetting = copy(enabled = enabled)

    override fun withConsentEpoch(consentEpoch: Int): IosSourceSetting = copy(consentEpoch = consentEpoch)

    /** This entry as [source] runs it: every option the source accepts filled in, every other option dropped. */
    public fun effectiveFor(source: IosCollectionSource): IosSourceSetting {
        val options = source.options
        return copy(
            pedometerPolicy = if (CollectionSourceOption.PEDOMETER_POLICY in options) {
                pedometerPolicy ?: IosPedometerPolicy()
            } else null,
            soundClassificationPolicy = if (CollectionSourceOption.SOUND_CLASSIFICATION_POLICY in options) {
                soundClassificationPolicy ?: IosSoundClassificationPolicy()
            } else null,
            userIdentificationPolicy = if (CollectionSourceOption.USER_IDENTIFICATION_POLICY in options) {
                userIdentificationPolicy ?: IosUserIdentificationPolicy()
            } else null,
            healthKitQuantityTypes = if (CollectionSourceOption.HEALTH_KIT_QUANTITY_TYPES in options) {
                healthKitQuantityTypes ?: emptySet()
            } else null,
            keepRunningWithLocation = if (CollectionSourceOption.KEEP_RUNNING_WITH_LOCATION in options) {
                keepRunningWithLocation ?: CollectionDefaultValues.IOS_KEEP_RUNNING_WITH_LOCATION
            } else null,
        )
    }

    public companion object {
        /** The setting a study that omits [source] gets. */
        @JvmStatic
        public fun defaultFor(source: IosCollectionSource): IosSourceSetting =
            IosSourceSetting(enabled = source.defaultEnabled).effectiveFor(source)
    }
}

/** ios_pedometer bin length: CMPedometer is queried once per bin. */
public data class IosPedometerPolicy(
    val binSeconds: Int = CollectionDefaultValues.IOS_PEDOMETER_BIN_SECONDS,
) {
    init {
        require(binSeconds in 60..86_400) { "binSeconds must be between 60 and 86400: $binSeconds" }
    }
}

/** ios_sound_classification duty cycle: the microphone is classified for [windowSeconds] once every [periodSeconds]. */
public data class IosSoundClassificationPolicy(
    val windowSeconds: Int = CollectionDefaultValues.IOS_SOUND_WINDOW_SECONDS,
    val periodSeconds: Int = CollectionDefaultValues.IOS_SOUND_PERIOD_SECONDS,
) {
    init {
        require(windowSeconds in 1..60) { "windowSeconds must be between 1 and 60: $windowSeconds" }
        require(periodSeconds in 60..86_400) { "periodSeconds must be between 60 and 86400: $periodSeconds" }
        require(windowSeconds <= periodSeconds) { "windowSeconds must not exceed periodSeconds" }
    }
}

/** Minutes of DeviceActivity usage that trigger the ios_user_identification prompt. */
public data class IosUserIdentificationPolicy(
    val thresholdMinutes: Int = CollectionDefaultValues.IOS_USER_IDENTIFICATION_THRESHOLD_MINUTES,
) {
    init {
        require(thresholdMinutes in 1..1_440) { "thresholdMinutes must be between 1 and 1440: $thresholdMinutes" }
    }
}
