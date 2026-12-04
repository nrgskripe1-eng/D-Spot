package com.mika.dspot.remote

import com.sun.net.httpserver.HttpServer
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.util.concurrent.Executors
import kotlin.random.Random

/**
 * Lightweight local Wi-Fi HTTP remote server for controlling D-Spot Desktop from a phone browser.
 */
object PhoneRemoteServer {
    private var server: HttpServer? = null
    val sessionToken: String = Random.nextInt(100000, 999999).toString()
    const val PORT: Int = 8765

    fun getLocalIpAddress(): String {
        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && !it.isVirtual }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                ?.hostAddress
        }.getOrNull() ?: "127.0.0.1"
    }

    fun getRemoteUrl(): String = "http://${getLocalIpAddress()}:$PORT/?token=$sessionToken"

    fun start(
        onCommand: (action: String, value: String?) -> Unit,
        onStatus: () -> String,
    ) {
        if (server != null) return
        runCatching {
            val http = HttpServer.create(InetSocketAddress(PORT), 0)
            http.executor = Executors.newCachedThreadPool()

            http.createContext("/") { exchange ->
                val query = exchange.requestURI.rawQuery.orEmpty()
                if (!query.contains("token=$sessionToken")) {
                    val msg = "Unauthorized. Scan the QR code from D-Spot Desktop."
                    exchange.sendResponseHeaders(401, msg.toByteArray().size.toLong())
                    exchange.responseBody.use { it.write(msg.toByteArray()) }
                    return@createContext
                }
                val html = MOBILE_REMOTE_HTML.replace("__TOKEN__", sessionToken)
                val bytes = html.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }

            http.createContext("/api/status") { exchange ->
                val json = onStatus()
                val bytes = json.toByteArray(Charsets.UTF_8)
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
                if (params["token"] != sessionToken) {
                    exchange.sendResponseHeaders(401, 0)
                    exchange.responseBody.close()
                    return@createContext
                }
                val action = params["action"].orEmpty()
                val value = params["value"]
                onCommand(action, value)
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

    private val MOBILE_REMOTE_HTML = """
        <!doctype html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width,initial-scale=1">
          <title>D-Spot Phone Remote</title>
          <style>
            body { margin:0; font-family:system-ui,sans-serif; background:#0f1115; color:#fff; display:flex; flex-direction:column; align-items:center; justify-content:center; min-height:100vh; padding:20px; box-sizing:border-box; }
            .card { width:100%; max-width:360px; background:#181b22; border-radius:20px; padding:24px; text-align:center; box-shadow:0 12px 32px rgba(0,0,0,.45); }
            .title { font-size:20px; font-weight:700; margin:8px 0 4px; }
            .artist { font-size:14px; color:#9aa4b2; margin-bottom:20px; }
            .controls { display:flex; justify-content:center; gap:16px; margin:16px 0; }
            button { background:#262b36; color:#fff; border:none; border-radius:50%; width:56px; height:56px; font-size:20px; cursor:pointer; }
            button.play { background:#1db954; color:#000; width:64px; height:64px; font-weight:700; }
            input[type=range] { width:100%; margin-top:12px; accent-color:#1db954; }
          </style>
        </head>
        <body>
          <div class="card">
            <div style="font-size:12px;color:#1db954;letter-spacing:1px;">D-SPOT REMOTE</div>
            <div class="title" id="title">Connected</div>
            <div class="artist" id="artist">Ready to control</div>
            <div class="controls">
              <button onclick="cmd('prev')">⏮</button>
              <button class="play" onclick="cmd('playpause')">⏯</button>
              <button onclick="cmd('next')">⏭</button>
            </div>
            <div style="font-size:12px;color:#9aa4b2;margin-top:8px;">Volume</div>
            <input type="range" min="0" max="100" value="80" onchange="cmd('volume', this.value)">
          </div>
          <script>
            const token = "__TOKEN__";
            function cmd(action, value="") {
              fetch('/api/command?token=' + token + '&action=' + encodeURIComponent(action) + '&value=' + encodeURIComponent(value));
            }
            setInterval(async () => {
              try {
                const r = await fetch('/api/status');
                const d = await r.json();
                if (d.title) document.getElementById('title').textContent = d.title;
                if (d.artist) document.getElementById('artist').textContent = d.artist;
              } catch {}
            }, 2000);
          </script>
        </body>
        </html>
    """.trimIndent()
}

