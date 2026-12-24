package app.ivory.chess.ui.game

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.ivory.chess.IvoryApplication
import app.ivory.chess.audio.Cue
import app.ivory.chess.audio.Feedback
import app.ivory.chess.domain.analysis.Eval
import app.ivory.chess.domain.analysis.GameAnalysis
import app.ivory.chess.domain.analysis.GameAnalyzer
import app.ivory.chess.domain.analysis.MoveQuality
import app.ivory.chess.domain.analysis.MoveReview
import app.ivory.chess.domain.insight.GameInsight
import app.ivory.chess.domain.insight.GameInsights
import app.ivory.chess.domain.engine.Position
import app.ivory.chess.domain.learn.LessonLibrary
import app.ivory.chess.domain.profile.GameOutcome
import app.ivory.chess.domain.profile.GameRecord
import app.ivory.chess.domain.profile.ProfileUpdate
import app.ivory.chess.data.GameMode
import app.ivory.chess.data.SavedGame
import app.ivory.chess.data.Settings
import app.ivory.chess.data.SideChoice
import app.ivory.chess.domain.bot.ChessBot
import app.ivory.chess.domain.bot.Difficulty
import app.ivory.chess.domain.bot.SearchEngine
import app.ivory.chess.domain.bot.SearchLimits
import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.EndReason
import app.ivory.chess.domain.engine.GameResult
import app.ivory.chess.domain.engine.Move
import app.ivory.chess.domain.engine.MoveNumber
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.ui.board.ArrowKind
import app.ivory.chess.ui.board.BoardArrow
import app.ivory.chess.ui.board.BoardPiece
import app.ivory.chess.ui.board.BoardState
import app.ivory.chess.ui.board.CaptureFx
import app.ivory.chess.ui.board.PieceTracker
import app.ivory.chess.ui.board.PieceMotion
import app.ivory.chess.ui.board.PieceShake
import app.ivory.chess.ui.board.PromotionRequest
import app.ivory.chess.ui.board.SquareBadge
import app.ivory.chess.ui.board.TurnEdge
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.random.Random

enum class Phase { NONE, PLAYING, FINISHED }

enum class Outcome { WIN, LOSS, DRAW, NEUTRAL }

/** How a new game should be set up. */
data class GameConfig(
    val mode: GameMode,
    val difficulty: Difficulty,
    val side: SideChoice,
    val tableMode: Boolean,
    /** Where the game begins; anything but the standard start makes it a practice game. */
    val startFen: String = Position.START_FEN,
)

@Immutable
data class PlayerInfo(
    val name: String,
    val detail: String,
    val color: Int,
    /** Opponent pieces this player has captured, cheapest first. */
    val captured: List<Int>,
    val advantage: Int,
    val isTurn: Boolean,
    val isThinking: Boolean,
    val isBot: Boolean,
    val inCheck: Boolean,
    /** Piece type shown in the avatar (the bot's title piece, otherwise a king). */
    val avatarType: Int,
)

@Immutable
data class GameSummary(
    val title: String,
    val subtitle: String,
    val outcome: Outcome,
    val moves: Int,
    val captures: Int,
    /** Time at the board, or null when it is not known (an archived game, or one from an older version). */
    val durationSeconds: Long?,
    val checks: Int,
)

/** One side's report card from the game review. */
@Immutable
data class SideReview(
    val name: String,
    val color: Int,
    /** Avatar piece type, as on the player cards. */
    val avatarType: Int,
    val accuracy: Float,
    val best: Int,
    val inaccuracies: Int,
    val mistakes: Int,
    val blunders: Int,
)

/** The review of a finished game: filled in position by position while the engine works. */
@Immutable
data class ReviewUi(
    /** White's winning chances (0..1) after each ply, index 0 = the start; null while still being judged. */
    val whiteWin: List<Float?>,
    /** Quality of every move (index = ply - 1); empty until the review is complete. */
    val qualities: List<MoveQuality>,
    val progress: Float,
    val ready: Boolean,
    /** Report cards, bottom player first; empty until the review is complete. */
    val sides: List<SideReview>,
)

/** What the review says about the position on the board. */
@Immutable
data class ReviewMoment(
    val ply: Int,
    /** "12. Nf3" or "12… Nf3"; null at the starting position. */
    val moveLabel: String?,
    val color: Int,
    val quality: MoveQuality?,
    val evalText: String,
    /** White's winning chances, 0..1. */
    val whiteWin: Float,
    val bestSan: String?,
    /** A highlight of the game at this move ("Knight fork", "Missed back-rank mate"), if any. */
    val highlight: String? = null,
)

@Immutable
data class GameUiState(
    val phase: Phase = Phase.NONE,
    val mode: GameMode = GameMode.BOT,
    val difficulty: Difficulty = Difficulty.TACTICAL,
    val humanColor: Int? = null,
    val settings: Settings = Settings(),
    val board: BoardState = BoardState(),
    val whiteAtBottom: Boolean = true,
    val faceToFace: Boolean = false,
    val turnEdge: TurnEdge = TurnEdge.NONE,
    val moves: List<String> = emptyList(),
    /** Ply currently shown (0 = start). Equals [livePly] unless reviewing. */
    val viewPly: Int = 0,
    val livePly: Int = 0,
    val top: PlayerInfo? = null,
    val bottom: PlayerInfo? = null,
    val botThinking: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val canHint: Boolean = false,
    val hintLoading: Boolean = false,
    val result: GameResult? = null,
    val summary: GameSummary? = null,
    val showSummary: Boolean = false,
    val title: String = "",
    val subtitle: String = "",
    val review: ReviewUi? = null,
    val moment: ReviewMoment? = null,
    /** What the game showed about the player: opening, highlights, rating, achievements. */
    val insight: InsightUi? = null,
    /** Set for a game reopened from the archive (its record's id): reviewed, never played on. */
    val archiveId: Long? = null,
    /** Played out from a lesson position: neither rated nor recorded. */
    val practice: Boolean = false,
    /** The game began from a position with Black to move. */
    val blackBegan: Boolean = false,
) {
    val archived: Boolean get() = archiveId != null

    /** Whose turn it is in the live position. */
    val sideToMove: Int get() = if ((livePly % 2 == 1) != blackBegan) Piece.BLACK else Piece.WHITE
    val isReviewing: Boolean get() = viewPly != livePly
    val inProgress: Boolean get() = phase == Phase.PLAYING
}

/** Everything the game screen can ask for. Implemented by [GameViewModel]. */
interface GameActions {
    fun onSquareTap(square: Int)
    fun onDragStart(square: Int)
    fun onDrop(from: Int, to: Int?)
    fun onDragHover(square: Int?)
    fun onPromotionPick(type: Int)
    fun onPromotionDismiss()
    fun undo()
    fun redo()
    fun flipBoard()
    fun requestHint()
    fun reviewPly(ply: Int)
    /** Steps the shown position forwards or backwards through the game. */
    fun stepReview(delta: Int)
    /** Closes the result card and shows the game from [ply]. */
    fun openReview(ply: Int)
    fun exitReview()
    fun resign()
    fun dismissSummary()
    fun showSummary()
    fun rematch()
    fun pgn(): String
}

/**
 * Owns the game, the bot and all interaction rules. The UI renders [state] and forwards intents;
 * one-shot sound/haptic events arrive on [feedback]. The live game is written to disk after every
 * change, so it survives the app being closed.
 */
class GameViewModel(application: Application) : AndroidViewModel(application), GameActions {

    private val app = application as IvoryApplication
    private val settingsStore = app.settings
    private val gameStore = app.games
    private val bot = ChessBot()
    private val botMutex = Mutex()
    private val tracker = PieceTracker()

    private var game = ChessGame()
    private var pieces: List<BoardPiece> = tracker.fresh(game.board())
    private var phase = Phase.NONE
    private var mode = GameMode.BOT
    private var difficulty = Difficulty.TACTICAL
    private var humanColor: Int? = null
    private var tableMode = false
    private var startFen = Position.START_FEN

    /** Played out from a lesson position: no opening book, no rating, no record. */
    private val practice: Boolean get() = startFen != Position.START_FEN
    private var selected: Int? = null
    private var promotion: PromotionRequest? = null
    private var shake: PieceShake? = null
    private var flipJob: Job? = null

    /** When the last move's piece touched down, after it was played (ms). */
    private var lastLanding = 0
    private var captureFx: CaptureFx? = null
    private var fxCounter = 0L
    private var viewPly: Int? = null
    private var whiteAtBottom = true
    private var showSummary = false
    private var summary: GameSummary? = null
    private var hintArrow: BoardArrow? = null
    private var hintLoading = false
    private var startedAtMs = 0L
    private var clock = PlayClock()
    private var onScreen = false
    private var botThinking = false
    private var recorded = false
    private var introPending = false

    private var botJob: Job? = null
    private var hintJob: Job? = null
    private var summaryJob: Job? = null

    // Game review. [analysis] belongs to the game whose UCI moves are [analysisFor]; positions
    // judged so far by a running review land in [partialEvals].
    private val analyzer = GameAnalyzer()
    private var analysis: GameAnalysis? = null
    private var analysisFor: List<String>? = null
    private var partialEvals: Map<Int, Eval> = emptyMap()
    private var analysisJob: Job? = null

    // What the finished game showed, and what it did to the player's profile.
    private val profileStore = app.profile
    private var insight: InsightUi? = null
    private var insightFor: List<String>? = null

    /** What recording the finished game did to the profile, shown before the review is in. */
    private var recordedOutcome: GameOutcome? = null

    private val _state = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private val _feedback = MutableSharedFlow<Cue>(extraBufferCapacity = 16)
    val feedback: SharedFlow<Cue> = _feedback.asSharedFlow()

    private val settings: Settings get() = settingsStore.settings.value

    init {
        restore()
        publish()
        viewModelScope.launch { settingsStore.settings.collect { publish() } }
        if (isBotTurn()) startBot()
    }

    /** True once after a new game starts: the board cascades its pieces in. */
    fun consumeIntro(): Boolean = introPending.also { introPending = false }

    /** The game page came into view, or left it (another page, or the app in the background). */
    fun setOnScreen(visible: Boolean) {
        if (onScreen == visible) return
        onScreen = visible
        runClock()
        if (!visible) persist()
    }

    /** Time counts only while the game is being played and can be seen. */
    private fun runClock() {
        if (onScreen && phase == Phase.PLAYING) clock.start(now()) else clock.stop(now())
    }

    private fun now(): Long = SystemClock.elapsedRealtime()

    /** Called when the game page opens: a finished game restored from disk gets its review. */
    fun ensureReview() {
        if (phase == Phase.FINISHED) startAnalysis()
    }

    // ============================================================================================
    // Game review
    // ============================================================================================

    /** Reviews the finished game in the background, unless it is already reviewed (or being). */
    private fun startAnalysis() {
        if (game.plyCount == 0) return
        val uci = game.history.map { it.move.uci() }
        if (uci == analysisFor && (analysis != null || analysisJob?.isActive == true)) return
        analysisJob?.cancel()
        analysis = null
        analysisFor = uci
        val evals = ConcurrentHashMap<Int, Eval>()
        partialEvals = evals
        val moves = game.history.map { it.move }
        val startFen = game.startFen
        val judged = MutableStateFlow(0)
        analysisJob = viewModelScope.launch {
            // Conflated: however fast the workers report, the UI redraws at its own pace.
            val progress = launch { judged.collect { if (it > 0) publish() } }
            val result = try {
                analyzer.reviewOrNull(startFen, moves) { ply, eval ->
                    evals[ply] = eval
                    judged.update { it + 1 }
                }
            } finally {
                progress.cancel()
            }
            if (analysisFor == uci) {
                analysis = result
                if (result == null) analysisFor = null
                publish()
                readGame(uci, result)
            }
        }
    }

    /**
     * Adds the finished game to the player's record and profile (rating, archive, streak) the
     * moment it ends, so a quick rematch, a take-back or closing the app cannot lose it. Each game
     * counts once, with its first result; the review's findings follow in [readGame].
     */
    private fun recordFinishedGame() {
        val result = game.result ?: return
        recordResultOnce()
        if (game.plyCount == 0) return
        val human = humanColor
        val vsBot = mode == GameMode.BOT && human != null
        val record = GameRecord(
            id = gameId(),
            vsBot = vsBot,
            difficulty = if (vsBot) difficulty else null,
            playerColor = if (vsBot) human!! else -1,
            outcome = when {
                result.winner == null -> 'D'
                vsBot -> if (result.winner == human) 'W' else 'L'
                else -> if (result.winner == Piece.WHITE) 'W' else 'B'
            },
            reason = result.reason.name,
            uci = game.history.map { it.move.uci() },
            accuracy = null,
            opponentAccuracy = null,
            openingName = null,
            openingLessonId = null,
            startFen = startFen.takeIf { practice },
            practice = practice,
        )
        var outcome: GameOutcome? = null
        profileStore.update { p ->
            val (next, o) = ProfileUpdate.afterGame(
                p, record, UNREAD, settings.completedLessons, LessonLibrary.lessons.size,
                minPlayerWin = null, mistakes = null, now = System.currentTimeMillis(), day = profileStore.today(),
            )
            outcome = o
            next
        }
        // Taken back and finished with the very same move, the game has been read already.
        if (insightFor == record.uci) return
        recordedOutcome = outcome
        insight = present(UNREAD, outcome).copy(reading = true)
    }

    private fun gameId(): Long = startedAtMs.takeIf { it > 0 } ?: game.history.map { it.move.uci() }.hashCode().toLong()

    /** Reads the finished game: its opening, the tactics played, and what was missed or half-played. */
    private fun readGame(uci: List<String>, reviewed: GameAnalysis?) {
        val result = game.result ?: return
        if (phase != Phase.FINISHED || insightFor == uci) return
        insightFor = uci
        val moves = game.history.map { it.move }
        val startFen = game.startFen
        val id = gameId()
        val recorded = recordedOutcome
        viewModelScope.launch {
            val read = withContext(Dispatchers.Default) {
                runCatching { GameInsights.analyse(startFen, moves, result, reviewed) }.getOrNull()
            }
            val outcome = read?.let { profileStore.addReview(id, uci, it, reviewed) }
            // Another game may have begun meanwhile: this one is safely filed, but no longer on show.
            if (insightFor != uci) return@launch
            insight = if (read == null) {
                insight?.copy(reading = false)
            } else {
                // What the result unlocked, then what the review added.
                present(read, outcome?.copy(unlocked = (recorded?.unlocked.orEmpty() + outcome.unlocked).distinct()))
            }
            publish()
        }
    }

    private fun present(read: GameInsight, outcome: GameOutcome?): InsightUi {
        val profile = profileStore.profile.value
        val vsBot = mode == GameMode.BOT && humanColor != null
        return InsightPresenter.present(
            read,
            playerColor = if (vsBot) humanColor else null,
            opponentName = difficulty.label,
            completed = settings.completedLessons,
            outcome = outcome,
            rating = if (vsBot) outcome?.ratingAfter ?: profile.rating else null,
            provisional = profile.provisional,
        )
    }

    private fun stopAnalysis() {
        analysisJob?.cancel()
        analysisJob = null
    }

    private fun reviewUi(): ReviewUi? {
        if (phase != Phase.FINISHED || game.plyCount == 0 || analysisFor == null) return null
        val bottomColor = if (whiteAtBottom) Piece.WHITE else Piece.BLACK
        return ReviewBuilder.review(analysis, partialEvals, game.plyCount, bottomColor) { color ->
            val isBot = mode == GameMode.BOT && color != humanColor
            val name = when {
                mode == GameMode.PASS_AND_PLAY -> Piece.colorName(color)
                isBot -> difficulty.label
                else -> "You"
            }
            name to if (isBot) difficulty.pieceType else Piece.KING
        }
    }

    private fun momentAt(ply: Int): Pair<ReviewMoment, MoveReview?>? {
        val a = analysis ?: return null
        if (phase != Phase.FINISHED) return null
        return ReviewBuilder.moment(a, ply, insight?.moments?.firstOrNull { it.ply == ply })
    }

    // ============================================================================================
    // Lifecycle
    // ============================================================================================

    fun startGame(config: GameConfig) {
        cancelJobs()
        mode = config.mode
        difficulty = config.difficulty
        tableMode = config.tableMode
        startFen = config.startFen
        humanColor = if (config.mode == GameMode.BOT) {
            when (config.side) {
                SideChoice.WHITE -> Piece.WHITE
                SideChoice.BLACK -> Piece.BLACK
                SideChoice.RANDOM -> if (Random.nextBoolean()) Piece.WHITE else Piece.BLACK
            }
        } else {
            null
        }
        whiteAtBottom = humanColor != Piece.BLACK
        beginFreshGame()
    }

    override fun rematch() {
        cancelJobs()
        // Swap colours against the bot, like a real rematch; a practice position is replayed as it was.
        if (!practice) humanColor = humanColor?.xor(1)
        if (humanColor != null) whiteAtBottom = humanColor == Piece.WHITE
        beginFreshGame()
    }

    private fun beginFreshGame() {
        stopAnalysis()
        analysis = null
        analysisFor = null
        partialEvals = emptyMap()
        insight = null
        insightFor = null
        recordedOutcome = null
        game = runCatching { ChessGame(startFen) }.getOrElse {
            startFen = Position.START_FEN
            ChessGame()
        }
        pieces = tracker.fresh(game.board())
        phase = Phase.PLAYING
        resetTransient()
        recorded = false
        introPending = true
        startedAtMs = System.currentTimeMillis()
        clock = PlayClock()
        runClock()
        viewModelScope.launch(Dispatchers.Default) { botMutex.withLock { bot.newGame() } }
        emit(Feedback.START)
        persist()
        publish()
        if (isBotTurn()) startBot()
    }

    override fun resign() {
        if (phase != Phase.PLAYING) return
        cancelJobs()
        val loser = if (mode == GameMode.BOT) humanColor ?: game.sideToMove else game.sideToMove
        game.resign(loser)
        onGameOver()
    }

    override fun dismissSummary() {
        showSummary = false
        publish()
    }

    override fun showSummary() {
        if (summary != null) {
            showSummary = true
            startAnalysis()
            publish()
        }
    }

    override fun openReview(ply: Int) {
        showSummary = false
        startAnalysis()
        val current = viewPly ?: game.plyCount
        if (ply.coerceIn(0, game.plyCount) == current) publish() else reviewPly(ply)
    }

    override fun stepReview(delta: Int) {
        if (phase == Phase.NONE || promotion != null) return
        val current = viewPly ?: game.plyCount
        reviewPly((current + delta).coerceIn(0, game.plyCount))
    }

    override fun pgn(): String {
        val date = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date(startedAtMs.takeIf { it > 0 } ?: System.currentTimeMillis()))
        val botName = "Ivory ${difficulty.label}"
        val (white, black) = when {
            mode == GameMode.PASS_AND_PLAY -> "White" to "Black"
            humanColor == Piece.WHITE -> "You" to botName
            else -> botName to "You"
        }
        return game.toPgn(white = white, black = black, event = if (mode == GameMode.BOT) "Game vs computer" else "Pass & play", date = date)
    }

    private fun resetTransient() {
        selected = null
        shake = null
        promotion = null
        captureFx = null
        viewPly = null
        showSummary = false
        summary = null
        hintArrow = null
        hintLoading = false
        botThinking = false
    }

    private fun cancelJobs() {
        botJob?.cancel()
        summaryJob?.cancel()
        flipJob?.cancel()
        botThinking = false
        dropHint()
    }

    /** A hint speaks about one position only: once that is no longer on the board, so is the hint. */
    private fun dropHint() {
        hintJob?.cancel()
        hintJob = null
        hintLoading = false
        hintArrow = null
    }

    // ============================================================================================
    // Board interaction
    // ============================================================================================

    override fun onSquareTap(square: Int) {
        if (promotion != null) return
        if (viewPly != null) {
            // Mid-game, a tap on the board returns to the live position. A finished game is
            // being studied: a stray tap should not throw the reader to the end.
            if (phase != Phase.FINISHED) exitReview()
            return
        }
        val color = movableColor() ?: return
        val sel = selected
        if (sel != null && square != sel && legalTargets(sel).contains(square)) {
            attemptMove(sel, square)
            return
        }
        val piece = game.pieceAt(square)
        when {
            sel == square -> select(null)
            piece != Piece.NONE && Piece.color(piece) == color -> select(square)
            sel != null -> select(null)
        }
    }

    override fun onDragStart(square: Int) {
        if (viewPly != null || promotion != null) return
        val color = movableColor() ?: return
        val piece = game.pieceAt(square)
        if (piece != Piece.NONE && Piece.color(piece) == color && selected != square) select(square)
    }

    override fun onDrop(from: Int, to: Int?) {
        if (to == null || to == from) {
            publish()
            return
        }
        if (legalTargets(from).contains(to)) {
            attemptMove(from, to, dropped = true)
        } else {
            // Back to its square, with a shake of the head.
            shake = PieceShake(from, ++fxCounter)
            emit(Feedback.ILLEGAL)
            publish()
        }
    }

    override fun onDragHover(square: Int?) {
        val sel = selected ?: return
        if (square != null && legalTargets(sel).contains(square)) emit(Feedback.TICK)
    }

    override fun onPromotionPick(type: Int) {
        val req = promotion ?: return
        promotion = null
        val move = game.findMove(req.from, req.to, type) ?: run { publish(); return }
        playMove(move)
    }

    override fun onPromotionDismiss() {
        promotion = null
        selected = null
        publish()
    }

    private fun select(square: Int?) {
        selected = square
        shake = null
        if (square != null) {
            hintArrow = null
            // A piece with nowhere to go (pinned, or the king is in check) shakes its head.
            if (legalTargets(square).isEmpty()) shake = PieceShake(square, ++fxCounter)
            emit(Feedback.SELECT)
        }
        publish()
    }

    /** The player's piece pace: flights, and the moments their sounds land, scale with it. */
    private val pace: Float get() = settings.piecePace.pace

    /** When the piece moved from [from] to [to] touches down; at once if it was dropped there. */
    private fun landing(from: Int, to: Int, dropped: Boolean): Int =
        if (dropped) 0 else PieceMotion.landingMs(from, to, pace)

    private fun legalTargets(from: Int): Set<Int> = game.legalMovesFrom(from).map { it.to }.toSet()

    private fun attemptMove(from: Int, to: Int, dropped: Boolean = false) {
        val candidates = game.legalMoves().filter { it.from == from && it.to == to }
        when {
            candidates.isEmpty() -> {
                shake = PieceShake(from, ++fxCounter)
                emit(Feedback.ILLEGAL)
                publish()
            }
            candidates.size > 1 && app.settings.settings.value.autoQueen ->
                playMove(candidates.firstOrNull { it.promotion == Piece.QUEEN } ?: candidates.first(), dropped = dropped)
            candidates.size > 1 -> {
                promotion = PromotionRequest(from, to, Piece.color(game.pieceAt(from)))
                publish()
            }
            else -> playMove(candidates.first(), dropped = dropped)
        }
    }

    /** Which colour the user may move right now, or null. */
    private fun movableColor(): Int? = when {
        phase != Phase.PLAYING || viewPly != null || botThinking -> null
        mode == GameMode.BOT -> if (game.sideToMove == humanColor) humanColor else null
        else -> game.sideToMove
    }

    private fun isBotTurn() = phase == Phase.PLAYING && mode == GameMode.BOT &&
        game.result == null && game.sideToMove != humanColor

    // ============================================================================================
    // Moves
    // ============================================================================================

    /** Plays [move]. The bot's moves are heard, not felt: only the player's own hand vibrates. */
    private fun playMove(move: Move, byBot: Boolean = false, dropped: Boolean = false) {
        dropHint()
        val record = game.play(move)
        pieces = tracker.update(pieces, game.board(), PieceTracker.forwardHints(move))
        record.captureSquare?.let { captureFx = CaptureFx(++fxCounter, it, record.captured) }
        selected = null
        promotion = null
        viewPly = null
        shake = null
        // Heard (and felt) as the piece touches down, not as it sets off.
        lastLanding = landing(move.from, move.to, dropped)
        emit(feedbackFor(record), haptic = !byBot, delayMs = lastLanding)
        persist()
        if (game.result != null) {
            onGameOver()
            return
        }
        publish()
        if (isBotTurn()) startBot()
        turnTowardMover()
    }

    /** Pass & play with the board turning: once the piece is down, the next player's side comes round. */
    private fun turnTowardMover() {
        if (mode != GameMode.PASS_AND_PLAY || tableMode || !settings.autoFlip) return
        flipJob?.cancel()
        flipJob = viewModelScope.launch {
            delay(lastLanding + 380L)
            val bottom = game.sideToMove == Piece.WHITE
            if (phase == Phase.PLAYING && viewPly == null && whiteAtBottom != bottom) {
                whiteAtBottom = bottom
                persist()
                publish()
            }
        }
    }

    private fun startBot() {
        botJob?.cancel()
        val color = game.sideToMove
        val position = game.positionCopy()
        // The opening book only knows games from the standard start.
        val history = if (practice) null else game.history.map { it.move.uci() }
        val tier = difficulty
        val turnStarted = System.nanoTime()
        botThinking = true
        publish()
        botJob = viewModelScope.launch {
            val decision = withContext(Dispatchers.Default) {
                botMutex.withLock {
                    val job = coroutineContext[Job]
                    bot.chooseMove(position, tier, history) { job?.isActive == false }
                }
            }
            // A natural pause, so instant replies never feel jarring.
            val elapsedMs = (System.nanoTime() - turnStarted) / 1_000_000
            if (elapsedMs < BOT_MIN_DELAY_MS) delay(BOT_MIN_DELAY_MS - elapsedMs)
            botThinking = false
            if (phase != Phase.PLAYING || game.sideToMove != color || !game.isLegal(decision.move)) {
                publish()
                return@launch
            }
            playMove(decision.move, byBot = true)
        }
    }

    private fun onGameOver() {
        phase = Phase.FINISHED
        selected = null
        botThinking = false
        runClock()
        summary = buildSummary()
        recordFinishedGame()
        emit(Feedback.GAME_END, delayMs = lastLanding + 260)
        persist()
        startAnalysis()
        publish()
        summaryJob?.cancel()
        summaryJob = viewModelScope.launch {
            delay(if (game.result?.reason == EndReason.CHECKMATE) 1_250 else 650)
            showSummary = true
            publish()
        }
    }

    private fun recordResultOnce() {
        val result = game.result ?: return
        val human = humanColor ?: return
        if (mode != GameMode.BOT || recorded || practice) return
        recorded = true
        settingsStore.recordResult(difficulty, result.winner?.let { it == human })
    }

    // ============================================================================================
    // Undo / redo / review / hint / flip
    // ============================================================================================

    override fun undo() {
        if (!canUndo()) return
        cancelJobs()
        val human = humanColor
        do {
            val record = game.undo() ?: break
            pieces = tracker.update(pieces, game.board(), PieceTracker.backwardHints(record.move))
        } while (mode == GameMode.BOT && human != null && game.canUndo && game.sideToMove != human)
        afterHistoryJump()
    }

    override fun redo() {
        if (!game.canRedo || phase == Phase.NONE) return
        cancelJobs()
        game.redo()?.let { pieces = tracker.update(pieces, game.board(), PieceTracker.forwardHints(it.move)) }
        if (mode == GameMode.BOT && game.canRedo && game.sideToMove != humanColor && game.result == null) {
            game.redo()?.let { pieces = tracker.update(pieces, game.board(), PieceTracker.forwardHints(it.move)) }
        }
        afterHistoryJump()
    }

    private fun afterHistoryJump() {
        resetTransient()
        emit(Feedback.MOVE)
        persist()
        if (game.result != null) {
            phase = Phase.FINISHED
            runClock()
            summary = buildSummary()
            startAnalysis()
            publish()
            return
        }
        phase = Phase.PLAYING
        runClock()
        stopAnalysis()
        publish()
        if (isBotTurn()) startBot()
        lastLanding = 0
        turnTowardMover()
    }

    private fun canUndo(): Boolean {
        if (phase == Phase.NONE || !game.canUndo) return false
        if (mode == GameMode.BOT) {
            val human = humanColor ?: return false
            return game.history.any { it.color == human }
        }
        return true
    }

    override fun flipBoard() {
        whiteAtBottom = !whiteAtBottom
        emit(Feedback.TICK)
        persist()
        publish()
    }

    override fun reviewPly(ply: Int) {
        if (phase == Phase.NONE || promotion != null) return
        val target = ply.coerceIn(0, game.plyCount)
        val current = viewPly ?: game.plyCount
        if (target == current) return
        // Stepping forward one move sounds like the move itself; any other jump is a light tick.
        val step = if (target == current + 1) feedbackFor(game.history[current]) else Feedback.TICK
        val stepped = when (target) {
            current + 1 -> game.history[current].move
            current - 1 -> game.history[target].move
            else -> null
        }
        if (target == game.plyCount) {
            exitReview()
        } else {
            showReviewBoard(target, current)
        }
        emit(step, haptic = step == Feedback.TICK, delayMs = stepped?.let { landing(it.from, it.to, dropped = false) } ?: 0)
    }

    override fun exitReview() {
        val current = viewPly ?: run { publish(); return }
        showReviewBoard(game.plyCount, current)
        viewPly = null
        publish()
    }

    private fun showReviewBoard(target: Int, current: Int) {
        val history = game.history
        val board = game.positionAt(target).boardCopy()
        val hints = when (target) {
            current + 1 -> PieceTracker.forwardHints(history[current].move)
            current - 1 -> PieceTracker.backwardHints(history[target].move)
            else -> emptyList()
        }
        pieces = tracker.update(pieces, board, hints)
        selected = null
        dropHint()
        captureFx = history.getOrNull(current)?.takeIf { target == current + 1 }?.let { played ->
            played.captureSquare?.let { CaptureFx(++fxCounter, it, played.captured) }
        }
        viewPly = if (target == game.plyCount) null else target
        publish()
    }

    /** Asks a strong search for the best move and shows it as an arrow for a few seconds. */
    override fun requestHint() {
        if (phase != Phase.PLAYING || movableColor() == null || hintLoading) return
        val position = game.positionCopy()
        dropHint()
        hintLoading = true
        publish()
        hintJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                botMutex.withLock {
                    val job = coroutineContext[Job]
                    SearchEngine(ttBits = 16).search(
                        position,
                        SearchLimits(maxDepth = 64, timeLimitMs = 900, minDepth = 3),
                        isCancelled = { job?.isActive == false },
                    )
                }
            }
            hintLoading = false
            hintArrow = BoardArrow(result.move.from, result.move.to)
            emit(Feedback.TICK)
            publish()
            delay(3_500)
            hintArrow = null
            publish()
        }
    }

    // ============================================================================================
    // State publication
    // ============================================================================================

    private fun publish() {
        val s = settings
        val live = game.plyCount
        val shownPly = viewPly ?: live
        val reviewing = viewPly != null
        val history = game.history
        val shownPosition = if (reviewing) game.positionAt(shownPly) else null
        val shownBoard = shownPosition?.boardCopy() ?: game.board()
        val shownSide = shownPosition?.sideToMove ?: game.sideToMove
        val inCheck = shownPosition?.inCheck() ?: game.inCheck()
        val lastRecord = if (shownPly > 0) history[shownPly - 1] else null
        val result = game.result
        val mated = result?.reason == EndReason.CHECKMATE && !reviewing

        val sel = selected
        val targets = if (sel != null) game.legalMovesFrom(sel) else emptyList()
        val review = reviewUi()
        val moment = momentAt(shownPly)
        val judgedMove = moment?.second
        val board = BoardState(
            pieces = pieces,
            lastMove = lastRecord?.let { it.move.from to it.move.to },
            checkSquare = if (inCheck) shownBoard.indexOfFirst { it == Piece.of(shownSide, Piece.KING) } else null,
            selected = sel,
            quietTargets = targets.filter { shownBoard[it.to] == Piece.NONE }.map { it.to }.toSet(),
            captureTargets = targets.filter { shownBoard[it.to] != Piece.NONE }.map { it.to }.toSet(),
            movableColor = movableColor(),
            promotion = promotion,
            captureFx = captureFx,
            shake = shake,
            toppledKing = if (mated) game.kingSquare(game.sideToMove) else null,
            arrows = listOfNotNull(
                hintArrow,
                judgedMove?.bestMove?.let { BoardArrow(it.from, it.to, ArrowKind.BEST) },
            ),
            evalGauge = review?.whiteWin?.getOrNull(shownPly),
            badge = judgedMove?.let { SquareBadge(it.move.to, it.quality) },
        )

        val captured = Array(2) { color -> history.take(shownPly).filter { it.color == color && it.captured != Piece.NONE }.map { it.captured } }
        var material = 0
        for (p in shownBoard) if (p != Piece.NONE && Piece.type(p) != Piece.KING) {
            material += if (Piece.color(p) == Piece.WHITE) Piece.points(Piece.type(p)) else -Piece.points(Piece.type(p))
        }
        val bottomColor = if (whiteAtBottom) Piece.WHITE else Piece.BLACK
        fun player(color: Int): PlayerInfo {
            val isBot = mode == GameMode.BOT && color != humanColor
            val name = when {
                mode == GameMode.PASS_AND_PLAY -> Piece.colorName(color)
                isBot -> difficulty.label
                else -> "You"
            }
            val detail = when {
                isBot -> difficulty.tagline
                mode == GameMode.PASS_AND_PLAY -> if (color == Piece.WHITE) "Player one" else "Player two"
                else -> "Playing ${Piece.colorName(color).lowercase()}"
            }
            val adv = if (color == Piece.WHITE) material else -material
            return PlayerInfo(
                name = name,
                detail = detail,
                color = color,
                captured = captured[color].sortedWith(compareBy({ Piece.points(Piece.type(it)) }, { Piece.type(it) })),
                advantage = adv.coerceAtLeast(0),
                isTurn = phase == Phase.PLAYING && shownSide == color && !reviewing,
                isThinking = botThinking && isBot && game.sideToMove == color,
                isBot = isBot,
                inCheck = inCheck && shownSide == color && phase == Phase.PLAYING,
                avatarType = if (isBot) difficulty.pieceType else Piece.KING,
            )
        }
        val turnEdge = when {
            phase != Phase.PLAYING || reviewing -> TurnEdge.NONE
            game.sideToMove == bottomColor -> TurnEdge.BOTTOM
            else -> TurnEdge.TOP
        }
        val moveNumber = MoveNumber.of(live + 1, game.sideToMove)
        val shownNumber = lastRecord?.let { MoveNumber.of(shownPly, it.color) } ?: 0
        _state.value = GameUiState(
            phase = phase,
            mode = mode,
            difficulty = difficulty,
            humanColor = humanColor,
            settings = s,
            board = board,
            whiteAtBottom = whiteAtBottom,
            faceToFace = mode == GameMode.PASS_AND_PLAY && tableMode,
            turnEdge = turnEdge,
            moves = history.map { it.san },
            viewPly = shownPly,
            livePly = live,
            top = player(bottomColor xor 1),
            bottom = player(bottomColor),
            botThinking = botThinking,
            canUndo = canUndo(),
            canRedo = game.canRedo && phase != Phase.NONE,
            canHint = phase == Phase.PLAYING && movableColor() != null && !reviewing,
            hintLoading = hintLoading,
            result = result,
            summary = summary,
            showSummary = showSummary && summary != null,
            title = when {
                mode != GameMode.BOT -> "Pass & Play"
                practice -> "Practice vs ${difficulty.label}"
                else -> "vs ${difficulty.label}"
            },
            review = review,
            moment = moment?.first,
            insight = insight.takeIf { phase == Phase.FINISHED },
            practice = practice,
            blackBegan = (history.firstOrNull()?.color ?: game.sideToMove) == Piece.BLACK,
            subtitle = when {
                phase == Phase.FINISHED && reviewing -> "Game review · move $shownNumber"
                phase == Phase.FINISHED -> summary?.subtitle.orEmpty()
                reviewing -> "Reviewing move $shownNumber"
                mode == GameMode.BOT -> "You play ${Piece.colorName(humanColor ?: 0).lowercase()} · move $moveNumber"
                else -> "Move $moveNumber"
            },
        )
    }

    private fun buildSummary(): GameSummary {
        val result = game.result ?: return GameSummary("", "", Outcome.NEUTRAL, 0, 0, 0, 0)
        val history = game.history
        val human = humanColor
        val outcome = when {
            result.winner == null -> Outcome.DRAW
            mode != GameMode.BOT || human == null -> Outcome.NEUTRAL
            result.winner == human -> Outcome.WIN
            else -> Outcome.LOSS
        }
        val title = when {
            result.winner == null -> "Draw"
            outcome == Outcome.WIN -> "Victory"
            outcome == Outcome.LOSS -> "Defeat"
            result.reason == EndReason.CHECKMATE -> "Checkmate"
            else -> "${Piece.colorName(result.winner)} wins"
        }
        val subtitle = when (result.reason) {
            EndReason.CHECKMATE -> "${Piece.colorName(result.winner ?: 0)} wins by checkmate"
            EndReason.RESIGNATION -> "${Piece.colorName(result.winner?.xor(1) ?: 0)} resigned"
            EndReason.STALEMATE -> "Stalemate: no legal moves"
            EndReason.INSUFFICIENT_MATERIAL -> "Draw by insufficient material"
            EndReason.THREEFOLD_REPETITION -> "Draw by threefold repetition"
            EndReason.FIFTY_MOVE_RULE -> "Draw by the fifty-move rule"
        }
        return GameSummary(
            title = title,
            subtitle = subtitle,
            outcome = outcome,
            moves = (history.size + 1) / 2,
            captures = history.count { it.captured != Piece.NONE },
            durationSeconds = clock.played(now())?.let { it / 1000 },
            checks = history.count { it.givesCheck },
        )
    }

    private fun emit(f: Feedback, haptic: Boolean = true, delayMs: Int = 0) {
        _feedback.tryEmit(Cue(f, haptic, delayMs))
    }

    // ============================================================================================
    // Persistence
    // ============================================================================================

    private fun persist() {
        if (phase == Phase.NONE) return
        gameStore.save(
            SavedGame(
                mode = mode,
                difficulty = difficulty,
                humanColor = humanColor ?: -1,
                tableMode = tableMode,
                uciMoves = game.history.map { it.move.uci() },
                resigned = if (game.result?.reason == EndReason.RESIGNATION) game.result?.winner?.xor(1) ?: -1 else -1,
                startedAt = startedAtMs,
                recorded = recorded,
                whiteAtBottom = whiteAtBottom,
                startFen = startFen.takeIf { practice },
                playedMs = clock.played(now()),
            ),
        )
    }

    private fun restore() {
        val saved = gameStore.load() ?: return
        try {
            val g = ChessGame(saved.startFen ?: Position.START_FEN)
            for (uci in saved.uciMoves) {
                // Keep everything up to a move that cannot be read, rather than losing the game.
                g.play(g.findUci(uci) ?: break)
            }
            if (saved.resigned >= 0) g.resign(saved.resigned)
            game = g
            clock = PlayClock(saved.playedMs)
            pieces = tracker.fresh(game.board())
            mode = saved.mode
            difficulty = saved.difficulty
            humanColor = saved.humanColor.takeIf { it >= 0 }
            tableMode = saved.tableMode
            startedAtMs = saved.startedAt
            recorded = saved.recorded
            whiteAtBottom = saved.whiteAtBottom
            startFen = saved.startFen ?: Position.START_FEN
            phase = if (game.result != null) Phase.FINISHED else Phase.PLAYING
            if (phase == Phase.FINISHED) {
                summary = buildSummary()
                recordFinishedGame()
                persist()
            }
        } catch (e: RuntimeException) {
            gameStore.clear()
            game = ChessGame()
            phase = Phase.NONE
        }
    }

    private companion object {
        const val BOT_MIN_DELAY_MS = 450L

        /** A game nobody has read yet. */
        val UNREAD = GameInsight(opening = null, moments = emptyList())
    }
}
