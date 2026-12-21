package com.openlattice.chronicle.collection

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.openlattice.chronicle.generated.UploadDiagnosticConstraints.MAX_ERROR_TYPE_LENGTH
import com.openlattice.chronicle.generated.UploadDiagnosticConstraints.MAX_ISSUE_CODE_LENGTH
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

/** What happened to one Shared Device Use prompt (Chronicle Diagnostics, SHARED_DEVICE_PROMPT). */
public enum class SharedDevicePromptOutcome { SHOWN, ANSWERED, DISMISSED, UNANSWERED }

/** Why the phone withheld a capture, reported without its identity or contents. */
public enum class AndroidCaptureHoldReason {
    ORIGINAL_AUTHORIZATION_MISSING,
    CAPTURE_CLOCK_DISPUTED,
    SERVER_REFUSED_CAPTURE,
}

/**
 * One bounded, redacted Android diagnostic occurrence. USAGE_HISTORY_EXPIRED reports one
 * uncovered usage interval. All other codes report [count] equivalent failures at one instant.
 *
 * The phone cannot see a pause or archive window the server applies, so it never merges occurrences
 * of different instants; the server filters each event by its participation window and aggregation
 * happens only after that.
 *
 * Study, participant, device, and destination identity are supplied by the authenticated v4
 * request path and connection and are deliberately not duplicated in this body. Credentials,
 * destination URLs, unrestricted exception messages, and stack traces are never valid diagnostic
 * fields. Failure detail is limited to closed issue codes, HTTP status, and a bounded exception
 * class name.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class AndroidUploadDiagnosticEvent(
    /** Client-generated idempotency identifier. */
    public val id: String,
    /** Local calendar day of the occurrence or of the poll that detected a coverage gap. */
    public val day: LocalDate,
    /** Closed Android upload family such as USAGE_LIFECYCLE or DEVICE_TELEMETRY. */
    public val moduleFamily: String,
    /** Redacted failure category; see [recognizedIssueCode]. */
    public val issueCode: String,
    /** Number of equivalent failures observed at this instant. */
    public val count: Int,
    /** The occurrence instant or the inclusive beginning of an uncovered usage interval. */
    public val firstOccurredAt: OffsetDateTime,
    public val lastOccurredAt: OffsetDateTime,
    /** HTTP response status when one was received. */
    public val httpStatus: Int? = null,
    /** Bounded exception type without a stack trace. */
    public val errorType: String? = null,
    /** For SAMPLE_QUARANTINED, the reason captures were held when the phone observed this count. */
    public val captureHoldReason: AndroidCaptureHoldReason? = null,
    /** PROCESS_EXIT: the ApplicationExitInfo reason name (EXIT_SELF, LOW_MEMORY, USER_STOPPED and so on). */
    public val exitReason: String? = null,
    /** CHRONICLE_UPDATED: the version before and after. */
    public val appVersionBefore: String? = null,
    public val appVersionAfter: String? = null,
    /** USAGE_LOG_READ: the queryEvents window and the rows it returned. */
    public val readWindowStart: OffsetDateTime? = null,
    public val readWindowEnd: OffsetDateTime? = null,
    public val rowsReturned: Int? = null,
    /** CHRONICLE_STANDBY_BUCKET: Chronicle's own standby bucket (UsageStatsManager.getAppStandbyBucket). */
    public val standbyBucket: Int? = null,
    /** CHRONICLE_BACKGROUND_RESTRICTION: ActivityManager.isBackgroundRestricted for Chronicle. */
    public val backgroundRestricted: Boolean? = null,
    /** SHARED_DEVICE_PROMPT: the prompt and what happened to it. */
    public val promptId: String? = null,
    public val promptOutcome: SharedDevicePromptOutcome? = null,
) {
    init {
        require(runCatching { UUID.fromString(id) }.isSuccess) { "Diagnostic id must be a UUID" }
        require(moduleFamily in MODULE_FAMILIES) { "Invalid diagnostic module family" }
        require(issueCode.codePointCount(0, issueCode.length) <= MAX_ISSUE_CODE_LENGTH) { "Diagnostic issueCode is too long" }
        require(count > 0) { "Diagnostic count must be positive" }
        if (issueCode == AndroidUploadIssueCode.USAGE_HISTORY_EXPIRED.name) {
            require(moduleFamily == "USAGE_LIFECYCLE" && count == 1 && lastOccurredAt.isAfter(firstOccurredAt)) {
                "A usage coverage diagnostic must describe one nonempty interval"
            }
        } else {
            require(lastOccurredAt.isEqual(firstOccurredAt)) {
                "A diagnostic failure is one instant; firstOccurredAt must equal lastOccurredAt"
            }
        }
        require(httpStatus == null || httpStatus in 100..599) { "Invalid diagnostic HTTP status" }
        require(errorType == null || errorType.codePointCount(0, errorType.length) <= MAX_ERROR_TYPE_LENGTH) { "Diagnostic errorType is too long" }
        require(captureHoldReason == null || issueCode == AndroidUploadIssueCode.SAMPLE_QUARANTINED.name) {
            "A capture hold reason requires SAMPLE_QUARANTINED"
        }
        fun requiredFor(code: AndroidUploadIssueCode, present: Boolean) =
            require(present == (issueCode == code.name)) { "${code.name} detail fields are set exactly on ${code.name}" }
        requiredFor(AndroidUploadIssueCode.PROCESS_EXIT, exitReason != null)
        requiredFor(AndroidUploadIssueCode.CHRONICLE_UPDATED, appVersionAfter != null)
        requiredFor(AndroidUploadIssueCode.USAGE_LOG_READ, readWindowStart != null && readWindowEnd != null && rowsReturned != null)
        requiredFor(AndroidUploadIssueCode.CHRONICLE_STANDBY_BUCKET, standbyBucket != null)
        requiredFor(AndroidUploadIssueCode.CHRONICLE_BACKGROUND_RESTRICTION, backgroundRestricted != null)
        requiredFor(AndroidUploadIssueCode.SHARED_DEVICE_PROMPT, promptId != null && promptOutcome != null)
        require(appVersionBefore == null || appVersionAfter != null) { "appVersionBefore requires appVersionAfter" }
        require(rowsReturned == null || rowsReturned >= 0) { "rowsReturned must be non-negative" }
        require(readWindowStart == null || readWindowEnd == null || !readWindowEnd.isBefore(readWindowStart)) {
            "A usage-log read window cannot end before it starts"
        }
        require(exitReason == null || exitReason.length <= MAX_ISSUE_CODE_LENGTH) { "exitReason is too long" }
        require(promptId == null || promptId.length <= MAX_ISSUE_CODE_LENGTH) { "promptId is too long" }
    }

    /** A code this build does not know, from a newer app, is stored as UNRECOGNIZED_ISSUE instead of refusing the batch. */
    public fun recognizedIssueCode(): AndroidUploadIssueCode = try {
        AndroidUploadIssueCode.valueOf(issueCode)
    } catch (_: IllegalArgumentException) {
        AndroidUploadIssueCode.UNRECOGNIZED_ISSUE
    }

    private companion object {
        private val MODULE_FAMILIES = setOf(
            "USAGE_LIFECYCLE",
            "BATTERY",
            "DEVICE_TELEMETRY",
            "SENSOR",
            "APP_RUNTIME",
            "INTERACTION",
            "AUDIO_ACTIVITY",
            "AUDIO_CONTENT",
            "NOTIFICATION",
            "SLEEP",
            "ACTIVITY_RECOGNITION",
            "HEALTH",
            "CONNECTIVITY",
            "APP_NETWORK",
            "DEVICE_SETTINGS",
            "LOCAL_STORE",
            "SHARED_DEVICE_USE",
        )
    }
}
