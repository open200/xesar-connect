package com.open200.xesar.connect

import com.open200.xesar.connect.exception.ConnectionFailedException
import com.open200.xesar.connect.utils.debug
import com.open200.xesar.connect.utils.error
import com.open200.xesar.connect.utils.info
import com.open200.xesar.connect.utils.trace
import com.open200.xesar.connect.utils.warn
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import org.slf4j.Logger
import org.slf4j.LoggerFactory

private val log: Logger = LoggerFactory.getLogger(XesarMqttClient::class.java)

/**
 * Low-level MQTT wrapper around the used Paho MQTT Library
 *
 * @param client The MQTT asynchronous client.
 */
class XesarMqttClient(private val client: MqttAsyncClient) : IXesarMqttClient {

    override var onMessage: (String, ByteArray) -> Unit = { _, _ -> log.debug("onMessage") }
    override var onDisconnect: (ConnectionFailedException?) -> Unit = { log.debug("onDisconnect") }
    override var onReconnect: () -> Unit = { log.debug("onReconnect") }

    init {
        client.setCallback(
            object : MqttCallbackExtended {

                override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                    if (reconnect) {
                        log.info { "Reconnected to $serverURI" }
                        try {
                            onReconnect()
                        } catch (e: Exception) {
                            log.error(e) { "Handling of the reconnect failed" }
                        }
                    }
                }

                override fun connectionLost(cause: Throwable?) {
                    log.error(cause) { "lost connection" }
                    val exception =
                        cause?.let { ConnectionFailedException("lost connection", it) }
                            ?: ConnectionFailedException("lost connection")
                    // Paho calls its internal reconnect callback in the same try block after
                    // this one, so an exception here would prevent the automatic reconnect.
                    try {
                        onDisconnect(exception)
                    } catch (e: Exception) {
                        log.error(e) { "Handling of the lost connection failed" }
                    }
                }

                override fun messageArrived(topic: String?, message: MqttMessage?) {
                    log.debug { "Message arrived on topic: $topic" }
                    log.trace { "Message payload: ${message?.payload?.decodeToString()}" }
                    // Paho closes the connection if this callback throws, so never let an
                    // exception of a message handler escape.
                    try {
                        onMessage(topic ?: "", message?.payload ?: ByteArray(0))
                    } catch (e: Exception) {
                        log.error(e) { "Handling of message on topic $topic failed" }
                    }
                }

                override fun deliveryComplete(token: IMqttDeliveryToken?) {
                    log.debug {
                        "Received MQTT 'delivery complete' message of topic: ${token?.topics?.joinToString(",")}"
                    }
                }
            },
        )
    }

    /**
     * Subscribes to the specified topics asynchronously.
     *
     * @param topics The array of topics to subscribe to.
     * @return A deferred object that resolves to [Unit] when the subscription is successful.
     * @throws ConnectionFailedException if the subscription operation fails due to a connection
     *   issue.
     */
    override fun subscribeAsync(topics: Array<out String>, qos: Int): Deferred<Unit> {
        try {
            val result = CompletableDeferred<Unit>()
            val qosArr = IntArray(topics.size) { qos }

            log.debug { "Subscribing to topics: ${topics.joinToString(",")} with qos $qos" }

            client.subscribe(
                topics,
                qosArr,
                null,
                object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken?) {
                        result.complete(Unit)
                    }

                    override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                        if (exception != null) {
                            result.completeExceptionally(exception)
                        } else {
                            result.completeExceptionally(RuntimeException("MQTT connection failed"))
                        }
                    }
                },
            )
            return result
        } catch (e: MqttException) {
            log.error("Can't subscribe", e)
            throw ConnectionFailedException("Can't subscribe to topic", e)
        }
    }

    /**
     * Publishes a message to the specified topic asynchronously.
     *
     * @param topic The topic to publish the message to.
     * @param message The message to be published.
     * @param qos The quality of service level for the message delivery (0, 1, or 2).
     * @return A deferred object that resolves to [Unit] when the message is published.
     * @throws ConnectionFailedException if the publishing operation fails due to a connection
     *   issue.
     */
    override fun publishAsync(topic: String, message: String, qos: Int): Deferred<Unit> {
        val deferredResult = CompletableDeferred<Unit>()

        log.debug { "Publishing message to topic: $topic, qos $qos" }
        if (topic != Topics.Command.LOGIN) {
            // the login command contains the password, so its payload is never logged
            log.trace { "Message payload: $message" }
        }

        try {
            client.publish(
                topic,
                message.encodeToByteArray(),
                qos,
                false,
                null,
                object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken?) {
                        deferredResult.complete(Unit)
                    }

                    override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                        deferredResult.completeExceptionally(
                            connectionFailedException("Publishing failed", exception),
                        )
                    }
                },
            )
        } catch (e: MqttException) {
            deferredResult.completeExceptionally(ConnectionFailedException("Publishing failed", e))
        }

        return deferredResult
    }

    /**
     * Unsubscribes from the specified topics.
     *
     * @param topics The topics to unsubscribe from.
     */
    override fun unsubscribe(topics: Topics) {
        log.debug { "Unsubscribing from topics: ${topics.topics.joinToString(",")}" }
        client.unsubscribe(topics.topics)
    }

    /** Disconnects from the MQTT broker. */
    override fun disconnect() {
        log.debug { "Disconnecting from MQTT broker" }
        val token = client.disconnect()

        token.actionCallback =
            object : IMqttActionListener {
                override fun onSuccess(asyncActionToken: IMqttToken?) {
                    onDisconnect(null)
                }

                override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                    // runs on a Paho thread, throwing here would not reach any caller
                    log.warn(exception) { "Disconnect failed" }
                }
            }
    }

    override fun isConnected(): Boolean {
        return client.isConnected
    }

    /**
     * Closes the MQTT client: disconnects from the broker if connected and releases the client.
     *
     * A closed client stops an automatic reconnect that may be in progress and can't be used again.
     * Calling this function on an already disconnected or closed client is safe.
     */
    override fun close() {
        log.debug { "Closing MQTT client" }
        if (client.isConnected) {
            try {
                // asynchronous: if the disconnect is still running, paho closes the client as
                // soon as it is done (close pending), so close() doesn't block
                client.disconnect(QUIESCE_TIMEOUT_MS)
            } catch (e: MqttException) {
                log.debug(e) { "Disconnect before close failed" }
            }
        }
        try {
            closeClient()
        } catch (e: MqttException) {
            if (e.reasonCode == MqttException.REASON_CODE_CONNECT_IN_PROGRESS.toInt()) {
                // an automatic reconnect is running, abort it so that the client can be closed
                try {
                    client.disconnectForcibly(0, DISCONNECT_TIMEOUT_MS, false)
                    closeClient()
                } catch (retryException: MqttException) {
                    log.warn(retryException) { "Closing MQTT client failed" }
                }
            } else {
                log.warn(e) { "Closing MQTT client failed" }
            }
        }
        onDisconnect(null)
    }

    private fun closeClient() {
        try {
            client.close(true)
        } catch (e: MqttException) {
            if (e.reasonCode == MqttException.REASON_CODE_CLIENT_CLOSED.toInt()) {
                log.debug { "MQTT client already closed" }
            } else {
                throw e
            }
        }
    }

    override fun getClientId(): String {
        return client.clientId
    }

    companion object {

        /**
         * Connects to the MQTT broker asynchronously and returns an instance of XesarMqttClient.
         *
         * @param config The configuration for connecting to the MQTT broker.
         * @return A deferred object that resolves to an instance of XesarMqttClient upon successful
         *   connection.
         * @throws ConnectionFailedException if the connection to the MQTT broker fails.
         */
        fun connectAsync(config: Config): Deferred<XesarMqttClient> {
            val mqttClientId = config.mqttClientId ?: MqttClient.generateClientId()
            val persistence = MemoryPersistence()

            val deferredResult = CompletableDeferred<XesarMqttClient>()

            val broker = config.getBrokerUri()
            val options = buildConnectOptions(config)

            val client = MqttAsyncClient(broker, mqttClientId, persistence)

            client.connect(
                options,
                null,
                object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken?) {
                        deferredResult.complete(XesarMqttClient(client))
                    }

                    override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                        log.error(exception) { "Connection failed" }
                        deferredResult.completeExceptionally(
                            connectionFailedException(
                                "Could not connect to MQTT Instance",
                                exception,
                            ),
                        )
                    }
                },
            )

            return deferredResult
        }

        /** Maps the [Config] to the connect options of Paho. */
        internal fun buildConnectOptions(config: Config): MqttConnectOptions {
            val options = MqttConnectOptions()

            options.isCleanSession = config.mqttConnectOptions.isCleanSession
            options.connectionTimeout = config.mqttConnectOptions.connectionTimeout
            options.isAutomaticReconnect = config.mqttConnectOptions.isAutomaticReconnect
            options.maxInflight = config.mqttConnectOptions.maxInflight
            options.keepAliveInterval = config.mqttConnectOptions.keepAliveInterval

            if (config.mqttCertificates != null) {
                val sslContextCertificate =
                    SslContextCertificate(
                        config.mqttCertificates,
                        config.mqttConnectOptions.securityProtocol,
                    )
                options.socketFactory = sslContextCertificate.ssLContext.socketFactory
                options.isHttpsHostnameVerificationEnabled =
                    config.mqttConnectOptions.hostnameVerification
            }
            return options
        }

        private const val QUIESCE_TIMEOUT_MS = 1000L
        private const val DISCONNECT_TIMEOUT_MS = 5000L

        private fun connectionFailedException(
            message: String,
            cause: Throwable?,
        ): ConnectionFailedException =
            cause?.let { ConnectionFailedException(message, it) }
                ?: ConnectionFailedException(message)
    }
}
