package com.openlattice.chronicle.collection

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.openlattice.chronicle.generated.MAX_CAPTURED_ZONE_LENGTH
import java.time.OffsetDateTime
import java.util.UUID

/**
 * One In-App Sections row (`android_usage_events_activity_class`, POST .../android/in-app-sections, table
 * android_in_app_sections): the activity class of one App Usage row of type 1, 2 or 23, written only while In-App
 * Sections is on. [clientEventId] is that App Usage row's clientEventId; the server joins on it to fill the combined
 * file's activity_class. Only the section's name, never screen content.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class AndroidInAppSection(
    public val clientEventId: UUID,
    public val appPackageName: String,
    public val eventType: Int,
    public val timestamp: OffsetDateTime,
    public val timezone: String,
    public val activityClass: String,
) {
    init {
        require(eventType in ACTIVITY_CLASS_USAGE_LOG_TYPES) { "In-App Sections names types 1, 2 and 23 only" }
        require(activityClass.isNotBlank() && activityClass.length <= MAX_ACTIVITY_CLASS_LENGTH) { "Invalid activity class" }
        require(timezone.isNotBlank() && timezone.length <= MAX_CAPTURED_ZONE_LENGTH) { "Invalid timezone" }
    }

    public companion object {
        public const val MAX_ACTIVITY_CLASS_LENGTH: Int = 1024
    }
}
