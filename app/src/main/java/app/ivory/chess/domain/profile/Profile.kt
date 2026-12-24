package app.ivory.chess.domain.profile

import app.ivory.chess.domain.analysis.GameAnalysis
import app.ivory.chess.domain.analysis.MoveQuality
import app.ivory.chess.domain.bot.Difficulty
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.insight.Execution
import app.ivory.chess.domain.insight.GameInsight
import app.ivory.chess.domain.insight.Motif
import app.ivory.chess.domain.learn.Lesson
import app.ivory.chess.domain.learn.LessonCategory
import app.ivory.chess.domain.learn.Level
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The player as the app comes to know them: a rating from their results, the skills their games
 * and lessons show, the achievements they have earned, and an archive of finished games.
 */

/** One finished game, as the profile remembers it. */
data class GameRecord(
    /** When it finished (epoch millis); also its identity. */
    val id: Long,
    val vsBot: Boolean,
    val difficulty: Difficulty?,
    /** The player's colour against a bot; for pass and play, -1. */
    val playerColor: Int,
    /** From the player's view against a bot ('W', 'L', 'D'); for pass and play: 'W' white won, 'B' black won, 'D'. */
    val outcome: Char,
    val reason: String,
    val uci: List<String>,
    val accuracy: Float?,
    val opponentAccuracy: Float?,
    val openingName: String?,
    val openingLessonId: String?,
    /** Ideas the player carried out, and ones they missed, by motif name. */
    val achieved: List<String> = emptyList(),
    val missed: List<String> = emptyList(),
    val ratingAfter: Int? = null,
    val ratingDelta: Int? = null,
    val startFen: String? = null,
    /** Played out from a lesson position: kept and read, but not rated. */
    val practice: Boolean = false,
) {
    /** The player's rating before this game, or null if it was not rated. */
    val ratingBefore: Int? get() = if (ratingAfter != null && ratingDelta != null) ratingAfter - ratingDelta else null
}

data class Profile(
    val rating: Int = Rating.START,
    val ratedGames: Int = 0,
    val peak: Int = Rating.START,
    /** Rating after each rated game, oldest first. */
    val history: List<Int> = emptyList(),
    /** Newest first. */
    val games: List<GameRecord> = emptyList(),
    /** Achievement id to the time it was earned. */
    val achievements: Map<String, Long> = emptyMap(),
    /** Epoch day of the last activity, and the run of consecutive active days ending there. */
    val lastActiveDay: Long = -1,
    val streak: Int = 0,
    val bestStreak: Int = 0,
) {
    val provisional: Boolean get() = ratedGames < Rating.PROVISIONAL_GAMES
}

// ------------------------------------------------------------------------------------------------
// Rating
// ------------------------------------------------------------------------------------------------

/**
 * An Elo rating against the bots, whose strengths are fixed estimates. New players move fast
 * (K = 40), settled ones more slowly. It is the app's own scale, not a federation rating.
 */
object Rating {
    const val START = 800
    const val PROVISIONAL_GAMES = 5

    /** How many ratings the history keeps. */
    const val HISTORY = 120

    fun of(d: Difficulty): Int = when (d) {
        Difficulty.CASUAL -> 650
        Difficulty.CLUB -> 1000
        Difficulty.TACTICAL -> 1400
        Difficulty.MASTER -> 1750
        Difficulty.GRANDMASTER -> 2100
    }

    fun expected(rating: Int, opponent: Int): Double = 1.0 / (1.0 + 10.0.pow((opponent - rating) / 400.0))

    private fun k(games: Int): Int = when {
        games < 10 -> 40
        games < 30 -> 28
        else -> 20
    }

    /** The new rating after scoring [score] (1, 0.5 or 0) against [opponent]. */
    fun update(rating: Int, games: Int, opponent: Int, score: Double): Int =
        (rating + k(games) * (score - expected(rating, opponent))).roundToInt().coerceIn(100, 3000)

    /**
     * A starting rating from results recorded before the profile existed, with their count: the
     * games are replayed from [START] like any others. Only totals were kept, not the order, so
     * the weakest opponents come first and each one's wins, draws and losses are spread evenly.
     */
    fun seed(records: Map<Difficulty, Triple<Int, Int, Int>>): Pair<Int, Int> {
        var rating = START
        var games = 0
        for (d in Difficulty.entries) {
            val (wins, losses, draws) = records[d] ?: continue
            val total = wins + losses + draws
            val left = intArrayOf(wins, draws, losses)
            val share = left.copyOf()
            for (i in 1..total) {
                // The result furthest behind its even share of the games so far.
                val next = left.indices.filter { left[it] > 0 }.maxBy { share[it] * i - (share[it] - left[it]) * total }
                left[next]--
                rating = update(rating, games++, of(d), 1.0 - next * 0.5)
            }
        }
        return rating to games
    }

    /**
     * Corrects a profile that 1.3.0 or the first 1.4.0 started from earlier [records]. They took
     * the average opponent plus 400 per net win, so losing to a Grandmaster raised a beginner's
     * rating. The earlier games are seeded again, then the archived ones replayed in order. A
     * rating that grew only from played games is returned as it is, and so is one whose start
     * lies [HISTORY] games back: it has long since found its level.
     */
    fun reseed(p: Profile, records: Map<Difficulty, Triple<Int, Int, Int>>): Profile {
        val first = p.history.firstOrNull() ?: return p
        // Seeding put several games behind one point of history, or began beyond one game's reach.
        val seeded = p.ratedGames > p.history.size || kotlin.math.abs(first - START) > 40
        if (!seeded || p.history.size >= HISTORY) return p

        val rated = p.games.filter { it.ratingAfter != null && it.difficulty != null }.reversed()
        val earlier = records.mapValues { (d, r) ->
            fun rest(total: Int, outcome: Char) = (total - rated.count { it.difficulty == d && it.outcome == outcome }).coerceAtLeast(0)
            Triple(rest(r.first, 'W'), rest(r.second, 'L'), rest(r.third, 'D'))
        }
        var (rating, games) = seed(earlier)
        val history = ArrayList<Int>()
        if (games > 0) history += rating
        val corrected = HashMap<Long, GameRecord>()
        for (g in rated) {
            val next = update(rating, games++, of(g.difficulty!!), score(g.outcome))
            corrected[g.id] = g.copy(ratingAfter = next, ratingDelta = next - rating)
            rating = next
            history += rating
        }
        return p.copy(
            rating = rating,
            ratedGames = games,
            peak = max(START, history.maxOrNull() ?: START),
            history = history,
            games = p.games.map { corrected[it.id] ?: it },
        )
    }

    /** What a result against a bot is worth. */
    fun score(outcome: Char): Double = when (outcome) { 'W' -> 1.0; 'D' -> 0.5; else -> 0.0 }

    /** Which bot the rating resembles: the title the player is playing like. */
    fun title(rating: Int): String = when {
        rating < 850 -> "Novice"
        rating < 1200 -> "Club Player"
        rating < 1575 -> "Candidate Master"
        rating < 1925 -> "International Master"
        else -> "Grandmaster"
    }

    /** The strongest bot the player can expect to score at least a third against. */
    fun suggestedOpponent(rating: Int): Difficulty =
        Difficulty.entries.lastOrNull { expected(rating, of(it)) >= 0.33 } ?: Difficulty.CASUAL
}

// ------------------------------------------------------------------------------------------------
// Skills
// ------------------------------------------------------------------------------------------------

enum class Skill(val title: String, val track: LessonCategory?) {
    OPENINGS("Openings", LessonCategory.OPENINGS),
    TACTICS("Tactics", LessonCategory.TACTICS),
    ENDGAMES("Endgames", LessonCategory.ENDGAMES),
    ACCURACY("Accuracy", null),
    KNOWLEDGE("Knowledge", LessonCategory.BASICS),
}

object Skills {
    private const val RECENT = 12

    /** Each skill from 0 to 100, or null while there is nothing to judge it on. */
    fun of(profile: Profile, completed: Set<String>, lessons: List<Lesson>): Map<Skill, Int?> {
        val recent = profile.games.take(RECENT)
        fun lessonShare(vararg tracks: LessonCategory): Double {
            val ls = lessons.filter { it.category in tracks }
            return if (ls.isEmpty()) 0.0 else ls.count { it.id in completed } / ls.size.toDouble()
        }
        val accuracies = recent.mapNotNull { it.accuracy }
        val accuracy = if (accuracies.isEmpty()) null else accuracies.average()

        val done = recent.sumOf { it.achieved.count { m -> m in TACTICAL } }
        val missed = recent.sumOf { it.missed.size }
        val tacticsPlay = if (done + missed == 0) null else done / (done + missed).toDouble()
        val tactics = blend(tacticsPlay, lessonShare(LessonCategory.TACTICS, LessonCategory.CHECKMATES), 0.6)

        // Openings and endings count only from real games: a practice game began where a lesson left off.
        val real = recent.filterNot { it.practice }
        val theory = real.filter { it.openingName != null }.size
        val openingPlay = if (real.isEmpty()) null else theory / real.size.toDouble()
        val openings = blend(openingPlay, lessonShare(LessonCategory.OPENINGS), 0.5)

        val long = real.filter { it.uci.size >= 70 && it.vsBot }
        val endgamePlay = if (long.isEmpty()) null else long.sumOf { r -> when (r.outcome) { 'W' -> 1.0; 'D' -> 0.5; else -> 0.0 } } / long.size
        val endgames = blend(endgamePlay, lessonShare(LessonCategory.ENDGAMES), 0.4)

        val weights = mapOf(Level.BEGINNER to 1, Level.INTERMEDIATE to 2, Level.ADVANCED to 3, Level.MASTER to 4)
        val total = lessons.sumOf { weights.getValue(it.level) }
        val learned = lessons.filter { it.id in completed }.sumOf { weights.getValue(it.level) }
        val knowledge = if (total == 0) 0.0 else learned / total.toDouble()

        return mapOf(
            Skill.OPENINGS to pct(openings),
            Skill.TACTICS to pct(tactics),
            Skill.ENDGAMES to pct(endgames),
            Skill.ACCURACY to accuracy?.roundToInt(),
            Skill.KNOWLEDGE to pct(knowledge),
        )
    }

    private fun blend(play: Double?, study: Double, playWeight: Double): Double? =
        if (play == null) (if (study > 0) study else null) else play * playWeight + study * (1 - playWeight)

    private fun pct(v: Double?): Int? = v?.let { (it * 100).roundToInt().coerceIn(0, 100) }

    /** Motifs that count as tactics for the Tactics skill. */
    val TACTICAL = setOf(
        Motif.FORK, Motif.PIN, Motif.SKEWER, Motif.DISCOVERED_CHECK, Motif.DOUBLE_CHECK, Motif.SACRIFICE, Motif.WIN_MATERIAL,
        Motif.CHECKMATE, Motif.BACK_RANK_MATE, Motif.SMOTHERED_MATE, Motif.ARABIAN_MATE, Motif.LADDER_MATE, Motif.EPAULETTE_MATE,
    ).map { it.name }.toSet()
}

// ------------------------------------------------------------------------------------------------
// Achievements
// ------------------------------------------------------------------------------------------------

/** Something worth celebrating, once. */
enum class Achievement(val title: String, val description: String) {
    FIRST_GAME("First game", "Finish a game"),
    FIRST_WIN("First win", "Beat the computer"),
    BEAT_NOVICE("Beat the Novice", "Win against the Novice"),
    BEAT_CLUB("Beat the Club Player", "Win against the Club Player"),
    BEAT_CM("Beat the Candidate Master", "Win against the Candidate Master"),
    BEAT_IM("Beat the International Master", "Win against the International Master"),
    BEAT_GM("Beat the Grandmaster", "Win against the Grandmaster"),
    CHECKMATE("Checkmate", "Deliver mate"),
    SMOTHERED("Smothered", "Mate with a knight against a buried king"),
    BACK_RANK("Back rank", "Mate on the back rank"),
    FORK("Forked", "Win material with a fork"),
    SACRIFICE("Brilliant", "Play a sound sacrifice"),
    TACTICIAN("Tactician", "Carry out 10 tactics in your games"),
    UNDERPROMOTION("A knight's tale", "Promote to something other than a queen"),
    EN_PASSANT("In passing", "Capture en passant"),
    CLEAN_GAME("Clean sheet", "Play 20 moves or more without a mistake"),
    PRECISION("Precision", "Score 90% accuracy over 20 moves or more"),
    COMEBACK("Comeback", "Win from a losing position"),
    BOOK_TO_BOARD("From book to board", "Play an opening you studied in Learn"),
    STUDENT("Student", "Finish 10 lessons"),
    SCHOLAR("Scholar", "Finish 50 lessons"),
    MASTER_CLASS("Master class", "Finish every lesson"),
    STREAK_3("Three days running", "Play or learn three days in a row"),
    STREAK_7("A week of chess", "Play or learn seven days in a row"),
    RATING_1200("Rising", "Reach a rating of 1200"),
    RATING_1600("Strong", "Reach a rating of 1600"),
    RATING_2000("Expert", "Reach a rating of 2000"),
}

// ------------------------------------------------------------------------------------------------
// Updating the profile
// ------------------------------------------------------------------------------------------------

/** What a finished game did to the profile, for the result card. */
data class GameOutcome(
    val ratingBefore: Int?,
    val ratingAfter: Int?,
    val unlocked: List<Achievement>,
    /** The opening was one the player has studied. */
    val studiedOpening: Boolean,
)

object ProfileUpdate {

    /**
     * Adds a finished game: rating (against a bot), archive, streak and achievements. The app
     * calls this the moment a game ends, before the engine has reviewed it, so no result depends
     * on the player waiting; [afterReview] fills in the rest.
     * [record] carries everything but the rating fields; [playerColor] is null in pass and play,
     * when every idea on the board counts as the player's.
     */
    fun afterGame(
        profile: Profile,
        record: GameRecord,
        insight: GameInsight,
        completed: Set<String>,
        lessonCount: Int,
        minPlayerWin: Double?,
        mistakes: Int?,
        now: Long,
        day: Long,
    ): Pair<Profile, GameOutcome> {
        // Already recorded (e.g. the app was closed and reopened on the result): change nothing.
        profile.games.firstOrNull { it.id == record.id }?.let { known ->
            // Taken back and finished another way, the game keeps the result it was first given.
            val same = known.uci == record.uci
            return profile to GameOutcome(known.ratingBefore.takeIf { same }, known.ratingAfter.takeIf { same }, emptyList(), false)
        }

        var rating = profile.rating
        var rated = profile.ratedGames
        var history = profile.history
        var delta: Int? = null
        if (record.vsBot && record.difficulty != null && !record.practice) {
            val updated = Rating.update(rating, rated, Rating.of(record.difficulty), Rating.score(record.outcome))
            delta = updated - rating
            rating = updated
            rated++
            history = (history + rating).takeLast(Rating.HISTORY)
        }
        val stored = record.reading(insight).copy(ratingAfter = if (delta != null) rating else null, ratingDelta = delta)
        val studied = insight.opening?.lessonIds?.any { it in completed } == true
        var next = profile.copy(
            rating = rating,
            ratedGames = rated,
            peak = max(profile.peak, rating),
            history = history,
            games = (listOf(stored) + profile.games).take(MAX_GAMES),
        )
        next = touch(next, day)
        next = award(next, now, completed, lessonCount, stored, studied, minPlayerWin, mistakes)
        return next to GameOutcome(stored.ratingBefore, stored.ratingAfter, unlocked(profile, next), studied)
    }

    /**
     * Adds what the engine's review found to a game [afterGame] already recorded: accuracy, the
     * opening, tactics played and missed, and the achievements they earn. The result itself is
     * never counted again. A game that is not in the archive, was finished differently, or has
     * been reviewed before is left as it is.
     */
    fun afterReview(
        profile: Profile,
        id: Long,
        uci: List<String>,
        insight: GameInsight,
        review: GameAnalysis?,
        completed: Set<String>,
        lessonCount: Int,
        now: Long,
    ): Pair<Profile, GameOutcome> {
        val index = profile.games.indexOfFirst { it.id == id }
        val known = profile.games.getOrNull(index)
        if (known == null || known.uci != uci) return profile to GameOutcome(null, null, emptyList(), false)
        val studied = insight.opening?.lessonIds?.any { it in completed } == true
        if (known.accuracy != null) return profile to GameOutcome(known.ratingBefore, known.ratingAfter, emptyList(), studied)

        val player = if (known.vsBot) known.playerColor else Piece.WHITE
        val stored = known.reading(insight).copy(
            accuracy = review?.accuracy(player)?.toFloat(),
            opponentAccuracy = review?.accuracy(player xor 1)?.toFloat(),
            openingName = insight.opening?.name ?: known.openingName,
            openingLessonId = insight.opening?.lessonIds?.firstOrNull() ?: known.openingLessonId,
        )
        val minWin = review?.takeIf { known.vsBot }?.evals
            ?.minOfOrNull { if (player == Piece.WHITE) it.whiteWinPercent else 100 - it.whiteWinPercent }
        val mistakes = review?.takeIf { known.vsBot }?.moves
            ?.count { it.color == player && (it.quality == MoveQuality.MISTAKE || it.quality == MoveQuality.BLUNDER) }
        val updated = profile.copy(games = profile.games.toMutableList().also { it[index] = stored })
        val next = award(updated, now, completed, lessonCount, stored, studied, minWin, mistakes)
        return next to GameOutcome(stored.ratingBefore, stored.ratingAfter, unlocked(profile, next), studied)
    }

    /** The record with the player's own ideas from [insight]: those carried out and those missed. */
    private fun GameRecord.reading(insight: GameInsight): GameRecord {
        val mine = insight.moments.filter { playerColor < 0 || it.color == playerColor }
        return copy(
            achieved = mine.filter { it.achieved }.map { it.motif.name },
            missed = mine.filter { it.execution == Execution.MISSED || it.execution == Execution.UNFINISHED }.map { it.motif.name },
        )
    }

    private fun unlocked(before: Profile, after: Profile): List<Achievement> =
        (after.achievements.keys - before.achievements.keys).mapNotNull { id -> Achievement.entries.firstOrNull { it.name == id } }

    /** Records activity on [day], extending or restarting the streak. */
    fun touch(profile: Profile, day: Long): Profile {
        val streak = when (profile.lastActiveDay) {
            day -> profile.streak
            day - 1 -> profile.streak + 1
            else -> 1
        }
        return profile.copy(lastActiveDay = day, streak = streak, bestStreak = max(profile.bestStreak, streak))
    }

    /** Learning counts too: a finished lesson extends the streak and may earn an achievement. */
    fun afterLesson(profile: Profile, completed: Set<String>, lessonCount: Int, now: Long, day: Long): Pair<Profile, List<Achievement>> {
        val touched = touch(profile, day)
        val next = award(touched, now, completed, lessonCount, null, false, null, null)
        return next to unlocked(profile, next)
    }

    private fun award(
        profile: Profile,
        now: Long,
        completed: Set<String>,
        lessonCount: Int,
        game: GameRecord?,
        studiedOpening: Boolean,
        minPlayerWin: Double?,
        mistakes: Int?,
    ): Profile {
        val earned = profile.achievements.toMutableMap()
        fun grant(a: Achievement, condition: Boolean) {
            if (condition && a.name !in earned) earned[a.name] = now
        }
        if (game != null) {
            // A practice game from a lesson position does not count as beating anyone.
            val won = game.vsBot && game.outcome == 'W' && !game.practice
            grant(Achievement.FIRST_GAME, true)
            grant(Achievement.FIRST_WIN, won)
            grant(Achievement.BEAT_NOVICE, won && game.difficulty == Difficulty.CASUAL)
            grant(Achievement.BEAT_CLUB, won && game.difficulty == Difficulty.CLUB)
            grant(Achievement.BEAT_CM, won && game.difficulty == Difficulty.TACTICAL)
            grant(Achievement.BEAT_IM, won && game.difficulty == Difficulty.MASTER)
            grant(Achievement.BEAT_GM, won && game.difficulty == Difficulty.GRANDMASTER)
            val mates = setOf(
                Motif.CHECKMATE, Motif.BACK_RANK_MATE, Motif.SMOTHERED_MATE, Motif.ARABIAN_MATE, Motif.LADDER_MATE,
                Motif.EPAULETTE_MATE, Motif.QUICK_MATE, Motif.QUEEN_MATE,
            ).map { it.name }
            grant(Achievement.CHECKMATE, game.achieved.any { it in mates })
            grant(Achievement.SMOTHERED, Motif.SMOTHERED_MATE.name in game.achieved)
            grant(Achievement.BACK_RANK, Motif.BACK_RANK_MATE.name in game.achieved)
            grant(Achievement.FORK, Motif.FORK.name in game.achieved)
            grant(Achievement.SACRIFICE, Motif.SACRIFICE.name in game.achieved)
            grant(Achievement.UNDERPROMOTION, Motif.UNDERPROMOTION.name in game.achieved)
            grant(Achievement.EN_PASSANT, Motif.EN_PASSANT.name in game.achieved)
            val tactics = profile.games.sumOf { g -> g.achieved.count { it in Skills.TACTICAL } }
            grant(Achievement.TACTICIAN, tactics >= 10)
            val long = game.uci.size >= 40
            grant(Achievement.CLEAN_GAME, long && mistakes == 0)
            grant(Achievement.PRECISION, long && (game.accuracy ?: 0f) >= 90f)
            grant(Achievement.COMEBACK, won && minPlayerWin != null && minPlayerWin < 25.0)
            grant(Achievement.BOOK_TO_BOARD, studiedOpening)
        }
        val lessons = completed.size
        grant(Achievement.STUDENT, lessons >= 10)
        grant(Achievement.SCHOLAR, lessons >= 50)
        grant(Achievement.MASTER_CLASS, lessonCount > 0 && lessons >= lessonCount)
        grant(Achievement.STREAK_3, profile.streak >= 3)
        grant(Achievement.STREAK_7, profile.streak >= 7)
        grant(Achievement.RATING_1200, !profile.provisional && profile.rating >= 1200)
        grant(Achievement.RATING_1600, !profile.provisional && profile.rating >= 1600)
        grant(Achievement.RATING_2000, !profile.provisional && profile.rating >= 2000)
        return profile.copy(achievements = earned)
    }

    const val MAX_GAMES = 60
}

// ------------------------------------------------------------------------------------------------
// The coach
// ------------------------------------------------------------------------------------------------

/** What the coach suggests doing next. */
sealed interface Advice {
    val title: String
    val detail: String

    data class Study(val lessonId: String, override val title: String, override val detail: String) : Advice
    data class Play(val difficulty: Difficulty, override val title: String, override val detail: String) : Advice
    data class Review(val gameId: Long, override val title: String, override val detail: String) : Advice
}

object Coach {

    /** Up to [limit] suggestions, most useful first. */
    fun advise(profile: Profile, completed: Set<String>, lessons: List<Lesson>, limit: Int = 3): List<Advice> {
        val out = ArrayList<Advice>()
        val byId = lessons.associateBy { it.id }
        val recent = profile.games.take(12)

        // 1. The right opponent.
        val suggested = Rating.suggestedOpponent(profile.rating)
        val lastBot = recent.firstOrNull { it.vsBot && !it.practice }
        if (lastBot == null) {
            out += Advice.Play(suggested, "Play your first rated game", "The ${suggested.label} suits a ${if (profile.provisional) "new" else "current"} rating of ${profile.rating}.")
        } else {
            val streakVs = recent.filter { it.vsBot && !it.practice && it.difficulty == lastBot.difficulty }.take(3)
            val level = lastBot.difficulty ?: suggested
            if (streakVs.size == 3 && streakVs.all { it.outcome == 'W' } && level.ordinal < Difficulty.entries.lastIndex) {
                val up = Difficulty.entries[level.ordinal + 1]
                out += Advice.Play(up, "Ready for the ${up.label}", "Three wins in a row against the ${level.label}.")
            } else if (streakVs.size == 3 && streakVs.all { it.outcome == 'L' } && level.ordinal > 0) {
                val down = Difficulty.entries[level.ordinal - 1]
                out += Advice.Play(down, "Build momentum against the ${down.label}", "The ${level.label} has had the better of the last three.")
            }
        }

        // 2. The idea they keep missing.
        val missed = recent.flatMap { it.missed }.groupingBy { it }.eachCount().filterValues { it >= 2 }.maxByOrNull { it.value }
        if (missed != null) {
            val motif = Motif.entries.firstOrNull { it.name == missed.key }
            val id = motif?.lessonId
            if (motif != null && id != null && byId.containsKey(id)) {
                out += Advice.Study(id, "Revisit ${byId.getValue(id).title}", "${motif.title} slipped by ${missed.value} times in your recent games.")
            }
        }

        // 3. The weakest skill, with the next lesson that teaches it.
        val skills = Skills.of(profile, completed, lessons)
        val weakest = skills.filter { it.key.track != null && it.value != null }.minByOrNull { it.value!! }
        if (weakest != null) {
            val next = lessons.firstOrNull { it.category == weakest.key.track && it.id !in completed }
            if (next != null && out.none { it is Advice.Study && it.lessonId == next.id }) {
                out += Advice.Study(next.id, "Strengthen your ${weakest.key.title.lowercase()}", "Next up: ${next.title}.")
            }
        }

        // 4. An opening studied but not yet tried at the board.
        val played = profile.games.mapNotNull { it.openingLessonId }.toSet()
        val studied = lessons.firstOrNull { it.category == LessonCategory.OPENINGS && it.id in completed && it.id !in played }
        if (studied != null) {
            out += Advice.Play(suggested, "Try the ${studied.title} at the board", "You studied it; the app will notice when you play it.")
        }

        // 5. A game worth reviewing: the latest with a blunder in it.
        val toReview = recent.firstOrNull { it.missed.isNotEmpty() }
        if (toReview != null && out.size < limit) {
            out += Advice.Review(toReview.id, "Look back at a game", "There was an idea in it you can still learn from.")
        }
        return out.take(limit)
    }
}

// ------------------------------------------------------------------------------------------------
// Storage format
// ------------------------------------------------------------------------------------------------

/**
 * A plain-text encoding of the profile for storage, written so that a newer version can always
 * read an older one: unknown fields are ignored and missing ones take their defaults.
 */
object ProfileCodec {
    const val VERSION = 1

    fun encodeGames(games: List<GameRecord>): String = games.joinToString("\n") { g ->
        listOf(
            "v1",
            g.id.toString(),
            if (g.vsBot) "1" else "0",
            g.difficulty?.name.orEmpty(),
            g.playerColor.toString(),
            g.outcome.toString(),
            g.reason,
            g.uci.joinToString(","),
            g.accuracy?.toString().orEmpty(),
            g.opponentAccuracy?.toString().orEmpty(),
            clean(g.openingName),
            g.openingLessonId.orEmpty(),
            g.achieved.joinToString(","),
            g.missed.joinToString(","),
            g.ratingAfter?.toString().orEmpty(),
            g.ratingDelta?.toString().orEmpty(),
            g.startFen.orEmpty(),
            if (g.practice) "1" else "",
        ).joinToString("\t")
    }

    fun decodeGames(text: String?): List<GameRecord> {
        if (text.isNullOrBlank()) return emptyList()
        return text.split('\n').mapNotNull { line ->
            runCatching {
                val f = line.split('\t')
                fun at(i: Int) = f.getOrElse(i) { "" }
                GameRecord(
                    id = at(1).toLong(),
                    vsBot = at(2) == "1",
                    difficulty = Difficulty.entries.firstOrNull { it.name == at(3) },
                    playerColor = at(4).toInt(),
                    outcome = at(5).firstOrNull() ?: 'D',
                    reason = at(6),
                    uci = at(7).split(',').filter { it.isNotBlank() },
                    accuracy = at(8).toFloatOrNull(),
                    opponentAccuracy = at(9).toFloatOrNull(),
                    openingName = at(10).ifBlank { null },
                    openingLessonId = at(11).ifBlank { null },
                    achieved = at(12).split(',').filter { it.isNotBlank() },
                    missed = at(13).split(',').filter { it.isNotBlank() },
                    ratingAfter = at(14).toIntOrNull(),
                    ratingDelta = at(15).toIntOrNull(),
                    startFen = at(16).ifBlank { null },
                    practice = at(17) == "1",
                )
            }.getOrNull()
        }
    }

    fun encodeAchievements(a: Map<String, Long>): String = a.entries.joinToString(";") { "${it.key}=${it.value}" }

    fun decodeAchievements(text: String?): Map<String, Long> =
        text.orEmpty().split(';').mapNotNull { e ->
            val k = e.substringBefore('=', "")
            val v = e.substringAfter('=', "").toLongOrNull()
            if (k.isBlank() || v == null) null else k to v
        }.toMap()

    fun encodeInts(list: List<Int>): String = list.joinToString(",")

    fun decodeInts(text: String?): List<Int> = text.orEmpty().split(',').mapNotNull { it.toIntOrNull() }

    private fun clean(s: String?): String = s.orEmpty().replace('\t', ' ').replace('\n', ' ')
}
