package app.ivory.chess.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.ivory.chess.data.GameMode
import app.ivory.chess.data.Record
import app.ivory.chess.data.Settings
import app.ivory.chess.data.ThemeMode
import app.ivory.chess.domain.bot.Difficulty
import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Square
import app.ivory.chess.domain.learn.LessonCategory
import app.ivory.chess.domain.learn.LessonLibrary
import app.ivory.chess.ui.board.BoardState
import app.ivory.chess.ui.board.PieceGlyph
import app.ivory.chess.ui.board.PieceTracker
import app.ivory.chess.ui.board.TurnEdge
import app.ivory.chess.ui.components.IvoryBackground
import app.ivory.chess.ui.game.BotSetupScreen
import app.ivory.chess.ui.game.FriendSetupScreen
import app.ivory.chess.ui.game.GameActions
import app.ivory.chess.ui.game.GameContent
import app.ivory.chess.ui.game.GameSummary
import app.ivory.chess.ui.game.GameUiState
import app.ivory.chess.ui.game.Outcome
import app.ivory.chess.ui.game.Phase
import app.ivory.chess.ui.game.PlayerInfo
import app.ivory.chess.ui.home.HomeScreen
import app.ivory.chess.ui.learn.LessonCatalog
import app.ivory.chess.ui.settings.SettingsScreen
import app.ivory.chess.ui.theme.BoardThemes
import app.ivory.chess.ui.theme.IvoryTheme
import app.ivory.chess.ui.theme.LocalMotionEnabled
import org.junit.Rule
import org.junit.Test

/** Renders real composables on the JVM (layoutlib) so the visual design can be inspected. */
class VisualSnapshots {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, maxPercentDifference = 100.0)

    private object NoActions : GameActions {
        override fun onSquareTap(square: Int) = Unit
        override fun onDragStart(square: Int) = Unit
        override fun onDrop(from: Int, to: Int?) = Unit
        override fun onDragHover(square: Int?) = Unit
        override fun onPromotionPick(type: Int) = Unit
        override fun onPromotionDismiss() = Unit
        override fun undo() = Unit
        override fun redo() = Unit
        override fun flipBoard() = Unit
        override fun requestHint() = Unit
        override fun reviewPly(ply: Int) = Unit
        override fun exitReview() = Unit
        override fun resign() = Unit
        override fun dismissSummary() = Unit
        override fun showSummary() = Unit
        override fun rematch() = Unit
        override fun pgn(): String = ""
    }

    @Composable
    private fun Themed(dark: Boolean, content: @Composable () -> Unit) {
        IvoryTheme(dark = dark) {
            CompositionLocalProvider(LocalMotionEnabled provides false) { content() }
        }
    }

    private fun game(vararg san: String) = ChessGame().apply { san.forEach { playSan(it) } }

    private fun gameState(
        g: ChessGame,
        settings: Settings,
        mode: GameMode = GameMode.BOT,
        whiteAtBottom: Boolean = true,
        selected: Int? = null,
        faceToFace: Boolean = false,
        summary: GameSummary? = null,
    ): GameUiState {
        val targets = selected?.let { g.legalMovesFrom(it) }.orEmpty()
        val last = g.lastRecord
        val bottomColor = if (whiteAtBottom) Piece.WHITE else Piece.BLACK
        fun player(color: Int): PlayerInfo {
            val bot = mode == GameMode.BOT && color != bottomColor
            return PlayerInfo(
                name = if (mode == GameMode.PASS_AND_PLAY) Piece.colorName(color) else if (bot) settings.difficulty.label else "You",
                detail = if (bot) settings.difficulty.tagline else "Playing ${Piece.colorName(color).lowercase()}",
                color = color,
                captured = g.capturedBy(color),
                advantage = 0,
                isTurn = summary == null && g.sideToMove == color,
                isThinking = false,
                isBot = bot,
                inCheck = g.inCheck() && g.sideToMove == color,
                avatarType = if (bot) settings.difficulty.pieceType else Piece.KING,
            )
        }
        return GameUiState(
            phase = if (summary != null) Phase.FINISHED else Phase.PLAYING,
            mode = mode,
            difficulty = settings.difficulty,
            humanColor = bottomColor,
            settings = settings,
            board = BoardState(
                pieces = PieceTracker().fresh(g.board()),
                lastMove = last?.let { it.move.from to it.move.to },
                checkSquare = if (g.inCheck()) g.kingSquare(g.sideToMove) else null,
                selected = selected,
                quietTargets = targets.filter { g.pieceAt(it.to) == 0 }.map { it.to }.toSet(),
                captureTargets = targets.filter { g.pieceAt(it.to) != 0 }.map { it.to }.toSet(),
                movableColor = g.sideToMove,
            ),
            whiteAtBottom = whiteAtBottom,
            faceToFace = faceToFace,
            turnEdge = if (summary != null) TurnEdge.NONE else if (g.sideToMove == bottomColor) TurnEdge.BOTTOM else TurnEdge.TOP,
            moves = g.history.map { it.san },
            viewPly = g.plyCount,
            livePly = g.plyCount,
            top = player(bottomColor xor 1),
            bottom = player(bottomColor),
            canUndo = true,
            canHint = true,
            summary = summary,
            showSummary = summary != null,
            title = if (mode == GameMode.BOT) "vs ${settings.difficulty.label}" else "Pass & Play",
            subtitle = "Move ${(g.plyCount + 2) / 2}",
        )
    }

    private val italian = arrayOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Nf6", "Ng5", "d5", "exd5", "Nxd5", "Nxf7", "Kxf7", "Qf3+")

    @Test
    fun pieceSheet() {
        paparazzi.snapshot {
            Themed(dark = true) {
                IvoryBackground {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        for (color in listOf(Piece.WHITE, Piece.BLACK)) {
                            for (theme in listOf(BoardThemes.Ivory, BoardThemes.Walnut)) {
                                Row(Modifier.background(if (color == Piece.WHITE) theme.dark else theme.light)) {
                                    for (type in Piece.PAWN..Piece.KING) PieceGlyph(Piece.of(color, type), Modifier.size(62.dp), shadow = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun gameDark() {
        val s = Settings(difficulty = Difficulty.GRANDMASTER)
        paparazzi.snapshot { Themed(true) { GameContent(gameState(game(*italian), s), NoActions, false, {}, {}, {}) } }
    }

    /** Regression: with Black at the bottom every piece must sit squarely inside its own square. */
    @Test
    fun gameFlippedBlackAtBottom() {
        val s = Settings(boardThemeId = "sage", themeMode = ThemeMode.LIGHT)
        paparazzi.snapshot { Themed(false) { GameContent(gameState(game("f4", "e5", "e4"), s, whiteAtBottom = false), NoActions, false, {}, {}, {}) } }
    }

    /** Regression: table mode turns Black's pieces upside down in place. */
    @Test
    fun gameTableMode() {
        val s = Settings(boardThemeId = "sage", themeMode = ThemeMode.LIGHT)
        paparazzi.snapshot {
            Themed(false) { GameContent(gameState(game("f4"), s, mode = GameMode.PASS_AND_PLAY, faceToFace = true), NoActions, false, {}, {}, {}) }
        }
    }

    @Test
    fun gameSelectionWalnutLight() {
        val s = Settings(boardThemeId = "walnut", themeMode = ThemeMode.LIGHT)
        paparazzi.snapshot {
            Themed(false) { GameContent(gameState(game("e4", "d5", "exd5", "Qxd5", "Nc3"), s, selected = Square.parse("d5")), NoActions, false, {}, {}, {}) }
        }
    }

    @Test
    fun gameSummary() {
        val s = Settings(boardThemeId = "marble")
        val summary = GameSummary("Defeat", "Black wins by checkmate", Outcome.LOSS, 2, 0, 41, 1)
        paparazzi.snapshot { Themed(true) { GameContent(gameState(game("f3", "e5", "g4", "Qh4"), s, summary = summary), NoActions, false, {}, {}, {}) } }
    }

    private val homeSettings = Settings(
        difficulty = Difficulty.GRANDMASTER,
        records = mapOf(Difficulty.GRANDMASTER to Record(2, 5, 1), Difficulty.MASTER to Record(4, 1, 0)),
        completedLessons = setOf("pieces", "castling", "fork"),
    )

    @Test
    fun homeDark() {
        val g = gameState(game(*italian), homeSettings)
        paparazzi.snapshot {
            Themed(true) { HomeScreen(homeSettings, g, 3, LessonLibrary.lessons.size, {}, {}, {}, {}, {}, {}) }
        }
    }

    @Test
    fun homeLightFresh() {
        val s = homeSettings.copy(boardThemeId = "walnut", records = emptyMap())
        paparazzi.snapshot {
            Themed(false) { HomeScreen(s, GameUiState(), 0, LessonLibrary.lessons.size, {}, {}, {}, {}, {}, {}) }
        }
    }

    @Test
    fun botSetup() {
        paparazzi.snapshot {
            Themed(true) { BotSetupScreen(homeSettings.copy(difficulty = Difficulty.TACTICAL), gameInProgress = true, {}, {}, {}, {}) }
        }
    }

    @Test
    fun botSetupGrandmasterLight() {
        paparazzi.snapshot {
            Themed(false) { BotSetupScreen(homeSettings.copy(boardThemeId = "walnut"), gameInProgress = false, {}, {}, {}, {}) }
        }
    }

    @Test
    fun friendSetup() {
        paparazzi.snapshot { Themed(true) { FriendSetupScreen(Settings(tableMode = true), gameInProgress = false, {}, {}, {}, {}) } }
    }

    @Test
    fun settings() {
        paparazzi.snapshot { Themed(true) { SettingsScreen(homeSettings, {}, {}) } }
    }

    @Test
    fun learnCatalog() {
        paparazzi.snapshot {
            Themed(true) {
                IvoryBackground {
                    LessonCatalog(LessonLibrary.byCategory(), setOf("pieces", "castling"), BoardThemes.Ivory, LessonCategory.OPENINGS, {}, {}, {})
                }
            }
        }
    }
}
