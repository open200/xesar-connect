package com.open200.xesar.connect.messages.query

import com.open200.xesar.connect.utils.FallbackEnumSerializer
import kotlinx.serialization.Serializable

/**
 * Shows why a maintenance task is needed for an EVVA component. The reason is usually a change or
 * action that makes a synchronization necessary.
 */
@Serializable(with = MaintenanceTaskReason.FallbackSerializer::class)
enum class MaintenanceTaskReason {
    ZONE,
    RELEASE_DURATION,
    BLACKLIST_VERSION,
    MANUAL_OFFICE_MODE,
    SHOP_MODE,
    TIME_PROFILE_DATA,
    CALENDAR_DATA,
    OPEN_DOOR,
    MEDIA_UPGRADE,
    DAYLIGHT_SAVING_TIMES,
    BLE_EVVA_COMPONENT_WITHOUT_MAC_ADDRESS,
    MOBILE_GROUP_IDENTIFIERS,
    MOBILE_KEYS,
    BLUETOOTH_STATE,
    MAINTENANCE_TASK_MANUALLY_TRIGGERED,
    ONLINE_MAINTENANCE_TASK_MANUALLY_TRIGGERED,
    /** A value sent by a newer Xesar version that this library doesn't recognize yet. */
    UNRECOGNIZED;

    internal object FallbackSerializer :
        FallbackEnumSerializer<MaintenanceTaskReason>(
            "MaintenanceTaskReason",
            entries,
            UNRECOGNIZED,
        )
}
