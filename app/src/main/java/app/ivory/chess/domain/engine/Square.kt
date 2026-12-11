package app.ivory.chess.domain.engine

/** Squares are indexed 0..63 with a1 = 0, b1 = 1, ... h8 = 63. */
object Square {
    const val NONE = -1

    fun of(file: Int, rank: Int): Int = rank * 8 + file

    fun file(square: Int): Int = square and 7

    fun rank(square: Int): Int = square shr 3

    fun isValid(square: Int): Boolean = square in 0..63

    /** a1 is a dark square. */
    fun isLight(square: Int): Boolean = (file(square) + rank(square)) % 2 == 1

    fun name(square: Int): String {
        require(isValid(square)) { "Invalid square $square" }
        return "${'a' + file(square)}${rank(square) + 1}"
    }

    fun parse(name: String): Int {
        require(name.length == 2) { "Invalid square name '$name'" }
        val file = name[0] - 'a'
        val rank = name[1] - '1'
        require(file in 0..7 && rank in 0..7) { "Invalid square name '$name'" }
        return of(file, rank)
    }
}
