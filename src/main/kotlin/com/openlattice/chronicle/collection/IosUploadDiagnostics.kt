package com.openlattice.chronicle.collection

import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

public data class IosUploadDiagnostics(
    public val events: List<UploadDiagnosticEvent>,
    public val lossCounts: List<UploadLossCount>,
    public val releaseSpans: List<UploadReleaseSpan> = emptyList(),
) {
    init {
        require(events.isNotEmpty() || lossCounts.isNotEmpty() || releaseSpans.isNotEmpty())
        require(events.size <= 5000 - releaseSpans.size && lossCounts.size <= 5000)
        require(lossCounts.all { it.source.startsWith("ios_") })
        require(releaseSpans.all { it.source.startsWith("ios_") })
    }
}

private val intervalIssues = setOf("APP_CRASH", "APP_ANR", "USAGE_HISTORY_EXPIRED", "PROCESS_EXIT")
private val pointIssues = setOf(
    "UPLOAD_FAILURE", "SAMPLE_QUARANTINED", "COLLECTION_PAUSED_STORAGE", "LOCAL_WRITE_FAILED",
    "SCREEN_TIME_ACCESS_WITHDRAWN", "SCREEN_TIME_ACCESS_RESTORED", "SCREEN_TIME_READ", "BACKGROUND_REFRESH_CHANGED",
    "LOW_POWER_MODE_CHANGED", "CLOCK_CHANGED", "TIME_ZONE_CHANGED", "CHRONICLE_UPDATED", "IOS_UPDATED",
)

/** What started a Screen Time read on iPhone (Chronicle Diagnostics, SCREEN_TIME_READ). */
public enum class IosReadTrigger { SHORTCUTS, APP_OPEN, MANUAL_UPLOAD, BACKGROUND_JOB }

/** How a Screen Time read ended. */
public enum class IosReadOutcome { READ, NO_NEW_HOURS, ACCESS_DENIED, FAILED }

/**
 * One iPhone Chronicle Diagnostics occurrence. Interval codes (APP_CRASH, APP_ANR, USAGE_HISTORY_EXPIRED and
 * PROCESS_EXIT, which counts one MetricKit exit reason over one MetricKit interval) span firstOccurredAt to
 * lastOccurredAt; the rest are one instant. Each detail field is set exactly on its code.
 */
public data class UploadDiagnosticEvent(
    public val id: UUID,
    public val day: LocalDate,
    public val moduleFamily: String,
    public val issueCode: String,
    public val count: Int,
    public val firstOccurredAt: OffsetDateTime,
    public val lastOccurredAt: OffsetDateTime,
    public val httpStatus: Int? = null,
    /** PROCESS_EXIT: the MetricKit MXAppExitMetric reason (normal app exit, memory limit, watchdog, background task timeout and so on). */
    public val exitReason: String? = null,
    /** SCREEN_TIME_READ: outcome, trigger and hours read. */
    public val readOutcome: IosReadOutcome? = null,
    public val readTrigger: IosReadTrigger? = null,
    public val hoursRead: Int? = null,
    /** BACKGROUND_REFRESH_CHANGED and LOW_POWER_MODE_CHANGED: the new state. */
    public val enabled: Boolean? = null,
    /** CHRONICLE_UPDATED and IOS_UPDATED: the version before and after. */
    public val versionBefore: String? = null,
    public val versionAfter: String? = null,
    /** CLOCK_CHANGED: wall clock minus uptime after the change, minus the same before it. */
    public val clockShiftSeconds: Long? = null,
    /** TIME_ZONE_CHANGED: the zone before and after. */
    public val timeZoneBefore: String? = null,
    public val timeZoneAfter: String? = null,
) {
    init {
        require(id.version() == 7 && id.variant() == 2)
        require(firstOccurredAt.toInstant().toEpochMilli() == (id.mostSignificantBits ushr 16))
        require(moduleFamily == "APP_RUNTIME" || moduleFamily == "LOCAL_STORE" || moduleFamily == "USAGE_LIFECYCLE")
        require(count > 0 && (httpStatus == null || httpStatus in 100..599))
        if (issueCode in intervalIssues) {
            require(firstOccurredAt.isBefore(lastOccurredAt))
        } else {
            require(issueCode in pointIssues && firstOccurredAt.isEqual(lastOccurredAt))
        }
        require((issueCode == "PROCESS_EXIT") == (exitReason != null))
        require((issueCode == "SCREEN_TIME_READ") == (readOutcome != null && readTrigger != null && hoursRead != null))
        require((issueCode == "BACKGROUND_REFRESH_CHANGED" || issueCode == "LOW_POWER_MODE_CHANGED") == (enabled != null))
        require((issueCode == "CHRONICLE_UPDATED" || issueCode == "IOS_UPDATED") == (versionAfter != null))
        require(versionBefore == null || versionAfter != null)
        require((issueCode == "CLOCK_CHANGED") == (clockShiftSeconds != null))
        require((issueCode == "TIME_ZONE_CHANGED") == (timeZoneAfter != null))
        require(timeZoneBefore == null || timeZoneAfter != null)
        require(hoursRead == null || hoursRead >= 0)
        listOfNotNull(exitReason, versionBefore, versionAfter, timeZoneBefore, timeZoneAfter).forEach { require(it.length <= 128) }
    }
}

public data class AndroidReleaseDiagnostics(
    public val lossCounts: List<UploadLossCount>,
    public val releaseSpans: List<UploadReleaseSpan>,
) {
    init {
        require(lossCounts.isNotEmpty() || releaseSpans.isNotEmpty())
        require(lossCounts.size <= 5000 && releaseSpans.size <= 5000)
        require(lossCounts.all { it.source.startsWith("android_") })
        require(releaseSpans.all { it.source.startsWith("android_") })
    }
}

private val lossReasons = setOf(
    "refused", "dropped", "deleted", "quarantined", "held", "excluded", "unknown", "expired", "released_unconfirmed",
)

public data class UploadLossCount(
    public val day: LocalDate,
    public val source: String,
    public val reason: String,
    public val lossCount: Long,
    public val counterSequence: Long,
) {
    init {
        require(source.length <= 128 && spanSource.matches(source))
        require(reason in lossReasons)
        require(lossCount >= 0 && counterSequence >= 0)
    }
}

private val spanSource = Regex("(ios|android)_[a-z0-9_]+")
private val pgLsn = Regex("[0-9A-F]{1,8}/[0-9A-F]{1,8}")

private fun position(mark: String): ULong {
    require(pgLsn.matches(mark))
    val (high, low) = mark.split('/')
    return ((high.toULong(16) shl 32) or low.toULong(16)).also { require(it > 0uL) }
}

public data class UploadReleaseSpan(
    public val id: UUID,
    public val releasedAt: OffsetDateTime,
    public val firstCapturedAt: OffsetDateTime,
    public val lastCapturedAt: OffsetDateTime,
    public val source: String,
    public val rowCount: Int,
    public val acceptMark: String,
    public val acceptSystemIdentifier: String,
    public val acceptTimeline: Int,
    public val coveredThroughAtRelease: String? = null,
) {
    init {
        require(id.version() == 7 && id.variant() == 2)
        require(releasedAt.toInstant().toEpochMilli() == (id.mostSignificantBits ushr 16))
        require(!firstCapturedAt.isAfter(lastCapturedAt))
        require(source.length <= 128 && spanSource.matches(source))
        require(rowCount > 0 && acceptTimeline > 0)
        val system = acceptSystemIdentifier.toULongOrNull()
        require(system != null && system > 0uL && system.toString() == acceptSystemIdentifier)
        val accepted = position(acceptMark)
        require(coveredThroughAtRelease == null || position(coveredThroughAtRelease) <= accepted)
    }
}
