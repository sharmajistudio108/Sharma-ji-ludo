package com.example

import com.example.ludo.GameMode
import com.example.ludo.LudoBoardGeometry
import com.example.ludo.LudoEngine
import com.example.ludo.TurnPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LudoEngineTest {

    @Test
    fun `52 outer track cells are unique and valid`() {
        assertEquals(52, LudoBoardGeometry.OUTER_TRACK.size)
        assertEquals(52, LudoBoardGeometry.OUTER_TRACK.toSet().size)
        assertTrue(LudoBoardGeometry.OUTER_TRACK.all { (c, r) -> c in 0..14 && r in 0..14 })
    }

    @Test
    fun `token deploys on six and captures opponent on non-safe tile`() {
        val initial = LudoEngine.createOfflineMatch(
            mode = GameMode.PASS_AND_PLAY,
            playerNames = listOf("Aarav", "Priya"),
            playerAvatars = listOf("crown", "lion"),
            playerCount = 2,
        )
        // Seat 0 (RED) rolls 6 -> can move any token from -1 to 0
        val afterRoll6 = LudoEngine.applyDiceRoll(initial, 6)
        assertEquals(TurnPhase.MOVE, afterRoll6.turnPhase)
        val legal = LudoEngine.legalTokensForMove(afterRoll6, 0, 6)
        assertEquals(listOf(0, 1, 2, 3), legal)

        val deployOutcome = LudoEngine.applyTokenMove(afterRoll6, 0)!!
        assertEquals(0, deployOutcome.nextState.tokensForSeat(0)[0])
        assertEquals(0, deployOutcome.nextState.currentTurnSeat) // Bonus roll on 6

        // Roll 1 to move RED token 0 to relPos = 1 (globalIdx = 1, non-safe)
        val afterRoll1 = LudoEngine.applyDiceRoll(deployOutcome.nextState, 1)
        val stepOutcome = LudoEngine.applyTokenMove(afterRoll1, 0)!!
        assertEquals(1, stepOutcome.nextState.tokensForSeat(0)[0])
        assertEquals(2, stepOutcome.nextState.currentTurnSeat) // Turn passes to YELLOW (seat 2)

        // Move YELLOW token 0 to globalIdx = 1 (relPos for YELLOW = 27)
        val customState = stepOutcome.nextState.copy(
            currentTurnSeat = 2,
            turnPhase = TurnPhase.MOVE,
            diceValue = 2,
            tokenPositions = stepOutcome.nextState.tokenPositions.toMutableList().apply {
                this[2 * 4 + 0] = 25 // 25 + 2 = 27 -> (26 + 27) % 52 = 1!
            },
        )
        val captureOutcome = LudoEngine.applyTokenMove(customState, 0)!!
        assertEquals(1, captureOutcome.capturedCount)
        assertEquals(-1, captureOutcome.nextState.tokensForSeat(0)[0]) // RED sent back to base!
        assertEquals(2, captureOutcome.nextState.currentTurnSeat) // Bonus roll on capture!
    }

    @Test
    fun `three consecutive sixes forfeit turn`() {
        val state = LudoEngine.createOfflineMatch(
            mode = GameMode.PASS_AND_PLAY,
            playerNames = listOf("P1", "P2"),
            playerAvatars = listOf("crown", "lion"),
            playerCount = 2,
        ).copy(consecutiveSixes = 2, turnPhase = TurnPhase.ROLL)

        val forfeited = LudoEngine.applyDiceRoll(state, 6)
        assertEquals(2, forfeited.currentTurnSeat)
        assertEquals(0, forfeited.consecutiveSixes)
        assertEquals(TurnPhase.ROLL, forfeited.turnPhase)
        assertFalse(forfeited.isFinished)
    }
}
