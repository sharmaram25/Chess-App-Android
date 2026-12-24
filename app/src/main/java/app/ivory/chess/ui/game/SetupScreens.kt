package app.ivory.chess.ui.game

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ivory.chess.data.Settings
import app.ivory.chess.data.SideChoice
import app.ivory.chess.domain.bot.Difficulty
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.ui.board.PieceGlyph
import app.ivory.chess.ui.components.IvoryCard
import app.ivory.chess.ui.components.IvoryIcons
import app.ivory.chess.ui.components.PageScaffold
import app.ivory.chess.ui.components.PrimaryButton
import app.ivory.chess.ui.components.SectionLabel
import app.ivory.chess.ui.components.ToggleRow
import app.ivory.chess.ui.components.entrance
import app.ivory.chess.ui.theme.BoardThemes
import app.ivory.chess.ui.theme.Ivory

@Composable
fun BotSetupScreen(
    settings: Settings,
    gameInProgress: Boolean,
    onDifficulty: (Difficulty) -> Unit,
    onSide: (SideChoice) -> Unit,
    onStart: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = Ivory.colors
    val theme = BoardThemes.byId(settings.boardThemeId)
    PageScaffold(title = "Play the computer", onBack = onBack) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
                Spacer(Modifier.height(8.dp))
                SectionLabel("Opponent", Modifier.entrance(0))
                TitleLadder(settings.difficulty, theme, onDifficulty, Modifier.entrance(1))
                Spacer(Modifier.height(16.dp))
                IvoryCard(Modifier.fillMaxWidth().entrance(2)) {
                    AnimatedContent(
                        settings.difficulty,
                        transitionSpec = {
                            val up = targetState.ordinal > initialState.ordinal
                            (fadeIn(tween(240)) + slideInVertically(spring(dampingRatio = 0.8f, stiffness = 500f)) { if (up) it / 3 else -it / 3 }) togetherWith
                                (fadeOut(tween(120)) + slideOutVertically(tween(160)) { if (up) -it / 3 else it / 3 })
                        },
                        label = "title",
                    ) { d ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(d.label, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                                Spacer(Modifier.height(2.dp))
                                Text(d.tagline, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                val record = settings.record(d)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    if (record.games == 0) "No games yet" else "Your record: $record",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textTertiary,
                                )
                            }
                            StrengthMeter(d.ordinal + 1)
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
                SectionLabel("Play as", Modifier.entrance(3))
                SideTiles(settings.side, onSide, Modifier.entrance(4))
                Spacer(Modifier.height(24.dp))
            }
        }
        StartFooter(gameInProgress, onStart)
    }
}

@Composable
fun FriendSetupScreen(
    settings: Settings,
    gameInProgress: Boolean,
    onTableMode: () -> Unit,
    onLegalMoves: () -> Unit,
    onStart: () -> Unit,
    onBack: () -> Unit,
    onAutoFlip: () -> Unit = {},
) {
    val colors = Ivory.colors
    val theme = BoardThemes.byId(settings.boardThemeId)
    PageScaffold(title = "Pass & Play", onBack = onBack) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(12.dp))
                // Two kings on a strip of board; Black turns to face the far side in table mode.
                val turn by animateFloatAsState(if (settings.tableMode) 180f else 0f, spring(dampingRatio = 0.7f, stiffness = 220f), label = "table")
                Box(
                    Modifier
                        .entrance(0)
                        .size(width = 220.dp, height = 120.dp)
                        .shadow(10.dp, RoundedCornerShape(20.dp), ambientColor = colors.shadow, spotColor = colors.shadow)
                        .clip(RoundedCornerShape(20.dp))
                        .background(theme.frame)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(16.dp)),
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(theme.light, Offset.Zero, Size(size.width / 2, size.height))
                        drawRect(theme.dark, Offset(size.width / 2, 0f), Size(size.width / 2, size.height))
                    }
                    Row(Modifier.fillMaxSize().padding(10.dp)) {
                        PieceGlyph(Piece.of(Piece.WHITE, Piece.KING), Modifier.weight(1f).fillMaxSize(), shadow = true)
                        PieceGlyph(
                            Piece.of(Piece.BLACK, Piece.KING),
                            Modifier.weight(1f).fillMaxSize().graphicsLayer { rotationZ = turn },
                            shadow = true,
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    "Two players, one device. Hand the phone across after each move, or lay it flat between you.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.entrance(1).padding(horizontal = 12.dp),
                )
                Spacer(Modifier.height(22.dp))
                IvoryCard(Modifier.fillMaxWidth().entrance(2)) {
                    ToggleRow("Table mode", settings.tableMode, "Black's pieces face the far side of the table", onTableMode)
                    ToggleRow("Turn the board each move", settings.autoFlip, "The player to move always sits at the bottom", onAutoFlip)
                    ToggleRow("Show legal moves", settings.showLegalMoves, "Dots and corner marks where a piece can go", onLegalMoves)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        StartFooter(gameInProgress, onStart)
    }
}

@Composable
private fun StartFooter(gameInProgress: Boolean, onStart: () -> Unit) {
    val colors = Ivory.colors
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 14.dp, top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(gameInProgress) {
            Text(
                "Starting a new game ends the one in progress.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        PrimaryButton(if (gameInProgress) "Start new game" else "Start game", Modifier.widthIn(max = 520.dp).fillMaxWidth(), icon = IvoryIcons.Play, onClick = onStart)
    }
}

/** Small helper for previews and other pages that need to show a title's piece. */
@Composable
fun TitlePiece(difficulty: Difficulty, modifier: Modifier = Modifier) {
    PieceGlyph(Piece.of(Piece.WHITE, difficulty.pieceType), modifier.width(24.dp).height(24.dp))
}
