package app.ivory.chess.domain.learn

import kotlin.random.Random

/** One puzzle in the library: the lesson it belongs to and the step it is. */
data class PuzzleRef(
    val lessonId: String,
    val step: Int,
    val lessonTitle: String,
    val title: String,
    val fen: String,
    val level: Level,
    val category: LessonCategory,
) {
    val whiteToMove: Boolean get() = fen.split(' ').getOrNull(1) != "b"
}

/**
 * The puzzle of the day: one tactics, checkmate or endgame puzzle from the lessons for each
 * calendar day, the same for everyone on that day, in an order that mixes the tracks and levels
 * and only repeats once every puzzle has had its day.
 */
object DailyPuzzle {
    private val TRACKS = setOf(LessonCategory.TACTICS, LessonCategory.CHECKMATES, LessonCategory.ENDGAMES)

    val all: List<PuzzleRef> by lazy {
        LessonLibrary.lessons.filter { it.category in TRACKS }.flatMap { lesson ->
            lesson.steps.mapIndexedNotNull { i, step ->
                (step as? LessonStep.Puzzle)?.let { PuzzleRef(lesson.id, i, lesson.title, it.title, it.fen, lesson.level, lesson.category) }
            }
        }.shuffled(Random(1851))
    }

    /** The puzzle for [epochDay] (days since 1970-01-01, local time). */
    fun forDay(epochDay: Long): PuzzleRef? = all.takeIf { it.isNotEmpty() }?.let { it[Math.floorMod(epochDay, it.size.toLong()).toInt()] }

    fun isToday(lessonId: String, step: Int, epochDay: Long): Boolean = forDay(epochDay)?.let { it.lessonId == lessonId && it.step == step } == true
}
