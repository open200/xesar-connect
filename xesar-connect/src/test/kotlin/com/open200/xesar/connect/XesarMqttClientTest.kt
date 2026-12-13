package com.open200.xesar.connect

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.open200.xesar.connect.Config.MqttConnectOptions
import com.open200.xesar.connect.exception.ConnectionFailedException
import com.open200.xesar.connect.messages.command.Login
import com.open200.xesar.connect.messages.command.encodeCommand
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.mockk.CapturingSlot
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import java.nio.file.Path
import java.nio.file.Paths
import java.util.*
import kotlinx.coroutines.test.runTest
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttException
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.slf4j.LoggerFactory

class XesarMqttClientTest :
    FunSpec(
        {
            fun resourcePath(resource: String): Path =
                Paths.get(requireNotNull(this::class.java.getResource(resource)).toURI())

            fun mockedPahoClient(): Pair<MqttAsyncClient, CapturingSlot<MqttCallback>> {
                val paho = mockk<MqttAsyncClient>(relaxed = true)
                val callback = slot<MqttCallback>()
                every { paho.setCallback(capture(callback)) } just Runs
                return paho to callback
            }

            fun MqttAsyncClient.capturePublishListener(): CapturingSlot<IMqttActionListener> {
                val listener = slot<IMqttActionListener>()
                every {
                    publish(any<String>(), any<ByteArray>(), any(), any(), any(), capture(listener))
                } returns mockk(relaxed = true)
                return listener
            }

            test("an exception of the message handler does not reach paho") {
                val (paho, callback) = mockedPahoClient()
                val client = XesarMqttClient(paho)
                client.onMessage = { _, _ -> throw IllegalStateException("handler failed") }

                shouldNotThrowAny {
                    callback.captured.messageArrived("topic", MqttMessage("payload".toByteArray()))
                }
            }

            test("publishing fails if paho reports a failure without an exception") {
                runTest {
                    val (paho, _) = mockedPahoClient()
                    val listener = paho.capturePublishListener()

                    val result = XesarMqttClient(paho).publishAsync("topic", "message")
                    listener.captured.onFailure(null, null)

                    shouldThrow<ConnectionFailedException> { result.await() }
                }
            }

            test("publishing fails with the cause reported by paho") {
                runTest {
                    val (paho, _) = mockedPahoClient()
                    val listener = paho.capturePublishListener()
                    val cause = MqttException(MqttException.REASON_CODE_CONNECTION_LOST.toInt())

                    val result = XesarMqttClient(paho).publishAsync("topic", "message")
                    listener.captured.onFailure(null, cause)

                    val exception = shouldThrow<ConnectionFailedException> { result.await() }
                    // coroutines may wrap the exception for stack trace recovery, so search the
                    // chain
                    generateSequence<Throwable>(exception) { it.cause }
                        .any { it === cause } shouldBe true
                }
            }

            test("publishing fails if paho throws synchronously") {
                runTest {
                    val (paho, _) = mockedPahoClient()
                    every {
                        paho.publish(any<String>(), any<ByteArray>(), any(), any(), any(), any())
                    } throws MqttException(MqttException.REASON_CODE_CLIENT_NOT_CONNECTED.toInt())

                    val result = XesarMqttClient(paho).publishAsync("topic", "message")

                    shouldThrow<ConnectionFailedException> { result.await() }
                }
            }

            test("a failing disconnect does not throw on the paho thread") {
                val (paho, _) = mockedPahoClient()
                val token = mockk<IMqttToken>(relaxed = true)
                val listener = slot<IMqttActionListener>()
                every { paho.disconnect() } returns token
                every { token.actionCallback = capture(listener) } just Runs

                XesarMqttClient(paho).disconnect()

                shouldNotThrowAny { listener.captured.onFailure(token, MqttException(0)) }
                shouldNotThrowAny { listener.captured.onFailure(token, null) }
            }

            test("close disconnects a connected client and closes it") {
                val (paho, _) = mockedPahoClient()
                every { paho.isConnected } returns true
                val disconnects = mutableListOf<ConnectionFailedException?>()
                val client = XesarMqttClient(paho)
                client.onDisconnect = { disconnects.add(it) }

                client.close()

                verifyOrder {
                    paho.disconnect(any<Long>())
                    paho.close(true)
                }
                disconnects shouldContainExactly listOf(null)
            }

            test("close of a disconnected client closes it without disconnecting") {
                val (paho, _) = mockedPahoClient()
                every { paho.isConnected } returns false
                every { paho.disconnect() } throws
                    MqttException(MqttException.REASON_CODE_CLIENT_ALREADY_DISCONNECTED.toInt())

                shouldNotThrowAny { XesarMqttClient(paho).close() }

                verify(exactly = 0) { paho.disconnect(any<Long>()) }
                verify { paho.close(true) }
            }

            test("close of an already closed client does not throw") {
                val (paho, _) = mockedPahoClient()
                every { paho.close(true) } throws
                    MqttException(MqttException.REASON_CODE_CLIENT_CLOSED.toInt())

                shouldNotThrowAny { XesarMqttClient(paho).close() }
            }

            test("close aborts a running automatic reconnect") {
                val (paho, _) = mockedPahoClient()
                every { paho.isConnected } returns false
                var closeCalls = 0
                every { paho.close(true) } answers
                    {
                        closeCalls++
                        if (closeCalls == 1) {
                            throw MqttException(
                                MqttException.REASON_CODE_CONNECT_IN_PROGRESS.toInt(),
                            )
                        }
                    }

                shouldNotThrowAny { XesarMqttClient(paho).close() }

                verify { paho.disconnectForcibly(0, any(), false) }
                closeCalls shouldBe 2
            }

            test("an exception of the disconnect handler does not reach paho") {
                val (paho, callback) = mockedPahoClient()
                val client = XesarMqttClient(paho)
                client.onDisconnect = { throw IllegalStateException("handler failed") }

                shouldNotThrowAny {
                    callback.captured.connectionLost(
                        MqttException(MqttException.REASON_CODE_CONNECTION_LOST.toInt()),
                    )
                }
            }

            test("onReconnect is invoked after an automatic reconnect only") {
                val (paho, callback) = mockedPahoClient()
                val client = XesarMqttClient(paho)
                var reconnects = 0
                client.onReconnect = { reconnects++ }
                val extendedCallback = callback.captured as MqttCallbackExtended

                extendedCallback.connectComplete(false, "tcp://broker")
                extendedCallback.connectComplete(true, "tcp://broker")

                reconnects shouldBe 1
            }

            test("an exception of the reconnect handler does not reach paho") {
                val (paho, callback) = mockedPahoClient()
                val client = XesarMqttClient(paho)
                client.onReconnect = { throw IllegalStateException("handler failed") }

                shouldNotThrowAny {
                    (callback.captured as MqttCallbackExtended).connectComplete(
                        true,
                        "tcp://broker",
                    )
                }
            }

            test("the hostname verification of the broker can be enabled") {
                val certificates =
                    Config.configureFromPaths(
                        resourcePath("/certificates/paths/ca.pem"),
                        resourcePath("/certificates/paths/mqtt.pem"),
                        resourcePath("/certificates/paths/mqtt.key"),
                    )
                val config =
                    Config(
                        apiProperties = Config.ApiProperties("host", "1883", UUID.randomUUID()),
                        mqttCertificates = certificates,
                    )

                XesarMqttClient.buildConnectOptions(config)
                    .isHttpsHostnameVerificationEnabled shouldBe false
                XesarMqttClient.buildConnectOptions(
                        config.copy(
                            mqttConnectOptions = MqttConnectOptions(hostnameVerification = true),
                        ),
                    )
                    .isHttpsHostnameVerificationEnabled shouldBe true
            }

            test("the payload of the login command is never logged") {
                val packageLogger = LoggerFactory.getLogger("com.open200.xesar.connect") as Logger
                val appender = ListAppender<ILoggingEvent>().apply { start() }
                val previousLevel = packageLogger.level
                packageLogger.level = Level.TRACE
                packageLogger.addAppender(appender)
                try {
                    val (paho, _) = mockedPahoClient()
                    val client = XesarMqttClient(paho)
                    val login =
                        Login(commandId = UUID.randomUUID(), username = "user", password = "secret")

                    client.publishAsync(Topics.Command.LOGIN, encodeCommand(login))
                    client.publishAsync(Topics.Command.LOGOUT, "visible payload")

                    val messages = appender.list.map { it.formattedMessage }
                    messages.forEach { it shouldNotContain "secret" }
                    messages.any { it.contains("visible payload") } shouldBe true
                } finally {
                    packageLogger.detachAppender(appender)
                    packageLogger.level = previousLevel
                }
            }
        },
    )
