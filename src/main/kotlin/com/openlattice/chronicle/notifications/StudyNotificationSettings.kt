package com.openlattice.chronicle.notifications

import com.fasterxml.jackson.annotation.JsonIgnore
import com.openlattice.chronicle.study.StudyDuration
import com.openlattice.chronicle.study.StudySetting
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

/**
 *
 * @author Matthew Tamayo-Rios &lt;matthew@openlattice.com&gt;
 *
 * This class holds default settings for sending participant notifications.
 */
public data class StudyNotificationSettings(
    @field:NotNull(message = "Lab friendly name is required")
    @field:Size(max = 255, message = "Lab friendly name exceeds maximum length")
    val labFriendlyName: String,

    @field:NotNull(message = "Study friendly name is required")
    val studyFriendlyName: String,

    val notifyResearchers: Boolean = false,

    val notifyOnEnrollment: Boolean = false,

    @field:Size(max = 500, message = "Researcher phone numbers exceeds maximum length")
    val researcherPhoneNumbers: String = "",

    @field:Valid
    val noDataUploaded: StudyDuration = StudyDuration(days = 1),

    /** Number of scheduled intervals before a data gap or missing source triggers an alert. */
    @field:Min(1) @field:Max(100)
    val gapFactor: Int = 3,

    /** Percentage of the scheduled daily volume below which the dashboard reports low volume. */
    @field:Min(1) @field:Max(100)
    val lowVolumePercent: Int = 50,

    /** Allowed device clock lead over the receipt time, in seconds. */
    @field:Min(1) @field:Max(86400)
    val clockSkewSeconds: Int = 600,
) : StudySetting {

    @JsonIgnore
    public fun getEnrollmentMessage(): String {
        return if (labFriendlyName.isBlank()) {
            "You've been invited to enroll in $studyFriendlyName. "
        } else {
            "You've been invited by $labFriendlyName to enroll in the $studyFriendlyName"
        }
    }
}
