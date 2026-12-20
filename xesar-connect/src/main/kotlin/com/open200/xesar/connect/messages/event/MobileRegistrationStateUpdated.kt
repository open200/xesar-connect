package com.open200.xesar.connect.messages.event

import com.open200.xesar.connect.utils.LocalDateTimeSerializer
import com.open200.xesar.connect.utils.UUIDSerializer
import java.time.LocalDateTime
import java.util.*
import kotlinx.serialization.Serializable

/**
 * Represents an event POJO indicating the mobile registration state was updated.
 *
 * @param id The id of the smartphone medium.
 * @param registrationState The new registration state of the smartphone medium.
 * @param registrationCode The registration code that may be used to register the smartphone. Only
 *   present if the [registrationState] is `REGISTRATION_REQUESTED` (optional).
 * @param registrationCodeValidUntil The UTC timestamp until the registration code is valid
 *   (optional).
 */
@Serializable
data class MobileRegistrationStateUpdated(
    @Serializable(with = UUIDSerializer::class) val id: UUID,
    val registrationState: String? = null,
    val registrationCode: String? = null,
    @Serializable(with = LocalDateTimeSerializer::class)
    val registrationCodeValidUntil: LocalDateTime? = null,
) : Event
