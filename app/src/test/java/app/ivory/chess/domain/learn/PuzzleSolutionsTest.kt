package app.ivory.chess.domain.learn

import app.ivory.chess.domain.bot.SearchEngine
import app.ivory.chess.domain.bot.SearchLimits
import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.EndReason
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every puzzle's answer must stand up to the engine: at each move the learner is asked to find,
 * the expected move is the best one, or within a whisker of it, or mates, or keeps a decisive
 * win where several moves would. A puzzle whose "solution" throws away the advantage fails.
 */
class PuzzleSolutionsTest {

    private val engine = SearchEngine(18)

    @Test
    fun everyPuzzleAnswerIsSound() {
        val problems = ArrayList<String>()
        var checked = 0
        for (lesson in LessonLibrary.lessons) for (step in lesson.steps) {
            if (step !is LessonStep.Puzzle) continue
            // Rule lessons ask for a legal move of a kind (castle, capture en passant), not the best one.
            if (lesson.category == LessonCategory.BASICS) continue
            val game = ChessGame(step.fen)
            for ((i, san) in step.solution.withIndex()) {
                val move = game.findSan(san) ?: break
                if (i % 2 == 0) {
                    checked++
                    val verdict = judge(game, move)
                    if (verdict != null) problems += "${lesson.id} / ${step.title} / $san: $verdict"
                }
                game.playSan(san)
            }
        }
        println("checked $checked puzzle moves")
        assertTrue("Unsound puzzle answers:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    /** Null when [move] is a fair answer in [game]'s position, else why not. */
    private fun judge(game: ChessGame, move: app.ivory.chess.domain.engine.Move): String? {
        // A mating move is always right.
        val after = ChessGame(game.toFen())
        after.playSan(app.ivory.chess.domain.engine.San.of(game.positionCopy(), move))
        if (after.result?.reason == EndReason.CHECKMATE) return null
        engine.clear()
        val result = engine.search(
            game.positionCopy(),
            SearchLimits(maxDepth = 7, minDepth = 5, timeLimitMs = 6_000, exactRootScores = true),
        )
        val best = result.rootMoves.first().score
        val mine = result.rootMoves.firstOrNull { it.move == move }?.score ?: return "not searched"
        return when {
            mine >= best - 60 -> null
            mine >= 600 && best >= 600 -> null // several ways to win; this one wins too
            else -> "scores $mine, but ${result.move} scores $best"
        }
    }
}
