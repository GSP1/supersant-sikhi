package com.supersantsikhi.app.tv

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/*
 * The same app on a Google TV and on a phone, talking straight to each other over the home Wi-Fi. The TV announces
 * itself, the phone finds it and sends the same pictures a Chromecast would get. Nothing leaves the house.
 * On the wire: a four-byte length, then that many bytes of JSON. A length of nought only says "still here".
 * The TV says one thing, a single byte for goodbye, so the phone knows not to come straight back.
 */
private const val SERVICE = "_supersant._tcp"
private const val LARGEST = 64 * 1024
private val main by lazy { Handler(Looper.getMainLooper()) }

/** The TV's end. Plain sockets, no Android, so it can be tested. [onPicture] gets null when the phone has gone. */
class TvServer(private val onPicture: (String?) -> Unit) {
    private val door = ServerSocket(0)
    private var guest: Socket? = null
    val port get() = door.localPort

    init { thread(isDaemon = true, name = "tv-door") { runCatching { while (true) { val s = door.accept(); thread(isDaemon = true, name = "tv-guest") { serve(s) } } } } }

    private fun serve(s: Socket) {
        runCatching {
            s.soTimeout = 10_000
            val input = DataInputStream(BufferedInputStream(s.getInputStream()))
            while (true) {
                val n = input.readInt()
                if (n == 0) continue
                if (n !in 1..LARGEST) break
                val picture = clean(String(ByteArray(n).also(input::readFully), Charsets.UTF_8)) ?: break
                // The newest phone takes over from the one before, but only once it has shown a real picture.
                val old = synchronized(this) { if (s.isClosed) return@runCatching; guest.also { guest = s } }
                if (old !== s) { old?.let(::bye); s.soTimeout = 10 * 60 * 1000 } // a sleeping phone may come back, so give it ten minutes
                synchronized(this) { if (guest === s) onPicture(picture) }
            }
        }
        runCatching { s.close() }
        synchronized(this) { if (guest === s) { guest = null; onPicture(null) } }
    }

    private fun bye(s: Socket) {
        thread(isDaemon = true, name = "tv-bye") { runCatching { s.getOutputStream().write(1); s.shutdownOutput(); Thread.sleep(250) }; runCatching { s.close() } }
    }

    fun sendAway() { synchronized(this) { guest }?.let(::bye) }
    fun close() { runCatching { door.close() }; sendAway() }

    companion object {
        /** Anyone on the Wi-Fi could knock, so take only a real game picture, and write it out again ourselves. */
        fun clean(text: String): String? = runCatching { JSONObject(text).takeIf { it.optInt("v") == 1 && it.has("screen") }?.toString() }.getOrNull()
    }
}

/** The phone's end. [onDown] comes exactly once, whether it never connected or was cut off; it is true if the TV said goodbye. */
class TvClient(hosts: List<InetAddress>, port: Int, private val onUp: () -> Unit, private val onDown: (goodbye: Boolean) -> Unit) {
    @Volatile private var socket = Socket()
    @Volatile private var closed = false
    @Volatile private var goodbye = false
    private val queue = LinkedBlockingQueue<String>(200)

    init {
        thread(isDaemon = true, name = "tv-send") {
            runCatching {
                // A TV can have several addresses, and not all of them have to work.
                for ((n, h) in hosts.withIndex()) {
                    if (closed) return@runCatching
                    if (n > 0) socket = Socket()
                    if (runCatching { socket.connect(InetSocketAddress(h, port), 4000) }.isSuccess) break
                    runCatching { socket.close() }
                }
                if (closed || !socket.isConnected || socket.isClosed) return@runCatching
                socket.tcpNoDelay = true
                onUp()
                // The TV says nothing until the end.
                thread(isDaemon = true, name = "tv-watch") { runCatching { if (socket.getInputStream().read() == 1) goodbye = true }; close() }
                val out = DataOutputStream(socket.getOutputStream().buffered())
                while (!socket.isClosed) {
                    val bytes = queue.poll(3, TimeUnit.SECONDS)?.toByteArray() ?: ByteArray(0)
                    out.writeInt(bytes.size); out.write(bytes); out.flush()
                }
            }
            close(); onDown(goodbye)
        }
    }

    fun send(json: String) { if (!queue.offer(json)) close() }
    fun close() { closed = true; runCatching { socket.close() } }
}

/** Runs on the TV while the app is open there. */
class TvHost(context: Context, private val onPicture: (String?) -> Unit) {
    private val nsd = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val name = "SuperSant on " + (Settings.Global.getString(context.contentResolver, "device_name")?.takeIf { it.isNotBlank() } ?: Build.MODEL ?: "TV")
    private var server: TvServer? = null
    private var notice: NsdManager.RegistrationListener? = null

    fun start() {
        if (server != null) return
        val s = runCatching { TvServer { p -> main.post { onPicture(p) } } }.getOrNull() ?: return
        server = s
        val n = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(i: NsdServiceInfo, e: Int) = Unit
            override fun onServiceUnregistered(i: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(i: NsdServiceInfo, e: Int) = Unit
        }
        val info = NsdServiceInfo().apply { serviceName = name.take(60); serviceType = SERVICE; port = s.port }
        if (runCatching { nsd!!.registerService(info, NsdManager.PROTOCOL_DNS_SD, n) }.isSuccess) notice = n
    }

    fun sendAway() { server?.sendAway() }
    fun stop() { notice?.let { runCatching { nsd?.unregisterService(it) } }; notice = null; server?.close(); server = null }
}

/** What the "Play on the TV" sheet shows while it looks around. */
data class Nearby(val looking: Boolean = false, val names: List<String> = emptyList(), val trying: String? = null, val failed: Boolean = false)

/** Runs on the phone: finds TVs that have the game open, and joins one. */
class WifiLink(context: Context, private val snapshot: () -> String, private val onChange: (name: String?) -> Unit) {
    private val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val found = linkedMapOf<String, NsdServiceInfo>()
    private var search: NsdManager.DiscoveryListener? = null
    private var client: TvClient? = null
    private var chosen: Triple<String, List<InetAddress>, Int>? = null
    private var retried = false
    private val state = MutableStateFlow(Nearby())
    val nearby: StateFlow<Nearby> = state

    fun look() {
        if (search != null) return
        found.clear(); state.value = Nearby(looking = true)
        val l = object : NsdManager.DiscoveryListener {
            private fun list(change: () -> Unit) { main.post { if (search === this) { change(); state.update { it.copy(names = found.keys.toList()) } } } }
            override fun onServiceFound(i: NsdServiceInfo) = list { found[i.serviceName] = i }
            override fun onServiceLost(i: NsdServiceInfo) = list { found.remove(i.serviceName) }
            override fun onStartDiscoveryFailed(t: String, e: Int) { main.post { if (search === this) { search = null; state.value = Nearby(failed = true) } } }
            override fun onDiscoveryStarted(t: String) = Unit
            override fun onDiscoveryStopped(t: String) = Unit
            override fun onStopDiscoveryFailed(t: String, e: Int) = Unit
        }
        search = l
        if (runCatching { nsd!!.discoverServices(SERVICE, NsdManager.PROTOCOL_DNS_SD, l) }.isFailure) { search = null; state.value = Nearby(failed = true) }
    }

    fun stopLooking() { search?.let { runCatching { nsd?.stopServiceDiscovery(it) } }; search = null; state.value = Nearby() }

    @Suppress("DEPRECATION") // its replacement needs Android 14, and this one still works there
    fun join(name: String) {
        val info = found[name] ?: return
        state.update { it.copy(trying = name, failed = false) }
        val l = object : NsdManager.ResolveListener {
            override fun onResolveFailed(i: NsdServiceInfo, e: Int) { main.post { state.update { it.copy(trying = null, failed = true) } } }
            override fun onServiceResolved(i: NsdServiceInfo) { main.post { val h = addresses(i); if (h.isEmpty()) state.update { it.copy(trying = null, failed = true) } else { retried = false; connect(Triple(name, h, i.port)) } } }
        }
        if (runCatching { nsd!!.resolveService(info, l) }.isFailure) state.update { it.copy(trying = null, failed = true) }
    }

    /** The plain old kind of address first: every home network has it. */
    @Suppress("DEPRECATION")
    private fun addresses(i: NsdServiceInfo) = (if (Build.VERSION.SDK_INT >= 34) i.hostAddresses else listOfNotNull(i.host)).sortedBy { it !is Inet4Address }

    private fun connect(to: Triple<String, List<InetAddress>, Int>) {
        chosen = to; client?.close()
        lateinit var c: TvClient
        c = TvClient(to.second, to.third,
            onUp = { main.post { if (client === c) { retried = false; c.send(snapshot()); onChange(to.first.removePrefix("SuperSant on ")); stopLooking() } } },
            onDown = { bye -> main.post { if (client === c) { if (bye) retried = true; dropped() } } })
        client = c
    }

    /** Wi-Fi hiccups: try once more before giving the sound and the picture back to the phone. */
    private fun dropped() {
        client = null
        val c = chosen
        if (c != null && !retried) { retried = true; main.postDelayed({ if (client == null && chosen === c) connect(c) }, 800) }
        else { chosen = null; onChange(null); state.update { it.copy(trying = null, failed = it.looking) } }
    }

    fun send(json: String) { client?.send(json) }
    fun leave() { chosen = null; val c = client; client = null; if (c != null) { c.close(); onChange(null) } }
}
