package com.openlattice.chronicle.collection

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.openlattice.chronicle.android.ANDROID_USAGE_IDENTITY_VERSION
import com.openlattice.chronicle.android.ChronicleUsageEventType
import com.openlattice.chronicle.generated.MAX_CAPTURED_ZONE_LENGTH
import java.time.OffsetDateTime
import java.util.UUID

/**
 * One System Events row (`android_device_lifecycle`, POST .../android/system-events, table android_system_events).
 *
 * Usage-log rows (types 15-18 and 26-29) keep their usage identity: [id] is the clientEventId assigned at capture,
 * [usageIdentityVersion] is 2 and [uncertainReread] is set. Chronicle's own rows (package `android`, the 0x10000 codes
 * in [ChronicleUsageEventType]: Low Memory, user background/foreground, work profile available/unavailable, clock set
 * manually, Doze entered/exited, Android updated) carry the detail fields that belong to their code and leave the
 * usage identity null. [interactionType] is [com.openlattice.chronicle.android.usageInteractionType] of [eventType].
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class AndroidSystemEvent(
    public val id: UUID,
    public val eventType: Int,
    public val interactionType: String,
    public val appPackageName: String,
    public val timestamp: OffsetDateTime,
    public val timezone: String,
    public val timezoneProvenance: String? = null,
    public val usageIdentityVersion: Int? = null,
    public val uncertainReread: Boolean? = null,
    /** Android Updated: Build.VERSION.RELEASE now. */
    public val androidVersion: String? = null,
    /** Android Updated: Build.VERSION.SDK_INT now. */
    public val androidSdk: Int? = null,
    /** Android Updated: Build.VERSION.INCREMENTAL now. */
    public val androidBuild: String? = null,
    /** Android Updated: Build.VERSION.SECURITY_PATCH now. */
    public val securityPatch: String? = null,
    /** Android Updated: the release Chronicle recorded before. */
    public val previousAndroidVersion: String? = null,
    /** Clock Set Manually: wall clock minus elapsed realtime after the change, minus the same before it. */
    public val clockShiftMillis: Long? = null,
    /** Low Memory: the onTrimMemory level when the row came from a trim callback; null for the sampled check. */
    public val memoryTrimLevel: Int? = null,
) {
    init {
        require(timezone.isNotBlank() && timezone.length <= MAX_CAPTURED_ZONE_LENGTH) { "Invalid timezone" }
        require(eventType in USAGE_LOG_TYPES || eventType in CHRONICLE_CODES) { "Not a System Events type: $eventType" }
        if (eventType in USAGE_LOG_TYPES) {
            require(usageIdentityVersion == ANDROID_USAGE_IDENTITY_VERSION && uncertainReread != null) {
                "A usage-log System Events row needs its usage identity"
            }
        } else {
            require(appPackageName == "android" && usageIdentityVersion == null) {
                "Chronicle's own System Events rows are package android without usage identity"
            }
        }
        require(androidVersion == null || eventType == ChronicleUsageEventType.ANDROID_UPDATED.value)
        require(clockShiftMillis == null || eventType == ChronicleUsageEventType.CLOCK_SET_MANUALLY.value)
        require(memoryTrimLevel == null || eventType == ChronicleUsageEventType.LOW_MEMORY.value)
    }

    public companion object {
        /** Must agree with usageLogSource: the usage-log types System Events owns. */
        public val USAGE_LOG_TYPES: Set<Int> = setOf(15, 16, 17, 18, 26, 27, 28, 29)

        /** Must agree with usageSnapshotSource: Chronicle's own System Events codes. */
        public val CHRONICLE_CODES: Set<Int> = setOf(
            ChronicleUsageEventType.LOW_MEMORY, ChronicleUsageEventType.USER_BACKGROUND,
            ChronicleUsageEventType.USER_FOREGROUND, ChronicleUsageEventType.WORK_PROFILE_AVAILABLE,
            ChronicleUsageEventType.WORK_PROFILE_UNAVAILABLE, ChronicleUsageEventType.CLOCK_SET_MANUALLY,
            ChronicleUsageEventType.DOZE_ENTERED, ChronicleUsageEventType.DOZE_EXITED,
            ChronicleUsageEventType.ANDROID_UPDATED,
        ).mapTo(LinkedHashSet()) { it.value }
    }
}
