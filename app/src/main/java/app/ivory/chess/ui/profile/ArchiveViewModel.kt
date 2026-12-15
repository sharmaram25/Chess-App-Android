package app.ivory.chess.ui.profile

import app.ivory.chess.audio.playAll
import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ivory.chess.IvoryApplication
import app.ivory.chess.audio.Cue
import app.ivory.chess.audio.Feedback
import app.ivory.chess.audio.FeedbackPlayer
import app.ivory.chess.data.GameMode
import app.ivory.chess.domain.analysis.Eval
import app.ivory.chess.domain.analysis.GameAnalysis
import app.ivory.chess.domain.analysis.GameAnalyzer
import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.EndReason
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import app.ivory.chess.domain.insight.GameInsights
import app.ivory.chess.domain.profile.GameOutcome
import app.ivory.chess.domain.profile.GameRecord
import app.ivory.chess.ui.board.ArrowKind
import app.ivory.chess.ui.board.BoardArrow
import app.ivory.chess.ui.board.BoardPiece
import app.ivory.chess.ui.board.BoardState
import app.ivory.chess.ui.board.CaptureFx
import app.ivory.chess.ui.board.PieceTracker
import app.ivory.chess.ui.board.SquareBadge
import app.ivory.chess.ui.board.TurnEdge
import app.ivory.chess.ui.game.GameActions
import app.ivory.chess.ui.game.GameContent
import app.ivory.chess.ui.game.GameSummary
import app.ivory.chess.ui.game.GameUiState
import app.ivory.chess.ui.game.InsightPresenter
import app.ivory.chess.ui.game.InsightUi
import app.ivory.chess.ui.game.Outcome
import app.ivory.chess.ui.game.Phase
import app.ivory.chess.ui.game.PlayerInfo
import app.ivory.chess.ui.game.ReviewBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * A finished game from the archive, reopened for review: the same board, review, highlights and
 * result card as a game just played, but read-only.
 */
class ArchiveViewModel(application: Application) : AndroidViewModel(application), GameActions {
    private val app = application as IvoryApplication
    private val tracker = PieceTracker()
    private var record: GameRecord? = null
    private var game = ChessGame()
    private var pieces: List<BoardPiece> = emptyList()
    private var viewPly = 0
    private var whiteAtBottom = true
    private var analysis: GameAnalysis? = null
    private var partial: Map<Int, Eval> = emptyMap()
    private var insight: InsightUi? = null
    private var showSummary = false
    private var captureFx: CaptureFx? = null
    private var fxCounter = 0L

    private val _state = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()
    private val _feedback = MutableSharedFlow<Cue>(extraBufferCapacity = 16)
    val feedback: SharedFlow<Cue> = _feedback.asSharedFlow()

    fun open(id: Long) {
        if (record?.id == id) return
        val r = app.profile.profile.value.games.firstOrNull { it.id == id } ?: return
        record = r
        val g = ChessGame(r.startFen ?: Position.START_FEN)
        runCatching { r.uci.forEach { g.playUci(it) } }
        if (r.reason == EndReason.RESIGNATION.name && g.result == null) {
            val loser = when {
                r.vsBot -> if (r.outcome == 'W') r.playerColor xor 1 else r.playerColor
                r.outcome == 'W' -> Piece.BLACK
                else -> Piece.WHITE
            }
            g.resign(loser)
        }
        game = g
        pieces = tracker.fresh(game.board())
        viewPly = game.plyCount
        whiteAtBottom = r.playerColor != Piece.BLACK
        analyse(r)
        publish()
    }

    private fun analyse(r: GameRecord) {
        if (game.plyCount == 0) return
        val moves = game.history.map { it.move }
        val start = game.startFen
        val evals = ConcurrentHashMap<Int, Eval>()
        partial = evals
        val ticks = MutableStateFlow(0)
        viewModelScope.launch {
            val progress = launch { ticks.collect { if (it > 0) publish() } }
            val done = withContext(Dispatchers.Default) {
                runCatching { GameAnalyzer().analyze(start, moves) { ply, e -> evals[ply] = e; ticks.update { it + 1 } } }.getOrNull()
            }
            progress.cancel()
            analysis = done
            val read = withContext(Dispatchers.Default) { runCatching { GameInsights.analyse(start, moves, game.result, done) }.getOrNull() }
            if (read != null) {
                val profile = app.profile.profile.value
                insight = InsightPresenter.present(
                    read,
                    playerColor = if (r.vsBot) r.playerColor else null,
                    opponentName = r.difficulty?.label ?: "The computer",
                    completed = app.settings.settings.value.completedLessons,
                    outcome = r.ratingAfter?.let { after -> GameOutcome(after - (r.ratingDelta ?: 0), after, emptyList(), false) },
                    rating = r.ratingAfter,
                    provisional = profile.provisional,
                )
            }
            publish()
        }
    }

    // ---- actions

    override fun reviewPly(ply: Int) {
        val target = ply.coerceIn(0, game.plyCount)
        if (target == viewPly) return
        val history = game.history
        val hints = when (target) {
            viewPly + 1 -> PieceTracker.forwardHints(history[viewPly].move)
            viewPly - 1 -> PieceTracker.backwardHints(history[target].move)
            else -> emptyList()
        }
        captureFx = if (target == viewPly + 1 && history[viewPly].captured != Piece.NONE) {
            CaptureFx(++fxCounter, history[viewPly].move.to, history[viewPly].captured)
        } else {
            null
        }
        val sound = if (target == viewPly + 1) {
            val rec = history[viewPly]
            when {
                rec.givesCheck -> Feedback.CHECK
                rec.move.isPromotion -> Feedback.PROMOTE
                rec.move.isCastle -> Feedback.CASTLE
                rec.captured != Piece.NONE -> Feedback.CAPTURE
                else -> Feedback.MOVE
            }
        } else {
            Feedback.TICK
        }
        pieces = tracker.update(pieces, game.positionAt(target).boardCopy(), hints)
        viewPly = target
        _feedback.tryEmit(Cue(sound, haptic = sound == Feedback.TICK))
        publish()
    }

    override fun stepReview(delta: Int) = reviewPly(viewPly + delta)

    override fun openReview(ply: Int) {
        showSummary = false
        if (ply == viewPly) publish() else reviewPly(ply)
    }

    override fun exitReview() = reviewPly(game.plyCount)

    override fun flipBoard() {
        whiteAtBottom = !whiteAtBottom
        publish()
    }

    override fun showSummary() {
        showSummary = true
        publish()
    }

    override fun dismissSummary() {
        showSummary = false
        publish()
    }

    override fun pgn(): String {
        val r = record ?: return ""
        val date = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date(r.id))
        val bot = "Ivory ${r.difficulty?.label ?: ""}".trim()
        val (white, black) = when {
            !r.vsBot -> "White" to "Black"
            r.playerColor == Piece.WHITE -> "You" to bot
            else -> bot to "You"
        }
        return game.toPgn(white = white, black = black, event = if (r.vsBot) "Game vs computer" else "Pass & play", date = date)
    }

    // A finished game cannot be played on.
    override fun onSquareTap(square: Int) = Unit
    override fun onDragStart(square: Int) = Unit
    override fun onDrop(from: Int, to: Int?) = Unit
    override fun onDragHover(square: Int?) = Unit
    override fun onPromotionPick(type: Int) = Unit
    override fun onPromotionDismiss() = Unit
    override fun undo() = Unit
    override fun redo() = Unit
    override fun requestHint() = Unit
    override fun resign() = Unit
    override fun rematch() = Unit

    // ---- state

    private fun publish() {
        val r = record ?: return
        val shown = viewPly
        val position = game.positionAt(shown)
        val board = position.boardCopy()
        val history = game.history
        val a = analysis
        val bottomColor = if (whiteAtBottom) Piece.WHITE else Piece.BLACK
        fun name(color: Int) = when {
            !r.vsBot -> Piece.colorName(color)
            color == r.playerColor -> "You"
            else -> r.difficulty?.label ?: "The computer"
        }
        fun avatar(color: Int) = if (r.vsBot && color != r.playerColor) r.difficulty?.pieceType ?: Piece.KING else Piece.KING
        val review = ReviewBuilder.review(a, partial, game.plyCount, bottomColor) { c -> name(c) to avatar(c) }
        val moment = a?.let { ReviewBuilder.moment(it, shown, insight?.moments?.firstOrNull { m -> m.ply == shown }) }
        val judged = moment?.second
        val inCheck = position.inCheck()
        val mated = game.result?.reason == EndReason.CHECKMATE && shown == game.plyCount
        val captured = Array(2) { c -> history.take(shown).filter { it.color == c && it.captured != Piece.NONE }.map { it.captured } }
        var material = 0
        for (p in board) if (p != Piece.NONE && Piece.type(p) != Piece.KING) {
            material += if (Piece.color(p) == Piece.WHITE) Piece.points(Piece.type(p)) else -Piece.points(Piece.type(p))
        }
        fun player(color: Int) = PlayerInfo(
            name = name(color),
            detail = if (r.vsBot && color != r.playerColor) r.difficulty?.tagline.orEmpty() else Piece.colorName(color),
            color = color,
            captured = captured[color].sortedBy { Piece.points(Piece.type(it)) },
            advantage = (if (color == Piece.WHITE) material else -material).coerceAtLeast(0),
            isTurn = false,
            isThinking = false,
            isBot = r.vsBot && color != r.playerColor,
            inCheck = false,
            avatarType = avatar(color),
        )
        val result = game.result
        val outcome = when {
            result?.winner == null -> Outcome.DRAW
            !r.vsBot -> Outcome.NEUTRAL
            result.winner == r.playerColor -> Outcome.WIN
            else -> Outcome.LOSS
        }
        val summary = result?.let {
            GameSummary(
                title = when (outcome) { Outcome.WIN -> "Victory"; Outcome.LOSS -> "Defeat"; Outcome.DRAW -> "Draw"; Outcome.NEUTRAL -> "${Piece.colorName(it.winner ?: 0)} wins" },
                subtitle = it.reason.title,
                outcome = outcome,
                moves = (history.size + 1) / 2,
                captures = history.count { h -> h.captured != Piece.NONE },
                durationSeconds = 0,
                checks = history.count { h -> h.givesCheck },
            )
        }
        val date = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(r.id))
        _state.value = GameUiState(
            phase = Phase.FINISHED,
            mode = if (r.vsBot) GameMode.BOT else GameMode.PASS_AND_PLAY,
            difficulty = r.difficulty ?: app.settings.settings.value.difficulty,
            humanColor = if (r.vsBot) r.playerColor else null,
            settings = app.settings.settings.value,
            board = BoardState(
                pieces = pieces,
                lastMove = if (shown > 0) history[shown - 1].move.let { it.from to it.to } else null,
                checkSquare = if (inCheck) position.kingSquare(position.sideToMove) else null,
                movableColor = null,
                captureFx = captureFx,
                toppledKing = if (mated) game.kingSquare(game.sideToMove) else null,
                arrows = listOfNotNull(judged?.bestMove?.let { BoardArrow(it.from, it.to, ArrowKind.BEST) }),
                evalGauge = review.whiteWin.getOrNull(shown),
                badge = judged?.let { SquareBadge(it.move.to, it.quality) },
            ),
            whiteAtBottom = whiteAtBottom,
            turnEdge = TurnEdge.NONE,
            moves = history.map { it.san },
            viewPly = shown,
            livePly = game.plyCount,
            top = player(bottomColor xor 1),
            bottom = player(bottomColor),
            result = result,
            summary = summary,
            showSummary = showSummary && summary != null,
            title = when {
                !r.vsBot -> "Pass & Play"
                r.practice -> "Practice vs ${r.difficulty?.label ?: "the computer"}"
                else -> "vs ${r.difficulty?.label ?: "the computer"}"
            },
            subtitle = listOfNotNull(date, r.openingName).joinToString(" · "),
            review = review,
            moment = moment?.first,
            insight = insight,
            archived = true,
        )
    }
}

/** A finished game from the archive, on the same page a live game uses. */
@Composable
fun ArchiveScreen(
    vm: ArchiveViewModel,
    id: Long,
    feedback: FeedbackPlayer,
    onBack: () -> Unit,
    onNewGame: (GameMode) -> Unit,
    onSettings: () -> Unit,
    onOpenLesson: (String) -> Unit,
) {
    LaunchedEffect(id) { vm.open(id) }
    val state by vm.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    LaunchedEffect(vm) { feedback.playAll(vm.feedback, view) }
    GameContent(state, vm, false, onBack, onNewGame, onSettings, onOpenLesson)
}
