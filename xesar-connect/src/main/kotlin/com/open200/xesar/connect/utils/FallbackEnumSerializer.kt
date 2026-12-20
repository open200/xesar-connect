package com.open200.xesar.connect.utils

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import org.slf4j.Logger
import org.slf4j.LoggerFactory

private val log: Logger = LoggerFactory.getLogger(FallbackEnumSerializer::class.java)

/**
 * Serializes an enum by name, but decodes values it doesn't know to [fallback] instead of failing.
 *
 * Xesar doesn't consider new enum values a breaking change, so a newer Xesar version may send
 * values this library doesn't know yet. With this serializer such a value doesn't break the whole
 * message, it becomes [fallback] and a warning is logged. [fallback] itself is encoded like any
 * other value, so decoded messages can be encoded again.
 *
 * @param serialName The name of the enum, used in the descriptor and in the log message.
 * @param entries All entries of the enum.
 * @param fallback The entry for unknown values.
 * @param nameOf The name of an entry in the JSON, by default its Kotlin name.
 */
internal abstract class FallbackEnumSerializer<E : Enum<E>>(
    private val serialName: String,
    entries: List<E>,
    private val fallback: E,
    private val nameOf: (E) -> String = { it.name },
) : KSerializer<E> {

    private val entriesByName: Map<String, E> = entries.associateBy(nameOf)

    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.open200.xesar.connect.$serialName", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): E {
        val name = decoder.decodeString()
        return entriesByName[name]
            ?: fallback.also {
                log.warn { "Unknown value '$name' for $serialName, using ${nameOf(fallback)}" }
            }
    }

    override fun serialize(encoder: Encoder, value: E) {
        encoder.encodeString(nameOf(value))
    }
}
