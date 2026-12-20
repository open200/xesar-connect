package com.open200.xesar.connect.messages

import com.open200.xesar.connect.utils.FallbackEnumSerializer
import kotlinx.serialization.Serializable

/** Represents the two mobile service modes XMS and SELF_SERVICE. */
@Serializable(with = MobileServiceMode.FallbackSerializer::class)
enum class MobileServiceMode(internal val serialName: String) {
    XMS("xms"),
    SELF_SERVICE("self-service"),
    /** A value sent by a newer Xesar version that this library doesn't recognize yet. */
    UNRECOGNIZED("UNRECOGNIZED");

    internal object FallbackSerializer :
        FallbackEnumSerializer<MobileServiceMode>(
            "MobileServiceMode",
            entries,
            UNRECOGNIZED,
            nameOf = { it.serialName },
        )
}
