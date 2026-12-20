package com.open200.xesar.connect.utils

import java.time.ZoneOffset
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Serializer for ZoneOffset objects.
 *
 * Encodes and decodes the offset as its ID, for example `"+01:00"` or `"Z"`. The Xesar API
 * documentation only shows a ZoneOffset as an object without properties, so this format is an
 * assumption that still needs checking against a real Xesar system.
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
     * Deserializes the ID, for example `"+01:00"`, into a ZoneOffset object.
     *
     * @param decoder The decoder used for deserialization.
     * @return The deserialized ZoneOffset object.
     */
    override fun deserialize(decoder: Decoder): ZoneOffset = ZoneOffset.of(decoder.decodeString())
}
