package app.ivory.chess.domain.bot

import app.ivory.chess.domain.engine.Attacks
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Static evaluation in centipawns from the side to move's point of view, tapered between
 * middlegame and endgame by the material left on the board.
 *
 * Terms: material and piece-square tables; mobility (safe squares each piece reaches); king
 * safety (pressure on the king's zone, its pawn shield and open files beside it); rooks on open
 * files and the seventh rank; outposts; pieces attacked by pawns; the bishop pair; pawn
 * structure (doubled, isolated, connected, passed); passed pawns that grow with their advance,
 * a free path and the kings' distances, including the rule of the square; scaling for drawish
 * endings (opposite-coloured bishops, a lone minor piece); and a mop-up term that drives a bare
 * king to the edge.
 *
 * Built on bitboards made from the mailbox board, with no allocation, since it runs on every
 * leaf of the search and on several threads at once.
 */
object Evaluator {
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

    private val PASSED_MG = intArrayOf(0, 5, 8, 14, 24, 40, 60, 0)
    private val PASSED_EG = intArrayOf(0, 10, 16, 30, 52, 88, 135, 0)
    private const val DOUBLED_PAWN = 12
    private const val ISOLATED_PAWN = 12
    private const val CONNECTED_PAWN = 7
    private const val BISHOP_PAIR = 32
    private const val TEMPO = 12

    // Mobility: weight per safe square, centred on a typical count.
    private val MOB_MG = intArrayOf(0, 0, 4, 5, 2, 1, 0)
    private val MOB_EG = intArrayOf(0, 0, 4, 5, 4, 2, 0)
    private val MOB_CENTRE = intArrayOf(0, 0, 4, 6, 6, 12, 0)

    // King-zone attack units by attacker type.
    private val ATTACK_UNITS = intArrayOf(0, 0, 2, 2, 3, 5, 0)

    private const val NOT_A_FILE = -0x101010101010102L // ~0x0101010101010101
    private const val NOT_H_FILE = 0x7F7F7F7F7F7F7F7FL
    private val FILES = LongArray(8) { 0x0101010101010101L shl it }
    private val ADJACENT_FILES = LongArray(8) { f ->
        (if (f > 0) FILES[f - 1] else 0L) or (if (f < 7) FILES[f + 1] else 0L)
    }

    /** Squares strictly ahead of [sq] on its file, for [color]. */
    private val FRONT = Array(2) { color ->
        LongArray(64) { sq ->
            var m = 0L
            var r = (sq shr 3) + if (color == Piece.WHITE) 1 else -1
            while (r in 0..7) {
                m = m or (1L shl (r * 8 + (sq and 7)))
                r += if (color == Piece.WHITE) 1 else -1
            }
            m
        }
    }

    /** Squares ahead on the adjacent files: where enemy pawns could stop or attack a pawn on [sq]. */
    private val FRONT_ADJACENT = Array(2) { color ->
        LongArray(64) { sq ->
            val f = sq and 7
            (if (f > 0) FRONT[color][sq - 1] else 0L) or (if (f < 7) FRONT[color][sq + 1] else 0L)
        }
    }

    private val KNIGHT_ATTACKS = LongArray(64) { sq -> Attacks.KNIGHT[sq].fold(0L) { m, t -> m or (1L shl t) } }

    /** The king's square, its neighbours and the three squares two ranks in front of it. */
    private val KING_ZONE = Array(2) { color ->
        LongArray(64) { sq ->
            var m = 1L shl sq
            for (t in Attacks.KING[sq]) m = m or (1L shl t)
            val r = (sq shr 3) + if (color == Piece.WHITE) 2 else -2
            if (r in 0..7) for (df in -1..1) {
                val f = (sq and 7) + df
                if (f in 0..7) m = m or (1L shl (r * 8 + f))
            }
            m
        }
    }

    private fun safety(units: Int): Int = min(480, units * units * 11 / 20)

    private fun chebyshev(a: Int, b: Int): Int = max(abs((a and 7) - (b and 7)), abs((a shr 3) - (b shr 3)))

    fun evaluate(position: Position): Int {
        val board = position.board
        var mg = 0
        var eg = 0
        var phase = 0
        var whitePawns = 0L
        var blackPawns = 0L
        var whiteOcc = 0L
        var blackOcc = 0L
        var whiteBishops = 0
        var blackBishops = 0
        var whiteBishopColours = 0 // bit 0: on a dark square, bit 1: on a light square
        var blackBishopColours = 0
        var whiteNonPawn = 0
        var blackNonPawn = 0
        var whiteQueens = 0
        var blackQueens = 0

        for (sq in 0 until 64) {
            val p = board[sq]
            if (p == 0) continue
            val type = p and 7
            val color = p shr 3
            val idx = if (color == Piece.WHITE) (7 - (sq shr 3)) * 8 + (sq and 7) else sq
            val material = MATERIAL[type]
            val bit = 1L shl sq
            phase += PHASE_WEIGHT[type]
            if (color == Piece.WHITE) {
                mg += material + MG_TABLES[type][idx]
                eg += material + EG_TABLES[type][idx]
                whiteOcc = whiteOcc or bit
                when (type) {
                    Piece.PAWN -> whitePawns = whitePawns or bit
                    Piece.KING -> Unit
                    else -> {
                        whiteNonPawn += material
                        if (type == Piece.BISHOP) {
                            whiteBishops++
                            whiteBishopColours = whiteBishopColours or (if (((sq and 7) + (sq shr 3)) % 2 == 1) 2 else 1)
                        }
                        if (type == Piece.QUEEN) whiteQueens++
                    }
                }
            } else {
                mg -= material + MG_TABLES[type][idx]
                eg -= material + EG_TABLES[type][idx]
                blackOcc = blackOcc or bit
                when (type) {
                    Piece.PAWN -> blackPawns = blackPawns or bit
                    Piece.KING -> Unit
                    else -> {
                        blackNonPawn += material
                        if (type == Piece.BISHOP) {
                            blackBishops++
                            blackBishopColours = blackBishopColours or (if (((sq and 7) + (sq shr 3)) % 2 == 1) 2 else 1)
                        }
                        if (type == Piece.QUEEN) blackQueens++
                    }
                }
            }
        }

        if (whiteBishops >= 2) { mg += BISHOP_PAIR; eg += BISHOP_PAIR + 10 }
        if (blackBishops >= 2) { mg -= BISHOP_PAIR; eg -= BISHOP_PAIR + 10 }

        val whitePawnAttacks = ((whitePawns and NOT_A_FILE) shl 7) or ((whitePawns and NOT_H_FILE) shl 9)
        val blackPawnAttacks = ((blackPawns and NOT_A_FILE) ushr 9) or ((blackPawns and NOT_H_FILE) ushr 7)
        val whiteKing = position.kingSquare(Piece.WHITE)
        val blackKing = position.kingSquare(Piece.BLACK)
        val whiteZone = KING_ZONE[Piece.WHITE][whiteKing]
        val blackZone = KING_ZONE[Piece.BLACK][blackKing]

        // ---- Pieces: mobility, king pressure, rooks, outposts, threats.
        var whiteAttackers = 0
        var blackAttackers = 0
        var whiteUnits = 0
        var blackUnits = 0
        for (sq in 0 until 64) {
            val p = board[sq]
            val type = p and 7
            if (p == 0 || type == Piece.PAWN || type == Piece.KING) continue
            val white = (p shr 3) == Piece.WHITE
            val own = if (white) whiteOcc else blackOcc
            val enemyPawnAttacks = if (white) blackPawnAttacks else whitePawnAttacks
            var attacks = 0L
            if (type == Piece.KNIGHT) {
                attacks = KNIGHT_ATTACKS[sq]
            } else {
                val first = if (type == Piece.BISHOP) 4 else 0
                val last = if (type == Piece.ROOK) 3 else 7
                for (dir in first..last) {
                    for (t in Attacks.RAYS[dir][sq]) {
                        attacks = attacks or (1L shl t)
                        if (board[t] != 0) break
                    }
                }
            }
            val mobility = java.lang.Long.bitCount(attacks and own.inv() and enemyPawnAttacks.inv())
            var pm = MOB_MG[type] * (mobility - MOB_CENTRE[type])
            var pe = MOB_EG[type] * (mobility - MOB_CENTRE[type])

            val enemyZone = if (white) blackZone else whiteZone
            val pressure = attacks and enemyZone
            if (pressure != 0L) {
                if (white) { whiteAttackers++; whiteUnits += ATTACK_UNITS[type] * java.lang.Long.bitCount(pressure) }
                else { blackAttackers++; blackUnits += ATTACK_UNITS[type] * java.lang.Long.bitCount(pressure) }
            }
            // A piece a pawn can take is a liability.
            if ((enemyPawnAttacks and (1L shl sq)) != 0L) { pm -= 30; pe -= 22 }

            val file = sq and 7
            val relRank = if (white) sq shr 3 else 7 - (sq shr 3)
            val ownPawns = if (white) whitePawns else blackPawns
            val enemyPawns = if (white) blackPawns else whitePawns
            when (type) {
                Piece.ROOK -> {
                    if ((ownPawns and FILES[file]) == 0L) {
                        if ((enemyPawns and FILES[file]) == 0L) { pm += 24; pe += 10 } else { pm += 12; pe += 6 }
                    }
                    if (relRank == 6) {
                        val enemyKingRank = if (white) blackKing shr 3 else 7 - (whiteKing shr 3)
                        val seventh = 0xFFL shl (if (white) 48 else 8)
                        if (enemyKingRank == 7 || (enemyPawns and seventh) != 0L) { pm += 16; pe += 26 }
                    }
                }
                Piece.KNIGHT, Piece.BISHOP -> {
                    // An outpost: advanced, defended by a pawn, beyond the reach of enemy pawns.
                    val colour = if (white) Piece.WHITE else Piece.BLACK
                    val defended = ((if (white) whitePawnAttacks else blackPawnAttacks) and (1L shl sq)) != 0L
                    if (relRank in 3..5 && defended && (enemyPawns and FRONT_ADJACENT[colour][sq]) == 0L) {
                        if (type == Piece.KNIGHT) { pm += 24; pe += 14 } else { pm += 12; pe += 6 }
                    }
                }
            }
            if (white) { mg += pm; eg += pe } else { mg -= pm; eg -= pe }
        }

        // ---- King safety (a middlegame matter).
        if (blackQueens > 0 || blackAttackers >= 2) mg -= kingDanger(blackUnits, blackAttackers, blackQueens > 0)
        if (whiteQueens > 0 || whiteAttackers >= 2) mg += kingDanger(whiteUnits, whiteAttackers, whiteQueens > 0)
        mg -= shield(whiteKing, Piece.WHITE, whitePawns, blackPawns)
        mg += shield(blackKing, Piece.BLACK, blackPawns, whitePawns)

        // ---- Pawns.
        val whiteOnlyKing = blackNonPawn == 0
        val blackOnlyKing = whiteNonPawn == 0
        var pawnMg = 0
        var pawnEg = 0
        for (color in 0..1) {
            val white = color == Piece.WHITE
            val sign = if (white) 1 else -1
            val ours = if (white) whitePawns else blackPawns
            val theirs = if (white) blackPawns else whitePawns
            val ourAttacks = if (white) whitePawnAttacks else blackPawnAttacks
            val ourKing = if (white) whiteKing else blackKing
            val theirKing = if (white) blackKing else whiteKing
            val enemyHasPieces = if (white) !whiteOnlyKing else !blackOnlyKing
            var bits = ours
            while (bits != 0L) {
                val sq = java.lang.Long.numberOfTrailingZeros(bits)
                bits = bits and (bits - 1)
                val file = sq and 7
                val bit = 1L shl sq
                val filePawns = ours and FILES[file]
                // Count a doubled pair once, at its rear pawn.
                if ((filePawns and FRONT[color][sq]) != 0L) { pawnMg -= sign * DOUBLED_PAWN; pawnEg -= sign * DOUBLED_PAWN }
                if ((ours and ADJACENT_FILES[file]) == 0L) { pawnMg -= sign * ISOLATED_PAWN; pawnEg -= sign * ISOLATED_PAWN }
                val phalanx = ((bit and NOT_A_FILE) ushr 1 or ((bit and NOT_H_FILE) shl 1)) and ours
                if ((ourAttacks and bit) != 0L || phalanx != 0L) { pawnMg += sign * CONNECTED_PAWN; pawnEg += sign * CONNECTED_PAWN }
                val passed = (theirs and (FRONT[color][sq] or FRONT_ADJACENT[color][sq])) == 0L
                if (!passed || (filePawns and FRONT[color][sq]) != 0L) continue
                val advance = if (white) sq shr 3 else 7 - (sq shr 3)
                var bonusEg = PASSED_EG[advance]
                val stop = if (white) sq + 8 else sq - 8
                if (stop in 0..63) {
                    if (board[stop] == 0) bonusEg += advance * 4
                    if (advance >= 3) {
                        // Kings matter: ours escorting, theirs too far to blockade.
                        val w = advance - 2
                        bonusEg += (chebyshev(theirKing, stop) * 5 - chebyshev(ourKing, stop) * 2) * w
                    }
                }
                if (!enemyHasPieces) {
                    // Rule of the square: the enemy king cannot catch it.
                    val promotion = if (white) 56 + file else file
                    val toGo = 7 - advance
                    val tempo = if (position.sideToMove == color) 0 else 1
                    if (chebyshev(theirKing, promotion) - tempo > toGo) bonusEg += 480
                }
                pawnMg += sign * PASSED_MG[advance]
                pawnEg += sign * bonusEg
            }
        }
        mg += pawnMg
        eg += pawnEg

        phase = min(phase, MAX_PHASE)
        var score = (mg * phase + eg * (MAX_PHASE - phase)) / MAX_PHASE

        // ---- Drawish endings.
        val whiteAhead = score > 0
        val strongPawns = if (whiteAhead) whitePawns else blackPawns
        val strongNonPawn = if (whiteAhead) whiteNonPawn else blackNonPawn
        if (strongPawns == 0L && strongNonPawn <= MATERIAL[Piece.BISHOP]) {
            // A lone minor piece cannot mate.
            score /= 8
        } else if (whiteBishops == 1 && blackBishops == 1 && whiteNonPawn == MATERIAL[Piece.BISHOP] &&
            blackNonPawn == MATERIAL[Piece.BISHOP] && whiteBishopColours != blackBishopColours
        ) {
            score = score * 5 / 8
        }

        score += mopUp(position, whiteNonPawn, blackNonPawn, whitePawns, blackPawns, score)

        val relative = if (position.sideToMove == Piece.WHITE) score else -score
        return relative + TEMPO
    }

    /** Danger to a king from [units] of attack by [attackers] pieces; a queen in the attack doubles it. */
    private fun kingDanger(units: Int, attackers: Int, withQueen: Boolean): Int {
        if (attackers == 0) return 0
        val d = safety(units)
        return if (withQueen) d else d / 2
    }

    /** Missing shield pawns and open files in front of a castled king. */
    private fun shield(king: Int, color: Int, ours: Long, theirs: Long): Int {
        val relRank = if (color == Piece.WHITE) king shr 3 else 7 - (king shr 3)
        if (relRank > 1) return 0
        val kf = king and 7
        if (kf in 3..4) return 0 // still in the centre: piece-square tables already speak to that
        var penalty = 0
        for (f in max(0, kf - 1)..min(7, kf + 1)) {
            val file = FILES[f]
            val front = ours and file and FRONT[color][king - kf + f]
            if (front == 0L) {
                penalty += if ((theirs and file) == 0L) 30 else 20
            } else {
                // The nearest shield pawn: one step ahead is ideal, further is weaker.
                val nearest = if (color == Piece.WHITE) java.lang.Long.numberOfTrailingZeros(front) else 63 - java.lang.Long.numberOfLeadingZeros(front)
                val distance = abs((nearest shr 3) - (king shr 3))
                if (distance >= 2) penalty += 8 * (distance - 1)
            }
        }
        return penalty
    }

    /** Drive the lone enemy king to the edge and bring our king closer, so basic mates get converted. */
    private fun mopUp(position: Position, whiteNonPawn: Int, blackNonPawn: Int, whitePawns: Long, blackPawns: Long, score: Int): Int {
        if (abs(score) < 250) return 0
        val winner = if (score > 0) Piece.WHITE else Piece.BLACK
        val loserPawns = if (winner == Piece.WHITE) blackPawns else whitePawns
        val loserNonPawn = if (winner == Piece.WHITE) blackNonPawn else whiteNonPawn
        val winnerNonPawn = if (winner == Piece.WHITE) whiteNonPawn else blackNonPawn
        if (loserPawns != 0L || loserNonPawn > MATERIAL[Piece.BISHOP]) return 0
        if (winnerNonPawn < MATERIAL[Piece.ROOK]) return 0
        val lk = position.kingSquare(winner xor 1)
        val wk = position.kingSquare(winner)
        val lf = lk and 7
        val lr = lk shr 3
        val centerDistance = max(3 - lf, lf - 4) + max(3 - lr, lr - 4)
        val kingDistance = abs(lf - (wk and 7)) + abs(lr - (wk shr 3))
        val bonus = centerDistance * 12 + (14 - kingDistance) * 5
        return if (winner == Piece.WHITE) bonus else -bonus
    }
}
