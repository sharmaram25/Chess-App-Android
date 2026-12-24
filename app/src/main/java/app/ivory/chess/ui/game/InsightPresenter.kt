package app.ivory.chess.ui.game

import androidx.compose.runtime.Immutable
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.insight.Execution
import app.ivory.chess.domain.insight.GameInsight
import app.ivory.chess.domain.insight.Moment
import app.ivory.chess.domain.insight.Motif
import app.ivory.chess.domain.learn.LessonLibrary
import app.ivory.chess.domain.profile.GameOutcome
import app.ivory.chess.domain.profile.Rating

/** The opening, as the result card shows it. */
@Immutable
data class OpeningUi(
    val name: String,
    val variation: String?,
    val lessonId: String?,
    val studied: Boolean,
    /** "You left theory on move 7", or null. */
    val note: String?,
)

/** One highlight of the game, from the player's side of the board. */
@Immutable
data class MomentUi(
    val ply: Int,
    /** "18. Nc7+" */
    val label: String,
    /** "Knight fork", "Unfinished fork", "Missed back-rank mate". */
    val headline: String,
    val detail: String,
    val execution: Execution,
    val motif: Motif,
    /** True when the moment is to the player's credit (or, in pass and play, to the mover's). */
    val good: Boolean,
    val lessonId: String?,
    val lessonTitle: String?,
    /** The player has finished the lesson that teaches this. */
    val studied: Boolean,
    /** The better line, in SAN, when there was one. */
    val line: String?,
)

/** What the result card says about the game and about the player. */
@Immutable
data class InsightUi(
    val opening: OpeningUi?,
    val moments: List<MomentUi>,
    val ratingBefore: Int?,
    val ratingAfter: Int?,
    val title: String?,
    val provisional: Boolean,
    val unlocked: List<String>,
    /** The result is in, but the game is still being read: opening and highlights are to come. */
    val reading: Boolean = false,
)

/**
 * Turns a game's findings into what the player reads: in their words, from their side, and tied
 * to the lessons they have (or have not yet) studied.
 */
object InsightPresenter {

    /**
     * @param playerColor the player's colour against a bot, or null in pass and play, where each
     *   side's ideas are credited to that side.
     */
    fun present(
        insight: GameInsight,
        playerColor: Int?,
        opponentName: String,
        completed: Set<String>,
        outcome: GameOutcome?,
        rating: Int?,
        provisional: Boolean,
        limit: Int = 5,
    ): InsightUi {
        val opening = insight.opening?.let { o ->
            val id = o.lessonIds.firstOrNull { it in completed } ?: o.lessonIds.firstOrNull()
            val left = o.leftBy
            OpeningUi(
                name = o.name,
                variation = o.variation,
                lessonId = id,
                studied = o.lessonIds.any { it in completed },
                note = when {
                    left == null -> "Every move was theory"
                    playerColor == null -> "${Piece.colorName(left)} left the known lines on move ${(o.depthPly + 2) / 2}"
                    left == playerColor -> "You left the known lines on move ${(o.depthPly + 2) / 2}"
                    else -> "$opponentName left the known lines on move ${(o.depthPly + 2) / 2}"
                },
            )
        }
        val chosen = choose(insight.moments, playerColor, limit)
        return InsightUi(
            opening = opening,
            moments = chosen.map { ui(it, playerColor, opponentName, completed) },
            ratingBefore = outcome?.ratingBefore,
            ratingAfter = outcome?.ratingAfter,
            title = rating?.let { Rating.title(it) },
            provisional = provisional,
            unlocked = outcome?.unlocked.orEmpty().map { it.title },
        )
    }

    /** The player's best ideas first, then their near-misses, then what the opponent did. */
    private fun choose(all: List<Moment>, playerColor: Int?, limit: Int): List<Moment> {
        val shown = all.filter { it.motif != Motif.CASTLING && it.motif != Motif.PROMOTION }
        fun mine(m: Moment) = playerColor == null || m.color == playerColor
        val played = shown.filter { mine(it) && it.execution == Execution.PLAYED }
        val near = shown.filter { mine(it) && it.execution in NEAR }
        val missed = shown.filter { mine(it) && it.execution == Execution.MISSED }.take(2)
        val theirs = shown.filter { !mine(it) && it.execution == Execution.PLAYED }.take(1)
        val escapes = shown.filter { !mine(it) && it.execution == Execution.MISSED }.take(1)
        return (played + near + missed + theirs + escapes).distinctBy { it.ply }.take(limit).sortedBy { it.ply }
    }

    private val NEAR = setOf(Execution.UNFINISHED, Execution.LATE, Execution.WRONG_ORDER, Execution.FAILED)

    private fun ui(m: Moment, playerColor: Int?, opponent: String, completed: Set<String>): MomentUi {
        val mine = playerColor == null || m.color == playerColor
        val actor = if (playerColor == null) Piece.colorName(m.color) else opponent
        val name = m.motif.title
        val lower = name.replaceFirstChar { it.lowercase() }
        val headline = when (m.execution) {
            Execution.PLAYED -> when {
                playerColor == null -> "$actor: $name"
                mine -> name
                else -> "$actor's $lower"
            }
            Execution.UNFINISHED -> if (mine) "Unfinished $lower" else "$actor left a $lower unfinished"
            Execution.FAILED -> "A $lower that didn't land"
            Execution.MISSED -> if (mine) "Missed $lower" else "You got away with it"
            Execution.LATE -> "$name, a move late"
            Execution.WRONG_ORDER -> "$name: right idea, wrong order"
        }
        val detail = if (!mine && m.execution == Execution.MISSED) "$opponent missed it: ${m.detail.replaceFirstChar { it.lowercase() }}" else m.detail
        val lesson = m.lessonId?.let { LessonLibrary.find(it) }
        return MomentUi(
            ply = m.ply,
            label = m.label,
            headline = headline,
            detail = detail,
            execution = m.execution,
            motif = m.motif,
            good = if (mine) m.achieved else !m.achieved,
            lessonId = lesson?.id,
            lessonTitle = lesson?.title,
            studied = lesson != null && lesson.id in completed,
            line = m.line.takeIf { it.isNotEmpty() }?.joinToString(" "),
        )
    }
}
