package com.shuileme.app.lan

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import com.shuileme.app.protocol.DiscoveryBeacon
import com.shuileme.app.protocol.LanMessage
import com.shuileme.app.protocol.LanProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

class LanCoordinator(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sendMutex = Mutex()

    private val _peers = MutableStateFlow<List<DiscoveredPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredPeer>> = _peers

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    private val _incoming = MutableSharedFlow<LanMessage>(extraBufferCapacity = 64)
    val incoming: SharedFlow<LanMessage> = _incoming

    private val peerMap = ConcurrentHashMap<String, DiscoveredPeer>()

    @Volatile private var localDeviceId: String = ""
    @Volatile private var localNickname: String = "蕾"
    @Volatile private var partnerDeviceId: String = ""
    @Volatile private var partnerIp: String = ""

    private var multicastLock: WifiManager.MulticastLock? = null
    private var udpSocket: DatagramSocket? = null
    private var serverSocket: ServerSocket? = null
    private var sessionSocket: Socket? = null
    private var writer: BufferedWriter? = null
    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private var loops: Job? = null
    private var lastHeartbeatRx = 0L

    fun start(deviceId: String, nickname: String) {
        localDeviceId = deviceId
        localNickname = nickname
        if (loops?.isActive == true) return
        acquireMulticast()
        loops = scope.launch {
            launch { udpLoop() }
            launch { tcpServerLoop() }
            launch { beaconLoop() }
            launch { heartbeatLoop() }
            launch { stalePeerLoop() }
            launch { reconnectLoop() }
        }
        startNsd()
    }

    fun updateIdentity(deviceId: String, nickname: String) {
        localDeviceId = deviceId
        localNickname = nickname
    }

    fun updatePartner(deviceId: String, ip: String) {
        partnerDeviceId = deviceId
        if (ip.isNotBlank()) partnerIp = ip
    }

    fun connectManual(ip: String) {
        partnerIp = ip.trim()
        scope.launch { connectTo(partnerIp, LanProtocol.TCP_PORT) }
    }

    suspend fun send(message: LanMessage) {
        sendMutex.withLock {
            val out = writer ?: return
            withContext(Dispatchers.IO) {
                runCatching {
                    out.write(LanProtocol.encode(message))
                    out.newLine()
                    out.flush()
                }.onFailure {
                    Log.w(TAG, "send failed", it)
                    closeSession()
                }
            }
        }
    }

    fun shutdown() {
        loops?.cancel()
        stopNsd()
        closeSession()
        runCatching { serverSocket?.close() }
        runCatching { udpSocket?.close() }
        multicastLock?.release()
    }

    private fun acquireMulticast() {
        val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        multicastLock = wifi.createMulticastLock("shuileme-mdns").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private suspend fun udpLoop() {
        try {
            udpSocket = DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                soTimeout = 1_000
                bind(InetSocketAddress(LanProtocol.UDP_PORT))
            }
        } catch (t: Throwable) {
            Log.w(TAG, "udp bind failed", t)
            return
        }
        val buf = ByteArray(2048)
        while (scope.isActive) {
            try {
                val packet = DatagramPacket(buf, buf.size)
                udpSocket?.receive(packet) ?: break
                val raw = String(packet.data, 0, packet.length, StandardCharsets.UTF_8)
                val beacon = LanProtocol.decodeBeacon(raw) ?: continue
                if (beacon.deviceId == localDeviceId) continue
                val ip = packet.address.hostAddress ?: continue
                rememberPeer(beacon.deviceId, beacon.nickname, ip, beacon.tcpPort)
            } catch (_: Exception) {
                // timeout or closed
            }
        }
    }

    private suspend fun beaconLoop() {
        while (scope.isActive) {
            sendBeacon()
            delay(LanProtocol.BEACON_MS)
        }
    }

    private fun sendBeacon() {
        val socket = udpSocket ?: return
        val payload = LanProtocol.encodeBeacon(
            DiscoveryBeacon(deviceId = localDeviceId, nickname = localNickname),
        ).toByteArray(StandardCharsets.UTF_8)
        val targets = listOf("255.255.255.255")
        targets.forEach { host ->
            runCatching {
                val packet = DatagramPacket(
                    payload,
                    payload.size,
                    InetAddress.getByName(host),
                    LanProtocol.UDP_PORT,
                )
                socket.send(packet)
            }
        }
    }

    private suspend fun tcpServerLoop() {
        try {
            serverSocket = ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(LanProtocol.TCP_PORT))
            }
        } catch (t: Throwable) {
            Log.w(TAG, "tcp bind failed", t)
            return
        }
        while (scope.isActive) {
            try {
                val socket = serverSocket?.accept() ?: break
                scope.launch { handleIncoming(socket) }
            } catch (_: Exception) {
                delay(300)
            }
        }
    }

    private suspend fun handleIncoming(socket: Socket) {
        attachSession(socket, initiatedByLocal = false)
    }

    private suspend fun reconnectLoop() {
        while (scope.isActive) {
            val partner = partnerDeviceId
            val ip = partnerIp.ifBlank { peerMap[partner]?.ip.orEmpty() }
            if (partner.isNotBlank() && !_connected.value && ip.isNotBlank()) {
                val shouldDial = localDeviceId.isBlank() || LanProtocol.localIsClient(localDeviceId, partner)
                if (shouldDial) {
                    connectTo(ip, LanProtocol.TCP_PORT)
                }
            }
            delay(2_000)
        }
    }

    private suspend fun connectTo(ip: String, port: Int) {
        if (ip.isBlank() || _connected.value) return
        runCatching {
            val socket = Socket()
            socket.connect(InetSocketAddress(ip, port), 2_500)
            attachSession(socket, initiatedByLocal = true)
        }.onFailure {
            Log.d(TAG, "connect $ip failed: ${it.message}")
        }
    }

    private suspend fun attachSession(socket: Socket, initiatedByLocal: Boolean) {
        synchronized(this) {
            val current = sessionSocket
            if (current != null && current.isConnected && !current.isClosed) {
                if (!initiatedByLocal) {
                    runCatching { socket.close() }
                    return
                }
                closeSessionLocked()
            }
            sessionSocket = socket
            writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))
            _connected.value = true
            lastHeartbeatRx = System.currentTimeMillis()
            partnerIp = socket.inetAddress.hostAddress ?: partnerIp
        }
        send(LanMessage.Hello(localDeviceId, localNickname))
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
            while (scope.isActive && !socket.isClosed) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) continue
                val message = runCatching { LanProtocol.decode(line) }.getOrNull() ?: continue
                lastHeartbeatRx = System.currentTimeMillis()
                if (message is LanMessage.Hello) {
                    rememberPeer(
                        message.deviceId,
                        message.nickname,
                        socket.inetAddress.hostAddress.orEmpty(),
                        LanProtocol.TCP_PORT,
                    )
                    if (partnerDeviceId.isBlank() || partnerDeviceId == message.deviceId) {
                        partnerIp = socket.inetAddress.hostAddress ?: partnerIp
                    }
                }
                _incoming.emit(message)
            }
        } catch (t: Throwable) {
            Log.d(TAG, "session ended: ${t.message}")
        } finally {
            closeSession()
        }
    }

    private suspend fun heartbeatLoop() {
        while (scope.isActive) {
            if (_connected.value) {
                send(LanMessage.Heartbeat(System.currentTimeMillis(), localDeviceId))
                if (System.currentTimeMillis() - lastHeartbeatRx > 10_000L) {
                    closeSession()
                }
            }
            delay(LanProtocol.HEARTBEAT_MS)
        }
    }

    private suspend fun stalePeerLoop() {
        while (scope.isActive) {
            val now = System.currentTimeMillis()
            peerMap.entries.removeIf { now - it.value.lastSeenMs > 12_000L }
            _peers.value = peerMap.values.sortedBy { it.nickname }
            delay(2_000)
        }
    }

    private fun rememberPeer(deviceId: String, nickname: String, ip: String, port: Int) {
        if (deviceId.isBlank() || ip.isBlank()) return
        peerMap[deviceId] = DiscoveredPeer(deviceId, nickname, ip, port, System.currentTimeMillis())
        _peers.value = peerMap.values.sortedBy { it.nickname }
        if (deviceId == partnerDeviceId) {
            partnerIp = ip
        }
    }

    private fun closeSession() {
        synchronized(this) { closeSessionLocked() }
    }

    private fun closeSessionLocked() {
        runCatching { writer?.close() }
        runCatching { sessionSocket?.close() }
        writer = null
        sessionSocket = null
        _connected.value = false
    }

    private fun startNsd() {
        val nsd = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
        nsdManager = nsd
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "shuileme-${localDeviceId.take(8)}"
            serviceType = LanProtocol.NSD_TYPE
            port = LanProtocol.TCP_PORT
        }
        registrationListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        runCatching { nsd.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener) }

        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType != LanProtocol.NSD_TYPE &&
                    !serviceInfo.serviceType.contains("shuileme")
                ) {
                    return
                }
                nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        val host = resolved.host?.hostAddress ?: return
                        val name = resolved.serviceName ?: return
                        val idGuess = peerMap.values.firstOrNull { it.ip == host }?.deviceId
                            ?: name.removePrefix("shuileme-")
                        rememberPeer(idGuess, peerMap[idGuess]?.nickname ?: "米", host, resolved.port)
                    }
                })
            }
        }
        runCatching {
            nsd.discoverServices(LanProtocol.NSD_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        }
    }

    private fun stopNsd() {
        val nsd = nsdManager ?: return
        runCatching { discoveryListener?.let { nsd.stopServiceDiscovery(it) } }
        runCatching { registrationListener?.let { nsd.unregisterService(it) } }
    }

    companion object {
        private const val TAG = "ShuilemeLan"
    }
}
