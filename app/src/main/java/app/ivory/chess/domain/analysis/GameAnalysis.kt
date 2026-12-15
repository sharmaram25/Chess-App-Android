package app.ivory.chess.domain.analysis

import app.ivory.chess.domain.bot.OpeningBook
import app.ivory.chess.domain.bot.SearchEngine
import app.ivory.chess.domain.bot.SearchLimits
import app.ivory.chess.domain.engine.Move
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import app.ivory.chess.domain.engine.San
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random

// ------------------------------------------------------------------------------------------------
// Evaluations and the winning-chances model
// ------------------------------------------------------------------------------------------------

/**
 * An evaluation from White's point of view: [cp] centipawns, or a forced mate.
 * For mates, [mate] counts moves until mate (0 = the position on the board is checkmate) and the
 * sign of [cp] says who delivers it.
 */
data class Eval(val cp: Int, val mate: Int? = null) {

    /** White's winning chances, 0..100. */
    val whiteWinPercent: Double
        get() = if (mate != null) (if (cp > 0) 100.0 else 0.0) else winPercent(cp)

    /** "+1.3", "−0.4", "0.0", "M3", "−M2", or "1–0" / "0–1" once mate is on the board. */
    fun format(): String = when {
        mate == 0 -> if (cp > 0) "1–0" else "0–1"
        mate != null -> (if (cp > 0) "M" else "−M") + mate
        else -> {
            val pawns = String.format(Locale.US, "%.1f", abs(cp) / 100.0)
            when {
                pawns == "0.0" -> "0.0"
                cp > 0 -> "+$pawns"
                else -> "−$pawns"
            }
        }
    }

    companion object {
        val EVEN = Eval(0)
        private const val MATE_CP = 10_000

        /** Converts an engine score (from the side to move's view) into White's view. */
        fun fromEngine(score: Int, sideToMove: Int): Eval {
            val sign = if (sideToMove == Piece.WHITE) 1 else -1
            val mateIn = SearchEngine.mateIn(score)
            return if (mateIn != null) {
                Eval(sign * (if (mateIn > 0) MATE_CP else -MATE_CP), abs(mateIn))
            } else {
                Eval(sign * score)
            }
        }

        /** The position is checkmate and [loser] is mated. */
        fun checkmated(loser: Int) = Eval(if (loser == Piece.WHITE) -MATE_CP else MATE_CP, 0)
    }
}

/** Winning chances (0..100) for a centipawn advantage: the logistic model Lichess fitted to real games. */
fun winPercent(cp: Int): Double {
    val clamped = cp.coerceIn(-CP_CEILING, CP_CEILING)
    return 50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * clamped)) - 1.0)
}

/** Accuracy of one move (0..100) from the winning chances it gave away. */
fun moveAccuracy(winDrop: Double): Double =
    (103.1668 * exp(-0.04354 * winDrop.coerceAtLeast(0.0)) - 3.1669).coerceIn(0.0, 100.0)

private const val CP_CEILING = 1_500

// ------------------------------------------------------------------------------------------------
// Move classification
// ------------------------------------------------------------------------------------------------

/** How good a move was, judged by how much of the mover's winning chances it gave away. */
enum class MoveQuality(val label: String) {
    BOOK("Book move"),
    FORCED("Forced"),
    BEST("Best move"),
    EXCELLENT("Excellent"),
    GOOD("Good"),
    INACCURACY("Inaccuracy"),
    MISTAKE("Mistake"),
    BLUNDER("Blunder"),
    ;

    /** Inaccuracies, mistakes and blunders: the moves worth a second look. */
    val isError: Boolean get() = this >= INACCURACY

    companion object {
        /** Thresholds are in percentage points of winning chances lost. */
        fun fromWinDrop(drop: Double, isEngineBest: Boolean): MoveQuality = when {
            isEngineBest -> BEST
            drop <= 2.0 -> EXCELLENT
            drop <= 5.0 -> GOOD
            drop <= 10.0 -> INACCURACY
            drop <= 20.0 -> MISTAKE
            else -> BLUNDER
        }
    }
}

/**
 * The engine's verdict on one position. [bestMove] is null when the game is already over there;
 * [line] is the continuation the engine expects, starting with [bestMove].
 */
class PositionVerdict(val eval: Eval, val bestMove: Move?, val legalMoves: Int, val depth: Int, val line: List<Move> = emptyList())

/** One move of the game, judged. */
data class MoveReview(
    /** 1-based ply of the move. */
    val ply: Int,
    val color: Int,
    val move: Move,
    val san: String,
    val quality: MoveQuality,
    val evalBefore: Eval,
    val evalAfter: Eval,
    /** Winning chances (percentage points) the mover gave away. */
    val winDrop: Double,
    val accuracy: Double,
    /** The engine's preferred move, when it differs from the one played. */
    val bestMove: Move?,
    val bestSan: String?,
    /** The engine's line from the position before this move (whatever was played), in moves and SAN. */
    val line: List<Move> = emptyList(),
    val lineSan: List<String> = emptyList(),
)

/** A whole game, judged move by move. */
class GameAnalysis(
    /** Evaluation of every position, indexed by ply (0 = the start). */
    val evals: List<Eval>,
    val moves: List<MoveReview>,
) {
    /** Overall accuracy for [color] (0..100), or null if that side never moved. */
    fun accuracy(color: Int): Double? {
        val own = moves.filter { it.color == color }.map { it.accuracy }
        if (own.isEmpty()) return null
        // Blend of the mean and the harmonic mean, as Lichess does: a single blunder weighs more
        // than a plain average would let it.
        val mean = own.average()
        val harmonic = own.size / own.sumOf { 1.0 / it.coerceAtLeast(1.0) }
        return (mean + harmonic) / 2.0
    }

    fun count(color: Int, quality: MoveQuality): Int = moves.count { it.color == color && it.quality == quality }

    companion object {
        /**
         * Judges every move from the verdicts on the positions before and after it.
         * [verdicts] holds one entry per position: moves.size + 1 in all.
         */
        fun assemble(startFen: String, moves: List<Move>, verdicts: List<PositionVerdict>): GameAnalysis {
            require(verdicts.size == moves.size + 1) { "Need a verdict for every position" }
            val position = Position.fromFen(startFen)
            val standardStart = startFen == Position.START_FEN
            val uci = ArrayList<String>(moves.size)
            val reviews = ArrayList<MoveReview>(moves.size)
            for ((i, move) in moves.withIndex()) {
                val before = verdicts[i]
                val after = verdicts[i + 1]
                val mover = position.sideToMove
                val san = San.of(position, move)
                val winBefore = moverWin(before.eval, mover)
                val winAfter = moverWin(after.eval, mover)
                val drop = (winBefore - winAfter).coerceAtLeast(0.0)
                val engineBest = before.bestMove == move
                val quality = when {
                    before.legalMoves == 1 -> MoveQuality.FORCED
                    standardStart && OpeningBook.isBookMove(uci, move.uci()) -> MoveQuality.BOOK
                    else -> MoveQuality.fromWinDrop(drop, engineBest)
                }
                val judged = quality == MoveQuality.BEST || quality == MoveQuality.BOOK || quality == MoveQuality.FORCED
                val alternative = before.bestMove?.takeIf { !judged }
                reviews += MoveReview(
                    ply = i + 1,
                    color = mover,
                    move = move,
                    san = san,
                    quality = quality,
                    evalBefore = before.eval,
                    evalAfter = after.eval,
                    winDrop = if (judged) 0.0 else drop,
                    accuracy = moveAccuracy(if (judged) 0.0 else drop),
                    bestMove = alternative,
                    bestSan = alternative?.let { San.of(position, it) },
                    line = before.line,
                    lineSan = sanLine(position, before.line),
                )
                position.makeMove(move)
                uci += move.uci()
            }
            return GameAnalysis(verdicts.map { it.eval }, reviews)
        }

        /** SAN for a line of moves from [from], stopping at the first one that is not legal. */
        fun sanLine(from: Position, line: List<Move>): List<String> {
            val pos = from.copy()
            val out = ArrayList<String>(line.size)
            for (m in line) {
                val legal = pos.legalMoves()
                if (m !in legal) break
                out += San.of(pos, m, legal)
                pos.makeMove(m)
            }
            return out
        }

        private fun moverWin(eval: Eval, mover: Int): Double =
            if (mover == Piece.WHITE) eval.whiteWinPercent else 100.0 - eval.whiteWinPercent
    }
}

// ------------------------------------------------------------------------------------------------
// The analyzer
// ------------------------------------------------------------------------------------------------

/**
 * Reviews a finished game: searches every position with a fixed budget, spread over several
 * worker threads (each with its own engine), then classifies every move.
 *
 * Positions are handed out in game order, so [analyze]'s progress callback fills the evaluation
 * graph from left to right.
 */
class GameAnalyzer(
    private val timePerPositionMs: Long = 320,
    private val minDepth: Int = 5,
    private val maxDepth: Int = 24,
    private val workers: Int = defaultWorkers(),
    private val ttBits: Int = 17,
) {
    /**
     * @param onPosition called from worker threads as each position is judged (ply, evaluation).
     */
    suspend fun analyze(
        startFen: String,
        moves: List<Move>,
        onPosition: (ply: Int, eval: Eval) -> Unit = { _, _ -> },
    ): GameAnalysis = coroutineScope {
        val positions = ArrayList<Position>(moves.size + 1)
        val walker = Position.fromFen(startFen)
        positions += walker.copy()
        for (m in moves) {
            walker.makeMove(m)
            positions += walker.copy()
        }
        val verdicts = arrayOfNulls<PositionVerdict>(positions.size)
        val next = AtomicInteger(0)
        val limits = SearchLimits(maxDepth = maxDepth, quiescence = true, timeLimitMs = timePerPositionMs, minDepth = minDepth, pvLength = 8)
        List(workers.coerceIn(1, positions.size)) {
            async(Dispatchers.Default) {
                val engine = SearchEngine(ttBits)
                while (true) {
                    val i = next.getAndIncrement()
                    if (i >= positions.size) break
                    val verdict = judge(positions[i], engine, limits, Random(i)) { !isActive }
                    ensureActive()
                    verdicts[i] = verdict
                    onPosition(i, verdict.eval)
                }
            }
        }.awaitAll()
        GameAnalysis.assemble(startFen, moves, verdicts.map { requireNotNull(it) })
    }

    companion object {
        fun defaultWorkers(): Int = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 4)

        /** Positions where the game is over are scored by the rules; everything else by search. */
        fun judge(position: Position, engine: SearchEngine, limits: SearchLimits, random: Random, isCancelled: () -> Boolean): PositionVerdict {
            val legal = position.legalMoves()
            if (legal.isEmpty()) {
                val eval = if (position.inCheck()) Eval.checkmated(position.sideToMove) else Eval.EVEN
                return PositionVerdict(eval, null, 0, 0)
            }
            if (position.isInsufficientMaterial() || position.repetitionCount() >= 3 || position.halfmoveClock >= 100) {
                return PositionVerdict(Eval.EVEN, null, legal.size, 0)
            }
            val result = engine.search(position, limits, random, isCancelled)
            return PositionVerdict(Eval.fromEngine(result.score, position.sideToMove), result.move, legal.size, result.depth, result.pv)
        }
    }
}
