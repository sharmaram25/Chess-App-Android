package app.ivory.chess.ui.board

import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PieceTrackerTest {
    private fun sq(n: String) = Square.parse(n)

    @Test
    fun movedPieceKeepsIdentity() {
        val game = ChessGame()
        val tracker = PieceTracker()
        val before = tracker.fresh(game.board())
        val knight = before.first { it.square == sq("g1") }
        val rec = game.playSan("Nf3")
        val after = tracker.update(before, game.board(), PieceTracker.forwardHints(rec.move))
        assertEquals(sq("f3"), after.first { it.id == knight.id }.square)
        assertEquals(before.map { it.id }.toSet(), after.map { it.id }.toSet())
    }

    @Test
    fun castlingMovesRookIdentity() {
        val game = ChessGame("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        val tracker = PieceTracker()
        val before = tracker.fresh(game.board())
        val rook = before.first { it.square == sq("h1") }
        val rec = game.playSan("O-O")
        val after = tracker.update(before, game.board(), PieceTracker.forwardHints(rec.move))
        assertEquals(sq("f1"), after.first { it.id == rook.id }.square)
    }

    @Test
    fun captureRemovesVictimAndPromotionKeepsPawnId() {
        val game = ChessGame("1r5k/P7/8/8/8/8/8/K7 w - - 0 1")
        val tracker = PieceTracker()
        val before = tracker.fresh(game.board())
        val pawn = before.first { it.square == sq("a7") }
        val victim = before.first { it.square == sq("b8") }
        val rec = game.play(game.findMove(sq("a7"), sq("b8"), Piece.QUEEN)!!)
        val after = tracker.update(before, game.board(), PieceTracker.forwardHints(rec.move))
        val promoted = after.first { it.id == pawn.id }
        assertEquals(sq("b8"), promoted.square)
        assertEquals(Piece.of(Piece.WHITE, Piece.QUEEN), promoted.piece)
        assertTrue(after.none { it.id == victim.id })
    }

    @Test
    fun undoGlidesBackAndRestoresCapturedPiece() {
        val game = ChessGame()
        val tracker = PieceTracker()
        var pieces = tracker.fresh(game.board())
        listOf("e4", "d5", "exd5").forEach { san ->
            val rec = game.playSan(san)
            pieces = tracker.update(pieces, game.board(), PieceTracker.forwardHints(rec.move))
        }
        val capturer = pieces.first { it.square == sq("d5") }
        val rec = game.undo()!!
        pieces = tracker.update(pieces, game.board(), PieceTracker.backwardHints(rec.move))
        assertEquals(sq("e4"), pieces.first { it.id == capturer.id }.square)
        assertEquals(Piece.of(Piece.BLACK, Piece.PAWN), pieces.first { it.square == sq("d5") }.piece)
        assertEquals(32, pieces.size)
    }

    @Test
    fun boardMatchesTrackedPiecesAlways() {
        val game = ChessGame()
        val tracker = PieceTracker()
        var pieces = tracker.fresh(game.board())
        val rnd = kotlin.random.Random(3)
        repeat(120) {
            if (game.result != null) return@repeat
            val rec = game.play(game.legalMoves().random(rnd))
            pieces = tracker.update(pieces, game.board(), PieceTracker.forwardHints(rec.move))
            val board = game.board()
            assertEquals(board.count { it != 0 }, pieces.size)
            pieces.forEach { assertEquals(board[it.square], it.piece) }
            assertEquals(pieces.size, pieces.map { it.id }.toSet().size)
        }
    }
}
