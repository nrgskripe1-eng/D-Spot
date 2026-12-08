package com.mika.dspot.connect

import com.sun.net.httpserver.HttpServer
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.util.concurrent.Executors

/**
 * Local Wi-Fi server for D-Spot Connect (app-to-app control from Android D-Spot to Desktop).
 */
object DSpotConnectServer {
    private var server: HttpServer? = null
    const val PORT: Int = 8765

    fun getLocalIpAddress(): String =
        runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && !it.isVirtual }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                ?.hostAddress
        }.getOrNull() ?: "127.0.0.1"

    fun start(
        onStatusJson: () -> String,
        onCommand: (action: String, value: String?) -> Unit,
    ) {
        if (server != null) return
        runCatching {
            val http = HttpServer.create(InetSocketAddress(PORT), 0)
            http.executor = Executors.newCachedThreadPool()

            http.createContext("/api/status") { exchange ->
                val bytes = onStatusJson().toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }

            http.createContext("/api/command") { exchange ->
                val params =
                    exchange.requestURI.rawQuery.orEmpty()
                        .split("&")
                        .mapNotNull {
                            val parts = it.split("=", limit = 2)
                            if (parts.size == 2) parts[0] to parts[1] else null
                        }.toMap()
                onCommand(params["action"].orEmpty(), params["value"])
                val ok = """{"ok":true}""".toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, ok.size.toLong())
                exchange.responseBody.use { it.write(ok) }
            }

            http.start()
            server = http
        }
    }

    fun stop() {
        server?.stop(0)
        server = null
    }
}

