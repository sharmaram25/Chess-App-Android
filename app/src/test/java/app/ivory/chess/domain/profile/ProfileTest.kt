package app.ivory.chess.domain.profile

import app.ivory.chess.domain.bot.Difficulty
import app.ivory.chess.domain.insight.Execution
import app.ivory.chess.domain.insight.GameInsight
import app.ivory.chess.domain.insight.Moment
import app.ivory.chess.domain.insight.Motif
import app.ivory.chess.domain.insight.OpeningMatch
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.learn.LessonLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileTest {

    private val lessons = LessonLibrary.lessons

    private fun record(id: Long, outcome: Char, d: Difficulty = Difficulty.CLUB, moves: Int = 60) = GameRecord(
        id = id, vsBot = true, difficulty = d, playerColor = Piece.WHITE, outcome = outcome, reason = "CHECKMATE",
        uci = List(moves) { "e2e4" }, accuracy = 80f, opponentAccuracy = 70f, openingName = null, openingLessonId = null,
    )

    private val quiet = GameInsight(null, emptyList())

    @Test
    fun ratingMovesTowardResults() {
        val up = Rating.update(1000, 0, 1000, 1.0)
        val down = Rating.update(1000, 0, 1000, 0.0)
        assertEquals(1020, up)
        assertEquals(980, down)
        // Beating a far stronger opponent is worth much more than beating a weaker one.
        assertTrue(Rating.update(1000, 0, 1800, 1.0) - 1000 > Rating.update(1000, 0, 600, 1.0) - 1000)
        // Settled players move more slowly.
        assertTrue(Rating.update(1000, 50, 1000, 1.0) < up)
    }

    @Test
    fun earlierRecordsSeedTheRating() {
        assertEquals(Rating.START to 0, Rating.seed(emptyMap()))
        val (rating, games) = Rating.seed(mapOf(Difficulty.CLUB to Triple(6, 2, 2)))
        assertEquals(10, games)
        // Won more than lost against the Club Player: on the way up from the start, not past them.
        assertTrue("$rating", rating in Rating.START + 60..1000)
        // Losing never helps, least of all to a Grandmaster.
        val novice = Rating.seed(mapOf(Difficulty.CASUAL to Triple(1, 0, 0))).first
        val both = Rating.seed(mapOf(Difficulty.CASUAL to Triple(1, 0, 0), Difficulty.GRANDMASTER to Triple(0, 1, 0))).first
        assertTrue(both <= novice)
        assertTrue(Rating.seed(mapOf(Difficulty.CASUAL to Triple(0, 3, 0))).first < Rating.START)
    }

    /** One win over the Novice and a loss to the Grandmaster once began at 1375; a loss made it 1336. */
    @Test
    fun aGenerousStartIsWorkedOutAgain() {
        val lost = record(9, 'L', Difficulty.CASUAL).copy(ratingAfter = 1336, ratingDelta = -39)
        val friendly = record(8, 'W').copy(vsBot = false, difficulty = null)
        val before = Profile(rating = 1336, ratedGames = 3, peak = 1375, history = listOf(1375, 1336), games = listOf(lost, friendly), streak = 2, achievements = mapOf("FIRST_WIN" to 1L))
        val records = mapOf(Difficulty.CASUAL to Triple(1, 1, 0), Difficulty.GRANDMASTER to Triple(0, 1, 0))
        val after = Rating.reseed(before, records)
        assertEquals(783, after.rating)
        assertEquals(812, after.peak)
        assertEquals(3, after.ratedGames)
        assertEquals(listOf(812, 783), after.history)
        assertEquals(783 to -29, after.games[0].ratingAfter to after.games[0].ratingDelta)
        // Everything else is the player's own and stays.
        assertEquals(friendly, after.games[1])
        assertEquals(before.copy(rating = 0, peak = 0, history = emptyList(), games = emptyList()), after.copy(rating = 0, peak = 0, history = emptyList(), games = emptyList()))
    }

    /** A rating that came only from played games was never wrong. */
    @Test
    fun anEarnedRatingIsNotTouched() {
        var p = Profile()
        for (i in 1L..6L) p = ProfileUpdate.afterGame(p, record(i, if (i % 3 == 0L) 'L' else 'W', Difficulty.GRANDMASTER), quiet, emptySet(), lessons.size, null, null, i, i).first
        assertEquals(p, Rating.reseed(p, mapOf(Difficulty.GRANDMASTER to Triple(4, 2, 0))))
        assertEquals(Profile(), Rating.reseed(Profile(), emptyMap()))
        val settled = Profile(rating = 1500, ratedGames = 140, history = List(Rating.HISTORY) { 1500 })
        assertEquals(settled, Rating.reseed(settled, mapOf(Difficulty.CLUB to Triple(100, 40, 0))))
    }

    @Test
    fun titlesFollowTheBots() {
        assertEquals("Novice", Rating.title(700))
        assertEquals("Candidate Master", Rating.title(1450))
        assertEquals(Difficulty.CASUAL, Rating.suggestedOpponent(500))
        assertTrue(Rating.suggestedOpponent(1500).ordinal >= Difficulty.TACTICAL.ordinal)
    }

    @Test
    fun theArchiveSurvivesStorage() {
        val r = record(42, 'W').copy(openingName = "Italian Game", openingLessonId = "italian", achieved = listOf("FORK"), missed = listOf("PIN"), ratingAfter = 1020, ratingDelta = 20)
        val back = ProfileCodec.decodeGames(ProfileCodec.encodeGames(listOf(r, record(41, 'L'))))
        assertEquals(listOf(r, record(41, 'L')), back)
        // A line from a future version with extra fields still reads.
        val future = ProfileCodec.encodeGames(listOf(r)) + "\textra\tfields"
        assertEquals(r, ProfileCodec.decodeGames(future).single())
        // Garbage is skipped, never fatal.
        assertTrue(ProfileCodec.decodeGames("nonsense\n\t\t").isEmpty())
        assertEquals(mapOf("FIRST_WIN" to 5L), ProfileCodec.decodeAchievements(ProfileCodec.encodeAchievements(mapOf("FIRST_WIN" to 5L))))
    }

    @Test
    fun aGameIsCountedOnce() {
        val (once, outcome) = ProfileUpdate.afterGame(Profile(), record(7, 'W'), quiet, emptySet(), lessons.size, null, 0, 1, 100)
        assertEquals(1, once.ratedGames)
        assertTrue(outcome.unlocked.contains(Achievement.FIRST_WIN))
        val (twice, again) = ProfileUpdate.afterGame(once, record(7, 'W'), quiet, emptySet(), lessons.size, null, 0, 2, 100)
        assertEquals(once, twice)
        assertTrue(again.unlocked.isEmpty())
    }

    /** Recorded when it ends, reviewed later: the same profile as doing both at once, rated once. */
    @Test
    fun aReviewCompletesARecordedGame() {
        val insight = GameInsight(
            OpeningMatch("Italian Game", null, listOf("italian"), 8, null),
            listOf(Moment(18, Piece.WHITE, Motif.FORK, Execution.PLAYED, "Nc7+", ""), Moment(24, Piece.WHITE, Motif.PIN, Execution.MISSED, "h3", "")),
        )
        val bare = record(7, 'W').copy(accuracy = null, opponentAccuracy = null)
        val (recorded, first) = ProfileUpdate.afterGame(Profile(), bare, quiet, emptySet(), lessons.size, null, null, 1, 100)
        fun review(id: Long, uci: List<String>) = ProfileUpdate.afterReview(recorded, id, uci, insight, null, setOf("italian"), lessons.size, 2)

        val (reviewed, second) = review(7, bare.uci)
        assertEquals(recorded.rating, reviewed.rating)
        assertEquals(1, reviewed.ratedGames)
        assertEquals(first.ratingBefore to first.ratingAfter, second.ratingBefore to second.ratingAfter)
        val g = reviewed.games.single()
        assertEquals("Italian Game", g.openingName)
        assertEquals(listOf("FORK") to listOf("PIN"), g.achieved to g.missed)
        assertTrue(Achievement.FORK in second.unlocked && Achievement.BOOK_TO_BOARD in second.unlocked)
        assertFalse(Achievement.FIRST_WIN in second.unlocked)

        // A review of other moves, or of a game no longer kept, belongs to nothing here.
        assertEquals(recorded, review(7, bare.uci.drop(1)).first)
        assertEquals(recorded, review(8, bare.uci).first)
    }

    @Test
    fun passAndPlayLeavesTheRatingAlone() {
        val pp = record(9, 'W').copy(vsBot = false, difficulty = null, playerColor = -1)
        val (after, outcome) = ProfileUpdate.afterGame(Profile(), pp, quiet, emptySet(), lessons.size, null, null, 1, 100)
        assertEquals(Rating.START, after.rating)
        assertEquals(0, after.ratedGames)
        assertNull(outcome.ratingAfter)
        assertEquals(1, after.games.size)
    }

    /** A game played out from a lesson position is kept and read, but rates nothing. */
    @Test
    fun practiceGamesAreNotRated() {
        val practice = record(11, 'W', Difficulty.GRANDMASTER).copy(startFen = "7k/8/6K1/7P/8/8/8/5B2 w - - 0 1", practice = true)
        val (after, outcome) = ProfileUpdate.afterGame(Profile(), practice, quiet, emptySet(), lessons.size, null, 0, 1, 100)
        assertEquals(Rating.START, after.rating)
        assertEquals(0, after.ratedGames)
        assertNull(outcome.ratingAfter)
        assertFalse(Achievement.BEAT_GM in outcome.unlocked)
        assertFalse(Achievement.FIRST_WIN in outcome.unlocked)
        assertEquals(practice, ProfileCodec.decodeGames(ProfileCodec.encodeGames(after.games)).single())
    }

    @Test
    fun streaksCountConsecutiveDays() {
        var p = ProfileUpdate.touch(Profile(), 10)
        p = ProfileUpdate.touch(p, 10)
        assertEquals(1, p.streak)
        p = ProfileUpdate.touch(p, 11)
        p = ProfileUpdate.touch(p, 12)
        assertEquals(3, p.streak)
        p = ProfileUpdate.touch(p, 20)
        assertEquals(1, p.streak)
        assertEquals(3, p.bestStreak)
    }

    @Test
    fun studiedOpeningsAndTacticsAreNoticed() {
        val insight = GameInsight(
            OpeningMatch("Italian Game", null, listOf("italian"), 8, null),
            listOf(
                Moment(18, Piece.WHITE, Motif.FORK, Execution.PLAYED, "Nc7+", "on the king and the rook"),
                Moment(24, Piece.WHITE, Motif.PIN, Execution.MISSED, "h3", "Pinned the knight"),
                Moment(25, Piece.BLACK, Motif.SKEWER, Execution.PLAYED, "Bb4", "x"),
            ),
        )
        val (p, outcome) = ProfileUpdate.afterGame(Profile(), record(3, 'W'), insight, setOf("italian"), lessons.size, 10.0, 0, 1, 100)
        assertTrue(outcome.studiedOpening)
        val g = p.games.single()
        assertEquals(listOf("FORK"), g.achieved)
        assertEquals(listOf("PIN"), g.missed)
        assertTrue(Achievement.FORK in outcome.unlocked)
        assertTrue(Achievement.BOOK_TO_BOARD in outcome.unlocked)
        assertTrue(Achievement.COMEBACK in outcome.unlocked)
        assertFalse(Achievement.SMOTHERED in outcome.unlocked)
    }

    @Test
    fun theCoachSuggestsTheNextStep() {
        val fresh = Coach.advise(Profile(), emptySet(), lessons)
        assertTrue(fresh.first() is Advice.Play)
        // Three straight wins: step up.
        var p = Profile()
        for (i in 1..3) p = ProfileUpdate.afterGame(p, record(i.toLong(), 'W'), quiet, emptySet(), lessons.size, null, 0, i.toLong(), 100).first
        val up = Coach.advise(p, emptySet(), lessons).first()
        assertTrue(up is Advice.Play && up.difficulty == Difficulty.TACTICAL)
        // A motif missed again and again sends them to its lesson.
        val missing = p.copy(games = p.games.map { it.copy(missed = listOf("FORK")) })
        assertTrue(Coach.advise(missing, emptySet(), lessons).any { it is Advice.Study && it.lessonId == "fork" })
    }
}
