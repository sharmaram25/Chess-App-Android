package app.ivory.chess.ui.learn

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.ivory.chess.IvoryApplication
import app.ivory.chess.audio.Cue
import app.ivory.chess.audio.Feedback
import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.EndReason
import app.ivory.chess.domain.engine.Move
import app.ivory.chess.domain.engine.MoveRecord
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Square
import app.ivory.chess.domain.learn.Lesson
import app.ivory.chess.domain.learn.LessonLibrary
import app.ivory.chess.domain.learn.DailyPuzzle
import app.ivory.chess.domain.learn.LessonCategory
import app.ivory.chess.domain.learn.LessonStep
import app.ivory.chess.ui.board.BoardArrow
import app.ivory.chess.ui.board.BoardPiece
import app.ivory.chess.ui.board.BoardState
import app.ivory.chess.ui.board.CaptureFx
import app.ivory.chess.ui.board.PieceTracker
import app.ivory.chess.ui.board.PieceMotion
import app.ivory.chess.ui.board.PieceShake
import app.ivory.chess.ui.board.PromotionRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class PuzzleStatus { SOLVING, WRONG, CORRECT_SO_FAR, SOLVED }

@Immutable
data class LessonUiState(
    val lesson: Lesson? = null,
    val stepIndex: Int = 0,
    val board: BoardState = BoardState(),
    val whiteAtBottom: Boolean = true,
    val demoPly: Int = 0,
    val demoComment: String? = null,
    val autoplay: Boolean = false,
    val puzzleStatus: PuzzleStatus = PuzzleStatus.SOLVING,
    val message: String? = null,
    val showHint: Boolean = false,
    val stepDone: Boolean = false,
    val completed: Set<String> = emptySet(),
    /** Increments each time a lesson is finished, so the lesson page can close itself. */
    val finishedCount: Int = 0,
    /** A position on show that can be played out against the computer, or null. */
    val playable: String? = null,
) {
    val step: LessonStep? get() = lesson?.steps?.getOrNull(stepIndex)
    val stepCount: Int get() = lesson?.steps?.size ?: 0
    val isLastStep: Boolean get() = stepIndex == stepCount - 1
}

class LearnViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsStore = (application as IvoryApplication).settings
    private val profileStore = (application as IvoryApplication).profile
    private val tracker = PieceTracker()

    private var lesson: Lesson? = null
    private var stepIndex = 0
    private var game = ChessGame()
    private var shake: PieceShake? = null

    /** A move is being made by dropping a piece (so it lands at once). */
    private var dropping = false
    private var lastLanding = 0

    /** What was asked for when the lesson was opened ("id@step"). */
    private var opened: String? = null
    private var pieces: List<BoardPiece> = emptyList()
    private var selected: Int? = null
    private var promotion: PromotionRequest? = null
    private var captureFx: CaptureFx? = null
    private var fxCounter = 0L
    private var lastMove: Pair<Int, Int>? = null
    private var demoPly = 0
    private var autoplay = false
    private var puzzleIndex = 0
    private var puzzleStatus = PuzzleStatus.SOLVING
    private var message: String? = null
    private var showHint = false
    private var stepDone = false
    private var badSquare: Int? = null
    private var goodSquare: Int? = null
    private var busy = false
    private var stepWhiteAtBottom = true
    private var finishedCount = 0
    private var job: Job? = null

    private val _state = MutableStateFlow(LessonUiState(completed = settingsStore.settings.value.completedLessons))
    val state: StateFlow<LessonUiState> = _state.asStateFlow()

    private val _feedback = MutableSharedFlow<Cue>(extraBufferCapacity = 16)
    val feedback: SharedFlow<Cue> = _feedback.asSharedFlow()

    val catalog = LessonLibrary.byCategory()

    fun open(id: String, step: Int = 0) {
        val l = LessonLibrary.find(id) ?: return
        lesson = l
        opened = "$id@$step"
        pieces = emptyList()
        loadStep(step.coerceIn(0, l.steps.lastIndex))
    }

    /** Opens [id] at [step] unless that is already what is open (so a rotation keeps your place). */
    fun ensureOpen(id: String, step: Int) {
        if (lesson?.id != id || opened != "$id@$step") open(id, step)
    }

    /** The lesson page left the screen: a demonstration does not play on unseen. */
    fun pauseAutoplay() {
        if (!autoplay) return
        autoplay = false
        job?.cancel()
        publish()
    }

    fun nextStep() {
        val l = lesson ?: return
        if (stepIndex < l.steps.lastIndex) {
            loadStep(stepIndex + 1)
        } else {
            job?.cancel()
            autoplay = false
            if (stepDone) markProgress()
            finishedCount++
            // The page stays as it is while it slides away; opened again, the lesson starts afresh.
            opened = null
            publish()
        }
    }

    fun previousStep() {
        if (stepIndex > 0) loadStep(stepIndex - 1)
    }

    private fun loadStep(index: Int) {
        job?.cancel()
        val step = lesson?.steps?.getOrNull(index) ?: return
        stepIndex = index
        game = ChessGame(step.fen)
        pieces = if (pieces.isEmpty()) tracker.fresh(game.board()) else tracker.update(pieces, game.board())
        selected = null
        shake = null
        promotion = null
        captureFx = null
        lastMove = null
        demoPly = 0
        autoplay = false
        puzzleIndex = 0
        puzzleStatus = PuzzleStatus.SOLVING
        message = null
        showHint = false
        badSquare = null
        goodSquare = null
        busy = false
        stepDone = step is LessonStep.Explain
        stepWhiteAtBottom = step !is LessonStep.Puzzle || game.sideToMove == Piece.WHITE
        emit(Feedback.TICK)
        publish()
        if (step is LessonStep.Explore) {
            selected = Square.parse(step.focus)
            publish()
        }
    }

    // --------------------------------------------------------------------------------- board input

    fun onSquareTap(square: Int) {
        if (busy || promotion != null) return
        val color = movableColor() ?: return
        val sel = selected
        if (sel != null && sel != square && game.legalMovesFrom(sel).any { it.to == square }) {
            attempt(sel, square)
            return
        }
        val piece = game.pieceAt(square)
        selected = when {
            sel == square -> null
            piece != Piece.NONE && Piece.color(piece) == color -> square.also { emit(Feedback.SELECT) }
            else -> null
        }
        publish()
    }

    fun onDragStart(square: Int) {
        val color = movableColor() ?: return
        val piece = game.pieceAt(square)
        if (!busy && piece != Piece.NONE && Piece.color(piece) == color) {
            selected = square
            emit(Feedback.SELECT)
            publish()
        }
    }

    fun onDrop(from: Int, to: Int?) {
        if (busy || to == null || to == from) {
            publish()
            return
        }
        if (game.legalMovesFrom(from).any { it.to == to }) {
            // The piece is already on its square: its sound comes at once.
            dropping = true
            try {
                attempt(from, to)
            } finally {
                dropping = false
            }
        } else {
            shake = PieceShake(from, ++fxCounter)
            emit(Feedback.ILLEGAL)
            publish()
        }
    }

    fun onPromotionPick(type: Int) {
        val req = promotion ?: return
        promotion = null
        game.findMove(req.from, req.to, type)?.let { submit(it) } ?: publish()
    }

    fun onPromotionDismiss() {
        promotion = null
        selected = null
        publish()
    }

    private fun movableColor(): Int? = when (val step = lesson?.steps?.getOrNull(stepIndex)) {
        is LessonStep.Explore -> game.sideToMove
        is LessonStep.Puzzle -> if (puzzleStatus == PuzzleStatus.SOLVED || puzzleIndex >= step.solution.size) null else game.sideToMove
        else -> null
    }

    private fun attempt(from: Int, to: Int) {
        val candidates = game.legalMoves().filter { it.from == from && it.to == to }
        when {
            candidates.isEmpty() -> emit(Feedback.ILLEGAL)
            candidates.size > 1 -> {
                promotion = PromotionRequest(from, to, Piece.color(game.pieceAt(from)))
                publish()
            }
            else -> submit(candidates.first())
        }
    }

    private fun submit(move: Move) {
        when (val step = lesson?.steps?.getOrNull(stepIndex)) {
            is LessonStep.Explore -> exploreMove(step, move)
            is LessonStep.Puzzle -> puzzleMove(step, move)
            else -> Unit
        }
    }

    // --------------------------------------------------------------------------------- explore

    private fun exploreMove(step: LessonStep.Explore, move: Move) {
        apply(move)
        stepDone = true
        // Hand the turn straight back to the learner so they can keep moving the same piece.
        val fen = game.toFen().split(" ").toMutableList()
        fen[1] = if (fen[1] == "w") "b" else "w"
        fen[3] = "-"
        val next = runCatching { ChessGame(fen.joinToString(" ")) }.getOrNull()
        if (next != null && next.result == null && next.legalMovesFrom(move.to).isNotEmpty()) {
            game = next
            selected = move.to
        } else {
            message = "Position reset"
            job = viewModelScope.launch {
                delay(900)
                game = ChessGame(step.fen)
                pieces = tracker.update(pieces, game.board())
                lastMove = null
                message = null
                selected = Square.parse(step.focus)
                publish()
            }
        }
        publish()
    }

    fun resetExplore() {
        val step = lesson?.steps?.getOrNull(stepIndex) as? LessonStep.Explore ?: return
        game = ChessGame(step.fen)
        pieces = tracker.update(pieces, game.board())
        lastMove = null
        selected = Square.parse(step.focus)
        emit(Feedback.TICK)
        publish()
    }

    // --------------------------------------------------------------------------------- puzzle

    private fun puzzleMove(step: LessonStep.Puzzle, move: Move) {
        val expected = step.solution[puzzleIndex]
        val before = game.legalMoves()
        val san = app.ivory.chess.domain.engine.San.of(game.positionCopy(), move, before)
        val record = apply(move)
        val isFinalMove = puzzleIndex == step.solution.lastIndex
        val alternativeMate = expected.endsWith("#") && game.result?.reason == EndReason.CHECKMATE
        if (san == expected || alternativeMate) {
            goodSquare = move.to
            badSquare = null
            puzzleIndex++
            if (isFinalMove || alternativeMate) {
                solved(step)
            } else {
                puzzleStatus = PuzzleStatus.CORRECT_SO_FAR
                message = "Good. Keep going"
                busy = true
                publish()
                job = viewModelScope.launch {
                    delay(650)
                    goodSquare = null
                    val reply = game.findSan(step.solution[puzzleIndex])
                    if (reply != null) apply(reply, haptic = false)
                    puzzleIndex++
                    busy = false
                    message = "Your move"
                    publish()
                }
            }
        } else {
            puzzleStatus = PuzzleStatus.WRONG
            message = "Not quite. Try again"
            badSquare = move.to
            busy = true
            emit(Feedback.ILLEGAL)
            publish()
            job = viewModelScope.launch {
                delay(750)
                takeBack(record)
                badSquare = null
                busy = false
                puzzleStatus = PuzzleStatus.SOLVING
                publish()
            }
        }
    }

    private fun solved(step: LessonStep.Puzzle) {
        puzzleStatus = PuzzleStatus.SOLVED
        message = step.success
        stepDone = true
        selected = null
        // The chime follows the last piece down.
        emit(Feedback.SUCCESS, delayMs = lastLanding + 180)
        markProgress()
        noteDailyPuzzle()
        publish()
    }

    /** Solving the puzzle of the day marks the day (and keeps the streak going). */
    private fun noteDailyPuzzle() {
        val l = lesson ?: return
        val today = profileStore.today()
        if (!DailyPuzzle.isToday(l.id, stepIndex, today)) return
        settingsStore.update { it.copy(dailySolvedDay = today) }
        profileStore.update { app.ivory.chess.domain.profile.ProfileUpdate.touch(it, today) }
    }

    fun toggleHint() {
        showHint = !showHint
        emit(Feedback.TICK)
        publish()
    }

    /** Plays the remaining solution for the learner. */
    fun revealSolution() {
        val step = lesson?.steps?.getOrNull(stepIndex) as? LessonStep.Puzzle ?: return
        if (busy || puzzleStatus == PuzzleStatus.SOLVED) return
        busy = true
        selected = null
        promotion = null
        job = viewModelScope.launch {
            while (puzzleIndex < step.solution.size) {
                val move = game.findSan(step.solution[puzzleIndex]) ?: break
                apply(move, haptic = false)
                puzzleIndex++
                publish()
                delay(750)
            }
            busy = false
            puzzleStatus = PuzzleStatus.SOLVED
            message = step.success
            stepDone = true
            publish()
        }
    }

    fun retryPuzzle() {
        val step = lesson?.steps?.getOrNull(stepIndex) as? LessonStep.Puzzle ?: return
        job?.cancel()
        game = ChessGame(step.fen)
        pieces = tracker.update(pieces, game.board())
        lastMove = null
        puzzleIndex = 0
        puzzleStatus = PuzzleStatus.SOLVING
        message = null
        busy = false
        stepDone = false
        publish()
    }

    // --------------------------------------------------------------------------------- demo

    fun demoForward() {
        val step = lesson?.steps?.getOrNull(stepIndex) as? LessonStep.Demo ?: return
        if (demoPly >= step.moves.size) return
        val move = game.findSan(step.moves[demoPly].san) ?: return
        // Autoplay is watched, not touched.
        apply(move, haptic = !autoplay)
        demoPly++
        if (demoPly == step.moves.size) {
            stepDone = true
            autoplay = false
            markProgressIfLast()
        }
        publish()
    }

    fun demoBack() {
        val step = lesson?.steps?.getOrNull(stepIndex) as? LessonStep.Demo ?: return
        if (demoPly == 0) return
        autoplay = false
        job?.cancel()
        val record = game.undo() ?: return
        pieces = tracker.update(pieces, game.board(), PieceTracker.backwardHints(record.move))
        demoPly--
        lastMove = game.lastRecord?.let { it.move.from to it.move.to }
        captureFx = null
        emit(Feedback.MOVE)
        if (step.moves.isNotEmpty()) stepDone = demoPly == step.moves.size
        publish()
    }

    fun toggleAutoplay() {
        val step = lesson?.steps?.getOrNull(stepIndex) as? LessonStep.Demo ?: return
        autoplay = !autoplay
        if (autoplay && demoPly >= step.moves.size) {
            // Restart from the beginning.
            game = ChessGame(step.fen)
            pieces = tracker.update(pieces, game.board())
            demoPly = 0
            lastMove = null
        }
        publish()
        job?.cancel()
        if (autoplay) {
            job = viewModelScope.launch {
                delay(500)
                while (autoplay && demoPly < step.moves.size) {
                    demoForward()
                    val comment = step.moves.getOrNull(demoPly - 1)?.comment.orEmpty()
                    delay(if (comment.isBlank()) 900L else 1_000L + comment.length * 32L)
                }
                autoplay = false
                publish()
            }
        }
    }

    // --------------------------------------------------------------------------------- helpers

    private fun apply(move: Move, haptic: Boolean = true): MoveRecord {
        val landing = if (dropping) 0 else PieceMotion.landingMs(move.from, move.to, settingsStore.settings.value.piecePace.pace)
        lastLanding = landing
        shake = null
        val record = game.play(move)
        pieces = tracker.update(pieces, game.board(), PieceTracker.forwardHints(move))
        lastMove = move.from to move.to
        selected = null
        record.captureSquare?.let { captureFx = CaptureFx(++fxCounter, it, record.captured) }
        emit(
            when {
                record.givesCheck -> Feedback.CHECK
                move.isPromotion -> Feedback.PROMOTE
                move.isCastle -> Feedback.CASTLE
                record.captured != Piece.NONE -> Feedback.CAPTURE
                else -> Feedback.MOVE
            },
            haptic,
            landing,
        )
        return record
    }

    private fun takeBack(record: MoveRecord) {
        game.undo()
        pieces = tracker.update(pieces, game.board(), PieceTracker.backwardHints(record.move))
        lastMove = game.lastRecord?.let { it.move.from to it.move.to }
        captureFx = null
    }

    private fun markProgressIfLast() {
        val l = lesson ?: return
        if (stepIndex == l.steps.lastIndex) markProgress()
    }

    private fun markProgress() {
        val l = lesson ?: return
        if (stepIndex == l.steps.lastIndex) {
            val already = l.id in settingsStore.settings.value.completedLessons
            settingsStore.update { it.copy(completedLessons = it.completedLessons + l.id) }
            // Learning counts on the profile too: the streak, and lesson achievements.
            if (!already) profileStore.lessonFinished(settingsStore.settings.value.completedLessons)
        }
    }

    private fun emit(f: Feedback, haptic: Boolean = true, delayMs: Int = 0) {
        _feedback.tryEmit(Cue(f, haptic, delayMs))
    }

    private fun publish() {
        val step = lesson?.steps?.getOrNull(stepIndex)
        val sel = selected
        val targets = if (sel != null && movableColor() != null) game.legalMovesFrom(sel) else emptyList()
        val board = game.board()
        val inCheck = game.inCheck()
        val explain = step as? LessonStep.Explain
        val puzzle = step as? LessonStep.Puzzle
        val hintSquare = if (showHint && puzzle != null && puzzleIndex < puzzle.solution.size) {
            game.findSan(puzzle.solution[puzzleIndex])?.from
        } else {
            null
        }
        val demo = step as? LessonStep.Demo
        _state.value = LessonUiState(
            lesson = lesson,
            stepIndex = stepIndex,
            board = BoardState(
                pieces = pieces,
                lastMove = lastMove,
                checkSquare = if (inCheck) game.kingSquare(game.sideToMove) else null,
                selected = if (movableColor() != null) sel else null,
                quietTargets = targets.filter { board[it.to] == Piece.NONE }.map { it.to }.toSet(),
                captureTargets = targets.filter { board[it.to] != Piece.NONE }.map { it.to }.toSet(),
                movableColor = if (busy) null else movableColor(),
                promotion = promotion,
                captureFx = captureFx,
                shake = shake,
                toppledKing = if (game.result?.reason == EndReason.CHECKMATE) game.kingSquare(game.sideToMove) else null,
                arrows = explain?.arrows?.map { BoardArrow(Square.parse(it.substring(0, 2)), Square.parse(it.substring(2, 4))) }.orEmpty(),
                highlights = (explain?.highlights?.map { Square.parse(it) }.orEmpty() + listOfNotNull(hintSquare)).toSet(),
                goodSquare = goodSquare,
                badSquare = badSquare,
            ),
            whiteAtBottom = stepWhiteAtBottom,
            demoPly = demoPly,
            demoComment = demo?.moves?.getOrNull(demoPly - 1)?.comment?.takeIf { it.isNotBlank() },
            autoplay = autoplay,
            puzzleStatus = puzzleStatus,
            message = message,
            showHint = showHint,
            stepDone = stepDone,
            completed = settingsStore.settings.value.completedLessons,
            finishedCount = finishedCount,
            playable = playable(step),
        )
    }

    /**
     * The position to play from, if it makes a game: a study, a solved puzzle from its start, or
     * the end of a demonstration line. Rule lessons and finished games are not offered.
     */
    private fun playable(step: LessonStep?): String? {
        val l = lesson ?: return null
        if (l.category == LessonCategory.BASICS) return null
        val fen = when (step) {
            is LessonStep.Explain -> step.fen
            is LessonStep.Puzzle -> step.fen.takeIf { puzzleStatus == PuzzleStatus.SOLVED }
            is LessonStep.Demo -> game.toFen().takeIf { demoPly == step.moves.size && game.result == null }
            else -> null
        } ?: return null
        val g = runCatching { ChessGame(fen) }.getOrNull() ?: return null
        return fen.takeIf { g.result == null && g.legalMoves().isNotEmpty() }
    }
}
