package com.satya.rajarani.core

import org.json.JSONArray
import org.json.JSONObject

/** The four chits. Points are what the holder earns in a round. */
enum class Role(val points: Int, val en: String, val hi: String) {
    RAJA(1000, "Raja", "राजा"),
    MANTRI(800, "Mantri", "मंत्री"),
    SIPAHI(500, "Sipahi", "सिपाही"),
    CHOR(0, "Chor", "चोर");
}

enum class Kind { HUMAN, BOT, REMOTE }

enum class Phase { PICK, GUESS, RESULT, GAME_OVER }

enum class Mode { COMPUTER, FRIENDS, ONLINE }

class PlayerInfo(var name: String, var kind: Kind) {
    fun toJson() = JSONObject().put("n", name).put("k", kind.name)

    companion object {
        fun fromJson(o: JSONObject) = PlayerInfo(o.getString("n"), Kind.valueOf(o.getString("k")))
    }
}

/**
 * Complete state of a game. The host/local engine holds the full state; network
 * clients receive a masked copy (see [GameState.viewFor]) where roles they are not
 * allowed to see yet are null.
 */
class GameState(
    val players: MutableList<PlayerInfo>,
    val totalRounds: Int,
) {
    var round = 1
    var phase = Phase.PICK
    /** Role written on the chit lying at table position i. */
    var table = arrayOfNulls<Role>(4)
    /** Seat that took chit i, or -1. */
    var chitOwner = IntArray(4) { -1 }
    /** Role held by each seat (null = unknown / hidden). */
    var roles = arrayOfNulls<Role>(4)
    var picker = 0
    var rajaSeat = -1
    var mantriSeat = -1
    var guessTarget = -1
    /** -1 unknown, 0 wrong, 1 correct. */
    var correct = -1
    val roundScores = mutableListOf<IntArray>()
    var totals = IntArray(4)
    var seq = 0

    fun chitOf(seat: Int): Int = chitOwner.indexOf(seat)

    fun suspects(): List<Int> = (0..3).filter { it != rajaSeat && it != mantriSeat }

    /** Can [viewer] see the role of [seat] right now? viewer -1 = nobody private. */
    fun isVisible(seat: Int, viewer: Int): Boolean = when (phase) {
        Phase.RESULT, Phase.GAME_OVER -> true
        Phase.GUESS -> seat == viewer || seat == rajaSeat || seat == mantriSeat
        Phase.PICK -> seat == viewer
    }

    /** Ranking: seats sorted by total, highest first. */
    fun ranking(): List<Int> = (0..3).sortedByDescending { totals[it] }

    fun toJson(): JSONObject = JSONObject().apply {
        put("players", JSONArray().also { a -> players.forEach { a.put(it.toJson()) } })
        put("total", totalRounds)
        put("round", round)
        put("phase", phase.name)
        put("table", JSONArray().also { a -> table.forEach { a.put(it?.name ?: "") } })
        put("owner", JSONArray().also { a -> chitOwner.forEach { a.put(it) } })
        put("roles", JSONArray().also { a -> roles.forEach { a.put(it?.name ?: "") } })
        put("picker", picker)
        put("raja", rajaSeat)
        put("mantri", mantriSeat)
        put("target", guessTarget)
        put("correct", correct)
        put("scores", JSONArray().also { a ->
            roundScores.forEach { r -> a.put(JSONArray().also { x -> r.forEach { x.put(it) } }) }
        })
        put("totals", JSONArray().also { a -> totals.forEach { a.put(it) } })
        put("seq", seq)
    }

    /** Copy with everything [seat] must not see removed. */
    fun viewFor(seat: Int): GameState {
        val s = fromJson(toJson())
        for (i in 0..3) {
            if (!isVisible(i, seat)) s.roles[i] = null
        }
        for (c in 0..3) {
            val owner = chitOwner[c]
            if (owner < 0 || !isVisible(owner, seat)) s.table[c] = null
        }
        return s
    }

    companion object {
        private fun role(s: String): Role? = if (s.isEmpty()) null else Role.valueOf(s)

        fun fromJson(o: JSONObject): GameState {
            val pa = o.getJSONArray("players")
            val players = MutableList(pa.length()) { PlayerInfo.fromJson(pa.getJSONObject(it)) }
            return GameState(players, o.getInt("total")).apply {
                round = o.getInt("round")
                phase = Phase.valueOf(o.getString("phase"))
                val t = o.getJSONArray("table")
                table = Array(4) { role(t.getString(it)) }
                val ow = o.getJSONArray("owner")
                chitOwner = IntArray(4) { ow.getInt(it) }
                val r = o.getJSONArray("roles")
                roles = Array(4) { role(r.getString(it)) }
                picker = o.getInt("picker")
                rajaSeat = o.getInt("raja")
                mantriSeat = o.getInt("mantri")
                guessTarget = o.getInt("target")
                correct = o.getInt("correct")
                val sc = o.getJSONArray("scores")
                for (i in 0 until sc.length()) {
                    val row = sc.getJSONArray(i)
                    roundScores.add(IntArray(4) { row.getInt(it) })
                }
                val to = o.getJSONArray("totals")
                totals = IntArray(4) { to.getInt(it) }
                seq = o.getInt("seq")
            }
        }
    }
}
