package app.ivory.chess.ui.game

import app.ivory.chess.IvoryApplication
import app.ivory.chess.data.GameMode
import app.ivory.chess.data.SavedGame
import app.ivory.chess.data.SideChoice
import app.ivory.chess.domain.bot.Difficulty
import app.ivory.chess.domain.engine.Square
import app.ivory.chess.domain.profile.Achievement
import app.ivory.chess.domain.profile.GameRecord
import app.ivory.chess.domain.profile.ProfileCodec
import app.ivory.chess.domain.profile.Rating
import app.ivory.chess.testing.FakeDisk
import app.ivory.chess.ui.profile.ArchiveViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.Executors

/** The way from a game's last move to the archive: nothing a player does in between may lose it. */
@OptIn(ExperimentalCoroutinesApi::class)
class FinishedGamesTest {
    private val main = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val disk = FakeDisk()
    private val passAndPlay = GameConfig(GameMode.PASS_AND_PLAY, Difficulty.CASUAL, SideChoice.WHITE, tableMode = false)
    private val asWhite = GameConfig(GameMode.BOT, Difficulty.CLUB, SideChoice.WHITE, tableMode = false)
    private val foolsMate = listOf("f2f3", "e7e5", "g2g4", "d8h4")

    @Before
    fun setUp() = Dispatchers.setMain(main)

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        main.close()
    }

    /** Runs on the main thread, as the UI does. */
    private fun onMain(block: suspend () -> Unit) = runBlocking { withTimeout(30_000) { withContext(main) { block() } } }

    private fun GameViewModel.play(vararg uci: String) = uci.forEach {
        onSquareTap(Square.parse(it.take(2)))
        onSquareTap(Square.parse(it.drop(2)))
    }

    private fun IvoryApplication.archived() = profile.profile.value.games

    @Test
    fun aRematchBeforeTheReviewIsDoneKeepsTheGame() = onMain {
        val app = disk.app()
        val vm = GameViewModel(app)
        vm.startGame(passAndPlay)
        vm.play(*foolsMate.toTypedArray())
        assertEquals(Phase.FINISHED, vm.state.value.phase)
        vm.rematch()
        assertEquals(Phase.PLAYING, vm.state.value.phase)
        assertEquals(foolsMate, app.archived().single().uci)
        assertEquals('B', app.archived().single().outcome)
    }

    @Test
    fun aLossIsRatedAtOnceAndOnlyOnce() = onMain {
        val app = disk.app()
        val vm = GameViewModel(app)
        vm.startGame(asWhite)
        vm.play("e2e4")
        vm.resign()
        val rating = app.profile.profile.value.rating
        assertTrue(rating < Rating.START)
        // The result card knows the new rating before the engine has said a word.
        assertEquals(rating, vm.state.value.insight?.ratingAfter)
        assertEquals(true, vm.state.value.insight?.reading)
        // Taking the move back and resigning again is still the same game.
        vm.undo()
        vm.play("d2d4")
        vm.resign()
        assertEquals(rating, app.profile.profile.value.rating)
        assertEquals(1, app.profile.profile.value.ratedGames)
        assertEquals(1, app.settings.settings.value.record(Difficulty.CLUB).losses)
    }

    @Test
    fun theReviewIsAddedToTheRecordedGame() = onMain {
        val app = disk.app()
        val vm = GameViewModel(app)
        vm.startGame(passAndPlay)
        vm.play(*foolsMate.toTypedArray())
        assertNull(app.archived().single().accuracy)
        vm.state.first { it.insight?.reading == false }
        val game = app.archived().single()
        assertNotNull(game.accuracy)
        assertTrue(game.achieved.isNotEmpty())
        assertTrue(Achievement.CHECKMATE.name in app.profile.profile.value.achievements)
    }

    @Test
    fun replayingTheLastMoveKeepsTheReading() = onMain {
        val vm = GameViewModel(disk.app())
        vm.startGame(passAndPlay)
        vm.play(*foolsMate.toTypedArray())
        val read = vm.state.first { it.insight?.reading == false }.insight
        vm.undo()
        assertNull(vm.state.value.insight)
        vm.play(foolsMate.last())
        assertEquals(Phase.FINISHED, vm.state.value.phase)
        assertEquals(read, vm.state.value.insight)
    }

    /** The rating an earlier version stored is corrected when the app is updated, once and for good. */
    @Test
    fun anUpdateCorrectsAGenerousRating() = onMain {
        disk.preferences("ivory_settings").edit().putString("record_CASUAL", "1,1,0").putString("record_GRANDMASTER", "0,1,0").apply()
        val lost = GameRecord(9, true, Difficulty.CASUAL, 0, 'L', "CHECKMATE", foolsMate, null, null, null, null, ratingAfter = 1336, ratingDelta = -39)
        disk.preferences("ivory_profile").edit()
            .putInt("version", 1).putInt("rating", 1336).putInt("ratedGames", 3).putInt("peak", 1375)
            .putString("history", "1375,1336").putString("games", ProfileCodec.encodeGames(listOf(lost))).apply()
        val corrected = disk.app().profile.profile.value
        assertEquals(783, corrected.rating)
        assertEquals(-29, corrected.games.single().ratingDelta)
        assertEquals(corrected, disk.app().profile.profile.value)
    }

    /** Finished in the earlier version but not yet rated there: counted once, when the game reopens. */
    @Test
    fun anUpdateDoesNotCountAWaitingGameTwice() = onMain {
        disk.preferences("ivory_settings").edit().putString("record_CASUAL", "1,1,0").apply()
        disk.preferences("ivory_profile").edit()
            .putInt("version", 1).putInt("rating", 1050).putInt("ratedGames", 1).putInt("peak", 1050).putString("history", "1050").apply()
        val app = disk.app()
        app.games.save(SavedGame(GameMode.BOT, Difficulty.CASUAL, 0, false, foolsMate, -1, startedAt = 77, recorded = true, whiteAtBottom = true))
        val updated = disk.app()
        assertEquals(1, updated.profile.profile.value.ratedGames)
        assertEquals(812, updated.profile.profile.value.rating)
        GameViewModel(updated)
        assertEquals(2, updated.profile.profile.value.ratedGames)
        assertEquals(783, updated.profile.profile.value.rating)
    }

    /** The app is closed on the result card; reopened, the game is there and counted once. */
    @Test
    fun reopeningTheAppChangesNothing() = onMain {
        val first = disk.app()
        GameViewModel(first).apply {
            startGame(asWhite)
            play("e2e4")
            resign()
        }
        val before = first.profile.profile.value
        val again = disk.app()
        val vm = GameViewModel(again)
        assertEquals(Phase.FINISHED, vm.state.value.phase)
        assertEquals(before, again.profile.profile.value)
        assertEquals(1, again.settings.settings.value.record(Difficulty.CLUB).losses)
        // Its rating change is still on the card.
        assertEquals(before.games.single().ratingBefore, vm.state.value.insight?.ratingBefore)
    }

    /** A game that ended under a version that had not yet recorded it is recorded when the app opens. */
    @Test
    fun anUnrecordedResultIsRecoveredOnce() = onMain {
        disk.app().let { app ->
            app.profile.profile.value // created empty, as it would be
            GameViewModel(app).apply { startGame(passAndPlay); play("f2f3", "e7e5", "g2g4") }
        }
        disk.preferences("ivory_game").edit().putString("moves", foolsMate.joinToString(" ")).apply()
        repeat(2) {
            val app = disk.app()
            GameViewModel(app)
            assertEquals(1, app.archived().size)
        }
    }

    @Test
    fun aSavedGameWithAnUnreadableMoveKeepsTheRest() = onMain {
        GameViewModel(disk.app()).apply { startGame(passAndPlay); play("e2e4", "e7e5") }
        disk.preferences("ivory_game").edit().putString("moves", "e2e4 e7e5 zz9 g1f3").remove("playedMs").apply()
        val state = GameViewModel(disk.app()).state.value
        assertEquals(Phase.PLAYING, state.phase)
        assertEquals(listOf("e4", "e5"), state.moves)
    }

    @Test
    fun aHintDoesNotOutliveItsPosition() = onMain {
        val vm = GameViewModel(disk.app())
        vm.startGame(passAndPlay)
        vm.requestHint()
        assertTrue(vm.state.value.hintLoading)
        vm.play("e2e4")
        assertFalse(vm.state.value.hintLoading)
        // Long enough for the search to have finished and drawn its arrow for the old position.
        delay(1_300)
        assertTrue(vm.state.value.board.arrows.isEmpty())
        vm.requestHint()
        assertTrue(vm.state.first { it.board.arrows.isNotEmpty() }.board.arrows.isNotEmpty())
    }

    @Test
    fun archivedGamesDoNotShareAReview() = onMain {
        val app = disk.app()
        fun record(id: Long, moves: String) = GameRecord(
            id, false, null, -1, 'B', "RESIGNATION", moves.split(' '), null, null, null, null,
        )
        val long = record(1, "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3 f8c5")
        val short = record(2, "d2d4 d7d5")
        app.profile.update { it.copy(games = listOf(short, long)) }
        val vm = ArchiveViewModel(app)
        assertTrue(vm.open(1))
        vm.state.first { it.review?.ready == true }
        assertTrue(vm.open(2))
        // At once: the second game, with none of the first one's verdicts.
        val fresh = vm.state.value
        assertEquals(2L, fresh.archiveId)
        assertEquals(listOf("d4", "d5"), fresh.moves)
        assertEquals(false, fresh.review?.ready)
        assertNull(fresh.moment)
        assertNull(fresh.insight)
        // And back to the first before the second is done: the abandoned review must not land here.
        vm.open(1)
        val done = vm.state.first { it.insight != null }
        assertEquals(8, done.review?.qualities?.size)
        // Reviewing an archived game completes its record.
        assertNotNull(app.archived().first { it.id == 1L }.accuracy)
        assertFalse(vm.open(99))
    }
}
