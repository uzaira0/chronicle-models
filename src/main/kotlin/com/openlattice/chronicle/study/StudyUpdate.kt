package com.openlattice.chronicle.study

import com.fasterxml.jackson.annotation.JsonIgnore
import com.google.common.base.Preconditions
import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.OffsetDateTime

/**
 * @author Solomon Tang <solomon@openlattice.com>
 */
public data class StudyUpdate(
    @field:Size(max = 2000, message = "Title exceeds maximum length")
    val title: String? = null,

    @field:Size(max = 20_000, message = "Description exceeds maximum length")
    val description: String? = null,

    @field:DecimalMin(value = "-90.0", message = "Latitude must be between -90 and 90")
    @field:DecimalMax(value = "90.0", message = "Latitude must be between -90 and 90")
    val lat: Double? = null,

    @field:DecimalMin(value = "-180.0", message = "Longitude must be between -180 and 180")
    @field:DecimalMax(value = "180.0", message = "Longitude must be between -180 and 180")
    val lon: Double? = null,

    @field:Size(max = 500, message = "Group exceeds maximum length")
    val group: String? = null,

    @field:Size(max = 500, message = "Version exceeds maximum length")
    val version: String? = null,

    val settings: StudySettings? = null,

    val modules: Map<StudyFeature, Any>? = null,

    @field:Size(max = 255, message = "Contact exceeds maximum length")
    val contact: String? = null,

    @field:Size(max = 36, message = "Storage name exceeds maximum length")
    @field:Pattern(regexp = "^[a-zA-Z]*$", message = "Storage name must contain only alphabetic characters")
    val storage: String? = null,
) {
    /**
     * Each setting for Bean Validation. `@Valid` belongs on a type argument, and [StudySettings] is a map class with
     * none at [settings]: on that property hibernate-validator logs HV000271 for the deprecated form.
     */
    @get:JsonIgnore
    val settingsByType: Map<StudySettingType, @Valid StudySetting>? get() = settings

    init {
        Preconditions.checkArgument(
            title == null || title.isNotBlank(),
            "Title cannot be blank."
        )
        Preconditions.checkArgument(
            contact == null || contact.isNotBlank(),
            "Contact cannot be blank."
        )
    }
}
