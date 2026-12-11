package app.ivory.chess.domain.engine

/**
 * A move packed into a single Int:
 * bits 0-5 from, 6-11 to, 12-14 promotion piece type, 15-18 flags.
 */
@JvmInline
value class Move(val bits: Int) {
    val from: Int get() = bits and 0x3F
    val to: Int get() = (bits ushr 6) and 0x3F
    val promotion: Int get() = (bits ushr 12) and 0x7
    val flags: Int get() = (bits ushr 15) and 0xF

    val isCapture: Boolean get() = flags and FLAG_CAPTURE != 0
    val isEnPassant: Boolean get() = flags and FLAG_EN_PASSANT != 0
    val isCastle: Boolean get() = flags and FLAG_CASTLE != 0
    val isDoublePush: Boolean get() = flags and FLAG_DOUBLE_PUSH != 0
    val isPromotion: Boolean get() = promotion != Piece.NONE

    /** Long algebraic (UCI) notation, e.g. `e2e4`, `e7e8q`. */
    fun uci(): String {
        val promo = if (isPromotion) Piece.toChar(Piece.of(Piece.BLACK, promotion)).toString() else ""
        return Square.name(from) + Square.name(to) + promo
    }

    override fun toString(): String = uci()

    companion object {
        const val FLAG_CAPTURE = 1
        const val FLAG_EN_PASSANT = 2
        const val FLAG_CASTLE = 4
        const val FLAG_DOUBLE_PUSH = 8

        /** Never a legal move (a1 to a1). */
        val NONE = Move(0)

        fun encode(from: Int, to: Int, promotion: Int = Piece.NONE, flags: Int = 0): Int =
            from or (to shl 6) or (promotion shl 12) or (flags shl 15)

        fun of(from: Int, to: Int, promotion: Int = Piece.NONE, flags: Int = 0): Move =
            Move(encode(from, to, promotion, flags))
    }
}
