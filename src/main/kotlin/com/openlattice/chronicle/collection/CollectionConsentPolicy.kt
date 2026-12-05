package com.openlattice.chronicle.collection

import com.openlattice.chronicle.study.StudyFeature
import com.openlattice.chronicle.study.StudySettingType
import com.openlattice.chronicle.study.StudySettings

/** A decision cites an immutable server-issued settings revision. */
public enum class IssuedCollectionDecisionState { ACCEPTED, DECLINED, UNAVAILABLE }

public data class IssuedCollectionDecision(
    val state: IssuedCollectionDecisionState,
    val settingsVersion: Int,
)

/** A decision survives every settings edit while the source stays enabled; only a disable then re-enable resets it. */
public fun sourceDecisionSurvives(
    current: SourceSetting,
    decisionVersion: Int = current.consentEpoch,
    previousEnabled: Boolean = true,
): Boolean = previousEnabled && current.enabled && decisionVersion >= current.consentEpoch

public fun sourceDecisionSurvives(
    source: CollectionSource,
    decisionVersion: Int,
    latest: CollectionSettings,
    revisions: List<CollectionSettings>,
): Boolean = issuedRun(source, decisionVersion, latest, revisions)?.let { run -> run.all { it.enabled } } == true

/** A policy edit never voids an explicit required decline; only a disable resets it, as on the phone's applied state. */
public fun requiredDeclineStands(previousEnabled: Boolean, current: SourceSetting): Boolean =
    previousEnabled && current.enabled && current.required

/** Proof extends an acceptance, not a refusal: a ledger that cannot prove a disable keeps the decline. */
public fun requiredDeclineStands(
    source: CollectionSource,
    decisionVersion: Int,
    latest: CollectionSettings,
    revisions: List<CollectionSettings>,
): Boolean = issuedRun(source, decisionVersion, latest, revisions)?.let { run ->
    run.all { it.enabled } && requiredDeclineStands(run.first().enabled, run.last())
} ?: requiredDeclineStands(previousEnabled = true, current = latest.effectiveSettings(source))

/** The source's policy at every issued revision from the decision through [latest]; null when the ledger cannot prove it. */
private fun issuedRun(
    source: CollectionSource,
    decisionVersion: Int,
    latest: CollectionSettings,
    revisions: List<CollectionSettings>,
): List<SourceSetting>? {
    val byVersion = revisions.associateBy { it.settingsVersion }
    if (byVersion.size != revisions.size || byVersion[latest.settingsVersion] != latest ||
        decisionVersion <= 0 || decisionVersion > latest.settingsVersion ||
        latest.settingsVersion.toLong() - decisionVersion + 1 > byVersion.size) return null
    return (decisionVersion..latest.settingsVersion).map { byVersion[it]?.effectiveSettings(source) ?: return null }
}

/**
 * Carries disable resets across missed revisions, per source in each platform section. A source whose current policy
 * the ledger does not record at this version gets this version as its epoch: re-consent, never a stale survival.
 */
public fun CollectionSettings.withConsentEpochs(revisions: List<CollectionSettings>): CollectionSettings {
    val ordered = revisions.sortedBy { it.settingsVersion }
    fun epoch(source: CollectionSource, current: SourceSetting): Int {
        val policies = ordered.associate { it.settingsVersion to it.effectiveSettings(source) }
        if (policies[settingsVersion] != current) return settingsVersion
        var epoch = ordered.first().settingsVersion
        ordered.zipWithNext().forEach { (before, after) ->
            if (after.settingsVersion != before.settingsVersion + 1 || !sourceDecisionSurvives(
                    policies.getValue(after.settingsVersion),
                    previousEnabled = policies.getValue(before.settingsVersion).enabled)) epoch = after.settingsVersion
        }
        return epoch
    }
    return copy(
        android = AndroidCollectionSection(android.effectiveSources().mapValues { (source, current) ->
            current.withConsentEpoch(epoch(source, current))
        }),
        ios = IosCollectionSection(ios.effectiveSources().mapValues { (source, current) ->
            current.withConsentEpoch(epoch(source, current))
        }),
    )
}

/**
 * The participant's standing decisions as the server reads them: required sources whose decline halts the
 * participant's collection, and enabled sources still waiting for the participant's decision, which wait individually.
 */
public data class ParticipantConsentState(
    val declinedRequiredSources: Set<CollectionSource>,
    val sourcesAwaitingDecision: Set<CollectionSource>,
)

/** Only an explicit required decline halts the whole study; undecided sources wait individually. */
public fun requiredDecisionHaltsCollection(enabled: Boolean, required: Boolean, declined: Boolean): Boolean =
    enabled && required && declined

/**
 * Upload admission and the global halt use the same standing decisions as reconciliation; survival governs
 * acceptances. [platforms] are the platforms the participant has enrolled devices on: a required source of another
 * platform never halts them. Each upload is judged on its own source in [uploadSources].
 */
public fun collectionIsHalted(
    latestSettings: CollectionSettings,
    issuedRevisions: List<CollectionSettings>,
    platforms: Set<CollectionPlatform>,
    decisions: Map<out CollectionSource, IssuedCollectionDecision>,
    uploadSources: Set<CollectionSource> = emptySet(),
): Boolean = standingRequiredDeclines(latestSettings, issuedRevisions, platforms, decisions).isNotEmpty() ||
    uploadSources.any { source ->
        val policy = latestSettings.effectiveSources(source.platform)[source]
        val decision = decisions[source]
        policy?.enabled != true || (source.consentGated &&
            (decision?.state != IssuedCollectionDecisionState.ACCEPTED ||
                !sourceDecisionSurvives(source, decision.settingsVersion, latestSettings, issuedRevisions)))
    }

/** Required sources of the participant's [platforms] whose explicit decline still stands: any one halts collection. */
public fun standingRequiredDeclines(
    latestSettings: CollectionSettings,
    issuedRevisions: List<CollectionSettings>,
    platforms: Set<CollectionPlatform>,
    decisions: Map<out CollectionSource, IssuedCollectionDecision>,
): Set<CollectionSource> = platforms.sorted().flatMap { latestSettings.effectiveSources(it).entries }.filter { (source, policy) ->
    val decision = decisions[source]
    source.consentGated && requiredDecisionHaltsCollection(policy.enabled, policy.required,
        decision?.state == IssuedCollectionDecisionState.DECLINED) &&
        requiredDeclineStands(source, checkNotNull(decision).settingsVersion, latestSettings, issuedRevisions)
}.map { it.key }.toCollection(LinkedHashSet())

/** The participant's standing for the participants page, read by the same rules that admit uploads. */
public fun participantConsentState(
    latestSettings: CollectionSettings,
    issuedRevisions: List<CollectionSettings>,
    platforms: Set<CollectionPlatform>,
    decisions: Map<out CollectionSource, IssuedCollectionDecision>,
): ParticipantConsentState {
    val declined = standingRequiredDeclines(latestSettings, issuedRevisions, platforms, decisions)
    val awaiting = platforms.sorted().flatMap { latestSettings.effectiveSources(it).entries }.filter { (source, policy) ->
        val decision = decisions[source]
        source.consentGated && policy.enabled && source !in declined &&
            (decision == null || !sourceDecisionSurvives(source, decision.settingsVersion, latestSettings, issuedRevisions))
    }.map { it.key }.toCollection(LinkedHashSet())
    return ParticipantConsentState(declined, awaiting)
}

/**
 * The feature switch narrows collection without rewriting the researcher's stored choices: with data collection off,
 * only operational diagnostics stay enabled.
 */
public fun collectionSettingsForFeatures(settings: StudySettings, features: Set<String>): StudySettings {
    val collection = settings[StudySettingType.DataCollection] as? CollectionSettings ?: return settings
    if (StudyFeature.CHRONICLE_DATA_COLLECTION.name in features) {
        return StudySettings(settings + (StudySettingType.DataCollection to collection.copy(
            android = AndroidCollectionSection(collection.android.effectiveSources()),
            ios = IosCollectionSection(collection.ios.effectiveSources()),
        )))
    }
    fun keeps(source: CollectionSource): Boolean = source.privacyClass == CollectionPrivacyClass.OPERATIONAL_DIAGNOSTICS
    val narrowed = collection.copy(
        android = AndroidCollectionSection(collection.android.effectiveSources().mapValues { (source, setting) ->
            if (keeps(source)) setting else setting.withEnabled(false)
        }),
        ios = IosCollectionSection(collection.ios.effectiveSources().mapValues { (source, setting) ->
            if (keeps(source)) setting else setting.withEnabled(false)
        }),
    )
    return StudySettings(settings + (StudySettingType.DataCollection to narrowed))
}
