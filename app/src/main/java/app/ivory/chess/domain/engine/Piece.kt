package app.ivory.chess.domain.engine

/**
 * Pieces are encoded as small integers: bits 0-2 hold the type, bit 3 holds the color.
 * `0` is an empty square. White pieces are 1..6, black pieces are 9..14.
 */
object Piece {
    const val NONE = 0

    const val PAWN = 1
    const val KNIGHT = 2
    const val BISHOP = 3
    const val ROOK = 4
    const val QUEEN = 5
    const val KING = 6

    const val WHITE = 0
    const val BLACK = 1

    /** Promotion choices in the order a picker usually shows them. */
    val PROMOTION_TYPES = intArrayOf(QUEEN, ROOK, BISHOP, KNIGHT)

    /** Conventional material values in pawns, used for the HUD material balance. */
    private val POINTS = intArrayOf(0, 1, 3, 3, 5, 9, 0)

    fun of(color: Int, type: Int): Int = (color shl 3) or type

    fun type(piece: Int): Int = piece and 7

    fun color(piece: Int): Int = piece shr 3

    fun opposite(color: Int): Int = color xor 1

    fun points(type: Int): Int = POINTS[type]

    /** FEN letter: upper case for white, lower case for black. */
    fun toChar(piece: Int): Char {
        val c = when (type(piece)) {
            PAWN -> 'p'
            KNIGHT -> 'n'
            BISHOP -> 'b'
            ROOK -> 'r'
            QUEEN -> 'q'
            KING -> 'k'
            else -> throw IllegalArgumentException("Not a piece: $piece")
        }
        return if (color(piece) == WHITE) c.uppercaseChar() else c
    }

    /** Parses a FEN letter, returning [NONE] for anything unrecognised. */
    fun fromChar(c: Char): Int {
        val type = typeFromChar(c)
        if (type == NONE) return NONE
        return of(if (c.isUpperCase()) WHITE else BLACK, type)
    }

    fun typeFromChar(c: Char): Int = when (c.lowercaseChar()) {
        'p' -> PAWN
        'n' -> KNIGHT
        'b' -> BISHOP
        'r' -> ROOK
        'q' -> QUEEN
        'k' -> KING
        else -> NONE
    }

    /** SAN letter for a piece type (empty for pawns). */
    fun sanLetter(type: Int): String = when (type) {
        KNIGHT -> "N"
        BISHOP -> "B"
        ROOK -> "R"
        QUEEN -> "Q"
        KING -> "K"
        else -> ""
    }

    fun colorName(color: Int): String = if (color == WHITE) "White" else "Black"
}
