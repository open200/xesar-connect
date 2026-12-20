package com.open200.xesar.connect.messages.query

import com.open200.xesar.connect.utils.FallbackEnumSerializer
import kotlinx.serialization.Serializable

/**
 * Represents the condition of the battery ('Undefined' if evva component has no battery or value is
 * unknown at the moment).
 */
@Serializable(with = BatteryCondition.FallbackSerializer::class)
enum class BatteryCondition {
    Full,
    AlmostEmpty,
    Undefined,
    /** A value sent by a newer Xesar version that this library doesn't recognize yet. */
    UNRECOGNIZED;

    internal object FallbackSerializer :
        FallbackEnumSerializer<BatteryCondition>("BatteryCondition", entries, UNRECOGNIZED)
}
