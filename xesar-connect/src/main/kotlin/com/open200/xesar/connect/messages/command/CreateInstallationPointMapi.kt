package com.open200.xesar.connect.messages.command

import com.open200.xesar.connect.Token
import com.open200.xesar.connect.messages.ComponentType
import com.open200.xesar.connect.messages.EntityMetadata
import com.open200.xesar.connect.utils.UUIDSerializer
import java.util.*
import kotlinx.serialization.Serializable

/**
 * Represents a command POJO to create an installation point.
 *
 * @param componentType The type of component installed in the installation point.
 * @param aggregateId The id of the installation point.
 * @param linkedInstallationPoints A map consisting of the installation-point id as the key and the
 *   properties as values. Use this if the installation point has more than one evva component. For
 *   example the Evva component type 'WallReader2x'.
 * @param commandId The id of the command.
 * @param token The token of the command.
 * @param properties The properties of the installation point. Required by Xesar; `null` is only
 *   allowed for backwards compatibility.
 */
@Serializable
data class CreateInstallationPointMapi(
    val componentType: ComponentType,
    @Serializable(with = UUIDSerializer::class) val aggregateId: UUID,
    val linkedInstallationPoints:
        Map<@Serializable(with = UUIDSerializer::class) UUID, Properties> =
        emptyMap(),
    override val commandId: @Serializable(with = UUIDSerializer::class) UUID,
    val token: Token,
    val properties: Properties? = null,
) : Command {
    /**
     * Represents the properties of an installation point.
     *
     * @param name The name of the installation point.
     * @param description The description of the installation point (optional).
     * @param installationId The installation id of the installation point.
     * @param installationType The installation type of the installation point (optional).
     * @param entityMetadata The values of the custom data fields for the installation point
     *   (optional).
     */
    @Serializable
    data class Properties(
        val name: String,
        val description: String? = null,
        val installationId: String,
        val installationType: String? = null,
        val entityMetadata: List<EntityMetadata>? = null,
    )
}
