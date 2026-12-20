package com.open200.xesar.connect.messages.query

import com.open200.xesar.connect.utils.FallbackEnumSerializer
import kotlinx.serialization.Serializable

/** Represents the group of an event. */
@Serializable(with = GroupOfEvent.FallbackSerializer::class)
enum class GroupOfEvent {
    NoGroup,
    MediumEvents,
    EvvaComponent,
    MaintenanceComponent,
    AdministrationComponent,
    /** A value sent by a newer Xesar version that this library doesn't recognize yet. */
    UNRECOGNIZED;

    internal object FallbackSerializer :
        FallbackEnumSerializer<GroupOfEvent>("GroupOfEvent", entries, UNRECOGNIZED)
}
