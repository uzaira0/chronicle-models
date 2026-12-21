package com.openlattice.chronicle.sources

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.*

/**
 * @author alfoncenzioka &lt;alfonce@openlattice.com&gt;
 *
 * TODO: We are unfortunately stuck with this typo forever until we migrate the json stored in the db.
 * Describes an iOS device: https://developer.apple.com/documentation/uikit/uidevice
 */
@JsonIgnoreProperties("name", "randomDeviceId")
public class IOSDevice @JsonCreator constructor(
        @field:NotBlank(message = "System name is required")
        @field:Size(max = 100, message = "System name exceeds maximum length")
        public val systemName: String,

        @field:NotBlank(message = "Model is required")
        @field:Size(max = 255, message = "Model exceeds maximum length")
        public val model: String,

        @field:NotBlank(message = "Localized model is required")
        @field:Size(max = 255, message = "Localized model exceeds maximum length")
        public val localizedModel: String,

        @field:NotBlank(message = "Version is required")
        @field:Size(max = 50, message = "Version exceeds maximum length")
        public val version: String,

        @field:Size(max = 500, message = "APN device token exceeds maximum length")
        public val apnDeviceToken: String = "", //This is the token for device push notifications.

        /**
         * The participant's answer at enrollment to whether anyone else uses this phone. Null when the record was not
         * made by enrollment; then it is left out of the stored JSON, so older stored rows read and write unchanged.
         */
        @get:JsonInclude(JsonInclude.Include.NON_NULL)
        public val sharedDevice: Boolean? = null,
) : SourceDevice {

    override fun equals(other: Any?): Boolean {
        if (this === other) {
            return true
        }
        if (other !is IOSDevice) {
            return false
        }

        return systemName == other.systemName &&
                model == other.model &&
                localizedModel == other.localizedModel &&
                version == other.version
    }

    override fun hashCode(): Int {
        return Objects.hash(systemName, model, localizedModel, version)
    }

    override fun toString(): String {
        return "IOSDevice{systemName=$systemName, model=$model, localizedModel=$localizedModel, version=$version}"
    }
}
