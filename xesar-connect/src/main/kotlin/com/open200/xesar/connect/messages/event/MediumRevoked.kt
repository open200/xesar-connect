package com.open200.xesar.connect.messages.event

import com.open200.xesar.connect.utils.UUIDSerializer
import java.util.*
import kotlinx.serialization.Serializable

/**
 * Represents an event POJO indicating a medium was revoked.
 *
 * @param id The id of the medium.
 * @param authorizationProfileId The authorization profile id of the medium.
 * @param individualAuthorizations The individual authorizations of the medium.
 * @param sagaId The id of the saga that revoked the medium.
 */
@Serializable
data class MediumRevoked(
    val id: @Serializable(with = UUIDSerializer::class) UUID,
    val authorizationProfileId: @Serializable(with = UUIDSerializer::class) UUID? = null,
    val individualAuthorizations: List<@Serializable(with = UUIDSerializer::class) UUID> =
        emptyList(),
    val sagaId: @Serializable(with = UUIDSerializer::class) UUID? = null,
) : Event
