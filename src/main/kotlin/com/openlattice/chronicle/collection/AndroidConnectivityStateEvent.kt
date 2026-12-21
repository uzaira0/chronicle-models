package com.openlattice.chronicle.collection

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.openlattice.chronicle.generated.MAX_CAPTURED_ZONE_LENGTH
import java.time.OffsetDateTime

/**
 * What produced a [AndroidConnectivityStateEvent]: a `ConnectivityManager.NetworkCallback` change, the scheduled
 * snapshot, or airplane mode turning on or off (`Intent.ACTION_AIRPLANE_MODE_CHANGED`). Changes are timed at the change.
 */
public enum class ConnectivityEventType { AVAILABLE, LOST, CHANGED, SNAPSHOT, AIRPLANE_MODE_CHANGED }

/** Active network transport, collapsed from `NetworkCapabilities.TRANSPORT_*`. */
public enum class NetworkTransport { WIFI, CELLULAR, ETHERNET, VPN, BLUETOOTH, NONE, OTHER }

/**
 * One content-free connectivity-state sample produced by the `connectivity_state` collection module.
 *
 * Derived from `ConnectivityManager` / `NetworkCapabilities`: the active transport plus metered and
 * validated-internet flags. **No SSID, BSSID, IP, or cell identifiers** are captured — those would be
 * a location proxy. `DEVICE_STATE_METADATA`-class, opt-in (default OFF). No `apiKey`, signing secret,
 * or `participantId` field. Unknown JSON fields are ignored for forward compatibility.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class AndroidConnectivityStateEvent(
    /** Stable per-event identifier, used for de-duplication on insert/upload. */
    public val id: String,
    /** Sample time in UTC. */
    public val timestamp: OffsetDateTime,
    /** Device-default time-zone id at sample time. */
    public val timezone: String,
    /** The transition that produced this sample. */
    public val eventType: ConnectivityEventType,
    /** Active network transport at sample time. */
    public val transport: NetworkTransport,
    /** Whether a network was connected at sample time. */
    public val connected: Boolean,
    /** Whether the active network is metered (`isActiveNetworkMetered`); when known. */
    public val metered: Boolean? = null,
    /** Whether the active network has validated internet (`NET_CAPABILITY_VALIDATED`); when known. */
    public val validated: Boolean? = null,
    /** Whether airplane mode is on (`Settings.Global.AIRPLANE_MODE_ON`); when known. */
    public val airplaneMode: Boolean? = null,
) {
    init {
        require(timezone.length <= MAX_CAPTURED_ZONE_LENGTH) { "Timezone exceeds maximum length" }
        require(id.isNotBlank()) { "AndroidConnectivityStateEvent.id must not be blank" }
        require(timezone.isNotBlank()) { "AndroidConnectivityStateEvent.timezone must not be blank" }
        require(eventType != ConnectivityEventType.AIRPLANE_MODE_CHANGED || airplaneMode != null) {
            "An airplane mode change row says whether airplane mode is on"
        }
    }
}
