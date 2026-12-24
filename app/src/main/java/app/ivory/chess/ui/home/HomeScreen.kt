package app.ivory.chess.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import app.ivory.chess.data.Settings
import app.ivory.chess.domain.engine.ChessGame
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Position
import app.ivory.chess.domain.learn.DailyPuzzle
import app.ivory.chess.domain.learn.LessonCategory
import app.ivory.chess.domain.learn.LessonLibrary
import app.ivory.chess.domain.learn.LessonStep
import app.ivory.chess.domain.learn.PuzzleRef
import app.ivory.chess.domain.profile.Rating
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
import app.ivory.chess.data.GameMode
import app.ivory.chess.ui.game.GameUiState
import app.ivory.chess.ui.game.Phase
import app.ivory.chess.ui.profile.ProfileUi
import app.ivory.chess.ui.profile.Sparkline
import app.ivory.chess.ui.theme.BoardThemes
import app.ivory.chess.ui.theme.Ivory
import app.ivory.chess.ui.theme.LocalMotionEnabled
import app.ivory.chess.ui.tour.LocalTour
import app.ivory.chess.ui.tour.Tours
import app.ivory.chess.ui.tour.tourTarget
import java.time.LocalDate
import java.util.Calendar
import kotlinx.coroutines.delay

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
                Spacer(Modifier.height(10.dp))
                Text(greeting(), style = MaterialTheme.typography.displaySmall, color = colors.textPrimary, modifier = Modifier.entrance(0))
                Spacer(Modifier.height(2.dp))
                Text(
                    if (game.inProgress) "Your game is waiting." else "What would you like to play?",
                    style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary,
                    modifier = Modifier.entrance(0),
                )
                Spacer(Modifier.height(18.dp))

                // One thing leads the page: the game on the board or, with none, a new one.
                if (game.inProgress) {
                    ContinueHero(game, settings, Modifier.entrance(1).tourTarget("home.continue"), onContinue)
                } else {
                    PlayHero(settings, Modifier.entrance(1).tourTarget("home.play"), onPlayBot)
                }
                Spacer(Modifier.height(12.dp))
                HomeGroup(Modifier.entrance(2)) {
                    if (game.inProgress) {
                        PlayRow(settings, Modifier.tourTarget("home.play"), onPlayBot)
                        RowDivider()
                    }
                    FriendRow(Modifier.tourTarget("home.friend"), onPassAndPlay)
                }

                val lastGame = game.phase == Phase.FINISHED && game.summary != null && game.livePly > 0
                if (profile != null || lastGame) {
                    HomeSection("Your chess", Modifier.entrance(3))
                    HomeGroup(Modifier.entrance(3)) {
                        if (profile != null) RatingRow(profile, Modifier.tourTarget("home.profile"), onProfile)
                        if (profile != null && lastGame) RowDivider()
                        if (lastGame) LastGameRow(game, settings, Modifier.tourTarget("home.continue"), onContinue)
                    }
                }

                HomeSection("Study", Modifier.entrance(4))
                // Left open overnight, the page shows the new day's puzzle when it is next seen.
                var today by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
                LifecycleStartEffect(Unit) {
                    today = LocalDate.now().toEpochDay()
                    onStopOrDispose { }
                }
                HomeGroup(Modifier.entrance(4)) {
                    DailyPuzzle.forDay(today)?.let { puzzle ->
                        PuzzleRow(puzzle, solved = settings.dailySolvedDay == today, settings, Modifier.tourTarget("home.puzzle")) {
                            onPuzzle(puzzle.lessonId, puzzle.step)
                        }
                        RowDivider()
                    }
                    LearnRow(lessonsDone, lessonsTotal, nextLesson, Modifier.tourTarget("home.learn"), onLearn)
                }
                Spacer(Modifier.height(12.dp))
                ClassicCard(settings, Modifier.entrance(5).tourTarget("home.classic"), onClassic)
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// The page's structure: a lead card, then groups of rows under short headings
// ------------------------------------------------------------------------------------------------

@Composable
private fun HomeSection(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 23.sp, lineHeight = 27.sp),
        color = Ivory.colors.textPrimary,
        modifier = modifier.padding(start = 4.dp, top = 26.dp, bottom = 10.dp).semantics { heading() },
    )
}

/** Rows that belong together, on one surface. */
@Composable
private fun HomeGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = Ivory.colors
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .fillMaxWidth()
            .shadow(6.dp, shape, ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.hairline, shape),
        content = content,
    )
}

@Composable
private fun RowDivider() {
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(Ivory.colors.hairline))
}

/** The width of a row's picture, so the words beside every picture share one left edge. */
private val LEADING = 64.dp

/** A way into somewhere: a picture, what it is, and a quiet line or two that wrap rather than clip. */
@Composable
private fun HomeRow(
    title: String,
    detail: String,
    modifier: Modifier,
    onClick: () -> Unit,
    note: (@Composable () -> Unit)? = null,
    leading: @Composable () -> Unit,
) {
    val colors = Ivory.colors
    Row(
        modifier.fillMaxWidth().pressable(pressedScale = 0.98f, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.widthIn(min = LEADING), contentAlignment = Alignment.Center) { leading() }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            if (note != null) {
                Spacer(Modifier.height(3.dp))
                note()
            }
        }
        Chevron()
    }
}

@Composable
private fun Chevron() {
    Icon(IvoryIcons.ChevronRight, null, tint = Ivory.colors.textTertiary, modifier = Modifier.padding(start = 10.dp).size(18.dp))
}

@Composable
private fun RowBoard(board: IntArray, settings: Settings, whiteAtBottom: Boolean, size: Dp = LEADING, corner: Dp = 10.dp) {
    MiniBoard(
        board, BoardThemes.byId(settings.boardThemeId),
        Modifier.size(size).shadow(6.dp, RoundedCornerShape(corner)).clip(RoundedCornerShape(corner)),
        whiteAtBottom = whiteAtBottom,
    )
}

@Composable
private fun rememberBoard(game: GameUiState): IntArray =
    remember(game.board.pieces) { IntArray(64).also { b -> game.board.pieces.forEach { b[it.square] = it.piece } } }

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

// ------------------------------------------------------------------------------------------------
// The lead card
// ------------------------------------------------------------------------------------------------

/** The warm, lit surface only the lead card has. */
@Composable
private fun Modifier.heroSurface(): Modifier {
    val colors = Ivory.colors
    val shape = RoundedCornerShape(26.dp)
    return this
        .fillMaxWidth()
        .shadow(22.dp, shape, ambientColor = colors.shadow, spotColor = colors.shadow)
        .clip(shape)
        .background(
            if (colors.isDark) Brush.linearGradient(listOf(Color(0xFF2A2419), Color(0xFF15171C)))
            else Brush.linearGradient(listOf(Color(0xFFFFF5E4), Color(0xFFEADCC4))),
        )
        .border(1.dp, Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.5f), colors.accent.copy(alpha = 0.05f))), shape)
}

/** The card's call to action. The whole card is the button; this says what it does. */
@Composable
private fun HeroAction(text: String) {
    val colors = Ivory.colors
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(colors.accent).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = colors.onAccent)
        Spacer(Modifier.width(8.dp))
        Icon(IvoryIcons.ArrowRight, null, tint = colors.onAccent, modifier = Modifier.size(16.dp))
    }
}

/** The game in progress, large enough to recognise the position. */
@Composable
private fun ContinueHero(game: GameUiState, settings: Settings, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    val board = rememberBoard(game)
    val turn = when {
        game.humanColor == null || game.mode != GameMode.BOT -> "${Piece.colorName(game.sideToMove)} to move"
        game.sideToMove == game.humanColor -> "Your move"
        else -> null
    }
    val words: @Composable () -> Unit = {
        Column {
            Text(game.title, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(game.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            if (turn != null) Text(turn, style = MaterialTheme.typography.labelMedium, color = colors.accent)
            Spacer(Modifier.height(16.dp))
            HeroAction("Resume")
        }
    }
    Box(modifier.heroSurface().pressable(pressedScale = 0.975f, onClick = onClick).padding(18.dp)) {
        // Beside the board large type would break mid-word, so it goes beneath.
        if (LocalDensity.current.fontScale > 1.3f) {
            Column {
                RowBoard(board, settings, game.whiteAtBottom, size = 148.dp, corner = 14.dp)
                Spacer(Modifier.height(16.dp))
                words()
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowBoard(board, settings, game.whiteAtBottom, size = 148.dp, corner = 14.dp)
                Spacer(Modifier.width(18.dp))
                words()
            }
        }
    }
}

/** A new game against the computer: the chosen opponent's piece, standing on a lit board. */
@Composable
private fun PlayHero(settings: Settings, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    val record = settings.totalRecord
    val glow = if (LocalMotionEnabled.current) {
        rememberInfiniteTransition(label = "playGlow")
            .animateFloat(0.75f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    } else {
        remember { mutableFloatStateOf(1f) }
    }
    Box(modifier.heroSurface().heightIn(min = 208.dp).pressable(pressedScale = 0.975f, onClick = onClick)) {
        Canvas(Modifier.matchParentSize()) {
            val foot = Offset(size.width - 92.dp.toPx(), size.height - 34.dp.toPx())
            drawBoardFloor(foot, colors.accent)
            val radius = 118.dp.toPx()
            val center = foot.copy(y = foot.y - 52.dp.toPx())
            drawCircle(Brush.radialGradient(listOf(colors.accent.copy(alpha = 0.40f * glow.value), Color.Transparent), center, radius), radius, center)
        }
        PieceGlyph(
            Piece.of(Piece.WHITE, settings.difficulty.pieceType),
            Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 16.dp).size(160.dp),
            shadow = true,
        )
        Column(Modifier.align(Alignment.CenterStart).padding(start = 22.dp, end = 148.dp, top = 20.dp, bottom = 20.dp)) {
            Text("Play the computer", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            Spacer(Modifier.height(8.dp))
            Text(settings.difficulty.label, style = MaterialTheme.typography.titleSmall, color = colors.accent)
            Text(
                if (record.games == 0) "Five titles, Novice to Grandmaster" else "Record $record",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(16.dp))
            HeroAction("New game")
        }
    }
}

/** Squares of a board running back from [foot] and out of the light: the ground a piece stands on. */
private fun DrawScope.drawBoardFloor(foot: Offset, tint: Color) {
    val near = size.height
    val far = foot.y - 30.dp.toPx()
    val vanish = far - 70.dp.toPx()
    val file = 50.dp.toPx()
    val ranks = 4
    fun y(i: Int): Float {
        val t = i / ranks.toFloat()
        // Ranks close up with distance, as they do on a real board seen from the chair.
        return vanish + 1f / ((1f - t) / (near - vanish) + t / (far - vanish))
    }
    fun x(line: Float, y: Float) = foot.x + line * file * (y - vanish) / (near - vanish)
    for (r in 0 until ranks) for (f in -4..3) {
        if ((r + f) and 1 != 0) continue
        val y0 = y(r)
        val y1 = y(r + 1)
        val fade = (1f - kotlin.math.abs(f + 0.5f) / 4.5f) * (1f - r / (ranks + 1f))
        val square = Path().apply {
            moveTo(x(f.toFloat(), y0), y0)
            lineTo(x(f + 1f, y0), y0)
            lineTo(x(f + 1f, y1), y1)
            lineTo(x(f.toFloat(), y1), y1)
            close()
        }
        drawPath(square, tint.copy(alpha = 0.20f * fade))
    }
}

// ------------------------------------------------------------------------------------------------
// The rows
// ------------------------------------------------------------------------------------------------

@Composable
private fun PlayRow(settings: Settings, modifier: Modifier, onClick: () -> Unit) {
    val record = settings.totalRecord
    HomeRow(
        "Play the computer",
        if (record.games == 0) settings.difficulty.label else "${settings.difficulty.label} · $record",
        modifier, onClick,
    ) {
        PieceGlyph(Piece.of(Piece.WHITE, settings.difficulty.pieceType), Modifier.size(52.dp), shadow = true)
    }
}

@Composable
private fun FriendRow(modifier: Modifier, onClick: () -> Unit) {
    HomeRow("Pass & Play", "Two players, one device", modifier, onClick) {
        Box(Modifier.size(LEADING, 52.dp)) {
            PieceGlyph(Piece.of(Piece.BLACK, Piece.KING), Modifier.align(Alignment.CenterEnd).size(46.dp), shadow = true)
            PieceGlyph(Piece.of(Piece.WHITE, Piece.KING), Modifier.align(Alignment.CenterStart).size(52.dp), shadow = true)
        }
    }
}

/** Rating, title, streak and the recent trend: the way into the profile. */
@Composable
private fun RatingRow(profile: ProfileUi, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    val games = profile.ratedGames
    val detail = when {
        games == 0 -> "Play the computer to set it"
        // Early ratings move a lot: say so in words, and when it ends.
        profile.provisional -> (Rating.PROVISIONAL_GAMES - games).let { "Settles in $it ${if (it == 1) "game" else "games"}" }
        profile.streak > 1 -> "$games rated games · ${profile.streak}-day streak"
        else -> "$games rated games"
    }
    Row(
        modifier.fillMaxWidth().pressable(pressedScale = 0.98f, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Ivory rating", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Text("${profile.rating}", style = MaterialTheme.typography.displaySmall, color = colors.textPrimary)
            Text(profile.title, style = MaterialTheme.typography.titleSmall, color = colors.accent)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        if (profile.history.size >= 2) {
            Spacer(Modifier.width(12.dp))
            Sparkline(profile.history.takeLast(20), Modifier.width(112.dp).height(56.dp))
        }
        Chevron()
    }
}

/** The finished game, waiting to be studied: result, accuracy once known, and the way in. */
@Composable
private fun LastGameRow(game: GameUiState, settings: Settings, modifier: Modifier, onClick: () -> Unit) {
    val summary = game.summary ?: return
    val board = rememberBoard(game)
    fun pct(v: Float) = String.format(java.util.Locale.US, "%.1f", v)
    val sides = game.review?.sides.orEmpty()
    val accuracy = when {
        sides.isEmpty() -> null
        game.humanColor != null -> sides.firstOrNull { it.color == game.humanColor }?.let { "accuracy ${pct(it.accuracy)}" }
        else -> sides.sortedBy { it.color }.joinToString(" · ") { "${it.name} ${pct(it.accuracy)}" }
    }
    HomeRow(
        "Last game",
        if (game.title.startsWith("vs ")) "${summary.title} ${game.title}" else "${game.title} · ${summary.title}",
        modifier, onClick,
        note = {
            Text(listOfNotNull("Review", accuracy).joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = Ivory.colors.accent)
        },
    ) {
        RowBoard(board, settings, game.whiteAtBottom)
    }
}

/** Today's puzzle, from the lessons: the position as the solver will see it. */
@Composable
private fun PuzzleRow(puzzle: PuzzleRef, solved: Boolean, settings: Settings, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    val board = remember(puzzle.fen) { runCatching { Position.fromFen(puzzle.fen).boardCopy() }.getOrElse { IntArray(64) } }
    HomeRow(
        "Puzzle of the day",
        puzzle.lessonTitle,
        modifier, onClick,
        note = {
            if (solved) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(IvoryIcons.Check, null, tint = colors.success, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Solved. A new one tomorrow", style = MaterialTheme.typography.labelMedium, color = colors.success)
                }
            } else {
                Text("${puzzle.level.label} · ${if (puzzle.whiteToMove) "White" else "Black"} to move", style = MaterialTheme.typography.labelMedium, color = colors.accent)
            }
        },
    ) {
        RowBoard(board, settings, puzzle.whiteToMove)
    }
}

@Composable
private fun LearnRow(done: Int, total: Int, next: String?, modifier: Modifier, onClick: () -> Unit) {
    HomeRow("Learn", next?.let { "Next: $it" } ?: "Openings, tactics, mates", modifier, onClick) {
        // The count sits inside the ring, so the ring grows with large type.
        ProgressRing(done, total, size = LEADING * (LocalDensity.current.fontScale - 0.15f).coerceIn(1f, 1.5f))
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
