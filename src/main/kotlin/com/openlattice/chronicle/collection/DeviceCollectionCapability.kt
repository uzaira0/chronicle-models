package com.openlattice.chronicle.collection

/**
 * What a build collects, and so what a device of that build may report unavailable: a source its build does not
 * collect, or a device-dependent source (hardware or an OS service the phone may lack). Membership comes from the
 * ontology's `flavours` (Android) and `builds` (iOS) annotations on each generated source.
 */
public object DeviceCollectionCapability {
    @JvmStatic
    public fun collects(flavour: AndroidFlavour, source: AndroidCollectionSource): Boolean = flavour in source.flavours

    @JvmStatic
    public fun collects(build: IosBuild, source: IosCollectionSource): Boolean = build in source.builds

    @JvmStatic
    public fun mayBeUnavailable(flavour: AndroidFlavour, source: AndroidCollectionSource): Boolean =
        !collects(flavour, source) || source.deviceDependent

    @JvmStatic
    public fun mayBeUnavailable(build: IosBuild, source: IosCollectionSource): Boolean =
        !collects(build, source) || source.deviceDependent
}

/** The wire names of this platform's builds: Android flavours or iOS builds. */
public val CollectionPlatform.buildNames: Set<String>
    get() = when (this) {
        CollectionPlatform.android -> AndroidFlavour.entries.mapTo(LinkedHashSet()) { it.name }
        CollectionPlatform.ios -> IosBuild.entries.mapTo(LinkedHashSet()) { it.name }
    }
