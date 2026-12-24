package app.ivory.chess.ui.game

import app.ivory.chess.audio.Feedback
import app.ivory.chess.domain.analysis.Eval
import app.ivory.chess.domain.analysis.GameAnalysis
import app.ivory.chess.domain.analysis.GameAnalyzer
import app.ivory.chess.domain.analysis.MoveQuality
import app.ivory.chess.domain.analysis.MoveReview
import app.ivory.chess.domain.engine.Move
import app.ivory.chess.domain.engine.MoveNumber
import app.ivory.chess.domain.engine.MoveRecord
import app.ivory.chess.domain.engine.Piece
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Builds the review's UI state from an analysis. Shared by the live game and by games reopened
 * from the archive, so both are reviewed the same way.
 */
internal object ReviewBuilder {

    /** Who sits on each side: (name, avatar piece type) for a colour. */
    fun interface Sides {
        fun of(color: Int): Pair<String, Int>
    }

    /** The review so far: complete when [done] is given, otherwise filled from [partial]. */
    fun review(done: GameAnalysis?, partial: Map<Int, Eval>, plies: Int, bottomColor: Int, sides: Sides): ReviewUi {
        if (done != null) {
            return ReviewUi(
                whiteWin = done.evals.map { (it.whiteWinPercent / 100.0).toFloat() },
                qualities = done.moves.map { it.quality },
                progress = 1f,
                ready = true,
                sides = listOf(bottomColor, bottomColor xor 1).map { color -> side(done, color, sides) },
            )
        }
        return ReviewUi(
            whiteWin = (0..plies).map { ply -> partial[ply]?.let { (it.whiteWinPercent / 100.0).toFloat() } },
            qualities = emptyList(),
            progress = partial.size / (plies + 1f),
            ready = false,
            sides = emptyList(),
        )
    }

    private fun side(a: GameAnalysis, color: Int, sides: Sides): SideReview {
        val (name, avatar) = sides.of(color)
        return SideReview(
            name = name,
            color = color,
            avatarType = avatar,
            accuracy = (a.accuracy(color) ?: 0.0).toFloat(),
            best = a.count(color, MoveQuality.BEST),
            inaccuracies = a.count(color, MoveQuality.INACCURACY),
            mistakes = a.count(color, MoveQuality.MISTAKE),
            blunders = a.count(color, MoveQuality.BLUNDER),
        )
    }

    /** What the review says at [ply], and the judged move that led there (null at the start). */
    fun moment(a: GameAnalysis, ply: Int, highlight: MomentUi? = null): Pair<ReviewMoment, MoveReview?>? {
        if (ply > a.moves.size) return null
        val eval = a.evals[ply]
        val win = (eval.whiteWinPercent / 100.0).toFloat()
        if (ply == 0) return ReviewMoment(0, null, Piece.WHITE, null, eval.format(), win, null) to null
        val m = a.moves[ply - 1]
        return ReviewMoment(ply, MoveNumber.label(ply, m.color, m.san), m.color, m.quality, eval.format(), win, m.bestSan, highlight?.headline) to m
    }
}

/** The review of a game, or null if the engine fails: a bonus the page can go without. */
suspend fun GameAnalyzer.reviewOrNull(startFen: String, moves: List<Move>, onPosition: (Int, Eval) -> Unit): GameAnalysis? = try {
    withContext(Dispatchers.Default) { analyze(startFen, moves, onPosition) }
} catch (e: CancellationException) {
    throw e
} catch (e: RuntimeException) {
    android.util.Log.w("IvoryChess", "Game review failed", e)
    null
}

/** How a move sounds and feels, by the most notable thing about it. */
fun feedbackFor(record: MoveRecord): Feedback = when {
    record.givesCheck -> Feedback.CHECK
    record.move.isPromotion -> Feedback.PROMOTE
    record.move.isCastle -> Feedback.CASTLE
    record.captured != Piece.NONE -> Feedback.CAPTURE
    else -> Feedback.MOVE
}
