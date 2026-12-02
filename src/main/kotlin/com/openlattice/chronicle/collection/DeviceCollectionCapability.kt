package com.openlattice.chronicle.collection

import com.openlattice.chronicle.generated.CollectionConsentContracts
import com.openlattice.chronicle.sources.SourceDeviceType

/**
 * Which study-enabled modules a device may report unavailable: exactly the ones that device cannot collect.
 *
 * - An Android phone collects every module except the hardware sensors it lacks, so only per-sensor modules
 *   may be unavailable there.
 * - The iPhone app collects only the modules the ontology marks `iosCollected`
 *   ([CollectionConsentContracts.iosCollectedModules]); every other module is unavailable on an iPhone, so a
 *   study's Android-only requirements (device lifecycle, battery telemetry, sensors, ...) never block an iPhone.
 * - A device of unknown type may report nothing unavailable.
 */
public object DeviceCollectionCapability {

    public fun mayBeUnavailable(deviceType: SourceDeviceType, moduleId: CollectionModuleId): Boolean =
        when (deviceType) {
            SourceDeviceType.Ios -> moduleId !in CollectionConsentContracts.iosCollectedModules
            SourceDeviceType.Android -> SensorCollectionModules.isSensorModule(moduleId)
            SourceDeviceType.None -> false
        }
}
