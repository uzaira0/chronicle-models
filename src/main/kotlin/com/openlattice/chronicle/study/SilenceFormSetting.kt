package com.openlattice.chronicle.study

/**
 * The SilenceForm study setting: once a phone has sent nothing for [silentAfterHours], the app shows the participant
 * an optional form asking why (off, lost, broken, with someone else). Null turns the form off.
 */
public data class SilenceFormSetting(
    val silentAfterHours: Int? = null,
) : StudySetting {
    init {
        require(silentAfterHours == null || silentAfterHours in 1..MAX_SILENT_AFTER_HOURS) {
            "silentAfterHours must be 1..$MAX_SILENT_AFTER_HOURS or null"
        }
    }

    public companion object {
        public const val MAX_SILENT_AFTER_HOURS: Int = 24 * 90
    }
}
