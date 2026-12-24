package app.ivory.chess

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.ivory.chess.audio.FeedbackPlayer
import app.ivory.chess.audio.SoundEngine
import app.ivory.chess.data.GameMode
import app.ivory.chess.data.SideChoice
import app.ivory.chess.data.ThemeMode
import app.ivory.chess.domain.learn.LessonLibrary
import app.ivory.chess.ui.game.BotSetupScreen
import app.ivory.chess.ui.game.FriendSetupScreen
import app.ivory.chess.ui.game.GameConfig
import app.ivory.chess.ui.game.GameScreen
import app.ivory.chess.ui.game.GameViewModel
import app.ivory.chess.ui.home.HomeScreen
import app.ivory.chess.ui.learn.LearnCatalogScreen
import app.ivory.chess.ui.learn.LearnViewModel
import app.ivory.chess.ui.learn.LessonScreen
import app.ivory.chess.ui.nav.NavHost
import app.ivory.chess.ui.nav.Route
import app.ivory.chess.ui.nav.rememberNavigator
import app.ivory.chess.ui.settings.SettingsScreen
import app.ivory.chess.ui.settings.SettingsViewModel
import app.ivory.chess.ui.theme.IvoryTheme
import app.ivory.chess.ui.theme.LocalHapticsEnabled
import app.ivory.chess.ui.theme.LocalMotionEnabled
import app.ivory.chess.ui.theme.LocalPiecePace
import app.ivory.chess.ui.board.PieceAtlas
import app.ivory.chess.ui.board.sculpt.PieceSet
import app.ivory.chess.ui.profile.ArchiveScreen
import app.ivory.chess.ui.profile.ArchiveViewModel
import app.ivory.chess.ui.profile.ProfileScreen
import app.ivory.chess.ui.profile.ProfileViewModel
import app.ivory.chess.ui.tour.LocalTour
import app.ivory.chess.ui.tour.TourController
import app.ivory.chess.ui.tour.TourOverlay
import app.ivory.chess.domain.profile.Advice
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {
    private lateinit var sound: SoundEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        sound = SoundEngine(this)
        val feedback = FeedbackPlayer(sound, this)

        setContent {
            val settingsVm: SettingsViewModel = viewModel()
            val gameVm: GameViewModel = viewModel()
            val learnVm: LearnViewModel = viewModel()
            val profileVm: ProfileViewModel = viewModel()
            val archiveVm: ArchiveViewModel = viewModel()
            val settings by settingsVm.settings.collectAsStateWithLifecycle()
            val game by gameVm.state.collectAsStateWithLifecycle()
            val profile by profileVm.state.collectAsStateWithLifecycle()
            val store = (application as IvoryApplication).settings
            // Guided tours: each plays once (tracked in settings) and can be replayed from Settings.
            val tour = remember {
                TourController(
                    isSeen = { id -> id in store.settings.value.toursSeen },
                    markSeen = { id -> store.update { it.copy(toursSeen = it.toursSeen + id) } },
                )
            }

            LaunchedEffect(settings.soundOn, settings.hapticsOn) {
                sound.enabled = settings.soundOn
                feedback.hapticsEnabled = settings.hapticsOn
            }
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            val motion = remember {
                android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
            }
            val nav = rememberNavigator()
            val lessonTotal = remember { LessonLibrary.lessons.size }

            // The chosen piece set: every board redraws in it, rendering it first if need be.
            LaunchedEffect(settings.pieceSetId) {
                val set = PieceSet.byId(settings.pieceSetId)
                if (PieceAtlas.set != set) {
                    PieceAtlas.set = set
                    PieceAtlas.prewarm(set)
                }
            }
            IvoryTheme(dark = dark) {
                CompositionLocalProvider(
                    LocalMotionEnabled provides motion,
                    LocalHapticsEnabled provides settings.hapticsOn,
                    LocalPiecePace provides settings.piecePace.pace,
                    LocalTour provides tour,
                ) {
                  Box(Modifier.fillMaxSize()) {
                    NavHost(nav) { route ->
                        when (route) {
                            Route.Home -> HomeScreen(
                                settings = settings,
                                game = game,
                                lessonsDone = settings.completedLessons.count { id -> LessonLibrary.find(id) != null },
                                lessonsTotal = lessonTotal,
                                onContinue = { nav.push(Route.Game) },
                                onPlayBot = { nav.push(Route.BotSetup) },
                                onPassAndPlay = { nav.push(Route.FriendSetup) },
                                onLearn = { nav.push(Route.Learn) },
                                onClassic = { id -> nav.push(Route.Lesson(id)) },
                                onSettings = { nav.push(Route.Settings) },
                                nextLesson = LessonLibrary.lessons.firstOrNull { it.id !in settings.completedLessons }?.title,
                                profile = profile,
                                onProfile = { nav.push(Route.Profile) },
                                onPuzzle = { id, step -> nav.push(Route.Lesson(id, step)) },
                            )
                            Route.BotSetup -> BotSetupScreen(
                                settings = settings,
                                gameInProgress = game.inProgress,
                                onDifficulty = { d -> settingsVm.update { it.copy(difficulty = d) } },
                                onSide = { s -> settingsVm.update { it.copy(side = s) } },
                                onStart = {
                                    gameVm.startGame(GameConfig(GameMode.BOT, settings.difficulty, settings.side, tableMode = false))
                                    nav.replace(Route.Game)
                                },
                                onBack = { nav.pop() },
                            )
                            Route.FriendSetup -> FriendSetupScreen(
                                settings = settings,
                                gameInProgress = game.inProgress,
                                // Table mode and turning the board each move are two answers to the same question.
                                onTableMode = { settingsVm.update { it.copy(tableMode = !it.tableMode, autoFlip = it.autoFlip && it.tableMode) } },
                                onAutoFlip = { settingsVm.update { it.copy(autoFlip = !it.autoFlip, tableMode = it.tableMode && it.autoFlip) } },
                                onLegalMoves = { settingsVm.update { it.copy(showLegalMoves = !it.showLegalMoves) } },
                                onStart = {
                                    gameVm.startGame(GameConfig(GameMode.PASS_AND_PLAY, settings.difficulty, settings.side, settings.tableMode))
                                    nav.replace(Route.Game)
                                },
                                onBack = { nav.pop() },
                            )
                            Route.Game -> GameScreen(
                                vm = gameVm,
                                feedback = feedback,
                                onBack = { nav.pop() },
                                onNewGame = { mode ->
                                    val setup = if (mode == GameMode.BOT) Route.BotSetup else Route.FriendSetup
                                    // Changed your mind? Back leads to the game you were playing.
                                    if (game.inProgress) nav.push(setup) else nav.replace(setup)
                                },
                                onSettings = { nav.push(Route.Settings) },
                                onOpenLesson = { id -> nav.push(Route.Lesson(id)) },
                            )
                            Route.Learn -> LearnCatalogScreen(
                                vm = learnVm,
                                boardThemeId = settings.boardThemeId,
                                onOpen = { id -> nav.push(Route.Lesson(id)) },
                                onBack = { nav.pop() },
                            )
                            is Route.Lesson -> LessonScreen(
                                vm = learnVm,
                                lessonId = route.id,
                                startStep = route.step,
                                feedback = feedback,
                                boardThemeId = settings.boardThemeId,
                                showCoordinates = settings.showCoordinates,
                                onBack = { nav.pop() },
                                gameInProgress = game.inProgress,
                                onPlay = { fen ->
                                    // The learner takes the side to move, against the chosen opponent.
                                    val side = if (fen.split(' ').getOrNull(1) == "b") SideChoice.BLACK else SideChoice.WHITE
                                    gameVm.startGame(GameConfig(GameMode.BOT, settings.difficulty, side, tableMode = false, startFen = fen))
                                    nav.push(Route.Game)
                                },
                            )
                            Route.Settings -> SettingsScreen(
                                settings, settingsVm::update, onBack = { nav.pop() },
                                onReplayTour = {
                                    settingsVm.update { it.copy(toursSeen = emptySet()) }
                                    nav.popToRoot()
                                },
                            )
                            Route.Profile -> ProfileScreen(
                                state = profile,
                                onBack = { nav.pop() },
                                onAdvice = { advice ->
                                    when (advice) {
                                        is Advice.Study -> nav.push(Route.Lesson(advice.lessonId))
                                        is Advice.Play -> {
                                            settingsVm.update { it.copy(difficulty = advice.difficulty) }
                                            nav.push(Route.BotSetup)
                                        }
                                        is Advice.Review -> nav.push(Route.Archive(advice.gameId))
                                    }
                                },
                                onOpenGame = { id -> nav.push(Route.Archive(id)) },
                            )
                            is Route.Archive -> ArchiveScreen(
                                vm = archiveVm,
                                id = route.id,
                                feedback = feedback,
                                onBack = { nav.pop() },
                                onNewGame = { mode -> nav.replace(if (mode == GameMode.BOT) Route.BotSetup else Route.FriendSetup) },
                                onSettings = { nav.push(Route.Settings) },
                                onOpenLesson = { id -> nav.push(Route.Lesson(id)) },
                            )
                        }
                    }
                    TourOverlay(tour)
                  }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        sound.release()
    }
}
