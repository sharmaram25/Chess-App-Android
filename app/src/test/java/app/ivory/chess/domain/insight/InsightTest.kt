package app.ivory.chess.domain.insight

import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightTest {

    private fun insight(fen: String = Position.START_FEN, moves: String): GameInsight {
        val game = ChessGame(fen)
        moves.split(' ').filter { it.isNotBlank() }.forEach { game.playSan(it) }
        return GameInsights.analyse(fen, game.history.map { it.move }, game.result)
    }

    private fun GameInsight.has(motif: Motif, color: Int) = moments.any { it.motif == motif && it.color == color }

    @Test
    fun recognisesTheItalianGame() {
        val opening = insight(moves = "e4 e5 Nf3 Nc6 Bc4 Bc5 c3 Nf6 d3 d6 a4")!!.opening
        assertNotNull(opening)
        assertTrue(opening!!.lessonIds.toString(), "italian" in opening.lessonIds)
        assertEquals("Italian Game", opening.name)
    }

    @Test
    fun recognisesOpeningsThroughTranspositions() {
        // 1.Nf3 Nc6 2.e4 e5 3.Bc4 reaches the Italian by another road.
        val opening = insight(moves = "Nf3 Nc6 e4 e5 Bc4 Bc5").opening
        assertNotNull(opening)
        assertTrue("italian" in opening!!.lessonIds)
    }

    /** 3...Bg4 pins, but the trades that follow come out even: a pin that won nothing is no tactic. */
    @Test
    fun anEvenTradeIsNotATactic() {
        val i = insight(moves = "e4 e5 Nf3 d6 d4 Bg4 dxe5 Bxf3 Qxf3 dxe5")
        assertTrue(i.moments.toString(), i.moments.none { it.motif == Motif.PIN || it.motif == Motif.WIN_MATERIAL })
    }

    @Test
    fun saysNothingAboutAnUnknownStart() {
        assertNull(insight(moves = "a3 h6").opening)
    }

    @Test
    fun scholarsMate() {
        val i = insight(moves = "e4 e5 Bc4 Nc6 Qh5 Nf6 Qxf7#")
        assertTrue(i.moments.toString(), i.has(Motif.QUICK_MATE, Piece.WHITE))
    }

    @Test
    fun smotheredMateFromAPosition() {
        val i = insight("6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1", "Nf7#")
        assertTrue(i.moments.toString(), i.has(Motif.SMOTHERED_MATE, Piece.WHITE))
    }

    @Test
    fun backRankMate() {
        val i = insight("6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1", "Ra8#")
        assertTrue(i.moments.toString(), i.has(Motif.BACK_RANK_MATE, Piece.WHITE))
    }

    @Test
    fun aForkThatWinsTheRook() {
        val i = insight("r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1", "Nc7+ Kd7 Nxa8")
        val fork = i.moments.first { it.motif == Motif.FORK }
        assertEquals(1, fork.ply)
        assertEquals(Execution.PLAYED, fork.execution)
        assertTrue(fork.detail, fork.detail.contains("king") && fork.detail.contains("rook"))
    }

    @Test
    fun aForkThatIsSimplyTakenDidNotLand() {
        // The knight forks king and rook, but the bishop takes it.
        val i = insight("r3k3/8/1b6/1N6/8/8/8/4K3 w - - 0 1", "Nc7+ Bxc7")
        assertTrue(i.moments.none { it.motif == Motif.FORK && it.execution == Execution.PLAYED })
        val tried = i.moments.single { it.motif == Motif.FORK }
        assertEquals(Execution.FAILED, tried.execution)
        assertTrue(tried.detail, tried.detail.contains("Bxc7"))
    }

    @Test
    fun aForkLeftUnfinished() {
        // King and rook forked, then the king walks instead of taking the rook.
        val i = insight("r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1", "Nc7+ Kd7 Kd2")
        val fork = i.moments.single { it.motif == Motif.FORK }
        assertEquals(Execution.UNFINISHED, fork.execution)
        assertEquals(listOf("Nxa8"), fork.line)
    }

    /** Fixed depth, not a time budget, so the review is the same on any machine under any load. */
    private val analyzer = app.ivory.chess.domain.analysis.GameAnalyzer(timePerPositionMs = 60_000, minDepth = 7, maxDepth = 7, workers = 2, ttBits = 16)

    private fun reviewed(fen: String, moves: String): GameInsight = kotlinx.coroutines.runBlocking {
        val game = ChessGame(fen)
        moves.split(' ').forEach { game.playSan(it) }
        val list = game.history.map { it.move }
        GameInsights.analyse(fen, list, game.result, analyzer.analyze(fen, list))
    }

    @Test
    fun aMissedMateInOne() {
        val i = reviewed("6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1", "Kf2 h6")
        val mate = i.moments.single { it.motif == Motif.CHECKMATE }
        assertEquals(Execution.MISSED, mate.execution)
        assertEquals("Ra8#", mate.line.first())
    }

    @Test
    fun aForkFoundAMoveLate() {
        // 1.Kd2 misses Nc7+; after 1...h6 it is played anyway.
        val i = reviewed("r3k3/7p/8/1N6/8/8/8/4K3 w - - 0 1", "Kd2 h6 Nc7+ Kd7 Nxa8")
        val fork = i.moments.single { it.motif == Motif.FORK }
        assertEquals(i.moments.toString(), Execution.LATE, fork.execution)
        assertEquals(3, fork.ply)
    }

    @Test
    fun doubleAndDiscoveredChecksThatWinTheQueen() {
        // Knight and rook check together; the king must move and the queen falls.
        assertTrue(insight("4k3/8/8/1q6/4N3/8/8/4R1K1 w - - 0 1", "Nd6+ Kd7 Nxb5").has(Motif.DOUBLE_CHECK, Piece.WHITE))
        // The bishop unmasks the rook's check and attacks the queen.
        assertTrue(insight("q3k3/8/8/8/4B3/8/8/4R1K1 w - - 0 1", "Bd5+ Kd7 Bxa8").has(Motif.DISCOVERED_CHECK, Piece.WHITE))
    }

    @Test
    fun aCheckThatWinsNothingIsNotATactic() {
        assertTrue(insight("4k3/8/8/8/4B3/8/8/4R1K1 w - - 0 1", "Bd5+").moments.none { it.motif == Motif.DISCOVERED_CHECK })
    }

    @Test
    fun theSpecialRules() {
        assertTrue(insight(moves = "e4 Nf6 e5 d5 exd6").has(Motif.EN_PASSANT, Piece.WHITE))
        assertTrue(insight(moves = "e4 e5 Nf3 Nc6 Bc4 Bc5 O-O").has(Motif.CASTLING, Piece.WHITE))
        assertTrue(insight("8/P6k/8/8/8/8/8/4K3 w - - 0 1", "a8=N").has(Motif.UNDERPROMOTION, Piece.WHITE))
        assertTrue(insight("8/P6k/8/8/8/8/8/4K3 w - - 0 1", "a8=Q").has(Motif.PROMOTION, Piece.WHITE))
    }

    @Test
    fun everyMotifLinksToARealLesson() {
        val ids = app.ivory.chess.domain.learn.LessonLibrary.lessons.map { it.id }.toSet()
        for (m in Motif.entries) m.lessonId?.let { assertTrue("${m.name} -> $it", it in ids) }
    }
}
