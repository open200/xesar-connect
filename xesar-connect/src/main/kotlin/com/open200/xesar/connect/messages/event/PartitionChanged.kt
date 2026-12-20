package com.open200.xesar.connect.messages.event

import com.open200.xesar.connect.messages.EntityMetadata
import com.open200.xesar.connect.messages.MobileServiceMode
import com.open200.xesar.connect.messages.PersonalLog
import com.open200.xesar.connect.utils.LocalTimeSerializer
import com.open200.xesar.connect.utils.UUIDSerializer
import java.time.LocalTime
import java.util.*
import kotlinx.serialization.Serializable

/**
 * Represents an event POJO as a response of a command to change a partition.
 *
 * @param installationPointDefaultPersonalReferenceDuration The default personal reference duration.
 * @param replacementMediumDuration The replacement medium duration.
 * @param storeDataOnTablet Whether the data should be stored on the tablet.
 * @param mqttServerAddress The MQTT server address.
 * @param tokenValidityDurationMinutes The token validity duration in minutes.
 * @param validityDuration The validity duration.
 * @param validityThreshold The validity threshold.
 * @param personDefaultPersonalReferenceDuration The default personal reference duration.
 * @param id The ID of the partition.
 * @param dailySchedulerExecutionTime The daily scheduler execution time.
 * @param smartphoneValidityDuration The default smartphone validity duration for all smartphones of
 *   this partition.
 * @param smartphoneValidityThreshold The smartphone validity threshold.
 * @param entityMetadataDefinitions Contains the information for all defined custom data fields.
 * @param maximumEntityMetadataDefinitions The maximum allowed custom data fields per entity type.
 * @param mobileServiceMode The Mobile Service mode. Used to describe the application's method of
 *   communication with Smartphones.
 * @param passwordPolicy The password policy for the users of this partition (optional).
 */
@Serializable
data class PartitionChanged(
    val installationPointDefaultPersonalReferenceDuration: PersonalLog? = null,
    val replacementMediumDuration: Short? = null,
    val storeDataOnTablet: Boolean? = null,
    val mqttServerAddress: String? = null,
    val tokenValidityDurationMinutes: Int? = null,
    val validityDuration: Short? = null,
    val validityThreshold: Short? = null,
    val personDefaultPersonalReferenceDuration: PersonalLog? = null,
    val id: @Serializable(with = UUIDSerializer::class) UUID,
    val dailySchedulerExecutionTime: @Serializable(with = LocalTimeSerializer::class) LocalTime? =
        null,
    val smartphoneValidityDuration: Short? = null,
    val smartphoneValidityThreshold: Short? = null,
    val entityMetadataDefinitions: EntityMetadataDefinitions? = null,
    val maximumEntityMetadataDefinitions: Short? = null,
    val mobileServiceMode: MobileServiceMode? = null,
    val passwordPolicy: PasswordPolicy? = null,
) : Event {

    /**
     * Represents the password policy for the users of a partition.
     *
     * @param enabled Whether the password policy is enforced (optional).
     * @param minLength The minimum length of a password, between 6 and 254 (optional).
     * @param digits The rule for digits (optional).
     * @param lowercase The rule for lowercase letters (optional).
     * @param uppercase The rule for uppercase letters (optional).
     * @param symbols The rule for symbols (optional).
     */
    @Serializable
    data class PasswordPolicy(
        val enabled: Boolean? = null,
        val minLength: Int? = null,
        val digits: CharacterRule? = null,
        val lowercase: CharacterRule? = null,
        val uppercase: CharacterRule? = null,
        val symbols: CharacterRule? = null,
    )

    /**
     * Represents a rule of the [PasswordPolicy] for one kind of character.
     *
     * @param required Whether a password must contain this kind of character (optional).
     * @param minCount How many characters of this kind a password must contain, between 1 and 5
     *   (optional).
     */
    @Serializable data class CharacterRule(val required: Boolean? = null, val minCount: Int? = null)

    /**
     * Represents the container for all entity types and their respective defined custom data
     * fields.
     *
     * @param authorizationProfiles The custom metadata that can be set for each authorization
     *   profile entity.
     * @param identificationMedia The custom metadata that can be set for each identification medium
     *   entity.
     * @param installationPoints The custom metadata that can be set for each installation point
     *   entity.
     * @param persons The custom metadata that can be set for each person entity.
     * @param zones The custom metadata that can be set for each zone entity.
     */
    @Serializable
    data class EntityMetadataDefinitions(
        val authorizationProfiles: List<EntityMetadata>,
        val identificationMedia: List<EntityMetadata>,
        val installationPoints: List<EntityMetadata>,
        val persons: List<EntityMetadata>,
        val zones: List<EntityMetadata>,
    )
}
