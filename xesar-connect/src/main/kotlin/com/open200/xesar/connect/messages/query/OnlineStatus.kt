package com.open200.xesar.connect.messages.query

import com.open200.xesar.connect.utils.FallbackEnumSerializer
import kotlinx.serialization.Serializable

@Serializable(with = OnlineStatus.FallbackSerializer::class)
enum class OnlineStatus {
    connected,
    disconnected,
    offline,
    /** A value sent by a newer Xesar version that this library doesn't recognize yet. */
    UNRECOGNIZED;

    internal object FallbackSerializer :
        FallbackEnumSerializer<OnlineStatus>("OnlineStatus", entries, UNRECOGNIZED)
}
