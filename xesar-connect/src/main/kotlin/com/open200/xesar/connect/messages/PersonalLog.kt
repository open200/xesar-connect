package com.open200.xesar.connect.messages

import com.open200.xesar.connect.utils.FallbackEnumSerializer
import kotlinx.serialization.Serializable

/**
 * Represents the personal log.
 *
 * @param logMode The log mode .
 * @param days The number of days e.g. for the personal reference duration. Should be set if logMode
 *   is set to 'saveForDays'.
 */
@Serializable
data class PersonalLog(val logMode: PersonalLogModes? = null, val days: Int? = null) {

    @Serializable(with = PersonalLogModes.FallbackSerializer::class)
    enum class PersonalLogModes {
        dontSave,
        saveUnlimited,
        saveForDays,
        /** A value sent by a newer Xesar version that this library doesn't recognize yet. */
        UNRECOGNIZED;

        internal object FallbackSerializer :
            FallbackEnumSerializer<PersonalLogModes>(
                "PersonalLog.PersonalLogModes",
                entries,
                UNRECOGNIZED,
            )
    }
}
