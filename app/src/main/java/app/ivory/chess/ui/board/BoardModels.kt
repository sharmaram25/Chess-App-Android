package app.ivory.chess.ui.board

import androidx.compose.runtime.Immutable
import app.ivory.chess.domain.analysis.MoveQuality
import app.ivory.chess.domain.engine.Move
import app.ivory.chess.domain.engine.Position
import kotlin.math.abs

/** A piece with a stable identity, so the UI can animate it between squares. */
@Immutable
data class BoardPiece(val id: Long, val piece: Int, val square: Int)

enum class ArrowKind {
    /** Lessons and hints: the warm accent. */
    ACCENT,

    /** Game review: the engine's preferred move, in the colour of a best move. */
    BEST,
}

/** An arrow drawn on the board. */
@Immutable
data class BoardArrow(val from: Int, val to: Int, val kind: ArrowKind = ArrowKind.ACCENT)

/** A move-quality badge pinned to the corner of a square (game review). */
@Immutable
data class SquareBadge(val square: Int, val quality: MoveQuality)

@Immutable
data class PromotionRequest(val from: Int, val to: Int, val color: Int)

/** A piece that refuses a move: it shakes its head once. [id] changes for every new event. */
@Immutable
data class PieceShake(val square: Int, val id: Long)

/** A one-shot visual event (capture burst). [id] changes for every new event. */
@Immutable
data class CaptureFx(val id: Long, val square: Int, val capturedPiece: Int)

/** Everything the board composable needs to draw one frame. Pure data, no behaviour. */
@Immutable
data class BoardState(
    val pieces: List<BoardPiece> = emptyList(),
    val lastMove: Pair<Int, Int>? = null,
    val checkSquare: Int? = null,
    val selected: Int? = null,
    val quietTargets: Set<Int> = emptySet(),
    val captureTargets: Set<Int> = emptySet(),
    /** Colour the user may pick up, or null when the board is read-only. */
    val movableColor: Int? = null,
    val promotion: PromotionRequest? = null,
    val captureFx: CaptureFx? = null,
    /** Square of a checkmated king (it topples over). */
    val toppledKing: Int? = null,
    val arrows: List<BoardArrow> = emptyList(),
    val highlights: Set<Int> = emptySet(),
    /** Squares to flash as correct/incorrect feedback (lessons). */
    val goodSquare: Int? = null,
    val badSquare: Int? = null,
    /** White's share of the evaluation gauge in the frame (0..1), or null to hide the gauge. */
    val evalGauge: Float? = null,
    val badge: SquareBadge? = null,
    /** The piece on this square shakes: an illegal move, or a piece with nowhere to go. */
    val shake: PieceShake? = null,
)

/**
 * Assigns stable ids to pieces across board changes. Moves passed as hints keep the moved
 * piece's identity (including through promotion); everything else is matched by type and
 * nearest distance, which makes undo, redo and review jumps animate naturally.
 */
class PieceTracker {
    private var nextId = 1L

    fun fresh(board: IntArray): List<BoardPiece> =
        board.indices.filter { board[it] != 0 }.map { BoardPiece(nextId++, board[it], it) }

    /**
     * @param hints (from, to) square pairs describing how pieces travelled between the two boards.
     */
    fun update(previous: List<BoardPiece>, board: IntArray, hints: List<Pair<Int, Int>> = emptyList()): List<BoardPiece> {
        val result = ArrayList<BoardPiece>(32)
        val usedIds = HashSet<Long>()
        val assigned = BooleanArray(64)
        val bySquare = previous.associateBy { it.square }

        for ((from, to) in hints) {
            val prev = bySquare[from] ?: continue
            if (prev.id in usedIds || board[to] == 0 || assigned[to]) continue
            result += BoardPiece(prev.id, board[to], to)
            usedIds += prev.id
            assigned[to] = true
        }
        for (sq in 0 until 64) {
            if (assigned[sq] || board[sq] == 0) continue
            val prev = bySquare[sq]
            if (prev != null && prev.id !in usedIds && prev.piece == board[sq]) {
                result += prev.copy(square = sq)
                usedIds += prev.id
                assigned[sq] = true
            }
        }
        // Greedy nearest matching for the rest.
        val open = (0 until 64).filter { !assigned[it] && board[it] != 0 }
        val candidates = previous.filter { it.id !in usedIds }
        val pairs = ArrayList<Triple<Int, BoardPiece, Int>>()
        for (sq in open) for (c in candidates) if (c.piece == board[sq]) pairs += Triple(sq, c, distance(sq, c.square))
        pairs.sortBy { it.third }
        for ((sq, c, _) in pairs) {
            if (assigned[sq] || c.id in usedIds) continue
            result += BoardPiece(c.id, board[sq], sq)
            usedIds += c.id
            assigned[sq] = true
        }
        for (sq in open) if (!assigned[sq]) result += BoardPiece(nextId++, board[sq], sq)
        return result.sortedBy { it.id }
    }

    private fun distance(a: Int, b: Int): Int = maxOf(abs((a and 7) - (b and 7)), abs((a shr 3) - (b shr 3)))

    companion object {
        /** Square travel pairs for playing [move] forward. */
        fun forwardHints(move: Move): List<Pair<Int, Int>> = buildList {
            add(move.from to move.to)
            if (move.isCastle) add(Position.castleRookFrom(move.to) to Position.castleRookTo(move.to))
        }

        /** Square travel pairs for taking [move] back. */
        fun backwardHints(move: Move): List<Pair<Int, Int>> = forwardHints(move).map { it.second to it.first }
    }
}
