package com.openlattice.chronicle.collection

import java.time.OffsetDateTime
import java.util.UUID

/**
 * One append-only record in a study's participant collection-acknowledgment trail, persisted when a device POSTs a
 * [PlatformCollectionAcknowledgment] and shown to researchers beside the settings audit. Every source in one entry
 * belongs to [platform], and [build] is one of that platform's builds.
 *
 * Two timestamps are kept apart: [recordedAt] is the server-stamped receipt time (the audit anchor), and
 * [acknowledgedAt] is the advisory device-reported time.
 */
public data class CollectionAcknowledgmentEntry(
    val id: UUID = UUID.randomUUID(),
    val studyId: UUID,
    val participantId: String,
    val sourceRandomDeviceId: String,
    val platform: CollectionPlatform,
    /** The reporting build: an [AndroidFlavour] name for android, an [IosBuild] name for ios. */
    val build: String,
    val acknowledgedSources: Set<CollectionSource>,
    /** Device-reported acknowledgment time (advisory). */
    val acknowledgedAt: OffsetDateTime,
    val declinedSources: Set<CollectionSource> = emptySet(),
    /** Study-enabled sources the reporting device cannot collect (see [DeviceCollectionCapability]). */
    val unavailableSources: Set<CollectionSource> = emptySet(),
    /** What produced this decision (enrollment / toggle / settings-change / withdrawal). */
    val trigger: ConsentTrigger = ConsentTrigger.ENROLLMENT,
    /** Server-stamped authoritative receipt time (the audit anchor). */
    val recordedAt: OffsetDateTime = OffsetDateTime.now(),
    val appVersion: String? = null,
    /** Settings revision whose policy the participant accepted or declined. */
    val settingsVersion: Int? = null,
    /** Study consent/disclosure version presented with the settings snapshot. */
    val disclosureVersion: String? = null,
    /** Lowercase SHA-256 digest of the authoritative enrollment manifest reviewed by the participant. */
    val manifestDigest: String? = null,
    /** The phone's decision sequence number; the server assigns the next one for a client that sends none. */
    val decisionSeq: Long? = null,
    /** Current upload consent, computed by the server when researchers read the history. */
    val currentConsentedSources: Set<CollectionSource> = emptySet(),
) {
    init {
        require(build in platform.buildNames) { "$build is not a ${platform.name} build" }
        (acknowledgedSources + declinedSources + unavailableSources + currentConsentedSources).forEach { source ->
            require(source.platform == platform) { "${source.id} is not a ${platform.name} source" }
        }
        requireDisjointDecisions(acknowledgedSources, declinedSources, unavailableSources)
        requireDisclosure(disclosureVersion, manifestDigest)
    }

    public companion object {
        /** The trail entry for [acknowledgment] as the server records it. */
        @JvmStatic
        public fun from(
            acknowledgment: PlatformCollectionAcknowledgment,
            studyId: UUID,
            participantId: String,
            sourceRandomDeviceId: String,
            recordedAt: OffsetDateTime = OffsetDateTime.now(),
            id: UUID = UUID.randomUUID(),
            decisionSeq: Long? = acknowledgment.decisionSeq,
        ): CollectionAcknowledgmentEntry = CollectionAcknowledgmentEntry(
            id = id,
            studyId = studyId,
            participantId = participantId,
            sourceRandomDeviceId = sourceRandomDeviceId,
            platform = acknowledgment.platform,
            build = acknowledgment.buildName,
            acknowledgedSources = acknowledgment.acknowledgedSources,
            acknowledgedAt = acknowledgment.acknowledgedAt,
            declinedSources = acknowledgment.declinedSources,
            unavailableSources = acknowledgment.unavailableSources,
            trigger = acknowledgment.trigger,
            recordedAt = recordedAt,
            appVersion = acknowledgment.appVersion,
            settingsVersion = acknowledgment.settingsVersion,
            disclosureVersion = acknowledgment.disclosureVersion,
            manifestDigest = acknowledgment.manifestDigest,
            decisionSeq = decisionSeq,
        )
    }
}
