package com.openlattice.chronicle.collection

import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.databind.DeserializationContext
import com.fasterxml.jackson.databind.JsonDeserializer
import com.fasterxml.jackson.databind.annotation.JsonDeserialize
import com.openlattice.chronicle.study.ParticipantDataType

/**
 * One collection source: exactly one platform API on exactly one platform, with its own upload path, request
 * schema, table and export type. The values are generated from `ontology/chronicle.linkml.yaml` into
 * [AndroidCollectionSource] and [IosCollectionSource]; nothing here lists ids by hand.
 *
 * Every id starts with its platform (`android_`, `ios_`), so an id alone names its platform and [fromIdOrNull]
 * resolves it without a platform hint. Researcher-facing records (acknowledgment history, audit) carry ids of
 * both platforms in one field; device-facing settings and acknowledgments use the platform enum directly.
 */
@JsonDeserialize(using = CollectionSourceDeserializer::class)
public sealed interface CollectionSource {
    /** Stable wire id, `<platform>_<api>`. */
    public val id: String

    /** The one platform whose app collects this source. */
    public val platform: CollectionPlatform

    /** Privacy tier of the rows this source produces. */
    public val privacyClass: CollectionPrivacyClass

    /** `false` for an id reserved for a known platform API that no collector implements yet. */
    public val active: Boolean

    /** Whether the participant decides this source individually (accept, decline) before it collects. */
    public val consentGated: Boolean

    /** Whether a study that omits this source collects it. Never `true` for a privacy class that is off by default. */
    public val defaultEnabled: Boolean

    /** Whether the platform runtime enforces the source's `collectionCadence` interval. */
    public val intervalGated: Boolean

    /** Whether a device whose build includes this source may still lack it (hardware or an OS service). */
    public val deviceDependent: Boolean

    /** The per-source settings fields this source accepts; any other option field is a write-time error. */
    public val options: Set<CollectionSourceOption>

    /** Upload path template for an active source; `null` for a reserved one. */
    public val uploadPath: String?

    /** OpenAPI component schema of one uploaded row (or of the upload envelope). */
    public val requestSchema: String?

    /** Server table the source's rows land in. */
    public val table: String?

    /** The researcher download/export type of this source's rows. */
    public val exportType: ParticipantDataType?

    public companion object {
        /** Resolves an id of either platform; `null` for an id no generated source carries. */
        @JvmStatic
        public fun fromIdOrNull(id: String): CollectionSource? =
            AndroidCollectionSource.fromIdOrNull(id) ?: IosCollectionSource.fromIdOrNull(id)

        @JvmStatic
        public fun fromId(id: String): CollectionSource =
            fromIdOrNull(id) ?: throw IllegalArgumentException("Unknown collection source: $id")

        /** Every source of both platforms, Android first, each in ontology order. */
        @JvmStatic
        public val entries: List<CollectionSource> = AndroidCollectionSource.entries + IosCollectionSource.entries
    }
}

/** Reads a source id of either platform; an unknown id is an error here (strict, researcher- and server-side). */
public class CollectionSourceDeserializer : JsonDeserializer<CollectionSource>() {
    override fun deserialize(parser: JsonParser, context: DeserializationContext): CollectionSource {
        val id = parser.valueAsString
        return CollectionSource.fromIdOrNull(id)
            ?: throw context.weirdStringException(id, CollectionSource::class.java, "Unknown collection source")
    }
}
