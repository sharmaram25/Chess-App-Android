package app.ivory.chess.domain.engine

/** Deterministic Zobrist keys (fixed seed) so hashes are stable across runs and tests. */
internal object Zobrist {
    private var state = 0x2545F4914F6CDD1DL

    private fun next(): Long {
        // xorshift64*
        state = state xor (state ushr 12)
        state = state xor (state shl 25)
        state = state xor (state ushr 27)
        return state * 0x2545F4914F6CDD1DL
    }

    /** Indexed by encoded piece (0..14) then square. Index 0 and 7/8 are unused. */
    val PIECES: Array<LongArray> = Array(15) { LongArray(64) { next() } }

    /** Indexed by the full 4-bit castling-rights mask. */
    val CASTLING: LongArray = LongArray(16) { next() }

    val EN_PASSANT_FILE: LongArray = LongArray(8) { next() }

    val SIDE: Long = next()

    fun piece(piece: Int, square: Int): Long = PIECES[piece][square]
}
