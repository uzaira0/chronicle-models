# Domain Contract Catalog

This catalog names each shared concept, its canonical owner, required consumers, and compatibility rules.

## Ownership Summary

| Concept family | Canonical owner | Required consumers |
| --- | --- | --- |
| Collection sources and state | `ontology/chronicle.linkml.yaml` enums `AndroidCollectionSource` and `IosCollectionSource`, generated into `AndroidCollectionSource.kt` and `IosCollectionSource.kt` | Android, iOS generated contracts, web generated domain constants, backend contract tests |
| Privacy classes and defaults | The ontology's `CollectionPrivacyClass` and each source's `defaultEnabled`, generated into `CollectionPrivacyClass.kt` and the source enums; `CollectionSettings` fills omitted sources from them | Android settings, iOS settings, web study configuration, backend/export policy tests |
| Android sensor types and mapping | `chronicle-models/src/main/kotlin/com/openlattice/chronicle/android/AndroidSensorType.kt` and each `android_sensor_*` source's `androidSensorType` annotation (`AndroidCollectionSource.forSensor`) | Android collection sources, web configuration UI, backend Android sensor ingestion tests |
| Study feature IDs | `chronicle-models/src/main/kotlin/com/openlattice/chronicle/study/StudyFeature.kt` | Web feature UI, backend study behavior, mobile study settings |
| Participation/export/lifecycle/status enums | `chronicle-models/src/main/java/com/openlattice/chronicle/data/ParticipationStatus.java`, `StudyLifecycleStatus.kt`, `ParticipantDataType.kt` | Web operations state, backend study APIs, generated mobile API/domain types |
| Consent triggers and data disposition | `ConsentTrigger.kt`, `CollectionDataDisposition.kt` | Web consent/admin UI, backend enforcement/export, mobile participation flows |
| HTTP paths and request/response shapes | `chronicle-api/chronicle.yaml` | Web OpenAPI types, iOS generated route builders and API DTOs, backend controller compatibility tests |
| iOS Screen Time captures | `chronicle-server/.../storage/ScreenTimeUsageCaptures.kt`, `ScreenTimeUsageUploadService.kt` | Bare iOS upload, export, survey usage; [column dictionary](../../../docs/PILOT-DATA.md#ios-screen-time) |
| Database tables/RLS/export behavior | `chronicle-server/src/main/resources/db/migration/` and backend services | Backend ingestion, streamed exports, contract tests only |

## Captured time zones

The upload limit is 100 UTF-16 code units. OpenAPI declares both the standard
`maxLength` (Unicode code points) and the application limit `x-maxLengthUtf16`.
The Kotlin generator checks each captured zone against `AndroidSensorSample.timezone`.
Swift counts `utf16` units. The same limit applies to the sensor and battery protobuf
parsers. A supplementary character consumes two units.

Android and protobuf use `timezone`. Research JSON uses `zone` and Screen Time
uses `timezoneIdentifier`. These spellings remain in queued records and requests.
Fresh PG19 stores exact text in `time_zones.name` or `android_usage_events.timezone`.
PostgreSQL `char_length` counts code points, so the application checks the limit before
storage. There is no new database constraint, truncation or change to downloads.

## Collection Sources

Each source is one platform API on one platform (`android_*`, `ios_*`), with its own upload path, request schema, table and export type; see `docs/design/per-platform-collection-sources.md` in the root repository. Source ids are stable external IDs. The canonical states are:

| State | Source rule | Consumer behavior |
| --- | --- | --- |
| Active | `active: true` in the ontology, so `active = true` in the generated enum and included by `activeSources`. | May appear in generated active lists, settings UI, backend ingestion matrices, and export eligibility checks. |
| Reserved/inactive | Present with `active = false`. | May be decoded and documented but must not be enabled by defaults or UI unless a future ADR activates it. |

Active source metadata must include:

- Stable ID.
- Privacy class.
- Default enablement (`defaultEnabled`), never true for a privacy class that is off by default.
- The builds that collect it (Android `flavours`, iOS `builds`) and the per-source settings it accepts (`options`).
- Fixture family when payload upload exists.

## Privacy Classes and Defaults

Canonical source: the ontology's `CollectionPrivacyClass` and per-source `defaultEnabled`, generated into `CollectionPrivacyClass.kt` and the source enums.

Required exported fields:

- Privacy class ID.
- Default-enabled value.
- Source-specific default.
- Policy note for whether consent or sensitive handling is expected.

Web may own display labels and explanatory copy but must prove exhaustive coverage for every active generated source ID.

## Android Sensor Types and Mapping

Canonical source:

- `chronicle-models/src/main/kotlin/com/openlattice/chronicle/android/AndroidSensorType.kt`
- The `androidSensorType` and `sensorDisplayOrder` annotations of each `android_sensor_*` source in the ontology

Required exported fields:

- Android sensor type ID.
- Mapped collection source ID.
- Active state of each mapped sensor source.
- Display order contract for deterministic admin/configuration surfaces.

Android runtime adapters remain native. Generated web/iOS values must not imply that non-Android platforms support Android sensor collection.

## Study Feature IDs

Canonical source: `StudyFeature.kt`.

Required exported fields:

- Feature ID.
- Active status.
- Optional required platform or backend capability when defined by future contract metadata.

Consumers:

- Web study creation/configuration UI.
- Backend study configuration validation.
- Mobile study behavior and settings.

## Participation, Export, Lifecycle, and Status Enums

Canonical sources:

- `ParticipationStatus.java`
- `StudyLifecycleStatus.kt`
- `ParticipantDataType.kt`
- Related DTOs in `chronicle-models`

Rules:

- Generated consumers must tolerate unknown server values for server-controlled lifecycle/status fields unless the API marks the enum closed.
- Existing persisted or wire values must not be renamed.
- Web Zod schemas may validate UI forms but should be generated from or checked against canonical values.

## Consent Triggers and Data Disposition

Canonical sources:

- `ConsentTrigger.kt`
- `CollectionDataDisposition.kt`

Rules:

- Consent trigger IDs are policy-significant and stable.
- Data disposition IDs are export/deletion-policy-significant and stable.
- Backend enforcement remains backend-owned and must be tested against generated value sets.

## Upload Envelope Schema Versions and Fixture Names

Canonical owner: `chronicle-models`, with ingestion proof in `chronicle-server`.

Required catalog fields:

- Module ID.
- Payload family name.
- Current schema version.
- Fixture file names.
- Expected time field semantics.
- Required identity/scoping fields.
- Backend handler and table target.

The [fixture registry](../../fixtures/payloads/registry.json) covers these envelopes.

- Android sensor data.
- Android usage events, including activity class, lifecycle and user fields.
- Android upload diagnostics.
- Android sensor availability and display context.
- Screen Time usage (record schema 1, `screen-time-usage`).
- Screen Time usage with hour totals (record schema 2, `screen-time-usage-v2`).
- Device settings.
- Battery telemetry.
- Interaction events.
- App audio activity and content.
- Notification activity.
- Sleep events.
- Activity recognition.
- Health metrics.
- Connectivity state.
- App network usage.
- iOS device enrollment.
- iOS screen state, motion activity, pedometer, battery, network path, sound classification and user identification.

## Backward Compatibility

- Removed collectors and their payload values are absent.
- Unknown values from API responses must not crash generated clients.
- Generated consumers must expose active and all-known value lists separately.
- Coordinated wire changes update OpenAPI, generators, fixtures, and app/server deployment together.
- iOS Screen Time is the exception that cannot deploy together: installed servers keep older releases. Each
  accepted upload reply carries `X-Chronicle-Screen-Time-Schema` (the highest record schema the server stores).
  The app sends schema 2 shapes (`deviceHour`, `categoryHour`, the new fields) only to a server that named 2, and
  the schema-1 shape to any other.
