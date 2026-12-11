package app.ivory.chess.domain.analysis

import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.Move
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap

class GameAnalysisTest {

    private val analyzer = GameAnalyzer(timePerPositionMs = 150, minDepth = 3, workers = 2, ttBits = 15)

    private fun movesOf(fen: String = Position.START_FEN, vararg san: String): List<Move> {
        val game = ChessGame(fen)
        return san.map { game.playSan(it).move }
    }

    @Test
    fun winningChancesAreSymmetricAndMonotonic() {
        assertEquals(50.0, winPercent(0), 1e-9)
        for (cp in listOf(35, 120, 400, 900)) {
            assertEquals(100.0, winPercent(cp) + winPercent(-cp), 1e-9)
            assertTrue(winPercent(cp) > winPercent(cp - 10))
        }
        assertTrue(winPercent(5_000) < 100.0)
    }

    @Test
    fun accuracyFallsAsWinningChancesAreLost() {
        assertEquals(100.0, moveAccuracy(0.0), 0.01)
        assertTrue(moveAccuracy(5.0) > moveAccuracy(15.0))
        assertTrue(moveAccuracy(60.0) in 0.0..15.0)
        assertEquals(100.0, moveAccuracy(-3.0), 0.01)
    }

    @Test
    fun evaluationsFormatLikeAScoresheet() {
        assertEquals("+1.3", Eval(130).format())
        assertEquals("−0.4", Eval(-42).format())
        assertEquals("0.0", Eval(3).format())
        assertEquals("0.0", Eval(-3).format())
        assertEquals("M3", Eval(10_000, 3).format())
        assertEquals("−M2", Eval(-10_000, 2).format())
        assertEquals("1–0", Eval.checkmated(Piece.BLACK).format())
        assertEquals("0–1", Eval.checkmated(Piece.WHITE).format())
    }

    @Test
    fun engineScoresAreTurnedToWhitesView() {
        assertEquals(150, Eval.fromEngine(150, Piece.WHITE).cp)
        assertEquals(-150, Eval.fromEngine(150, Piece.BLACK).cp)
        // Black to move and mating in one: White is losing.
        val mate = Eval.fromEngine(app.ivory.chess.domain.bot.SearchEngine.MATE - 1, Piece.BLACK)
        assertEquals(1, mate.mate)
        assertTrue(mate.cp < 0)
        assertEquals(0.0, mate.whiteWinPercent, 1e-9)
    }

    @Test
    fun scholarsMateIsJudgedCorrectly() = runBlocking {
        val moves = movesOf(Position.START_FEN, "e4", "e5", "Qh5", "Nc6", "Bc4", "Nf6", "Qxf7#")
        val seen = ConcurrentHashMap.newKeySet<Int>()
        val analysis = analyzer.analyze(Position.START_FEN, moves) { ply, _ -> assertTrue("ply $ply reported twice", seen.add(ply)) }

        assertEquals((0..7).toSet(), seen)
        assertEquals(8, analysis.evals.size)
        assertEquals(7, analysis.moves.size)
        assertEquals(MoveQuality.BOOK, analysis.moves[0].quality)
        assertEquals(MoveQuality.BOOK, analysis.moves[1].quality)

        val nf6 = analysis.moves[5]
        assertEquals("Nf6", nf6.san)
        assertEquals(MoveQuality.BLUNDER, nf6.quality)
        assertNotNull("a blunder names the better move", nf6.bestSan)

        val mate = analysis.moves[6]
        assertEquals("Qxf7#", mate.san)
        assertEquals(MoveQuality.BEST, mate.quality)
        assertNull(mate.bestSan)
        assertEquals("1–0", analysis.evals.last().format())

        val white = analysis.accuracy(Piece.WHITE)!!
        val black = analysis.accuracy(Piece.BLACK)!!
        assertTrue("white $white should beat black $black", white > black)
        assertEquals(1, analysis.count(Piece.BLACK, MoveQuality.BLUNDER))
    }

    @Test
    fun aSingleLegalReplyIsForced() = runBlocking {
        // White is in check from the rook; g1 and g2 are covered, so Kh2 is the only move.
        val fen = "7k/8/8/8/8/7p/8/r6K w - - 0 1"
        val analysis = analyzer.analyze(fen, movesOf(fen, "Kh2"))
        assertEquals(MoveQuality.FORCED, analysis.moves.single().quality)
        assertEquals(100.0, analysis.moves.single().accuracy, 0.01)
        // Book moves only exist from the standard start.
        assertTrue(analysis.moves.none { it.quality == MoveQuality.BOOK })
    }

    @Test
    fun hangingTheQueenIsABlunderAndTakingItIsGood() = runBlocking {
        // 2...Qg5?? puts the queen where the f3 knight simply takes it.
        val moves = movesOf(Position.START_FEN, "e4", "e5", "Nf3", "Qg5", "Nxg5")
        val analysis = analyzer.analyze(Position.START_FEN, moves)
        assertEquals(MoveQuality.BOOK, analysis.moves[2].quality)
        assertEquals(MoveQuality.BLUNDER, analysis.moves[3].quality)
        assertTrue("taking the queen: ${analysis.moves[4].quality}", analysis.moves[4].quality <= MoveQuality.EXCELLENT)
        assertTrue("White is winning after Nxg5: ${analysis.evals.last()}", analysis.evals.last().cp > 500)
    }

    @Test
    fun morphyOutplaysTheDukeAndTheCount() = runBlocking {
        val opera = "e4 e5 Nf3 d6 d4 Bg4 dxe5 Bxf3 Qxf3 dxe5 Bc4 Nf6 Qb3 Qe7 Nc3 c6 Bg5 b5 Nxb5 cxb5 Bxb5+ Nbd7 " +
            "O-O-O Rd8 Rxd7 Rxd7 Rd1 Qe6 Bxd7+ Nxd7 Qb8+ Nxb8 Rd8#"
        val moves = movesOf(Position.START_FEN, *opera.split(' ').toTypedArray())
        val started = System.nanoTime()
        val analysis = GameAnalyzer().analyze(Position.START_FEN, moves)
        val ms = (System.nanoTime() - started) / 1_000_000
        val morphy = analysis.accuracy(Piece.WHITE)!!
        val allies = analysis.accuracy(Piece.BLACK)!!
        println("Opera game: ${moves.size} plies in $ms ms, White ${"%.1f".format(morphy)} vs Black ${"%.1f".format(allies)}")
        analysis.moves.forEach { println("  ${it.ply}. ${it.san} ${it.quality} ${it.evalAfter.format()} best=${it.bestSan}") }
        assertTrue("Morphy $morphy vs $allies", morphy > allies)
        assertEquals("1–0", analysis.evals.last().format())
        assertEquals(MoveQuality.BEST, analysis.moves.last().quality)
        assertTrue(analysis.moves.filter { it.color == Piece.BLACK }.any { it.quality.isError })
    }

    @Test
    fun drawnFinalPositionsScoreEven() {
        // Bare kings: insufficient material is a draw whatever the engine might think.
        val verdict = GameAnalyzer.judge(
            Position.fromFen("8/8/4k3/8/8/3K4/8/8 w - - 0 1"),
            app.ivory.chess.domain.bot.SearchEngine(12),
            app.ivory.chess.domain.bot.SearchLimits(maxDepth = 4),
            kotlin.random.Random(1),
        ) { false }
        assertEquals(Eval.EVEN, verdict.eval)
        assertNull(verdict.bestMove)
    }
}
