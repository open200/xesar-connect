package com.open200.xesar.connect.messages.event

import com.open200.xesar.connect.utils.UUIDSerializer
import java.util.*
import kotlinx.serialization.Serializable

/**
 * Represents an event POJO indicating a smartphone was locked in Self Service Mode.
 *
 * @param mediumId The id of the smartphone medium that was locked.
 */
@Serializable
data class SmartphoneLocked(@Serializable(with = UUIDSerializer::class) val mediumId: UUID) : Event
