package com.satya.rajarani

import com.satya.rajarani.core.Bi
import com.satya.rajarani.net.ClientEvents
import com.satya.rajarani.net.Cloud
import com.satya.rajarani.net.CloudHost
import com.satya.rajarani.net.CloudJoin
import com.satya.rajarani.net.HostEvents
import com.satya.rajarani.net.Link
import com.satya.rajarani.net.Rtdb
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Exercises internet play against a Realtime Database REST endpoint.
 * Runs only when RR_RTDB is set, e.g. RR_RTDB=http://127.0.0.1:9123 (a local stand-in) or a real database URL.
 */
class CloudTransportTest {
    private val url = System.getenv("RR_RTDB") ?: ""
    private val mainThread = Executors.newSingleThreadExecutor()
    private val post: (Runnable) -> Unit = { mainThread.execute(it) }

    private class HostLog : HostEvents {
        val q = LinkedBlockingQueue<Pair<String, Any?>>()
        override fun onConnect(link: Link) { q.put("connect" to link) }
        override fun onMessage(link: Link, msg: JSONObject) { q.put("msg" to (link to msg)) }
        override fun onClosed(link: Link) { q.put("closed" to link) }
    }

    private class ClientLog : ClientEvents {
        val q = LinkedBlockingQueue<Pair<String, Any?>>()
        override fun onConnected() { q.put("connected" to null) }
        override fun onFailed(why: Bi) { q.put("failed" to why) }
        override fun onMessage(msg: JSONObject) { q.put("msg" to msg) }
        override fun onClosed() { q.put("closed" to null) }
    }

    private fun <T> LinkedBlockingQueue<T>.next(): T = poll(10, TimeUnit.SECONDS) ?: throw AssertionError("timed out waiting for an event")

    @Suppress("UNCHECKED_CAST")
    private fun pair(x: Any?) = x as Pair<Link, JSONObject>

    private fun msg(t: String, n: Int = 0) = JSONObject().put("t", t).put("n", n)

    @Test
    fun roomCodeGame() {
        assumeTrue("set RR_RTDB to run", url.isNotEmpty())
        val db = Rtdb(url)

        // Host opens a room
        val hostLog = HostLog()
        val host = CloudHost(db, hostLog, post, 1)
        val opened = LinkedBlockingQueue<Any>()
        mainThread.execute { host.open("Asha - Raja Mantri") { opened.put(it ?: "ok") } }
        assertEquals("ok", opened.next())
        val code = host.address
        assertEquals(6, code.length)
        assertNotNull(Cloud.cleanCode(code.lowercase()))
        assertNotNull(db.get("rooms/$code/meta"))

        // Wrong code is reported
        val badLog = ClientLog()
        CloudJoin(db, "ZZZZZZ", badLog, post, 1).connect()
        val bad = badLog.q.next()
        assertEquals("failed", bad.first)
        assertTrue((bad.second as Bi).en.contains("not found"))

        // Two players join
        val aLog = ClientLog(); val a = CloudJoin(db, code.lowercase(), aLog, post, 1)
        val bLog = ClientLog(); val b = CloudJoin(db, code, bLog, post, 1)
        a.connect(); assertEquals("connected", aLog.q.next().first)
        b.connect(); assertEquals("connected", bLog.q.next().first)

        a.send(msg("hello", 1))
        assertEquals("connect", hostLog.q.next().first)
        val (linkA, hello) = pair(hostLog.q.next().second)
        assertEquals("hello", hello.getString("t"))

        b.send(msg("hello", 2))
        assertEquals("connect", hostLog.q.next().first)
        val linkB = pair(hostLog.q.next().second).first

        // Host -> one player only, in order
        for (i in 0 until 15) linkA.send(msg("state", i))
        for (i in 0 until 15) {
            val e = aLog.q.next()
            assertEquals("msg", e.first)
            assertEquals(i, (e.second as JSONObject).getInt("n"))
        }
        linkB.send(msg("welcome", 99))
        assertEquals(99, (bLog.q.next().second as JSONObject).getInt("n"))
        assertNull("A must not see B's messages", aLog.q.poll(1, TimeUnit.SECONDS))

        // Player -> host, in order
        for (i in 0 until 10) a.send(msg("pick", i))
        for (i in 0 until 10) {
            val (l, m) = pair(hostLog.q.next().second)
            assertTrue(l === linkA)
            assertEquals(i, m.getInt("n"))
        }

        // B leaves -> host is told
        b.close()
        val left = hostLog.q.next()
        assertEquals("closed", left.first)
        assertTrue(left.second === linkB)

        // Host closes -> room deleted, A is told the connection ended
        linkA.send(msg("end"))
        assertEquals("end", (aLog.q.next().second as JSONObject).getString("t"))
        mainThread.execute { host.close() }
        assertEquals("closed", aLog.q.next().first)
        Thread.sleep(500)
        assertNull(db.get("rooms/$code"))
        a.close()
    }
}
