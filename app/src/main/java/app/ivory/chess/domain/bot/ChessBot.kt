package app.ivory.chess.domain.bot

import app.ivory.chess.domain.engine.Move
import app.ivory.chess.domain.engine.Position
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

data class BotDecision(
    val move: Move,
    val score: Int,
    val depth: Int,
    val fromBook: Boolean,
)

/**
 * Picks moves for a [Difficulty]. Owns a [SearchEngine] (and its transposition table),
 * so one bot instance must not be asked for two moves concurrently.
 */
class ChessBot(private val random: Random = Random.Default) {
    private val engine = SearchEngine()

    fun newGame() = engine.clear()

    /**
     * @param uciHistory moves played from the standard start, used for the opening book.
     *   Pass null if the game started from a custom position.
     */
    fun chooseMove(
        position: Position,
        difficulty: Difficulty,
        uciHistory: List<String>? = null,
        isCancelled: () -> Boolean = { false },
    ): BotDecision {
        val legal = position.legalMoves()
        require(legal.isNotEmpty()) { "No legal moves" }
        if (legal.size == 1) return BotDecision(legal[0], 0, 0, fromBook = false)

        if (difficulty.useOpeningBook && uciHistory != null) {
            val book = OpeningBook.reply(uciHistory, random)
            val move = book?.let { uci -> legal.firstOrNull { it.uci() == uci } }
            if (move != null) return BotDecision(move, 0, 0, fromBook = true)
        }

        val result = engine.search(position, difficulty.limits, random, isCancelled)
        if (difficulty.noiseCp == 0) return BotDecision(result.move, result.score, result.depth, false)

        val ranked = result.rootMoves
        // Never throw away a forced mate the bot has found.
        if (ranked.first().score >= SearchEngine.MATE_THRESHOLD && random.nextFloat() > difficulty.blunderChance) {
            return BotDecision(ranked.first().move, ranked.first().score, result.depth, false)
        }
        if (random.nextFloat() < difficulty.blunderChance) {
            val pool = ranked.take(min(5, ranked.size))
                .filter { it.score > -SearchEngine.MATE_THRESHOLD }
                .ifEmpty { ranked }
            val pick = pool.random(random)
            return BotDecision(pick.move, pick.score, result.depth, false)
        }
        val pick = ranked.maxBy { it.score + gaussian() * difficulty.noiseCp }
        return BotDecision(pick.move, pick.score, result.depth, false)
    }

    private fun gaussian(): Double {
        // Box-Muller transform.
        val u1 = random.nextDouble().coerceAtLeast(1e-12)
        val u2 = random.nextDouble()
        return sqrt(-2.0 * ln(u1)) * kotlin.math.cos(2.0 * Math.PI * u2)
    }
}
