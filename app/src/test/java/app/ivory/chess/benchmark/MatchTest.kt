package app.ivory.chess.benchmark

import app.ivory.chess.domain.bot.OpeningBook
import app.ivory.chess.domain.bot.SearchEngine
import app.ivory.chess.domain.bot.SearchLimits
import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.Move
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.math.log10
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Strength match: the current engine against the frozen 1.2.0 reference, at a fixed time per
 * move so a slower but wiser evaluation has to earn its keep. Every opening is played twice
 * with colours swapped.
 *
 * Opt-in, since it takes minutes:  IVORY_MATCH=1 ./gradlew :app:testDebugUnitTest --tests "*MatchTest*"
 * IVORY_MATCH_MS sets the time per move (default 40); IVORY_MATCH_OPENINGS limits the openings.
 */
class MatchTest {

    private interface Player {
        fun move(position: Position, ms: Long, seed: Int): Pair<Move, Int>
    }

    private class Current : Player {
        val engine = SearchEngine(ttBits = 18)
        override fun move(position: Position, ms: Long, seed: Int): Pair<Move, Int> {
            val r = engine.search(position, SearchLimits(maxDepth = 64, timeLimitMs = ms, minDepth = 1), Random(seed))
            return r.move to r.score
        }
    }

    private class Reference : Player {
        val engine = ReferenceSearch(ttBits = 18)
        override fun move(position: Position, ms: Long, seed: Int): Pair<Move, Int> {
            val r = engine.search(position, SearchLimits(maxDepth = 64, timeLimitMs = ms, minDepth = 1), Random(seed))
            return r.move to r.score
        }
    }

    private val extraOpenings = listOf(
        "e4 d5 exd5 Qxd5 Nc3 Qa5",
        "d4 f5 g3 Nf6 Bg2 g6",
        "c4 c5 Nc3 Nc6 g3 g6 Bg2 Bg7",
        "e4 g6 d4 Bg7 Nc3 d6",
        "d4 Nf6 Bg5 e6 e4 h6",
        "e4 e5 f4 exf4 Nf3 g5",
        "b3 e5 Bb2 Nc6 e3 d5",
        "e4 c5 c3 Nf6 e5 Nd5 d4 cxd4",
        "d4 d5 c4 e6 Nc3 c5 cxd5 exd5",
        "e4 e6 d4 d5 e5 c5 c3 Nc6",
    )

    /** Score from the current engine's view: 1 win, 0.5 draw, 0 loss. */
    private fun play(opening: List<String>, currentIsWhite: Boolean, ms: Long, seed: Int): Double {
        val game = ChessGame()
        opening.forEach { game.playSan(it) }
        val current = Current()
        val reference = Reference()
        var decided = 0
        var lastSign = 0
        while (game.result == null && game.plyCount < 240) {
            val whiteToMove = game.sideToMove == Piece.WHITE
            val player: Player = if (whiteToMove == currentIsWhite) current else reference
            val (move, score) = player.move(game.positionCopy(), ms, seed + game.plyCount)
            // Adjudicate once both engines agree, for several moves, that the game is decided.
            val whiteScore = if (whiteToMove) score else -score
            val sign = if (whiteScore > 900) 1 else if (whiteScore < -900) -1 else 0
            decided = if (sign != 0 && sign == lastSign) decided + 1 else if (sign != 0) 1 else 0
            lastSign = sign
            if (decided >= 8) {
                val whiteWon = sign > 0
                return if (whiteWon == currentIsWhite) 1.0 else 0.0
            }
            game.play(move)
        }
        val result = game.result ?: return 0.5
        val winner = result.winner ?: return 0.5
        return if ((winner == Piece.WHITE) == currentIsWhite) 1.0 else 0.0
    }

    @Test
    fun currentAgainstReference() {
        assumeTrue("Set IVORY_MATCH=1 to run the strength match", System.getenv("IVORY_MATCH") != null)
        val ms = System.getenv("IVORY_MATCH_MS")?.toLongOrNull() ?: 40L
        val limit = System.getenv("IVORY_MATCH_OPENINGS")?.toIntOrNull() ?: Int.MAX_VALUE
        val openings = (OpeningBook.LINES.map { it.split(' ').take(8) } + extraOpenings.map { it.split(' ') }).take(limit)
        var points = 0.0
        var games = 0
        val results = ArrayList<Double>()
        val started = System.nanoTime()
        for ((i, opening) in openings.withIndex()) {
            for (white in listOf(true, false)) {
                val r = play(opening, white, ms, seed = i * 7 + if (white) 1 else 2)
                results += r
                points += r
                games++
            }
            println("after ${games} games: ${"%.1f".format(points)} / $games")
        }
        val score = points / games
        val mean = score
        val variance = results.sumOf { (it - mean) * (it - mean) } / games
        val margin = 1.96 * sqrt(variance / games)
        fun elo(p: Double) = -400 * log10(1 / p.coerceIn(0.01, 0.99) - 1)
        val minutes = (System.nanoTime() - started) / 6e10
        println(
            "RESULT current vs 1.2.0 at ${ms} ms/move: ${"%.1f".format(points)} / $games " +
                "(${"%.1f".format(score * 100)}%), Elo ${"%+.0f".format(elo(score))} " +
                "[${"%+.0f".format(elo(score - margin))}, ${"%+.0f".format(elo(score + margin))}] in ${"%.1f".format(minutes)} min",
        )
    }
}
