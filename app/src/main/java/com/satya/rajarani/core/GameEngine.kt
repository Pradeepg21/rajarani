package com.satya.rajarani.core

import kotlin.random.Random

/**
 * Pure game rules. Every action validates its input and returns true when the
 * state changed.
 *
 * Round flow: chits are shuffled on the table, each player picks one in turn
 * (starting player rotates every round). The Raja and Mantri then reveal
 * themselves and the Mantri must find the Chor among the two remaining players.
 * Correct guess: Mantri keeps 800, Chor gets 0. Wrong guess: Chor steals the 800.
 */
class GameEngine(val state: GameState, private val random: Random = Random.Default) {

    init {
        deal()
    }

    private fun deal() = with(state) {
        table = Role.entries.shuffled(random).toTypedArray()
        chitOwner = IntArray(4) { -1 }
        roles = arrayOfNulls(4)
        rajaSeat = -1
        mantriSeat = -1
        guessTarget = -1
        correct = -1
        picker = (round - 1) % 4
        phase = Phase.PICK
        seq++
    }

    fun freeChits(): List<Int> = (0..3).filter { state.chitOwner[it] < 0 }

    fun pick(seat: Int, chit: Int): Boolean = with(state) {
        if (phase != Phase.PICK || seat != picker || chit !in 0..3 || chitOwner[chit] >= 0) return false
        chitOwner[chit] = seat
        roles[seat] = table[chit]
        if (chitOwner.all { it >= 0 }) {
            rajaSeat = roles.indexOf(Role.RAJA)
            mantriSeat = roles.indexOf(Role.MANTRI)
            phase = Phase.GUESS
        } else {
            var p = (picker + 1) % 4
            while (chitOf(p) >= 0) p = (p + 1) % 4
            picker = p
        }
        seq++
        true
    }

    fun guess(seat: Int, target: Int): Boolean = with(state) {
        if (phase != Phase.GUESS || seat != mantriSeat || target !in suspects()) return false
        guessTarget = target
        val ok = roles[target] == Role.CHOR
        correct = if (ok) 1 else 0
        val pts = IntArray(4) { s ->
            when (roles[s]) {
                Role.RAJA -> 1000
                Role.SIPAHI -> 500
                Role.MANTRI -> if (ok) 800 else 0
                Role.CHOR -> if (ok) 0 else 800
                null -> 0
            }
        }
        roundScores.add(pts)
        for (i in 0..3) totals[i] += pts[i]
        phase = Phase.RESULT
        seq++
        true
    }

    fun next(): Boolean = with(state) {
        if (phase != Phase.RESULT) return false
        if (round >= totalRounds) {
            phase = Phase.GAME_OVER
            seq++
        } else {
            round++
            deal()
        }
        true
    }

    /** Computer player's choice of chit: any free one. */
    fun botChit(): Int = freeChits().random(random)

    /** Computer Mantri's guess: no information to go on, so a fair coin. */
    fun botGuess(): Int = state.suspects().random(random)
}
