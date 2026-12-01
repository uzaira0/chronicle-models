package com.openlattice.chronicle.participantaccess

import com.fasterxml.jackson.annotation.JsonInclude
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

public data class CreateParticipantFormAccessCodeRequest(
    val formKind: ParticipantFormKind,
    val resourceId: UUID? = null,
    val logicalDate: LocalDate? = null,
    val expiresAt: OffsetDateTime? = null,
)

/** The raw access code is returned once and must only be placed in a URL fragment. */
public data class ParticipantFormAccessCodeResponse(
    val accessCode: String,
    val expiresAt: OffsetDateTime,
    val formKind: ParticipantFormKind,
    val resourceId: UUID? = null,
    val logicalDate: LocalDate? = null,
)

public data class ExchangeParticipantFormAccessCodeRequest(
    val accessCode: String,
    val attemptId: UUID,
)

/**
 * Public session context. The session credential itself is an HttpOnly cookie; only the
 * double-submit mutation token is exposed to the participant UI.
 */
public data class ParticipantFormSessionResponse(
    val csrfToken: String,
    val studyId: UUID,
    val participantId: String,
    val formKind: ParticipantFormKind,
    val resourceId: UUID? = null,
    val logicalDate: LocalDate? = null,
    val expiresAt: OffsetDateTime,
    /** Study participant-policy links, shown in the participant form footer. */
    val privacyPolicyUrl: String? = null,
    val withdrawalUrl: String? = null,
    /** Calendar day in the study zone and the server instant used to compute it. */
    val studyToday: LocalDate? = null,
    val serverTime: OffsetDateTime? = null,
    /** Configured study zone. Explicit null means the study has no configured zone. */
    @get:JsonInclude(JsonInclude.Include.ALWAYS)
    val studyTimeZone: String? = null,
)
