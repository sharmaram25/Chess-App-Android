package app.ivory.chess.data

import android.content.Context
import app.ivory.chess.domain.analysis.GameAnalysis
import app.ivory.chess.domain.bot.Difficulty
import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.insight.GameInsight
import app.ivory.chess.domain.insight.Openings
import app.ivory.chess.domain.learn.LessonLibrary
import app.ivory.chess.domain.profile.Achievement
import app.ivory.chess.domain.profile.GameOutcome
import app.ivory.chess.domain.profile.GameRecord
import app.ivory.chess.domain.profile.Profile
import app.ivory.chess.domain.profile.ProfileCodec
import app.ivory.chess.domain.profile.ProfileUpdate
import app.ivory.chess.domain.profile.Rating
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * Persists the player's [Profile] in its own preferences file, beside (never instead of) the
 * settings and saved game, so an update keeps everything a player already had.
 *
 * The first time a version with profiles runs, the profile is seeded from what came before: the
 * rating from the recorded results against each bot, achievements those results and lessons
 * already earned, and the last finished game into the archive.
 */
class ProfileStore(context: Context, private val settings: SettingsStore, private val games: GameStore) {
    private val prefs = context.applicationContext.getSharedPreferences("ivory_profile", Context.MODE_PRIVATE)
    private val _profile = MutableStateFlow(load())
    val profile: StateFlow<Profile> = _profile.asStateFlow()

    fun update(transform: (Profile) -> Profile) {
        _profile.update(transform)
        save(_profile.value)
    }

    /** A lesson was finished: the streak and the lesson achievements move on. Returns what was unlocked. */
    fun lessonFinished(completed: Set<String>): List<Achievement> {
        var unlocked: List<Achievement> = emptyList()
        update { p ->
            val (next, newly) = ProfileUpdate.afterLesson(p, completed, LessonLibrary.lessons.size, System.currentTimeMillis(), today())
            unlocked = newly
            next
        }
        return unlocked
    }

    /** Files the review of a finished game with its record. Returns the game's rating change and what it unlocked. */
    fun addReview(id: Long, uci: List<String>, insight: GameInsight, review: GameAnalysis?): GameOutcome? {
        var outcome: GameOutcome? = null
        val completed = settings.settings.value.completedLessons
        update { p ->
            val (next, o) = ProfileUpdate.afterReview(p, id, uci, insight, review, completed, LessonLibrary.lessons.size, System.currentTimeMillis())
            outcome = o
            next
        }
        return outcome
    }

    fun today(): Long = LocalDate.now().toEpochDay()

    // ------------------------------------------------------------------------------------------

    private fun load(): Profile {
        if (!prefs.contains(KEY_VERSION)) return migrate().also { save(it) }
        val stored = Profile(
            rating = prefs.getInt("rating", Rating.START),
            ratedGames = prefs.getInt("ratedGames", 0),
            peak = prefs.getInt("peak", Rating.START),
            history = ProfileCodec.decodeInts(prefs.getString("history", null)),
            games = ProfileCodec.decodeGames(prefs.getString("games", null)),
            achievements = ProfileCodec.decodeAchievements(prefs.getString("achievements", null)),
            lastActiveDay = prefs.getLong("lastActiveDay", -1),
            streak = prefs.getInt("streak", 0),
            bestStreak = prefs.getInt("bestStreak", 0),
        )
        // Once: ratings started from earlier results by the old, generous formula are worked out again.
        if (prefs.getInt(KEY_RATING_BASIS, 1) >= RATING_BASIS) return stored
        return Rating.reseed(stored, earlierResults(stored)).also { save(it) }
    }

    /**
     * The results on record that the profile has rated, one by one or all at once. A finished
     * game still on the board and not yet in the archive is left out: it is about to be rated.
     */
    private fun earlierResults(p: Profile): Map<Difficulty, Triple<Int, Int, Int>> {
        val saved = games.load()?.takeIf { it.recorded && it.startFen == null }
        val waiting = if (saved == null) null else lastFinishedGame()?.takeIf { g -> g.vsBot && p.games.none { it.id == g.id } }
        return settings.settings.value.records.mapValues { (d, r) ->
            fun rest(total: Int, outcome: Char) = if (waiting?.difficulty == d && waiting.outcome == outcome) (total - 1).coerceAtLeast(0) else total
            Triple(rest(r.wins, 'W'), rest(r.losses, 'L'), rest(r.draws, 'D'))
        }
    }

    private fun save(p: Profile) {
        prefs.edit()
            .putInt(KEY_VERSION, ProfileCodec.VERSION)
            .putInt(KEY_RATING_BASIS, RATING_BASIS)
            .putInt("rating", p.rating)
            .putInt("ratedGames", p.ratedGames)
            .putInt("peak", p.peak)
            .putString("history", ProfileCodec.encodeInts(p.history))
            .putString("games", ProfileCodec.encodeGames(p.games))
            .putString("achievements", ProfileCodec.encodeAchievements(p.achievements))
            .putLong("lastActiveDay", p.lastActiveDay)
            .putInt("streak", p.streak)
            .putInt("bestStreak", p.bestStreak)
            .apply()
    }

    /** Builds a first profile from the data a player already has. Reads only; changes nothing old. */
    private fun migrate(): Profile {
        val s = settings.settings.value
        val records = s.records.mapValues { (_, r) -> Triple(r.wins, r.losses, r.draws) }
        val (rating, rated) = Rating.seed(records)
        val now = System.currentTimeMillis()
        val earned = HashMap<String, Long>()
        fun grant(a: Achievement, condition: Boolean) { if (condition) earned[a.name] = now }
        val total = records.values.sumOf { it.first + it.second + it.third }
        grant(Achievement.FIRST_GAME, total > 0)
        grant(Achievement.FIRST_WIN, records.values.any { it.first > 0 })
        grant(Achievement.BEAT_NOVICE, (records[Difficulty.CASUAL]?.first ?: 0) > 0)
        grant(Achievement.BEAT_CLUB, (records[Difficulty.CLUB]?.first ?: 0) > 0)
        grant(Achievement.BEAT_CM, (records[Difficulty.TACTICAL]?.first ?: 0) > 0)
        grant(Achievement.BEAT_IM, (records[Difficulty.MASTER]?.first ?: 0) > 0)
        grant(Achievement.BEAT_GM, (records[Difficulty.GRANDMASTER]?.first ?: 0) > 0)
        var profile = Profile(
            rating = rating,
            ratedGames = rated,
            peak = rating,
            history = if (rated > 0) listOf(rating) else emptyList(),
            achievements = earned,
        )
        profile = ProfileUpdate.afterLesson(profile, s.completedLessons, LessonLibrary.lessons.size, now, today()).first
        lastFinishedGame()?.let { profile = profile.copy(games = listOf(it)) }
        return profile
    }

    /** The saved game, if it is finished, as an archive record (without analysis). */
    private fun lastFinishedGame(): GameRecord? {
        val saved = games.load() ?: return null
        return runCatching {
            val game = ChessGame()
            saved.uciMoves.forEach { game.playUci(it) }
            if (saved.resigned >= 0) game.resign(saved.resigned)
            val result = game.result ?: return null
            val vsBot = saved.mode == GameMode.BOT && saved.humanColor >= 0
            val outcome = when {
                result.winner == null -> 'D'
                vsBot -> if (result.winner == saved.humanColor) 'W' else 'L'
                else -> if (result.winner == Piece.WHITE) 'W' else 'B'
            }
            val opening = Openings.recognise(game.history.map { it.move })
            GameRecord(
                id = saved.startedAt,
                vsBot = vsBot,
                difficulty = if (vsBot) saved.difficulty else null,
                playerColor = if (vsBot) saved.humanColor else -1,
                outcome = outcome,
                reason = result.reason.name,
                uci = saved.uciMoves,
                accuracy = null,
                opponentAccuracy = null,
                openingName = opening?.name,
                openingLessonId = opening?.lessonIds?.firstOrNull(),
            )
        }.getOrNull()
    }

    private companion object {
        const val KEY_VERSION = "version"

        /** How a rating is started from earlier results: 2 replays them; 1, unmarked, averaged them. */
        const val KEY_RATING_BASIS = "ratingBasis"
        const val RATING_BASIS = 2
    }
}
