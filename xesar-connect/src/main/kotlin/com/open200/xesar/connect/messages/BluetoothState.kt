package com.open200.xesar.connect.messages

import com.open200.xesar.connect.utils.FallbackEnumSerializer
import kotlinx.serialization.Serializable

@Serializable(with = BluetoothState.FallbackSerializer::class)
enum class BluetoothState {
    ENABLED,
    DISABLED,
    NOT_SUPPORTED,
    /** A value sent by a newer Xesar version that this library doesn't recognize yet. */
    UNRECOGNIZED;

    internal object FallbackSerializer :
        FallbackEnumSerializer<BluetoothState>("BluetoothState", entries, UNRECOGNIZED)
}
