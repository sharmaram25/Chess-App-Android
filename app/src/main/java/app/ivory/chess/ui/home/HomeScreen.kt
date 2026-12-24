package app.ivory.chess.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ivory.chess.data.Settings
import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import app.ivory.chess.domain.learn.DailyPuzzle
import app.ivory.chess.domain.learn.LessonCategory
import app.ivory.chess.domain.learn.PuzzleRef
import app.ivory.chess.domain.learn.LessonLibrary
import app.ivory.chess.domain.learn.LessonStep
import app.ivory.chess.ui.board.BoardPiece
import app.ivory.chess.ui.board.BoardState
import app.ivory.chess.ui.board.ChessBoard
import app.ivory.chess.ui.board.PieceGlyph
import app.ivory.chess.ui.board.PieceTracker
import app.ivory.chess.ui.components.IconAction
import app.ivory.chess.ui.components.IvoryBackground
import app.ivory.chess.ui.components.IvoryCard
import app.ivory.chess.ui.components.IvoryIcons
import app.ivory.chess.ui.components.MiniBoard
import app.ivory.chess.ui.components.ProgressRing
import app.ivory.chess.ui.components.entrance
import app.ivory.chess.ui.components.pressable
import app.ivory.chess.ui.game.GameUiState
import app.ivory.chess.ui.game.Phase
import app.ivory.chess.ui.profile.ProfileUi
import app.ivory.chess.ui.profile.Sparkline
import app.ivory.chess.ui.theme.BoardThemes
import app.ivory.chess.ui.tour.LocalTour
import app.ivory.chess.ui.tour.Tours
import app.ivory.chess.ui.tour.tourTarget
import app.ivory.chess.ui.theme.Ivory
import app.ivory.chess.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableLongStateOf
import androidx.lifecycle.compose.LifecycleStartEffect
import java.time.LocalDate
import java.util.Calendar

@Composable
fun HomeScreen(
    settings: Settings,
    game: GameUiState,
    lessonsDone: Int,
    lessonsTotal: Int,
    onContinue: () -> Unit,
    onPlayBot: () -> Unit,
    onPassAndPlay: () -> Unit,
    onLearn: () -> Unit,
    /** Opens the classic game on show (its lesson id). */
    onClassic: (String) -> Unit,
    onSettings: () -> Unit,
    /** Title of the next unfinished lesson, shown on the Learn card. */
    nextLesson: String? = null,
    profile: ProfileUi? = null,
    onProfile: () -> Unit = {},
    /** Opens the puzzle of the day: its lesson and step. */
    onPuzzle: (String, Int) -> Unit = { _, _ -> },
) {
    val colors = Ivory.colors
    val tour = LocalTour.current
    // The welcome tour plays once, after the cards have settled.
    LaunchedEffect(tour) {
        if (tour == null) return@LaunchedEffect
        delay(900)
        tour.offer(Tours.HOME)
    }
    IvoryBackground {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 18.dp)) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    app.ivory.chess.ui.brand.IvoryWordmark()
                    Spacer(Modifier.weight(1f))
                    IconAction(IvoryIcons.Gear, "Settings", onClick = onSettings, modifier = Modifier.tourTarget("home.settings"))
                }
                Spacer(Modifier.height(14.dp))
                Text(greeting(), style = MaterialTheme.typography.displaySmall, color = colors.textPrimary, modifier = Modifier.entrance(0))
                Spacer(Modifier.height(4.dp))
                Text(
                    if (game.inProgress) "Your game is waiting." else "What would you like to play?",
                    style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary,
                    modifier = Modifier.entrance(0),
                )
                Spacer(Modifier.height(20.dp))
                var index = 1
                if (profile != null) {
                    ProfileCard(profile, Modifier.entrance(index++).tourTarget("home.profile"), onProfile)
                    Spacer(Modifier.height(12.dp))
                }
                if (game.inProgress) {
                    ContinueCard(game, settings, Modifier.entrance(index++).tourTarget("home.continue"), onContinue)
                    Spacer(Modifier.height(12.dp))
                } else if (game.phase == Phase.FINISHED && game.summary != null && game.livePly > 0) {
                    LastGameCard(game, settings, Modifier.entrance(index++).tourTarget("home.continue"), onContinue)
                    Spacer(Modifier.height(12.dp))
                }
                PlayCard(settings, Modifier.entrance(index++).tourTarget("home.play"), onPlayBot)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FriendCard(Modifier.weight(1f).entrance(index++).tourTarget("home.friend"), onPassAndPlay)
                    LearnCard(lessonsDone, lessonsTotal, nextLesson, Modifier.weight(1f).entrance(index++).tourTarget("home.learn"), onLearn)
                }
                Spacer(Modifier.height(12.dp))
                // Left open overnight, the page shows the new day's puzzle when it is next seen.
                var today by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
                LifecycleStartEffect(Unit) {
                    today = LocalDate.now().toEpochDay()
                    onStopOrDispose { }
                }
                DailyPuzzle.forDay(today)?.let { puzzle ->
                    PuzzleCard(puzzle, solved = settings.dailySolvedDay == today, settings, Modifier.entrance(index++).tourTarget("home.puzzle")) {
                        onPuzzle(puzzle.lessonId, puzzle.step)
                    }
                    Spacer(Modifier.height(12.dp))
                }
                ClassicCard(settings, Modifier.entrance(index).tourTarget("home.classic"), onClassic)
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

/** Today's puzzle, from the lessons: the position as the solver will see it. */
@Composable
private fun PuzzleCard(puzzle: PuzzleRef, solved: Boolean, settings: Settings, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    IvoryCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val board = remember(puzzle.fen) { runCatching { Position.fromFen(puzzle.fen).boardCopy() }.getOrElse { IntArray(64) } }
            MiniBoard(
                board, BoardThemes.byId(settings.boardThemeId),
                Modifier.size(84.dp).shadow(6.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)),
                whiteAtBottom = puzzle.whiteToMove,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Puzzle of the day", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp), color = colors.accent)
                Spacer(Modifier.height(2.dp))
                Text(puzzle.lessonTitle, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${puzzle.category.title} · ${puzzle.level.label}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                if (solved) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(IvoryIcons.Check, null, tint = colors.success, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Solved today. A new one tomorrow", style = MaterialTheme.typography.labelMedium, color = colors.success)
                    }
                } else {
                    Text(if (puzzle.whiteToMove) "White to move" else "Black to move", style = MaterialTheme.typography.labelMedium, color = colors.textTertiary)
                }
            }
            ArrowBubble(filled = !solved)
        }
    }
}

/** Rating, title, streak and the recent trend: the way into the profile. */
@Composable
private fun ProfileCard(profile: ProfileUi, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    IvoryCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "IVORY RATING",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp), color = colors.accent,
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "${profile.rating}${if (profile.provisional) "?" else ""}",
                        style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        profile.title,
                        style = MaterialTheme.typography.titleSmall, color = colors.textSecondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
                Text(
                    buildString {
                        append(if (profile.ratedGames == 0) "Play the computer to set it" else "${profile.ratedGames} rated games")
                        if (profile.streak > 1) append("  ·  ${profile.streak}-day streak")
                        else if (profile.earnedCount > 0) append("  ·  ${profile.earnedCount} achievements")
                    },
                    style = MaterialTheme.typography.bodySmall, color = colors.textTertiary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (profile.history.size >= 2) {
                Sparkline(profile.history.takeLast(20), Modifier.width(84.dp).height(40.dp))
                Spacer(Modifier.width(12.dp))
            }
            ArrowBubble(filled = false)
        }
    }
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

@Composable
private fun ContinueCard(game: GameUiState, settings: Settings, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    val board = remember(game.board.pieces) { IntArray(64).also { b -> game.board.pieces.forEach { b[it.square] = it.piece } } }
    IvoryCard(modifier.fillMaxWidth(), onClick = onClick, highlighted = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiniBoard(
                board, BoardThemes.byId(settings.boardThemeId),
                Modifier.size(76.dp).shadow(6.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)),
                whiteAtBottom = game.whiteAtBottom,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Continue", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp), color = colors.accent)
                Spacer(Modifier.height(2.dp))
                Text(game.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(game.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            ArrowBubble(filled = true)
        }
    }
}

/** The finished game, waiting to be studied: result, accuracy once known, and the way in. */
@Composable
private fun LastGameCard(game: GameUiState, settings: Settings, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    val summary = game.summary ?: return
    val board = remember(game.board.pieces) { IntArray(64).also { b -> game.board.pieces.forEach { b[it.square] = it.piece } } }
    fun pct(v: Float) = String.format(java.util.Locale.US, "%.1f", v)
    val sides = game.review?.sides.orEmpty()
    val line = when {
        sides.isEmpty() -> summary.subtitle
        // The number first: on a narrow screen the opponent's title is what may be cut short.
        game.humanColor != null -> listOfNotNull(
            sides.firstOrNull { it.color == game.humanColor }?.let { "Accuracy ${pct(it.accuracy)}" }, game.title,
        ).joinToString(" · ")
        else -> sides.sortedBy { it.color }.joinToString("  ·  ") { "${it.name} ${pct(it.accuracy)}" }
    }
    IvoryCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiniBoard(
                board, BoardThemes.byId(settings.boardThemeId),
                Modifier.size(76.dp).shadow(6.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)),
                whiteAtBottom = game.whiteAtBottom,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Review your last game", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp), color = colors.accent)
                Spacer(Modifier.height(2.dp))
                Text(summary.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(line, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            ArrowBubble(filled = false)
        }
    }
}

@Composable
private fun PlayCard(settings: Settings, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    val record = settings.totalRecord
    val glow = rememberInfiniteTransition(label = "playGlow")
    val pulse by glow.animateFloat(0.75f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 176.dp)
            .shadow(22.dp, RoundedCornerShape(26.dp), ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(RoundedCornerShape(26.dp))
            .background(
                if (colors.isDark) Brush.linearGradient(listOf(Color(0xFF2A2419), Color(0xFF15171C)))
                else Brush.linearGradient(listOf(Color(0xFFFFF5E4), Color(0xFFEADCC4))),
            )
            .border(1.dp, Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.5f), colors.accent.copy(alpha = 0.05f))), RoundedCornerShape(26.dp))
            .pressable(pressedScale = 0.975f, onClick = onClick),
    ) {
        // The title piece, lit from below.
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .height(176.dp)
                .width(160.dp)
                .drawBehind {
                    drawCircle(
                        Brush.radialGradient(listOf(colors.accent.copy(alpha = 0.42f * pulse), Color.Transparent)),
                        radius = size.minDimension * 0.62f,
                        center = Offset(size.width * 0.5f, size.height * 0.62f),
                    )
                },
        ) {
            PieceGlyph(
                Piece.of(Piece.WHITE, settings.difficulty.pieceType),
                Modifier
                    .fillMaxSize()
                    .padding(top = 10.dp, bottom = 14.dp, start = 18.dp, end = 18.dp)
                    .graphicsLayer { translationY = -4.dp.toPx() * pulse },
                shadow = true,
            )
        }
        Column(Modifier.align(Alignment.CenterStart).padding(start = 22.dp, end = 150.dp, top = 18.dp, bottom = 18.dp)) {
            Text("Play the computer", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(settings.difficulty.label, style = MaterialTheme.typography.titleSmall, color = colors.accent)
            Text(
                if (record.games == 0) "Five titles, Novice to Grandmaster" else "Record $record",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.accent)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("New game", style = MaterialTheme.typography.labelLarge, color = colors.onAccent)
                Spacer(Modifier.width(6.dp))
                Icon(IvoryIcons.ArrowRight, null, tint = colors.onAccent, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun FriendCard(modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    IvoryCard(modifier.heightIn(min = 176.dp).fillMaxHeight(), onClick = onClick) {
        Row(Modifier.fillMaxWidth().weight(1f).heightIn(min = 72.dp)) {
            PieceGlyph(Piece.of(Piece.WHITE, Piece.KING), Modifier.weight(1f).fillMaxHeight(), shadow = true)
            PieceGlyph(Piece.of(Piece.BLACK, Piece.KING), Modifier.weight(1f).fillMaxHeight(), shadow = true)
        }
        Spacer(Modifier.height(8.dp))
        Text("Pass & Play", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Text("Two players, one device", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LearnCard(done: Int, total: Int, next: String?, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    IvoryCard(modifier.heightIn(min = 176.dp).fillMaxHeight(), onClick = onClick) {
        Box(Modifier.fillMaxWidth().weight(1f).heightIn(min = 74.dp), contentAlignment = Alignment.Center) {
            ProgressRing(done, total, size = 74.dp)
        }
        Spacer(Modifier.height(8.dp))
        Text("Learn", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Text(next?.let { "Next: $it" } ?: "Openings, tactics, mates", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A famous game for the home page: where to open it, what to call it, and its moves. */
private class Classic(val lessonId: String, val title: String, val byline: String, val moves: List<String>)

/** Every game in the Immortal games track that starts from the opening position. */
private val CLASSICS: List<Classic> by lazy {
    LessonLibrary.lessons.filter { it.category == LessonCategory.CLASSICS }.mapNotNull { lesson ->
        val demo = lesson.steps.firstOrNull { it is LessonStep.Demo && it.fen == Position.START_FEN } as? LessonStep.Demo
        demo?.let { Classic(lesson.id, lesson.title, lesson.summary, it.moves.map { m -> m.san }) }
    }
}

/**
 * A small live board replaying the great games, one after another with real piece animation,
 * starting from a different game each day. Tapping opens the game on show, with its notes.
 */
@Composable
private fun ClassicCard(settings: Settings, modifier: Modifier, onClick: (String) -> Unit) {
    val colors = Ivory.colors
    val motion = LocalMotionEnabled.current
    val classics = CLASSICS
    val tracker = remember { PieceTracker() }
    var index by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % classics.size.coerceAtLeast(1)) }
    var board by remember { mutableStateOf(BoardState(pieces = tracker.fresh(ChessGame().board()))) }
    var moveLabel by remember { mutableStateOf("") }
    LaunchedEffect(motion) {
        if (!motion || classics.isEmpty()) return@LaunchedEffect
        while (true) {
            val classic = classics[index]
            val game = ChessGame()
            var pieces: List<BoardPiece> = tracker.update(board.pieces, game.board())
            board = BoardState(pieces = pieces)
            moveLabel = ""
            delay(1_600)
            // Long games move a little quicker, so each one fits a visit to the page.
            val pace = if (classic.moves.size > 60) 950L else 1_350L
            for ((i, san) in classic.moves.withIndex()) {
                val record = runCatching { game.playSan(san) }.getOrNull() ?: break
                pieces = tracker.update(pieces, game.board(), PieceTracker.forwardHints(record.move))
                board = BoardState(
                    pieces = pieces,
                    lastMove = record.move.from to record.move.to,
                    checkSquare = if (game.inCheck()) game.kingSquare(game.sideToMove) else null,
                    toppledKing = if (game.result?.reason == app.ivory.chess.domain.engine.EndReason.CHECKMATE) game.kingSquare(game.sideToMove) else null,
                )
                moveLabel = "${i / 2 + 1}${if (i % 2 == 0) "." else "…"} $san"
                delay(pace)
            }
            delay(3_500)
            index = (index + 1) % classics.size
        }
    }
    val shown = classics.getOrNull(index)
    IvoryCard(modifier.fillMaxWidth(), onClick = { shown?.let { onClick(it.lessonId) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChessBoard(
                state = board,
                theme = BoardThemes.byId(settings.boardThemeId),
                whiteAtBottom = true,
                showCoordinates = false,
                entrance = false,
                describeSquares = false,
                modifier = Modifier.size(128.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Watch a classic", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp), color = colors.accent)
                Spacer(Modifier.height(2.dp))
                AnimatedContent(
                    targetState = shown,
                    transitionSpec = { fadeIn(tween(420, delayMillis = 120)) togetherWith fadeOut(tween(220)) },
                    label = "classic",
                ) { c ->
                    Column {
                        Text(c?.title ?: "Immortal games", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(c?.byline.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    moveLabel.ifEmpty { if (classics.isEmpty()) "" else "Game ${index + 1} of ${classics.size}" },
                    style = MaterialTheme.typography.labelLarge, color = colors.textTertiary,
                )
            }
        }
    }
}

@Composable
private fun ArrowBubble(filled: Boolean) {
    val colors = Ivory.colors
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (filled) colors.accent else colors.surfaceSunken),
        contentAlignment = Alignment.Center,
    ) {
        Icon(IvoryIcons.ArrowRight, null, tint = if (filled) colors.onAccent else colors.textSecondary, modifier = Modifier.size(17.dp))
    }
}
