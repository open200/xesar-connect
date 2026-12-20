package com.open200.xesar.connect

import com.open200.xesar.connect.exception.ConnectionFailedException
import com.open200.xesar.connect.exception.HttpErrorException
import com.open200.xesar.connect.exception.ParsingException
import com.open200.xesar.connect.utils.UUIDSerializer
import java.util.*
import kotlinx.serialization.Serializable

/**
 * Information about a Xesar installation, as returned by the REST endpoint
 * `/api/v1/user/installation-info`.
 *
 * @property name The name of the installation.
 * @property hostIpAddresses The IP addresses of the Xesar host.
 * @property port The port of the Xesar server.
 * @property codingStations The coding stations of the installation.
 * @property xesarVersion The version of Xesar, e.g. `3.3.100`, or `null` if the installation
 *   doesn't return it.
 * @property mqttApiVersion The version of the Xesar MQTT API, e.g. `1.53.0`, or `null` if the
 *   installation doesn't return it.
 */
@Serializable
data class InstallationInfo(
    val name: String? = null,
    val hostIpAddresses: List<String>? = emptyList(),
    val port: Int? = null,
    val codingStations: List<CodingStation>? = emptyList(),
    val xesarVersion: String? = null,
    val mqttApiVersion: String? = null,
) {
    /**
     * A coding station of the installation.
     *
     * @property id The id of the coding station.
     * @property name The name of the coding station.
     */
    @Serializable
    data class CodingStation(
        @Serializable(with = UUIDSerializer::class) val id: UUID,
        val name: String? = null,
    )

    companion object {

        /**
         * Requests the information about the installation from the Xesar REST API endpoint
         * `/api/v1/user/installation-info`. The endpoint doesn't need a login, so no credentials
         * are required.
         *
         * This function blocks while it waits for the HTTP response. In a coroutine, use
         * [fetchFromRestApiSuspending] instead.
         *
         * @param baseUrl The base URL of the Xesar server, e.g. `https://xesar.example.com:8443`.
         * @param restApiOptions The options for the REST request, e.g. how the certificate of the
         *   Xesar server is verified (optional).
         * @return The information about the installation.
         * @throws HttpErrorException if the request fails with an HTTP error status.
         * @throws ConnectionFailedException if the server can't be reached, e.g. because its
         *   certificate isn't trusted.
         * @throws ParsingException if the response can't be decoded.
         */
        fun fetchFromRestApi(
            baseUrl: String,
            restApiOptions: RestApiOptions = RestApiOptions(),
        ): InstallationInfo = XesarRestClient(baseUrl, restApiOptions).fetchInstallationInfo()

        /**
         * Suspending variant of [fetchFromRestApi]: it requests the information about the
         * installation without blocking a thread while it waits for the HTTP response. If the
         * coroutine is cancelled, the running request is aborted.
         *
         * @param baseUrl The base URL of the Xesar server, e.g. `https://xesar.example.com:8443`.
         * @param restApiOptions The options for the REST request, e.g. how the certificate of the
         *   Xesar server is verified (optional).
         * @return The information about the installation.
         * @throws HttpErrorException if the request fails with an HTTP error status.
         * @throws ConnectionFailedException if the server can't be reached, e.g. because its
         *   certificate isn't trusted.
         * @throws ParsingException if the response can't be decoded.
         */
        suspend fun fetchFromRestApiSuspending(
            baseUrl: String,
            restApiOptions: RestApiOptions = RestApiOptions(),
        ): InstallationInfo =
            XesarRestClient(baseUrl, restApiOptions).fetchInstallationInfoSuspending()
    }
}
