package app.ivory.chess.ui.game

import app.ivory.chess.domain.analysis.Eval
import app.ivory.chess.domain.analysis.GameAnalysis
import app.ivory.chess.domain.analysis.MoveQuality
import app.ivory.chess.domain.analysis.MoveReview
import app.ivory.chess.domain.engine.Piece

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
        val number = (ply + 1) / 2
        val label = if (m.color == Piece.WHITE) "$number. ${m.san}" else "$number… ${m.san}"
        return ReviewMoment(ply, label, m.color, m.quality, eval.format(), win, m.bestSan, highlight?.headline) to m
    }
}
