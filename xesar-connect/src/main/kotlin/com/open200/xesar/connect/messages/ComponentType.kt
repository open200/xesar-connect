package com.open200.xesar.connect.messages

import com.open200.xesar.connect.utils.FallbackEnumSerializer
import kotlinx.serialization.Serializable

/** Represents the type of component installed in the installation point. */
@Serializable(with = ComponentType.FallbackSerializer::class)
enum class ComponentType {
    Handle,
    Escutcheon,
    Cylinder,
    WallReader,
    WallReader2x,
    OnlineWallReader,
    /** A value sent by a newer Xesar version that this library doesn't recognize yet. */
    UNRECOGNIZED;

    internal object FallbackSerializer :
        FallbackEnumSerializer<ComponentType>("ComponentType", entries, UNRECOGNIZED)
}
