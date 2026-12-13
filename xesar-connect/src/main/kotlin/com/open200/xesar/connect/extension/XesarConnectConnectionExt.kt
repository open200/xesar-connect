package com.open200.xesar.connect.extension

import com.open200.xesar.connect.XesarConnect
import com.open200.xesar.connect.exception.ConnectionFailedException
import com.open200.xesar.connect.messages.command.Query
import com.open200.xesar.connect.messages.query.Person
import kotlinx.coroutines.CancellationException

/**
 * Checks whether the connection to Xesar works end to end: the MQTT connection, the token and the
 * response of the Xesar system. For this, a minimal query (one person) is sent, so the user needs
 * the permission to view persons.
 *
 * Unlike [XesarConnect.isConnected], this also detects an invalid token or a Xesar system that
 * doesn't respond. Useful for a periodic health check.
 *
 * @param requestConfig The request configuration, its timeout limits the check (optional).
 * @return [Result.success] if Xesar answered the query, otherwise [Result.failure] with the reason,
 *   e.g. a [ConnectionFailedException] if the client is not connected or the query timed out.
 */
suspend fun XesarConnect.checkConnectionAsync(
    requestConfig: XesarConnect.RequestConfig = buildRequestConfig(),
): Result<Unit> {
    if (!isConnected()) {
        return Result.failure(ConnectionFailedException("Not connected to the MQTT broker"))
    }
    return try {
        queryListAsync<Person>(Person.QUERY_RESOURCE, Query.Params(pageLimit = 1), requestConfig)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
