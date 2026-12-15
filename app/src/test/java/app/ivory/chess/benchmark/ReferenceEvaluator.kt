package app.ivory.chess.benchmark

import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The 1.2.0 evaluation, frozen for strength matches. Do not change it.
 *
 * Static evaluation in centipawns from the side to move's point of view.
 *
 * Material + piece-square tables tapered between middlegame and endgame by remaining
 * material, plus bishop pair, pawn structure (doubled / isolated / passed) and a
 * "mop-up" term that drives the winning king toward a lone enemy king.
 */
object ReferenceEvaluator {
    val MATERIAL = intArrayOf(0, 100, 320, 330, 500, 900, 0)
    private val PHASE_WEIGHT = intArrayOf(0, 0, 1, 1, 2, 4, 0)
    private const val MAX_PHASE = 24

    // Tables are written visually from White's side: index 0 = a8, index 63 = h1.
    private val PAWN_MG = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0,
        50, 50, 50, 50, 50, 50, 50, 50,
        10, 10, 20, 30, 30, 20, 10, 10,
        5, 5, 10, 25, 25, 10, 5, 5,
        0, 0, 0, 20, 20, 0, 0, 0,
        5, -5, -10, 0, 0, -10, -5, 5,
        5, 10, 10, -20, -20, 10, 10, 5,
        0, 0, 0, 0, 0, 0, 0, 0,
    )
    private val PAWN_EG = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0,
        90, 90, 90, 90, 90, 90, 90, 90,
        55, 55, 55, 55, 55, 55, 55, 55,
        30, 30, 30, 30, 30, 30, 30, 30,
        15, 15, 15, 15, 15, 15, 15, 15,
        5, 5, 5, 5, 5, 5, 5, 5,
        0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0,
    )
    private val KNIGHT = intArrayOf(
        -50, -40, -30, -30, -30, -30, -40, -50,
        -40, -20, 0, 0, 0, 0, -20, -40,
        -30, 0, 10, 15, 15, 10, 0, -30,
        -30, 5, 15, 20, 20, 15, 5, -30,
        -30, 0, 15, 20, 20, 15, 0, -30,
        -30, 5, 10, 15, 15, 10, 5, -30,
        -40, -20, 0, 5, 5, 0, -20, -40,
        -50, -40, -30, -30, -30, -30, -40, -50,
    )
    private val BISHOP = intArrayOf(
        -20, -10, -10, -10, -10, -10, -10, -20,
        -10, 0, 0, 0, 0, 0, 0, -10,
        -10, 0, 5, 10, 10, 5, 0, -10,
        -10, 5, 5, 10, 10, 5, 5, -10,
        -10, 0, 10, 10, 10, 10, 0, -10,
        -10, 10, 10, 10, 10, 10, 10, -10,
        -10, 5, 0, 0, 0, 0, 5, -10,
        -20, -10, -10, -10, -10, -10, -10, -20,
    )
    private val ROOK = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0,
        5, 10, 10, 10, 10, 10, 10, 5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        0, 0, 0, 5, 5, 0, 0, 0,
    )
    private val QUEEN = intArrayOf(
        -20, -10, -10, -5, -5, -10, -10, -20,
        -10, 0, 0, 0, 0, 0, 0, -10,
        -10, 0, 5, 5, 5, 5, 0, -10,
        -5, 0, 5, 5, 5, 5, 0, -5,
        0, 0, 5, 5, 5, 5, 0, -5,
        -10, 5, 5, 5, 5, 5, 0, -10,
        -10, 0, 5, 0, 0, 0, 0, -10,
        -20, -10, -10, -5, -5, -10, -10, -20,
    )
    private val KING_MG = intArrayOf(
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -20, -30, -30, -40, -40, -30, -30, -20,
        -10, -20, -20, -20, -20, -20, -20, -10,
        20, 20, 0, 0, 0, 0, 20, 20,
        20, 30, 10, 0, 0, 10, 30, 20,
    )
    private val KING_EG = intArrayOf(
        -50, -40, -30, -20, -20, -30, -40, -50,
        -30, -20, -10, 0, 0, -10, -20, -30,
        -30, -10, 20, 30, 30, 20, -10, -30,
        -30, -10, 30, 40, 40, 30, -10, -30,
        -30, -10, 30, 40, 40, 30, -10, -30,
        -30, -10, 20, 30, 30, 20, -10, -30,
        -30, -30, 0, 0, 0, 0, -30, -30,
        -50, -30, -30, -30, -30, -30, -30, -50,
    )

    private val MG_TABLES = arrayOf(IntArray(64), PAWN_MG, KNIGHT, BISHOP, ROOK, QUEEN, KING_MG)
    private val EG_TABLES = arrayOf(IntArray(64), PAWN_EG, KNIGHT, BISHOP, ROOK, QUEEN, KING_EG)

    private val PASSED_BONUS_BY_ADVANCE = intArrayOf(0, 5, 10, 20, 35, 60, 100, 0)
    private const val DOUBLED_PAWN = 12
    private const val ISOLATED_PAWN = 12
    private const val BISHOP_PAIR = 30
    private const val TEMPO = 10

    fun evaluate(position: Position): Int {
        val board = position.board
        var mg = 0
        var eg = 0
        var phase = 0
        val bishops = IntArray(2)
        val nonPawnMaterial = IntArray(2)
        val pawnCount = IntArray(2)
        // Bitmask of ranks holding pawns, per color and file.
        val pawnRanks = Array(2) { IntArray(8) }

        for (sq in 0 until 64) {
            val p = board[sq]
            if (p == 0) continue
            val type = p and 7
            val color = p shr 3
            val file = sq and 7
            val rank = sq shr 3
            val idx = if (color == Piece.WHITE) (7 - rank) * 8 + file else rank * 8 + file
            val sign = if (color == Piece.WHITE) 1 else -1
            val material = MATERIAL[type]
            mg += sign * (material + MG_TABLES[type][idx])
            eg += sign * (material + EG_TABLES[type][idx])
            phase += PHASE_WEIGHT[type]
            when (type) {
                Piece.PAWN -> {
                    pawnCount[color]++
                    pawnRanks[color][file] = pawnRanks[color][file] or (1 shl rank)
                }
                Piece.BISHOP -> {
                    bishops[color]++
                    nonPawnMaterial[color] += material
                }
                Piece.KING -> Unit
                else -> nonPawnMaterial[color] += material
            }
        }

        if (bishops[Piece.WHITE] >= 2) { mg += BISHOP_PAIR; eg += BISHOP_PAIR }
        if (bishops[Piece.BLACK] >= 2) { mg -= BISHOP_PAIR; eg -= BISHOP_PAIR }

        // Pawn structure.
        for (color in 0..1) {
            val sign = if (color == Piece.WHITE) 1 else -1
            val ours = pawnRanks[color]
            val theirs = pawnRanks[color xor 1]
            for (file in 0 until 8) {
                val ranks = ours[file]
                if (ranks == 0) continue
                val count = Integer.bitCount(ranks)
                if (count > 1) {
                    mg -= sign * DOUBLED_PAWN * (count - 1)
                    eg -= sign * DOUBLED_PAWN * (count - 1)
                }
                val left = if (file > 0) ours[file - 1] else 0
                val right = if (file < 7) ours[file + 1] else 0
                if (left == 0 && right == 0) {
                    mg -= sign * ISOLATED_PAWN * count
                    eg -= sign * ISOLATED_PAWN * count
                }
                // Passed pawn: the most advanced pawn on the file, with no enemy pawn ahead on adjacent files.
                val rank = if (color == Piece.WHITE) 31 - Integer.numberOfLeadingZeros(ranks)
                else Integer.numberOfTrailingZeros(ranks)
                var blockers = theirs[file]
                if (file > 0) blockers = blockers or theirs[file - 1]
                if (file < 7) blockers = blockers or theirs[file + 1]
                val ahead = if (color == Piece.WHITE) blockers ushr (rank + 1) else blockers and ((1 shl rank) - 1)
                if (ahead == 0) {
                    val advance = if (color == Piece.WHITE) rank else 7 - rank
                    mg += sign * PASSED_BONUS_BY_ADVANCE[advance] / 2
                    eg += sign * PASSED_BONUS_BY_ADVANCE[advance]
                }
            }
        }

        phase = min(phase, MAX_PHASE)
        var score = (mg * phase + eg * (MAX_PHASE - phase)) / MAX_PHASE

        score += mopUp(position, nonPawnMaterial, pawnCount, score)

        val relative = if (position.sideToMove == Piece.WHITE) score else -score
        return relative + TEMPO
    }

    /** Drive the lone enemy king to the edge and bring our king closer, so basic mates get converted. */
    private fun mopUp(position: Position, nonPawn: IntArray, pawns: IntArray, score: Int): Int {
        if (abs(score) < 250) return 0
        val winner = if (score > 0) Piece.WHITE else Piece.BLACK
        val loser = winner xor 1
        if (pawns[loser] != 0 || nonPawn[loser] > MATERIAL[Piece.BISHOP]) return 0
        if (nonPawn[winner] < MATERIAL[Piece.ROOK]) return 0
        val lk = position.kingSquare(loser)
        val wk = position.kingSquare(winner)
        val lf = lk and 7
        val lr = lk shr 3
        val centerDistance = max(3 - lf, lf - 4) + max(3 - lr, lr - 4)
        val kingDistance = abs(lf - (wk and 7)) + abs(lr - (wk shr 3))
        val bonus = centerDistance * 12 + (14 - kingDistance) * 5
        return if (winner == Piece.WHITE) bonus else -bonus
    }
}
