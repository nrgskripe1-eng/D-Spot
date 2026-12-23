package com.mika.dspot.connect

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ConnectStatus(
    val deviceName: String = "D-Spot Desktop",
    val title: String = "",
    val artist: String = "",
    val videoId: String = "",
    val thumbnail: String = "",
    val isPlaying: Boolean = false,
    val volume: Int = 100,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

@Serializable
data class ConnectPairRequest(val code: String)

@Serializable
data class ConnectPairResponse(
    val token: String,
    val deviceName: String,
)

@Serializable
data class ConnectRemoteCommand(
    val action: String,
    val value: String = "",
)

sealed interface ConnectResult<out T> {
    data class Success<T>(val data: T) : ConnectResult<T>
    data class Failure(val message: String, val unauthorized: Boolean = false) : ConnectResult<Nothing>
}

/** D-Spot Connect uses a short pairing code once, then an unguessable token for the session. */
object DSpotConnectClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = HttpClient {
        install(HttpTimeout) {
            connectTimeoutMillis = 3_000
            requestTimeoutMillis = 4_000
            socketTimeoutMillis = 4_000
        }
    }

    suspend fun pair(host: String, code: String, port: Int = 8765): ConnectPairResponse? =
        (pairResult(host, code, port) as? ConnectResult.Success)?.data

    suspend fun pairResult(host: String, code: String, port: Int = 8765): ConnectResult<ConnectPairResponse> =
        try {
            val response =
                client.post("http://$host:$port/api/pair") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(ConnectPairRequest.serializer(), ConnectPairRequest(code.trim())))
                }
            when {
                response.status.isSuccess() -> ConnectResult.Success(
                    json.decodeFromString(ConnectPairResponse.serializer(), response.bodyAsText())
                )
                response.status.value == 403 -> ConnectResult.Failure("Invalid or expired pairing code.")
                else -> ConnectResult.Failure("Desktop returned HTTP ${response.status.value}.")
            }
        } catch (e: Exception) {
            ConnectResult.Failure(formatNetworkError(e))
        }

    suspend fun fetchStatus(host: String, token: String, port: Int = 8765): ConnectStatus? =
        (fetchStatusResult(host, token, port) as? ConnectResult.Success)?.data

    suspend fun fetchStatusResult(host: String, token: String, port: Int = 8765): ConnectResult<ConnectStatus> =
        try {
            val response = client.get("http://$host:$port/api/status") { header("X-DSpot-Token", token) }
            when {
                response.status.isSuccess() -> ConnectResult.Success(
                    json.decodeFromString(ConnectStatus.serializer(), response.bodyAsText())
                )
                response.status.value == 401 -> ConnectResult.Failure(
                    "Pairing expired or reset on desktop. Please disconnect and pair again.",
                    unauthorized = true,
                )
                else -> ConnectResult.Failure("Desktop returned HTTP ${response.status.value}.")
            }
        } catch (e: Exception) {
            ConnectResult.Failure(formatNetworkError(e))
        }

    private fun formatNetworkError(e: Exception): String {
        val msg = e.message.orEmpty()
        return when {
            msg.contains("timeout", ignoreCase = true) || msg.contains("timed out", ignoreCase = true) ->
                "Connection timed out. Check Windows Firewall (set Ethernet to Private) or router isolation."
            msg.contains("refused", ignoreCase = true) ->
                "Connection refused. Make sure D-Spot Desktop is open and check the IP address."
            msg.contains("cleartext", ignoreCase = true) ->
                "Blocked by Android cleartext policy."
            else -> "Can't reach computer (${e::class.simpleName ?: "Network error"})."
        }
    }

    suspend fun sendCommand(
        host: String,
        token: String,
        action: String,
        value: String = "",
        port: Int = 8765,
    ): Boolean =
        runCatching {
            val response =
                client.post("http://$host:$port/api/command") {
                    header("X-DSpot-Token", token)
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(ConnectRemoteCommand.serializer(), ConnectRemoteCommand(action, value)))
                }
            response.status.isSuccess()
        }.getOrDefault(false)
}
