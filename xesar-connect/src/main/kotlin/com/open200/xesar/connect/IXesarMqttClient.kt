package com.open200.xesar.connect

import com.open200.xesar.connect.exception.ConnectionFailedException
import kotlinx.coroutines.Deferred

// todo check Kotlin naming guides
// todo add documentation
interface IXesarMqttClient : AutoCloseable {
    /** Callback for handling incoming messages on topics the client is subscribed to. */
    var onMessage: (topic: String, payload: ByteArray) -> Unit

    /** Callback for handling planned and unplanned disconnects. */
    var onDisconnect: (ConnectionFailedException?) -> Unit

    /**
     * Callback for when the connection was re-established by an automatic reconnect.
     *
     * The default implementation ignores the callback, so that existing implementations of this
     * interface keep compiling.
     */
    var onReconnect: () -> Unit
        get() = {}
        set(@Suppress("UNUSED_PARAMETER") value) {}

    fun subscribeAsync(topics: Array<out String>, qos: Int = 0): Deferred<Unit>

    fun publishAsync(topic: String, message: String, qos: Int = 0): Deferred<Unit>

    fun unsubscribe(topics: Topics)

    fun disconnect()

    fun isConnected(): Boolean

    fun getClientId(): String
}
