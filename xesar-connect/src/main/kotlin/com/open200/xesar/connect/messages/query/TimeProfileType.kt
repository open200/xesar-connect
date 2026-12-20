package com.open200.xesar.connect.messages.query

import com.open200.xesar.connect.utils.FallbackEnumSerializer
import kotlinx.serialization.Serializable

@Serializable(with = TimeProfileType.FallbackSerializer::class)
enum class TimeProfileType {
    OFFICE_MODE,
    AUTHORIZATION_PROFILE,
    /** A value sent by a newer Xesar version that this library doesn't recognize yet. */
    UNRECOGNIZED;

    internal object FallbackSerializer :
        FallbackEnumSerializer<TimeProfileType>("TimeProfileType", entries, UNRECOGNIZED)
}
