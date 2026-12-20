package com.open200.xesar.connect

import com.open200.xesar.connect.exception.ConnectionFailedException
import com.open200.xesar.connect.exception.HttpErrorException
import com.open200.xesar.connect.exception.UnauthorizedLoginAttemptException
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpsConfigurator
import com.sun.net.httpserver.HttpsServer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.equals.shouldBeEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Paths
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.util.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

class ConfigRestApiTest :
    FunSpec(
        {
            val storePassword = "changeit"
            val userId = UUID.fromString("faf3d0c4-1281-40ae-89d7-5c541d77a757")
            val credentials = UserCredentials("user", "secret")

            /** Creates a self-signed server certificate for "xesar.invalid" with keytool. */
            fun createServerKeyStore(): KeyStore {
                val file = Files.createTempDirectory("xesar-rest-test").resolve("server.p12")
                val keytool =
                    Paths.get(System.getProperty("java.home"), "bin", "keytool").toString()
                val process =
                    ProcessBuilder(
                            keytool,
                            "-genkeypair",
                            "-alias",
                            "server",
                            "-keyalg",
                            "RSA",
                            "-keysize",
                            "2048",
                            "-dname",
                            "CN=xesar.invalid",
                            "-ext",
                            "SAN=dns:xesar.invalid",
                            "-validity",
                            "1",
                            "-storetype",
                            "PKCS12",
                            "-keystore",
                            file.toString(),
                            "-storepass",
                            storePassword,
                            "-keypass",
                            storePassword,
                        )
                        .redirectErrorStream(true)
                        .start()
                val output = process.inputStream.readBytes().toString(Charsets.UTF_8)
                check(process.waitFor() == 0) { "keytool failed: $output" }
                return KeyStore.getInstance("PKCS12").apply {
                    Files.newInputStream(file).use { load(it, storePassword.toCharArray()) }
                }
            }

            fun readResource(resourcePath: String): String =
                requireNotNull(this::class.java.getResourceAsStream(resourcePath)) {
                        "Can't find $resourcePath"
                    }
                    .use { it.readBytes().toString(Charsets.UTF_8) }

            val keyStore = createServerKeyStore()
            val serverCertificate = keyStore.getCertificate("server") as X509Certificate
            val serverFingerprint =
                MessageDigest.getInstance("SHA-256").digest(serverCertificate.encoded).joinToString(
                    ":",
                ) {
                    "%02X".format(it)
                }

            val caPem = readResource("/certificates/paths/ca.pem")
            // Xesar documents the values as "Base64 encoded (PEM)", test all variants
            val caBareBase64 = caPem.lines().filterNot { it.startsWith("-----") }.joinToString("")
            val certBase64Pem =
                Base64.getEncoder()
                    .encodeToString(readResource("/certificates/paths/mqtt.pem").toByteArray())
            val keyPem = readResource("/certificates/paths/mqtt.key")

            var mqttConfigurationStatus = 200
            var installationInfoBody = ""
            var installationInfoStatus = 200
            var installationInfoAuthorization: String? = null
            var installationInfoReceived: CountDownLatch? = null
            var installationInfoRelease: CountDownLatch? = null

            fun HttpExchange.respond(status: Int, body: String) {
                val bytes = body.toByteArray()
                responseHeaders.add("Content-Type", "application/json")
                sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
                responseBody.use { it.write(bytes) }
            }

            val server =
                HttpsServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
                    .apply {
                        val keyManagerFactory =
                            KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
                                .apply {
                                    init(keyStore, storePassword.toCharArray())
                                }
                        httpsConfigurator =
                            HttpsConfigurator(
                                SSLContext.getInstance("TLS").apply {
                                    init(keyManagerFactory.keyManagers, null, null)
                                },
                            )
                        createContext("/api/v1/login") { exchange ->
                            val body =
                                Json.parseToJsonElement(
                                        exchange.requestBody.readBytes().toString(Charsets.UTF_8),
                                    )
                                    .jsonObject
                            val name = body["name"]?.jsonPrimitive?.content
                            val password = body["password"]?.jsonPrimitive?.content
                            if (
                                exchange.requestMethod == "POST" &&
                                    name == credentials.username &&
                                    password == credentials.password
                            ) {
                                exchange.respond(200, """{"id":"$userId","token":"rest-token"}""")
                            } else {
                                exchange.respond(401, "")
                            }
                        }
                        createContext("/api/v1/user/mqtt-configuration") { exchange ->
                            if (
                                exchange.requestHeaders.getFirst("Authorization") !=
                                    "Bearer rest-token"
                            ) {
                                exchange.respond(401, "")
                            } else if (mqttConfigurationStatus != 200) {
                                exchange.respond(mqttConfigurationStatus, "")
                            } else {
                                val body = buildJsonObject {
                                    put("ca", caBareBase64)
                                    put("cert", certBase64Pem)
                                    put("key", keyPem)
                                    putJsonObject("apiProperties") {
                                        put("userId", userId.toString())
                                        put("brokerAddress", "mqtt.service.xesar")
                                        put("brokerPort", 1883)
                                        put("token", "session-token")
                                    }
                                }
                                exchange.respond(200, body.toString())
                            }
                        }
                        createContext("/api/v1/user/installation-info") { exchange ->
                            installationInfoAuthorization =
                                exchange.requestHeaders.getFirst("Authorization")
                            installationInfoReceived?.countDown()
                            installationInfoRelease?.await(10, TimeUnit.SECONDS)
                            exchange.respond(
                                installationInfoStatus,
                                if (installationInfoStatus == 200) installationInfoBody else "",
                            )
                        }
                        start()
                    }
            val baseUrl = "https://127.0.0.1:${server.address.port}/"

            beforeTest {
                mqttConfigurationStatus = 200
                installationInfoStatus = 200
                installationInfoAuthorization = null
                installationInfoReceived = null
                installationInfoRelease = null
            }
            afterSpec { server.stop(0) }

            fun configure(
                serverTrust: ServerTrust,
                userCredentials: UserCredentials = credentials,
            ) = Config.configureFromRestApi(baseUrl, userCredentials, RestApiOptions(serverTrust))

            test("should load the configuration from the REST API") {
                val config = configure(ServerTrust.Fingerprint(serverFingerprint))

                config.apiProperties shouldBe
                    Config.ApiProperties(
                        hostname = "mqtt.service.xesar",
                        port = "1883",
                        userId = userId,
                        token = "session-token",
                    )
                val certificates = config.mqttCertificates.shouldNotBeNull()
                certificates.caCertificate.serialNumber
                    .toString()
                    .shouldBeEqual("656231467021761541719339832774370847008982169026")
                certificates.clientCertificate.serialNumber
                    .toString()
                    .shouldBeEqual("604463769523327737375482424106426849567757226886")
                config.getBrokerUri() shouldBe "ssl://mqtt.service.xesar:1883"
            }

            test("should trust any certificate with ServerTrust.Insecure") {
                configure(ServerTrust.Insecure).apiProperties.token shouldBe "session-token"
            }

            test("should trust a CA without hostname verification") {
                configure(ServerTrust.Ca(serverCertificate, verifyHostname = false))
                    .apiProperties
                    .token shouldBe "session-token"
            }

            test("should verify the hostname with a trusted CA by default") {
                shouldThrow<ConnectionFailedException> {
                    configure(ServerTrust.Ca(serverCertificate))
                }
            }

            test("should reject an unknown certificate with the system trust store") {
                shouldThrow<ConnectionFailedException> { configure(ServerTrust.System) }
            }

            test("should reject a certificate with another fingerprint") {
                shouldThrow<ConnectionFailedException> {
                    configure(ServerTrust.Fingerprint("00".repeat(32)))
                }
            }

            test("should throw an UnauthorizedLoginAttemptException for invalid credentials") {
                shouldThrow<UnauthorizedLoginAttemptException> {
                    configure(ServerTrust.Insecure, UserCredentials("user", "wrong"))
                }
            }

            test("should throw an HttpErrorException if the configuration can't be loaded") {
                mqttConfigurationStatus = 500

                shouldThrow<HttpErrorException> { configure(ServerTrust.Insecure) }
                    .httpErrorCode shouldBe 500
            }

            fun fetchInstallationInfo() =
                InstallationInfo.fetchFromRestApi(baseUrl, RestApiOptions(ServerTrust.Insecure))

            test("should load the installation information with the Xesar version") {
                installationInfoBody =
                    """
                    {
                        "name": "Xesar",
                        "hostIpAddresses": ["192.168.0.1"],
                        "port": 8080,
                        "codingStations": [
                            {"id": "5dc9c6ba-cfe6-4702-832b-a1e5f5133f0b", "name": "Omnikey 4521"}
                        ],
                        "xesarVersion": "3.3.100",
                        "mqttApiVersion": "1.53.0"
                    }
                    """

                fetchInstallationInfo() shouldBe
                    InstallationInfo(
                        name = "Xesar",
                        hostIpAddresses = listOf("192.168.0.1"),
                        port = 8080,
                        codingStations =
                            listOf(
                                InstallationInfo.CodingStation(
                                    UUID.fromString("5dc9c6ba-cfe6-4702-832b-a1e5f5133f0b"),
                                    "Omnikey 4521",
                                ),
                            ),
                        xesarVersion = "3.3.100",
                        mqttApiVersion = "1.53.0",
                    )
                installationInfoAuthorization shouldBe null
            }

            test("should leave the Xesar version null if the installation doesn't return it") {
                installationInfoBody =
                    """{"name": "Xesar", "hostIpAddresses": ["192.168.0.1"], "port": 8080}"""

                val installationInfo = fetchInstallationInfo()

                installationInfo.xesarVersion shouldBe null
                installationInfo.mqttApiVersion shouldBe null
                installationInfo.name shouldBe "Xesar"
            }

            test("should accept an explicit null as Xesar version") {
                installationInfoBody = """{"xesarVersion": null, "mqttApiVersion": null}"""

                fetchInstallationInfo().xesarVersion shouldBe null
            }

            test("should throw an HttpErrorException if the installation information fails") {
                installationInfoStatus = 404

                shouldThrow<HttpErrorException> { fetchInstallationInfo() }.httpErrorCode shouldBe
                    404
            }
            test("should load the configuration from the REST API without blocking") {
                val config =
                    Config.configureFromRestApiSuspending(
                        baseUrl,
                        credentials,
                        RestApiOptions(ServerTrust.Fingerprint(serverFingerprint)),
                    )

                config.apiProperties shouldBe
                    Config.ApiProperties(
                        hostname = "mqtt.service.xesar",
                        port = "1883",
                        userId = userId,
                        token = "session-token",
                    )
                config.mqttCertificates.shouldNotBeNull()
            }

            test("should map the errors of the suspending variant like the blocking one") {
                shouldThrow<UnauthorizedLoginAttemptException> {
                    Config.configureFromRestApiSuspending(
                        baseUrl,
                        UserCredentials("user", "wrong"),
                        RestApiOptions(ServerTrust.Insecure),
                    )
                }
                shouldThrow<ConnectionFailedException> {
                    Config.configureFromRestApiSuspending(
                        baseUrl,
                        credentials,
                        RestApiOptions(ServerTrust.Fingerprint("00".repeat(32))),
                    )
                }
                mqttConfigurationStatus = 500
                shouldThrow<HttpErrorException> {
                        Config.configureFromRestApiSuspending(
                            baseUrl,
                            credentials,
                            RestApiOptions(ServerTrust.Insecure),
                        )
                    }
                    .httpErrorCode shouldBe 500
            }

            test("should load the installation information without blocking") {
                installationInfoBody = """{"xesarVersion": "3.3.100"}"""

                InstallationInfo.fetchFromRestApiSuspending(
                        baseUrl,
                        RestApiOptions(ServerTrust.Insecure),
                    )
                    .xesarVersion shouldBe "3.3.100"
            }

            test("should stop waiting for the response when the coroutine is cancelled") {
                installationInfoBody = """{"xesarVersion": "3.3.100"}"""
                val received = CountDownLatch(1).also { installationInfoReceived = it }
                val release = CountDownLatch(1).also { installationInfoRelease = it }
                try {
                    coroutineScope {
                        val request = async {
                            InstallationInfo.fetchFromRestApiSuspending(
                                baseUrl,
                                RestApiOptions(ServerTrust.Insecure),
                            )
                        }
                        withContext(Dispatchers.IO) {
                            received.await(10, TimeUnit.SECONDS) shouldBe true
                        }

                        // the server still holds the response back
                        withTimeout(5.seconds) { request.cancelAndJoin() }
                        request.isCancelled shouldBe true
                    }
                } finally {
                    release.countDown()
                }
            }
        },
    )
