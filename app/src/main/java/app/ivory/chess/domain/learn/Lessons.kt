package app.ivory.chess.domain.learn

/** Top-level tabs of the Learn page. */
enum class LessonCategory(val title: String, val blurb: String) {
    BASICS("Foundations", "Rules, piece moves and special moves"),
    OPENINGS("Openings", "Every major opening system, move by move"),
    TACTICS("Tactics", "Motifs that win material"),
    CHECKMATES("Checkmates", "The classic mating patterns"),
    POSITIONAL("Positional play", "Structures, pieces and plans"),
    ENDGAMES("Endgames", "Technique that converts advantages"),
    CLASSICS("Immortal games", "Learn from the legends"),
}

/** Who a lesson is aimed at. */
enum class Level(val label: String) {
    BEGINNER("Beginner"),
    INTERMEDIATE("Intermediate"),
    ADVANCED("Advanced"),
    MASTER("Master"),
}

/** One annotated move in a demonstration. */
data class DemoMove(val san: String, val comment: String)

/** A lesson is a short sequence of steps on one board. Squares/arrows use algebraic names ("e4", "e2e4"). */
sealed interface LessonStep {
    val fen: String
    val title: String
    val text: String

    /** A position to study, with optional highlighted squares and arrows. */
    data class Explain(
        override val fen: String,
        override val title: String,
        override val text: String,
        val highlights: List<String> = emptyList(),
        val arrows: List<String> = emptyList(),
    ) : LessonStep

    /** A sandbox: the learner moves freely (side to move only) to feel how a piece travels. */
    data class Explore(
        override val fen: String,
        override val title: String,
        override val text: String,
        val focus: String,
    ) : LessonStep

    /** An annotated move sequence the learner steps through or auto-plays. */
    data class Demo(
        override val fen: String,
        override val title: String,
        override val text: String,
        val moves: List<DemoMove>,
    ) : LessonStep

    /**
     * Find the right move(s). [solution] alternates learner moves and scripted replies,
     * starting with the side to move in [fen].
     */
    data class Puzzle(
        override val fen: String,
        override val title: String,
        override val text: String,
        val solution: List<String>,
        val hint: String,
        val success: String,
    ) : LessonStep
}

data class Lesson(
    val id: String,
    val category: LessonCategory,
    val section: String,
    val level: Level,
    val title: String,
    val summary: String,
    val steps: List<LessonStep>,
) {
    /** The most characteristic position: where the first demo line arrives, else the first diagram. */
    val previewFen: String by lazy {
        val first = steps.first()
        if (first !is LessonStep.Demo) return@lazy first.fen
        runCatching {
            val game = app.ivory.chess.domain.engine.ChessGame(first.fen)
            first.moves.forEach { game.playSan(it.san) }
            game.toFen()
        }.getOrDefault(first.fen)
    }
}

// -------------------------------------------------------------------------------------------------
// Compact authoring DSL
// -------------------------------------------------------------------------------------------------

internal const val START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

/**
 * Parses PGN-like movetext: SAN tokens separated by spaces, each optionally followed by a
 * `{comment}` that annotates it. Example: `e4 e5 Nf3 {Attacks e5.} Nc6`.
 */
internal fun movetext(text: String): List<DemoMove> {
    val moves = ArrayList<DemoMove>()
    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            c.isWhitespace() -> i++
            c == '{' -> {
                val end = text.indexOf('}', i)
                require(end > i) { "Unclosed comment in: $text" }
                require(moves.isNotEmpty()) { "Comment before any move in: $text" }
                val last = moves.removeAt(moves.lastIndex)
                moves += last.copy(comment = text.substring(i + 1, end).trim())
                i = end + 1
            }
            else -> {
                var end = i
                while (end < text.length && !text[end].isWhitespace() && text[end] != '{') end++
                moves += DemoMove(text.substring(i, end), "")
                i = end
            }
        }
    }
    return moves
}

internal fun line(title: String, text: String, moves: String, fen: String = START) =
    LessonStep.Demo(fen, title, text, movetext(moves))

internal fun study(fen: String, title: String, text: String, highlights: String = "", arrows: String = "") =
    LessonStep.Explain(fen, title, text, words(highlights), words(arrows))

internal fun explore(fen: String, title: String, text: String, focus: String) =
    LessonStep.Explore(fen, title, text, focus)

internal fun puzzle(fen: String, title: String, text: String, solution: String, hint: String, success: String) =
    LessonStep.Puzzle(fen, title, text, words(solution), hint, success)

private fun words(s: String) = s.split(' ').filter { it.isNotBlank() }

internal class LessonGroup(private val category: LessonCategory, private val section: String) {
    val lessons = ArrayList<Lesson>()

    fun lesson(id: String, level: Level, title: String, summary: String, vararg steps: LessonStep) {
        lessons += Lesson(id, category, section, level, title, summary, steps.toList())
    }
}

internal fun group(category: LessonCategory, section: String, build: LessonGroup.() -> Unit): List<Lesson> =
    LessonGroup(category, section).apply(build).lessons

object LessonLibrary {
    val lessons: List<Lesson> by lazy {
        FoundationsContent.lessons +
            OpeningsContent.lessons +
            TacticsContent.lessons +
            CheckmateContent.lessons +
            PositionalContent.lessons +
            EndgameContent.lessons +
            ClassicsContent.lessons
    }

    fun byCategory(): Map<LessonCategory, List<Lesson>> =
        LessonCategory.entries.associateWith { c -> lessons.filter { it.category == c } }.filterValues { it.isNotEmpty() }

    fun find(id: String): Lesson? = lessons.firstOrNull { it.id == id }
}
