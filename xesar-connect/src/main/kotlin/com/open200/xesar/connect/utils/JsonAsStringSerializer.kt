package com.open200.xesar.connect.utils

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive

/**
 * Serializer that decodes any JSON value into a String.
 *
 * A JSON string is decoded as its content, any other value (for example an object) as its JSON
 * text. It's used for fields whose format isn't documented, so that an unexpected format doesn't
 * fail the whole message.
 */
object JsonAsStringSerializer : KSerializer<String> {

    /** The descriptor for the String. */
    override val descriptor = PrimitiveSerialDescriptor("JsonAsString", PrimitiveKind.STRING)

    /**
     * Serializes the String as a JSON string.
     *
     * @param encoder The encoder used for serialization.
     * @param value The String to serialize.
     */
    override fun serialize(encoder: Encoder, value: String) = encoder.encodeString(value)

    /**
     * Deserializes a JSON string into its content and any other JSON value into its JSON text.
     *
     * @param decoder The decoder used for deserialization.
     * @return The deserialized String.
     */
    override fun deserialize(decoder: Decoder): String {
        if (decoder !is JsonDecoder) {
            return decoder.decodeString()
        }
        val element = decoder.decodeJsonElement()
        return if (element is JsonPrimitive && element.isString) element.content
        else element.toString()
    }
}
