package com.openlattice.chronicle.android

/**
 * The interaction_type spelling of every usage-log type and Chronicle row code, shared by the phone (which writes it)
 * and the server (which writes the combined usage file). Usage-log names are previous Chronicle's and the
 * preprocessing app's (chronicle_chrono_kernel_wasm normalize_interaction_type); an unnamed number is written
 * "Unknown importance: N".
 */
public fun usageInteractionType(eventType: Int): String = INTERACTION_NAMES[eventType] ?: "Unknown importance: $eventType"

private val INTERACTION_NAMES: Map<Int, String> = mapOf(
    0 to "None",
    1 to "Activity Resumed",
    2 to "Activity Paused",
    3 to "End of Day",
    4 to "Continue Previous Day",
    5 to "Configuration Change",
    6 to "System Interaction",
    7 to "User Interaction",
    8 to "Shortcut Invocation",
    9 to "Chooser Action",
    10 to "Notification Seen",
    11 to "Standby Bucket Changed",
    12 to "Notification Interruption",
    13 to "Slice Pinned Priv",
    14 to "Slice Pinned App",
    15 to "Screen Interactive",
    16 to "Screen Non-interactive",
    17 to "Keyguard Shown",
    18 to "Keyguard Hidden",
    19 to "Foreground Service Start",
    20 to "Foreground Service Stop",
    21 to "Continuing Foreground Service",
    22 to "Rollover Foreground Service",
    23 to "Activity Stopped",
    24 to "Activity Destroyed",
    25 to "Flush to Disk",
    26 to "Device Shutdown",
    27 to "Device Startup",
    28 to "User Unlocked",
    29 to "User Stopped",
    30 to "Locus ID Set",
    31 to "App Component Used",
    ChronicleUsageEventType.BATTERY_LOW.value to "Battery Low",
    ChronicleUsageEventType.BATTERY_OKAY.value to "Battery Okay",
    ChronicleUsageEventType.BATTERY_CHARGING.value to "Battery Charging",
    ChronicleUsageEventType.BATTERY_DISCHARGING.value to "Battery Discharging",
    ChronicleUsageEventType.POWER_SAVE_MODE_ON.value to "Power Save Mode On",
    ChronicleUsageEventType.POWER_SAVE_MODE_OFF.value to "Power Save Mode Off",
    ChronicleUsageEventType.NETWORK_CONNECTED.value to "Network Connected",
    ChronicleUsageEventType.NETWORK_DISCONNECTED.value to "Network Disconnected",
    ChronicleUsageEventType.AIRPLANE_MODE_ON.value to "Airplane Mode On",
    ChronicleUsageEventType.AIRPLANE_MODE_OFF.value to "Airplane Mode Off",
    ChronicleUsageEventType.LOW_MEMORY.value to "Low Memory",
    ChronicleUsageEventType.USER_BACKGROUND.value to "User Background",
    ChronicleUsageEventType.USER_FOREGROUND.value to "User Foreground",
    ChronicleUsageEventType.WORK_PROFILE_AVAILABLE.value to "Work Profile Available",
    ChronicleUsageEventType.WORK_PROFILE_UNAVAILABLE.value to "Work Profile Unavailable",
    ChronicleUsageEventType.CLOCK_SET_MANUALLY.value to "Clock Set Manually",
    ChronicleUsageEventType.DOZE_ENTERED.value to "Doze Entered",
    ChronicleUsageEventType.DOZE_EXITED.value to "Doze Exited",
    ChronicleUsageEventType.ANDROID_UPDATED.value to "Android Updated",
)

/**
 * The usage-log types upstream Chronicle's Android app named (chronicle-android e31f21b,
 * UsageEventsChronicleSensor.mapImportance); it wrote every other type as "Unknown importance: N".
 */
private val ORIGINAL_CHRONICLE_NAMED_TYPES: Set<Int> = setOf(0, 1, 2, 5, 7, 8, 15, 16, 17, 18, 19, 20, 23, 26, 27)

/**
 * The interaction_type spelling of the Original Chronicle file: previous Chronicle's own spelling, so a study with the
 * Original Chronicle switch on downloads exactly what previous Chronicle wrote for each usage-log type.
 */
public fun originalChronicleInteractionType(eventType: Int): String =
    if (eventType in ORIGINAL_CHRONICLE_NAMED_TYPES) usageInteractionType(eventType) else "Unknown importance: $eventType"
