package com.satya.rajarani.core

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** One finished game, kept for the scoreboard screen. */
class GameRecord(
    val time: Long,
    val mode: Mode,
    val names: List<String>,
    val totals: IntArray,
    val rounds: Int,
    /** Seat of this device's player, -1 when several people shared the phone. */
    val mySeat: Int,
) {
    val winner: Int get() = (0..3).maxBy { totals[it] }
    val iWon: Boolean get() = mySeat >= 0 && totals[mySeat] == totals.max()

    fun toJson() = JSONObject()
        .put("t", time).put("m", mode.name).put("r", rounds).put("me", mySeat)
        .put("n", JSONArray(names))
        .put("s", JSONArray().also { a -> totals.forEach { a.put(it) } })

    companion object {
        fun fromJson(o: JSONObject): GameRecord {
            val n = o.getJSONArray("n")
            val s = o.getJSONArray("s")
            return GameRecord(
                o.getLong("t"), Mode.valueOf(o.getString("m")),
                List(n.length()) { n.getString(it) }, IntArray(s.length()) { s.getInt(it) },
                o.getInt("r"), o.getInt("me"),
            )
        }
    }
}

object Prefs {
    private const val MAX_HISTORY = 50
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.getSharedPreferences("rajarani", Context.MODE_PRIVATE)
    }

    var playerName: String
        get() = sp.getString("name", "") ?: ""
        set(v) = sp.edit().putString("name", v.trim()).apply()

    var sound: Boolean
        get() = sp.getBoolean("sound", true)
        set(v) = sp.edit().putBoolean("sound", v).apply()

    var vibration: Boolean
        get() = sp.getBoolean("vibe", true)
        set(v) = sp.edit().putBoolean("vibe", v).apply()

    var rounds: Int
        get() = sp.getInt("rounds", 10)
        set(v) = sp.edit().putInt("rounds", v).apply()

    var friendNames: List<String>
        get() {
            val s = sp.getString("friends", null) ?: return emptyList()
            val a = JSONArray(s)
            return List(a.length()) { a.getString(it) }
        }
        set(v) = sp.edit().putString("friends", JSONArray(v).toString()).apply()

    fun history(): List<GameRecord> {
        val a = JSONArray(sp.getString("history", "[]"))
        return List(a.length()) { GameRecord.fromJson(a.getJSONObject(it)) }
    }

    fun addRecord(r: GameRecord) {
        val list = (listOf(r) + history()).take(MAX_HISTORY)
        val a = JSONArray().also { arr -> list.forEach { arr.put(it.toJson()) } }
        sp.edit().putString("history", a.toString())
            .putInt("played", gamesPlayed + 1)
            .putInt("wins", wins + if (r.iWon) 1 else 0)
            .putInt("best", maxOf(bestScore, if (r.mySeat >= 0) r.totals[r.mySeat] else r.totals.max()))
            .apply()
    }

    val gamesPlayed get() = sp.getInt("played", 0)
    val wins get() = sp.getInt("wins", 0)
    val bestScore get() = sp.getInt("best", 0)

    fun clearHistory() {
        sp.edit().remove("history").remove("played").remove("wins").remove("best").apply()
    }
}
