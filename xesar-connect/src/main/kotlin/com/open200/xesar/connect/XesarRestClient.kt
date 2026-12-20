package com.open200.xesar.connect

import com.open200.xesar.connect.exception.ConnectionFailedException
import com.open200.xesar.connect.exception.HttpErrorException
import com.open200.xesar.connect.exception.ParsingException
import com.open200.xesar.connect.exception.UnauthorizedLoginAttemptException
import com.open200.xesar.connect.utils.debug
import com.open200.xesar.connect.utils.warn
import java.io.IOException
import java.net.Socket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedTrustManager
import javax.net.ssl.X509TrustManager
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.slf4j.Logger
import org.slf4j.LoggerFactory

private val log: Logger = LoggerFactory.getLogger(XesarRestClient::class.java)

/**
 * Like `kotlinx.coroutines.future.await`, but cancels the future with `cancel(true)` when the
 * coroutine is cancelled. The JDK [HttpClient] only aborts the HTTP exchange with `cancel(true)`,
 * while `await` uses `cancel(false)`.
 */
private suspend fun <T> CompletableFuture<T>.awaitCancelling(): T =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel(true) }
        whenComplete { result, exception ->
            if (exception == null) {
                continuation.resume(result)
            } else {
                continuation.resumeWithException(
                    (exception as? CompletionException)?.cause ?: exception,
                )
            }
        }
    }

/**
 * Minimal client for the endpoints of the Xesar REST API that provide the MQTT configuration of a
 * user and the information about the installation, as described in the Xesar MQTT API
 * documentation.
 */
internal class XesarRestClient(baseUrl: String, private val options: RestApiOptions) {

    private val baseUrl = baseUrl.trimEnd('/')

    private val httpClient: HttpClient =
        HttpClient.newBuilder()
            .connectTimeout(options.timeout)
            .apply { createSslContext(options.serverTrust)?.let { sslContext(it) } }
            .build()

    /** Logs in with [userCredentials] and returns the token for further REST requests. */
    fun login(userCredentials: UserCredentials): String =
        decodeLogin(send(loginRequest(userCredentials)))

    /** Suspending variant of [login], which doesn't block a thread. */
    suspend fun loginSuspending(userCredentials: UserCredentials): String =
        decodeLogin(sendSuspending(loginRequest(userCredentials)))

    /**
     * Requests the MQTT configuration of the logged in user. Xesar invalidates the previous session
     * token of the user with this request.
     */
    fun fetchMqttConfiguration(token: String): MqttConfigurationResponse =
        decodeMqttConfiguration(send(mqttConfigurationRequest(token)))

    /** Suspending variant of [fetchMqttConfiguration], which doesn't block a thread. */
    suspend fun fetchMqttConfigurationSuspending(token: String): MqttConfigurationResponse =
        decodeMqttConfiguration(sendSuspending(mqttConfigurationRequest(token)))

    /**
     * Requests the information about the Xesar installation, e.g. the Xesar version. The endpoint
     * doesn't need a token.
     */
    fun fetchInstallationInfo(): InstallationInfo =
        decodeInstallationInfo(send(installationInfoRequest()))

    /** Suspending variant of [fetchInstallationInfo], which doesn't block a thread. */
    suspend fun fetchInstallationInfoSuspending(): InstallationInfo =
        decodeInstallationInfo(sendSuspending(installationInfoRequest()))

    private fun loginRequest(userCredentials: UserCredentials): HttpRequest {
        val body =
            json.encodeToString(LoginRequest(userCredentials.username, userCredentials.password))
        return requestBuilder("/api/v1/login")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build()
    }

    private fun decodeLogin(response: HttpResponse<String>): String {
        if (response.statusCode() == 401 || response.statusCode() == 403) {
            throw UnauthorizedLoginAttemptException(
                "Login at the Xesar REST API failed with HTTP ${response.statusCode()}",
            )
        }
        return decode<LoginResponse>(checkSuccess(response, "Login")).token
    }

    private fun mqttConfigurationRequest(token: String): HttpRequest =
        requestBuilder("/api/v1/user/mqtt-configuration")
            .header("Authorization", "Bearer $token")
            .GET()
            .build()

    private fun decodeMqttConfiguration(response: HttpResponse<String>): MqttConfigurationResponse =
        decode(checkSuccess(response, "Requesting the MQTT configuration"))

    private fun installationInfoRequest(): HttpRequest =
        requestBuilder("/api/v1/user/installation-info").GET().build()

    private fun decodeInstallationInfo(response: HttpResponse<String>): InstallationInfo =
        decode(checkSuccess(response, "Requesting the installation information"))

    private fun requestBuilder(path: String): HttpRequest.Builder =
        HttpRequest.newBuilder(URI.create(baseUrl + path))
            .timeout(options.timeout)
            .header("Accept", "application/json")

    private fun send(request: HttpRequest): HttpResponse<String> {
        log.debug { "${request.method()} ${request.uri()}" }
        return try {
            httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        } catch (e: IOException) {
            throw ConnectionFailedException("Request to ${request.uri()} failed", e)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw ConnectionFailedException("Request to ${request.uri()} was interrupted", e)
        }
    }

    /**
     * Sends the request with [HttpClient.sendAsync], so no thread waits for the response. If the
     * coroutine is cancelled, the request is aborted as well.
     */
    private suspend fun sendSuspending(request: HttpRequest): HttpResponse<String> {
        log.debug { "${request.method()} ${request.uri()}" }
        return try {
            httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString()).awaitCancelling()
        } catch (e: IOException) {
            throw ConnectionFailedException("Request to ${request.uri()} failed", e)
        }
    }

    private fun checkSuccess(response: HttpResponse<String>, action: String): String {
        if (response.statusCode() !in 200..299) {
            // the body is not included, it may contain sensitive data
            throw HttpErrorException(
                "$action at the Xesar REST API failed with HTTP ${response.statusCode()}",
                response.statusCode(),
            )
        }
        return response.body()
    }

    private inline fun <reified T> decode(body: String): T =
        try {
            json.decodeFromString(body)
        } catch (e: Exception) {
            // the body is not included, it contains the token and the key
            throw ParsingException("Couldn't decode the response of the Xesar REST API", e)
        }

    @Serializable internal data class LoginRequest(val name: String, val password: String)

    @Serializable internal data class LoginResponse(val token: String)

    @Serializable
    internal data class MqttConfigurationResponse(
        val ca: String,
        val cert: String,
        val key: String,
        val apiProperties: ApiProperties,
    ) {
        @Serializable
        internal data class ApiProperties(
            val userId: String,
            val brokerAddress: String,
            val brokerPort: Int,
            val token: String,
        )
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        internal fun createSslContext(serverTrust: ServerTrust): SSLContext? {
            val trustManager =
                when (serverTrust) {
                    ServerTrust.System -> return null
                    is ServerTrust.Ca -> caTrustManager(serverTrust)
                    is ServerTrust.Fingerprint -> fingerprintTrustManager(serverTrust.sha256)
                    ServerTrust.Insecure -> {
                        log.warn {
                            "The certificate of the Xesar server is not verified (ServerTrust.Insecure)"
                        }
                        ServerCheckTrustManager { _, _ -> }
                    }
                }
            return SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustManager), null) }
        }

        private fun caTrustManager(serverTrust: ServerTrust.Ca): X509TrustManager {
            val keyStore = KeyStore.getInstance(KeyStore.getDefaultType())
            keyStore.load(null, null)
            keyStore.setCertificateEntry("xesar-ca", serverTrust.caCertificate)
            val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            factory.init(keyStore)
            val delegate = factory.trustManagers.filterIsInstance<X509TrustManager>().first()
            if (serverTrust.verifyHostname) {
                return delegate
            }
            // the variant without socket/engine checks the chain but not the hostname
            return ServerCheckTrustManager { chain, authType ->
                delegate.checkServerTrusted(chain, authType)
            }
        }

        private fun fingerprintTrustManager(sha256: String): X509TrustManager {
            val expected = sha256.filter { it.isLetterOrDigit() }.lowercase()
            return ServerCheckTrustManager { chain, _ ->
                val serverCertificate =
                    chain.firstOrNull() ?: throw CertificateException("No server certificate")
                val actual =
                    MessageDigest.getInstance("SHA-256")
                        .digest(serverCertificate.encoded)
                        .joinToString("") { "%02x".format(it) }
                if (actual != expected) {
                    throw CertificateException(
                        "The fingerprint of the server certificate ($actual) doesn't match",
                    )
                }
            }
        }
    }

    /**
     * Trust manager that only checks server certificates with [check]. As an
     * [X509ExtendedTrustManager] it also replaces the hostname verification of the JDK, which would
     * otherwise only be possible JVM-wide.
     */
    private class ServerCheckTrustManager(
        private val check: (chain: Array<out X509Certificate>, authType: String?) -> Unit,
    ) : X509ExtendedTrustManager() {

        override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String?) =
            check(chain, authType)

        override fun checkServerTrusted(
            chain: Array<out X509Certificate>,
            authType: String?,
            socket: Socket?,
        ) = check(chain, authType)

        override fun checkServerTrusted(
            chain: Array<out X509Certificate>,
            authType: String?,
            engine: SSLEngine?,
        ) = check(chain, authType)

        override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String?) =
            throw CertificateException("Client certificates are not supported")

        override fun checkClientTrusted(
            chain: Array<out X509Certificate>,
            authType: String?,
            socket: Socket?,
        ) = throw CertificateException("Client certificates are not supported")

        override fun checkClientTrusted(
            chain: Array<out X509Certificate>,
            authType: String?,
            engine: SSLEngine?,
        ) = throw CertificateException("Client certificates are not supported")

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }
}
