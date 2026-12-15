package app.ivory.chess.domain.bot

import app.ivory.chess.domain.engine.Move
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Limits for one search. */
data class SearchLimits(
    /** Maximum nominal depth in plies. */
    val maxDepth: Int,
    /** Resolve captures at the horizon (quiescence search). */
    val quiescence: Boolean = true,
    /** Hard wall-clock budget. The deepest completed iteration is returned when it runs out. */
    val timeLimitMs: Long = 5_000,
    /** Depth that must complete before the clock can stop the search. */
    val minDepth: Int = 1,
    /** Search every root move with a full window so each gets an exact score (for personality noise). */
    val exactRootScores: Boolean = false,
    /** Enable selective search (null move pruning, late move reductions, PVS). */
    val selective: Boolean = true,
    /** How many moves of the expected line to report in [SearchResult.pv]. */
    val pvLength: Int = 0,
)

data class ScoredMove(val move: Move, val score: Int)

data class SearchResult(
    val move: Move,
    val score: Int,
    val depth: Int,
    val nodes: Long,
    val elapsedMs: Long,
    /** Root moves with their last scores, best first. Exact only with [SearchLimits.exactRootScores]. */
    val rootMoves: List<ScoredMove>,
    /** The expected continuation, starting with [move], as far as the search can vouch for it. */
    val pv: List<Move> = emptyList(),
)

/**
 * Negamax alpha-beta searcher.
 *
 * Features: iterative deepening, transposition table keyed by Zobrist hash, principal variation
 * search, null-move pruning, late move reductions, check extensions, mate-distance pruning,
 * MVV-LVA capture ordering, killer and history heuristics, quiescence search with delta pruning,
 * and repetition / fifty-move draw detection.
 *
 * One instance must not be used from two threads at once.
 */
class SearchEngine(ttBits: Int = 19) {

    private val ttSize = 1 shl ttBits
    private val ttMask = (ttSize - 1).toLong()
    private val ttKeys = LongArray(ttSize)
    private val ttMoves = IntArray(ttSize)
    private val ttScores = IntArray(ttSize)
    private val ttDepths = ByteArray(ttSize)
    private val ttFlags = ByteArray(ttSize)

    private val moveBuf = IntArray(MAX_PLY * Position.MAX_MOVES)
    private val orderBuf = IntArray(MAX_PLY * Position.MAX_MOVES)
    private val killers = IntArray(MAX_PLY * 2)
    private val history = IntArray(2 * 64 * 64)

    private var nodes = 0L
    private var deadlineNanos = Long.MAX_VALUE
    private var hardDeadlineNanos = Long.MAX_VALUE
    private var clockActive = false
    private var useQuiescence = true
    private var selective = true
    private var isCancelled: () -> Boolean = { false }

    /** Forget everything learned (call on new game). */
    fun clear() {
        ttKeys.fill(0)
        ttMoves.fill(0)
        ttDepths.fill(0)
        history.fill(0)
        killers.fill(0)
    }

    fun search(
        root: Position,
        limits: SearchLimits,
        random: Random = Random.Default,
        isCancelled: () -> Boolean = { false },
    ): SearchResult {
        val start = System.nanoTime()
        val pos = root.copy()
        this.isCancelled = isCancelled
        nodes = 0
        useQuiescence = limits.quiescence
        selective = limits.selective
        deadlineNanos = start + limits.timeLimitMs * 1_000_000
        // Even the guaranteed minimum depth may not overrun the budget by more than 3x.
        hardDeadlineNanos = start + limits.timeLimitMs * 3_000_000
        clockActive = false
        killers.fill(0)
        for (i in history.indices) history[i] = history[i] shr 2

        val legal = pos.legalMoves().map { it.bits }.toMutableList()
        require(legal.isNotEmpty()) { "No legal moves to search" }
        legal.shuffle(random) // variety among equally scored moves
        val rootMoves = legal.toIntArray()
        val rootScores = IntArray(rootMoves.size) { -INF }

        var bestMove = rootMoves[0]
        var bestScore = 0
        var completedDepth = 0
        var finalScores = rootScores.copyOf()

        for (depth in 1..max(1, limits.maxDepth)) {
            clockActive = depth > limits.minDepth
            try {
                bestScore = if (depth >= 5 && !limits.exactRootScores && abs(bestScore) < MATE_THRESHOLD) {
                    // Aspiration: search a narrow window around the last score, widening on failure.
                    var delta = 28
                    var lo = bestScore - delta
                    var hi = bestScore + delta
                    var score: Int
                    while (true) {
                        score = searchRoot(pos, depth, rootMoves, rootScores, false, lo, hi)
                        if (score <= lo) lo = max(-INF, lo - delta * 2)
                        else if (score >= hi) hi = min(INF, hi + delta * 2)
                        else break
                        delta *= 3
                        if (delta > 700) { lo = -INF; hi = INF }
                    }
                    score
                } else {
                    searchRoot(pos, depth, rootMoves, rootScores, limits.exactRootScores, -INF, INF)
                }
                bestMove = rootMoves[0]
                completedDepth = depth
                finalScores = rootScores.copyOf()
            } catch (aborted: SearchAborted) {
                // Discard the partial iteration; the last completed one stands.
                break
            }
            if (abs(bestScore) >= MATE_THRESHOLD && MATE - abs(bestScore) <= depth) break
            if (rootMoves.size == 1 && completedDepth >= 2) break
            val elapsed = System.nanoTime() - start
            val budget = deadlineNanos - start
            // An iteration typically costs several times the previous one; don't start what can't finish.
            if (depth >= limits.minDepth && elapsed > budget / 3) break
        }

        val scored = rootMoves.indices.map { ScoredMove(Move(rootMoves[it]), finalScores[it]) }
            .sortedByDescending { it.score }
        return SearchResult(
            move = Move(bestMove),
            score = bestScore,
            depth = completedDepth,
            nodes = nodes,
            elapsedMs = (System.nanoTime() - start) / 1_000_000,
            rootMoves = scored,
            pv = principalVariation(root, Move(bestMove), limits.pvLength),
        )
    }

    /** Follows the transposition table from [root] along [first]: the line the search expects. */
    private fun principalVariation(root: Position, first: Move, max: Int): List<Move> {
        if (max <= 0) return emptyList()
        val pos = root.copy()
        val line = ArrayList<Move>(max)
        var next = first
        while (line.size < max) {
            if (pos.legalMoves().none { it.bits == next.bits }) break
            line += next
            pos.makeMove(next)
            val slot = (pos.hash and ttMask).toInt()
            if (ttKeys[slot] != pos.hash || ttMoves[slot] == 0) break
            next = Move(ttMoves[slot])
        }
        return line
    }

    /** Searches all root moves, reorders [moves] best-first and returns the best score. */
    private fun searchRoot(pos: Position, depth: Int, moves: IntArray, scores: IntArray, exact: Boolean, alphaIn: Int, beta: Int): Int {
        var alpha = alphaIn
        var best = -INF
        val iterScores = IntArray(moves.size) { -INF }
        for (i in moves.indices) {
            val m = moves[i]
            pos.makeMove(Move(m))
            val score = if (exact || i == 0) {
                -negamax(pos, depth - 1, 1, -beta, if (exact) INF else -alpha, true)
            } else {
                var s = -negamax(pos, depth - 1, 1, -alpha - 1, -alpha, true)
                if (s > alpha) s = -negamax(pos, depth - 1, 1, -beta, -alpha, true)
                s
            }
            pos.unmakeMove()
            iterScores[i] = score
            if (score > best) {
                best = score
                if (score > alpha) alpha = score
            }
        }
        // Stable reorder: best score first, ties keep previous order.
        val order = moves.indices.sortedByDescending { iterScores[it] }
        val newMoves = order.map { moves[it] }
        val newScores = order.map { iterScores[it] }
        for (i in moves.indices) {
            moves[i] = newMoves[i]
            scores[i] = newScores[i]
        }
        return best
    }

    private fun negamax(pos: Position, depthIn: Int, ply: Int, alphaIn: Int, betaIn: Int, allowNull: Boolean): Int {
        if ((++nodes and 2047L) == 0L) checkAbort()

        if (pos.halfmoveClock >= 100 || pos.isRepetition()) return DRAW
        if (ply >= MAX_PLY - 2) return Evaluator.evaluate(pos)

        // Mate distance pruning.
        var alpha = max(alphaIn, -MATE + ply)
        val beta = min(betaIn, MATE - ply - 1)
        if (alpha >= beta) return alpha

        val inCheck = pos.inCheck()
        var depth = depthIn
        if (inCheck && ply < MAX_EXTENSION_PLY) depth++

        if (depth <= 0) {
            return if (useQuiescence) quiescence(pos, ply, alpha, beta, 0) else Evaluator.evaluate(pos)
        }

        val pvNode = beta - alpha > 1
        val key = pos.hash
        val slot = (key and ttMask).toInt()
        var ttMove = 0
        if (ttKeys[slot] == key) {
            ttMove = ttMoves[slot]
            if (!pvNode && ttDepths[slot] >= depth) {
                val s = scoreFromTt(ttScores[slot], ply)
                when (ttFlags[slot]) {
                    TT_EXACT -> return s
                    TT_LOWER -> if (s >= beta) return s
                    TT_UPPER -> if (s <= alpha) return s
                }
            }
        }

        // Static evaluation, for the pruning decisions of quiet, non-PV nodes.
        val staticEval = if (selective && !pvNode && !inCheck) Evaluator.evaluate(pos) else 0

        // Reverse futility: so far above beta that a shallow search will not bring it back down.
        if (selective && !pvNode && !inCheck && depth <= 4 && abs(beta) < MATE_THRESHOLD &&
            staticEval - 88 * depth >= beta
        ) {
            return staticEval
        }

        // Null move pruning: if passing still fails high, the position is too good to need searching.
        if (selective && allowNull && !pvNode && !inCheck && depth >= 3 &&
            pos.hasNonPawnMaterial(pos.sideToMove) && staticEval >= beta
        ) {
            val r = if (depth >= 6) 3 else 2
            pos.makeNullMove()
            val score = -negamax(pos, depth - 1 - r, ply + 1, -beta, -beta + 1, false)
            pos.unmakeNullMove()
            if (score >= beta && abs(score) < MATE_THRESHOLD) return beta
        }

        val base = ply * Position.MAX_MOVES
        val end = pos.generateMoves(moveBuf, base, false)
        scoreMoves(pos, base, end, ttMove, ply)

        val us = pos.sideToMove
        val originalAlpha = alpha
        var bestScore = -INF
        var bestMove = 0
        var legal = 0
        // Futility: quiet moves at the frontier cannot lift a hopeless static score to alpha.
        val futile = selective && !pvNode && !inCheck && depth <= 2 && abs(alpha) < MATE_THRESHOLD &&
            staticEval + FUTILITY_MARGIN[depth] <= alpha

        for (i in base until end) {
            pickNext(i, end)
            val m = moveBuf[i]
            val move = Move(m)
            pos.makeMove(move)
            if (pos.leavesKingInCheck()) {
                pos.unmakeMove()
                continue
            }
            legal++
            val quiet = !move.isCapture && !move.isPromotion
            val givesCheck = pos.inCheck()

            // Prune quiet moves that cannot matter: futile ones, and late ones at shallow depth.
            if (legal > 1 && quiet && !givesCheck &&
                (futile || (selective && !pvNode && !inCheck && depth <= 3 && legal > 4 + depth * depth * 2))
            ) {
                pos.unmakeMove()
                continue
            }

            var score: Int
            if (legal == 1) {
                score = -negamax(pos, depth - 1, ply + 1, -beta, -alpha, true)
            } else {
                // Late move reductions for quiet, non-checking moves ordered late: the later the
                // move and the deeper the search, the larger the reduction.
                var reduction = 0
                if (selective && depth >= 3 && legal > 3 && quiet && !inCheck && !givesCheck &&
                    m != killers[ply * 2] && m != killers[ply * 2 + 1]
                ) {
                    reduction = LMR[min(depth, 63)][min(legal, 63)]
                    if (pvNode) reduction--
                    reduction = reduction.coerceIn(0, depth - 2)
                }
                score = -negamax(pos, depth - 1 - reduction, ply + 1, -alpha - 1, -alpha, true)
                if (score > alpha && reduction > 0) {
                    score = -negamax(pos, depth - 1, ply + 1, -alpha - 1, -alpha, true)
                }
                if (score > alpha && score < beta) {
                    score = -negamax(pos, depth - 1, ply + 1, -beta, -alpha, true)
                }
            }
            pos.unmakeMove()

            if (score > bestScore) {
                bestScore = score
                bestMove = m
                if (score > alpha) {
                    alpha = score
                    if (alpha >= beta) {
                        if (quiet) {
                            if (killers[ply * 2] != m) {
                                killers[ply * 2 + 1] = killers[ply * 2]
                                killers[ply * 2] = m
                            }
                            val h = us * 4096 + move.from * 64 + move.to
                            history[h] += depth * depth
                            if (history[h] > HISTORY_MAX) for (k in history.indices) history[k] = history[k] shr 1
                        }
                        break
                    }
                }
            }
        }

        if (legal == 0) return if (inCheck) -MATE + ply else DRAW

        val flag = when {
            bestScore >= beta -> TT_LOWER
            bestScore > originalAlpha -> TT_EXACT
            else -> TT_UPPER
        }
        if (ttKeys[slot] != key || depth >= ttDepths[slot] || flag == TT_EXACT) {
            ttKeys[slot] = key
            ttMoves[slot] = bestMove
            ttScores[slot] = scoreToTt(bestScore, ply)
            ttDepths[slot] = min(depth, 127).toByte()
            ttFlags[slot] = flag
        }
        return bestScore
    }

    private fun quiescence(pos: Position, ply: Int, alphaIn: Int, beta: Int, qply: Int): Int {
        if ((++nodes and 2047L) == 0L) checkAbort()
        if (ply >= MAX_PLY - 2) return Evaluator.evaluate(pos)

        var alpha = alphaIn
        // Resolve checks near the horizon so simple mates aren't missed; deeper, just captures.
        val evasions = qply < 2 && pos.inCheck()
        var standPat = -INF
        var best = -INF
        if (!evasions) {
            standPat = Evaluator.evaluate(pos)
            if (standPat >= beta) return standPat
            if (standPat > alpha) alpha = standPat
            best = standPat
        }

        val base = ply * Position.MAX_MOVES
        val end = pos.generateMoves(moveBuf, base, capturesOnly = !evasions)
        scoreMoves(pos, base, end, 0, ply)
        var legal = 0
        for (i in base until end) {
            pickNext(i, end)
            val move = Move(moveBuf[i])
            if (!evasions && !move.isPromotion) {
                // Delta pruning: even winning this piece outright can't lift us to alpha.
                val victim = if (move.isEnPassant) Piece.PAWN else (pos.pieceAt(move.to) and 7)
                if (standPat + Evaluator.MATERIAL[victim] + DELTA_MARGIN < alpha) continue
                // A capture that loses the exchange is not worth resolving.
                val attacker = pos.pieceAt(move.from) and 7
                if (SEE_VALUE[attacker] > SEE_VALUE[victim] && see(pos, move) < 0) continue
            }
            pos.makeMove(move)
            if (pos.leavesKingInCheck()) {
                pos.unmakeMove()
                continue
            }
            legal++
            val score = -quiescence(pos, ply + 1, -beta, -alpha, qply + 1)
            pos.unmakeMove()
            if (score > best) {
                best = score
                if (score > alpha) {
                    alpha = score
                    if (alpha >= beta) break
                }
            }
        }
        if (evasions && legal == 0) return -MATE + ply
        return best
    }

    private fun scoreMoves(pos: Position, base: Int, end: Int, ttMove: Int, ply: Int) {
        val us = pos.sideToMove
        val k1 = if (ply < MAX_PLY) killers[ply * 2] else 0
        val k2 = if (ply < MAX_PLY) killers[ply * 2 + 1] else 0
        for (i in base until end) {
            val m = moveBuf[i]
            val move = Move(m)
            orderBuf[i] = when {
                m == ttMove -> 10_000_000
                move.isCapture || move.isPromotion -> {
                    val victim = if (move.isEnPassant) Piece.PAWN else (pos.pieceAt(move.to) and 7)
                    val attacker = pos.pieceAt(move.from) and 7
                    // MVV-LVA: most valuable victim first, then least valuable attacker. Captures
                    // that lose the exchange go after the killer moves.
                    val losing = move.isCapture && SEE_VALUE[attacker] > SEE_VALUE[victim] && see(pos, move) < 0
                    (if (losing) 100_000 else 1_000_000) + Evaluator.MATERIAL[victim] * 10 - attacker +
                        if (move.promotion == Piece.QUEEN) 8_000 else 0
                }
                m == k1 -> 900_000
                m == k2 -> 800_000
                else -> history[us * 4096 + move.from * 64 + move.to]
            }
        }
    }

    /** Selection sort step: brings the highest-ordered remaining move to index [i]. */
    private fun pickNext(i: Int, end: Int) {
        var bestIndex = i
        var bestValue = orderBuf[i]
        for (j in i + 1 until end) {
            if (orderBuf[j] > bestValue) {
                bestValue = orderBuf[j]
                bestIndex = j
            }
        }
        if (bestIndex != i) {
            val m = moveBuf[i]; moveBuf[i] = moveBuf[bestIndex]; moveBuf[bestIndex] = m
            val o = orderBuf[i]; orderBuf[i] = orderBuf[bestIndex]; orderBuf[bestIndex] = o
        }
    }

    // ------------------------------------------------------------------------------------------
    // Static exchange evaluation
    // ------------------------------------------------------------------------------------------

    private val seeGain = IntArray(40)

    /**
     * The material result, for the side making [move], of the whole exchange on its target
     * square when both sides recapture with their least valuable piece (and may stop at will).
     * Sliding pieces behind others join in as the line opens (x-rays).
     */
    internal fun see(pos: Position, move: Move): Int {
        val b = pos.board
        val to = move.to
        var occ = 0L
        for (sq in 0 until 64) if (b[sq] != 0) occ = occ or (1L shl sq)
        val mover = b[move.from] shr 3
        if (move.isEnPassant) occ = occ and (1L shl (if (mover == Piece.WHITE) to - 8 else to + 8)).inv()
        seeGain[0] = if (move.isEnPassant) SEE_VALUE[Piece.PAWN] else SEE_VALUE[b[to] and 7]
        var from = move.from
        var type = b[from] and 7
        var side = mover
        var d = 0
        while (true) {
            d++
            seeGain[d] = SEE_VALUE[type] - seeGain[d - 1]
            if (d >= seeGain.size - 1) break
            occ = occ and (1L shl from).inv()
            side = side xor 1
            from = leastAttacker(b, occ, to, side)
            if (from < 0) break
            type = b[from] and 7
        }
        d--
        while (d > 0) {
            seeGain[d - 1] = -max(-seeGain[d - 1], seeGain[d])
            d--
        }
        return seeGain[0]
    }

    /** The least valuable piece of [side] attacking [sq], among the pieces still in [occ]; -1 if none. */
    private fun leastAttacker(b: IntArray, occ: Long, sq: Int, side: Int): Int {
        val pawn = Piece.of(side, Piece.PAWN)
        for (s in app.ivory.chess.domain.engine.Attacks.PAWN[side xor 1][sq]) if (b[s] == pawn && (occ and (1L shl s)) != 0L) return s
        val knight = Piece.of(side, Piece.KNIGHT)
        for (s in app.ivory.chess.domain.engine.Attacks.KNIGHT[sq]) if (b[s] == knight && (occ and (1L shl s)) != 0L) return s
        var queen = -1
        var rook = -1
        for (dir in 0 until 8) {
            for (s in app.ivory.chess.domain.engine.Attacks.RAYS[dir][sq]) {
                if ((occ and (1L shl s)) == 0L) continue
                val p = b[s]
                if ((p shr 3) == side) {
                    val t = p and 7
                    if (dir >= 4 && t == Piece.BISHOP) return s
                    if (dir < 4 && t == Piece.ROOK && rook < 0) rook = s
                    if (t == Piece.QUEEN && queen < 0) queen = s
                }
                break
            }
        }
        if (rook >= 0) return rook
        if (queen >= 0) return queen
        val king = Piece.of(side, Piece.KING)
        for (s in app.ivory.chess.domain.engine.Attacks.KING[sq]) if (b[s] == king && (occ and (1L shl s)) != 0L) return s
        return -1
    }

    private fun checkAbort() {
        if (isCancelled()) throw SearchAborted
        val now = System.nanoTime()
        if ((clockActive && now > deadlineNanos) || now > hardDeadlineNanos) throw SearchAborted
    }

    private fun scoreToTt(score: Int, ply: Int): Int = when {
        score >= MATE_THRESHOLD -> score + ply
        score <= -MATE_THRESHOLD -> score - ply
        else -> score
    }

    private fun scoreFromTt(score: Int, ply: Int): Int = when {
        score >= MATE_THRESHOLD -> score - ply
        score <= -MATE_THRESHOLD -> score + ply
        else -> score
    }

    private object SearchAborted : RuntimeException() {
        override fun fillInStackTrace(): Throwable = this
    }

    companion object {
        private val SEE_VALUE = intArrayOf(0, 100, 320, 330, 500, 900, 20_000)
        private val FUTILITY_MARGIN = intArrayOf(0, 150, 300)

        /** Late-move reduction by depth and move number: grows with the logarithm of both. */
        private val LMR = Array(64) { d ->
            IntArray(64) { m -> if (d == 0 || m == 0) 0 else (0.7 + kotlin.math.ln(d.toDouble()) * kotlin.math.ln(m.toDouble()) / 2.3).toInt() }
        }

        const val INF = 1_000_000
        const val MATE = 100_000
        const val MATE_THRESHOLD = MATE - 1_000
        const val DRAW = 0
        const val MAX_PLY = 100
        private const val MAX_EXTENSION_PLY = 40
        private const val DELTA_MARGIN = 200
        private const val HISTORY_MAX = 600_000
        private const val TT_EXACT: Byte = 0
        private const val TT_LOWER: Byte = 1
        private const val TT_UPPER: Byte = 2

        /** Moves until mate from a mate score, positive if the side to move mates. */
        fun mateIn(score: Int): Int? = when {
            score >= MATE_THRESHOLD -> (MATE - score + 1) / 2
            score <= -MATE_THRESHOLD -> -(MATE + score) / 2
            else -> null
        }
    }
}
