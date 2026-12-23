package com.mika.dspot.connect

import com.mika.logger.Logger
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors
import java.util.concurrent.ThreadPoolExecutor

data class ConnectDesktopState(
    val address: String = "",
    val alternateAddresses: List<String> = emptyList(),
    val port: Int = 8765,
    val pairingCode: String = "",
    val pairedPhone: String? = null,
    val phoneConnected: Boolean = false,
    val error: String? = null,
)

/** Local-network host used only while D-Spot Desktop is running. */
object DSpotConnectServer {
    const val PORT: Int = 8765
    private val json = Json { ignoreUnknownKeys = true }
    private val random = SecureRandom()
    private val _state = MutableStateFlow(ConnectDesktopState())
    val state: StateFlow<ConnectDesktopState> = _state.asStateFlow()

    @Volatile private var server: HttpServer? = null
    @Volatile private var pairingCode: String = ""
    @Volatile private var pairingExpiresAt: Long = 0L
    @Volatile private var accessToken: String? = null
    @Volatile private var pairedPhone: String? = null
    @Volatile private var lastSeenAt: Long = 0L
    private var executor: ThreadPoolExecutor? = null
    @Volatile private var statusMonitor: Thread? = null
    @Volatile private var pairAttempts = 0
    private var statusProvider: (() -> ConnectStatus)? = null
    private var commandHandler: ((ConnectRemoteCommand) -> Unit)? = null

    @Synchronized
    fun start(
        onStatus: () -> ConnectStatus,
        onCommand: (ConnectRemoteCommand) -> Unit,
    ) {
        statusProvider = onStatus
        commandHandler = onCommand
        if (server != null) return
        loadPersistedToken()
        val code = newCode()
        pairingCode = code
        pairingExpiresAt = System.currentTimeMillis() + PAIRING_CODE_TTL_MS
        pairAttempts = 0
        val pool = Executors.newFixedThreadPool(2) as ThreadPoolExecutor
        try {
            val http = HttpServer.create(InetSocketAddress("0.0.0.0", PORT), 0)
            http.executor = pool
            http.createContext("/api/pair") { exchange -> handlePair(exchange) }
            http.createContext("/api/status") { exchange -> handleStatus(exchange) }
            http.createContext("/api/command") { exchange -> handleCommand(exchange) }
            http.start()
            executor = pool
            server = http
            val allAddresses = reachableAddresses().map { it.hostAddress }
            val primary = getLocalIpAddress()
            _state.value = ConnectDesktopState(
                address = primary,
                alternateAddresses = allAddresses.filterNot { it == primary },
                port = PORT,
                pairingCode = code,
                pairedPhone = pairedPhone,
            )
            statusMonitor = Thread({
                while (server != null && !Thread.currentThread().isInterrupted) {
                    val connected = lastSeenAt > 0L && System.currentTimeMillis() - lastSeenAt < CLIENT_TIMEOUT_MS
                    if (_state.value.phoneConnected != connected) _state.value = _state.value.copy(phoneConnected = connected)
                    try {
                        Thread.sleep(1_000L)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                    }
                }
            }, "DSpot-Connect-Monitor").apply { isDaemon = true; start() }
        } catch (e: Exception) {
            pool.shutdownNow()
            _state.value = ConnectDesktopState(error = e.message ?: "Could not start local connection")
            Logger.e("DSpotConnect", "Could not start Connect server", e)
        }
    }

    @Synchronized
    fun newPairingCode() {
        if (server == null) return
        val code = newCode()
        pairingCode = code
        pairingExpiresAt = System.currentTimeMillis() + PAIRING_CODE_TTL_MS
        accessToken = null
        pairedPhone = null
        clearPersistedToken()
        lastSeenAt = 0L
        pairAttempts = 0
        _state.value = _state.value.copy(pairingCode = code, pairedPhone = null, phoneConnected = false, error = null)
    }

    @Synchronized
    fun stop() {
        server?.stop(0)
        server = null
        executor?.shutdownNow()
        executor = null
        statusMonitor?.interrupt()
        statusMonitor = null
        accessToken = null
        pairedPhone = null
        statusProvider = null
        commandHandler = null
        _state.value = ConnectDesktopState()
    }

    fun getLocalIpAddress(): String {
        val addrs = reachableAddresses()
        return addrs.firstOrNull { it.hostAddress.startsWith("192.168.") }?.hostAddress
            ?: addrs.firstOrNull { it.isPrivateAddress() }?.hostAddress
            ?: addrs.firstOrNull()?.hostAddress
            ?: "127.0.0.1"
    }

    private fun handlePair(exchange: HttpExchange) {
        if (exchange.requestMethod != "POST") return respond(exchange, 405, "")
        val request = runCatching {
            json.decodeFromString(ConnectPairRequest.serializer(), exchange.requestBody.bufferedReader().use { it.readText() })
        }.getOrNull() ?: return respond(exchange, 400, "")

        val cleanCode = request.code.trim()
        val valid =
            pairAttempts < MAX_PAIR_ATTEMPTS &&
                cleanCode.length == 6 && cleanCode.all(Char::isDigit) &&
                System.currentTimeMillis() < pairingExpiresAt &&
                MessageDigest.isEqual(pairingCode.toByteArray(), cleanCode.toByteArray())
        if (!valid) {
            pairAttempts++
            if (pairAttempts >= MAX_PAIR_ATTEMPTS) pairingExpiresAt = 0L
            return respond(exchange, 403, "")
        }

        val token = ByteArray(32).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        accessToken = token
        pairingCode = ""
        pairingExpiresAt = 0L
        pairedPhone = "D-Spot on Android"
        savePersistedToken(token, pairedPhone!!)
        lastSeenAt = System.currentTimeMillis()
        _state.value = _state.value.copy(pairingCode = "", pairedPhone = pairedPhone, phoneConnected = true)
        val body = json.encodeToString(
            ConnectPairResponse.serializer(),
            ConnectPairResponse(token = token, deviceName = localDeviceName()),
        )
        respond(exchange, 200, body)
    }

    private fun handleStatus(exchange: HttpExchange) {
        if (exchange.requestMethod != "GET") return respond(exchange, 405, "")
        if (!authorized(exchange)) return respond(exchange, 401, "")
        lastSeenAt = System.currentTimeMillis()
        _state.value = _state.value.copy(phoneConnected = true)
        val body = runCatching { json.encodeToString(ConnectStatus.serializer(), checkNotNull(statusProvider).invoke()) }
            .getOrElse { "{}" }
        respond(exchange, 200, body)
    }

    private fun handleCommand(exchange: HttpExchange) {
        if (exchange.requestMethod != "POST") return respond(exchange, 405, "")
        if (!authorized(exchange)) return respond(exchange, 401, "")
        lastSeenAt = System.currentTimeMillis()
        _state.value = _state.value.copy(phoneConnected = true)
        val command = runCatching {
            json.decodeFromString(ConnectRemoteCommand.serializer(), exchange.requestBody.bufferedReader().use { it.readText() })
        }.getOrNull() ?: return respond(exchange, 400, "")
        if (command.action !in ALLOWED_ACTIONS) return respond(exchange, 400, "")
        commandHandler?.invoke(command)
        respond(exchange, 200, "{\"ok\":true}")
    }

    private fun authorized(exchange: HttpExchange): Boolean {
        val expected = accessToken ?: return false
        val supplied = exchange.requestHeaders.getFirst("X-DSpot-Token") ?: return false
        return MessageDigest.isEqual(expected.toByteArray(), supplied.toByteArray())
    }

    private fun respond(exchange: HttpExchange, status: Int, body: String) {
        runCatching {
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.set("Content-Type", "application/json; charset=utf-8")
            exchange.responseHeaders.set("Cache-Control", "no-store")
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }.onFailure { Logger.w("DSpotConnect", "Request response failed: ${it.message}") }
    }

    private fun newCode(): String = (100000 + random.nextInt(900000)).toString()

    private fun reachableAddresses() =
        runCatching { NetworkInterface.getNetworkInterfaces()?.toList().orEmpty() }
            .getOrDefault(emptyList())
            .asSequence()
            .filter { runCatching { it.isUp && !it.isLoopback && !it.isVirtual }.getOrDefault(false) }
            .filterNot { nic ->
                val name = nic.name.lowercase()
                val display = nic.displayName.orEmpty().lowercase()
                VIRTUAL_NIC_PREFIXES.any { prefix -> name.startsWith(prefix) || display.contains(prefix) }
            }
            .flatMap { it.inetAddresses.asSequence().filterIsInstance<Inet4Address>() }
            .filterNot { it.isLoopbackAddress || it.isLinkLocalAddress }
            .distinctBy { it.hostAddress }
            .toList()

    private fun tokenFile(): java.io.File =
        java.io.File(System.getProperty("user.home"), ".dspot/connect_token")

    private fun loadPersistedToken() {
        runCatching {
            val file = tokenFile()
            if (file.exists()) {
                val saved = file.readText().trim()
                if (saved.length == 64 && saved.all { it in '0'..'9' || it in 'a'..'f' }) {
                    accessToken = saved
                    pairedPhone = "D-Spot on Android"
                }
            }
        }
    }

    private fun savePersistedToken(token: String, phone: String) {
        runCatching {
            val file = tokenFile()
            file.parentFile?.mkdirs()
            file.writeText(token)
        }
    }

    private fun clearPersistedToken() {
        runCatching { tokenFile().delete() }
    }

    private val VIRTUAL_NIC_PREFIXES = listOf(
        "docker", "br-", "veth", "virbr", "vboxnet", "vmnet", "podman", "cni",
        "vethernet", "wsl", "hyper-v", "tailscale", "wg", "tun", "tap", "zerotier", "hamachi"
    )

    private fun Inet4Address.isPrivateAddress(): Boolean =
        hostAddress.startsWith("10.") || hostAddress.startsWith("192.168.") ||
            hostAddress.matches(Regex("172\\.(1[6-9]|2[0-9]|3[01])\\..+"))

    private fun localDeviceName(): String = System.getenv("COMPUTERNAME")?.takeIf(String::isNotBlank) ?: "D-Spot Desktop"

    private const val PAIRING_CODE_TTL_MS = 10 * 60 * 1000L
    private const val CLIENT_TIMEOUT_MS = 6_000L
    private const val MAX_PAIR_ATTEMPTS = 8
    private val ALLOWED_ACTIONS = setOf("play_pause", "next", "previous", "seek", "volume", "play_track")
}
