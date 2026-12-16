package com.satya.rajarani.core

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.satya.rajarani.net.ClientEvents
import com.satya.rajarani.net.ClientTransport
import com.satya.rajarani.net.CloudHost
import com.satya.rajarani.net.CloudJoin
import com.satya.rajarani.net.HostEvents
import com.satya.rajarani.net.HostTransport
import com.satya.rajarani.net.Lan
import com.satya.rajarani.net.LanHost
import com.satya.rajarani.net.LanJoin
import com.satya.rajarani.net.Link
import com.satya.rajarani.net.Rtdb
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/** A message shown in both languages. */
data class Bi(val en: String, val hi: String)

/** Holds the running game between screens. */
object Session {
    var controller: GameController? = null
}

/**
 * Drives one game. The screen calls [pick], [guess] and [next]; the controller
 * reports every change through [onState]. Implementations: offline (computer and
 * friends on one phone), Wi-Fi host and Wi-Fi client.
 */
abstract class GameController {
    var onState: ((GameState) -> Unit)? = null
    var onEvent: ((Bi) -> Unit)? = null
    var onEnded: ((Bi) -> Unit)? = null

    abstract val mode: Mode
    abstract val state: GameState
    /** Seats played by people holding this phone. */
    abstract val localSeats: Set<Int>
    /** True when this device decides when the next round starts. */
    abstract val canAdvance: Boolean

    abstract fun pick(seat: Int, chit: Int)
    abstract fun guess(seat: Int, target: Int)
    abstract fun next()
    /** Start a fresh game with the same players. */
    abstract fun restart()
    abstract fun close()

    /** While true, computer players wait (e.g. a popup is open on this phone). */
    open var hold = false
}

open class LocalController(
    override val mode: Mode,
    players: List<PlayerInfo>,
    rounds: Int,
    private val random: Random = Random.Default,
) : GameController() {
    protected val handler = Handler(Looper.getMainLooper())
    protected var engine = GameEngine(GameState(players.toMutableList(), rounds), random)
    private val botTask = Runnable { runBot() }
    var botDelayScale = 1f

    override var hold = false
        set(v) {
            field = v
            if (v) handler.removeCallbacks(botTask) else scheduleBot()
        }

    override val state: GameState get() = engine.state
    override val localSeats: Set<Int>
        get() = (0..3).filter { state.players[it].kind == Kind.HUMAN }.toSet()
    override val canAdvance = true

    protected open fun changed() {
        onState?.invoke(state)
        scheduleBot()
    }

    protected fun scheduleBot() {
        handler.removeCallbacks(botTask)
        if (hold) return
        val s = state
        val delay = when {
            s.phase == Phase.PICK && s.players[s.picker].kind == Kind.BOT ->
                if (s.chitOwner.all { it < 0 }) 1500L else 800L
            s.phase == Phase.GUESS && s.players[s.mantriSeat].kind == Kind.BOT -> 2600L
            else -> return
        }
        handler.postDelayed(botTask, (delay * botDelayScale).toLong())
    }

    private fun runBot() {
        val s = state
        when (s.phase) {
            Phase.PICK -> if (s.players[s.picker].kind == Kind.BOT && engine.pick(s.picker, engine.botChit())) changed()
            Phase.GUESS -> if (s.players[s.mantriSeat].kind == Kind.BOT && engine.guess(s.mantriSeat, engine.botGuess())) changed()
            else -> {}
        }
    }

    /** Re-sends the current state, e.g. when a screen attaches. */
    fun refresh() = changed()

    override fun pick(seat: Int, chit: Int) {
        if (state.players[seat].kind == Kind.HUMAN && engine.pick(seat, chit)) changed()
    }

    override fun guess(seat: Int, target: Int) {
        if (state.players[seat].kind == Kind.HUMAN && engine.guess(seat, target)) changed()
    }

    override fun next() {
        if (engine.next()) changed()
    }

    override fun restart() {
        val old = state
        engine = GameEngine(GameState(old.players, old.totalRounds), random)
        engine.state.seq = old.seq + 1
        changed()
    }

    override fun close() {
        handler.removeCallbacksAndMessages(null)
    }

    /**
     * Debug helper for store screenshots: plays [rounds] full rounds instantly,
     * then continues the next round up to [phase].
     */
    fun fastForward(rounds: Int, phase: Phase) {
        val kinds = state.players.map { it.kind }
        state.players.forEach { it.kind = Kind.BOT }
        repeat(rounds) {
            while (state.phase == Phase.PICK) engine.pick(state.picker, engine.botChit())
            engine.guess(state.mantriSeat, engine.botGuess())
            engine.next()
        }
        if (phase != Phase.PICK) {
            while (state.phase == Phase.PICK) engine.pick(state.picker, engine.botChit())
        }
        if (phase == Phase.RESULT || phase == Phase.GAME_OVER) engine.guess(state.mantriSeat, engine.botGuess())
        if (phase == Phase.GAME_OVER) {
            while (state.phase != Phase.GAME_OVER) {
                engine.next()
                if (state.phase == Phase.GAME_OVER) break
                while (state.phase == Phase.PICK) engine.pick(state.picker, engine.botChit())
                engine.guess(state.mantriSeat, engine.botGuess())
            }
        }
        state.players.forEachIndexed { i, p -> p.kind = kinds[i] }
    }
}

/** How the phones talk: the same Wi-Fi / hotspot, or the internet through a room code. */
enum class Net { LAN, INTERNET }

/** Builds the network layer for a room; the app wires LAN or internet here. */
object Transports {
    fun host(context: Context, net: Net, events: HostEvents): HostTransport = when (net) {
        Net.LAN -> LanHost(context, events)
        Net.INTERNET -> CloudHost(Rtdb(cloudUrl(context)), events, mainPost, Lan.VERSION)
    }

    fun join(context: Context, net: Net, address: String, events: ClientEvents): ClientTransport = when (net) {
        Net.LAN -> LanJoin(address, Lan.PORT, events)
        Net.INTERNET -> CloudJoin(Rtdb(cloudUrl(context)), address, events, mainPost, Lan.VERSION)
    }

    /** True when this build has an internet game server configured. */
    fun internetReady(context: Context) = cloudUrl(context).isNotBlank()

    private fun cloudUrl(context: Context) = context.getString(com.satya.rajarani.R.string.firebase_db_url)

    private val main = Handler(Looper.getMainLooper())
    private val mainPost: (Runnable) -> Unit = { main.post(it) }
}

/**
 * Hosts a room (Wi-Fi or internet). Seat 0 is the host; people who join take the next
 * seats and any empty seat is filled by the computer when the game starts.
 */
class HostController(
    context: Context,
    private val hostName: String,
    val net: Net,
) : LocalController(Mode.ONLINE, defaultPlayers(hostName), 10), HostEvents {
    private val transport = Transports.host(context, net, this)
    /** Seat of each joined player (lobby order). */
    private val lobby = mutableListOf<Link>()
    private val peerNames = mutableMapOf<Link, String>()
    var started = false
        private set
    var onLobby: ((List<String>) -> Unit)? = null

    /** IP address(es) on Wi-Fi, or the room code on the internet. */
    val address: String get() = transport.address

    override val localSeats = setOf(0)

    fun open(done: (Bi?) -> Unit) = transport.open("$hostName - Raja Mantri", done)

    fun lobbyNames(): List<String> = listOf(hostName) + lobby.map { peerNames[it] ?: "?" }

    override fun onConnect(link: Link) {}

    override fun onMessage(link: Link, msg: JSONObject) {
        when (msg.optString("t")) {
            "hello" -> {
                if (link in lobby) { // repeated hello (network retry)
                    link.send(JSONObject().put("t", "welcome").put("seat", link.tag))
                    broadcastLobby()
                    return
                }
                if (started || lobby.size >= 3 || msg.optInt("v") != Lan.VERSION) {
                    link.send(JSONObject().put("t", if (started) "started" else if (lobby.size >= 3) "full" else "version"))
                    handler.postDelayed({ link.close() }, 300)
                    return
                }
                val name = msg.optString("name").ifBlank { "Player" }.take(16)
                lobby.add(link)
                peerNames[link] = name
                link.tag = lobby.size
                link.send(JSONObject().put("t", "welcome").put("seat", link.tag))
                broadcastLobby()
            }
            "pick" -> if (started && link.tag >= 0 && engine.pick(link.tag, msg.optInt("chit", -1))) changed()
            "guess" -> if (started && link.tag >= 0 && engine.guess(link.tag, msg.optInt("target", -1))) changed()
        }
    }

    override fun onClosed(link: Link) {
        val name = peerNames.remove(link) ?: return
        if (!started) {
            lobby.remove(link)
            lobby.forEachIndexed { i, peer ->
                peer.tag = i + 1
                peer.send(JSONObject().put("t", "welcome").put("seat", peer.tag))
            }
            broadcastLobby()
        } else if (link.tag in 1..3) {
            state.players[link.tag].kind = Kind.BOT
            state.players[link.tag].name = "$name (CPU)"
            onEvent?.invoke(Bi("$name left. Computer plays for them.", "$name चले गए। अब कंप्यूटर खेलेगा।"))
            link.tag = -1
            changed()
        }
    }

    private fun broadcastLobby() {
        val names = lobbyNames()
        val msg = JSONObject().put("t", "lobby").put("names", JSONArray(names))
        lobby.forEach { it.send(msg) }
        onLobby?.invoke(names)
    }

    /** Fill empty seats with the computer and deal the first round. */
    fun startGame(rounds: Int) {
        started = true
        transport.stopAccepting()
        val bots = botNames()
        val players = MutableList(4) { i ->
            when {
                i == 0 -> PlayerInfo(hostName, Kind.HUMAN)
                i - 1 < lobby.size -> PlayerInfo(peerNames[lobby[i - 1]] ?: "Player", Kind.REMOTE)
                else -> PlayerInfo(bots[i], Kind.BOT)
            }
        }
        engine = GameEngine(GameState(players, rounds))
        lobby.forEach { it.send(JSONObject().put("t", "start")) }
        changed()
    }

    override fun changed() {
        for (p in lobby) {
            if (p.tag in 1..3) p.send(JSONObject().put("t", "state").put("s", state.viewFor(p.tag).toJson()))
        }
        super.changed()
    }

    override fun close() {
        super.close()
        lobby.forEach { it.send(JSONObject().put("t", "end")) }
        transport.stopAccepting()
        handler.postDelayed({ transport.close() }, 300)
    }

    companion object {
        private fun defaultPlayers(host: String) = List(4) { PlayerInfo(if (it == 0) host else "", Kind.BOT) }
    }
}

/** Plays in a room hosted on another phone (Wi-Fi address or internet room code). */
class ClientController(
    context: Context,
    private val myName: String,
    net: Net,
    address: String,
) : GameController(), ClientEvents {
    private var current: GameState? = null
    private var mySeat = -1
    private val client = Transports.join(context, net, address, this)
    private var closing = false

    var onConnected: (() -> Unit)? = null
    var onFailed: ((Bi) -> Unit)? = null
    var onLobby: ((List<String>) -> Unit)? = null
    var onStarted: (() -> Unit)? = null

    override val mode = Mode.ONLINE
    override val state: GameState get() = current!!
    val hasState get() = current != null
    override val localSeats: Set<Int> get() = setOf(mySeat)
    override val canAdvance = false

    fun connect() = client.connect()

    override fun onConnected() {
        client.send(JSONObject().put("t", "hello").put("name", myName).put("v", Lan.VERSION))
        onConnected?.invoke()
    }

    override fun onFailed(why: Bi) {
        onFailed?.invoke(why)
    }

    override fun onMessage(msg: JSONObject) {
        val m = msg
        when (m.optString("t")) {
            "welcome" -> mySeat = m.optInt("seat")
            "lobby" -> {
                val a = m.getJSONArray("names")
                onLobby?.invoke(List(a.length()) { a.getString(it) })
            }
            "start" -> {}
            "state" -> {
                val first = current == null
                current = GameState.fromJson(m.getJSONObject("s"))
                if (first) onStarted?.invoke()
                onState?.invoke(state)
            }
            "full" -> onFailed?.invoke(Bi("This room is full.", "यह रूम भरा हुआ है।"))
            "started" -> onFailed?.invoke(Bi("This game has already started.", "यह गेम शुरू हो चुका है।"))
            "version" -> onFailed?.invoke(Bi("Please update the app on both phones.", "कृपया दोनों फ़ोन में ऐप अपडेट करें।"))
            "end" -> {
                closing = true
                onEnded?.invoke(Bi("The host ended the game.", "होस्ट ने गेम बंद कर दिया।"))
            }
        }
    }

    override fun onClosed() {
        if (closing) return
        closing = true
        onEnded?.invoke(Bi("Connection to the host was lost.", "होस्ट से कनेक्शन टूट गया।"))
    }

    override fun pick(seat: Int, chit: Int) {
        client.send(JSONObject().put("t", "pick").put("chit", chit))
    }

    override fun guess(seat: Int, target: Int) {
        client.send(JSONObject().put("t", "guess").put("target", target))
    }

    override fun next() {}
    override fun restart() {}

    override fun close() {
        closing = true
        client.close()
    }
}

private val BOT_NAMES = listOf("Chintu", "Pinky", "Golu", "Munni", "Bunty", "Guddu", "Tinku", "Rani")

/** Names for computer players; index 0 is unused (that seat is a person). */
fun botNames(): List<String> = listOf("") + BOT_NAMES.shuffled().take(3).map { "$it (CPU)" }
