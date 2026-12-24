package app.ivory.chess.domain.insight

import app.ivory.chess.domain.analysis.Eval
import app.ivory.chess.domain.analysis.GameAnalysis
import app.ivory.chess.domain.analysis.MoveQuality
import app.ivory.chess.domain.bot.SearchEngine
import app.ivory.chess.domain.engine.Attacks
import app.ivory.chess.domain.engine.EndReason
import app.ivory.chess.domain.engine.GameResult
import app.ivory.chess.domain.engine.Move
import app.ivory.chess.domain.engine.MoveNumber
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import app.ivory.chess.domain.engine.San
import app.ivory.chess.domain.learn.LessonCategory
import app.ivory.chess.domain.learn.LessonLibrary
import app.ivory.chess.domain.learn.LessonStep
import kotlin.math.abs
import kotlin.math.max

/**
 * What happened in a game, in the language of the Learn page: the opening, the tactics and
 * mating patterns that were played, the rules that came up, and the chances that were missed.
 * Every finding names the lesson that teaches it, so a result can say "you studied this" or
 * "you found this on your own".
 */

/** A recognised idea. [lessonId] is the lesson that teaches it, if there is one. */
enum class Motif(val title: String, val lessonId: String?, val weight: Int) {
    BACK_RANK_MATE("Back-rank mate", "mate-back-rank", 100),
    SMOTHERED_MATE("Smothered mate", "mate-smothered", 100),
    ARABIAN_MATE("Arabian mate", "mate-arabian", 100),
    LADDER_MATE("Ladder mate", "mate-ladder", 95),
    EPAULETTE_MATE("Epaulette mate", "mate-epaulette", 100),
    QUICK_MATE("A trap-door mate", "mate-traps", 95),
    QUEEN_MATE("King and queen technique", "kq-vs-k", 90),
    CHECKMATE("Checkmate", "check", 85),
    SACRIFICE("Sacrifice", "demolition", 88),
    DOUBLE_CHECK("Double check", "discovered", 75),
    FORK("Fork", "fork", 70),
    SKEWER("Skewer", "skewer", 68),
    DISCOVERED_CHECK("Discovered check", "discovered", 64),
    PIN("Pin", "pin", 60),
    PERPETUAL("Perpetual check", "perpetual", 72),
    STALEMATE_SAVE("Saved by stalemate", "stalemate-tricks", 74),
    WIN_MATERIAL("Winning material", "values", 52),
    UNDERPROMOTION("Underpromotion", "promotion", 58),
    PROMOTION("Promotion", "promotion", 40),
    EN_PASSANT("En passant", "en-passant", 45),
    CASTLING("Castling", "castling", 10),
}

/** How an idea was carried out. */
enum class Execution(val label: String) {
    /** Played, and it worked. */
    PLAYED("Played"),
    /** Set up, but the follow-up that would have cashed it in was not played. */
    UNFINISHED("Unfinished"),
    /** Tried, but the opponent had an answer. */
    FAILED("Didn't land"),
    /** It was there, and something else was played. */
    MISSED("Missed"),
    /** Found, but a move after it was first available. */
    LATE("A move late"),
    /** The right idea with its moves in the wrong order. */
    WRONG_ORDER("Wrong order"),
}

/**
 * One finding: [motif], carried out as [execution] by [color] at [ply] (1-based, the move in
 * [san]). [line] is the better continuation, in SAN, when there was one.
 */
data class Moment(
    val ply: Int,
    val color: Int,
    val motif: Motif,
    val execution: Execution,
    val san: String,
    /** A short, specific explanation: "on the king and the rook". */
    val detail: String,
    val line: List<String> = emptyList(),
) {
    val lessonId: String? get() = motif.lessonId

    /** Moments the mover can be pleased with. */
    val achieved: Boolean get() = execution == Execution.PLAYED || execution == Execution.LATE

    /** "18. Nc7+" or "18… Nc7+". */
    val label: String get() = MoveNumber.label(ply, color, san)
}

/** The opening the game followed, as far as the lesson library knows it. */
data class OpeningMatch(
    val name: String,
    val variation: String?,
    /** Lessons whose lines this game followed (several when the position is shared). */
    val lessonIds: List<String>,
    /** Last ply still on a known line. */
    val depthPly: Int,
    /** Colour that first left the known lines, or null if the game never did within them. */
    val leftBy: Int?,
)

data class GameInsight(val opening: OpeningMatch?, val moments: List<Moment>)

object GameInsights {

    /**
     * Reads a finished game. With [analysis] the reader also sees what could have happened, so
     * it can tell a missed, late, unfinished or reordered idea from one that was played.
     */
    fun analyse(
        startFen: String,
        moves: List<Move>,
        result: GameResult?,
        analysis: GameAnalysis? = null,
    ): GameInsight {
        val opening = if (startFen == Position.START_FEN) Openings.recognise(moves) else null
        return GameInsight(opening, TacticReader(startFen, moves, result, analysis).read())
    }
}

// ------------------------------------------------------------------------------------------------
// Openings
// ------------------------------------------------------------------------------------------------

/**
 * Recognises openings by position, so a transposed move order still finds its name: every
 * position along every line of the Openings lessons is indexed by its placement, side to move
 * and castling rights.
 */
object Openings {
    private class Entry(val lessonId: String, val opening: String, val variation: String, val section: String, val ply: Int)

    private val index: Map<String, List<Entry>> by lazy {
        val map = HashMap<String, MutableList<Entry>>()
        for (lesson in LessonLibrary.lessons) {
            if (lesson.category != LessonCategory.OPENINGS) continue
            for (step in lesson.steps) {
                if (step !is LessonStep.Demo || step.fen != Position.START_FEN) continue
                val pos = Position.startPosition()
                for ((ply, m) in step.moves.withIndex()) {
                    val move = San.parse(pos, m.san) ?: break
                    pos.makeMove(move)
                    map.getOrPut(key(pos)) { mutableListOf() } += Entry(lesson.id, lesson.title, step.title, lesson.section, ply + 1)
                }
            }
        }
        map
    }

    internal fun key(pos: Position): String = pos.toFen().split(' ').take(3).joinToString(" ")

    fun recognise(moves: List<Move>): OpeningMatch? {
        val pos = Position.startPosition()
        var best: List<Entry>? = null
        var bestPly = 0
        var leftAt = -1
        for ((i, m) in moves.withIndex()) {
            if (i >= 40) break
            pos.makeMove(m)
            val hit = index[key(pos)]
            if (hit != null) {
                best = hit
                bestPly = i + 1
                leftAt = -1
            } else if (leftAt < 0 && best != null) {
                leftAt = i + 1
            }
        }
        val entries = best ?: return null
        // One position after a single move says little; wait for the opening to declare itself.
        val lessons = entries.map { it.lessonId }.distinct()
        if (bestPly < 2 || (bestPly < 4 && lessons.size > 2)) return null
        val first = entries.first()
        val unique = lessons.size == 1
        return OpeningMatch(
            name = if (unique) first.opening else first.section.substringBefore(" · "),
            variation = if (unique) entries.map { it.variation }.distinct().singleOrNull() else null,
            lessonIds = lessons,
            depthPly = bestPly,
            leftBy = if (leftAt > 0) (if (leftAt % 2 == 1) Piece.WHITE else Piece.BLACK) else null,
        )
    }
}

// ------------------------------------------------------------------------------------------------
// Tactics, mates and rules
// ------------------------------------------------------------------------------------------------

/** A tactical shape found on a sequence of positions. */
private class Shape(val motif: Motif, val detail: String, val targets: List<Int> = emptyList())

/**
 * Reads tactics from sequences of positions: the game as played, and the engine's expected
 * lines from the analysis. The same detectors serve both, so "what happened" and "what could
 * have happened" are judged by one standard.
 */
private class TacticReader(
    private val startFen: String,
    private val moves: List<Move>,
    private val result: GameResult?,
    private val analysis: GameAnalysis?,
) {
    private val positions = ArrayList<Position>(moves.size + 1)
    private val sans = ArrayList<String>(moves.size)
    private val found = ArrayList<Moment>()
    private val see = SearchEngine(8)

    init {
        val walker = Position.fromFen(startFen)
        positions += walker.copy()
        for (m in moves) {
            sans += San.of(walker, m)
            walker.makeMove(m)
            positions += walker.copy()
        }
    }

    fun read(): List<Moment> {
        val castled = BooleanArray(2)
        for (i in moves.indices) {
            val move = moves[i]
            val color = positions[i].sideToMove
            val ply = i + 1
            val san = sans[i]
            when {
                move.isCastle && !castled[color] -> {
                    castled[color] = true
                    add(ply, color, Motif.CASTLING, Execution.PLAYED, san, if ((move.to and 7) == 6) "Kingside, the king tucked away" else "Queenside, the rook straight to the centre")
                }
                move.isEnPassant -> add(ply, color, Motif.EN_PASSANT, Execution.PLAYED, san, "Capturing a pawn that had just passed")
                move.isPromotion && move.promotion != Piece.QUEEN ->
                    add(ply, color, Motif.UNDERPROMOTION, Execution.PLAYED, san, "Choosing a ${name(move.promotion)} over a queen")
                move.isPromotion -> add(ply, color, Motif.PROMOTION, Execution.PLAYED, san, "A pawn crowned on the last rank")
            }
            if (!move.isCastle) playedTactics(i, color)
            playedSacrifice(i, color)
            if (analysis != null) chances(i, color)
        }
        finalMate()
        endings()
        return tidy(found)
    }

    private fun add(ply: Int, color: Int, motif: Motif, execution: Execution, san: String, detail: String, line: List<String> = emptyList()) {
        found += Moment(ply, color, motif, execution, san, detail, line)
    }

    /** One finding per move (the weightiest), and a late find replaces the plain miss before it. */
    private fun tidy(list: List<Moment>): List<Moment> {
        val late = list.filter { it.execution == Execution.LATE }
        return list
            .filterNot { m -> late.any { l -> l.color == m.color && l.motif == m.motif && m.execution == Execution.MISSED && l.ply - m.ply == 2 } }
            .filterNot { m -> late.any { l -> l.ply == m.ply && m.execution == Execution.PLAYED && l.motif == m.motif } }
            .groupBy { it.ply }
            .map { (_, at) -> at.maxBy { it.motif.weight + if (it.execution == Execution.PLAYED) 0 else 1 } }
            .sortedWith(compareByDescending<Moment> { it.motif.weight }.thenBy { it.ply })
    }

    // ---- what was played

    private fun playedTactics(i: Int, color: Int) {
        val move = moves[i]
        val ply = i + 1
        val san = sans[i]
        val shape = shapeOf(positions, moves, i, color, follow = 4)
        if (shape != null) {
            add(ply, color, shape.motif, Execution.PLAYED, san, shape.detail)
            return
        }
        // A double attack that did not pay off: unfinished, or answered?
        val after = positions[i + 1]
        val targets = doubleAttackTargets(after, move, color)
        if (targets.size < 2 || targets.none { (after.pieceAt(it) and 7) == Piece.KING || (after.pieceAt(it) and 7) >= Piece.ROOK }) return
        val names = targets.map { name(after.pieceAt(it) and 7) }.distinct().joinToString(" and the ")
        val reply = moves.getOrNull(i + 1) ?: return
        val replySan = sans[i + 1]
        when {
            reply.to == move.to -> add(ply, color, Motif.FORK, Execution.FAILED, san, "On the $names, but $replySan simply took the ${name(after.pieceAt(move.to) and 7)}")
            positions[i + 2].inCheck() -> add(ply, color, Motif.FORK, Execution.FAILED, san, "On the $names, but $replySan answered with a check first")
            else -> {
                val follow = moves.getOrNull(i + 2) ?: return
                val there = positions[i + 2]
                // The fork stands: can a forked piece still be taken with profit?
                for (t in targets) {
                    val victim = there.pieceAt(t)
                    if (victim == 0 || (victim shr 3) == color || (victim and 7) == Piece.KING) continue
                    if (there.pieceAt(move.to) != after.pieceAt(move.to)) break
                    val capture = there.legalMoves().firstOrNull { it.from == move.to && it.to == t } ?: continue
                    if (see.see(there, capture) < 100 || follow == capture) continue
                    val captureSan = San.of(there, capture)
                    add(
                        ply, color, Motif.FORK, Execution.UNFINISHED, san,
                        "On the $names, then ${sans[i + 2]} let the ${name(victim and 7)} go. $captureSan would have won it",
                        listOf(captureSan),
                    )
                    return
                }
                val review = analysis?.moves?.getOrNull(i)
                if (review != null && review.quality.isError) {
                    add(ply, color, Motif.FORK, Execution.FAILED, san, "On the $names, but $replySan saved both")
                }
            }
        }
    }

    /** Material offered on purpose, and the review agrees it was right. */
    private fun playedSacrifice(i: Int, color: Int) {
        val review = analysis?.moves?.getOrNull(i) ?: return
        if (review.quality != MoveQuality.BEST && review.quality != MoveQuality.EXCELLENT && review.quality != MoveQuality.GOOD) return
        val exchange = see.see(positions[i], moves[i])
        if (exchange > -200) return
        val winAfter = if (color == Piece.WHITE) review.evalAfter.whiteWinPercent else 100 - review.evalAfter.whiteWinPercent
        if (winAfter < 45) return
        add(i + 1, color, Motif.SACRIFICE, Execution.PLAYED, sans[i], "Gave up ${material(-exchange)} for the attack, and it was right")
    }

    // ---- what could have been played

    /**
     * Uses the engine's line from the position before each move to find ideas that were there:
     * mates let slip, tactics missed, found a move late, or played in the wrong order.
     */
    private fun chances(i: Int, color: Int) {
        val a = analysis ?: return
        val review = a.moves.getOrNull(i) ?: return
        val line = review.line
        if (line.isEmpty() || review.quality == MoveQuality.BEST || review.quality == MoveQuality.BOOK || review.quality == MoveQuality.FORCED) return
        val ply = i + 1
        val san = sans[i]
        val lineSan = review.lineSan

        // A forced mate let slip.
        val mateBefore = review.evalBefore.mate?.takeIf { (review.evalBefore.cp > 0) == (color == Piece.WHITE) }
        val stillMate = review.evalAfter.mate != null && (review.evalAfter.cp > 0) == (color == Piece.WHITE)
        if (mateBefore != null && mateBefore > 0 && !stillMate) {
            val previous = a.moves.getOrNull(i - 2)
            val wasMating = previous != null && previous.evalAfter.mate != null && (previous.evalAfter.cp > 0) == (color == Piece.WHITE)
            add(
                ply, color, Motif.CHECKMATE, if (wasMating) Execution.UNFINISHED else Execution.MISSED, san,
                if (wasMating) "The mating attack was still on: mate in $mateBefore" else "Mate in $mateBefore was on the board",
                lineSan.take(mateBefore * 2 - 1),
            )
            return
        }
        if (!review.quality.isError) return

        // What was the engine's idea, judged on its own line?
        val hypo = ArrayList<Position>(line.size + 1)
        val walker = positions[i].copy()
        hypo += walker.copy()
        val legalLine = ArrayList<Move>(line.size)
        for (m in line) {
            if (m !in walker.legalMoves()) break
            walker.makeMove(m)
            legalLine += m
            hypo += walker.copy()
        }
        if (legalLine.isEmpty()) return
        val idea = shapeOf(hypo, legalLine, 0, color, follow = legalLine.size) ?: winsMaterial(hypo, color) ?: return
        val ideaFirst = legalLine[0]
        val nextOwn = moves.getOrNull(i + 2)
        when {
            // Found one move later: the same piece to the same square.
            nextOwn != null && nextOwn.from == ideaFirst.from && nextOwn.to == ideaFirst.to ->
                add(i + 3, color, idea.motif, Execution.LATE, sans[i + 2], "${idea.detail}. It was already there a move earlier", lineSan)
            // The second step of the idea, played first.
            legalLine.size >= 3 && moves[i].from == legalLine[2].from && moves[i].to == legalLine[2].to ->
                add(ply, color, idea.motif, Execution.WRONG_ORDER, san, "The right idea, but ${lineSan.first()} had to come first", lineSan)
            // Hindsight: the move played cost nothing after all.
            cameGood(i, color, review.evalBefore) -> Unit
            else -> add(ply, color, idea.motif, Execution.MISSED, san, idea.detail, lineSan)
        }
    }

    /**
     * Whether the move at [i] turned out as good as the engine's idea: [color] mated soon after,
     * or regained the same winning chances within a few moves while the opponent made no error
     * (so the gain was the move's own, and the first look simply saw too short).
     */
    private fun cameGood(i: Int, color: Int, before: Eval): Boolean {
        if (result?.reason == EndReason.CHECKMATE && result.winner == color && moves.size - i <= 9) return true
        val a = analysis ?: return false
        val target = winFor(before, color) - 3.0
        for (k in i + 2..minOf(i + 6, a.moves.lastIndex) step 2) {
            if (a.moves[k - 1].quality.isError) return false
            if (winFor(a.moves[k].evalBefore, color) >= target) return true
        }
        return false
    }

    private fun winFor(e: Eval, color: Int): Double = if (color == Piece.WHITE) e.whiteWinPercent else 100 - e.whiteWinPercent

    private fun winsMaterial(line: List<Position>, color: Int): Shape? {
        val gain = (1 until line.size).maxOfOrNull { settled(line[it], color) - balance(line[0], color) } ?: return null
        return if (gain >= 2) Shape(Motif.WIN_MATERIAL, "A line that wins ${pawns(gain)}") else null
    }

    // ---- shapes, on any sequence of positions

    /**
     * The tactic in move [i] of a sequence, confirmed by what follows in it: material won within
     * [follow] plies, or mate. Null when the move holds no recognisable, working tactic.
     */
    private fun shapeOf(seq: List<Position>, seqMoves: List<Move>, i: Int, color: Int, follow: Int): Shape? {
        val move = seqMoves[i]
        if (move.isCastle) return null
        val before = seq[i]
        val after = seq[i + 1]
        val end = minOf(i + 1 + follow, seq.lastIndex)
        val gain = (i + 1..end).maxOfOrNull { settled(seq[it], color) - balance(before, color) } ?: 0
        val mates = (i + 1..end).any { seq[it].sideToMove != color && seq[it].inCheck() && seq[it].legalMoves().isEmpty() }

        // Checks: double or discovered.
        if (after.inCheck()) {
            val king = after.kingSquare(color xor 1)
            val checkers = (0 until 64).filter { s -> after.pieceAt(s) != 0 && (after.pieceAt(s) shr 3) == color && king in attacksFrom(after, s) }
            if (checkers.size >= 2 && (gain >= 2 || mates)) return Shape(Motif.DOUBLE_CHECK, "Two pieces gave check at once, and only the king could move")
            if (checkers.size == 1 && checkers[0] != move.to && (gain >= 2 || mates)) {
                return Shape(Motif.DISCOVERED_CHECK, "The ${name(after.pieceAt(move.to) and 7)} stepped aside and unmasked a check")
            }
        }
        // Double attack.
        val targets = doubleAttackTargets(after, move, color)
        if (targets.size >= 2 && (gain >= 2 || mates)) {
            val type = after.pieceAt(move.to) and 7
            val title = when (type) { Piece.KNIGHT -> "Knight fork"; Piece.PAWN -> "Pawn fork"; Piece.QUEEN -> "Queen fork"; else -> "Fork" }
            val names = targets.sortedByDescending { value(after.pieceAt(it) and 7) }.map { name(after.pieceAt(it) and 7) }.distinct()
            return Shape(Motif.FORK, "$title on the ${names.joinToString(" and the ")}", targets)
        }
        // Lines through two pieces.
        val type = after.pieceAt(move.to) and 7
        if (type == Piece.BISHOP || type == Piece.ROOK || type == Piece.QUEEN) {
            val first = if (type == Piece.BISHOP) 4 else 0
            val last = if (type == Piece.ROOK) 3 else 7
            for (dir in first..last) {
                var front = -1
                for (t in Attacks.RAYS[dir][move.to]) {
                    val p = after.pieceAt(t)
                    if (p == 0) continue
                    if ((p shr 3) == color) break
                    if (front < 0) { front = t; continue }
                    val frontType = after.pieceAt(front) and 7
                    val backType = p and 7
                    if (frontType != Piece.KING && frontType != Piece.PAWN && (backType == Piece.KING || value(backType) > value(frontType)) && gain >= 2) {
                        return Shape(Motif.PIN, "Pinned the ${name(frontType)} to the ${name(backType)}", listOf(front, t))
                    }
                    if ((frontType == Piece.KING || value(frontType) > value(backType)) && backType != Piece.PAWN && gain >= 3) {
                        return Shape(Motif.SKEWER, "Through the ${name(frontType)} to the ${name(backType)} behind it", listOf(front, t))
                    }
                    break
                }
            }
        }
        // Material offered to force mate or win more back.
        if (see.see(before, move) <= -200 && (mates || gain >= 1)) {
            return Shape(Motif.SACRIFICE, if (mates) "A sacrifice that forces mate" else "A sacrifice that wins material back with interest")
        }
        if (mates) return Shape(Motif.CHECKMATE, "A forced mate")
        return null
    }

    /** Worthwhile enemy pieces the moved piece attacks at once (the king, bigger pieces, loose pieces). */
    private fun doubleAttackTargets(after: Position, move: Move, color: Int): List<Int> {
        val mover = after.pieceAt(move.to)
        if (mover == 0) return emptyList()
        val enemy = color xor 1
        return attacksFrom(after, move.to).filter { t ->
            val p = after.pieceAt(t)
            p != 0 && (p shr 3) == enemy && (p and 7) != Piece.PAWN &&
                ((p and 7) == Piece.KING || value(p and 7) > value(mover and 7) || !after.isSquareAttacked(t, enemy))
        }
    }

    // ---- the end of the game

    private fun finalMate() {
        if (result?.reason != EndReason.CHECKMATE || moves.isEmpty()) return
        val last = moves.size - 1
        val after = positions.last()
        val mover = positions[last].sideToMove
        val loser = mover xor 1
        val king = after.kingSquare(loser)
        val san = sans[last]
        val ply = moves.size
        val checkers = (0 until 64).filter { s -> after.pieceAt(s) != 0 && (after.pieceAt(s) shr 3) == mover && king in attacksFrom(after, s) }
        val checker = checkers.singleOrNull() ?: -1
        val checkerType = if (checker >= 0) after.pieceAt(checker) and 7 else 0
        val neighbours = Attacks.KING[king].toList()
        val own = { sq: Int -> after.pieceAt(sq) != 0 && (after.pieceAt(sq) shr 3) == loser }
        val backRank = if (loser == Piece.WHITE) 0 else 7
        val kRank = king shr 3
        val kFile = king and 7
        val loserPieces = (0 until 64).count { own(it) }
        val moverNonKing = (0 until 64).filter { after.pieceAt(it) != 0 && (after.pieceAt(it) shr 3) == mover && (after.pieceAt(it) and 7) != Piece.KING }
        val heavy = moverNonKing.filter { (after.pieceAt(it) and 7) == Piece.ROOK || (after.pieceAt(it) and 7) == Piece.QUEEN }
        val fromStart = startFen == Position.START_FEN
        val edge = kRank == 0 || kRank == 7 || kFile == 0 || kFile == 7
        val (motif, detail) = when {
            fromStart && ply <= 4 -> Motif.QUICK_MATE to "Fool's mate: the shortest game of all"
            fromStart && ply <= 10 && checkerType == Piece.QUEEN && (checker == 53 || checker == 13) -> Motif.QUICK_MATE to "Scholar's mate on the weak f-pawn"
            checkerType == Piece.KNIGHT && neighbours.all(own) -> Motif.SMOTHERED_MATE to "The king was buried by its own pieces"
            loserPieces == 1 && moverNonKing.size == 1 && (after.pieceAt(moverNonKing[0]) and 7) == Piece.QUEEN ->
                Motif.QUEEN_MATE to "King and queen drove the lone king to the edge"
            kRank == backRank && (checkerType == Piece.ROOK || checkerType == Piece.QUEEN) && (checker shr 3) == backRank &&
                neighbours.filter { (it shr 3) != backRank }.all(own) -> Motif.BACK_RANK_MATE to "The king's own pawns sealed its escape"
            checkerType == Piece.ROOK && edge && max(abs((checker and 7) - kFile), abs((checker shr 3) - kRank)) == 1 &&
                moverNonKing.any { (after.pieceAt(it) and 7) == Piece.KNIGHT && checker in attacksFrom(after, it) } ->
                Motif.ARABIAN_MATE to "Rook and knight together in the corner"
            checker >= 0 && heavy.size >= 2 && (
                ((kRank == 0 || kRank == 7) && (checker shr 3) == kRank && heavy.any { it != checker && abs((it shr 3) - kRank) == 1 }) ||
                    ((kFile == 0 || kFile == 7) && (checker and 7) == kFile && heavy.any { it != checker && abs((it and 7) - kFile) == 1 })
                ) -> Motif.LADDER_MATE to "Two heavy pieces walked the king to the edge"
            checkerType == Piece.QUEEN && kFile in 1..6 &&
                listOf(king - 1, king + 1).all { own(it) && (after.pieceAt(it) and 7) == Piece.ROOK } ->
                Motif.EPAULETTE_MATE to "The king's own rooks stood on its shoulders"
            else -> Motif.CHECKMATE to "The game finished with mate"
        }
        add(ply, mover, motif, Execution.PLAYED, san, detail)
    }

    private fun endings() {
        val r = result ?: return
        if (moves.isEmpty()) return
        when (r.reason) {
            EndReason.THREEFOLD_REPETITION -> {
                for (color in 0..1) {
                    val own = moves.indices.filter { positions[it].sideToMove == color }.takeLast(3)
                    if (own.size == 3 && own.all { positions[it + 1].inCheck() }) {
                        add(own.last() + 1, color, Motif.PERPETUAL, Execution.PLAYED, sans[own.last()], "Endless checks forced the draw")
                    }
                }
            }
            EndReason.STALEMATE -> {
                val stalemated = positions.last().sideToMove
                if (balance(positions.last(), stalemated) <= -3) {
                    val lastOwn = moves.indices.lastOrNull { positions[it].sideToMove == stalemated } ?: return
                    add(lastOwn + 1, stalemated, Motif.STALEMATE_SAVE, Execution.PLAYED, sans[lastOwn], "Down material, but left without a move: a draw")
                }
            }
            else -> Unit
        }
    }

    // ---- small helpers

    private fun value(type: Int) = when (type) {
        Piece.PAWN -> 1; Piece.KNIGHT -> 3; Piece.BISHOP -> 3; Piece.ROOK -> 5; Piece.QUEEN -> 9; Piece.KING -> 100; else -> 0
    }

    /**
     * [balance] once the dust settles: when the opponent is to move, the best capture they have
     * (by exchange) is taken off, so a piece grabbed mid-exchange is not counted as won.
     */
    private fun settled(pos: Position, color: Int): Int {
        val raw = balance(pos, color)
        if (pos.sideToMove == color) return raw
        var best = 0
        for (m in pos.legalMoves()) {
            if (!m.isCapture) continue
            best = maxOf(best, see.see(pos, m))
        }
        return raw - best / 100
    }

    /** Material of [color] minus the opponent's, in pawns. */
    private fun balance(pos: Position, color: Int): Int {
        var s = 0
        for (sq in 0 until 64) {
            val p = pos.pieceAt(sq)
            if (p != 0 && (p and 7) != Piece.KING) s += if ((p shr 3) == color) value(p and 7) else -value(p and 7)
        }
        return s
    }

    private fun attacksFrom(pos: Position, sq: Int): List<Int> {
        val p = pos.pieceAt(sq)
        val type = p and 7
        val out = ArrayList<Int>(16)
        when (type) {
            Piece.PAWN -> out += Attacks.PAWN[p shr 3][sq].toList()
            Piece.KNIGHT -> out += Attacks.KNIGHT[sq].toList()
            Piece.KING -> out += Attacks.KING[sq].toList()
            0 -> Unit
            else -> {
                val first = if (type == Piece.BISHOP) 4 else 0
                val last = if (type == Piece.ROOK) 3 else 7
                for (dir in first..last) for (t in Attacks.RAYS[dir][sq]) {
                    out += t
                    if (pos.pieceAt(t) != 0) break
                }
            }
        }
        return out
    }

    private fun name(type: Int) = when (type) {
        Piece.PAWN -> "pawn"; Piece.KNIGHT -> "knight"; Piece.BISHOP -> "bishop"; Piece.ROOK -> "rook"; Piece.QUEEN -> "queen"; else -> "king"
    }

    private fun material(centipawns: Int): String = when {
        centipawns >= 850 -> "the queen"
        centipawns >= 450 -> "a rook"
        centipawns >= 280 -> "a piece"
        else -> "material"
    }

    private fun pawns(n: Int): String = when {
        n >= 9 -> "the queen"
        n >= 5 -> "a rook's worth"
        n >= 3 -> "a piece"
        else -> "$n pawns"
    }
}
