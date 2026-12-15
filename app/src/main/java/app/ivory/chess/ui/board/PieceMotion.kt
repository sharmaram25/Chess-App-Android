package app.ivory.chess.ui.board

import androidx.compose.animation.core.CubicBezierEasing
import app.ivory.chess.domain.engine.Square
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * How pieces travel: the one timing model shared by the board (which animates a move) and the
 * screens (which time its sound to the moment it lands).
 *
 * A piece is moved the way a hand moves it: it lifts a little, accelerates, glides and eases
 * down onto its square. Longer moves take longer, but not proportionally (a hand covers a long
 * diagonal faster per square than a single step), so the time grows with the square root of
 * the distance: about a quarter of a second for one square, under half a second for the
 * longest diagonal. The player's pace setting scales all of it.
 */
object PieceMotion {
    /** Accelerate briskly, glide, then settle softly onto the square. */
    val Easing = CubicBezierEasing(0.38f, 0f, 0.16f, 1f)

    /** Straight-line distance between two squares, in squares. */
    fun distance(from: Int, to: Int): Float =
        hypot((Square.file(from) - Square.file(to)).toFloat(), (Square.rank(from) - Square.rank(to)).toFloat())

    /** Flight time for [squares] of travel at [pace] (1 = natural; larger is slower). */
    fun travelMs(squares: Float, pace: Float = 1f): Int = ((150f + 95f * sqrt(squares.coerceAtLeast(0f))) * pace).roundToInt()

    fun travelMs(from: Int, to: Int, pace: Float = 1f): Int = travelMs(distance(from, to), pace)

    /** When a piece moved from [from] to [to] touches down: the moment for its sound. */
    fun landingMs(from: Int, to: Int, pace: Float = 1f): Int = (travelMs(from, to, pace) * 0.86f).roundToInt()

    /** The short glide from where a dragged piece was let go onto its square. */
    fun settleMs(squares: Float, pace: Float = 1f): Int = ((90f + 70f * sqrt(squares.coerceAtLeast(0f))) * pace).roundToInt()

    /** How long the rook waits behind the king when castling. */
    fun castleRookDelayMs(pace: Float = 1f): Int = (90f * pace).roundToInt()
}
