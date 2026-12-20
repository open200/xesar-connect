package com.open200.xesar.connect

import com.open200.xesar.connect.exception.ConnectionFailedException
import com.open200.xesar.connect.exception.HttpErrorException
import com.open200.xesar.connect.exception.ParsingException
import com.open200.xesar.connect.exception.UnauthorizedLoginAttemptException
import com.open200.xesar.connect.utils.DefaultRequestIdGenerator
import com.open200.xesar.connect.utils.IRequestIdGenerator
import com.open200.xesar.connect.utils.UUIDSerializer
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.file.Path
import java.security.KeyFactory
import java.security.KeyPair
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.InvalidKeySpecException
import java.security.spec.PKCS8EncodedKeySpec
import java.util.*
import java.util.zip.ZipFile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.Serializable

/**
 * Configuration data class for Xesar API.
 *
 * @property mqttClientId The client ID to use for the connection. If not provided, a random
 *   generated id is used.
 * @property apiProperties The API properties containing hostname, port, userId, and token.
 * @property mqttCertificates The MQTT certificates used for secure communication (optional).
 * @property uuidGenerator The generator for request IDs.
 * @property mqttConnectOptions The MQTT connect options.
 * @property logoutOnClose Whether the logout is set up on close of the connection (optional).
 */
data class Config(
    val mqttClientId: String? = null,
    val apiProperties: ApiProperties,
    val mqttCertificates: MqttCertificates? = null,
    val uuidGenerator: IRequestIdGenerator = DefaultRequestIdGenerator(),
    val mqttConnectOptions: MqttConnectOptions = MqttConnectOptions(),
    val logoutOnClose: Boolean = true,
    val overrideBrokerUri: String? = null,
    val dispatcherForCommandsAndCleanUp: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * @property hostname The hostname of the API.
     * @property port The port number of the API.
     * @property userId The UUID of the user.
     * @property token The token used for authentication (optional).
     */
    data class ApiProperties(
        val hostname: String,
        val port: String,
        @Serializable(with = UUIDSerializer::class) val userId: UUID,
        val token: Token? = null,
    )

    /**
     * Data class for MQTT certificates.
     *
     * @property caCertificate The path to the CA certificates.
     * @property clientCertificate The path to the client certificates.
     * @property clientKey The path to the client key.
     */
    data class MqttCertificates(
        val caCertificate: X509Certificate,
        val clientCertificate: X509Certificate,
        val clientKey: KeyPair,
    )

    /**
     * Data class for MQTT connect options.
     *
     * @property isCleanSession Whether to start with a clean session (default: false).
     * @property connectionTimeout The connection timeout in seconds (default: 30).
     * @property isAutomaticReconnect Whether to enable automatic reconnection (default: true).
     * @property maxInflight The maximum number of in-flight messages (default: 500).
     * @property keepAliveInterval The keep-alive interval in seconds (default: 600).
     * @property securityProtocol The protocol used for a secure connection between client and
     *   broker when [MqttCertificates] are provided. (default: "TLSv1.3").
     * @property hostnameVerification Whether the hostname of the broker is verified against its
     *   certificate when [MqttCertificates] are provided (default: false). Enable it only if the
     *   broker is reached under the name in its certificate (e.g. `mqtt.service.xesar`).
     */
    data class MqttConnectOptions(
        val isCleanSession: Boolean = false,
        val connectionTimeout: Int = 30,
        val isAutomaticReconnect: Boolean = true,
        val maxInflight: Int = 500,
        val keepAliveInterval: Int = 600,
        val securityProtocol: String = "TLSv1.3",
        val hostnameVerification: Boolean = false,
    )

    /**
     * Retrieves the broker URI either from the [overrideBrokerUri] (if set) or by constructing it
     * based on the current configuration.
     *
     * @return The broker URI.
     */
    fun getBrokerUri(): String {
        return overrideBrokerUri
            ?: run {
                val protocol = if (mqttCertificates != null) "ssl" else "tcp"
                "$protocol://${apiProperties.hostname}:${apiProperties.port}"
            }
    }

    companion object {

        private const val DEFAULT_PORT = "1883"

        private val PEM_BOUNDARY_REGEX = Regex("-----(BEGIN|END)[^-]*-----")

        private val PEM_BEGIN_REGEX = Regex("-----BEGIN([^-]*)-----")

        /**
         * Creates a [Config] instance by configuring it from a ZIP file containing the necessary
         * configuration data.
         *
         * @param configurationZipFile The path to the ZIP file containing the configuration data.
         * @param archiveOptions The options to configure the name of the files inside your ZIP
         *   archive (optional, default: ArchiveOptions()).
         * @param port The port number for the API (default: "1883").
         * @return A [Config] instance configured from the provided ZIP file that you can use to
         *   connect to the XesarMqttInstance.
         */
        fun configureFromZip(
            configurationZipFile: Path,
            archiveOptions: ArchiveOptions = ArchiveOptions(),
            port: String? = null,
        ): Config {

            val zipFile = extractZipFile(configurationZipFile)

            val apiProperties =
                readTokenProperties(
                    archiveOptions.apiPropertiesFileName,
                    zipFile,
                    port ?: DEFAULT_PORT,
                )

            logger.debug(
                "ApiProperties for host: ${apiProperties.hostname} on port: ${apiProperties.port} loaded.",
            )

            return Config(
                apiProperties =
                    ApiProperties(
                        hostname = apiProperties.hostname,
                        port = apiProperties.port,
                        userId = apiProperties.userId,
                        token = apiProperties.token,
                    ),
                mqttCertificates =
                    MqttCertificates(
                        caCertificate =
                            readX509CertificateFromZip(archiveOptions.caCertificateName, zipFile),
                        clientCertificate =
                            readX509CertificateFromZip(
                                archiveOptions.clientCertificateName,
                                zipFile,
                            ),
                        clientKey = readKeyPairWithZip(archiveOptions.clientKeyName, zipFile),
                    ),
            )
        }

        private fun readTokenProperties(
            fileName: String,
            zipFile: ZipFile,
            port: String,
        ): ApiProperties {
            val fileHeader = zipFile.getEntry(fileName)

            val bufferedReader =
                BufferedReader(InputStreamReader(zipFile.getInputStream(fileHeader)))

            val properties = Properties()

            properties.load(bufferedReader)
            val hostname = properties.getProperty("broker.address")
            val userId = properties.getProperty("userid")
            val token = properties.getProperty("token")

            return ApiProperties(hostname, port, UUID.fromString(userId), token)
        }

        private fun extractZipFile(configurationZipFile: Path): ZipFile {
            return ZipFile(configurationZipFile.toFile())
        }

        /**
         * Creates an instance of [MqttCertificates] by configuring it from individual file paths of
         * certificates.
         *
         * @param caCertificatePath The path to the CA certificate file.
         * @param clientCertificatePath The path to the client certificate file.
         * @param clientKeyPath The path to the client key file.
         * @return An instance of [MqttCertificates] configured from the provided certificate file
         *   paths.
         */
        fun configureFromPaths(
            caCertificatePath: Path,
            clientCertificatePath: Path,
            clientKeyPath: Path,
        ): MqttCertificates {

            return MqttCertificates(
                caCertificate = readX509CertificateFromPath("$caCertificatePath"),
                clientCertificate = readX509CertificateFromPath("$clientCertificatePath"),
                clientKey = readKeyPairWithPath("$clientKeyPath"),
            )
        }

        /**
         * Creates an instance of [MqttCertificates] from PEM encoded strings, e.g. as returned by
         * the Xesar endpoint that provides the MQTT configuration /api/v1/user/mqtt-configuration.
         *
         * This function only decodes the given certificates and key, see [configureFromRestApi] to
         * load the whole configuration from Xesar. No additional security provider is needed.
         *
         * @param caCertificate The PEM encoded CA certificate.
         * @param clientCertificate The PEM encoded client certificate.
         * @param clientKey The PEM encoded RSA private key of the client, either PKCS#1 ("BEGIN RSA
         *   PRIVATE KEY") or PKCS#8 ("BEGIN PRIVATE KEY").
         * @return An instance of [MqttCertificates] configured from the provided PEM strings.
         * @throws ParsingException If one of the values is blank or can't be decoded.
         */
        fun configureFromPemStrings(
            caCertificate: String,
            clientCertificate: String,
            clientKey: String,
        ): MqttCertificates {
            return MqttCertificates(
                caCertificate = decodeX509CertificateFromPem(caCertificate, "CA certificate"),
                clientCertificate =
                    decodeX509CertificateFromPem(clientCertificate, "client certificate"),
                clientKey = decodeKeyPairFromPem(clientKey),
            )
        }

        /**
         * Creates a [Config] by loading the MQTT configuration of a user from the Xesar REST API,
         * as described in the Xesar MQTT API documentation:
         * 1. `POST /api/v1/login` with the [userCredentials]
         * 2. `GET /api/v1/user/mqtt-configuration`, which returns the certificates, the key, the
         *    broker address and port and the token
         *
         * The returned config contains the token, so [XesarConnect.connectAndLoginAsync] can be
         * called without credentials. Note that Xesar invalidates the previous session token of the
         * user with each call, so other connections of the same user are logged out (see
         * [XesarConnect.onLoggedOut]). Further options can be set with [Config.copy], e.g.
         * [overrideBrokerUri] if the broker address of Xesar isn't reachable from the client.
         *
         * This function blocks while it waits for the HTTP responses. In a coroutine, use
         * [configureFromRestApiSuspending] instead.
         *
         * @param baseUrl The base URL of the Xesar server, e.g. `https://xesar.example.com:8443`.
         * @param userCredentials The credentials of the Xesar user.
         * @param restApiOptions The options for the REST requests, e.g. how the certificate of the
         *   Xesar server is verified (optional).
         * @return A [Config] that you can use to connect to the Xesar MQTT broker.
         * @throws UnauthorizedLoginAttemptException if the credentials are rejected.
         * @throws HttpErrorException if a request fails with another HTTP status.
         * @throws ConnectionFailedException if the server can't be reached, e.g. because its
         *   certificate isn't trusted.
         * @throws ParsingException if a response can't be decoded.
         */
        fun configureFromRestApi(
            baseUrl: String,
            userCredentials: UserCredentials,
            restApiOptions: RestApiOptions = RestApiOptions(),
        ): Config {
            val restClient = XesarRestClient(baseUrl, restApiOptions)
            val restToken = restClient.login(userCredentials)
            return toConfig(restClient.fetchMqttConfiguration(restToken))
        }

        /**
         * Suspending variant of [configureFromRestApi]: it loads the MQTT configuration of a user
         * from the Xesar REST API without blocking a thread while it waits for the HTTP responses.
         * If the coroutine is cancelled, the running request is aborted.
         *
         * Note that Xesar invalidates the previous session token of the user with each call, so
         * other connections of the same user are logged out (see [XesarConnect.onLoggedOut]).
         *
         * @param baseUrl The base URL of the Xesar server, e.g. `https://xesar.example.com:8443`.
         * @param userCredentials The credentials of the Xesar user.
         * @param restApiOptions The options for the REST requests, e.g. how the certificate of the
         *   Xesar server is verified (optional).
         * @return A [Config] that you can use to connect to the Xesar MQTT broker.
         * @throws UnauthorizedLoginAttemptException if the credentials are rejected.
         * @throws HttpErrorException if a request fails with another HTTP status.
         * @throws ConnectionFailedException if the server can't be reached, e.g. because its
         *   certificate isn't trusted.
         * @throws ParsingException if a response can't be decoded.
         */
        suspend fun configureFromRestApiSuspending(
            baseUrl: String,
            userCredentials: UserCredentials,
            restApiOptions: RestApiOptions = RestApiOptions(),
        ): Config {
            val restClient = XesarRestClient(baseUrl, restApiOptions)
            val restToken = restClient.loginSuspending(userCredentials)
            return toConfig(restClient.fetchMqttConfigurationSuspending(restToken))
        }

        private fun toConfig(mqttConfiguration: XesarRestClient.MqttConfigurationResponse): Config {
            val properties = mqttConfiguration.apiProperties

            val userId =
                try {
                    UUID.fromString(properties.userId)
                } catch (e: IllegalArgumentException) {
                    throw ParsingException("Couldn't decode the user id of the configuration", e)
                }

            return Config(
                apiProperties =
                    ApiProperties(
                        hostname = properties.brokerAddress,
                        port = properties.brokerPort.toString(),
                        userId = userId,
                        token = properties.token,
                    ),
                mqttCertificates =
                    configureFromPemStrings(
                        caCertificate = toPem(mqttConfiguration.ca, "CERTIFICATE"),
                        clientCertificate = toPem(mqttConfiguration.cert, "CERTIFICATE"),
                        clientKey = toPem(mqttConfiguration.key, null),
                    ),
            )
        }

        /**
         * Xesar documents the values as "Base64 encoded (PEM)", so accept PEM text, Base64 encoded
         * PEM text and a bare Base64 body.
         */
        private fun toPem(value: String, certificateType: String?): String {
            val trimmed = value.trim()
            if (trimmed.contains("-----BEGIN")) {
                return trimmed
            }
            val decoded =
                try {
                    Base64.getMimeDecoder().decode(trimmed).toString(Charsets.UTF_8)
                } catch (e: IllegalArgumentException) {
                    null
                }
            if (decoded != null && decoded.contains("-----BEGIN")) {
                return decoded
            }
            return certificateType?.let { "-----BEGIN $it-----\n$trimmed\n-----END $it-----" }
                ?: trimmed
        }

        private fun decodeX509CertificateFromPem(pem: String, name: String): X509Certificate {
            if (pem.isBlank()) {
                throw ParsingException("Couldn't decode $name: value is blank")
            }
            return try {
                decodeX509Certificate(pem.trim().byteInputStream(Charsets.UTF_8))
            } catch (e: Exception) {
                throw ParsingException("Couldn't decode $name", e)
            }
        }

        private fun decodeKeyPairFromPem(pem: String): KeyPair {
            if (pem.isBlank()) {
                throw ParsingException("Couldn't decode client key: value is blank")
            }
            return try {
                decodeKeyPair(pem)
            } catch (e: Exception) {
                // don't include the key material in the message
                throw ParsingException("Couldn't decode client key", e)
            }
        }

        private fun readX509CertificateFromZip(
            fileName: String,
            zipFile: ZipFile,
        ): X509Certificate {

            val fileHeader = zipFile.getEntry(fileName)

            zipFile.getInputStream(fileHeader).use {
                return decodeX509Certificate(it)
            }
        }

        private fun readX509CertificateFromPath(filePath: String): X509Certificate {

            val certificateInputStream = FileInputStream(filePath)

            return decodeX509Certificate(certificateInputStream)
        }

        private fun decodeX509Certificate(inputStreamReader: InputStream): X509Certificate {
            val certificateFactory = CertificateFactory.getInstance("X.509")
            return certificateFactory.generateCertificate(inputStreamReader) as X509Certificate
        }

        private fun readKeyPairWithZip(fileName: String, zipFile: ZipFile): KeyPair {

            val fileHeader = zipFile.getEntry(fileName)

            val bufferedReader =
                BufferedReader(InputStreamReader(zipFile.getInputStream(fileHeader)))

            return decodeKeyPair(bufferedReader)
        }

        private fun readKeyPairWithPath(filePath: String): KeyPair {

            val file = File(filePath)

            val bufferedReader = BufferedReader(FileReader(file))

            return decodeKeyPair(bufferedReader)
        }

        private fun decodeKeyPair(bufferedReader: BufferedReader): KeyPair {
            return decodeKeyPair(bufferedReader.use { it.readText() })
        }

        /**
         * Decodes an RSA private key in PEM format. Supported are PKCS#8 ("BEGIN PRIVATE KEY") and
         * PKCS#1 ("BEGIN RSA PRIVATE KEY", as delivered by Xesar), without a security provider like
         * BouncyCastle. Without PEM boundaries the key is read as PKCS#8 and, if that fails, as
         * PKCS#1.
         */
        private fun decodeKeyPair(pem: String): KeyPair {
            val type = PEM_BEGIN_REGEX.find(pem)?.groupValues?.get(1)?.trim()
            val base64Key = pem.replace(PEM_BOUNDARY_REGEX, "").filterNot { it.isWhitespace() }
            val keyBytes = Base64.getDecoder().decode(base64Key)

            val keyFactory = KeyFactory.getInstance("RSA")
            val privateKey =
                when (type) {
                    "PRIVATE KEY" -> keyFactory.generatePrivate(PKCS8EncodedKeySpec(keyBytes))
                    "RSA PRIVATE KEY" ->
                        keyFactory.generatePrivate(PKCS8EncodedKeySpec(wrapPkcs1InPkcs8(keyBytes)))
                    null ->
                        try {
                            keyFactory.generatePrivate(PKCS8EncodedKeySpec(keyBytes))
                        } catch (e: InvalidKeySpecException) {
                            keyFactory.generatePrivate(
                                PKCS8EncodedKeySpec(wrapPkcs1InPkcs8(keyBytes)),
                            )
                        }
                    else ->
                        throw ParsingException(
                            "Unsupported key type '$type', expected an unencrypted RSA private key",
                        )
                }

            return KeyPair(null, privateKey)
        }

        /** DER encoded AlgorithmIdentifier for rsaEncryption (OID 1.2.840.113549.1.1.1, NULL). */
        private val RSA_ALGORITHM_IDENTIFIER =
            byteArrayOf(
                0x30,
                0x0D,
                0x06,
                0x09,
                0x2A,
                0x86.toByte(),
                0x48,
                0x86.toByte(),
                0xF7.toByte(),
                0x0D,
                0x01,
                0x01,
                0x01,
                0x05,
                0x00,
            )

        /**
         * Wraps a PKCS#1 RSAPrivateKey into a PKCS#8 PrivateKeyInfo structure: SEQUENCE { INTEGER
         * 0, AlgorithmIdentifier, OCTET STRING { pkcs1 } }.
         */
        private fun wrapPkcs1InPkcs8(pkcs1: ByteArray): ByteArray {
            val version = byteArrayOf(0x02, 0x01, 0x00)
            val privateKey = byteArrayOf(0x04) + derLength(pkcs1.size) + pkcs1
            val content = version + RSA_ALGORITHM_IDENTIFIER + privateKey
            return byteArrayOf(0x30) + derLength(content.size) + content
        }

        private fun derLength(length: Int): ByteArray {
            if (length < 0x80) {
                return byteArrayOf(length.toByte())
            }
            val bytes = generateSequence(length) { it ushr 8 }.takeWhile { it > 0 }.toList()
            return byteArrayOf((0x80 or bytes.size).toByte()) +
                bytes.reversed().map { it.toByte() }.toByteArray()
        }
    }
}
