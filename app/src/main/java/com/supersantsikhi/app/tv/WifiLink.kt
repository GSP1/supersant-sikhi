package com.supersantsikhi.app.tv

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities.TRANSPORT_ETHERNET
import android.net.NetworkCapabilities.TRANSPORT_VPN
import android.net.NetworkCapabilities.TRANSPORT_WIFI
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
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
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.math.abs

/*
 * The same app on a Google TV and on a phone, talking straight to each other over the home Wi-Fi. The TV announces
 * itself, the phone finds it and sends the same pictures a Chromecast would get. Nothing leaves the house.
 * On the wire: a four-byte length, then that many bytes of JSON. A length of nought only says "still here", and minus one
 * asks "who are you?", which the TV answers with the same number and its name.
 * Otherwise the TV says one thing, a single byte for goodbye, so the phone knows not to come straight back.
 */
private const val SERVICE = "_supersant._tcp"
private const val LARGEST = 64 * 1024
private const val WHO = -1
private val main by lazy { Handler(Looper.getMainLooper()) }

/** The TV's end. Plain sockets, no Android, so it can be tested. [onPicture] gets null when the phone has gone. */
class TvServer(@Volatile var name: String = "TV", private val onPicture: (String?) -> Unit) {
    private val door = open()
    private var guest: Socket? = null
    val port get() = door.localPort

    private val porter = thread(isDaemon = true, name = "tv-door") { runCatching { while (true) { val s = door.accept(); thread(isDaemon = true, name = "tv-guest") { serve(s) } } } }

    /** A phone can only find the usual doors, and one that has just been shut can take a moment to come free. */
    private fun open(): ServerSocket {
        repeat(4) { n ->
            if (n > 0) Thread.sleep(40)
            Sweep.ports.firstNotNullOfOrNull { runCatching { ServerSocket(it) }.getOrNull() }?.let { return it }
            if (Sweep.ports.isEmpty()) return ServerSocket(0)
        }
        return ServerSocket(0)
    }

    private fun serve(s: Socket) {
        runCatching {
            s.soTimeout = 10_000
            val input = DataInputStream(BufferedInputStream(s.getInputStream()))
            while (true) {
                val n = input.readInt()
                if (n == 0) continue
                if (n == WHO) { DataOutputStream(s.getOutputStream().buffered()).apply { writeInt(WHO); writeUTF(name); flush() }; break }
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
    /** The door only comes free once nobody is waiting at it, so see the porter out before anyone opens it again. */
    fun close() { runCatching { door.close(); porter.join(300) }; sendAway() }

    companion object {
        /** Anyone on the Wi-Fi could knock, so take only a real game picture, and write it out again ourselves. */
        fun clean(text: String): String? = runCatching { JSONObject(text).takeIf { it.optInt("v") == 1 && it.has("screen") }?.toString() }.getOrNull()
    }
}

/** The phone's end. [onDown] comes exactly once, whether it never connected or was cut off; it is true if the TV said goodbye. */
class TvClient(hosts: List<InetAddress>, port: Int, private val onUp: () -> Unit, socketTo: (InetAddress) -> Socket = { Socket() }, private val onDown: (goodbye: Boolean) -> Unit) {
    @Volatile private var socket = Socket()
    @Volatile private var closed = false
    @Volatile private var goodbye = false
    private val queue = LinkedBlockingQueue<String>(200)

    init {
        thread(isDaemon = true, name = "tv-send") {
            runCatching {
                // A TV can have several addresses, and not all of them have to work.
                for (h in hosts) {
                    if (closed) return@runCatching
                    socket = socketTo(h)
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
    private val ears = Ears(context)
    private var server: TvServer? = null
    private var notice: NsdManager.RegistrationListener? = null

    fun start() {
        if (server != null) return
        val s = runCatching { TvServer(name) { p -> main.post { onPicture(p) } } }.getOrNull() ?: return
        server = s; ears.open()
        val n = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) { i.serviceName?.let { s.name = it } } // a second TV of the same name gets a number
            override fun onRegistrationFailed(i: NsdServiceInfo, e: Int) = Unit
            override fun onServiceUnregistered(i: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(i: NsdServiceInfo, e: Int) = Unit
        }
        val info = NsdServiceInfo().apply { serviceName = name.take(60); serviceType = SERVICE; port = s.port }
        if (runCatching { nsd!!.registerService(info, NsdManager.PROTOCOL_DNS_SD, n) }.isSuccess) notice = n
    }

    fun sendAway() { server?.sendAway() }
    fun stop() { notice?.let { runCatching { nsd?.unregisterService(it) } }; notice = null; server?.close(); server = null; ears.close() }
}

/** What the "Play on the TV" sheet shows while it looks around. [me] is this device's own number on the home network, or null if it has none. */
data class Nearby(
    val looking: Boolean = false, val names: List<String> = emptyList(), val trying: String? = null, val failed: Boolean = false,
    val slow: Boolean = false, val blocked: Boolean = false, val me: String? = null,
)

/** One way out of this device onto the home network. */
class Road(val me: Inet4Address, val prefix: Int, val network: Network?) {
    /** A VPN, or mobile data when the Wi-Fi has no internet, would carry us away from the TV, so ask for this road by name. */
    fun socket(): Socket {
        val way = network ?: return Socket()
        val s = Socket()
        if (runCatching { way.bindSocket(s) }.isSuccess) return s
        runCatching { s.close() }; return Socket()
    }
}

/** Finding a TV without help from the router: knock on this app's own door at every address on the home network. */
object Sweep {
    /** Always the same doors, so that a phone can knock without being told where. Only tests change them. */
    @Volatile internal var ports = listOf(47611, 47612)

    /** Wi-Fi, a cable, or this phone's own hotspot, but never mobile data or a VPN. */
    fun roads(context: Context): List<Road> {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        @Suppress("DEPRECATION") // there is no other way to ask once, without waiting for an answer
        val known = runCatching { cm!!.allNetworks.filter { n ->
            cm.getNetworkCapabilities(n)?.let { c -> (c.hasTransport(TRANSPORT_WIFI) || c.hasTransport(TRANSPORT_ETHERNET)) && !c.hasTransport(TRANSPORT_VPN) } == true
        }.flatMap { n -> cm.getLinkProperties(n)?.linkAddresses.orEmpty().mapNotNull { a -> (a.address as? Inet4Address)?.let { Road(it, a.prefixLength, n) } } } }.getOrDefault(emptyList())
        val others = runCatching { NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback && !it.isPointToPoint && MOBILE.none(it.name::startsWith) }
            .flatMap { f -> f.interfaceAddresses.mapNotNull { a -> (a.address as? Inet4Address)?.takeIf { it.isSiteLocalAddress }?.let { Road(it, a.networkPrefixLength.toInt(), null) } } } }.getOrDefault(emptyList())
        return (known + others).distinctBy { it.me }
    }
    private val MOBILE = listOf("rmnet", "ccmni", "tun", "ppp", "pdp", "v4-", "dummy", "clat", "ipsec")

    /** Everyone else on the same network. Mesh Wi-Fi can use a wide one, but past a thousand or so keep to the nearest 254. */
    fun neighbours(me: Inet4Address, prefix: Int): List<InetAddress> {
        val bits = 32 - (if (prefix in 22..30) prefix else 24)
        val mine = me.address.fold(0) { n, b -> (n shl 8) or (b.toInt() and 255) }
        val base = mine shr bits shl bits
        return (1 until (1 shl bits) - 1).map { base + it }.filter { it != mine }.sortedBy { abs(it - mine) }.map(::address)
    }
    private fun address(n: Int): InetAddress = InetAddress.getByAddress(ByteArray(4) { (n shr (24 - 8 * it)).toByte() })

    /** "192.168.1.23", as shown on the TV. Never looks a name up. */
    fun number(text: String): InetAddress? {
        val p = text.trim().split('.', ',', ' ').filter { it.isNotEmpty() }.map { it.toIntOrNull() ?: return null }
        return if (p.size == 4 && p.all { it in 0..255 }) InetAddress.getByAddress(ByteArray(4) { p[it].toByte() }) else null
    }

    /** The TV's name if this app is open at that address, or null. */
    fun ask(host: InetAddress, port: Int, wait: Int, socket: () -> Socket = ::Socket): String? = runCatching {
        socket().use { s ->
            s.connect(InetSocketAddress(host, port), wait); s.soTimeout = 3000
            DataOutputStream(s.getOutputStream()).apply { writeInt(WHO); flush() }
            DataInputStream(s.getInputStream()).run { if (readInt() == WHO) readUTF().take(80).ifBlank { null } else null }
        }
    }.getOrNull()

    /** Asks everyone once, many at a time. */
    fun once(hosts: List<InetAddress>, ports: List<Int>, wait: Int, socket: () -> Socket = ::Socket, stop: () -> Boolean = { false }, onFound: (String, InetAddress, Int) -> Unit) {
        val jobs = ConcurrentLinkedQueue(ports.flatMap { p -> hosts.map { it to p } })
        List(minOf(64, jobs.size)) {
            thread(isDaemon = true, name = "tv-knock") { while (!stop()) { val (h, p) = jobs.poll() ?: break; ask(h, p, wait, socket)?.let { onFound(it, h, p) } } }
        }.forEach { it.join() }
    }
}

/** Runs on the phone: finds TVs that have the game open, and joins one. */
class WifiLink(context: Context, private val snapshot: () -> String, private val onChange: (name: String?) -> Unit) {
    private val app = context.applicationContext
    private val nsd = app.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val ears = Ears(app)
    private val found = linkedMapOf<String, NsdServiceInfo>()   // the router told us
    private val direct = linkedMapOf<String, Pair<InetAddress, Int>>() // we knocked and it answered
    private var search: NsdManager.DiscoveryListener? = null
    @Volatile private var round = 0
    private var client: TvClient? = null
    private var chosen: Triple<String, List<InetAddress>, Int>? = null
    private var retried = false
    private val state = MutableStateFlow(Nearby())
    val nearby: StateFlow<Nearby> = state

    fun me() = Sweep.roads(app).firstOrNull()?.me?.hostAddress

    /** Android said no, so there is nothing to look with. */
    fun blocked() { stopLooking(); state.value = Nearby(blocked = true) }

    /** Two ways at once: listen for TVs calling out, which some routers swallow, and knock on every door. */
    fun look() {
        if (state.value.looking) return
        found.clear(); direct.clear(); state.value = Nearby(looking = true, me = me())
        val mine = ++round; val over = { round != mine }
        main.postDelayed({ if (!over()) state.update { it.copy(slow = true) } }, 9000)
        ears.open(); listen()
        thread(isDaemon = true, name = "tv-sweep") {
            var wait = 500
            while (!over()) {
                val roads = Sweep.roads(app)
                state.update { if (over()) it else it.copy(me = roads.firstOrNull()?.me?.hostAddress) }
                for (r in roads) Sweep.once(Sweep.neighbours(r.me, r.prefix), Sweep.ports, wait, r::socket, over) { n, h, p -> main.post { if (!over()) { direct[n] = h to p; list() } } }
                wait = 1200 // a TV that is half asleep answers slowly
                repeat(15) { if (!over()) Thread.sleep(200) }
            }
        }
    }

    private fun list() = state.update { it.copy(names = (direct.keys + found.keys).distinct()) }

    private fun listen() {
        val l = object : NsdManager.DiscoveryListener {
            private fun change(what: () -> Unit) { main.post { if (search === this) { what(); list() } } }
            override fun onServiceFound(i: NsdServiceInfo) = change { found[i.serviceName] = i }
            override fun onServiceLost(i: NsdServiceInfo) = change { found.remove(i.serviceName) }
            override fun onStartDiscoveryFailed(t: String, e: Int) { main.post { if (search === this) search = null } }
            override fun onDiscoveryStarted(t: String) = Unit
            override fun onDiscoveryStopped(t: String) = Unit
            override fun onStopDiscoveryFailed(t: String, e: Int) = Unit
        }
        search = l
        if (runCatching { nsd!!.discoverServices(SERVICE, NsdManager.PROTOCOL_DNS_SD, l) }.isFailure) search = null
    }

    fun stopLooking() { round++; ears.close(); search?.let { runCatching { nsd?.stopServiceDiscovery(it) } }; search = null; state.value = Nearby() }

    private fun failed() = state.update { it.copy(trying = null, failed = true) }

    @Suppress("DEPRECATION") // its replacement needs Android 14, and this one still works there
    fun join(name: String) {
        state.update { it.copy(trying = name, failed = false) }
        direct[name]?.let { (h, p) -> retried = false; connect(Triple(name, listOf(h), p)); return }
        val info = found[name] ?: return failed()
        val l = object : NsdManager.ResolveListener {
            override fun onResolveFailed(i: NsdServiceInfo, e: Int) { main.post { failed() } }
            override fun onServiceResolved(i: NsdServiceInfo) { main.post { val h = addresses(i); if (h.isEmpty()) failed() else { retried = false; connect(Triple(name, h, i.port)) } } }
        }
        if (runCatching { nsd!!.resolveService(info, l) }.isFailure) failed()
    }

    /** The number the TV shows, typed in by hand. */
    fun joinNumber(text: String) {
        val host = Sweep.number(text) ?: return failed()
        state.update { it.copy(trying = text, failed = false) }
        thread(isDaemon = true, name = "tv-number") {
            val at = Sweep.ports.firstNotNullOfOrNull { p -> Sweep.ask(host, p, 3000) { socketTo(host) }?.let { it to p } }
            main.post { if (at == null) failed() else { retried = false; connect(Triple(at.first, listOf(host), at.second)) } }
        }
    }

    /** The plain old kind of address first: every home network has it. */
    @Suppress("DEPRECATION")
    private fun addresses(i: NsdServiceInfo) = (if (Build.VERSION.SDK_INT >= 34) i.hostAddresses else listOfNotNull(i.host)).sortedBy { it !is Inet4Address }

    private fun socketTo(h: InetAddress): Socket {
        val roads = Sweep.roads(app); val near = h.address
        return (roads.firstOrNull { r -> near.size == 4 && r.me.address.take(3) == near.take(3) } ?: roads.firstOrNull { it.network != null })?.socket() ?: Socket()
    }

    private fun connect(to: Triple<String, List<InetAddress>, Int>) {
        chosen = to; client?.close()
        lateinit var c: TvClient
        c = TvClient(to.second, to.third,
            onUp = { main.post { if (client === c) { retried = false; c.send(snapshot()); onChange(to.first.removePrefix("SuperSant on ")); stopLooking() } } },
            onDown = { bye -> main.post { if (client === c) { if (bye) retried = true; dropped() } } }, socketTo = ::socketTo)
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

/** Many phones and TVs save power by ignoring messages sent to everyone, which is how TVs announce themselves. */
private class Ears(context: Context) {
    private val lock = runCatching { (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).createMulticastLock("supersant").apply { setReferenceCounted(false) } }.getOrNull()
    fun open() { runCatching { lock?.acquire() } }
    fun close() { runCatching { lock?.release() } }
}
