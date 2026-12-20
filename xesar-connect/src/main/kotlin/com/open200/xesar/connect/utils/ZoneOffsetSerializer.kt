package com.open200.xesar.connect.utils

import java.time.ZoneOffset
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive

/**
 * Serializer for ZoneOffset objects.
 *
 * Encodes the offset as its ID, for example `"+01:00"`. The Xesar API documents a ZoneOffset only
 * as an object without properties, so decoding accepts the ID, the total seconds as a number, and
 * an object with `totalSeconds` or `id`.
 */
object ZoneOffsetSerializer : KSerializer<ZoneOffset> {

    /** The descriptor for ZoneOffset. */
    override val descriptor = PrimitiveSerialDescriptor("ZoneOffset", PrimitiveKind.STRING)

    /**
     * Serializes the ZoneOffset object into its ID, for example `"+01:00"`.
     *
     * @param encoder The encoder used for serialization.
     * @param value The ZoneOffset object to serialize.
     */
    override fun serialize(encoder: Encoder, value: ZoneOffset) = encoder.encodeString(value.id)

    /**
     * Deserializes a ZoneOffset from its ID, its total seconds or an object with `totalSeconds` or
     * `id`.
     *
     * @param decoder The decoder used for deserialization.
     * @return The deserialized ZoneOffset object.
     */
    override fun deserialize(decoder: Decoder): ZoneOffset {
        if (decoder !is JsonDecoder) {
            return ZoneOffset.of(decoder.decodeString())
        }
        return when (val element = decoder.decodeJsonElement()) {
            is JsonPrimitive ->
                if (element.isString) ZoneOffset.of(element.content)
                else ZoneOffset.ofTotalSeconds(element.int)
            is JsonObject ->
                element["totalSeconds"]?.jsonPrimitive?.int?.let(ZoneOffset::ofTotalSeconds)
                    ?: element["id"]?.jsonPrimitive?.content?.let(ZoneOffset::of)
                    ?: throw SerializationException("ZoneOffset object without totalSeconds or id")
            else -> throw SerializationException("Unexpected JSON for a ZoneOffset: $element")
        }
    }
}
