package com.openlattice.chronicle.collection

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.openlattice.chronicle.generated.MAX_CAPTURED_ZONE_LENGTH
import java.time.OffsetDateTime

/** Device thermal state, from `PowerManager.getCurrentThermalStatus()`. */
public enum class ThermalStatus { NONE, LIGHT, MODERATE, SEVERE, CRITICAL, EMERGENCY, SHUTDOWN, UNKNOWN }

/** Ringer mode, from `AudioManager.getRingerMode()`. Content-free; just how the device is set. */
public enum class RingerMode { NORMAL, SILENT, VIBRATE, UNKNOWN }

/**
 * What produced a Settings History row: the scheduled snapshot, Battery Saver turning on or off (timed at the change;
 * combined-file codes 0x10010 and 0x10011), or a usage-log type 5 configuration change.
 */
public enum class SettingsTrigger { SNAPSHOT, BATTERY_SAVER_ON, BATTERY_SAVER_OFF, CONFIGURATION_CHANGE }

/**
 * One Settings History row (`android_device_settings`): a content-free device-settings snapshot, a Battery Saver change
 * or a configuration change. Chronicle only reads settings; it never changes one.
 *
 * Snapshot rows fill the setting fields; a CONFIGURATION_CHANGE row (usage-log type 5, [id] = the usage-log entry's
 * clientEventId) names the android.content.res.Configuration fields that differ from the previous configuration in
 * [configurationChanges] and leaves the setting fields null.
 *
 * A curated set of display / sound / accessibility / system toggles read from framework getters and
 * `Settings.*`. Every field is content-free and identity-free; nothing here reveals what the
 * participant does, only how the device is configured. All fields are nullable so a partial snapshot
 * (a value unavailable on a given OS/OEM) still serializes. `DEVICE_STATE_METADATA`-class, opt-in
 * (default OFF). No `apiKey`, signing secret, or `participantId` field. Unknown JSON fields are
 * ignored for forward compatibility.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class AndroidDeviceSettingsEvent(
    /** Stable per-event identifier, used for de-duplication on insert/upload. */
    public val id: String,
    /** Snapshot time in UTC. */
    public val timestamp: OffsetDateTime,
    /** Device-default time-zone id at sample time. */
    public val timezone: String,
    /** Whether system dark/night mode is active (`UiModeManager`); when known. */
    public val darkMode: Boolean? = null,
    /** Font scale (`Configuration.fontScale`); when known. Must be positive. */
    public val fontScale: Float? = null,
    /** Whether any accessibility service is enabled; when known. */
    public val accessibilityEnabled: Boolean? = null,
    /** Whether Do-Not-Disturb / a non-`ALL` interruption filter is active; when known. */
    public val dndActive: Boolean? = null,
    /** Whether battery-saver / power-save mode is active (`PowerManager`); when known. */
    public val batterySaver: Boolean? = null,
    /** Current thermal status; when known. */
    public val thermalStatus: ThermalStatus? = null,
    /** Whether auto-rotate is enabled (`Settings.System.ACCELEROMETER_ROTATION`); when known. */
    public val autoRotate: Boolean? = null,
    /** Whether location services are toggled on (the OS switch, NOT a location); when known. */
    public val locationServicesEnabled: Boolean? = null,
    /** Free internal storage in bytes; when known. Non-negative. */
    public val storageFreeBytes: Long? = null,
    /** Total internal storage in bytes; when known. At least 1. */
    public val storageTotalBytes: Long? = null,
    /**
     * Screen brightness level (`Settings.System.SCREEN_BRIGHTNESS`, typically 0–255); when known.
     * Only directly meaningful when [screenBrightnessAuto] is false — in adaptive mode this is the
     * last manual anchor, not the displayed brightness. Non-negative.
     */
    public val screenBrightness: Int? = null,
    /** Whether adaptive/automatic brightness is on (`SCREEN_BRIGHTNESS_MODE`); when known. */
    public val screenBrightnessAuto: Boolean? = null,
    /** Media/music stream volume step (`AudioManager.STREAM_MUSIC`); when known. Non-negative. */
    public val mediaVolume: Int? = null,
    /** Max media stream volume on this device — makes [mediaVolume] interpretable. Non-negative. */
    public val mediaVolumeMax: Int? = null,
    /** Ringtone stream volume step (`AudioManager.STREAM_RING`); when known. Non-negative. */
    public val ringVolume: Int? = null,
    /** Max ringtone stream volume on this device. Non-negative. */
    public val ringVolumeMax: Int? = null,
    /** Notification stream volume step (`AudioManager.STREAM_NOTIFICATION`); when known. Non-negative. */
    public val notificationVolume: Int? = null,
    /** Max notification stream volume on this device. Non-negative. */
    public val notificationVolumeMax: Int? = null,
    /** Alarm stream volume step (`AudioManager.STREAM_ALARM`); when known. Non-negative. */
    public val alarmVolume: Int? = null,
    /** Max alarm stream volume on this device. Non-negative. */
    public val alarmVolumeMax: Int? = null,
    /** Ringer mode (normal / vibrate / silent), from `AudioManager.getRingerMode()`; when known. */
    public val ringerMode: RingerMode? = null,
    /** What produced this row; older fixtures without it are snapshots. */
    public val trigger: SettingsTrigger = SettingsTrigger.SNAPSHOT,
    /** CONFIGURATION_CHANGE only: the Configuration field names that changed, such as orientation, uiMode, locales. */
    public val configurationChanges: List<String>? = null,
    /** Auto-lock time (`Settings.System.SCREEN_OFF_TIMEOUT`) in milliseconds; when known. */
    public val screenTimeoutMillis: Long? = null,
    /** Stay awake while charging (`Settings.Global.STAY_ON_WHILE_PLUGGED_IN` nonzero); when known. */
    public val stayAwakeWhileCharging: Boolean? = null,
    /** Automatic date and time (`Settings.Global.AUTO_TIME`); when known. */
    public val autoTime: Boolean? = null,
    /** Automatic time zone (`Settings.Global.AUTO_TIME_ZONE`); when known. */
    public val autoTimeZone: Boolean? = null,
    /** Whether a screen lock is set (`KeyguardManager.isDeviceSecure`); when known. */
    public val screenLockSet: Boolean? = null,
    /** Whether Android optimizes Chronicle's battery use (not `isIgnoringBatteryOptimizations`); when known. */
    public val chronicleBatteryOptimized: Boolean? = null,
    /** Whether Data Saver is on (`getRestrictBackgroundStatus` is not DISABLED); when known. */
    public val dataSaverEnabled: Boolean? = null,
    /** Package of the default home screen app (resolveActivity for ACTION_MAIN / CATEGORY_HOME); when known. */
    public val homeScreenApp: String? = null,
    /** Screen width in pixels (default display real metrics); when known. Moved from Sensor Availability. */
    public val screenWidthPixels: Int? = null,
    /** Screen height in pixels; when known. */
    public val screenHeightPixels: Int? = null,
    /** Display density bucket in dpi; when known. */
    public val screenDensityDpi: Int? = null,
    /** Exact pixels per inch along X (DisplayMetrics.xdpi); when known. */
    public val screenXdpi: Float? = null,
    /** Exact pixels per inch along Y (DisplayMetrics.ydpi); when known. */
    public val screenYdpi: Float? = null,
    /** Display rotation as a Surface.ROTATION_* ordinal (0..3); when known. */
    public val displayRotation: Int? = null,
) {
    init {
        require(timezone.length <= MAX_CAPTURED_ZONE_LENGTH) { "Timezone exceeds maximum length" }
        require(id.isNotBlank()) { "AndroidDeviceSettingsEvent.id must not be blank" }
        require(timezone.isNotBlank()) { "AndroidDeviceSettingsEvent.timezone must not be blank" }
        fontScale?.let { require(it > 0f) { "AndroidDeviceSettingsEvent.fontScale must be positive: $it" } }
        storageFreeBytes?.let { require(it >= 0) { "AndroidDeviceSettingsEvent.storageFreeBytes must be non-negative: $it" } }
        storageTotalBytes?.let { require(it >= 1) { "AndroidDeviceSettingsEvent.storageTotalBytes must be at least 1: $it" } }
        screenBrightness?.let { require(it >= 0) { "AndroidDeviceSettingsEvent.screenBrightness must be non-negative: $it" } }
        mediaVolume?.let { require(it >= 0) { "AndroidDeviceSettingsEvent.mediaVolume must be non-negative: $it" } }
        mediaVolumeMax?.let { require(it >= 0) { "AndroidDeviceSettingsEvent.mediaVolumeMax must be non-negative: $it" } }
        ringVolume?.let { require(it >= 0) { "AndroidDeviceSettingsEvent.ringVolume must be non-negative: $it" } }
        ringVolumeMax?.let { require(it >= 0) { "AndroidDeviceSettingsEvent.ringVolumeMax must be non-negative: $it" } }
        notificationVolume?.let { require(it >= 0) { "AndroidDeviceSettingsEvent.notificationVolume must be non-negative: $it" } }
        notificationVolumeMax?.let { require(it >= 0) { "AndroidDeviceSettingsEvent.notificationVolumeMax must be non-negative: $it" } }
        alarmVolume?.let { require(it >= 0) { "AndroidDeviceSettingsEvent.alarmVolume must be non-negative: $it" } }
        alarmVolumeMax?.let { require(it >= 0) { "AndroidDeviceSettingsEvent.alarmVolumeMax must be non-negative: $it" } }
        require((trigger == SettingsTrigger.CONFIGURATION_CHANGE) == (configurationChanges != null)) {
            "configurationChanges is set exactly on CONFIGURATION_CHANGE rows"
        }
        screenTimeoutMillis?.let { require(it >= 0) { "AndroidDeviceSettingsEvent.screenTimeoutMillis must be non-negative: $it" } }
        displayRotation?.let { require(it in 0..3) { "AndroidDeviceSettingsEvent.displayRotation must be 0..3: $it" } }
        listOfNotNull(screenWidthPixels, screenHeightPixels, screenDensityDpi).forEach {
            require(it > 0) { "AndroidDeviceSettingsEvent screen dimensions must be positive: $it" }
        }
        require(homeScreenApp == null || homeScreenApp.length <= 255) { "homeScreenApp is too long" }
    }
}
