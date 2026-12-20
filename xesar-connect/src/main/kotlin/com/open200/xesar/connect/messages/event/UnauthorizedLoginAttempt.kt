package com.open200.xesar.connect.messages.event

import com.open200.xesar.connect.utils.FallbackEnumSerializer
import kotlinx.serialization.Serializable

/**
 * Represents an event POJO as a response of a command trying to log in with wrong credentials.
 *
 * @param username The username of the unauthorized login attempt.
 * @param channel The channel of the unauthorized login attempt. [Channel.WEB_2FA] means an invalid
 *   2FA code was entered when logging in to the web interface.
 * @param ipAddress The IP address of the client that sent the request.
 */
@Serializable
data class UnauthorizedLoginAttempt(
    val username: String,
    val channel: Channel,
    val ipAddress: String? = null,
) : Event {
    @Serializable(with = Channel.FallbackSerializer::class)
    enum class Channel {
        API,
        WEB,
        MAINTENANCE_COMPONENT,
        WEB_2FA,
        /** A value sent by a newer Xesar version that this library doesn't recognize yet. */
        UNRECOGNIZED;

        internal object FallbackSerializer :
            FallbackEnumSerializer<Channel>(
                "UnauthorizedLoginAttempt.Channel",
                entries,
                UNRECOGNIZED,
            )
    }
}
