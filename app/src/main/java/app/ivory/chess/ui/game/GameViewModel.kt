package app.ivory.chess.ui.game

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.ivory.chess.IvoryApplication
import app.ivory.chess.audio.Feedback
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
import app.ivory.chess.domain.engine.MoveRecord
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.ui.board.BoardArrow
import app.ivory.chess.ui.board.BoardPiece
import app.ivory.chess.ui.board.BoardState
import app.ivory.chess.ui.board.CaptureFx
import app.ivory.chess.ui.board.PieceTracker
import app.ivory.chess.ui.board.PromotionRequest
import app.ivory.chess.ui.board.TurnEdge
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
    val durationSeconds: Long,
    val checks: Int,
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
) {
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
    private var selected: Int? = null
    private var promotion: PromotionRequest? = null
    private var captureFx: CaptureFx? = null
    private var fxCounter = 0L
    private var viewPly: Int? = null
    private var whiteAtBottom = true
    private var showSummary = false
    private var summary: GameSummary? = null
    private var hintArrow: BoardArrow? = null
    private var hintLoading = false
    private var startedAtMs = 0L
    private var botThinking = false
    private var recorded = false
    private var introPending = false

    private var botJob: Job? = null
    private var hintJob: Job? = null
    private var summaryJob: Job? = null

    private val _state = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private val _feedback = MutableSharedFlow<Feedback>(extraBufferCapacity = 16)
    val feedback: SharedFlow<Feedback> = _feedback.asSharedFlow()

    private val settings: Settings get() = settingsStore.settings.value

    init {
        restore()
        publish()
        viewModelScope.launch { settingsStore.settings.collect { publish() } }
        if (isBotTurn()) startBot()
    }

    /** True once after a new game starts: the board cascades its pieces in. */
    fun consumeIntro(): Boolean = introPending.also { introPending = false }

    // ============================================================================================
    // Lifecycle
    // ============================================================================================

    fun startGame(config: GameConfig) {
        cancelJobs()
        mode = config.mode
        difficulty = config.difficulty
        tableMode = config.tableMode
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
        // Swap colours against the bot, like a real rematch.
        humanColor = humanColor?.xor(1)
        if (humanColor != null) whiteAtBottom = humanColor == Piece.WHITE
        beginFreshGame()
    }

    private fun beginFreshGame() {
        game = ChessGame()
        pieces = tracker.fresh(game.board())
        phase = Phase.PLAYING
        resetTransient()
        recorded = false
        introPending = true
        startedAtMs = System.currentTimeMillis()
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
            publish()
        }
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
        hintJob?.cancel()
        summaryJob?.cancel()
        botThinking = false
        hintLoading = false
    }

    // ============================================================================================
    // Board interaction
    // ============================================================================================

    override fun onSquareTap(square: Int) {
        if (promotion != null) return
        if (viewPly != null) {
            exitReview()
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
            attemptMove(from, to)
        } else {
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
        if (square != null) {
            hintArrow = null
            emit(Feedback.SELECT)
        }
        publish()
    }

    private fun legalTargets(from: Int): Set<Int> = game.legalMovesFrom(from).map { it.to }.toSet()

    private fun attemptMove(from: Int, to: Int) {
        val candidates = game.legalMoves().filter { it.from == from && it.to == to }
        when {
            candidates.isEmpty() -> {
                emit(Feedback.ILLEGAL)
                publish()
            }
            candidates.size > 1 -> {
                promotion = PromotionRequest(from, to, Piece.color(game.pieceAt(from)))
                publish()
            }
            else -> playMove(candidates.first())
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

    private fun playMove(move: Move) {
        val record = game.play(move)
        pieces = tracker.update(pieces, game.board(), PieceTracker.forwardHints(move))
        if (record.captured != Piece.NONE) {
            val square = if (move.isEnPassant) {
                if (record.color == Piece.WHITE) move.to - 8 else move.to + 8
            } else {
                move.to
            }
            captureFx = CaptureFx(++fxCounter, square, record.captured)
        }
        selected = null
        promotion = null
        hintArrow = null
        viewPly = null
        emit(feedbackFor(record))
        persist()
        if (game.result != null) {
            onGameOver()
            return
        }
        publish()
        if (isBotTurn()) startBot()
    }

    private fun feedbackFor(record: MoveRecord): Feedback = when {
        record.givesCheck -> Feedback.CHECK
        record.move.isPromotion -> Feedback.PROMOTE
        record.move.isCastle -> Feedback.CASTLE
        record.captured != Piece.NONE -> Feedback.CAPTURE
        else -> Feedback.MOVE
    }

    private fun startBot() {
        botJob?.cancel()
        val color = game.sideToMove
        val position = game.positionCopy()
        val history = game.history.map { it.move.uci() }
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
            playMove(decision.move)
        }
    }

    private fun onGameOver() {
        phase = Phase.FINISHED
        selected = null
        botThinking = false
        summary = buildSummary()
        recordResultOnce()
        emit(Feedback.GAME_END)
        persist()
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
        if (mode != GameMode.BOT || recorded) return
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
            summary = buildSummary()
            publish()
            return
        }
        phase = Phase.PLAYING
        publish()
        if (isBotTurn()) startBot()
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
        if (target == game.plyCount) {
            exitReview()
            return
        }
        showReviewBoard(target, current)
        emit(Feedback.TICK)
    }

    override fun exitReview() {
        val current = viewPly ?: return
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
        hintArrow = null
        captureFx = if (target == current + 1 && history[current].captured != Piece.NONE) {
            CaptureFx(++fxCounter, history[current].move.to, history[current].captured)
        } else {
            null
        }
        viewPly = if (target == game.plyCount) null else target
        publish()
    }

    /** Asks a strong search for the best move and shows it as an arrow for a few seconds. */
    override fun requestHint() {
        if (phase != Phase.PLAYING || movableColor() == null || hintLoading) return
        val position = game.positionCopy()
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
            toppledKing = if (mated) game.kingSquare(game.sideToMove) else null,
            arrows = listOfNotNull(hintArrow),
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
        val moveNumber = (live + 2) / 2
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
            title = if (mode == GameMode.BOT) "vs ${difficulty.label}" else "Pass & Play",
            subtitle = when {
                phase == Phase.FINISHED -> summary?.subtitle.orEmpty()
                reviewing -> "Reviewing move ${(shownPly + 1) / 2}"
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
            durationSeconds = if (startedAtMs > 0) (System.currentTimeMillis() - startedAtMs) / 1000 else 0,
            checks = history.count { it.givesCheck },
        )
    }

    private fun emit(f: Feedback) {
        _feedback.tryEmit(f)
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
            ),
        )
    }

    private fun restore() {
        val saved = gameStore.load() ?: return
        try {
            val g = ChessGame()
            saved.uciMoves.forEach { g.playUci(it) }
            if (saved.resigned >= 0) g.resign(saved.resigned)
            game = g
            pieces = tracker.fresh(game.board())
            mode = saved.mode
            difficulty = saved.difficulty
            humanColor = saved.humanColor.takeIf { it >= 0 }
            tableMode = saved.tableMode
            startedAtMs = saved.startedAt
            recorded = saved.recorded
            whiteAtBottom = saved.whiteAtBottom
            phase = if (game.result != null) Phase.FINISHED else Phase.PLAYING
            if (phase == Phase.FINISHED) summary = buildSummary()
        } catch (e: RuntimeException) {
            gameStore.clear()
            game = ChessGame()
            phase = Phase.NONE
        }
    }

    private companion object {
        const val BOT_MIN_DELAY_MS = 450L
    }
}
