package com.openlattice.chronicle.collection

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.openlattice.chronicle.android.ANDROID_USAGE_IDENTITY_VERSION
import com.openlattice.chronicle.generated.MAX_CAPTURED_ZONE_LENGTH
import java.time.OffsetDateTime
import java.util.UUID

/**
 * One Notifications row (`android_notifications`, POST .../android/notifications, table android_notifications): a
 * usage-log entry of type 10 (Notification Seen) or 12 (Notification Interruption). Android delivers package and time
 * only; the notification's channel, title and text are never available. Separate from the research build's
 * `android_notification_activity` listener.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class AndroidNotificationEntry(
    public val clientEventId: UUID,
    public val appPackageName: String,
    public val applicationLabel: String,
    public val interactionType: String,
    public val eventType: Int,
    public val timestamp: OffsetDateTime,
    public val timezone: String,
    public val timezoneProvenance: String? = null,
    public val usageIdentityVersion: Int,
    public val uncertainReread: Boolean,
) {
    init {
        require(eventType in USAGE_LOG_TYPES) { "Notifications holds usage-log types 10 and 12 only" }
        require(usageIdentityVersion == ANDROID_USAGE_IDENTITY_VERSION) { "Unsupported usage identity version" }
        require(timezone.isNotBlank() && timezone.length <= MAX_CAPTURED_ZONE_LENGTH) { "Invalid timezone" }
    }

    public companion object {
        /** Must agree with usageLogSource: the usage-log types Notifications owns. */
        public val USAGE_LOG_TYPES: Set<Int> = setOf(10, 12)
    }
}
