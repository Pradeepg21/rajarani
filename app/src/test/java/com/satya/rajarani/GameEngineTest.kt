package com.satya.rajarani

import com.satya.rajarani.core.GameEngine
import com.satya.rajarani.core.GameState
import com.satya.rajarani.core.Kind
import com.satya.rajarani.core.Phase
import com.satya.rajarani.core.PlayerInfo
import com.satya.rajarani.core.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {
    private fun engine(rounds: Int = 3, seed: Int = 1) =
        GameEngine(GameState(MutableList(4) { PlayerInfo("P$it", Kind.HUMAN) }, rounds), Random(seed))

    private fun pickAll(e: GameEngine) {
        while (e.state.phase == Phase.PICK) assertTrue(e.pick(e.state.picker, e.freeChits().first()))
    }

    @Test fun everyoneGetsOneDifferentRole() {
        val e = engine()
        pickAll(e)
        assertEquals(Phase.GUESS, e.state.phase)
        assertEquals(Role.entries.toSet(), e.state.roles.filterNotNull().toSet())
    }

    @Test fun onlyThePickerMayPickAndOnlyFreeChits() {
        val e = engine()
        val p = e.state.picker
        assertFalse(e.pick((p + 1) % 4, 0))
        assertTrue(e.pick(p, 0))
        assertFalse(e.pick(e.state.picker, 0))
    }

    @Test fun correctGuessScoring() {
        val e = engine()
        pickAll(e)
        val s = e.state
        val chor = s.roles.indexOf(Role.CHOR)
        assertFalse(e.guess(s.rajaSeat, chor)) // only the Mantri guesses
        assertTrue(e.guess(s.mantriSeat, chor))
        val pts = s.roundScores.last()
        assertEquals(1, s.correct)
        assertEquals(1000, pts[s.rajaSeat])
        assertEquals(800, pts[s.mantriSeat])
        assertEquals(500, pts[s.roles.indexOf(Role.SIPAHI)])
        assertEquals(0, pts[chor])
    }

    @Test fun wrongGuessChorStealsMantriPoints() {
        val e = engine(seed = 7)
        pickAll(e)
        val s = e.state
        val sipahi = s.roles.indexOf(Role.SIPAHI)
        assertTrue(e.guess(s.mantriSeat, sipahi))
        val pts = s.roundScores.last()
        assertEquals(0, s.correct)
        assertEquals(0, pts[s.mantriSeat])
        assertEquals(800, pts[s.roles.indexOf(Role.CHOR)])
    }

    @Test fun fullGameEndsAfterLastRoundAndStarterRotates() {
        val e = engine(rounds = 5)
        repeat(5) { r ->
            assertEquals(r % 4, e.state.picker)
            pickAll(e)
            e.guess(e.state.mantriSeat, e.state.suspects().first())
            assertEquals(2300, e.state.roundScores.last().sum())
            e.next()
        }
        assertEquals(Phase.GAME_OVER, e.state.phase)
        assertEquals(5 * 2300, e.state.totals.sum())
    }
}
