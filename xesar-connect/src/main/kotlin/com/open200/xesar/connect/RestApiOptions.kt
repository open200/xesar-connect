package com.open200.xesar.connect

import java.security.cert.X509Certificate
import java.time.Duration

/**
 * Options for the requests to the Xesar REST API, see [Config.configureFromRestApi] and
 * [InstallationInfo.fetchFromRestApi].
 *
 * @property serverTrust How the TLS certificate of the Xesar server is verified (default:
 *   [ServerTrust.System]).
 * @property timeout The timeout for connecting and for each HTTP request (default: 30 seconds).
 */
data class RestApiOptions(
    val serverTrust: ServerTrust = ServerTrust.System,
    val timeout: Duration = Duration.ofSeconds(30),
)

/** Defines how the TLS certificate of the Xesar server is verified when calling its REST API. */
sealed class ServerTrust {

    /** Verifies the certificate and the hostname with the default trust store of the JVM. */
    object System : ServerTrust()

    /**
     * Trusts certificates issued by [caCertificate], e.g. the own CA of a Xesar installation.
     *
     * @property caCertificate The trusted CA certificate.
     * @property verifyHostname Whether the hostname is checked against the certificate (default:
     *   true). Disable it if the server is reached under another name or an IP address.
     */
    data class Ca(val caCertificate: X509Certificate, val verifyHostname: Boolean = true) :
        ServerTrust()

    /**
     * Trusts exactly the server certificate with the given SHA-256 fingerprint, regardless of its
     * issuer, validity and hostname. Suited for a Xesar server with a self-signed certificate.
     *
     * @property sha256 The SHA-256 fingerprint of the server certificate as hex string, colons,
     *   whitespace and case are ignored (e.g. "AB:CD:...").
     */
    data class Fingerprint(val sha256: String) : ServerTrust()

    /**
     * Trusts every certificate without any check. **Insecure**: an attacker in the network can read
     * the credentials and the MQTT key. Use it only for tests or in a trusted network.
     */
    object Insecure : ServerTrust()
}
