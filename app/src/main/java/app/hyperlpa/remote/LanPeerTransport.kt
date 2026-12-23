package app.hyperlpa.remote

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@Serializable
private data class LanFrame(
    val type: String,
    val message: DeviceEnvelope? = null,
    val id: String? = null,
)

/**
 * Optional direct-LAN fast path for already-approved paired devices on the same private Wi-Fi/LAN.
 *
 * Security model: every frame carries the exact same end-to-end encrypted, AAD-authenticated
 * [DeviceEnvelope] used over the relay. Unauthenticated traffic is rejected by [DeviceCrypto.decrypt]
 * inside [onEnvelope]. Only private RFC1918 IPv4 endpoints are advertised or dialed. If a peer is
 * unreachable on LAN (e.g. cellular or AP isolation), [send] fails fast and enters a short cooldown
 * so callers immediately use the relay with zero recurring overhead.
 */
internal class LanPeerTransport(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onEnvelope: (DeviceEnvelope) -> Unit,
) {
    private class PeerChannel(
        val endpoint: String,
        val socket: Socket,
        val output: DataOutputStream,
        val readerJob: Job,
        val pendingAcks: ConcurrentHashMap<String, CompletableDeferred<Boolean>>,
        val sendMutex: Mutex = Mutex(),
    ) {
        @Volatile var closed = false
        fun close() {
            if (closed) return
            closed = true
            readerJob.cancel()
            pendingAcks.values.forEach { it.complete(false) }
            pendingAcks.clear()
            runCatching { socket.close() }
        }
    }

    private val lifecycleLock = Any()
    @Volatile private var started = false
    @Volatile private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val activeInbound = AtomicInteger(0)
    private val peerEndpoints = ConcurrentHashMap<String, List<String>>()
    private val peerCooldownUntil = ConcurrentHashMap<String, Long>()
    private val peerChannels = ConcurrentHashMap<String, PeerChannel>()
    private val connectLocks = ConcurrentHashMap<String, Mutex>()

    private fun hasLocalNetworkPermission(): Boolean =
        Build.VERSION.SDK_INT < 37 ||
            ContextCompat.checkSelfPermission(context, LocalNetworkPermission) == PackageManager.PERMISSION_GRANTED

    fun start() = synchronized(lifecycleLock) {
        started = true
        ensureServerStartedLocked()
    }

    private fun ensureServerStartedLocked() {
        if (!started || serverSocket != null || !hasLocalNetworkPermission()) return
        val server = runCatching { ServerSocket(0) }.getOrNull() ?: return
        serverSocket = server
        acceptJob = scope.launch(Dispatchers.IO) {
            while (isActive && !server.isClosed) {
                val client = try {
                    server.accept()
                } catch (_: Exception) {
                    if (server.isClosed) break else continue
                }
                if (activeInbound.incrementAndGet() > MaxInboundSockets) {
                    activeInbound.decrementAndGet()
                    runCatching { client.close() }
                    continue
                }
                launch(Dispatchers.IO) { handleInbound(client) }
            }
        }
    }

    fun stop() {
        val server = synchronized(lifecycleLock) {
            started = false
            acceptJob?.cancel()
            acceptJob = null
            serverSocket.also { serverSocket = null }
        }
        runCatching { server?.close() }
        peerChannels.values.toList().forEach { it.close() }
        peerChannels.clear()
        peerCooldownUntil.clear()
    }

    fun removePeer(peerId: String) {
        peerEndpoints.remove(peerId)
        peerCooldownUntil.remove(peerId)
        peerChannels.remove(peerId)?.close()
        connectLocks.remove(peerId)
    }

    fun updatePeerEndpoints(peerId: String, rawEndpoints: List<String>) {
        val valid = sanitizeEndpoints(rawEndpoints)
        if (valid.isEmpty()) return
        val previous = peerEndpoints.put(peerId, valid)
        if (previous != valid) {
            peerCooldownUntil.remove(peerId)
            val existing = peerChannels[peerId]
            if (existing != null && existing.endpoint !in valid) {
                peerChannels.remove(peerId, existing)
                existing.close()
            }
        }
    }

    /** Returns up to 4 local private IPv4 `host:port` endpoints for this phone's listener. */
    fun advertisedEndpoints(): List<String> {
        if (!hasLocalNetworkPermission()) return emptyList()
        if (started && serverSocket == null) synchronized(lifecycleLock) { ensureServerStartedLocked() }
        val port = serverSocket?.takeIf { !it.isClosed }?.localPort?.takeIf { it in 1024..65535 } ?: return emptyList()
        return runCatching {
            val preferred = mutableListOf<String>()
            val fallback = mutableListOf<String>()
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isPointToPoint) continue
                val name = iface.name.orEmpty().lowercase()
                if (name.startsWith("tun") || name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("dummy")) continue
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (addr is Inet4Address && addr.isSiteLocalAddress && !addr.isLoopbackAddress) {
                        val endpoint = "${addr.hostAddress}:$port"
                        if (name.startsWith("wlan") || name.startsWith("eth") || name.startsWith("swlan")) {
                            preferred += endpoint
                        } else {
                            fallback += endpoint
                        }
                    }
                }
            }
            (preferred + fallback).distinct().take(MaxEndpointsPerPeer)
        }.getOrDefault(emptyList())
    }

    fun canTryLan(peerId: String): Boolean {
        if (!hasLocalNetworkPermission()) return false
        val endpoints = peerEndpoints[peerId]
        if (endpoints.isNullOrEmpty()) return false
        return (peerCooldownUntil[peerId] ?: 0L) <= System.currentTimeMillis()
    }

    /**
     * Attempts to deliver [envelope] directly over LAN and awaits a peer-level TCP ACK.
     * Returns `true` only when the peer's LAN listener received the frame and acknowledged it.
     */
    suspend fun send(peerId: String, envelope: DeviceEnvelope): Boolean {
        val endpoints = peerEndpoints[peerId]?.takeIf { it.isNotEmpty() } ?: return false
        val now = System.currentTimeMillis()
        if ((peerCooldownUntil[peerId] ?: 0L) > now) return false
        val channel = getOrConnect(peerId, endpoints) ?: return false
        return try {
            val ack = CompletableDeferred<Boolean>()
            channel.pendingAcks[envelope.id] = ack
            val payload = DeviceJson.encodeToString(LanFrame.serializer(), LanFrame("env", message = envelope))
                .toByteArray(Charsets.UTF_8)
            withContext(Dispatchers.IO) {
                channel.sendMutex.withLock {
                    if (channel.closed) throw IllegalStateException("LAN channel closed")
                    writeFrame(channel.output, payload)
                }
            }
            val confirmed = withTimeoutOrNull(AckTimeoutMillis) { ack.await() } == true
            if (!confirmed) {
                channel.pendingAcks.remove(envelope.id)
                dropChannel(peerId, channel)
                peerCooldownUntil[peerId] = System.currentTimeMillis() + FailureCooldownMillis
            }
            confirmed
        } catch (error: CancellationException) {
            channel.pendingAcks.remove(envelope.id)
            throw error
        } catch (_: Exception) {
            channel.pendingAcks.remove(envelope.id)
            dropChannel(peerId, channel)
            peerCooldownUntil[peerId] = System.currentTimeMillis() + FailureCooldownMillis
            false
        }
    }

    private suspend fun getOrConnect(peerId: String, endpoints: List<String>): PeerChannel? {
        peerChannels[peerId]?.takeIf { !it.closed && !it.socket.isClosed }?.let { return it }
        val lock = connectLocks.computeIfAbsent(peerId) { Mutex() }
        return lock.withLock {
            peerChannels[peerId]?.takeIf { !it.closed && !it.socket.isClosed }?.let { return@withLock it }
            if ((peerCooldownUntil[peerId] ?: 0L) > System.currentTimeMillis()) return@withLock null
            val connected = withContext(Dispatchers.IO) {
                var result: PeerChannel? = null
                for (endpoint in endpoints) {
                    val parsed = parseEndpoint(endpoint) ?: continue
                    val socket = Socket()
                    try {
                        socket.tcpNoDelay = true
                        socket.soTimeout = SocketIdleTimeoutMillis
                        socket.connect(InetSocketAddress(parsed.first, parsed.second), ConnectTimeoutMillis)
                        val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
                        val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
                        val pendingAcks = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
                        lateinit var channel: PeerChannel
                        val reader = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
                            try {
                                while (isActive && !socket.isClosed) {
                                    val bytes = readFrame(input) ?: break
                                    val frame = runCatching {
                                        DeviceJson.decodeFromString(LanFrame.serializer(), String(bytes, Charsets.UTF_8))
                                    }.getOrNull() ?: break
                                    if (frame.type == "ack" && !frame.id.isNullOrBlank()) {
                                        pendingAcks.remove(frame.id)?.complete(true)
                                    }
                                }
                            } catch (_: Exception) {
                            } finally {
                                dropChannel(peerId, channel)
                            }
                        }
                        channel = PeerChannel(endpoint, socket, output, reader, pendingAcks)
                        reader.start()
                        result = channel
                        break
                    } catch (_: Exception) {
                        runCatching { socket.close() }
                    }
                }
                result
            }
            if (connected != null) {
                peerChannels[peerId] = connected
                peerCooldownUntil.remove(peerId)
            } else {
                peerCooldownUntil[peerId] = System.currentTimeMillis() + FailureCooldownMillis
            }
            connected
        }
    }

    private fun dropChannel(peerId: String, channel: PeerChannel) {
        peerChannels.remove(peerId, channel)
        channel.close()
    }

    private fun handleInbound(socket: Socket) {
        try {
            socket.tcpNoDelay = true
            socket.soTimeout = SocketIdleTimeoutMillis
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
            while (!socket.isClosed) {
                val bytes = readFrame(input) ?: break
                val frame = runCatching {
                    DeviceJson.decodeFromString(LanFrame.serializer(), String(bytes, Charsets.UTF_8))
                }.getOrNull() ?: break
                if (frame.type != "env") break
                val envelope = frame.message ?: break
                val ackBytes = DeviceJson.encodeToString(LanFrame.serializer(), LanFrame("ack", id = envelope.id))
                    .toByteArray(Charsets.UTF_8)
                writeFrame(output, ackBytes)
                onEnvelope(envelope)
            }
        } catch (_: Exception) {
        } finally {
            activeInbound.decrementAndGet()
            runCatching { socket.close() }
        }
    }

    private fun writeFrame(output: DataOutputStream, bytes: ByteArray) {
        require(bytes.isNotEmpty() && bytes.size <= DeviceFrameLimit)
        output.writeInt(bytes.size)
        output.write(bytes)
        output.flush()
    }

    private fun readFrame(input: DataInputStream): ByteArray? {
        val length = try {
            input.readInt()
        } catch (_: java.io.EOFException) {
            return null
        }
        if (length <= 0 || length > DeviceFrameLimit) return null
        val bytes = ByteArray(length)
        input.readFully(bytes)
        return bytes
    }

    companion object {
        internal const val LocalNetworkPermission = "android.permission.ACCESS_LOCAL_NETWORK"
        private const val MaxEndpointsPerPeer = 4
        private const val MaxInboundSockets = 16
        private const val ConnectTimeoutMillis = 200
        private const val AckTimeoutMillis = 300L
        private const val SocketIdleTimeoutMillis = 60_000
        private const val FailureCooldownMillis = 30_000L

        internal fun sanitizeEndpoints(raw: List<String>): List<String> =
            raw.asSequence()
                .map { it.trim() }
                .filter { parseEndpoint(it) != null }
                .distinct()
                .take(MaxEndpointsPerPeer)
                .toList()

        internal fun parseEndpoint(value: String): Pair<InetAddress, Int>? {
            val colon = value.lastIndexOf(':')
            if (colon <= 0 || colon >= value.lastIndex) return null
            val host = value.substring(0, colon)
            val port = value.substring(colon + 1).toIntOrNull() ?: return null
            if (port !in 1024..65535) return null
            val parts = host.split('.')
            if (parts.size != 4) return null
            val octets = ByteArray(4)
            for (i in 0 until 4) {
                val n = parts[i].toIntOrNull() ?: return null
                if (n !in 0..255) return null
                octets[i] = n.toByte()
            }
            val addr = runCatching { InetAddress.getByAddress(octets) }.getOrNull() as? Inet4Address ?: return null
            if (!addr.isSiteLocalAddress || addr.isLoopbackAddress) return null
            return addr to port
        }
    }
}
