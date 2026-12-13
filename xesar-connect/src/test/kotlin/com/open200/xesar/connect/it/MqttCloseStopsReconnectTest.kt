package com.open200.xesar.connect.it

import com.open200.xesar.connect.XesarConnect
import com.open200.xesar.connect.XesarMqttClient
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.net.ServerSocket
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class MqttCloseStopsReconnectTest :
    FunSpec(
        {
            val port = ServerSocket(0).use { it.localPort }
            val container = MosquittoContainer.container(fixedHostPort = port)
            val config = MosquittoContainer.config(container)
            afterSpec { container.stop() }

            suspend fun XesarMqttClient.restartBrokerAfterConnectionLoss(
                onConnectionLost: () -> Unit = {},
            ) {
                val connectionLost = CompletableDeferred<Unit>()
                onDisconnect = { if (it != null) connectionLost.complete(Unit) }
                container.stop()
                withTimeout(5000) { connectionLost.await() }
                onConnectionLost()
                container.start()
            }

            test("an open client reconnects automatically after the broker is back") {
                runBlocking {
                    val client = XesarMqttClient.connectAsync(config).await()
                    try {
                        client.restartBrokerAfterConnectionLoss()

                        withTimeout(15000) {
                            while (!client.isConnected()) {
                                delay(100)
                            }
                        }
                    } finally {
                        client.close()
                    }
                }
            }

            test("a failing onConnectionLost callback does not prevent the automatic reconnect") {
                runBlocking {
                    val client = XesarMqttClient.connectAsync(config).await()
                    try {
                        val connectionLost = CompletableDeferred<Unit>()
                        val api = XesarConnect(client, config)
                        api.onConnectionLost = {
                            connectionLost.complete(Unit)
                            throw IllegalStateException("callback failed")
                        }

                        container.stop()
                        withTimeout(5000) { connectionLost.await() }
                        container.start()

                        withTimeout(15000) {
                            while (!client.isConnected()) {
                                delay(100)
                            }
                        }
                    } finally {
                        client.close()
                    }
                }
            }

            test("a client closed while disconnected does not reconnect") {
                runBlocking {
                    val client = XesarMqttClient.connectAsync(config).await()

                    client.restartBrokerAfterConnectionLoss(onConnectionLost = { client.close() })

                    // paho tries to reconnect after 1s, 2s, 4s, ...
                    delay(8000)
                    client.isConnected() shouldBe false
                }
            }
        },
    )
