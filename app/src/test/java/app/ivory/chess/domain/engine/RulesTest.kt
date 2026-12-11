package app.ivory.chess.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {

    private fun game(fen: String = Position.START_FEN) = ChessGame(fen)
    private fun sq(name: String) = Square.parse(name)

    // ---------------------------------------------------------------- castling

    @Test
    fun castlingBothSidesWhenClear() {
        val g = game("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        val targets = g.legalMovesFrom(sq("e1")).filter { it.isCastle }.map { Square.name(it.to) }.toSet()
        assertEquals(setOf("g1", "c1"), targets)
        val rec = g.playSan("O-O")
        assertEquals("O-O", rec.san)
        assertEquals(Piece.of(Piece.WHITE, Piece.ROOK), g.pieceAt(sq("f1")))
        assertEquals(Piece.of(Piece.WHITE, Piece.KING), g.pieceAt(sq("g1")))
        assertEquals(Piece.NONE, g.pieceAt(sq("h1")))
    }

    @Test
    fun cannotCastleOutOfCheck() {
        val g = game("r3k2r/8/8/8/8/8/4r3/R3K2R w KQkq - 0 1")
        assertTrue(g.legalMovesFrom(sq("e1")).none { it.isCastle })
    }

    @Test
    fun cannotCastleThroughAttackedSquare() {
        // Black rook on f8 attacks f1: kingside is illegal, queenside still fine.
        val g = game("4kr2/8/8/8/8/8/8/R3K2R w KQ - 0 1")
        val castles = g.legalMovesFrom(sq("e1")).filter { it.isCastle }.map { Square.name(it.to) }
        assertEquals(listOf("c1"), castles)
    }

    @Test
    fun cannotCastleIntoCheck() {
        val g = game("4k1r1/8/8/8/8/8/8/4K2R w K - 0 1")
        assertTrue(g.legalMovesFrom(sq("e1")).none { it.isCastle })
    }

    @Test
    fun queensideAllowedWhenOnlyB1Attacked() {
        // b1 may be attacked; only e1, d1, c1 must be safe.
        val g = game("1r2k3/8/8/8/8/8/8/R3K3 w Q - 0 1")
        assertTrue(g.legalMovesFrom(sq("e1")).any { it.isCastle && Square.name(it.to) == "c1" })
    }

    @Test
    fun cannotCastleThroughPieces() {
        val g = game("r3k2r/8/8/8/8/8/8/RN2K1NR w KQkq - 0 1")
        assertTrue(g.legalMovesFrom(sq("e1")).none { it.isCastle })
    }

    @Test
    fun castlingRightsLostAfterKingOrRookMoves() {
        val g = game("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        g.playSan("Rh2"); g.playSan("Ra7"); g.playSan("Rh1"); g.playSan("Ra8")
        // Rook returned, but rights are gone forever.
        assertTrue(g.toFen().contains(" w Qk "))
        assertTrue(g.legalMovesFrom(sq("e1")).none { it.isCastle && Square.name(it.to) == "g1" })
        g.playSan("Ke2"); g.playSan("Ke7"); g.playSan("Ke1"); g.playSan("Ke8")
        assertTrue(g.toFen().contains(" w - "))
    }

    @Test
    fun castlingRightsLostWhenRookIsCaptured() {
        val g = game("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        g.playSan("Rxa8+")
        assertTrue(g.toFen().contains(" Kk "))
    }

    // ---------------------------------------------------------------- en passant

    @Test
    fun enPassantOnlyImmediately() {
        val g = game()
        listOf("e4", "a6", "e5", "d5").forEach { g.playSan(it) }
        val ep = g.legalMovesFrom(sq("e5")).firstOrNull { it.isEnPassant }
        assertNotNull(ep)
        assertEquals("exd6", g.playSan("exd6").san)
        assertEquals(Piece.NONE, g.pieceAt(sq("d5")))

        val g2 = game()
        listOf("e4", "a6", "e5", "d5", "Nf3", "Nf6").forEach { g2.playSan(it) }
        assertTrue("en passant expired", g2.legalMovesFrom(sq("e5")).none { it.isEnPassant })
    }

    @Test
    fun enPassantThatExposesKingIsIllegal() {
        // Capturing en passant would remove both pawns from the 5th rank, exposing the king to the rook.
        val g = game("8/8/8/KPp4r/8/8/8/7k w - c6 0 1")
        assertTrue(g.legalMovesFrom(sq("b5")).none { it.isEnPassant })
    }

    @Test
    fun enPassantUndoRestoresCapturedPawn() {
        val g = game()
        listOf("e4", "a6", "e5", "d5", "exd6").forEach { g.playSan(it) }
        g.undo()
        assertEquals(Piece.of(Piece.BLACK, Piece.PAWN), g.pieceAt(sq("d5")))
        assertEquals(Piece.of(Piece.WHITE, Piece.PAWN), g.pieceAt(sq("e5")))
        assertTrue(g.legalMovesFrom(sq("e5")).any { it.isEnPassant })
    }

    // ---------------------------------------------------------------- promotion

    @Test
    fun promotionOffersFourPieces() {
        val g = game("8/P6k/8/8/8/8/8/K7 w - - 0 1")
        val promos = g.legalMovesFrom(sq("a7")).map { it.promotion }.toSet()
        assertEquals(setOf(Piece.QUEEN, Piece.ROOK, Piece.BISHOP, Piece.KNIGHT), promos)
        val rec = g.play(g.findMove(sq("a7"), sq("a8"), Piece.KNIGHT)!!)
        assertEquals("a8=N", rec.san)
        assertEquals(Piece.of(Piece.WHITE, Piece.KNIGHT), g.pieceAt(sq("a8")))
        g.undo()
        assertEquals(Piece.of(Piece.WHITE, Piece.PAWN), g.pieceAt(sq("a7")))
    }

    @Test
    fun capturePromotionWithCheck() {
        val g = game("1r5k/P7/8/8/8/8/8/K7 w - - 0 1")
        assertEquals("axb8=Q+", g.play(g.findMove(sq("a7"), sq("b8"), Piece.QUEEN)!!).san)
    }

    // ---------------------------------------------------------------- endings

    @Test
    fun foolsMateIsCheckmate() {
        val g = game()
        listOf("f3", "e5", "g4").forEach { g.playSan(it) }
        assertEquals("Qh4#", g.playSan("Qh4").san)
        assertEquals(GameResult(EndReason.CHECKMATE, Piece.BLACK), g.result)
        assertTrue(g.legalMoves().isEmpty())
        assertEquals("0-1", g.result!!.pgnToken)
    }

    @Test
    fun stalemate() {
        val g = game("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertEquals(GameResult(EndReason.STALEMATE, null), g.result)
    }

    @Test
    fun stalemateReachedByMove() {
        val g = game("7k/8/6K1/8/8/8/8/5Q2 w - - 0 1")
        g.playSan("Qf7")
        assertEquals(EndReason.STALEMATE, g.result?.reason)
    }

    @Test
    fun insufficientMaterial() {
        assertEquals(EndReason.INSUFFICIENT_MATERIAL, game("8/8/4k3/8/8/3K4/8/8 w - - 0 1").result?.reason)
        assertEquals(EndReason.INSUFFICIENT_MATERIAL, game("8/8/4k3/8/8/3KN3/8/8 w - - 0 1").result?.reason)
        assertEquals(EndReason.INSUFFICIENT_MATERIAL, game("8/8/4kb2/8/8/3KB3/8/8 w - - 0 1").result?.reason) // same-colour bishops
        assertNull(game("8/8/4k1b1/8/8/3KB3/8/8 w - - 0 1").result) // opposite-colour bishops can mate
        assertNull(game("8/8/4k3/8/8/3KNN2/8/8 w - - 0 1").result)
        assertNull(game("8/8/4k3/8/8/3K4/3P4/8 w - - 0 1").result)
        assertNull(game("8/8/4kn2/8/8/3KB3/8/8 w - - 0 1").result)
    }

    @Test
    fun insufficientMaterialAfterCapture() {
        val g = game("8/8/4k3/8/3r4/3KN3/8/8 w - - 0 1")
        assertNull(g.result)
        g.playSan("Kxd4")
        assertEquals(EndReason.INSUFFICIENT_MATERIAL, g.result?.reason)
    }

    @Test
    fun threefoldRepetition() {
        val g = game()
        val shuffle = listOf("Nf3", "Nf6", "Ng1", "Ng8")
        shuffle.forEach { g.playSan(it) } // start position occurs a 2nd time
        assertNull(g.result)
        shuffle.forEach { g.playSan(it) } // 3rd time
        assertEquals(EndReason.THREEFOLD_REPETITION, g.result?.reason)
        g.undo()
        assertNull(g.result)
    }

    @Test
    fun repetitionRequiresSameSideToMove() {
        // Same placement with a different side to move is a different position.
        val g = game("4k3/8/8/8/8/8/8/R3K3 w - - 0 1")
        listOf("Ra2", "Kd8", "Ra1", "Ke8", "Ra2", "Kd8", "Ra1").forEach { g.playSan(it) }
        assertNull(g.result)
        g.playSan("Ke8")
        assertEquals(EndReason.THREEFOLD_REPETITION, g.result?.reason)
    }

    @Test
    fun fiftyMoveRule() {
        val g = game("8/8/4k3/8/8/3K4/8/R7 w - - 99 80")
        assertNull(g.result)
        g.playSan("Ra2")
        assertEquals(EndReason.FIFTY_MOVE_RULE, g.result?.reason)
    }

    @Test
    fun fiftyMoveCounterResetsOnPawnMoveAndCapture() {
        val g = game("8/8/4k3/8/8/3K4/P7/r7 w - - 98 80")
        g.playSan("a4")
        assertTrue(g.toFen().contains(" 0 80"))
    }

    @Test
    fun checkmateBeatsFiftyMoveRule() {
        // The 100th half-move delivers mate: mate stands.
        val g = game("7k/8/6K1/8/8/8/8/R7 w - - 99 80")
        g.playSan("Ra8")
        assertEquals(EndReason.CHECKMATE, g.result?.reason)
    }

    @Test
    fun resignationAndUndo() {
        val g = game()
        g.playSan("e4")
        g.resign(Piece.BLACK)
        assertEquals(GameResult(EndReason.RESIGNATION, Piece.WHITE), g.result)
        g.undo()
        assertNull(g.result)
    }

    // ---------------------------------------------------------------- legality

    @Test
    fun pinnedPieceCannotMove() {
        val g = game("4k3/4r3/8/8/8/8/4N3/4K3 w - - 0 1")
        assertTrue(g.legalMovesFrom(sq("e2")).isEmpty())
    }

    @Test
    fun mustAnswerCheck() {
        // Back-rank check: the king has no squares, so only capturing or blocking with the knight is legal.
        val g = game("4k3/8/8/8/8/1N6/3PPP2/r3K3 w - - 0 1")
        assertEquals(setOf("b3a1", "b3c1"), g.legalMoves().map { it.uci() }.toSet())
    }

    @Test
    fun backRankMateDetected() {
        assertEquals(EndReason.CHECKMATE, game("4k3/8/8/8/8/8/3PPP2/r3K3 w - - 0 1").result?.reason)
    }

    @Test
    fun doubleCheckOnlyKingMoves() {
        // Rook on e8 and knight on d3 both give check; capturing the knight with the rook is not enough.
        val g = game("4r1k1/8/8/8/8/3n3R/8/4K3 w - - 0 1")
        assertTrue(g.inCheck())
        assertTrue(g.legalMoves().isNotEmpty())
        assertTrue(g.legalMoves().all { Piece.type(g.pieceAt(it.from)) == Piece.KING })
    }

    @Test
    fun invalidFenRejected() {
        assertThrows(IllegalArgumentException::class.java) { Position.fromFen("8/8/8/8/8/8/8/8 w - - 0 1") }
        assertThrows(IllegalArgumentException::class.java) { Position.fromFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP w KQkq - 0 1") }
        assertThrows(IllegalArgumentException::class.java) { Position.fromFen("Pnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1") }
        // Side not to move in check.
        assertThrows(IllegalArgumentException::class.java) { Position.fromFen("4k2R/8/8/8/8/8/8/4K3 w - - 0 1") }
        assertThrows(IllegalArgumentException::class.java) { Position.fromFen("rnbqkbnr/pppppppp/9/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1") }
    }

    @Test
    fun fenRoundTrip() {
        val fens = listOf(
            Position.START_FEN,
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
            "rnbqkbnr/ppp1p1pp/8/3pPp2/8/8/PPPP1PPP/RNBQKBNR w KQkq f6 0 3",
            "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
        )
        for (fen in fens) assertEquals(fen, Position.fromFen(fen).toFen())
    }

    @Test
    fun enPassantSquareOnlyRecordedWhenCapturePossible() {
        val g = game()
        g.playSan("e4")
        assertTrue(g.toFen().contains(" b KQkq - "))
        listOf("d5", "e5", "f5").forEach { g.playSan(it) }
        assertTrue(g.toFen().contains(" w KQkq f6 "))
    }

    // ---------------------------------------------------------------- undo / redo

    @Test
    fun undoRedoRestoresExactState() {
        val g = game()
        val line = listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Bxc6", "dxc6", "O-O")
        val fens = mutableListOf(g.toFen())
        line.forEach { g.playSan(it); fens += g.toFen() }
        for (i in line.indices.reversed()) {
            g.undo()
            assertEquals(fens[i], g.toFen())
        }
        assertFalse(g.canUndo)
        for (i in line.indices) {
            g.redo()
            assertEquals(fens[i + 1], g.toFen())
        }
        assertFalse(g.canRedo)
    }

    @Test
    fun newMoveClearsRedo() {
        val g = game()
        g.playSan("e4"); g.playSan("e5")
        g.undo()
        assertTrue(g.canRedo)
        g.playSan("c5")
        assertFalse(g.canRedo)
    }

    @Test
    fun positionAtReplaysHistory() {
        val g = game()
        listOf("d4", "d5", "c4").forEach { g.playSan(it) }
        assertEquals(Position.START_FEN, g.positionAt(0).toFen())
        assertEquals("rnbqkbnr/pppppppp/8/8/3P4/8/PPP1PPPP/RNBQKBNR b KQkq - 0 1", g.positionAt(1).toFen())
        assertEquals(g.toFen(), g.positionAt(3).toFen())
    }

    @Test
    fun illegalMoveRejected() {
        val g = game()
        assertThrows(IllegalArgumentException::class.java) { g.play(Move.of(sq("e2"), sq("e5"))) }
        assertNull(g.findMove(sq("e1"), sq("e2")))
    }

    @Test
    fun capturesTracked() {
        val g = game()
        listOf("e4", "d5", "exd5", "Qxd5").forEach { g.playSan(it) }
        assertEquals(listOf(Piece.of(Piece.BLACK, Piece.PAWN)), g.capturedBy(Piece.WHITE))
        assertEquals(listOf(Piece.of(Piece.WHITE, Piece.PAWN)), g.capturedBy(Piece.BLACK))
    }
}
