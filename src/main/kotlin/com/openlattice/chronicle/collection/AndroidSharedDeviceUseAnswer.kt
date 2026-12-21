package com.openlattice.chronicle.collection

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.openlattice.chronicle.generated.MAX_CAPTURED_ZONE_LENGTH
import com.openlattice.chronicle.study.SharedDeviceUseAnswer
import java.time.OffsetDateTime
import java.util.UUID

/**
 * One Shared Device Use row (`android_user_identification`, POST .../android/shared-device-use, table
 * android_shared_device_use): the participant's answer to the prompt shown after an unlock. The answer labels usage
 * from [appliesFrom] (the answer) until [appliesUntil] (the end of that screen session: the next screen off or unlock
 * in the usage log), so the phone sends the row once the session has ended. The combined usage file writes [answer]'s
 * wire value into username for every usage row inside the span. Prompts that were not answered have no row here;
 * Chronicle Diagnostics records every prompt's outcome.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class AndroidSharedDeviceUseAnswer(
    public val id: UUID,
    public val promptedAt: OffsetDateTime,
    public val answeredAt: OffsetDateTime,
    public val answer: SharedDeviceUseAnswer,
    public val appliesFrom: OffsetDateTime,
    public val appliesUntil: OffsetDateTime,
    public val timezone: String,
) {
    init {
        require(!answeredAt.isBefore(promptedAt)) { "An answer cannot precede its prompt" }
        require(!appliesFrom.isBefore(answeredAt) && appliesUntil.isAfter(appliesFrom)) { "Invalid labelled span" }
        require(timezone.isNotBlank() && timezone.length <= MAX_CAPTURED_ZONE_LENGTH) { "Invalid timezone" }
    }
}
