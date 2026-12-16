package com.satya.rajarani.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import com.satya.rajarani.core.Bi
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
import java.util.concurrent.Executors

/**
 * Local multiplayer over Wi-Fi or a phone hotspot. Messages are one JSON object
 * per line over TCP. All callbacks are delivered on the main thread.
 */
object Lan {
    const val PORT = 52345
    const val SERVICE_TYPE = "_rajarani._tcp."
    const val VERSION = 1

    fun localIps(): List<String> = try {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { !it.isLoopbackAddress }
            .map { it.hostAddress ?: "" }
            .filter { it.isNotEmpty() }
            .sortedBy { if (it.startsWith("192.168.")) 0 else 1 }
    } catch (_: Exception) {
        emptyList()
    }
}

/** One TCP connection, used by both sides. */
class Peer(
    private val socket: Socket,
    private val main: Handler,
    private val onMessage: (Peer, JSONObject) -> Unit,
    private val onClosed: (Peer) -> Unit,
): Link {
    private val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
    private val sendQueue = Executors.newSingleThreadExecutor()
    @Volatile private var closed = false
    override var tag: Int = -1

    fun start() {
        Thread({
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                while (!closed) {
                    val line = reader.readLine() ?: break
                    val msg = try { JSONObject(line) } catch (_: Exception) { continue }
                    main.post { if (!closed) onMessage(this, msg) }
                }
            } catch (_: Exception) {
            }
            main.post { closeInternal(notify = true) }
        }, "rr-peer").start()
    }

    override fun send(msg: JSONObject) {
        if (closed) return
        val line = msg.toString()
        sendQueue.execute {
            try {
                writer.write(line)
                writer.write("\n")
                writer.flush()
            } catch (_: Exception) {
                main.post { closeInternal(notify = true) }
            }
        }
    }

    override fun close() = closeInternal(notify = false)

    private fun closeInternal(notify: Boolean) {
        if (closed) return
        closed = true
        sendQueue.execute { try { socket.close() } catch (_: Exception) {} }
        sendQueue.shutdown()
        if (notify) onClosed(this)
    }
}

class LanServer(
    private val onConnect: (Peer) -> Unit,
    private val onMessage: (Peer, JSONObject) -> Unit,
    private val onClosed: (Peer) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private var server: ServerSocket? = null
    private val peers = mutableListOf<Peer>()

    /** Opens the listening socket; returns the port or throws. */
    fun start(): Int {
        val s = ServerSocket()
        s.reuseAddress = true
        try {
            s.bind(InetSocketAddress(Lan.PORT))
        } catch (_: Exception) {
            s.bind(InetSocketAddress(0))
        }
        server = s
        Thread({
            while (!s.isClosed) {
                try {
                    val sock = s.accept()
                    sock.tcpNoDelay = true
                    main.post {
                        val p = Peer(sock, main, onMessage) { peer ->
                            peers.remove(peer)
                            onClosed(peer)
                        }
                        peers.add(p)
                        p.start()
                        onConnect(p)
                    }
                } catch (_: Exception) {
                    break
                }
            }
        }, "rr-accept").start()
        return s.localPort
    }

    fun peers(): List<Peer> = peers.toList()

    fun stopAccepting() {
        try { server?.close() } catch (_: Exception) {}
    }

    fun close() {
        stopAccepting()
        peers.toList().forEach { it.close() }
        peers.clear()
    }
}

class LanClient(
    private val onConnected: () -> Unit,
    private val onFailed: (String) -> Unit,
    private val onMessage: (JSONObject) -> Unit,
    private val onClosed: () -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private var peer: Peer? = null
    @Volatile private var cancelled = false

    fun connect(host: String, port: Int) {
        Thread({
            try {
                val sock = Socket()
                sock.connect(InetSocketAddress(host, port), 6000)
                sock.tcpNoDelay = true
                main.post {
                    if (cancelled) {
                        try { sock.close() } catch (_: Exception) {}
                        return@post
                    }
                    val p = Peer(sock, main, { _, m -> onMessage(m) }) { onClosed() }
                    peer = p
                    p.start()
                    onConnected()
                }
            } catch (e: Exception) {
                main.post { if (!cancelled) onFailed(e.message ?: "connection failed") }
            }
        }, "rr-connect").start()
    }

    fun send(msg: JSONObject) = peer?.send(msg)

    fun close() {
        cancelled = true
        peer?.close()
        peer = null
    }
}

/** Advertises a hosted room and finds rooms on the same network. */
class RoomFinder(context: Context) {
    data class Room(val name: String, val host: String, val port: Int)

    private val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val main = Handler(Looper.getMainLooper())
    private var regListener: NsdManager.RegistrationListener? = null
    private var discListener: NsdManager.DiscoveryListener? = null
    private val resolveQueue = ArrayDeque<NsdServiceInfo>()
    private var resolving = false

    fun advertise(roomName: String, port: Int) {
        val info = NsdServiceInfo().apply {
            serviceName = roomName
            serviceType = Lan.SERVICE_TYPE
            this.port = port
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) {}
            override fun onRegistrationFailed(i: NsdServiceInfo, e: Int) {}
            override fun onServiceUnregistered(i: NsdServiceInfo) {}
            override fun onUnregistrationFailed(i: NsdServiceInfo, e: Int) {}
        }
        try {
            nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, l)
            regListener = l
        } catch (_: Exception) {
        }
    }

    fun discover(onFound: (Room) -> Unit, onLost: (String) -> Unit) {
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, e: Int) {}
            override fun onStopDiscoveryFailed(t: String, e: Int) {}
            override fun onServiceFound(info: NsdServiceInfo) {
                main.post {
                    resolveQueue.add(info)
                    resolveNext(onFound)
                }
            }
            override fun onServiceLost(info: NsdServiceInfo) {
                main.post { onLost(info.serviceName) }
            }
        }
        try {
            nsd.discoverServices(Lan.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, l)
            discListener = l
        } catch (_: Exception) {
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveNext(onFound: (Room) -> Unit) {
        if (resolving) return
        val info = resolveQueue.removeFirstOrNull() ?: return
        resolving = true
        try {
            nsd.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(i: NsdServiceInfo, e: Int) {
                    main.post { resolving = false; resolveNext(onFound) }
                }

                override fun onServiceResolved(i: NsdServiceInfo) {
                    val host = i.host?.hostAddress
                    main.post {
                        resolving = false
                        if (host != null) onFound(Room(i.serviceName, host, i.port))
                        resolveNext(onFound)
                    }
                }
            })
        } catch (_: Exception) {
            resolving = false
        }
    }

    fun stop() {
        regListener?.let { try { nsd.unregisterService(it) } catch (_: Exception) {} }
        discListener?.let { try { nsd.stopServiceDiscovery(it) } catch (_: Exception) {} }
        regListener = null
        discListener = null
    }
}

/** Hosting on the same Wi-Fi / hotspot: TCP server plus network discovery. */
class LanHost(context: Context, private val events: HostEvents) : HostTransport {
    private val finder = RoomFinder(context)
    private val server = LanServer(events::onConnect, events::onMessage, events::onClosed)

    override val address: String
        get() = Lan.localIps().joinToString("\n")

    override fun open(roomName: String, done: (Bi?) -> Unit) {
        try {
            val port = server.start()
            finder.advertise(roomName, port)
            done(null)
        } catch (_: Exception) {
            done(Bi("Could not open a room. Check Wi-Fi or hotspot.", "रूम नहीं खुल सका। Wi-Fi या हॉटस्पॉट जाँचें।"))
        }
    }

    override fun stopAccepting() {
        server.stopAccepting()
        finder.stop()
    }

    override fun close() {
        finder.stop()
        server.close()
    }
}

/** Joining a host on the same Wi-Fi / hotspot by its IP address ("ip" or "ip:port"). */
class LanJoin(address: String, defaultPort: Int, events: ClientEvents) : ClientTransport {
    private val onePort = address.count { it == ':' } == 1 // IPv6 addresses have many colons
    private val host = if (onePort) address.substringBefore(':') else address
    private val port = (if (onePort) address.substringAfter(':').toIntOrNull() else null) ?: defaultPort
    private val client = LanClient(
        events::onConnected,
        { why -> events.onFailed(Bi("Could not connect: $why", "कनेक्ट नहीं हो सका")) },
        events::onMessage,
        events::onClosed,
    )

    override fun connect() = client.connect(host, port)
    override fun send(msg: JSONObject) { client.send(msg) }
    override fun close() = client.close()
}
