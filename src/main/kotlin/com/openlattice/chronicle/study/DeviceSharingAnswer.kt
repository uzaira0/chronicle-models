package com.openlattice.chronicle.study

import java.time.OffsetDateTime

/**
 * A participant's answer to whether anyone else uses the phone. Sent at enrollment (SourceDevice.sharedDevice) and
 * again whenever the participant changes it (POST .../participant/{participantId}/device-sharing); the server keeps
 * every answer with its time for the DeviceSharing and ParticipantHistory downloads.
 */
public data class DeviceSharingAnswer(
    val sharedDevice: Boolean,
    val answeredAt: OffsetDateTime,
) {
    public val status: DeviceSharingStatus
        get() = if (sharedDevice) DeviceSharingStatus.SHARED else DeviceSharingStatus.NON_SHARED
}
