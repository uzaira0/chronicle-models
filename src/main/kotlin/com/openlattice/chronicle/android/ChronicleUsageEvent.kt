package com.openlattice.chronicle.android

import java.time.OffsetDateTime
import java.util.*

public const val ANDROID_USAGE_IDENTITY_VERSION: Int = 2

/**
 * * @author Matthew Tamayo-Rios &lt;matthew@getmethodic.com&gt;
 *
 * The upload route identifies the study and participant.
 *
 * @param appPackageName (text)
 * @param activityClass nullable Android activity class associated with the usage event, when available
 * @param interactionType (text)
 * @param timestamp (timestamptz)
 * @param timezone (text)
 * @param timezoneProvenance observed_change_log or reported_at_read, absent on older uploads
 * @param user (text)
 * @param applicationLabel (text)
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
    val user: String,
    val applicationLabel: String,
    val activityClass: String? = null,
    val clientEventId: UUID? = null,
    val usageIdentityVersion: Int? = null,
    val uncertainReread: Boolean? = null,
    val timezoneProvenance: String? = null,
) : ChronicleSample

public fun fromInteractionType(interactionType: String): Int {
    return when (interactionType) {
        "Activity Paused" -> ChronicleUsageEventType.ACTIVITY_PAUSED.value
        "Activity Resumed" -> ChronicleUsageEventType.ACTIVITY_RESUMED.value
        "Activity Stopped" -> ChronicleUsageEventType.ACTIVITY_STOPPED.value
        "Battery Low" -> ChronicleUsageEventType.BATTERY_LOW.value
        "Battery Okay" -> ChronicleUsageEventType.BATTERY_OKAY.value
        "Battery Charging" -> ChronicleUsageEventType.BATTERY_CHARGING.value
        "Battery Discharging" -> ChronicleUsageEventType.BATTERY_DISCHARGING.value
        "Configuration Change" -> ChronicleUsageEventType.CONFIGURATION_CHANGE.value
        "Device Shutdown" -> ChronicleUsageEventType.DEVICE_SHUTDOWN.value
        "Device Startup" -> ChronicleUsageEventType.DEVICE_STARTUP.value
        "Foreground Service Start" -> ChronicleUsageEventType.FOREGROUND_SERVICE_START.value
        "Foreground Service Stop" -> ChronicleUsageEventType.FOREGROUND_SERVICE_STOP.value
        "Keyguard Shown" -> ChronicleUsageEventType.KEYGUARD_SHOWN.value
        "Keyguard Hidden" -> ChronicleUsageEventType.KEYGUARD_HIDDEN.value
        "Notification Seen" -> ChronicleUsageEventType.NOTIFICATION_SEEN.value
        "Notification Interruption" -> ChronicleUsageEventType.NOTIFICATION_INTERRUPTION.value
        "Move to Background" -> ChronicleUsageEventType.MOVE_TO_BACKGROUND.value
        "Move to Foreground" -> ChronicleUsageEventType.MOVE_TO_FOREGROUND.value
        "None" -> ChronicleUsageEventType.NONE.value
        "Shortcut Invocation" -> ChronicleUsageEventType.SHORTCUT_INVOCATION.value
        "Screen Interactive" -> ChronicleUsageEventType.SCREEN_INTERACTIVE.value
        "Screen Non-interactive" -> ChronicleUsageEventType.SCREEN_NON_INTERACTIVE.value
        // A prior client release briefly emitted this capitalization; keep persisted rows readable.
        "Screen Non-Interactive" -> ChronicleUsageEventType.SCREEN_NON_INTERACTIVE.value
        "Power Save Mode On" -> ChronicleUsageEventType.POWER_SAVE_MODE_ON.value
        "Power Save Mode Off" -> ChronicleUsageEventType.POWER_SAVE_MODE_OFF.value
        "Network Connected" -> ChronicleUsageEventType.NETWORK_CONNECTED.value
        "Network Disconnected" -> ChronicleUsageEventType.NETWORK_DISCONNECTED.value
        "Low Memory" -> ChronicleUsageEventType.LOW_MEMORY.value
        "User Interaction" -> ChronicleUsageEventType.USER_INTERACTION.value
        "Usage Stat" -> -1
        else -> {
            interactionType.substringAfter("Unknown importance: ").toIntOrNull() ?: -1
        }
    }
}
