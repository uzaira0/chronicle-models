package com.openlattice.chronicle.collection

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class CollectionConsentPolicyTest {
    private val android = setOf(CollectionPlatform.android)
    private val both = setOf(CollectionPlatform.android, CollectionPlatform.ios)

    private fun androidOnly(version: Int, vararg sources: Pair<AndroidCollectionSource, AndroidSourceSetting>) =
        CollectionSettings(android = AndroidCollectionSection(mapOf(*sources)), ios = IosCollectionSection(),
            settingsVersion = version)

    @Test fun exhaustiveConsentChanges() {
        val rows = TestMappers.json().readTree(File("fixtures/collection-consent.json"))
        val source = AndroidCollectionSource.BATTERY
        rows.forEach { row ->
            val revisions = row["revisions"].map { TestMappers.json().treeToValue(it, CollectionSettings::class.java) }
            val decision = IssuedCollectionDecisionState.entries.singleOrNull { it.name == row["decision"].asText() }
            val policySurvives = decision != null && sourceDecisionSurvives(source, 1, revisions.last(), revisions)
            val declineStands = decision == IssuedCollectionDecisionState.DECLINED &&
                requiredDeclineStands(source, 1, revisions.last(), revisions)
            assertEquals(row["name"].asText(), row["survives"].asBoolean(), policySurvives || declineStands)
            val initial = revisions.first().effectiveSettings(source)
            val latest = revisions.last().withConsentEpochs(revisions).effectiveSettings(source)
            assertEquals(row["name"].asText(), policySurvives,
                decision != null && sourceDecisionSurvives(latest, 1, initial.enabled))
            assertEquals(row["name"].asText(), declineStands,
                decision == IssuedCollectionDecisionState.DECLINED && requiredDeclineStands(initial.enabled, latest))
            assertEquals(row["name"].asText(), row["halted"].asBoolean(), collectionIsHalted(revisions.last(), revisions,
                android, decision?.let { mapOf(source to IssuedCollectionDecision(it, 1)) }.orEmpty()))
        }
    }

    /** Proof is needed to extend an acceptance, not to keep a refusal: an unprovable ledger keeps the decline. */
    @Test fun requiredDeclineStandsWhenTheLedgerCannotProveADisable() {
        val source = AndroidCollectionSource.BATTERY
        val v1 = androidOnly(1, source to AndroidSourceSetting(enabled = true, required = true))
        val v3 = v1.copy(settingsVersion = 3)
        val declined = mapOf(source to IssuedCollectionDecision(IssuedCollectionDecisionState.DECLINED, 1))
        assertEquals("gapped ledger", true, collectionIsHalted(v3, listOf(v1, v3), android, declined))
        assertEquals("latest absent from the ledger", true, collectionIsHalted(v3, listOf(v1), android, declined))
        val disabled = androidOnly(3, source to AndroidSourceSetting(enabled = false, required = true))
        assertEquals("latest disabled", false, collectionIsHalted(disabled, listOf(v1), android, declined))
    }

    @Test fun ledgerBehindTheCurrentSettingsForcesReconsentInsteadOfFailing() {
        val source = AndroidCollectionSource.BATTERY
        val issued = androidOnly(1, source to AndroidSourceSetting(enabled = true))
        val current = androidOnly(2, source to AndroidSourceSetting(enabled = true, collectionCadence = CollectionCadence(60)))
        listOf(listOf(issued), listOf(issued, issued.copy(settingsVersion = 2))).forEach { ledger ->
            assertEquals(2, current.withConsentEpochs(ledger).effectiveSettings(source).consentEpoch)
        }
        assertEquals(1, issued.withConsentEpochs(listOf(issued)).effectiveSettings(source).consentEpoch)
    }

    @Test fun consentEpochsAreKeptPerPlatformSection() {
        val v1 = CollectionSettings.defaults()
        val v2 = v1.copy(settingsVersion = 2, ios = IosCollectionSection(mapOf(
            IosCollectionSource.BATTERY to IosSourceSetting(enabled = false))))
        val v3 = v2.copy(settingsVersion = 3, ios = IosCollectionSection())
        val current = v3.withConsentEpochs(listOf(v1, v2, v3))
        assertEquals("disabled then re-enabled: re-consent", 3, current.effectiveSettings(IosCollectionSource.BATTERY).consentEpoch)
        assertEquals("untouched Android source", 1, current.effectiveSettings(AndroidCollectionSource.BATTERY).consentEpoch)
    }

    /** A participant's required decline halts only when the participant has a device on that source's platform. */
    @Test fun onlyTheParticipantsPlatformsCount() {
        val settings = CollectionSettings.defaults().copy(ios = IosCollectionSection(mapOf(
            IosCollectionSource.BATTERY to IosSourceSetting(enabled = true, required = true))))
        val declined = mapOf<CollectionSource, IssuedCollectionDecision>(
            IosCollectionSource.BATTERY to IssuedCollectionDecision(IssuedCollectionDecisionState.DECLINED, 1))
        assertEquals(false, collectionIsHalted(settings, listOf(settings), android, declined))
        assertEquals(true, collectionIsHalted(settings, listOf(settings), both, declined))
        val androidState = participantConsentState(settings, listOf(settings), android, emptyMap())
        assertEquals(emptySet<CollectionSource>(), androidState.declinedRequiredSources)
        assertEquals(settings.android.effectiveEnabledSources().filter { it.consentGated }.toSet(),
            androidState.sourcesAwaitingDecision)
        val bothState = participantConsentState(settings, listOf(settings), both, declined)
        assertEquals(setOf<CollectionSource>(IosCollectionSource.BATTERY), bothState.declinedRequiredSources)
        assertEquals(true, IosCollectionSource.SCREEN_TIME in bothState.sourcesAwaitingDecision)
    }

    /** An upload of one source is admitted on that source's own consent: enabled and accepted, nothing else. */
    @Test fun anUploadIsJudgedOnItsOwnSource() {
        // ios_battery is off by default (the App Store build does not collect it); this study turns it on.
        val settings = CollectionSettings.defaults().copy(ios = IosCollectionSection(mapOf(
            IosCollectionSource.BATTERY to IosSourceSetting.defaultFor(IosCollectionSource.BATTERY).withEnabled(true))))
        val accepted = mapOf<CollectionSource, IssuedCollectionDecision>(
            IosCollectionSource.BATTERY to IssuedCollectionDecision(IssuedCollectionDecisionState.ACCEPTED, 1))
        val ios = setOf(CollectionPlatform.ios)
        assertEquals(false, collectionIsHalted(settings, listOf(settings), ios, accepted, setOf(IosCollectionSource.BATTERY)))
        assertEquals("not accepted", true,
            collectionIsHalted(settings, listOf(settings), ios, accepted, setOf(IosCollectionSource.SCREEN_TIME)))
        assertEquals("not enabled", true,
            collectionIsHalted(settings, listOf(settings), ios, accepted, setOf(IosCollectionSource.PEDOMETER)))
        val diagnostics = AndroidCollectionSource.UPLOAD_DIAGNOSTICS
        assertEquals(true, collectionIsHalted(settings, listOf(settings), android, emptyMap(), setOf(diagnostics)))
        for (decision in listOf(IssuedCollectionDecisionState.DECLINED, IssuedCollectionDecisionState.ACCEPTED)) {
            assertEquals(decision != IssuedCollectionDecisionState.ACCEPTED, collectionIsHalted(settings, listOf(settings),
                android, mapOf(diagnostics to IssuedCollectionDecision(decision, 1)), setOf(diagnostics)))
        }
    }
}
