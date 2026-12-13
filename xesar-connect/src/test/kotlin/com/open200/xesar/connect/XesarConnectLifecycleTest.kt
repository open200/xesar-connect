package com.open200.xesar.connect

import com.open200.xesar.connect.filters.TopicFilter
import com.open200.xesar.connect.messages.event.ApiEvent
import com.open200.xesar.connect.messages.event.LoggedOut
import com.open200.xesar.connect.messages.event.encodeEvent
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.mockk.CapturingSlot
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.util.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttException
import org.eclipse.paho.client.mqttv3.MqttMessage

class XesarConnectLifecycleTest :
    FunSpec(
        {
            class Fixture(
                scope: TestScope,
                connected: Boolean = true,
                cleanSession: Boolean = false,
                automaticReconnect: Boolean = true,
            ) {
                val paho = mockk<MqttAsyncClient>(relaxed = true)
                val callback: CapturingSlot<MqttCallback> = slot()
                val subscriptions = mutableListOf<Pair<List<String>, List<Int>>>()
                val api: XesarConnect

                init {
                    every { paho.setCallback(capture(callback)) } just Runs
                    every { paho.isConnected } returns connected
                    every {
                        paho.subscribe(any<Array<String>>(), any<IntArray>(), any(), any())
                    } answers
                        {
                            subscriptions.add(
                                firstArg<Array<String>>().toList() to
                                    secondArg<IntArray>().toList(),
                            )
                            arg<IMqttActionListener>(3).onSuccess(null)
                            mockk(relaxed = true)
                        }
                    val config =
                        mockk<Config> {
                            every { dispatcherForCommandsAndCleanUp } returns
                                StandardTestDispatcher(scope.testScheduler)
                            every { logoutOnClose } returns true
                            every { uuidGenerator.generateId() } returns UUID.randomUUID()
                            every { mqttConnectOptions } returns
                                Config.MqttConnectOptions(
                                    isCleanSession = cleanSession,
                                    isAutomaticReconnect = automaticReconnect,
                                )
                        }
                    api = XesarConnect(XesarMqttClient(paho), config)
                }

                fun receive(topic: String, payload: String) {
                    callback.captured.messageArrived(topic, MqttMessage(payload.toByteArray()))
                }

                fun receiveLoggedOut(token: String) {
                    receive(
                        Topics.Event.LOGGED_OUT,
                        encodeEvent(ApiEvent(event = LoggedOut(token))),
                    )
                }

                fun loseConnection() {
                    callback.captured.connectionLost(
                        MqttException(MqttException.REASON_CODE_CONNECTION_LOST.toInt()),
                    )
                }

                fun reconnect() {
                    (callback.captured as MqttCallbackExtended).connectComplete(
                        true,
                        "tcp://broker",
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

            test("after a reconnect with a clean session the topics are subscribed again") {
                runTest {
                    val fixture = Fixture(this, cleanSession = true)
                    fixture.api.subscribeAsync(Topics("a", "b"), qos = 1).await()
                    fixture.api.subscribeAsync(Topics("c")).await()
                    fixture.subscriptions.clear()
                    var subscriptionsBeforeCallback = -1
                    fixture.api.onReconnect = {
                        subscriptionsBeforeCallback = fixture.subscriptions.size
                    }

                    fixture.reconnect()
                    advanceUntilIdle()

                    fixture.subscriptions shouldContainExactlyInAnyOrder
                        listOf(listOf("a", "b") to listOf(1, 1), listOf("c") to listOf(0))
                    subscriptionsBeforeCallback shouldBe 2
                }
            }

            test("after a reconnect with a persistent session no topics are subscribed again") {
                runTest {
                    val fixture = Fixture(this, cleanSession = false)
                    fixture.api.subscribeAsync(Topics("a")).await()
                    fixture.subscriptions.clear()
                    var reconnected = false
                    fixture.api.onReconnect = { reconnected = true }

                    fixture.reconnect()
                    advanceUntilIdle()

                    fixture.subscriptions.shouldBeEmpty()
                    reconnected shouldBe true
                }
            }

            test("onLoggedOut is invoked when Xesar logs out the own token") {
                runTest {
                    val fixture = Fixture(this)
                    fixture.api.token = "own-token"
                    val loggedOut = mutableListOf<String>()
                    fixture.api.onLoggedOut = { loggedOut.add(it) }

                    fixture.receiveLoggedOut("other-token")
                    fixture.receiveLoggedOut("own-token")

                    loggedOut shouldContainExactly listOf("own-token")
                }
            }

            test("onLoggedOut is not invoked for a logout requested with logoutAsync") {
                runTest {
                    val fixture = Fixture(this)
                    fixture.api.token = "own-token"
                    val loggedOut = mutableListOf<String>()
                    fixture.api.onLoggedOut = { loggedOut.add(it) }
                    every {
                        fixture.paho.publish(
                            Topics.Command.LOGOUT,
                            any<ByteArray>(),
                            any(),
                            any(),
                            any(),
                            any(),
                        )
                    } answers
                        {
                            fixture.receiveLoggedOut("own-token")
                            arg<IMqttActionListener>(5).onSuccess(null)
                            mockk(relaxed = true)
                        }

                    fixture.api.logoutAsync().await() shouldBe "own-token"

                    loggedOut.shouldBeEmpty()
                }
            }

            test("delayUntilClosed keeps waiting during an automatic reconnect") {
                runTest {
                    val fixture = Fixture(this, automaticReconnect = true)
                    var returned = false
                    launch {
                        fixture.api.delayUntilClosed()
                        returned = true
                    }

                    fixture.loseConnection()
                    advanceUntilIdle()
                    returned shouldBe false

                    fixture.api.breakOutOfDelay()
                    advanceUntilIdle()
                    returned shouldBe true
                }
            }

            test("a failing onConnectionLost callback does not reach paho") {
                runTest {
                    val fixture = Fixture(this, automaticReconnect = false)
                    fixture.api.onConnectionLost = {
                        throw IllegalStateException("callback failed")
                    }

                    shouldNotThrowAny { fixture.loseConnection() }

                    // the connection state was updated before the callback was invoked
                    shouldNotThrowAny { withTimeout(1000) { fixture.api.delayUntilClosed() } }
                }
            }

            test("delayUntilClosed returns on a connection loss without automatic reconnect") {
                runTest {
                    val fixture = Fixture(this, automaticReconnect = false)
                    fixture.loseConnection()

                    shouldNotThrowAny { withTimeout(1000) { fixture.api.delayUntilClosed() } }
                }
            }

            test("publishAsync publishes a raw message") {
                runTest {
                    val fixture = Fixture(this)
                    val listener = slot<IMqttActionListener>()
                    every {
                        fixture.paho.publish(
                            "topic",
                            any<ByteArray>(),
                            0,
                            false,
                            any(),
                            capture(listener),
                        )
                    } returns mockk(relaxed = true)

                    val result = fixture.api.publishAsync("topic", "payload")
                    listener.captured.onSuccess(null)
                    result.await()

                    verify {
                        fixture.paho.publish(
                            "topic",
                            "payload".toByteArray(),
                            0,
                            false,
                            any(),
                            any(),
                        )
                    }
                }
            }
        },
    )
