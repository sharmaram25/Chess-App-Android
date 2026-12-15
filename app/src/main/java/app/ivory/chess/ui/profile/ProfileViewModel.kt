package app.ivory.chess.ui.profile

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.ivory.chess.IvoryApplication
import app.ivory.chess.domain.learn.LessonLibrary
import app.ivory.chess.domain.profile.Achievement
import app.ivory.chess.domain.profile.Advice
import app.ivory.chess.domain.profile.Coach
import app.ivory.chess.domain.profile.GameRecord
import app.ivory.chess.domain.profile.Profile
import app.ivory.chess.domain.profile.Rating
import app.ivory.chess.domain.profile.Skill
import app.ivory.chess.domain.profile.Skills
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class AchievementUi(val title: String, val description: String, val earned: Boolean)

@Immutable
data class GameRowUi(
    val id: Long,
    val title: String,
    val subtitle: String,
    /** "Won", "Lost", "Drawn", "White won", "Black won". */
    val result: String,
    /** 1 good, 0 neutral, -1 bad, for colouring the result. */
    val tone: Int,
    val accuracy: Int?,
    val ratingDelta: Int?,
)

/** Everything the profile page and the home card show. */
@Immutable
data class ProfileUi(
    val rating: Int,
    val provisional: Boolean,
    val title: String,
    val peak: Int,
    val ratedGames: Int,
    val history: List<Int>,
    val streak: Int,
    val bestStreak: Int,
    val skills: List<Pair<Skill, Int?>>,
    val advice: List<Advice>,
    val achievements: List<AchievementUi>,
    val earnedCount: Int,
    val games: List<GameRowUi>,
)

object ProfilePresenter {
    /** In the current locale, which can change while the app runs. */
    private fun dates() = SimpleDateFormat("d MMM", Locale.getDefault())

    fun present(p: Profile, completed: Set<String>): ProfileUi {
        val lessons = LessonLibrary.lessons
        val skills = Skills.of(p, completed, lessons)
        return ProfileUi(
            rating = p.rating,
            provisional = p.provisional,
            title = Rating.title(p.rating),
            peak = p.peak,
            ratedGames = p.ratedGames,
            history = p.history,
            streak = p.streak,
            bestStreak = p.bestStreak,
            skills = Skill.entries.map { it to skills[it] },
            advice = Coach.advise(p, completed, lessons),
            achievements = Achievement.entries.map { AchievementUi(it.title, it.description, it.name in p.achievements) }
                .sortedByDescending { it.earned },
            earnedCount = Achievement.entries.count { it.name in p.achievements },
            games = p.games.map { row(it) },
        )
    }

    private fun row(g: GameRecord): GameRowUi {
        val (result, tone) = when (g.outcome) {
            'W' -> if (g.vsBot) "Won" to 1 else "White won" to 0
            'L' -> "Lost" to -1
            'B' -> "Black won" to 0
            else -> "Drawn" to 0
        }
        val moves = (g.uci.size + 1) / 2
        return GameRowUi(
            id = g.id,
            title = when {
                !g.vsBot -> "Pass & Play"
                g.practice -> "Practice vs ${g.difficulty?.label ?: "the computer"}"
                else -> "vs ${g.difficulty?.label ?: "the computer"}"
            },
            subtitle = listOfNotNull(dates().format(Date(g.id)), g.openingName, "$moves moves").joinToString(" · "),
            result = result,
            tone = tone,
            accuracy = g.accuracy?.toInt(),
            ratingDelta = g.ratingDelta,
        )
    }
}

class ProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as IvoryApplication

    val state: StateFlow<ProfileUi> = combine(app.profile.profile, app.settings.settings) { p, s ->
        ProfilePresenter.present(p, s.completedLessons)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ProfilePresenter.present(app.profile.profile.value, app.settings.settings.value.completedLessons))
}
