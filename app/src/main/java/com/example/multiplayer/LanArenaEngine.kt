package com.example.multiplayer

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList

data class LanPlayerStatus(
    val id: String,
    val name: String,
    val isHost: Boolean = false,
    val points: Int = 0,
    val correctCount: Int = 0,
    val answeredCount: Int = 0,
    val finished: Boolean = false
)

data class DiscoveredLanRoom(
    val serviceName: String,
    val hostIp: String,
    val port: Int,
    val pin: String,
    val hostName: String,
    val course: String,
    val modeLabel: String
)

data class LanMatchConfig(
    val seed: Long,
    val course: String,
    val questionCount: Int,
    val secondsPerQuestion: Int,
    val isGroupMode: Boolean
)

/**
 * 100% Zero-Kobo local Wi-Fi / Mobile Hotspot LAN Multiplayer Engine.
 * Uses standard TCP sockets + Android NsdManager auto-discovery.
 * Works on hostel/campus Wi-Fi or one student's offline Mobile Hotspot with zero hosting fees.
 */
class LanArenaEngine(private val context: Context) {

    companion object {
        private const val TAG = "LanArenaEngine"
        private const val SERVICE_TYPE = "_legalrecall._tcp."
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nsdManager: NsdManager? = context.getSystemService(Context.NSD_SERVICE) as? NsdManager

    private var serverSocket: ServerSocket? = null
    private val clientWriters = CopyOnWriteArrayList<ClientConnection>()
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val _discoveredRooms = MutableStateFlow<List<DiscoveredLanRoom>>(emptyList())
    val discoveredRooms: StateFlow<List<DiscoveredLanRoom>> = _discoveredRooms

    private val _players = MutableStateFlow<List<LanPlayerStatus>>(emptyList())
    val players: StateFlow<List<LanPlayerStatus>> = _players

    private val _connectionError = MutableStateFlow<String?>(null)
    val connectionError: StateFlow<String?> = _connectionError

    private val _roomJoinCode = MutableStateFlow("")
    val roomJoinCode: StateFlow<String> = _roomJoinCode

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected

    private val _incomingMatchStart = MutableStateFlow<LanMatchConfig?>(null)
    val incomingMatchStart: StateFlow<LanMatchConfig?> = _incomingMatchStart

    private var activePin: String = ""
    private var maxRoomPlayers: Int = 2
    private var localPlayerId: String = ""

    private data class ClientConnection(
        val playerId: String,
        val socket: Socket,
        val writer: BufferedWriter
    )

    fun startDiscovery() {
        stopDiscovery()
        _discoveredRooms.value = emptyList()
        val manager = nsdManager ?: return

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType.contains("legalrecall")) {
                    try {
                        @Suppress("DEPRECATION")
                        manager.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                            override fun onServiceResolved(resolved: NsdServiceInfo) {
                                @Suppress("DEPRECATION")
                                val hostAddr = resolved.host?.hostAddress ?: return
                                val port = resolved.port
                                val parts = resolved.serviceName.split("_")
                                val pin = parts.getOrNull(1) ?: ""
                                val course = parts.getOrNull(2) ?: "all"
                                val mode = parts.getOrNull(3) ?: "DUEL"
                                val hostName = parts.getOrNull(4) ?: "Host"
                                val room = DiscoveredLanRoom(
                                    serviceName = resolved.serviceName,
                                    hostIp = hostAddr,
                                    port = port,
                                    pin = pin,
                                    hostName = hostName,
                                    course = course,
                                    modeLabel = mode
                                )
                                val current = _discoveredRooms.value.filterNot {
                                    it.hostIp == room.hostIp && it.port == room.port
                                }
                                _discoveredRooms.value = current + room
                            }
                        })
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed resolving NSD service", e)
                    }
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                _discoveredRooms.value = _discoveredRooms.value.filterNot {
                    it.serviceName == service.serviceName
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.w(TAG, "NSD startDiscoveryFailed: $errorCode")
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }

        discoveryListener = listener
        try {
            manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            Log.w(TAG, "Could not start NSD discovery", e)
        }
    }

    fun stopDiscovery() {
        val manager = nsdManager ?: return
        discoveryListener?.let {
            try {
                manager.stopServiceDiscovery(it)
            } catch (_: Exception) {}
        }
        discoveryListener = null
    }

    fun startHostRoom(
        hostName: String,
        course: String,
        isGroupMode: Boolean
    ) {
        shutdownSession()
        _connectionError.value = null
        _incomingMatchStart.value = null
        maxRoomPlayers = if (isGroupMode) 8 else 2
        activePin = (1000..9999).random().toString()
        localPlayerId = "host_${System.currentTimeMillis() % 10000}"

        scope.launch {
            try {
                val server = ServerSocket(0)
                serverSocket = server
                val port = server.localPort
                val localIp = resolveLocalIpv4Address() ?: "127.0.0.1"
                val joinCode = "$localIp:$port#$activePin"

                _roomJoinCode.value = joinCode
                _players.value = listOf(
                    LanPlayerStatus(id = localPlayerId, name = hostName.ifBlank { "Host" }, isHost = true)
                )
                _isConnected.value = true

                registerNsdService(
                    pin = activePin,
                    course = course,
                    mode = if (isGroupMode) "GROUP" else "DUEL",
                    hostName = hostName,
                    port = port
                )

                while (!server.isClosed) {
                    val socket = try {
                        server.accept()
                    } catch (_: Exception) {
                        break
                    }
                    launch { handleIncomingClient(socket) }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Host server error", e)
                _connectionError.value = "Could not open local Wi-Fi room: ${e.localizedMessage ?: "Check Wi-Fi/Hotspot"}"
                _isConnected.value = false
            }
        }
    }

    private fun registerNsdService(pin: String, course: String, mode: String, hostName: String, port: Int) {
        val manager = nsdManager ?: return
        val safeHost = hostName.replace(Regex("[^A-Za-z0-9]"), "").take(10).ifBlank { "Host" }
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "LR_${pin}_${course}_${mode}_$safeHost"
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                Log.w(TAG, "NSD registration failed ($errorCode); manual Join Code still works.")
            }
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
        }
        registrationListener = listener
        try {
            manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            Log.w(TAG, "NSD registerService threw", e)
        }
    }

    private suspend fun handleIncomingClient(socket: Socket) {
        var joinedPlayerId: String? = null
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))

            while (!socket.isClosed) {
                val line = reader.readLine() ?: break
                val msg = JSONObject(line)
                when (msg.optString("type")) {
                    "JOIN" -> {
                        val pin = msg.optString("pin")
                        val playerName = msg.optString("name", "Advocate").take(16).ifBlank { "Advocate" }
                        if (pin != activePin) {
                            sendJson(writer, JSONObject().put("type", "ERROR").put("message", "Incorrect Room PIN"))
                            socket.close()
                            return
                        }
                        if (_players.value.size >= maxRoomPlayers) {
                            sendJson(writer, JSONObject().put("type", "ERROR").put("message", "Room is full ($maxRoomPlayers players max)"))
                            socket.close()
                            return
                        }
                        val pid = "p_${System.currentTimeMillis() % 100000}_${(10..99).random()}"
                        joinedPlayerId = pid
                        clientWriters.add(ClientConnection(pid, socket, writer))
                        _players.value = _players.value + LanPlayerStatus(id = pid, name = playerName, isHost = false)
                        sendJson(writer, JSONObject().put("type", "JOINED").put("playerId", pid))
                        broadcastPlayersState()
                    }
                    "PROGRESS" -> {
                        val pid = joinedPlayerId ?: continue
                        val points = msg.optInt("points", 0)
                        val correct = msg.optInt("correct", 0)
                        val answered = msg.optInt("answered", 0)
                        val finished = msg.optBoolean("finished", false)
                        updatePlayerScoreInternal(pid, points, correct, answered, finished)
                        broadcastPlayersState()
                    }
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Client disconnected: ${e.message}")
        } finally {
            joinedPlayerId?.let { pid ->
                clientWriters.removeAll { it.playerId == pid }
                _players.value = _players.value.filterNot { it.id == pid }
                broadcastPlayersState()
            }
            try { socket.close() } catch (_: Exception) {}
        }
    }

    fun hostBroadcastMatchStart(config: LanMatchConfig) {
        scope.launch {
            val payload = JSONObject()
                .put("type", "START")
                .put("seed", config.seed)
                .put("course", config.course)
                .put("questionCount", config.questionCount)
                .put("secondsPerQuestion", config.secondsPerQuestion)
                .put("isGroupMode", config.isGroupMode)
            broadcastJson(payload)
        }
    }

    fun joinRoomByCode(joinCode: String, playerName: String) {
        val cleaned = joinCode.trim()
        val hashParts = cleaned.split("#")
        if (hashParts.size != 2) {
            _connectionError.value = "Invalid Room Code. Expected format like 192.168.43.1:50123#4821"
            return
        }
        val ipPort = hashParts[0].split(":")
        val ip = ipPort.getOrNull(0)?.trim().orEmpty()
        val port = ipPort.getOrNull(1)?.trim()?.toIntOrNull()
        val pin = hashParts[1].trim()

        if (ip.isBlank() || port == null || pin.length < 4) {
            _connectionError.value = "Invalid Room Code. Check IP, Port, and 4-digit PIN."
            return
        }
        joinRoom(ip, port, pin, playerName)
    }

    fun joinRoom(hostIp: String, port: Int, pin: String, playerName: String) {
        shutdownSession()
        _connectionError.value = null
        _incomingMatchStart.value = null

        scope.launch {
            try {
                val socket = Socket()
                socket.connect(InetSocketAddress(hostIp, port), 5000)
                clientSocket = socket
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))
                clientWriter = writer

                sendJson(
                    writer,
                    JSONObject()
                        .put("type", "JOIN")
                        .put("pin", pin)
                        .put("name", playerName.ifBlank { "Advocate" })
                )

                while (!socket.isClosed) {
                    val line = reader.readLine() ?: break
                    val msg = JSONObject(line)
                    when (msg.optString("type")) {
                        "ERROR" -> {
                            _connectionError.value = msg.optString("message", "Connection rejected")
                            _isConnected.value = false
                            break
                        }
                        "JOINED" -> {
                            localPlayerId = msg.optString("playerId")
                            _isConnected.value = true
                            _roomJoinCode.value = "$hostIp:$port#$pin"
                        }
                        "PLAYERS" -> {
                            val arr = msg.optJSONArray("list") ?: JSONArray()
                            val parsed = mutableListOf<LanPlayerStatus>()
                            for (i in 0 until arr.length()) {
                                val obj = arr.getJSONObject(i)
                                parsed.add(
                                    LanPlayerStatus(
                                        id = obj.optString("id"),
                                        name = obj.optString("name"),
                                        isHost = obj.optBoolean("isHost"),
                                        points = obj.optInt("points"),
                                        correctCount = obj.optInt("correct"),
                                        answeredCount = obj.optInt("answered"),
                                        finished = obj.optBoolean("finished")
                                    )
                                )
                            }
                            _players.value = parsed.sortedByDescending { it.points }
                        }
                        "START" -> {
                            _incomingMatchStart.value = LanMatchConfig(
                                seed = msg.optLong("seed"),
                                course = msg.optString("course", "all"),
                                questionCount = msg.optInt("questionCount", 10),
                                secondsPerQuestion = msg.optInt("secondsPerQuestion", 30),
                                isGroupMode = msg.optBoolean("isGroupMode", false)
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Client socket closed or failed: ${e.message}")
                if (!_isConnected.value) {
                    _connectionError.value = "Could not connect to $hostIp:$port. Make sure both phones are on the same Wi-Fi or Hotspot."
                }
                _isConnected.value = false
            }
        }
    }

    fun reportLocalProgress(points: Int, correct: Int, answered: Int, finished: Boolean, isHost: Boolean) {
        if (isHost) {
            updatePlayerScoreInternal(localPlayerId, points, correct, answered, finished)
            scope.launch { broadcastPlayersState() }
        } else {
            scope.launch {
                clientWriter?.let { writer ->
                    sendJson(
                        writer,
                        JSONObject()
                            .put("type", "PROGRESS")
                            .put("points", points)
                            .put("correct", correct)
                            .put("answered", answered)
                            .put("finished", finished)
                    )
                }
            }
        }
    }

    private fun updatePlayerScoreInternal(pid: String, points: Int, correct: Int, answered: Int, finished: Boolean) {
        _players.value = _players.value.map { player ->
            if (player.id == pid) {
                player.copy(points = points, correctCount = correct, answeredCount = answered, finished = finished)
            } else {
                player
            }
        }.sortedByDescending { it.points }
    }

    private fun broadcastPlayersState() {
        val arr = JSONArray()
        _players.value.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("isHost", p.isHost)
                    .put("points", p.points)
                    .put("correct", p.correctCount)
                    .put("answered", p.answeredCount)
                    .put("finished", p.finished)
            )
        }
        broadcastJson(JSONObject().put("type", "PLAYERS").put("list", arr))
    }

    private fun broadcastJson(json: JSONObject) {
        val line = json.toString() + "\n"
        clientWriters.forEach { conn ->
            try {
                synchronized(conn.writer) {
                    conn.writer.write(line)
                    conn.writer.flush()
                }
            } catch (_: Exception) {}
        }
    }

    private fun sendJson(writer: BufferedWriter, json: JSONObject) {
        synchronized(writer) {
            writer.write(json.toString() + "\n")
            writer.flush()
        }
    }

    fun clearError() {
        _connectionError.value = null
    }

    fun consumeIncomingMatchStart() {
        _incomingMatchStart.value = null
    }

    fun shutdownSession() {
        registrationListener?.let { listener ->
            try { nsdManager?.unregisterService(listener) } catch (_: Exception) {}
        }
        registrationListener = null

        clientWriters.forEach {
            try { it.socket.close() } catch (_: Exception) {}
        }
        clientWriters.clear()

        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null

        try { clientSocket?.close() } catch (_: Exception) {}
        clientSocket = null
        clientWriter = null

        _isConnected.value = false
        _players.value = emptyList()
        _roomJoinCode.value = ""
        _incomingMatchStart.value = null
    }

    fun destroy() {
        stopDiscovery()
        shutdownSession()
        scope.cancel()
    }

    private fun resolveLocalIpv4Address(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces().toList()
            val candidates = interfaces
                .filter { !it.isLoopback && it.isUp }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .mapNotNull { it.hostAddress }
                .filterNot { it.startsWith("127.") }

            candidates.firstOrNull { it.startsWith("192.168.") }
                ?: candidates.firstOrNull { it.startsWith("10.") }
                ?: candidates.firstOrNull()
        } catch (_: Exception) {
            null
        }
    }
}
