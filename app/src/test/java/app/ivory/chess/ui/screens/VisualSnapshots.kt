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
import app.ivory.chess.domain.analysis.GameAnalysis
import app.ivory.chess.domain.analysis.GameAnalyzer
import app.ivory.chess.domain.analysis.MoveQuality
import app.ivory.chess.domain.bot.Difficulty
import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import app.ivory.chess.domain.engine.Square
import app.ivory.chess.ui.board.ArrowKind
import app.ivory.chess.ui.board.BoardArrow
import app.ivory.chess.ui.board.SquareBadge
import app.ivory.chess.ui.game.ReviewMoment
import app.ivory.chess.ui.game.ReviewUi
import app.ivory.chess.ui.game.SideReview
import kotlinx.coroutines.runBlocking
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import app.ivory.chess.domain.insight.GameInsights
import app.ivory.chess.domain.profile.Achievement
import app.ivory.chess.domain.profile.GameOutcome
import app.ivory.chess.domain.profile.GameRecord
import app.ivory.chess.domain.profile.Profile
import app.ivory.chess.ui.game.InsightPresenter
import app.ivory.chess.ui.profile.ProfilePresenter
import app.ivory.chess.ui.profile.ProfileScreen
import app.ivory.chess.ui.profile.ProfileUi
import app.ivory.chess.ui.tour.LocalTour
import app.ivory.chess.ui.tour.Tour
import app.ivory.chess.ui.tour.TourController
import app.ivory.chess.ui.tour.TourOverlay
import app.ivory.chess.ui.tour.Tours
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
        override fun stepReview(delta: Int) = Unit
        override fun openReview(ply: Int) = Unit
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
            subtitle = (if (mode == GameMode.BOT) "You play ${Piece.colorName(bottomColor).lowercase()} · move " else "Move ") + (g.plyCount + 2) / 2,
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

    // --------------------------------------------------------------------------------------------
    // Game review
    // --------------------------------------------------------------------------------------------

    private val opera = ("e4 e5 Nf3 d6 d4 Bg4 dxe5 Bxf3 Qxf3 dxe5 Bc4 Nf6 Qb3 Qe7 Nc3 c6 Bg5 b5 Nxb5 cxb5 Bxb5+ Nbd7 " +
        "O-O-O Rd8 Rxd7 Rxd7 Rd1 Qe6 Bxd7+ Nxd7 Qb8+ Nxb8 Rd8#").split(' ')

    /** Fixed depth, so the snapshot is the same on every machine. */
    private val operaAnalysis: GameAnalysis by lazy {
        val g = game(*opera.toTypedArray())
        runBlocking { GameAnalyzer(timePerPositionMs = 60_000, minDepth = 5, maxDepth = 5, workers = 4).analyze(Position.START_FEN, g.history.map { it.move }) }
    }

    private fun sides(a: GameAnalysis, s: Settings) = listOf(Piece.WHITE, Piece.BLACK).map { c ->
        SideReview(
            name = if (c == Piece.WHITE) "You" else s.difficulty.label, color = c,
            avatarType = if (c == Piece.WHITE) Piece.KING else s.difficulty.pieceType,
            accuracy = a.accuracy(c)!!.toFloat(), best = a.count(c, MoveQuality.BEST),
            inaccuracies = a.count(c, MoveQuality.INACCURACY), mistakes = a.count(c, MoveQuality.MISTAKE), blunders = a.count(c, MoveQuality.BLUNDER),
        )
    }

    private fun reviewState(ply: Int, s: Settings, showSummary: Boolean, analysing: Float? = null): GameUiState {
        val g = game(*opera.toTypedArray())
        val a = operaAnalysis
        val base = gameState(g, s, summary = GameSummary("Victory", "White wins by checkmate", Outcome.WIN, 17, 9, 41 * 60 + 12, 4))
        val position = g.positionAt(ply)
        val judged = a.moves.getOrNull(ply - 1)
        val win = a.evals.map { (it.whiteWinPercent / 100).toFloat() }
        val review = if (analysing != null) {
            val known = (win.size * analysing).toInt()
            ReviewUi(win.mapIndexed { i, w -> w.takeIf { i < known } }, emptyList(), analysing, ready = false, sides = emptyList())
        } else {
            ReviewUi(win, a.moves.map { it.quality }, 1f, ready = true, sides = sides(a, s))
        }
        val board = BoardState(
            pieces = PieceTracker().fresh(position.boardCopy()),
            lastMove = judged?.let { it.move.from to it.move.to },
            arrows = listOfNotNull(judged?.bestMove?.let { BoardArrow(it.from, it.to, ArrowKind.BEST) }),
            evalGauge = if (analysing == null) win[ply] else null,
            badge = if (analysing == null) judged?.let { SquareBadge(it.move.to, it.quality) } else null,
            toppledKing = if (ply == g.plyCount) g.kingSquare(Piece.BLACK) else null,
        )
        val number = (ply + 1) / 2
        return base.copy(
            top = base.top?.copy(inCheck = false, isTurn = false),
            bottom = base.bottom?.copy(inCheck = false, isTurn = false),
            board = board,
            viewPly = ply,
            showSummary = showSummary,
            review = review,
            moment = judged?.takeIf { analysing == null }?.let {
                ReviewMoment(ply, if (it.color == Piece.WHITE) "$number. ${it.san}" else "$number… ${it.san}", it.color, it.quality, a.evals[ply].format(), win[ply], it.bestSan)
            },
            subtitle = "Game review · move $number",
        )
    }

    @Test
    fun gameReviewMistake() {
        val s = Settings(difficulty = Difficulty.MASTER)
        paparazzi.snapshot { Themed(true) { GameContent(reviewState(28, s, showSummary = false), NoActions, false, {}, {}, {}) } }
    }

    /** On a small phone the review keeps the board large by letting the move list go. */
    @Test
    fun gameReviewSmallPhone() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.NEXUS_5)
        val s = Settings(difficulty = Difficulty.MASTER, boardThemeId = "marble")
        paparazzi.snapshot { Themed(true) { GameContent(reviewState(21, s, showSummary = false), NoActions, false, {}, {}, {}) } }
    }

    @Test
    fun gameReviewWalnutLight() {
        val s = Settings(difficulty = Difficulty.MASTER, boardThemeId = "walnut", themeMode = ThemeMode.LIGHT)
        paparazzi.snapshot { Themed(false) { GameContent(reviewState(15, s, showSummary = false), NoActions, false, {}, {}, {}) } }
    }

    @Test
    fun gameSummaryReviewed() {
        val s = Settings(difficulty = Difficulty.MASTER)
        paparazzi.snapshot { Themed(true) { GameContent(reviewState(opera.size, s, showSummary = true), NoActions, false, {}, {}, {}) } }
    }

    @Test
    fun gameSummaryAnalysing() {
        val s = Settings(difficulty = Difficulty.MASTER, boardThemeId = "sage")
        paparazzi.snapshot { Themed(true) { GameContent(reviewState(opera.size, s, showSummary = true, analysing = 0.45f), NoActions, false, {}, {}, {}) } }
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
    fun homeLastGameReviewed() {
        val s = homeSettings.copy(difficulty = Difficulty.MASTER)
        val g = reviewState(opera.size, s, showSummary = false).copy(viewPly = opera.size)
        paparazzi.snapshot {
            Themed(true) { HomeScreen(s, g, 3, LessonLibrary.lessons.size, {}, {}, {}, {}, {}, {}) }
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
        paparazzi.snapshot { Themed(true) { SettingsScreen(homeSettings.copy(pieceSetId = "boxwood", boardThemeId = "mahogany"), {}, {}) } }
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

    // --------------------------------------------------------------------------------------------
    // Profile, insights and tours
    // --------------------------------------------------------------------------------------------

    /** A player a few weeks in: a rising rating, a streak, some achievements and kept games. */
    private val sampleProfile: Profile by lazy {
        val g = game(*opera.toTypedArray())
        val uci = g.history.map { it.move.uci() }
        val day = 20_000L
        val games = listOf(
            GameRecord(5, true, Difficulty.MASTER, Piece.WHITE, 'W', "CHECKMATE", uci, 91.4f, 62.0f, "Philidor Defence", null, listOf("SACRIFICE", "BACK_RANK_MATE"), emptyList(), 1184, 31),
            GameRecord(4, true, Difficulty.TACTICAL, Piece.BLACK, 'L', "CHECKMATE", uci, 71.2f, 88.0f, "Italian Game", "italian", emptyList(), listOf("FORK"), 1153, -12),
            GameRecord(3, false, null, -1, 'W', "RESIGNATION", uci, 80.0f, 74.5f, "Ruy Lopez", "ruy-lopez", listOf("PIN"), emptyList()),
            GameRecord(2, true, Difficulty.TACTICAL, Piece.WHITE, 'D', "THREEFOLD_REPETITION", uci, 84.0f, 83.0f, null, null, emptyList(), emptyList(), 1165, 4),
        )
        Profile(
            rating = 1184, ratedGames = 14, peak = 1192,
            history = listOf(800, 860, 905, 948, 1001, 980, 1032, 1070, 1099, 1141, 1161, 1165, 1153, 1184),
            games = games,
            achievements = mapOf("FIRST_GAME" to 1L, "FIRST_WIN" to 2L, "BEAT_NOVICE" to 3L, "BEAT_CLUB" to 4L, "CHECKMATE" to 5L, "SACRIFICE" to 6L),
            lastActiveDay = day, streak = 4, bestStreak = 6,
        )
    }
    private val sampleCompleted = setOf("pieces", "castling", "fork", "italian", "check", "values", "pin")
    private val profileUi: ProfileUi get() = ProfilePresenter.present(sampleProfile, sampleCompleted)

    @Test
    fun homeWithProfile() {
        val g = gameState(game(*italian), homeSettings)
        paparazzi.snapshot {
            Themed(true) { HomeScreen(homeSettings, g, 7, LessonLibrary.lessons.size, {}, {}, {}, {}, {}, {}, profile = profileUi) }
        }
    }

    /** A new player on a narrow phone with slightly larger type: a rating still settling, a lost game. */
    @Test
    fun homeNarrowProvisional() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 3600, xdpi = 480, ydpi = 480, density = com.android.resources.Density.XXHIGH, fontScale = 1.1f))
        val s = homeSettings.copy(difficulty = Difficulty.CASUAL, records = mapOf(Difficulty.CASUAL to Record(1, 2, 0)))
        val g = reviewState(opera.size, s, showSummary = false).copy(viewPly = opera.size)
        val new = ProfilePresenter.present(sampleProfile.copy(rating = 783, ratedGames = 3, history = listOf(812, 783), streak = 0), sampleCompleted)
        paparazzi.snapshot {
            Themed(true) { HomeScreen(s, g, 2, LessonLibrary.lessons.size, {}, {}, {}, {}, {}, {}, nextLesson = "How the pieces move", profile = new) }
        }
    }

    /** The whole page, top to bottom, in the light theme. */
    @Test
    fun homeFullLight() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 3400))
        val s = homeSettings.copy(boardThemeId = "walnut")
        val g = gameState(game(*italian.dropLast(1).toTypedArray()), s)
        paparazzi.snapshot {
            Themed(false) { HomeScreen(s, g, 7, LessonLibrary.lessons.size, {}, {}, {}, {}, {}, {}, nextLesson = "The value of the pieces", profile = profileUi) }
        }
    }

    /** At the largest system font size nothing on the home page may clip. */
    @Test
    fun homeLargeFont() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(fontScale = 1.6f))
        val g = gameState(game(*italian), homeSettings)
        paparazzi.snapshot {
            Themed(false) { HomeScreen(homeSettings, g, 7, LessonLibrary.lessons.size, {}, {}, {}, {}, {}, {}, profile = profileUi) }
        }
    }

    @Composable
    private fun WithTour(tour: Tour, step: Int, content: @Composable () -> Unit) {
        val controller = remember { TourController(isSeen = { false }, markSeen = {}).also { it.preview(tour, step) } }
        CompositionLocalProvider(LocalTour provides controller) {
            Box(Modifier.fillMaxSize()) {
                content()
                TourOverlay(controller)
            }
        }
    }

    @Test
    fun tourHomePlay() {
        val g = gameState(game(*italian), homeSettings)
        paparazzi.snapshot {
            Themed(true) {
                WithTour(Tours.HOME, Tours.HOME.steps.indexOfFirst { it.target == "home.play" }) {
                    HomeScreen(homeSettings, g, 7, LessonLibrary.lessons.size, {}, {}, {}, {}, {}, {}, profile = profileUi)
                }
            }
        }
    }

    @Test
    fun tourWelcomeLight() {
        paparazzi.snapshot {
            Themed(false) {
                WithTour(Tours.HOME, 0) {
                    HomeScreen(homeSettings, GameUiState(), 7, LessonLibrary.lessons.size, {}, {}, {}, {}, {}, {}, profile = profileUi)
                }
            }
        }
    }

    @Test
    fun tourReviewCoach() {
        val s = Settings(difficulty = Difficulty.MASTER)
        paparazzi.snapshot {
            Themed(true) {
                WithTour(Tours.REVIEW, 1) { GameContent(reviewState(28, s, showSummary = false), NoActions, false, {}, {}, {}) }
            }
        }
    }

    @Test
    fun profilePage() {
        paparazzi.snapshot { Themed(true) { ProfileScreen(profileUi, {}, {}, {}) } }
    }

    @Test
    fun profilePageLight() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 4200))
        paparazzi.snapshot { Themed(false) { ProfileScreen(profileUi, {}, {}, {}) } }
    }

    /** The result card once the game has been read: rating, opening, the tactics, the unlocks. */
    @Test
    fun gameSummaryInsight() {
        paparazzi.snapshot { Themed(true) { GameContent(insightState(), NoActions, false, {}, {}, {}) } }
    }

    /** However much there is to say, what to do next stays in reach on a small phone. */
    @Test
    fun gameSummaryInsightSmallPhone() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.NEXUS_5)
        paparazzi.snapshot { Themed(false) { GameContent(insightState(), NoActions, false, {}, {}, {}) } }
    }

    /** The result and its rating are known at once; the rest follows as the engine reads the game. */
    @Test
    fun gameSummaryReading() {
        val state = reviewState(opera.size, Settings(difficulty = Difficulty.MASTER), showSummary = true, analysing = 0.45f)
        val known = insightState().insight!!.copy(opening = null, moments = emptyList(), unlocked = emptyList(), reading = true)
        paparazzi.snapshot { Themed(true) { GameContent(state.copy(insight = known), NoActions, false, {}, {}, {}) } }
    }

    private fun insightState(): GameUiState {
        val s = Settings(difficulty = Difficulty.MASTER)
        val g = game(*opera.toTypedArray())
        val insight = GameInsights.analyse(Position.START_FEN, g.history.map { it.move }, g.result, operaAnalysis)
        val ui = InsightPresenter.present(
            insight, Piece.WHITE, s.difficulty.label, sampleCompleted,
            GameOutcome(1153, 1184, listOf(Achievement.SACRIFICE, Achievement.BEAT_IM), studiedOpening = false),
            rating = 1184, provisional = false,
        )
        return reviewState(opera.size, s, showSummary = true).copy(insight = ui)
    }

    /** At a large system font size the header, player cards and coach line grow instead of clipping. */
    @Test
    fun gameReviewLargeFont() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(fontScale = 1.6f))
        val s = Settings(difficulty = Difficulty.MASTER, boardThemeId = "walnut")
        paparazzi.snapshot { Themed(false) { GameContent(reviewState(28, s, showSummary = false), NoActions, false, {}, {}, {}) } }
    }

    /** A practice game from a position with Black to move: the move list opens in Black's column. */
    @Test
    fun gamePracticeBlackBegan() {
        val g = ChessGame("8/8/8/8/5k2/7r/8/6K1 b - - 0 1").apply { listOf("Kf3", "Kf1", "Rh1#").forEach { playSan(it) } }
        val s = Settings(difficulty = Difficulty.MASTER)
        val state = gameState(g, s, whiteAtBottom = false).copy(practice = true, blackBegan = true, title = "Practice vs International Master")
        paparazzi.snapshot { Themed(true) { GameContent(state, NoActions, false, {}, {}, {}) } }
    }
}
