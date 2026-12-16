package com.satya.rajarani.net

import com.satya.rajarani.core.Bi
import org.json.JSONObject

/** One connected player, seen from the host. Same idea for Wi-Fi sockets and internet rooms. */
interface Link {
    var tag: Int
    fun send(msg: JSONObject)
    fun close()
}

/** What the host's network layer reports. All calls arrive on the main thread. */
interface HostEvents {
    fun onConnect(link: Link)
    fun onMessage(link: Link, msg: JSONObject)
    fun onClosed(link: Link)
}

/** The host side of a room: a Wi-Fi server or an internet room. */
interface HostTransport {
    /** What friends need to join: IP addresses for Wi-Fi, the room code for internet. */
    val address: String

    /** Opens the room in the background; [done] is called on the main thread. */
    fun open(roomName: String, done: (Bi?) -> Unit)
    fun stopAccepting()
    fun close()
}

/** What a joining player's network layer reports. All calls arrive on the main thread. */
interface ClientEvents {
    fun onConnected()
    fun onFailed(why: Bi)
    fun onMessage(msg: JSONObject)
    fun onClosed()
}

interface ClientTransport {
    fun connect()
    fun send(msg: JSONObject)
    fun close()
}
