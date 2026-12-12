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
            val settings by settingsVm.settings.collectAsStateWithLifecycle()
            val game by gameVm.state.collectAsStateWithLifecycle()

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

            IvoryTheme(dark = dark) {
                CompositionLocalProvider(LocalMotionEnabled provides motion, LocalHapticsEnabled provides settings.hapticsOn) {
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
                                onClassic = { nav.push(Route.Lesson("opera-game")) },
                                onSettings = { nav.push(Route.Settings) },
                                nextLesson = LessonLibrary.lessons.firstOrNull { it.id !in settings.completedLessons }?.title,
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
                                onTableMode = { settingsVm.update { it.copy(tableMode = !it.tableMode) } },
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
                                onNewGame = { mode -> nav.replace(if (mode == GameMode.BOT) Route.BotSetup else Route.FriendSetup) },
                                onSettings = { nav.push(Route.Settings) },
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
                                feedback = feedback,
                                boardThemeId = settings.boardThemeId,
                                showCoordinates = settings.showCoordinates,
                                onBack = { nav.pop() },
                            )
                            Route.Settings -> SettingsScreen(settings, settingsVm::update, onBack = { nav.pop() })
                        }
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
