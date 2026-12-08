package com.mika.dspot.connect

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ConnectStatus(
    val deviceName: String = "D-Spot Desktop",
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val volume: Int = 100,
)

/**
 * App-to-app client for D-Spot Connect (Spotify Connect-style control over local Wi-Fi).
 */
object DSpotConnectClient {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchStatus(host: String, port: Int = 8765): ConnectStatus? =
        runCatching {
            val client = HttpClient()
            try {
                val text = client.get("http://$host:$port/api/status").bodyAsText()
                json.decodeFromString<ConnectStatus>(text)
            } finally {
                client.close()
            }
        }.getOrNull()

    suspend fun sendCommand(
        host: String,
        action: String,
        value: String = "",
        port: Int = 8765,
    ): Boolean =
        runCatching {
            val client = HttpClient()
            try {
                client.get("http://$host:$port/api/command?action=$action&value=$value")
                true
            } finally {
                client.close()
            }
        }.getOrDefault(false)
}

