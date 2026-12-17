package com.openlattice.chronicle.android

import com.fasterxml.jackson.annotation.JsonInclude

/** Why an exact-receipt upload could not confirm one of its rows against the stored rows. */
public enum class UploadRowRejectionReason {
    /**
     * A row with this ID already exists for another study, participant or device (or in a study the uploading device
     * cannot read), and this upload did not write it. Resending the row can never succeed.
     */
    ID_STORED_ELSEWHERE,

    /** The insert reported writing the row, but reading it back in the same transaction found nothing. */
    MISSING_AFTER_INSERT,

    /** The ID is already stored for this study, participant and device with different content; see [RejectedUploadRow.field]. */
    CONTENT_DIFFERS,

    /**
     * The row's capture time is missing or before the participant's data-erasure cutoff, so the server will not store
     * it. A phone timestamp cannot authorize deleting the local original: keep it, but resending it never succeeds.
     */
    BEFORE_ERASURE_CUTOFF,

    /** Hold the row until the enrollment can supply evidence for the current erasure operation. */
    CUTOFF_UNRESOLVED,
}

/**
 * One row named by a 400 `UPLOAD_ROW_REJECTED` reply of an exact-receipt upload (`ApiError.rejectedRows`). The whole
 * batch was rolled back because of the listed rows, so the client sets them aside and resends the rest. The erasure
 * cutoff is checked before the insert: a batch with [UploadRowRejectionReason.BEFORE_ERASURE_CUTOFF] rows lists only those.
 *
 * @property id the row's ID exactly as the client sent it (a sensor sample UUID, a battery sample ID).
 * @property field for [UploadRowRejectionReason.CONTENT_DIFFERS], the first differing field by the upload's JSON name.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public data class RejectedUploadRow(
    val id: String,
    val reason: UploadRowRejectionReason,
    val field: String? = null,
)
