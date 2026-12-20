package com.open200.xesar.connect.messages.command

import com.open200.xesar.connect.messages.EntityMetadata
import com.open200.xesar.connect.utils.UUIDSerializer
import java.util.*
import kotlinx.serialization.Serializable

/**
 * Represents a command POJO to configure the office mode time profile.
 *
 * @param commandId The id of the command
 * @param name The name of the authorization profile.
 * @param description The description of the authorization profile.
 * @param id The authorization profile id.
 * @param token The token of the command.
 * @param entityMetadata The values of the custom data fields for the authorization profile
 *   (optional).
 */
@Serializable
data class CreateAuthorizationProfileMapi(
    override val commandId: @Serializable(with = UUIDSerializer::class) UUID,
    val name: String,
    val description: String? = null,
    @Serializable(with = UUIDSerializer::class) val id: UUID,
    val token: String,
    val entityMetadata: List<EntityMetadata>? = null,
) : Command
