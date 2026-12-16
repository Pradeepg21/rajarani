package com.satya.rajarani.net

import com.satya.rajarani.core.Bi
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/*
 * Internet play through a Firebase Realtime Database, using its plain REST API
 * (no Firebase SDK). The database only relays messages; the host phone still runs the game.
 *
 *   rooms/{CODE}/meta            {v, host, created}
 *   rooms/{CODE}/up/{pushId}     {from: clientId, m: message}   players -> host
 *   rooms/{CODE}/down/{cid}/{id} {m: message}                   host -> one player
 *
 * The host deletes the whole room when it closes.
 */
object Cloud {
    const val CODE_LEN = 6
    private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789" // no 0/O, 1/I/L
    private val rnd = SecureRandom()

    const val PING_MS = 10_000L
    /** A player or host silent this long is treated as gone. */
    const val TIMEOUT_MS = 60_000L

    fun newCode() = String(CharArray(CODE_LEN) { ALPHABET[rnd.nextInt(ALPHABET.length)] })
    fun newId() = String(CharArray(12) { ALPHABET[rnd.nextInt(ALPHABET.length)] })

    /** Normalizes what a person typed; returns null if it can't be a room code. */
    fun cleanCode(typed: String): String? {
        val c = typed.uppercase().filter { it.isLetterOrDigit() }
        return if (c.length == CODE_LEN && c.all { it in ALPHABET }) c else null
    }

    val NET_ERROR = Bi("No internet connection. Please check and try again.", "इंटरनेट नहीं है। कनेक्शन जाँचकर फिर कोशिश करें।")
}

/** Minimal Firebase Realtime Database REST client. [base] may carry a query (?ns=… for the emulator). */
class Rtdb(base: String) {
    private val origin: String
    private val query: String

    init {
        val b = base.trim()
        val q = b.indexOf('?')
        origin = (if (q >= 0) b.substring(0, q) else b).trimEnd('/')
        query = if (q >= 0) b.substring(q + 1) else ""
    }

    fun url(path: String, extra: String = ""): URL {
        val params = listOf(query, extra).filter { it.isNotEmpty() }.joinToString("&")
        return URL("$origin/$path.json" + if (params.isEmpty()) "" else "?$params")
    }

    @Throws(IOException::class)
    fun call(method: String, path: String, body: String? = null): String {
        val c = url(path, "print=silent".takeIf { method != "GET" && method != "POST" } ?: "").openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.useCaches = false
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = c.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            c.disconnect()
        }
    }

    fun get(path: String): Any? = parse(call("GET", path))
    fun put(path: String, value: JSONObject) { call("PUT", path, value.toString()) }
    fun push(path: String, value: JSONObject) { call("POST", path, value.toString()) }
    fun delete(path: String) { call("DELETE", path) }

    companion object {
        fun parse(json: String): Any? {
            val t = json.trim()
            if (t.isEmpty() || t == "null") return null
            return JSONObject("{\"v\":$t}").opt("v")
        }
    }
}

/**
 * Listens to the children of one database path (a message list) with the REST streaming API.
 * New children are delivered once each, in key order. Reconnects by itself after network drops.
 */
class Inbox(
    private val db: Rtdb,
    private val path: String,
    private val post: (Runnable) -> Unit,
    private val onMessage: (JSONObject) -> Unit,
    /** The path was deleted after having data (the room was closed). */
    private val onGone: () -> Unit,
    /** The database refused access; retrying will not help. */
    private val onDenied: () -> Unit,
) {
    @Volatile private var stopped = false
    @Volatile private var conn: HttpURLConnection? = null
    private val seen = HashSet<String>()
    private var sawData = false
    /** Last time the stream was confirmed alive (any event or keep-alive). */
    @Volatile var lastAlive = System.currentTimeMillis()
        private set

    fun start() {
        Thread(::loop, "rr-inbox").apply { isDaemon = true }.start()
    }

    fun stop() {
        stopped = true
        conn?.let { c -> Thread { try { c.disconnect() } catch (_: Exception) {} }.start() }
    }

    private fun loop() {
        var backoff = 1000L
        while (!stopped) {
            try {
                val c = db.url(path).openConnection() as HttpURLConnection
                conn = c
                c.setRequestProperty("Accept", "text/event-stream")
                c.connectTimeout = 10_000
                c.readTimeout = 75_000 // the server sends keep-alive every ~30 s
                c.useCaches = false
                val code = c.responseCode
                if (code == 401 || code == 403) {
                    if (!stopped) post(Runnable { onDenied() })
                    return
                }
                if (code !in 200..299) throw IOException("HTTP $code")
                BufferedReader(InputStreamReader(c.inputStream, Charsets.UTF_8)).use { r ->
                    var event = ""
                    while (!stopped) {
                        val line = r.readLine() ?: break
                        when {
                            line.startsWith("event:") -> event = line.substring(6).trim()
                            line.startsWith("data:") -> {
                                lastAlive = System.currentTimeMillis()
                                backoff = 1000L
                                handle(event, line.substring(5).trim())
                            }
                        }
                        if (event == "cancel" || event == "auth_revoked") {
                            if (!stopped) post(Runnable { onDenied() })
                            return
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                conn?.disconnect()
                conn = null
            }
            if (stopped) break
            try { Thread.sleep(backoff) } catch (_: InterruptedException) {}
            backoff = (backoff * 2).coerceAtMost(8000L)
        }
    }

    private fun handle(event: String, data: String) {
        if (event != "put" && event != "patch") return
        val obj = try { JSONObject(data) } catch (_: Exception) { return }
        val p = obj.optString("path", "/")
        val value = obj.opt("data")
        val batch = sortedMapOf<String, JSONObject>()
        if (p == "/") {
            if (value is JSONObject) {
                for (k in value.keys()) (value.opt(k) as? JSONObject)?.let { batch[k] = it }
            } else if (event == "put") {
                if (sawData) {
                    stopped = true
                    post(Runnable { onGone() })
                }
                return
            }
        } else {
            val key = p.trim('/')
            if ('/' in key) return // we never write partial children
            (value as? JSONObject)?.let { batch[key] = it }
        }
        for ((k, v) in batch) {
            if (!seen.add(k)) continue
            sawData = true
            post(Runnable { if (!stopped) onMessage(v) })
        }
    }
}

/** Sends writes in order on one background thread, retrying briefly on network errors. */
private class Writer(private val post: (Runnable) -> Unit, private val onFail: () -> Unit) {
    val exec: ExecutorService = Executors.newSingleThreadExecutor { Thread(it, "rr-write").apply { isDaemon = true } }
    @Volatile var failed = false

    fun run(job: () -> Unit) {
        if (exec.isShutdown) return
        exec.execute {
            if (failed) return@execute
            var wait = 500L
            repeat(4) { attempt ->
                try {
                    job(); return@execute
                } catch (_: Exception) {
                    if (attempt == 3) {
                        failed = true
                        post(Runnable { onFail() })
                        return@execute
                    }
                    try { Thread.sleep(wait) } catch (_: InterruptedException) {}
                    wait *= 2
                }
            }
        }
    }

    fun finish() = exec.shutdown()
}

private fun ping() = JSONObject().put("t", "_ping")

/** Hosting an internet room. Friends join with the room code. */
class CloudHost(
    private val db: Rtdb,
    private val events: HostEvents,
    private val post: (Runnable) -> Unit,
    private val version: Int,
) : HostTransport {
    private var code = ""
    private var inbox: Inbox? = null
    private val writer = Writer(post) { /* individual send failures show up as missing pings */ }
    private val timer: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { Thread(it, "rr-tick").apply { isDaemon = true } }
    private val links = HashMap<String, CloudLink>()
    @Volatile private var closed = false

    override val address: String get() = code

    private inner class CloudLink(val cid: String) : Link {
        override var tag: Int = -1
        var lastSeen = System.currentTimeMillis()
        var open = true

        override fun send(msg: JSONObject) {
            if (!open || closed) return
            val body = JSONObject().put("m", msg)
            writer.run { db.push("rooms/$code/down/$cid", body) }
        }

        override fun close() {
            open = false
            links.remove(cid)
        }
    }

    override fun open(roomName: String, done: (Bi?) -> Unit) {
        Thread({
            try {
                var c = Cloud.newCode()
                var tries = 0
                while (db.get("rooms/$c/meta") != null && tries++ < 5) c = Cloud.newCode()
                db.put(
                    "rooms/$c/meta",
                    JSONObject().put("v", version).put("host", roomName.take(40))
                        .put("created", JSONObject().put(".sv", "timestamp")),
                )
                post(Runnable {
                    if (closed) return@Runnable
                    code = c
                    startListening()
                    done(null)
                })
            } catch (e: Exception) {
                post(Runnable {
                    done(
                        if (e.message?.contains("HTTP 40") == true)
                            Bi("The game server refused the request. Please update the app.", "गेम सर्वर ने अनुरोध नहीं माना। कृपया ऐप अपडेट करें।")
                        else Cloud.NET_ERROR,
                    )
                })
            }
        }, "rr-open").start()
    }

    private fun startListening() {
        val ib = Inbox(db, "rooms/$code/up", post, ::onUp, onGone = {}, onDenied = {})
        inbox = ib
        ib.start()
        timer.scheduleWithFixedDelay({ post(Runnable { tick() }) }, Cloud.PING_MS, Cloud.PING_MS, TimeUnit.MILLISECONDS)
    }

    private fun onUp(v: JSONObject) {
        if (closed) return
        val cid = v.optString("from")
        val m = v.optJSONObject("m") ?: return
        if (cid.isEmpty()) return
        var link = links[cid]
        if (link == null) {
            if (m.optString("t") != "hello") return // stale message from a player already removed
            link = CloudLink(cid)
            links[cid] = link
            events.onConnect(link)
        }
        link.lastSeen = System.currentTimeMillis()
        when (m.optString("t")) {
            "_ping" -> {}
            "_bye" -> drop(link)
            else -> events.onMessage(link, m)
        }
    }

    private fun drop(link: CloudLink) {
        if (!link.open) return
        link.close()
        events.onClosed(link)
    }

    private fun tick() {
        if (closed) return
        val now = System.currentTimeMillis()
        for (l in links.values.toList()) {
            if (now - l.lastSeen > Cloud.TIMEOUT_MS) drop(l) else l.send(ping())
        }
    }

    override fun stopAccepting() {}

    override fun close() {
        if (closed) return
        closed = true
        timer.shutdownNow()
        inbox?.stop()
        val c = code
        if (c.isNotEmpty()) writer.run { db.delete("rooms/$c") }
        writer.finish()
        links.clear()
    }
}

/** Joining an internet room by its code. */
class CloudJoin(
    private val db: Rtdb,
    typedCode: String,
    private val events: ClientEvents,
    private val post: (Runnable) -> Unit,
    private val version: Int,
) : ClientTransport {
    private val code = Cloud.cleanCode(typedCode) ?: typedCode
    private val cid = Cloud.newId()
    private var inbox: Inbox? = null
    private val writer = Writer(post) { lost() }
    private val timer: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { Thread(it, "rr-tick").apply { isDaemon = true } }
    @Volatile private var closed = false
    private var lastFromHost = System.currentTimeMillis()
    private var connected = false

    override fun connect() {
        Thread({
            val why: Bi? = try {
                val meta = db.get("rooms/$code/meta") as? JSONObject
                when {
                    meta == null -> Bi("Room $code not found. Check the code.", "रूम $code नहीं मिला। कोड जाँचें।")
                    meta.optInt("v") != version -> Bi("Please update the app on both phones.", "कृपया दोनों फ़ोन में ऐप अपडेट करें।")
                    else -> null
                }
            } catch (_: Exception) {
                Cloud.NET_ERROR
            }
            post(Runnable {
                if (closed) return@Runnable
                if (why != null) { events.onFailed(why); return@Runnable }
                start()
            })
        }, "rr-join").start()
    }

    private fun start() {
        connected = true
        lastFromHost = System.currentTimeMillis()
        val ib = Inbox(
            db, "rooms/$code/down/$cid", post,
            onMessage = { v ->
                lastFromHost = System.currentTimeMillis()
                val m = v.optJSONObject("m")
                if (m != null && m.optString("t") != "_ping") events.onMessage(m)
            },
            onGone = { lost() },
            onDenied = { lost() },
        )
        inbox = ib
        ib.start()
        timer.scheduleWithFixedDelay({ post(Runnable { tick() }) }, Cloud.PING_MS, Cloud.PING_MS, TimeUnit.MILLISECONDS)
        events.onConnected()
    }

    private fun tick() {
        if (closed) return
        if (System.currentTimeMillis() - lastFromHost > Cloud.TIMEOUT_MS) lost() else send(ping())
    }

    private fun lost() {
        if (closed) return
        shutdown(sayBye = false)
        events.onClosed()
    }

    override fun send(msg: JSONObject) {
        if (closed || !connected) return
        val body = JSONObject().put("from", cid).put("m", msg)
        writer.run { db.push("rooms/$code/up", body) }
    }

    override fun close() {
        if (closed) return
        shutdown(sayBye = connected)
    }

    private fun shutdown(sayBye: Boolean) {
        if (sayBye) {
            val body = JSONObject().put("from", cid).put("m", JSONObject().put("t", "_bye"))
            writer.run { db.push("rooms/$code/up", body) }
        }
        closed = true
        timer.shutdownNow()
        inbox?.stop()
        writer.finish()
    }
}
