package com.open200.xesar.connect

import com.open200.xesar.connect.filters.TopicFilter
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.CapturingSlot
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.util.*
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttException
import org.eclipse.paho.client.mqttv3.MqttMessage

class XesarConnectLifecycleTest :
    FunSpec({
        class Fixture(scope: TestScope, connected: Boolean = true) {
            val paho = mockk<MqttAsyncClient>(relaxed = true)
            val callback: CapturingSlot<MqttCallback> = slot()
            val api: XesarConnect

            init {
                every { paho.setCallback(capture(callback)) } just Runs
                every { paho.isConnected } returns connected
                val config =
                    mockk<Config> {
                        every { dispatcherForCommandsAndCleanUp } returns
                            StandardTestDispatcher(scope.testScheduler)
                        every { logoutOnClose } returns true
                        every { uuidGenerator.generateId() } returns UUID.randomUUID()
                    }
                api = XesarConnect(XesarMqttClient(paho), config)
            }

            fun receive(topic: String, payload: String) {
                callback.captured.messageArrived(topic, MqttMessage(payload.toByteArray()))
            }

            fun loseConnection() {
                callback.captured.connectionLost(
                    MqttException(MqttException.REASON_CODE_CONNECTION_LOST.toInt())
                )
            }
        }

        test("a failing listener neither stops other listeners nor reaches paho") {
            runTest {
                val fixture = Fixture(this)
                var received: String? = null
                fixture.api.on(TopicFilter("topic")) { throw IllegalStateException("failed") }
                fixture.api.on(TopicFilter("topic")) { received = it.message }

                shouldNotThrowAny { fixture.receive("topic", "payload") }

                received shouldBe "payload"
            }
        }

        test("clean up without a token closes the client") {
            runTest {
                val fixture = Fixture(this)

                shouldNotThrowAny { fixture.api.cleanUp() }

                verify { fixture.paho.close(true) }
            }
        }

        test("clean up after a lost connection skips the logout and closes the client") {
            runTest {
                val fixture = Fixture(this, connected = false)
                fixture.api.token = "token"
                fixture.loseConnection()

                fixture.api.cleanUp()

                verify(exactly = 0) {
                    fixture.paho.publish(
                        any<String>(),
                        any<ByteArray>(),
                        any(),
                        any(),
                        any(),
                        any(),
                    )
                }
                verify { fixture.paho.close(true) }
            }
        }

        test("delay returns after a disconnect that happened before it was called") {
            runTest {
                val fixture = Fixture(this)
                fixture.loseConnection()

                shouldNotThrowAny { withTimeout(1000) { fixture.api.delay() } }
            }
        }
    })
