package app.ivory.chess.domain.learn

import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.EndReason
import app.ivory.chess.domain.engine.Position
import app.ivory.chess.domain.engine.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every lesson position, move, arrow and highlight must be valid chess. */
class LessonsTest {

    @Test
    fun allLessonIdsUnique() {
        val ids = LessonLibrary.lessons.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun everyStepIsValid() {
        val problems = ArrayList<String>()
        for (lesson in LessonLibrary.lessons) {
            try {
                checkLesson(lesson)
            } catch (e: Throwable) {
                problems += e.message ?: e.toString()
            }
        }
        assertTrue("Lesson problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private fun checkLesson(lesson: Lesson) {
        run {
            assertTrue("${lesson.id} has no steps", lesson.steps.isNotEmpty())
            for (step in lesson.steps) {
                val where = "${lesson.id} / ${step.title}"
                val game = try {
                    ChessGame(step.fen)
                } catch (e: IllegalArgumentException) {
                    throw AssertionError("$where: invalid FEN ${step.fen}: ${e.message}")
                }
                when (step) {
                    is LessonStep.Explain -> {
                        step.highlights.forEach { Square.parse(it) }
                        step.arrows.forEach {
                            assertEquals("arrow $it in $where", 4, it.length)
                            Square.parse(it.substring(0, 2)); Square.parse(it.substring(2, 4))
                        }
                    }
                    is LessonStep.Explore -> {
                        val focus = Square.parse(step.focus)
                        assertTrue("$where: focus piece must be movable", game.legalMovesFrom(focus).isNotEmpty())
                    }
                    is LessonStep.Demo -> {
                        for (m in step.moves) {
                            assertNotNull("$where: '${m.san}' illegal at ${game.toFen()}", game.findSan(m.san))
                            val record = game.playSan(m.san)
                            assertEquals("$where: SAN must be canonical", m.san, record.san)
                        }
                    }
                    is LessonStep.Puzzle -> {
                        assertTrue(step.solution.isNotEmpty())
                        for (san in step.solution) {
                            assertNotNull("$where: '$san' illegal at ${game.toFen()}", game.findSan(san))
                            val record = game.playSan(san)
                            assertEquals("$where: SAN must be canonical", san, record.san)
                        }
                        if (step.solution.last().endsWith("#")) {
                            assertEquals("$where should end in mate", EndReason.CHECKMATE, game.result?.reason)
                        }
                        // The learner always makes the final move.
                        assertEquals("$where: solution must end on a learner move", 1, step.solution.size % 2)
                    }
                }
            }
        }
    }

    @Test
    fun categoriesAllPopulated() {
        assertEquals(LessonCategory.entries.toSet(), LessonLibrary.byCategory().keys)
    }

    @Test
    fun standardStartUsedForDemosIsStandard() {
        assertEquals(Position.START_FEN, Position.startPosition().toFen())
    }
}
