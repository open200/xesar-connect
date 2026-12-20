package com.open200.xesar.connect.messages.query

import com.open200.xesar.connect.utils.FallbackEnumSerializer
import kotlinx.serialization.Serializable

/** The status of the component (e.g. whether the configuration is up-to-date or not). */
@Serializable(with = ComponentStatus.FallbackSerializer::class)
enum class ComponentStatus {
    AssembledPrepared,
    Synced,
    NotSynced,
    RemovePrepared,
    /** A value sent by a newer Xesar version that this library doesn't recognize yet. */
    UNRECOGNIZED;

    internal object FallbackSerializer :
        FallbackEnumSerializer<ComponentStatus>("ComponentStatus", entries, UNRECOGNIZED)
}
