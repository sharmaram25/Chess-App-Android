package app.ivory.chess.domain.engine

/** Standard Algebraic Notation encoding and decoding. */
object San {

    /** SAN for a legal [move] in [position]. [legal] may be passed to avoid regenerating moves. */
    fun of(position: Position, move: Move, legal: List<Move> = position.legalMoves()): String {
        val sb = StringBuilder()
        val piece = position.pieceAt(move.from)
        val type = Piece.type(piece)
        if (move.isCastle) {
            sb.append(if (Square.file(move.to) == 6) "O-O" else "O-O-O")
        } else if (type == Piece.PAWN) {
            if (move.isCapture) sb.append('a' + Square.file(move.from)).append('x')
            sb.append(Square.name(move.to))
            if (move.isPromotion) sb.append('=').append(Piece.sanLetter(move.promotion))
        } else {
            sb.append(Piece.sanLetter(type))
            val rivals = legal.filter {
                it.to == move.to && it.from != move.from && position.pieceAt(it.from) == piece
            }
            if (rivals.isNotEmpty()) {
                val sameFile = rivals.any { Square.file(it.from) == Square.file(move.from) }
                val sameRank = rivals.any { Square.rank(it.from) == Square.rank(move.from) }
                when {
                    !sameFile -> sb.append('a' + Square.file(move.from))
                    !sameRank -> sb.append('1' + Square.rank(move.from))
                    else -> sb.append(Square.name(move.from))
                }
            }
            if (move.isCapture) sb.append('x')
            sb.append(Square.name(move.to))
        }
        position.makeMove(move)
        if (position.inCheck()) sb.append(if (position.hasLegalMove()) '+' else '#')
        position.unmakeMove()
        return sb.toString()
    }

    /** Finds the legal move written as [san] (tolerates check marks, annotations and `0-0`). */
    fun parse(position: Position, san: String): Move? {
        val wanted = normalize(san)
        if (wanted.isEmpty()) return null
        val legal = position.legalMoves()
        return legal.firstOrNull { normalize(of(position, it, legal)) == wanted }
    }

    private fun normalize(san: String): String =
        san.trim()
            .replace("0", "O")
            .replace("e.p.", "")
            .trimEnd('+', '#', '!', '?')
            .replace("=", "")
}
