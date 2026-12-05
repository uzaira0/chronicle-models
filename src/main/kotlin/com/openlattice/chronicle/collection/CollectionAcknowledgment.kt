package com.openlattice.chronicle.collection

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.openlattice.chronicle.generated.CollectionAcknowledgmentConstraints.MAX_APP_VERSION_UTF16_LENGTH
import jakarta.validation.constraints.Size
import java.time.OffsetDateTime

/**
 * A participant's on-device consent decision snapshot, POSTed to `{platform}/collection-ack` when the phone's consent
 * picture changes: the sources accepted, declined, and unavailable on this device, plus what triggered the decision.
 * The server diffs these into the per-participant consent history ([CollectionAcknowledgmentEntry]).
 *
 * The build that took the decision decides what may be unavailable ([DeviceCollectionCapability]): a source the
 * build does not collect is reported unavailable, never accepted or declined, and only such a source or a
 * device-dependent one may be unavailable.
 *
 * [acknowledgedAt] is the device-reported time and advisory only; the server stamps its own receipt time.
 * Carries no apiKey or other credential: auth rides the `X-Api-Key` / `X-Chronicle-Random-Device-Id` headers.
 */
public sealed interface PlatformCollectionAcknowledgment {
    @get:JsonIgnore
    public val platform: CollectionPlatform

    /** The reporting build's wire name: an [AndroidFlavour] or [IosBuild] name. */
    @get:JsonIgnore
    public val buildName: String
    public val acknowledgedSources: Set<CollectionSource>
    public val acknowledgedAt: OffsetDateTime
    public val declinedSources: Set<CollectionSource>
    public val unavailableSources: Set<CollectionSource>
    public val trigger: ConsentTrigger
    public val appVersion: String?
    public val settingsVersion: Int?
    public val disclosureVersion: String?
    public val manifestDigest: String?
    public val decisionSeq: Long?
}

/** An Android phone's consent snapshot. Only Android source ids are accepted. */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class AndroidCollectionAcknowledgment(
    /** The flavour that took the decision. */
    val flavour: AndroidFlavour,
    override val acknowledgedSources: Set<AndroidCollectionSource>,
    override val acknowledgedAt: OffsetDateTime,
    override val declinedSources: Set<AndroidCollectionSource> = emptySet(),
    override val unavailableSources: Set<AndroidCollectionSource> = emptySet(),
    override val trigger: ConsentTrigger = ConsentTrigger.ENROLLMENT,
    @field:Size(max = MAX_APP_VERSION_UTF16_LENGTH, message = "App version exceeds maximum length")
    override val appVersion: String? = null,
    override val settingsVersion: Int? = null,
    override val disclosureVersion: String? = null,
    override val manifestDigest: String? = null,
    override val decisionSeq: Long? = null,
) : PlatformCollectionAcknowledgment {
    @get:JsonIgnore
    override val platform: CollectionPlatform get() = CollectionPlatform.android

    @get:JsonIgnore
    override val buildName: String get() = flavour.name

    init {
        requireValidAcknowledgment(this)
        (acknowledgedSources + declinedSources).forEach { source ->
            require(DeviceCollectionCapability.collects(flavour, source)) {
                "The ${flavour.name} build does not collect ${source.id}; report it unavailable"
            }
        }
        unavailableSources.forEach { source ->
            require(DeviceCollectionCapability.mayBeUnavailable(flavour, source)) {
                "The ${flavour.name} build collects ${source.id} on every device; it cannot be unavailable"
            }
        }
    }
}

/** An iPhone's consent snapshot. Only iOS source ids are accepted. */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class IosCollectionAcknowledgment(
    /** The build that took the decision. */
    val build: IosBuild,
    override val acknowledgedSources: Set<IosCollectionSource>,
    override val acknowledgedAt: OffsetDateTime,
    override val declinedSources: Set<IosCollectionSource> = emptySet(),
    override val unavailableSources: Set<IosCollectionSource> = emptySet(),
    override val trigger: ConsentTrigger = ConsentTrigger.ENROLLMENT,
    @field:Size(max = MAX_APP_VERSION_UTF16_LENGTH, message = "App version exceeds maximum length")
    override val appVersion: String? = null,
    override val settingsVersion: Int? = null,
    override val disclosureVersion: String? = null,
    override val manifestDigest: String? = null,
    override val decisionSeq: Long? = null,
) : PlatformCollectionAcknowledgment {
    @get:JsonIgnore
    override val platform: CollectionPlatform get() = CollectionPlatform.ios

    @get:JsonIgnore
    override val buildName: String get() = build.name

    init {
        requireValidAcknowledgment(this)
        (acknowledgedSources + declinedSources).forEach { source ->
            require(DeviceCollectionCapability.collects(build, source)) {
                "The ${build.name} build does not collect ${source.id}; report it unavailable"
            }
        }
        unavailableSources.forEach { source ->
            require(DeviceCollectionCapability.mayBeUnavailable(build, source)) {
                "The ${build.name} build collects ${source.id} on every device; it cannot be unavailable"
            }
        }
    }
}

private val MANIFEST_DIGEST: Regex = Regex("^[0-9a-f]{64}$")

private fun requireValidAcknowledgment(ack: PlatformCollectionAcknowledgment) {
    require(ack.acknowledgedSources.isNotEmpty() || ack.declinedSources.isNotEmpty() || ack.unavailableSources.isNotEmpty()) {
        "A collection acknowledgment must record at least one accepted, declined, or unavailable source"
    }
    requireDisjointDecisions(ack.acknowledgedSources, ack.declinedSources, ack.unavailableSources)
    val appVersion = ack.appVersion
    require(appVersion == null || appVersion.length <= MAX_APP_VERSION_UTF16_LENGTH) { "appVersion is too long" }
    require(ack.decisionSeq == null || ack.decisionSeq!! > 0) { "decisionSeq must be positive when supplied: ${ack.decisionSeq}" }
    require(ack.settingsVersion == null || ack.settingsVersion!! > 0) {
        "settingsVersion must be positive when supplied: ${ack.settingsVersion}"
    }
    requireDisclosure(ack.disclosureVersion, ack.manifestDigest)
}

internal fun requireDisjointDecisions(
    acknowledged: Set<CollectionSource>,
    declined: Set<CollectionSource>,
    unavailable: Set<CollectionSource>,
) {
    require(acknowledged.intersect(declined).isEmpty()) { "A source cannot be both accepted and declined in the same snapshot" }
    require(acknowledged.intersect(unavailable).isEmpty()) {
        "A source cannot be both accepted and unavailable in the same snapshot"
    }
    require(declined.intersect(unavailable).isEmpty()) { "A source cannot be both declined and unavailable in the same snapshot" }
}

internal fun requireDisclosure(disclosureVersion: String?, manifestDigest: String?) {
    require(disclosureVersion == null || disclosureVersion.isNotBlank()) { "disclosureVersion must not be blank when supplied" }
    require(manifestDigest == null || MANIFEST_DIGEST.matches(manifestDigest)) {
        "manifestDigest must be a lowercase SHA-256 hex digest when supplied"
    }
    require((disclosureVersion == null) == (manifestDigest == null)) {
        "disclosureVersion and manifestDigest must be supplied together"
    }
}
