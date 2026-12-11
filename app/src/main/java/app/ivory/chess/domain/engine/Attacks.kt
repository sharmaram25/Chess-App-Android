package app.ivory.chess.domain.engine

/** Precomputed attack tables for the 64-square mailbox board. */
internal object Attacks {
    /** Ray directions: 0 N, 1 S, 2 E, 3 W (orthogonal), 4 NE, 5 NW, 6 SE, 7 SW (diagonal). */
    private val DIR_FILE = intArrayOf(0, 0, 1, -1, 1, -1, 1, -1)
    private val DIR_RANK = intArrayOf(1, -1, 0, 0, 1, 1, -1, -1)

    private val KNIGHT_DELTAS = arrayOf(
        intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
        intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2),
    )
    private val KING_DELTAS = arrayOf(
        intArrayOf(0, 1), intArrayOf(1, 1), intArrayOf(1, 0), intArrayOf(1, -1),
        intArrayOf(0, -1), intArrayOf(-1, -1), intArrayOf(-1, 0), intArrayOf(-1, 1),
    )

    /** `RAYS[dir][square]` lists the squares from `square` outward in direction `dir`, nearest first. */
    val RAYS: Array<Array<IntArray>> = Array(8) { dir ->
        Array(64) { sq -> ray(sq, DIR_FILE[dir], DIR_RANK[dir]) }
    }

    val KNIGHT: Array<IntArray> = Array(64) { sq -> jumps(sq, KNIGHT_DELTAS) }

    val KING: Array<IntArray> = Array(64) { sq -> jumps(sq, KING_DELTAS) }

    /** `PAWN[color][square]` lists the squares attacked by a pawn of `color` standing on `square`. */
    val PAWN: Array<Array<IntArray>> = Array(2) { color ->
        val dr = if (color == Piece.WHITE) 1 else -1
        Array(64) { sq -> jumps(sq, arrayOf(intArrayOf(-1, dr), intArrayOf(1, dr))) }
    }

    private fun ray(square: Int, df: Int, dr: Int): IntArray {
        val out = ArrayList<Int>(7)
        var f = Square.file(square) + df
        var r = Square.rank(square) + dr
        while (f in 0..7 && r in 0..7) {
            out.add(Square.of(f, r))
            f += df
            r += dr
        }
        return out.toIntArray()
    }

    private fun jumps(square: Int, deltas: Array<IntArray>): IntArray {
        val out = ArrayList<Int>(8)
        for (d in deltas) {
            val f = Square.file(square) + d[0]
            val r = Square.rank(square) + d[1]
            if (f in 0..7 && r in 0..7) out.add(Square.of(f, r))
        }
        return out.toIntArray()
    }
}
