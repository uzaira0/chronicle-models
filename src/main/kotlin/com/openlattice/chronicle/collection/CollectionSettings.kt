package com.openlattice.chronicle.collection

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.databind.DeserializationContext
import com.fasterxml.jackson.databind.JsonDeserializer
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.annotation.JsonDeserialize
import com.openlattice.chronicle.study.StudySetting
import com.openlattice.chronicle.study.StudySettingType

/**
 * The [StudySettingType.DataCollection] study setting: an [android] section and an [ios] section, each accepting
 * only its own platform's source ids. Researchers read and write the whole setting; a device reads only its
 * platform's projection ([projection]).
 *
 * Reading is tolerant so a stored setting always loads: an id a section does not accept, and a field a source does
 * not accept, are kept aside rather than failing the read. [writeErrors] reports them, naming the id and section,
 * and a settings write must call [requireWritable].
 *
 * Carries no apiKey, signing secret or participantId: it is pure configuration.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class CollectionSettings(
    val android: AndroidCollectionSection,
    val ios: IosCollectionSection,
    /** Shape of this setting; [CURRENT_VERSION]. */
    val version: Int = CURRENT_VERSION,
    /** Server-controlled revision of the setting's content, distinct from [version]. */
    val settingsVersion: Int = INITIAL_SETTINGS_VERSION,
) : StudySetting {
    init {
        require(version == CURRENT_VERSION) { "CollectionSettings.version must be $CURRENT_VERSION: $version" }
        require(settingsVersion > 0) { "settingsVersion must be positive: $settingsVersion" }
    }

    /** Every active source of [platform] with its effective setting. */
    public fun effectiveSources(platform: CollectionPlatform): Map<out CollectionSource, SourceSetting> =
        when (platform) {
            CollectionPlatform.android -> android.effectiveSources()
            CollectionPlatform.ios -> ios.effectiveSources()
        }

    public fun effectiveSettings(source: AndroidCollectionSource): AndroidSourceSetting = android.effectiveSettings(source)

    public fun effectiveSettings(source: IosCollectionSource): IosSourceSetting = ios.effectiveSettings(source)

    public fun effectiveSettings(source: CollectionSource): SourceSetting = when (source) {
        is AndroidCollectionSource -> android.effectiveSettings(source)
        is IosCollectionSource -> ios.effectiveSettings(source)
    }

    /** What a device of [platform] reads. */
    public fun projection(platform: CollectionPlatform): PlatformCollectionSettings = when (platform) {
        CollectionPlatform.android -> androidProjection()
        CollectionPlatform.ios -> iosProjection()
    }

    public fun androidProjection(): AndroidCollectionSettings =
        AndroidCollectionSettings(version, settingsVersion, android.effectiveSources())

    public fun iosProjection(): IosCollectionSettings = IosCollectionSettings(version, settingsVersion, ios.effectiveSources())

    /** Every reason this setting cannot be written, each naming the source id and section; empty when it can. */
    public fun writeErrors(): List<String> = android.writeErrors() + ios.writeErrors()

    /** This setting, or an [IllegalArgumentException] listing every [writeErrors] entry. */
    public fun requireWritable(): CollectionSettings {
        val errors = writeErrors()
        require(errors.isEmpty()) { errors.joinToString("; ") }
        return this
    }

    /** Researcher input and stored policy never carry read-side consent evidence. */
    public fun withoutConsentEpochs(): CollectionSettings = copy(
        android = android.copy(sources = android.sources.mapValues { (_, setting) ->
            setting.withConsentEpoch(INITIAL_SETTINGS_VERSION)
        }),
        ios = ios.copy(sources = ios.sources.mapValues { (_, setting) -> setting.withConsentEpoch(INITIAL_SETTINGS_VERSION) }),
    )

    public companion object {
        /** Version 3: per-platform sections of per-platform sources. */
        public const val CURRENT_VERSION: Int = 3
        public const val INITIAL_SETTINGS_VERSION: Int = 1

        /** A study that names no source: every active source at its ontology default. */
        @JvmStatic
        public fun defaults(): CollectionSettings = CollectionSettings(AndroidCollectionSection(), IosCollectionSection())
    }
}

/** The android section: Android sources only. */
@JsonDeserialize(using = AndroidCollectionSectionDeserializer::class)
public data class AndroidCollectionSection(
    /** Per-source settings; an active source left out takes [AndroidSourceSetting.defaultFor]. */
    val sources: Map<AndroidCollectionSource, AndroidSourceSetting> = emptyMap(),
    /** Ids the read found that this section does not accept (unknown, or iOS ids). Never written. */
    @get:JsonIgnore val rejectedSourceIds: Set<String> = emptySet(),
    /** Fields the read found on a source entry that the source does not accept. Never written. */
    @get:JsonIgnore val rejectedFields: Map<AndroidCollectionSource, Set<String>> = emptyMap(),
) {
    public fun effectiveSettings(source: AndroidCollectionSource): AndroidSourceSetting =
        sources[source]?.effectiveFor(source) ?: AndroidSourceSetting.defaultFor(source)

    /** Every active Android source with its effective setting, in ontology order. */
    public fun effectiveSources(): Map<AndroidCollectionSource, AndroidSourceSetting> =
        AndroidCollectionSource.activeSources.associateWith(::effectiveSettings)

    public fun effectiveEnabledSources(): Set<AndroidCollectionSource> =
        effectiveSources().filterValues { it.enabled }.keys.toCollection(LinkedHashSet())

    /** Enabled, consent-gated sources the study requires. */
    public fun effectiveRequiredSources(): Set<AndroidCollectionSource> =
        effectiveSources().filter { (source, setting) -> source.consentGated && setting.enabled && setting.required }
            .keys.toCollection(LinkedHashSet())

    internal fun writeErrors(): List<String> = sectionWriteErrors(CollectionPlatform.android, rejectedSourceIds,
        sources.mapValues { (source, setting) -> sourceWriteErrors(source, setting, rejectedFields[source].orEmpty()) +
            sensorPolicyErrors(source, setting) })

    private fun sensorPolicyErrors(source: AndroidCollectionSource, setting: AndroidSourceSetting): List<String> {
        val sensors = setting.sensorPolicy?.sensors ?: return emptyList()
        val own = setOfNotNull(source.sensorType)
        return if (source.sensorType != null && sensors != own) {
            listOf("sensorPolicy.sensors must be exactly ${own.map { it.name }}, not ${sensors.map { it.name }}")
        } else emptyList()
    }
}

/** The ios section: iOS sources only. */
@JsonDeserialize(using = IosCollectionSectionDeserializer::class)
public data class IosCollectionSection(
    /** Per-source settings; an active source left out takes [IosSourceSetting.defaultFor]. */
    val sources: Map<IosCollectionSource, IosSourceSetting> = emptyMap(),
    /** Ids the read found that this section does not accept (unknown, or Android ids). Never written. */
    @get:JsonIgnore val rejectedSourceIds: Set<String> = emptySet(),
    /** Fields the read found on a source entry that the source does not accept. Never written. */
    @get:JsonIgnore val rejectedFields: Map<IosCollectionSource, Set<String>> = emptyMap(),
) {
    public fun effectiveSettings(source: IosCollectionSource): IosSourceSetting =
        sources[source]?.effectiveFor(source) ?: IosSourceSetting.defaultFor(source)

    /** Every active iOS source with its effective setting, in ontology order. */
    public fun effectiveSources(): Map<IosCollectionSource, IosSourceSetting> =
        IosCollectionSource.activeSources.associateWith(::effectiveSettings)

    public fun effectiveEnabledSources(): Set<IosCollectionSource> =
        effectiveSources().filterValues { it.enabled }.keys.toCollection(LinkedHashSet())

    /** Enabled, consent-gated sources the study requires. */
    public fun effectiveRequiredSources(): Set<IosCollectionSource> =
        effectiveSources().filter { (source, setting) -> source.consentGated && setting.enabled && setting.required }
            .keys.toCollection(LinkedHashSet())

    internal fun writeErrors(): List<String> = sectionWriteErrors(CollectionPlatform.ios, rejectedSourceIds,
        sources.mapValues { (source, setting) -> sourceWriteErrors(source, setting, rejectedFields[source].orEmpty()) })
}

/** One platform's projection of the DataCollection setting: what a device of that platform reads. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXISTING_PROPERTY, property = "platform")
@JsonSubTypes(
    JsonSubTypes.Type(value = AndroidCollectionSettings::class, name = "android"),
    JsonSubTypes.Type(value = IosCollectionSettings::class, name = "ios"),
)
public sealed interface PlatformCollectionSettings {
    public val platform: CollectionPlatform
    public val version: Int
    public val settingsVersion: Int

    /** Every active source of [platform] with its effective setting. */
    public val sources: Map<out CollectionSource, SourceSetting>

    /** Hours of silence after which the phone shows the silence form; null when the study does not use it. */
    public val silentAfterHours: Int?

    /**
     * The study's Original Chronicle switch ([com.openlattice.chronicle.study.CollectionModeSetting.originalChronicle]):
     * collect exactly as previous Chronicle. On Android every usage-log type goes to App Usage ([usageLogSource]) with no
     * service class or standby bucket; on both phones every type new since previous Chronicle is off in [sources].
     */
    public val originalChronicle: Boolean
}

/** The android projection. A reader ignores source ids and fields it does not know. */
@JsonDeserialize(using = AndroidCollectionSettingsDeserializer::class)
public data class AndroidCollectionSettings(
    override val version: Int,
    override val settingsVersion: Int,
    override val sources: Map<AndroidCollectionSource, AndroidSourceSetting>,
    /**
     * The study's SilenceForm length ([com.openlattice.chronicle.study.SilenceFormSetting.silentAfterHours]): the phone
     * shows the silence form after sending nothing for this many hours. Absent when the study does not use the form.
     */
    @get:JsonInclude(JsonInclude.Include.NON_NULL)
    override val silentAfterHours: Int? = null,
    override val originalChronicle: Boolean = false,
) : PlatformCollectionSettings {
    override val platform: CollectionPlatform get() = CollectionPlatform.android
}

/** The ios projection. A reader ignores source ids and fields it does not know. */
@JsonDeserialize(using = IosCollectionSettingsDeserializer::class)
public data class IosCollectionSettings(
    override val version: Int,
    override val settingsVersion: Int,
    override val sources: Map<IosCollectionSource, IosSourceSetting>,
    /**
     * The study's SilenceForm length ([com.openlattice.chronicle.study.SilenceFormSetting.silentAfterHours]): the phone
     * shows the silence form after sending nothing for this many hours. Absent when the study does not use the form.
     */
    @get:JsonInclude(JsonInclude.Include.NON_NULL)
    override val silentAfterHours: Int? = null,
    override val originalChronicle: Boolean = false,
) : PlatformCollectionSettings {
    override val platform: CollectionPlatform get() = CollectionPlatform.ios
}

private val BASE_SOURCE_FIELDS: Set<String> = setOf("enabled", "required", "consentEpoch")

private fun sectionWriteErrors(
    platform: CollectionPlatform,
    rejectedSourceIds: Set<String>,
    sourceErrors: Map<out CollectionSource, List<String>>,
): List<String> {
    val section = "${platform.name} section"
    return rejectedSourceIds.map { id ->
        val other = CollectionSource.fromIdOrNull(id)
        if (other != null) {
            "$section does not accept $id: it is an ${other.platform.name} source"
        } else {
            "$section does not accept $id: no ${platform.name} collection source has that id"
        }
    } + sourceErrors.flatMap { (source, errors) -> errors.map { "$section, ${source.id}: $it" } }
}

private fun sourceWriteErrors(source: CollectionSource, setting: SourceSetting, rejectedFields: Set<String>): List<String> {
    val notAccepted = rejectedFields + (setting.presentOptions() - source.options).map { it.field }
    val accepted = (BASE_SOURCE_FIELDS + source.options.map { it.field }).sorted()
    return notAccepted.sorted().map { "$it is not a setting of this source (it accepts ${accepted.joinToString()})" } +
        listOfNotNull("a reserved source cannot be enabled: no collector implements it"
            .takeIf { !source.active && setting.enabled })
}

/** A source map as read: the entries a section accepts, the ids it does not, and unaccepted fields per entry. */
private class SourceMapRead<S : CollectionSource, T : SourceSetting>(
    val sources: Map<S, T>,
    val rejectedIds: Set<String>,
    val rejectedFields: Map<S, Set<String>>,
)

private fun <S : CollectionSource, T : SourceSetting> readSourceMap(
    context: DeserializationContext,
    node: JsonNode?,
    resolve: (String) -> S?,
    type: Class<T>,
): SourceMapRead<S, T> {
    val sources = LinkedHashMap<S, T>()
    val rejectedIds = LinkedHashSet<String>()
    val rejectedFields = LinkedHashMap<S, Set<String>>()
    node?.properties()?.forEach { (id, value) ->
        val source = resolve(id)
        if (source == null) {
            rejectedIds += id
        } else {
            sources[source] = context.readTreeAsValue(value, type)
            val accepted = BASE_SOURCE_FIELDS + source.options.map { it.field }
            val extra = value.properties().map { it.key }.filterNot { it in accepted }.toCollection(LinkedHashSet())
            if (extra.isNotEmpty()) rejectedFields[source] = extra
        }
    }
    return SourceMapRead(sources, rejectedIds, rejectedFields)
}

private fun JsonParser.sourcesNode(context: DeserializationContext, owner: Class<*>, required: Boolean): Pair<JsonNode, JsonNode?> {
    val node: JsonNode = context.readTree(this)
    val sources = node.get("sources")?.takeUnless { it.isNull }
    if (required && sources == null) context.reportInputMismatch<Any>(owner, "${owner.simpleName} requires sources")
    if (sources != null && !sources.isObject) context.reportInputMismatch<Any>(owner, "sources must be an object")
    return node to sources
}

internal class AndroidCollectionSectionDeserializer : JsonDeserializer<AndroidCollectionSection>() {
    override fun deserialize(parser: JsonParser, context: DeserializationContext): AndroidCollectionSection {
        val (_, sources) = parser.sourcesNode(context, AndroidCollectionSection::class.java, required = true)
        val read = readSourceMap(context, sources, AndroidCollectionSource::fromIdOrNull, AndroidSourceSetting::class.java)
        return AndroidCollectionSection(read.sources, read.rejectedIds, read.rejectedFields)
    }
}

internal class IosCollectionSectionDeserializer : JsonDeserializer<IosCollectionSection>() {
    override fun deserialize(parser: JsonParser, context: DeserializationContext): IosCollectionSection {
        val (_, sources) = parser.sourcesNode(context, IosCollectionSection::class.java, required = true)
        val read = readSourceMap(context, sources, IosCollectionSource::fromIdOrNull, IosSourceSetting::class.java)
        return IosCollectionSection(read.sources, read.rejectedIds, read.rejectedFields)
    }
}

private fun JsonNode.requiredInt(field: String, context: DeserializationContext, owner: Class<*>): Int {
    val value = get(field)
    if (value == null || !value.canConvertToInt()) context.reportInputMismatch<Any>(owner, "$field must be an integer")
    return value!!.intValue()
}

private fun JsonNode.optionalInt(field: String, context: DeserializationContext, owner: Class<*>): Int? {
    val value = get(field)?.takeUnless { it.isNull } ?: return null
    if (!value.canConvertToInt()) context.reportInputMismatch<Any>(owner, "$field must be an integer")
    return value.intValue()
}

private fun JsonNode.optionalBoolean(field: String, context: DeserializationContext, owner: Class<*>): Boolean {
    val value = get(field)?.takeUnless { it.isNull } ?: return false
    if (!value.isBoolean) context.reportInputMismatch<Any>(owner, "$field must be a boolean")
    return value.booleanValue()
}

internal class AndroidCollectionSettingsDeserializer : JsonDeserializer<AndroidCollectionSettings>() {
    override fun deserialize(parser: JsonParser, context: DeserializationContext): AndroidCollectionSettings {
        val owner = AndroidCollectionSettings::class.java
        val (node, sources) = parser.sourcesNode(context, owner, required = true)
        val read = readSourceMap(context, sources, AndroidCollectionSource::fromIdOrNull, AndroidSourceSetting::class.java)
        return AndroidCollectionSettings(node.requiredInt("version", context, owner),
            node.requiredInt("settingsVersion", context, owner), read.sources, node.optionalInt("silentAfterHours", context, owner),
            node.optionalBoolean("originalChronicle", context, owner))
    }
}

internal class IosCollectionSettingsDeserializer : JsonDeserializer<IosCollectionSettings>() {
    override fun deserialize(parser: JsonParser, context: DeserializationContext): IosCollectionSettings {
        val owner = IosCollectionSettings::class.java
        val (node, sources) = parser.sourcesNode(context, owner, required = true)
        val read = readSourceMap(context, sources, IosCollectionSource::fromIdOrNull, IosSourceSetting::class.java)
        return IosCollectionSettings(node.requiredInt("version", context, owner),
            node.requiredInt("settingsVersion", context, owner), read.sources, node.optionalInt("silentAfterHours", context, owner),
            node.optionalBoolean("originalChronicle", context, owner))
    }
}
