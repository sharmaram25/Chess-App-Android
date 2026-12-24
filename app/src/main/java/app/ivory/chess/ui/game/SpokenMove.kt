package app.ivory.chess.ui.game

/**
 * A move in words, for screen readers: "Nxf6+" is "knight takes f6, check". Written notation
 * read letter by letter is hard to follow by ear.
 */
object SpokenMove {
    fun of(san: String): String {
        val ending = when {
            san.endsWith("#") -> ", checkmate"
            san.endsWith("+") -> ", check"
            else -> ""
        }
        val body = san.trimEnd('+', '#')
        if (body == "O-O") return "castles king side$ending"
        if (body == "O-O-O") return "castles queen side$ending"
        val promotion = body.substringAfter('=', "").firstOrNull()?.let { " and becomes a ${piece(it)}" }.orEmpty()
        val move = body.substringBefore('=')
        val target = move.takeLast(2)
        // What is left between the piece and its square tells two like pieces apart: the "b" of "Nbd7".
        val from = move.dropLast(2).trimEnd('x').dropWhile { it.isUpperCase() }
        val mover = piece(move.first()) + if (from.isNotEmpty() && move.first().isUpperCase()) " from $from" else ""
        return "$mover ${if ('x' in move) "takes" else "to"} $target$promotion$ending"
    }

    private fun piece(letter: Char): String = when (letter) {
        'N' -> "knight"
        'B' -> "bishop"
        'R' -> "rook"
        'Q' -> "queen"
        'K' -> "king"
        else -> "pawn"
    }
}
