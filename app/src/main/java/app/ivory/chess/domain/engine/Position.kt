package app.ivory.chess.domain.engine

import kotlin.math.max

/**
 * A mutable chess position with incremental make/unmake, Zobrist hashing and a full
 * history stack (used for undo and repetition detection).
 *
 * This class is not thread-safe. Searches run on a [copy].
 */
class Position private constructor() {
    internal val board = IntArray(64)

    var sideToMove: Int = Piece.WHITE
        private set
    var castlingRights: Int = 0
        private set

    /** Target square of a possible en-passant capture, only set when such a capture is pseudo-legal. */
    var enPassantSquare: Int = Square.NONE
        private set
    var halfmoveClock: Int = 0
        private set
    var fullmoveNumber: Int = 1
        private set
    var hash: Long = 0L
        private set

    /** Number of moves made on this object (depth of the undo stack). */
    var ply: Int = 0
        private set

    internal val kingSquares = IntArray(2)

    private var moveStack = IntArray(INITIAL_STACK)
    private var capturedStack = IntArray(INITIAL_STACK)
    private var castlingStack = IntArray(INITIAL_STACK)
    private var epStack = IntArray(INITIAL_STACK)
    private var halfmoveStack = IntArray(INITIAL_STACK)
    private var hashStack = LongArray(INITIAL_STACK)

    operator fun get(square: Int): Int = board[square]

    fun pieceAt(square: Int): Int = board[square]

    fun boardCopy(): IntArray = board.copyOf()

    fun kingSquare(color: Int): Int = kingSquares[color]

    val lastMove: Move? get() = if (ply == 0) null else Move(moveStack[ply - 1])

    fun inCheck(): Boolean = isSquareAttacked(kingSquares[sideToMove], sideToMove xor 1)

    /** After [makeMove]: true when the side that just moved left its own king attacked (illegal). */
    internal fun leavesKingInCheck(): Boolean =
        isSquareAttacked(kingSquares[sideToMove xor 1], sideToMove)

    fun isSquareAttacked(square: Int, byColor: Int): Boolean {
        val b = board
        val pawn = Piece.of(byColor, Piece.PAWN)
        for (s in Attacks.PAWN[byColor xor 1][square]) if (b[s] == pawn) return true
        val knight = Piece.of(byColor, Piece.KNIGHT)
        for (s in Attacks.KNIGHT[square]) if (b[s] == knight) return true
        val king = Piece.of(byColor, Piece.KING)
        for (s in Attacks.KING[square]) if (b[s] == king) return true
        val rook = Piece.of(byColor, Piece.ROOK)
        val bishop = Piece.of(byColor, Piece.BISHOP)
        val queen = Piece.of(byColor, Piece.QUEEN)
        for (dir in 0 until 8) {
            val straight = dir < 4
            for (s in Attacks.RAYS[dir][square]) {
                val p = b[s]
                if (p == 0) continue
                if (p == queen || (straight && p == rook) || (!straight && p == bishop)) return true
                break
            }
        }
        return false
    }

    // ------------------------------------------------------------------------------------------
    // Move generation
    // ------------------------------------------------------------------------------------------

    /**
     * Writes pseudo-legal moves into [out] starting at [start] and returns the new end index.
     * With [capturesOnly] only captures and (queen) promotions are produced, for quiescence search.
     */
    internal fun generateMoves(out: IntArray, start: Int, capturesOnly: Boolean): Int {
        var n = start
        val us = sideToMove
        val b = board
        for (sq in 0 until 64) {
            val p = b[sq]
            if (p == 0 || (p shr 3) != us) continue
            when (p and 7) {
                Piece.PAWN -> n = generatePawnMoves(sq, us, out, n, capturesOnly)
                Piece.KNIGHT -> n = generateLeaperMoves(sq, Attacks.KNIGHT[sq], us, out, n, capturesOnly)
                Piece.BISHOP -> n = generateSliderMoves(sq, 4, 8, us, out, n, capturesOnly)
                Piece.ROOK -> n = generateSliderMoves(sq, 0, 4, us, out, n, capturesOnly)
                Piece.QUEEN -> n = generateSliderMoves(sq, 0, 8, us, out, n, capturesOnly)
                Piece.KING -> {
                    n = generateLeaperMoves(sq, Attacks.KING[sq], us, out, n, capturesOnly)
                    if (!capturesOnly) n = generateCastling(us, out, n)
                }
            }
        }
        return n
    }

    private fun generateLeaperMoves(
        from: Int, targets: IntArray, us: Int, out: IntArray, start: Int, capturesOnly: Boolean,
    ): Int {
        var n = start
        for (to in targets) {
            val t = board[to]
            if (t == 0) {
                if (!capturesOnly) out[n++] = Move.encode(from, to)
            } else if ((t shr 3) != us) {
                out[n++] = Move.encode(from, to, 0, Move.FLAG_CAPTURE)
            }
        }
        return n
    }

    private fun generateSliderMoves(
        from: Int, dirStart: Int, dirEnd: Int, us: Int, out: IntArray, start: Int, capturesOnly: Boolean,
    ): Int {
        var n = start
        for (dir in dirStart until dirEnd) {
            for (to in Attacks.RAYS[dir][from]) {
                val t = board[to]
                if (t == 0) {
                    if (!capturesOnly) out[n++] = Move.encode(from, to)
                } else {
                    if ((t shr 3) != us) out[n++] = Move.encode(from, to, 0, Move.FLAG_CAPTURE)
                    break
                }
            }
        }
        return n
    }

    private fun generatePawnMoves(from: Int, us: Int, out: IntArray, start: Int, capturesOnly: Boolean): Int {
        var n = start
        val forward = if (us == Piece.WHITE) 8 else -8
        val promoRank = if (us == Piece.WHITE) 7 else 0
        val startRank = if (us == Piece.WHITE) 1 else 6
        val one = from + forward
        if (board[one] == 0) {
            if ((one shr 3) == promoRank) {
                n = addPromotions(from, one, 0, out, n, queenOnly = capturesOnly)
            } else if (!capturesOnly) {
                out[n++] = Move.encode(from, one)
                if ((from shr 3) == startRank) {
                    val two = one + forward
                    if (board[two] == 0) out[n++] = Move.encode(from, two, 0, Move.FLAG_DOUBLE_PUSH)
                }
            }
        }
        for (to in Attacks.PAWN[us][from]) {
            val t = board[to]
            if (t != 0 && (t shr 3) != us) {
                if ((to shr 3) == promoRank) {
                    n = addPromotions(from, to, Move.FLAG_CAPTURE, out, n, queenOnly = capturesOnly)
                } else {
                    out[n++] = Move.encode(from, to, 0, Move.FLAG_CAPTURE)
                }
            } else if (to == enPassantSquare) {
                out[n++] = Move.encode(from, to, 0, Move.FLAG_CAPTURE or Move.FLAG_EN_PASSANT)
            }
        }
        return n
    }

    private fun addPromotions(from: Int, to: Int, flags: Int, out: IntArray, start: Int, queenOnly: Boolean): Int {
        var n = start
        out[n++] = Move.encode(from, to, Piece.QUEEN, flags)
        if (!queenOnly) {
            out[n++] = Move.encode(from, to, Piece.KNIGHT, flags)
            out[n++] = Move.encode(from, to, Piece.ROOK, flags)
            out[n++] = Move.encode(from, to, Piece.BISHOP, flags)
        }
        return n
    }

    private fun generateCastling(us: Int, out: IntArray, start: Int): Int {
        var n = start
        val them = us xor 1
        val b = board
        if (us == Piece.WHITE) {
            if (kingSquares[us] != E1) return n
            val rook = Piece.of(Piece.WHITE, Piece.ROOK)
            if (castlingRights and WHITE_KINGSIDE != 0 && b[F1] == 0 && b[G1] == 0 && b[H1] == rook &&
                !isSquareAttacked(E1, them) && !isSquareAttacked(F1, them) && !isSquareAttacked(G1, them)
            ) {
                out[n++] = Move.encode(E1, G1, 0, Move.FLAG_CASTLE)
            }
            if (castlingRights and WHITE_QUEENSIDE != 0 && b[D1] == 0 && b[C1] == 0 && b[B1] == 0 && b[A1] == rook &&
                !isSquareAttacked(E1, them) && !isSquareAttacked(D1, them) && !isSquareAttacked(C1, them)
            ) {
                out[n++] = Move.encode(E1, C1, 0, Move.FLAG_CASTLE)
            }
        } else {
            if (kingSquares[us] != E8) return n
            val rook = Piece.of(Piece.BLACK, Piece.ROOK)
            if (castlingRights and BLACK_KINGSIDE != 0 && b[F8] == 0 && b[G8] == 0 && b[H8] == rook &&
                !isSquareAttacked(E8, them) && !isSquareAttacked(F8, them) && !isSquareAttacked(G8, them)
            ) {
                out[n++] = Move.encode(E8, G8, 0, Move.FLAG_CASTLE)
            }
            if (castlingRights and BLACK_QUEENSIDE != 0 && b[D8] == 0 && b[C8] == 0 && b[B8] == 0 && b[A8] == rook &&
                !isSquareAttacked(E8, them) && !isSquareAttacked(D8, them) && !isSquareAttacked(C8, them)
            ) {
                out[n++] = Move.encode(E8, C8, 0, Move.FLAG_CASTLE)
            }
        }
        return n
    }

    /** All strictly legal moves for the side to move. */
    fun legalMoves(): List<Move> {
        val buf = IntArray(MAX_MOVES)
        val count = generateMoves(buf, 0, false)
        val result = ArrayList<Move>(count)
        for (i in 0 until count) {
            val m = Move(buf[i])
            makeMove(m)
            if (!leavesKingInCheck()) result.add(m)
            unmakeMove()
        }
        return result
    }

    fun hasLegalMove(): Boolean {
        val buf = IntArray(MAX_MOVES)
        val count = generateMoves(buf, 0, false)
        for (i in 0 until count) {
            makeMove(Move(buf[i]))
            val legal = !leavesKingInCheck()
            unmakeMove()
            if (legal) return true
        }
        return false
    }

    // ------------------------------------------------------------------------------------------
    // Make / unmake
    // ------------------------------------------------------------------------------------------

    /** Plays a (pseudo-)legal move. Callers are responsible for legality. */
    fun makeMove(move: Move) {
        if (ply == moveStack.size) growStacks()
        val from = move.from
        val to = move.to
        val flags = move.flags
        val us = sideToMove
        val them = us xor 1
        val b = board
        val piece = b[from]
        var captured = b[to]
        var h = hash

        moveStack[ply] = move.bits
        castlingStack[ply] = castlingRights
        epStack[ply] = enPassantSquare
        halfmoveStack[ply] = halfmoveClock
        hashStack[ply] = h

        if (enPassantSquare != Square.NONE) h = h xor Zobrist.EN_PASSANT_FILE[enPassantSquare and 7]
        enPassantSquare = Square.NONE
        halfmoveClock++

        if (flags and Move.FLAG_EN_PASSANT != 0) {
            val capturedSquare = if (us == Piece.WHITE) to - 8 else to + 8
            captured = b[capturedSquare]
            b[capturedSquare] = 0
            h = h xor Zobrist.piece(captured, capturedSquare)
        } else if (captured != 0) {
            h = h xor Zobrist.piece(captured, to)
        }
        capturedStack[ply] = captured
        if (captured != 0 || (piece and 7) == Piece.PAWN) halfmoveClock = 0

        b[from] = 0
        h = h xor Zobrist.piece(piece, from)
        val placed = if (move.promotion != Piece.NONE) Piece.of(us, move.promotion) else piece
        b[to] = placed
        h = h xor Zobrist.piece(placed, to)

        if ((piece and 7) == Piece.KING) {
            kingSquares[us] = to
            if (flags and Move.FLAG_CASTLE != 0) {
                val rookFrom = castleRookFrom(to)
                val rookTo = castleRookTo(to)
                val rook = b[rookFrom]
                b[rookFrom] = 0
                b[rookTo] = rook
                h = h xor Zobrist.piece(rook, rookFrom) xor Zobrist.piece(rook, rookTo)
            }
        }

        val newRights = castlingRights and CASTLE_MASK[from] and CASTLE_MASK[to]
        if (newRights != castlingRights) {
            h = h xor Zobrist.CASTLING[castlingRights] xor Zobrist.CASTLING[newRights]
            castlingRights = newRights
        }

        if (flags and Move.FLAG_DOUBLE_PUSH != 0) {
            val enemyPawn = Piece.of(them, Piece.PAWN)
            val f = to and 7
            if ((f > 0 && b[to - 1] == enemyPawn) || (f < 7 && b[to + 1] == enemyPawn)) {
                enPassantSquare = (from + to) ushr 1
                h = h xor Zobrist.EN_PASSANT_FILE[f]
            }
        }

        if (us == Piece.BLACK) fullmoveNumber++
        sideToMove = them
        hash = h xor Zobrist.SIDE
        ply++
    }

    fun unmakeMove() {
        check(ply > 0) { "No move to unmake" }
        ply--
        val move = Move(moveStack[ply])
        val us = sideToMove xor 1
        sideToMove = us
        val from = move.from
        val to = move.to
        val b = board
        val captured = capturedStack[ply]
        var piece = b[to]
        if (move.promotion != Piece.NONE) piece = Piece.of(us, Piece.PAWN)
        b[from] = piece
        if (move.isEnPassant) {
            b[to] = 0
            b[if (us == Piece.WHITE) to - 8 else to + 8] = captured
        } else {
            b[to] = captured
        }
        if ((piece and 7) == Piece.KING) {
            kingSquares[us] = from
            if (move.isCastle) {
                val rookFrom = castleRookFrom(to)
                val rookTo = castleRookTo(to)
                b[rookFrom] = b[rookTo]
                b[rookTo] = 0
            }
        }
        castlingRights = castlingStack[ply]
        enPassantSquare = epStack[ply]
        halfmoveClock = halfmoveStack[ply]
        hash = hashStack[ply]
        if (us == Piece.BLACK) fullmoveNumber--
    }

    /** Passes the turn (search-only, for null-move pruning). Must be paired with [unmakeNullMove]. */
    internal fun makeNullMove() {
        if (ply == moveStack.size) growStacks()
        moveStack[ply] = Move.NONE.bits
        capturedStack[ply] = 0
        castlingStack[ply] = castlingRights
        epStack[ply] = enPassantSquare
        halfmoveStack[ply] = halfmoveClock
        hashStack[ply] = hash
        var h = hash
        if (enPassantSquare != Square.NONE) h = h xor Zobrist.EN_PASSANT_FILE[enPassantSquare and 7]
        enPassantSquare = Square.NONE
        // A null move breaks repetition chains, like an irreversible move.
        halfmoveClock = 0
        sideToMove = sideToMove xor 1
        hash = h xor Zobrist.SIDE
        ply++
    }

    internal fun unmakeNullMove() {
        ply--
        sideToMove = sideToMove xor 1
        enPassantSquare = epStack[ply]
        halfmoveClock = halfmoveStack[ply]
        hash = hashStack[ply]
    }

    /** True if [color] has any piece other than king and pawns (null-move zugzwang guard). */
    internal fun hasNonPawnMaterial(color: Int): Boolean {
        for (sq in 0 until 64) {
            val p = board[sq]
            if (p != 0 && (p shr 3) == color) {
                val t = p and 7
                if (t != Piece.PAWN && t != Piece.KING) return true
            }
        }
        return false
    }

    private fun growStacks() {
        val size = moveStack.size * 2
        moveStack = moveStack.copyOf(size)
        capturedStack = capturedStack.copyOf(size)
        castlingStack = castlingStack.copyOf(size)
        epStack = epStack.copyOf(size)
        halfmoveStack = halfmoveStack.copyOf(size)
        hashStack = hashStack.copyOf(size)
    }

    // ------------------------------------------------------------------------------------------
    // Draw detection
    // ------------------------------------------------------------------------------------------

    /** How many times the current position has occurred (including now), within the reversible window. */
    fun repetitionCount(): Int {
        var count = 1
        val limit = max(0, ply - halfmoveClock)
        var i = ply - 2
        while (i >= limit) {
            if (hashStack[i] == hash) count++
            i -= 2
        }
        return count
    }

    /** True if the current position already occurred at least once before (used by search). */
    internal fun isRepetition(): Boolean {
        val limit = max(0, ply - halfmoveClock)
        var i = ply - 2
        while (i >= limit) {
            if (hashStack[i] == hash) return true
            i -= 2
        }
        return false
    }

    /**
     * Dead positions by material: K v K, K+minor v K, and any number of bishops (either side)
     * all standing on squares of the same color.
     */
    fun isInsufficientMaterial(): Boolean {
        var knights = 0
        var lightBishops = 0
        var darkBishops = 0
        for (sq in 0 until 64) {
            when (board[sq] and 7) {
                Piece.PAWN, Piece.ROOK, Piece.QUEEN -> return false
                Piece.KNIGHT -> knights++
                Piece.BISHOP -> if (Square.isLight(sq)) lightBishops++ else darkBishops++
            }
        }
        val minors = knights + lightBishops + darkBishops
        if (minors <= 1) return true
        return knights == 0 && (lightBishops == 0 || darkBishops == 0)
    }

    // ------------------------------------------------------------------------------------------
    // Copy / FEN
    // ------------------------------------------------------------------------------------------

    fun copy(): Position {
        val p = Position()
        board.copyInto(p.board)
        p.sideToMove = sideToMove
        p.castlingRights = castlingRights
        p.enPassantSquare = enPassantSquare
        p.halfmoveClock = halfmoveClock
        p.fullmoveNumber = fullmoveNumber
        p.hash = hash
        p.ply = ply
        kingSquares.copyInto(p.kingSquares)
        p.moveStack = moveStack.copyOf()
        p.capturedStack = capturedStack.copyOf()
        p.castlingStack = castlingStack.copyOf()
        p.epStack = epStack.copyOf()
        p.halfmoveStack = halfmoveStack.copyOf()
        p.hashStack = hashStack.copyOf()
        return p
    }

    fun computeHash(): Long {
        var h = 0L
        for (sq in 0 until 64) if (board[sq] != 0) h = h xor Zobrist.piece(board[sq], sq)
        h = h xor Zobrist.CASTLING[castlingRights]
        if (enPassantSquare != Square.NONE) h = h xor Zobrist.EN_PASSANT_FILE[enPassantSquare and 7]
        if (sideToMove == Piece.BLACK) h = h xor Zobrist.SIDE
        return h
    }

    fun toFen(): String {
        val sb = StringBuilder()
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0 until 8) {
                val p = board[Square.of(file, rank)]
                if (p == 0) {
                    empty++
                } else {
                    if (empty > 0) sb.append(empty).also { empty = 0 }
                    sb.append(Piece.toChar(p))
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }
        sb.append(if (sideToMove == Piece.WHITE) " w " else " b ")
        if (castlingRights == 0) {
            sb.append('-')
        } else {
            if (castlingRights and WHITE_KINGSIDE != 0) sb.append('K')
            if (castlingRights and WHITE_QUEENSIDE != 0) sb.append('Q')
            if (castlingRights and BLACK_KINGSIDE != 0) sb.append('k')
            if (castlingRights and BLACK_QUEENSIDE != 0) sb.append('q')
        }
        sb.append(' ')
        sb.append(if (enPassantSquare == Square.NONE) "-" else Square.name(enPassantSquare))
        sb.append(' ').append(halfmoveClock).append(' ').append(fullmoveNumber)
        return sb.toString()
    }

    companion object {
        const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        /** Upper bound on pseudo-legal moves in any reachable position (max legal is 218). */
        const val MAX_MOVES = 320
        private const val INITIAL_STACK = 256

        const val WHITE_KINGSIDE = 1
        const val WHITE_QUEENSIDE = 2
        const val BLACK_KINGSIDE = 4
        const val BLACK_QUEENSIDE = 8

        private const val A1 = 0
        private const val B1 = 1
        private const val C1 = 2
        private const val D1 = 3
        private const val E1 = 4
        private const val F1 = 5
        private const val G1 = 6
        private const val H1 = 7
        private const val A8 = 56
        private const val B8 = 57
        private const val C8 = 58
        private const val D8 = 59
        private const val E8 = 60
        private const val F8 = 61
        private const val G8 = 62
        private const val H8 = 63

        /** Rights that survive a move touching each square (moving from it or capturing on it). */
        private val CASTLE_MASK = IntArray(64) { 15 }.also {
            it[A1] = 15 and WHITE_QUEENSIDE.inv()
            it[E1] = 15 and (WHITE_KINGSIDE or WHITE_QUEENSIDE).inv()
            it[H1] = 15 and WHITE_KINGSIDE.inv()
            it[A8] = 15 and BLACK_QUEENSIDE.inv()
            it[E8] = 15 and (BLACK_KINGSIDE or BLACK_QUEENSIDE).inv()
            it[H8] = 15 and BLACK_KINGSIDE.inv()
        }

        internal fun castleRookFrom(kingTo: Int): Int = if ((kingTo and 7) == 6) kingTo + 1 else kingTo - 2
        internal fun castleRookTo(kingTo: Int): Int = if ((kingTo and 7) == 6) kingTo - 1 else kingTo + 1

        fun startPosition(): Position = fromFen(START_FEN)

        /** Parses and validates a FEN string. Throws [IllegalArgumentException] if malformed or illegal. */
        fun fromFen(fen: String): Position {
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.size >= 4) { "FEN needs at least 4 fields: '$fen'" }
            val p = Position()

            val rows = parts[0].split('/')
            require(rows.size == 8) { "FEN board needs 8 ranks" }
            val kings = IntArray(2)
            for ((rowIndex, row) in rows.withIndex()) {
                val rank = 7 - rowIndex
                var file = 0
                for (c in row) {
                    if (c.isDigit()) {
                        val n = c - '0'
                        require(n in 1..8) { "Bad empty count '$c'" }
                        file += n
                    } else {
                        val piece = Piece.fromChar(c)
                        require(piece != Piece.NONE) { "Bad piece '$c'" }
                        require(file < 8) { "Rank $rank overflows" }
                        val sq = Square.of(file, rank)
                        if (Piece.type(piece) == Piece.PAWN) require(rank in 1..6) { "Pawn on back rank" }
                        if (Piece.type(piece) == Piece.KING) {
                            kings[Piece.color(piece)]++
                            p.kingSquares[Piece.color(piece)] = sq
                        }
                        p.board[sq] = piece
                        file++
                    }
                    require(file <= 8) { "Rank $rank overflows" }
                }
                require(file == 8) { "Rank $rank has $file files" }
            }
            require(kings[0] == 1 && kings[1] == 1) { "Each side needs exactly one king" }

            p.sideToMove = when (parts[1]) {
                "w" -> Piece.WHITE
                "b" -> Piece.BLACK
                else -> throw IllegalArgumentException("Bad side to move '${parts[1]}'")
            }

            var rights = 0
            if (parts[2] != "-") {
                for (c in parts[2]) {
                    rights = rights or when (c) {
                        'K' -> WHITE_KINGSIDE
                        'Q' -> WHITE_QUEENSIDE
                        'k' -> BLACK_KINGSIDE
                        'q' -> BLACK_QUEENSIDE
                        else -> throw IllegalArgumentException("Bad castling field '${parts[2]}'")
                    }
                }
            }
            // Drop rights that the piece placement cannot support.
            val wk = Piece.of(Piece.WHITE, Piece.KING)
            val bk = Piece.of(Piece.BLACK, Piece.KING)
            val wr = Piece.of(Piece.WHITE, Piece.ROOK)
            val br = Piece.of(Piece.BLACK, Piece.ROOK)
            if (p.board[E1] != wk || p.board[H1] != wr) rights = rights and WHITE_KINGSIDE.inv()
            if (p.board[E1] != wk || p.board[A1] != wr) rights = rights and WHITE_QUEENSIDE.inv()
            if (p.board[E8] != bk || p.board[H8] != br) rights = rights and BLACK_KINGSIDE.inv()
            if (p.board[E8] != bk || p.board[A8] != br) rights = rights and BLACK_QUEENSIDE.inv()
            p.castlingRights = rights

            if (parts[3] != "-") {
                val ep = Square.parse(parts[3])
                val expectedRank = if (p.sideToMove == Piece.WHITE) 5 else 2
                require(Square.rank(ep) == expectedRank) { "Bad en-passant square '${parts[3]}'" }
                // Keep it only when a capture is actually available, matching makeMove's convention.
                val pushed = if (p.sideToMove == Piece.WHITE) ep - 8 else ep + 8
                val ourPawn = Piece.of(p.sideToMove, Piece.PAWN)
                val f = Square.file(pushed)
                if ((f > 0 && p.board[pushed - 1] == ourPawn) || (f < 7 && p.board[pushed + 1] == ourPawn)) {
                    p.enPassantSquare = ep
                }
            }

            p.halfmoveClock = parts.getOrNull(4)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            p.fullmoveNumber = parts.getOrNull(5)?.toIntOrNull()?.coerceAtLeast(1) ?: 1

            require(!p.isSquareAttacked(p.kingSquares[p.sideToMove xor 1], p.sideToMove)) {
                "Side not to move is in check"
            }
            p.hash = p.computeHash()
            return p
        }
    }
}
