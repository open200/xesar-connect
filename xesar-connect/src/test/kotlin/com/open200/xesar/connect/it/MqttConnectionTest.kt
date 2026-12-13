package com.open200.xesar.connect.it

import com.open200.xesar.connect.XesarMqttClient
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.util.*
import kotlinx.coroutines.runBlocking

class MqttConnectionTest :
    FunSpec(
        {
            val container = MosquittoContainer.container()
            val config = MosquittoContainer.config(container)
            afterSpec { container.stop() }

            test("connect with custom mqtt client id") {
                runBlocking {
                    val mqttClientId = "test-client${UUID.randomUUID()}"

                    val xesarMqttClient =
                        XesarMqttClient.connectAsync(config.copy(mqttClientId = mqttClientId))
                            .await()
                    xesarMqttClient.getClientId().shouldBe(mqttClientId)
                }
            }
        },
    )
