package app.ivory.chess.domain.bot

import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.EndReason
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import app.ivory.chess.domain.engine.San
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SearchTest {

    private fun best(fen: String, depth: Int = 4, quiescence: Boolean = true): String {
        val position = Position.fromFen(fen)
        val result = SearchEngine().search(position, SearchLimits(maxDepth = depth, quiescence = quiescence, timeLimitMs = 20_000), Random(1))
        return San.of(position, result.move)
    }

    @Test
    fun findsMateInOne() {
        assertEquals("Ra8#", best("6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1", depth = 2))
    }

    @Test
    fun findsBackRankMateForBlack() {
        assertEquals("Ra1#", best("r5k1/5ppp/8/8/8/8/5PPP/6K1 b - - 0 1", depth = 2))
    }

    @Test
    fun findsMateInTwo() {
        // 1.Qb8+ Rxb8 2.Rxb8# (or 1.Rb8+ Rxb8 2.Qxb8#).
        val fen = "r5k1/5ppp/8/8/8/8/1Q3PPP/1R4K1 w - - 0 1"
        val position = Position.fromFen(fen)
        val result = SearchEngine().search(position, SearchLimits(maxDepth = 5, timeLimitMs = 20_000), Random(2))
        assertTrue("expected forced mate, got score ${result.score}", result.score >= SearchEngine.MATE_THRESHOLD)
        assertEquals(2, SearchEngine.mateIn(result.score))
    }

    @Test
    fun capturesHangingQueen() {
        assertEquals("Nxd5", best("4k3/8/8/3q4/8/4N3/8/4K3 w - - 0 1", depth = 3))
    }

    @Test
    fun avoidsPoisonedCaptureWithQuiescence() {
        // Qxd5?? loses the queen to ...exd5. Best is anything else.
        val move = best("4k3/8/4p3/3p4/8/8/8/3QK3 w - - 0 1", depth = 2, quiescence = true)
        assertTrue("played $move", move != "Qxd5")
    }

    @Test
    fun forkWithKnight() {
        // Nc7+ forks king and rook.
        assertEquals("Nc7+", best("r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1", depth = 4))
    }

    @Test
    fun prefersMateOverMaterial() {
        assertEquals("Qg7#", best("6k1/5p1p/5PpQ/8/8/8/r7/6K1 w - - 0 1", depth = 3))
    }

    @Test
    fun recognisesStalemateTrapAndAvoidsIt() {
        // Several natural queen moves (e.g. Qf7) stalemate the lone king; the engine must avoid them.
        val position = Position.fromFen("7k/8/6K1/8/8/8/8/5Q2 w - - 0 1")
        val result = SearchEngine().search(position, SearchLimits(maxDepth = 5, timeLimitMs = 20_000), Random(3))
        val game = ChessGame(position.toFen())
        game.play(result.move)
        assertTrue("move ${result.move} stalemated", game.result?.reason != EndReason.STALEMATE)
    }

    @Test
    fun convertsKingAndQueenVersusKing() {
        val game = ChessGame("8/8/8/4k3/8/8/8/3QK3 w - - 0 1")
        val bot = ChessBot(Random(7))
        var moves = 0
        while (game.result == null && moves < 60) {
            val decision = bot.chooseMove(game.positionCopy(), Difficulty.MASTER)
            game.play(decision.move)
            moves++
        }
        assertEquals(EndReason.CHECKMATE, game.result?.reason)
        assertEquals(Piece.WHITE, game.result?.winner)
    }

    @Test
    fun masterBeatsCasualInAFullGame() {
        val game = ChessGame()
        val strong = ChessBot(Random(11))
        val weak = ChessBot(Random(12))
        while (game.result == null && game.plyCount < 240) {
            val history = game.history.map { it.move.uci() }
            val bot = if (game.sideToMove == Piece.WHITE) strong else weak
            val tier = if (game.sideToMove == Piece.WHITE) Difficulty.MASTER else Difficulty.CASUAL
            game.play(bot.chooseMove(game.positionCopy(), tier, history).move)
        }
        val result = game.result
        if (result != null) {
            assertEquals("Master should win: ${game.movetext()}", Piece.WHITE, result.winner)
        } else {
            // Unfinished after 120 moves: Master must at least be far ahead on material.
            val board = game.board()
            val balance = board.sumOf { p -> if (p == 0) 0 else (if (Piece.color(p) == Piece.WHITE) 1 else -1) * Piece.points(Piece.type(p)) }
            assertTrue("material balance $balance in ${game.toFen()}", balance >= 9)
        }
    }

    @Test
    fun grandmasterRespectsTimeBudget() {
        val position = Position.fromFen("r1bq1rk1/pp2bppp/2n1pn2/2pp4/2PP4/2N1PN2/PP1BBPPP/R2QK2R w KQ - 0 8")
        val start = System.currentTimeMillis()
        val result = SearchEngine().search(position, Difficulty.GRANDMASTER.limits, Random(4))
        val elapsed = System.currentTimeMillis() - start
        assertTrue("depth ${result.depth}", result.depth >= 5)
        assertTrue("took $elapsed ms", elapsed < Difficulty.GRANDMASTER.timeLimitMs * 3 + 500)
    }

    @Test
    fun cancellationStopsQuickly() {
        val position = Position.startPosition()
        var calls = 0
        val result = SearchEngine().search(position, SearchLimits(maxDepth = 30, timeLimitMs = 60_000), Random(5)) {
            calls++ > 50
        }
        assertNotNull(result.move)
        assertTrue(result.depth < 30)
    }

    @Test
    fun everyDifficultyProducesLegalMoves() {
        for (difficulty in Difficulty.entries) {
            val game = ChessGame()
            val bot = ChessBot(Random(difficulty.ordinal))
            repeat(8) {
                if (game.result != null) return@repeat
                val history = game.history.map { it.move.uci() }
                val decision = bot.chooseMove(game.positionCopy(), difficulty, history)
                assertTrue(game.isLegal(decision.move))
                game.play(decision.move)
            }
        }
    }

    @Test
    fun searchDoesNotMutateRootPosition() {
        val position = Position.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1")
        val fen = position.toFen()
        val hash = position.hash
        SearchEngine().search(position, SearchLimits(maxDepth = 4), Random(6))
        assertEquals(fen, position.toFen())
        assertEquals(hash, position.hash)
    }

    @Test
    fun openingBookLinesAreAllLegal() {
        for (line in OpeningBook.LINES) {
            val game = ChessGame()
            for (san in line.split(' ')) {
                assertNotNull("'$san' illegal in line: $line", game.findSan(san))
                game.playSan(san)
            }
        }
        assertNotNull(OpeningBook.reply(emptyList(), Random(1)))
        assertNotNull(OpeningBook.reply(listOf("e2e4"), Random(1)))
    }

    @Test
    fun evaluationIsSymmetric() {
        val fens = listOf(
            Position.START_FEN,
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
            "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
        )
        for (fen in fens) {
            val p = Position.fromFen(fen)
            val mirrored = Position.fromFen(mirror(fen))
            assertEquals("eval symmetry for $fen", Evaluator.evaluate(p), Evaluator.evaluate(mirrored))
        }
    }

    /** Flips the board vertically and swaps colours. */
    private fun mirror(fen: String): String {
        val parts = fen.split(" ")
        val board = parts[0].split("/").reversed().joinToString("/") { row ->
            row.map { if (it.isLetter()) (if (it.isUpperCase()) it.lowercaseChar() else it.uppercaseChar()) else it }.joinToString("")
        }
        val side = if (parts[1] == "w") "b" else "w"
        val castling = if (parts[2] == "-") "-" else parts[2].map {
            if (it.isUpperCase()) it.lowercaseChar() else it.uppercaseChar()
        }.sortedBy { "KQkq".indexOf(it) }.joinToString("")
        return "${board} $side $castling - ${parts[4]} ${parts[5]}"
    }

    private fun see(fen: String, san: String): Int {
        val position = Position.fromFen(fen)
        return SearchEngine(10).see(position, San.parse(position, san)!!)
    }

    @Test
    fun staticExchangeCountsTheWholeExchange() {
        // A free pawn.
        assertEquals(100, see("4k3/8/8/3p4/8/8/8/3QK3 w - - 0 1", "Qxd5"))
        // The pawn is defended: the queen is lost for it.
        assertEquals(-800, see("4k3/8/4p3/3p4/8/8/8/3QK3 w - - 0 1", "Qxd5"))
        // Knight takes a defended pawn: a pawn for a knight.
        assertEquals(-220, see("4k3/8/4p3/3p4/8/4N3/8/4K3 w - - 0 1", "Nxd5"))
        // Rook takes a rook defended once, with a second white rook behind (an x-ray): wins a rook.
        assertEquals(500, see("3rk3/8/8/3r4/8/8/3R4/3RK3 w - - 0 1", "Rxd5"))
        // Pawn takes a defended knight: still wins two pawns' worth.
        assertEquals(220, see("4k3/8/2p5/3n4/4P3/8/8/4K3 w - - 0 1", "exd5"))
    }
}
