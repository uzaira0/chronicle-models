package com.openlattice.chronicle.study

import java.time.OffsetDateTime

/** Why a phone was silent, as the participant answers the optional silence form. */
public enum class SilenceReason { PHONE_OFF, LOST, BROKEN, WITH_SOMEONE_ELSE, OTHER }

/**
 * One answer to the silence form (POST .../participant/{participantId}/silence-form). [silentSince] is the last
 * upload the server had when it asked; [detail] is optional free text, at most [MAX_DETAIL_LENGTH] characters.
 */
public data class SilenceFormAnswer(
    val formId: String,
    val silentSince: OffsetDateTime,
    val answeredAt: OffsetDateTime,
    val reason: SilenceReason,
    val detail: String? = null,
) {
    init {
        require(formId.isNotBlank()) { "formId must not be blank" }
        require(detail == null || detail.codePointCount(0, detail.length) <= MAX_DETAIL_LENGTH) { "detail is too long" }
    }

    public companion object {
        public const val MAX_DETAIL_LENGTH: Int = 500
    }
}
