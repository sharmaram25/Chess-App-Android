package app.ivory.chess.ui.game

import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.MoveNumber
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GameDetailsTest {

    @Test
    fun theClockCountsOnlyTimeAtTheBoard() {
        val clock = PlayClock()
        clock.start(1_000)
        clock.start(3_000) // already running
        assertEquals(4_000L, clock.played(5_000))
        clock.stop(6_000)
        assertEquals(5_000L, clock.played(90_000_000))
        clock.start(90_000_000)
        assertEquals(6_000L, clock.played(90_001_000))
        // A game saved before time was kept has no length to show, however long it is left open.
        val unknown = PlayClock(null)
        unknown.start(0)
        unknown.stop(5_000)
        assertNull(unknown.played(9_000))
    }

    @Test
    fun durationsReadNaturally() {
        assertEquals("0:41", formatDuration(41))
        assertEquals("41:12", formatDuration(41 * 60 + 12))
        assertEquals("1:02:05", formatDuration(3_725))
    }

    @Test
    fun movesAreNumberedAsOnAScoresheet() {
        assertEquals("1. e4", MoveNumber.label(1, Piece.WHITE, "e4"))
        assertEquals("1… e5", MoveNumber.label(2, Piece.BLACK, "e5"))
        assertEquals("14… Qe6", MoveNumber.label(28, Piece.BLACK, "Qe6"))
        // Begun by Black, as from a lesson position.
        assertEquals("1… Ra1", MoveNumber.label(1, Piece.BLACK, "Ra1"))
        assertEquals("2. Kg2", MoveNumber.label(2, Piece.WHITE, "Kg2"))
        assertEquals("2… Ra2", MoveNumber.label(3, Piece.BLACK, "Ra2"))
    }

    @Test
    fun theMoveListKeepsBlacksMovesInBlacksColumn() {
        fun sheet(vararg moves: String, blackBegan: Boolean) = moveItems(moves.toList(), blackBegan).map { it.label }
        assertEquals(listOf("1.", "e4", "e5", "2.", "Nf3", ""), sheet("e4", "e5", "Nf3", blackBegan = false))
        assertEquals(listOf("1.", "…", "Ra1", "2.", "Kg2", "Ra2"), sheet("Ra1", "Kg2", "Ra2", blackBegan = true))
        assertEquals(listOf(1, 2, 3), moveItems(listOf("Ra1", "Kg2", "Ra2"), true).map { it.ply }.filter { it > 0 })
        assertEquals(emptyList<MoveItem>(), moveItems(emptyList(), false))
    }

    @Test
    fun movesAreSpokenInWords() {
        assertEquals("pawn to e4", SpokenMove.of("e4"))
        assertEquals("pawn takes d5", SpokenMove.of("exd5"))
        assertEquals("knight takes f6, check", SpokenMove.of("Nxf6+"))
        assertEquals("knight from b to d7", SpokenMove.of("Nbd7"))
        assertEquals("queen from h4 takes e1", SpokenMove.of("Qh4xe1"))
        assertEquals("castles queen side, checkmate", SpokenMove.of("O-O-O#"))
        assertEquals("pawn takes d8 and becomes a queen, check", SpokenMove.of("exd8=Q+"))
    }

    @Test
    fun anEnPassantCaptureHappensBesideThePawn() {
        val g = ChessGame()
        listOf("e4", "a6", "e5", "d5").forEach { g.playSan(it) }
        assertNull(g.lastRecord?.captureSquare)
        assertEquals(Square.parse("d5"), g.playSan("exd6").captureSquare)
        assertEquals(Square.parse("d6"), g.playSan("cxd6").captureSquare)
    }
}
