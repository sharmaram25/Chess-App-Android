package app.ivory.chess.domain.engine

/** Why a game ended. */
enum class EndReason(val title: String) {
    CHECKMATE("Checkmate"),
    STALEMATE("Stalemate"),
    INSUFFICIENT_MATERIAL("Insufficient material"),
    THREEFOLD_REPETITION("Threefold repetition"),
    FIFTY_MOVE_RULE("Fifty-move rule"),
    RESIGNATION("Resignation"),
}

/** Final outcome. [winner] is a [Piece] color, or null for a draw. */
data class GameResult(val reason: EndReason, val winner: Int?) {
    val isDraw: Boolean get() = winner == null

    val pgnToken: String
        get() = when (winner) {
            null -> "1/2-1/2"
            Piece.WHITE -> "1-0"
            else -> "0-1"
        }
}

/** One played move with everything the UI needs to present it. */
data class MoveRecord(
    val move: Move,
    val san: String,
    /** The piece that moved (before promotion). */
    val piece: Int,
    /** The captured piece, or [Piece.NONE]. */
    val captured: Int,
    val givesCheck: Boolean,
) {
    val color: Int get() = Piece.color(piece)

    /** Where the captured piece stood (beside the pawn when en passant), or null without a capture. */
    val captureSquare: Int?
        get() = when {
            captured == Piece.NONE -> null
            move.isEnPassant -> if (color == Piece.WHITE) move.to - 8 else move.to + 8
            else -> move.to
        }
}

/**
 * Move numbers as a scoresheet writes them. A game from a set-up position may begin with Black:
 * that move is "1…", and White's reply is already move 2.
 */
object MoveNumber {
    /** The number of the move played at [ply] (1 = the first) by [color]. */
    fun of(ply: Int, color: Int): Int {
        val blackBegan = (ply % 2 == 1) == (color == Piece.BLACK)
        return (ply + if (blackBegan) 2 else 1) / 2
    }

    /** "12. Nf3" or "12… Nf3". */
    fun label(ply: Int, color: Int, san: String): String =
        "${of(ply, color)}${if (color == Piece.WHITE) "." else "…"} $san"
}

/**
 * A game of chess: a [Position] plus move records, redo stack and result tracking.
 * Pure Kotlin, no Android dependencies. Not thread-safe; owned by a single caller.
 */
class ChessGame(val startFen: String = Position.START_FEN) {
    private val position: Position = Position.fromFen(startFen)
    private val records = ArrayList<MoveRecord>()
    private val redoStack = ArrayList<Move>()
    private var resignedColor: Int? = null
    private var cachedLegal: List<Move>? = null

    var result: GameResult? = null
        private set

    init {
        updateResult()
    }

    val history: List<MoveRecord> get() = records.toList()
    val plyCount: Int get() = records.size
    val sideToMove: Int get() = position.sideToMove
    val isOver: Boolean get() = result != null
    val canUndo: Boolean get() = records.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty() && resignedColor == null
    val lastRecord: MoveRecord? get() = records.lastOrNull()

    fun pieceAt(square: Int): Int = position.pieceAt(square)
    fun board(): IntArray = position.boardCopy()
    fun inCheck(): Boolean = position.inCheck()
    fun kingSquare(color: Int): Int = position.kingSquare(color)
    fun toFen(): String = position.toFen()

    /** A detached copy of the live position, including history (safe to search on another thread). */
    fun positionCopy(): Position = position.copy()

    fun legalMoves(): List<Move> {
        if (result != null) return emptyList()
        return cachedLegal ?: position.legalMoves().also { cachedLegal = it }
    }

    fun legalMovesFrom(square: Int): List<Move> = legalMoves().filter { it.from == square }

    fun isLegal(move: Move): Boolean = move in legalMoves()

    /** Finds the legal move from/to; for promotions [promotion] picks the piece (defaults to any match). */
    fun findMove(from: Int, to: Int, promotion: Int = Piece.NONE): Move? =
        legalMoves().firstOrNull {
            it.from == from && it.to == to && (promotion == Piece.NONE || it.promotion == promotion)
        }

    fun findUci(uci: String): Move? = legalMoves().firstOrNull { it.uci() == uci }

    fun findSan(san: String): Move? = if (result != null) null else San.parse(position, san)

    /** Plays a legal move. Clears the redo stack. */
    fun play(move: Move): MoveRecord {
        val record = playInternal(move)
        redoStack.clear()
        return record
    }

    fun playUci(uci: String): MoveRecord =
        play(requireNotNull(findUci(uci)) { "Illegal move $uci in ${toFen()}" })

    fun playSan(san: String): MoveRecord =
        play(requireNotNull(findSan(san)) { "Illegal move $san in ${toFen()}" })

    private fun playInternal(move: Move): MoveRecord {
        check(result == null) { "Game is over" }
        val legal = legalMoves()
        require(move in legal) { "Illegal move ${move.uci()} in ${toFen()}" }
        val san = San.of(position, move, legal)
        val piece = position.pieceAt(move.from)
        val captured = when {
            move.isEnPassant -> Piece.of(Piece.opposite(position.sideToMove), Piece.PAWN)
            else -> position.pieceAt(move.to)
        }
        position.makeMove(move)
        val record = MoveRecord(move, san, piece, captured, position.inCheck())
        records.add(record)
        cachedLegal = null
        updateResult()
        return record
    }

    /** Takes back the last move (also clears a resignation). Returns the undone record. */
    fun undo(): MoveRecord? {
        if (records.isEmpty()) return null
        position.unmakeMove()
        val record = records.removeAt(records.lastIndex)
        redoStack.add(record.move)
        resignedColor = null
        cachedLegal = null
        updateResult()
        return record
    }

    fun redo(): MoveRecord? {
        if (!canRedo || result != null) return null
        val move = redoStack.removeAt(redoStack.lastIndex)
        return playInternal(move)
    }

    fun resign(color: Int) {
        if (result != null) return
        resignedColor = color
        updateResult()
    }

    /** The position after [ply] moves (0 = start), rebuilt from the start position. */
    fun positionAt(ply: Int): Position {
        require(ply in 0..records.size) { "Ply $ply out of range" }
        val p = Position.fromFen(startFen)
        for (i in 0 until ply) p.makeMove(records[i].move)
        return p
    }

    /** Pieces captured by [color] (i.e. opponent pieces), in capture order. */
    fun capturedBy(color: Int): List<Int> =
        records.filter { it.color == color && it.captured != Piece.NONE }.map { it.captured }

    private fun updateResult() {
        result = computeResult()
    }

    private fun computeResult(): GameResult? {
        resignedColor?.let { return GameResult(EndReason.RESIGNATION, Piece.opposite(it)) }
        if (!position.hasLegalMove()) {
            return if (position.inCheck()) {
                GameResult(EndReason.CHECKMATE, Piece.opposite(position.sideToMove))
            } else {
                GameResult(EndReason.STALEMATE, null)
            }
        }
        if (position.isInsufficientMaterial()) return GameResult(EndReason.INSUFFICIENT_MATERIAL, null)
        if (position.repetitionCount() >= 3) return GameResult(EndReason.THREEFOLD_REPETITION, null)
        if (position.halfmoveClock >= 100) return GameResult(EndReason.FIFTY_MOVE_RULE, null)
        return null
    }

    /** Full PGN with the seven-tag roster (plus SetUp/FEN for non-standard starts). */
    fun toPgn(
        white: String = "White",
        black: String = "Black",
        event: String = "Casual game",
        date: String = "????.??.??",
    ): String {
        val resultToken = result?.pgnToken ?: "*"
        val sb = StringBuilder()
        fun tag(name: String, value: String) {
            sb.append('[').append(name).append(" \"").append(value.replace("\"", "'")).append("\"]\n")
        }
        tag("Event", event)
        tag("Site", "Ivory Chess")
        tag("Date", date)
        tag("Round", "-")
        tag("White", white)
        tag("Black", black)
        tag("Result", resultToken)
        if (startFen != Position.START_FEN) {
            tag("SetUp", "1")
            tag("FEN", startFen)
        }
        sb.append('\n')
        sb.append(movetext()).append(if (records.isEmpty()) "" else " ").append(resultToken)
        return sb.toString()
    }

    /** Move text without result token, e.g. `1. e4 e5 2. Nf3`. */
    fun movetext(): String {
        val start = Position.fromFen(startFen)
        var moveNumber = start.fullmoveNumber
        var color = start.sideToMove
        val sb = StringBuilder()
        for ((i, r) in records.withIndex()) {
            if (color == Piece.WHITE) {
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(moveNumber).append(". ")
            } else if (i == 0) {
                sb.append(moveNumber).append("... ")
            } else {
                sb.append(' ')
            }
            sb.append(r.san)
            if (color == Piece.BLACK) moveNumber++
            color = Piece.opposite(color)
        }
        return sb.toString()
    }
}
