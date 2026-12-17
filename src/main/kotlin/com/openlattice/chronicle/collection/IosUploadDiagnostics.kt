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

private val intervalIssues = setOf("APP_CRASH", "APP_ANR", "USAGE_HISTORY_EXPIRED")
private val pointIssues = setOf("UPLOAD_FAILURE", "SAMPLE_QUARANTINED", "COLLECTION_PAUSED_STORAGE", "LOCAL_WRITE_FAILED")

public data class UploadDiagnosticEvent(
    public val id: UUID,
    public val day: LocalDate,
    public val moduleFamily: String,
    public val issueCode: String,
    public val count: Int,
    public val firstOccurredAt: OffsetDateTime,
    public val lastOccurredAt: OffsetDateTime,
    public val httpStatus: Int? = null,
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
