package app.ivory.chess.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Random full games checking engine invariants after every single move. */
class FuzzTest {

    @Test
    fun randomGamesKeepInvariants() {
        val rnd = Random(20261211)
        var totalPlies = 0
        val reasons = HashMap<EndReason, Int>()
        repeat(400) {
            val game = ChessGame()
            val fens = mutableListOf(game.toFen())
            while (game.result == null && game.plyCount < 400) {
                val legal = game.legalMoves()
                assertTrue(legal.isNotEmpty())
                val move = legal.random(rnd)
                val record = game.play(move)

                // SAN must parse back to the same move from the previous position.
                val before = game.positionAt(game.plyCount - 1)
                assertEquals(move, San.parse(before, record.san))
                // FEN must round-trip and the incremental hash must match a fresh computation.
                val fen = game.toFen()
                val reparsed = Position.fromFen(fen)
                assertEquals(fen, reparsed.toFen())
                val live = game.positionCopy()
                assertEquals(live.computeHash(), live.hash)
                assertEquals(reparsed.hash, live.hash)
                fens += fen
                totalPlies++
            }
            game.result?.let { reasons.merge(it.reason, 1, Int::plus) }
            // Unwind the whole game and verify each intermediate position.
            for (i in fens.indices.reversed().drop(1)) {
                assertNotNull(game.undo())
                assertEquals(fens[i], game.toFen())
            }
        }
        assertTrue("expected a meaningful number of plies, got $totalPlies", totalPlies > 20_000)
        // Random play should hit every kind of ending at least once over 400 games.
        assertTrue("reasons seen: $reasons", reasons.keys.containsAll(listOf(EndReason.CHECKMATE, EndReason.STALEMATE, EndReason.INSUFFICIENT_MATERIAL)))
    }
}
