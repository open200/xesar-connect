package com.open200.xesar.connect.messages

import com.open200.xesar.connect.utils.FallbackEnumSerializer
import kotlinx.serialization.Serializable

/**
 * Represents the disengage period. The values for SHORT/LONG in seconds can be changed in the
 * installation settings.
 *
 * @param SHORT The short disengage period.
 * @param LONG The long disengage period.
 */
@Serializable(with = DisengagePeriod.FallbackSerializer::class)
enum class DisengagePeriod {
    SHORT,
    LONG,
    /** A value sent by a newer Xesar version that this library doesn't recognize yet. */
    UNRECOGNIZED;

    internal object FallbackSerializer :
        FallbackEnumSerializer<DisengagePeriod>("DisengagePeriod", entries, UNRECOGNIZED)
}
