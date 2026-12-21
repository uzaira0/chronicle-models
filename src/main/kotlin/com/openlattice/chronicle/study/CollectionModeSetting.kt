package com.openlattice.chronicle.study

/**
 * The CollectionMode study setting: the wizard preset the study started from and the Original Chronicle switch
 * ("collect exactly as previous Chronicle"). With [originalChronicle] on, every data type Chronicle added since
 * previous Chronicle is off, Chronicle Diagnostics included: Android App Usage owns every usage-log type 0-31 (see
 * `usageLogSource`), foreground service rows keep no service class, and the study's combined download is the
 * AndroidOriginalChronicleUsage file. Changeable until the first participant enrolls, then fixed
 * (StudySettingType.CollectionMode is locked after enrollment).
 */
public data class CollectionModeSetting(
    val preset: CollectionPreset = CollectionPreset.EIGHT_TYPES,
    val originalChronicle: Boolean = preset == CollectionPreset.ORIGINAL_CHRONICLE,
) : StudySetting {
    init {
        require(originalChronicle == (preset == CollectionPreset.ORIGINAL_CHRONICLE)) {
            "The Original Chronicle switch is on exactly in the ORIGINAL_CHRONICLE preset"
        }
    }
}
