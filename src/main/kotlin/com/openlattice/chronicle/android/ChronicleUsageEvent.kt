package com.openlattice.chronicle.android

import java.time.OffsetDateTime
import java.util.*

public const val ANDROID_USAGE_IDENTITY_VERSION: Int = 2

/**
 * * @author Matthew Tamayo-Rios &lt;matthew@getmethodic.com&gt;
 *
 * One App Usage row (`android_usage_events`, table chronicle_usage_events). The upload route identifies the study and
 * participant. The activity class belongs to In-App Sections ([com.openlattice.chronicle.collection.AndroidInAppSection])
 * and the Shared Device Use answer to its own rows; neither is carried here.
 *
 * @param appPackageName (text)
 * @param interactionType (text), see [usageInteractionType]
 * @param timestamp (timestamptz)
 * @param timezone (text)
 * @param timezoneProvenance observed_change_log or reported_at_read, absent on older uploads
 * @param applicationLabel (text)
 * @param serviceClass the foreground service class on types 19 and 20; null on every other type and under the Original
 *   Chronicle switch (see `appUsageServiceClass`)
 * @param standbyBucket the app's standby bucket on type 11 (UsageEvents.Event.getAppStandbyBucket); null otherwise
 * @param clientEventId identity assigned once when the phone queues the event
 * @param usageIdentityVersion required at live upload, 2 for persisted per-device occurrence IDs
 * @param uncertainReread required at live upload, true when overlap with committed history is unresolved
 */
public data class ChronicleUsageEvent(
    val appPackageName: String,
    val interactionType: String,
    val eventType: Int = fromInteractionType(interactionType) ,
    val timestamp: OffsetDateTime,
    val timezone: String,
    val applicationLabel: String,
    val serviceClass: String? = null,
    val standbyBucket: Int? = null,
    val clientEventId: UUID? = null,
    val usageIdentityVersion: Int? = null,
    val uncertainReread: Boolean? = null,
    val timezoneProvenance: String? = null,
) : ChronicleSample {
    init {
        require(serviceClass == null || eventType == ChronicleUsageEventType.FOREGROUND_SERVICE_START.value ||
            eventType == ChronicleUsageEventType.FOREGROUND_SERVICE_STOP.value) {
            "Only foreground service rows (19, 20) carry a service class"
        }
        require(standbyBucket == null || eventType == ChronicleUsageEventType.STANDBY_BUCKET_CHANGED.value) {
            "Only Standby Bucket Changed rows (11) carry a standby bucket"
        }
    }
}

/** The type of an interaction_type spelling: the inverse of [usageInteractionType], plus earlier spellings. */
public fun fromInteractionType(interactionType: String): Int {
    return when (interactionType) {
        "Move to Background" -> ChronicleUsageEventType.MOVE_TO_BACKGROUND.value
        "Move to Foreground" -> ChronicleUsageEventType.MOVE_TO_FOREGROUND.value
        // A prior client release briefly emitted this capitalization; keep persisted rows readable.
        "Screen Non-Interactive" -> ChronicleUsageEventType.SCREEN_NON_INTERACTIVE.value
        "Usage Stat" -> -1
        else -> TYPES_BY_INTERACTION[interactionType]
            ?: interactionType.substringAfter("Unknown importance: ").toIntOrNull() ?: -1
    }
}

private val TYPES_BY_INTERACTION: Map<String, Int> =
    (0..31).associateBy(::usageInteractionType) +
        ChronicleUsageEventType.entries.filter { it.value >= 0x10000 }.associate { usageInteractionType(it.value) to it.value }
