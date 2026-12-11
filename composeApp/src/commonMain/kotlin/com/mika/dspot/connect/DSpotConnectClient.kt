package com.mika.dspot.connect

import io.ktor.client.HttpClient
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

/** D-Spot Connect uses a short pairing code once, then an unguessable token for the session. */
object DSpotConnectClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = HttpClient()

    suspend fun pair(host: String, code: String, port: Int = 8765): ConnectPairResponse? =
        runCatching {
            val response =
                client.post("http://$host:$port/api/pair") {
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(ConnectPairRequest.serializer(), ConnectPairRequest(code.trim())))
                }
            if (!response.status.isSuccess()) return@runCatching null
            json.decodeFromString(ConnectPairResponse.serializer(), response.bodyAsText())
        }.getOrNull()

    suspend fun fetchStatus(host: String, token: String, port: Int = 8765): ConnectStatus? =
        runCatching {
            val response = client.get("http://$host:$port/api/status") { header("X-DSpot-Token", token) }
            if (!response.status.isSuccess()) return@runCatching null
            json.decodeFromString(ConnectStatus.serializer(), response.bodyAsText())
        }.getOrNull()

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
