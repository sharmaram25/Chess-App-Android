package app.ivory.chess.ui.home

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
import androidx.compose.foundation.layout.height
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
import app.ivory.chess.domain.learn.movetext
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
import app.ivory.chess.ui.theme.BoardThemes
import app.ivory.chess.ui.theme.Ivory
import app.ivory.chess.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.delay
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
    onClassic: () -> Unit,
    onSettings: () -> Unit,
) {
    val colors = Ivory.colors
    IvoryBackground {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 18.dp)) {
                Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
                    PieceGlyph(Piece.of(Piece.WHITE, Piece.PAWN), Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ivory", style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, letterSpacing = (-0.5).sp), color = colors.textPrimary)
                    Spacer(Modifier.weight(1f))
                    IconAction(IvoryIcons.Gear, "Settings", onClick = onSettings)
                }
                Spacer(Modifier.height(10.dp))
                Text(greeting(), style = MaterialTheme.typography.displaySmall, color = colors.textPrimary, modifier = Modifier.entrance(0))
                Spacer(Modifier.height(4.dp))
                Text(
                    if (game.inProgress) "Your game is waiting." else "What would you like to play?",
                    style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary,
                    modifier = Modifier.entrance(0),
                )
                Spacer(Modifier.height(20.dp))
                var index = 1
                if (game.inProgress) {
                    ContinueCard(game, settings, Modifier.entrance(index++), onContinue)
                    Spacer(Modifier.height(12.dp))
                } else if (game.phase == Phase.FINISHED && game.summary != null && game.livePly > 0) {
                    LastGameCard(game, settings, Modifier.entrance(index++), onContinue)
                    Spacer(Modifier.height(12.dp))
                }
                PlayCard(settings, Modifier.entrance(index++), onPlayBot)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FriendCard(Modifier.weight(1f).entrance(index++), onPassAndPlay)
                    LearnCard(lessonsDone, lessonsTotal, Modifier.weight(1f).entrance(index++), onLearn)
                }
                Spacer(Modifier.height(12.dp))
                ClassicCard(settings, Modifier.entrance(index), onClassic)
                Spacer(Modifier.height(28.dp))
            }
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
        game.humanColor != null -> "${game.title} · " + sides.firstOrNull { it.color == game.humanColor }?.let { "accuracy ${pct(it.accuracy)}" }.orEmpty()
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
            .height(176.dp)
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
                .fillMaxHeight()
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
        Column(Modifier.align(Alignment.CenterStart).padding(start = 22.dp, end = 160.dp)) {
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
    IvoryCard(modifier.height(176.dp), onClick = onClick) {
        Row(Modifier.fillMaxWidth().weight(1f)) {
            PieceGlyph(Piece.of(Piece.WHITE, Piece.KING), Modifier.weight(1f).fillMaxHeight(), shadow = true)
            PieceGlyph(Piece.of(Piece.BLACK, Piece.KING), Modifier.weight(1f).fillMaxHeight(), shadow = true)
        }
        Spacer(Modifier.height(8.dp))
        Text("Pass & Play", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Text("Two players, one device", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LearnCard(done: Int, total: Int, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    IvoryCard(modifier.height(176.dp), onClick = onClick) {
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            ProgressRing(done, total, size = 74.dp)
        }
        Spacer(Modifier.height(8.dp))
        Text("Learn", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Text("Openings, tactics, mates", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private const val OPERA_GAME =
    "e4 e5 Nf3 d6 d4 Bg4 dxe5 Bxf3 Qxf3 dxe5 Bc4 Nf6 Qb3 Qe7 Nc3 c6 Bg5 b5 Nxb5 cxb5 Bxb5+ Nbd7 " +
        "O-O-O Rd8 Rxd7 Rxd7 Rd1 Qe6 Bxd7+ Nxd7 Qb8+ Nxb8 Rd8#"

/** A small live board replaying Morphy's Opera Game, with real piece animation. */
@Composable
private fun ClassicCard(settings: Settings, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    val motion = LocalMotionEnabled.current
    val tracker = remember { PieceTracker() }
    var board by remember { mutableStateOf(BoardState(pieces = tracker.fresh(ChessGame().board()))) }
    var moveLabel by remember { mutableStateOf("Paris, 1858") }
    LaunchedEffect(motion) {
        if (!motion) return@LaunchedEffect
        val moves = movetext(OPERA_GAME).map { it.san }
        while (true) {
            val game = ChessGame()
            var pieces: List<BoardPiece> = tracker.update(board.pieces, game.board())
            board = BoardState(pieces = pieces)
            moveLabel = "Paris, 1858"
            delay(1_600)
            for ((i, san) in moves.withIndex()) {
                val record = game.playSan(san)
                pieces = tracker.update(pieces, game.board(), PieceTracker.forwardHints(record.move))
                board = BoardState(
                    pieces = pieces,
                    lastMove = record.move.from to record.move.to,
                    checkSquare = if (game.inCheck()) game.kingSquare(game.sideToMove) else null,
                )
                moveLabel = "${i / 2 + 1}${if (i % 2 == 0) "." else "…"} $san"
                delay(1_350)
            }
            delay(3_500)
        }
    }
    IvoryCard(modifier.fillMaxWidth(), onClick = onClick) {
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
                Text("The Opera Game", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text("Paul Morphy's seventeen-move masterpiece", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                Spacer(Modifier.height(10.dp))
                Text(moveLabel, style = MaterialTheme.typography.labelLarge, color = colors.textTertiary)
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
