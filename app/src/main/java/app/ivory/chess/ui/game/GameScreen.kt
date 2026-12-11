package app.ivory.chess.ui.game

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ivory.chess.audio.FeedbackPlayer
import app.ivory.chess.data.GameMode
import app.ivory.chess.ui.board.ChessBoard
import app.ivory.chess.ui.components.IconAction
import app.ivory.chess.ui.components.IvoryBackground
import app.ivory.chess.ui.components.IvoryIcons
import app.ivory.chess.ui.components.IvorySheet
import app.ivory.chess.ui.components.PageHeader
import app.ivory.chess.ui.components.pressable
import app.ivory.chess.ui.theme.BoardThemes
import app.ivory.chess.ui.theme.Ivory
import kotlinx.coroutines.delay
import kotlin.math.min

/** Stateful entry point: wires the view model, feedback and navigation. */
@Composable
fun GameScreen(
    vm: GameViewModel,
    feedback: FeedbackPlayer,
    onBack: () -> Unit,
    onNewGame: (GameMode) -> Unit,
    onSettings: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    LaunchedEffect(vm) { vm.feedback.collect { feedback.play(it, view) } }
    val intro = remember { vm.consumeIntro() }
    GameContent(state, vm, intro, onBack, onNewGame, onSettings)
}

/** The game page, driven purely by [state] and [actions]. */
@Composable
fun GameContent(
    state: GameUiState,
    actions: GameActions,
    intro: Boolean,
    onBack: () -> Unit,
    onNewGame: (GameMode) -> Unit,
    onSettings: () -> Unit,
) {
    val colors = Ivory.colors
    val theme = BoardThemes.byId(state.settings.boardThemeId)
    var showMore by rememberSaveable { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var toastKey by remember { mutableIntStateOf(0) }
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(toastKey) {
        if (toast != null) {
            delay(1_800)
            toast = null
        }
    }

    val board: @Composable (Modifier) -> Unit = { m ->
        ChessBoard(
            state = state.board,
            theme = theme,
            whiteAtBottom = state.whiteAtBottom,
            faceToFace = state.faceToFace,
            showCoordinates = state.settings.showCoordinates,
            showHints = state.settings.showLegalMoves,
            entrance = intro,
            turnEdge = state.turnEdge,
            turnColor = colors.accent,
            onSquareTap = actions::onSquareTap,
            onDragStart = actions::onDragStart,
            onDrop = actions::onDrop,
            onHover = actions::onDragHover,
            onPromotionPick = actions::onPromotionPick,
            onPromotionDismiss = actions::onPromotionDismiss,
            modifier = m,
        )
    }
    val header: @Composable () -> Unit = {
        PageHeader(
            title = state.title,
            subtitle = state.subtitle,
            onBack = onBack,
            actions = { IconAction(IvoryIcons.Gear, "Settings", onClick = onSettings) },
        )
    }
    val strip: @Composable () -> Unit = {
        MoveStrip(state.moves, state.viewPly, state.livePly, actions::reviewPly, onLive = actions::exitReview)
    }
    val bar: @Composable () -> Unit = { ActionBar(state, actions, onMore = { showMore = true }) }

    IvoryBackground {
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
            val screenW = maxWidth
            val screenH = maxHeight
            if (screenW > screenH * 1.05f) {
                // Landscape: board on the left, everything else on the right.
                val boardSize = min(screenH.value - 24f, screenW.value * 0.56f).dp
                Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Box(Modifier.size(boardSize)) { board(Modifier.fillMaxSize()) }
                    Column(Modifier.weight(1f).fillMaxSize()) {
                        header()
                        PlayerCard(state.top)
                        Spacer(Modifier.height(8.dp))
                        PlayerCard(state.bottom)
                        Spacer(Modifier.height(12.dp))
                        strip()
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { bar() }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    header()
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        // Board and everything attached to it; spare height splits evenly above and below.
                        val chrome = 62.dp * 2 + 8.dp * 2 + 14.dp + 44.dp + 24.dp
                        val boardSize: Dp = min((maxWidth - 24.dp).value, (maxHeight - chrome).value).coerceAtLeast(200f).dp
                        Column(Modifier.width(boardSize), horizontalAlignment = Alignment.CenterHorizontally) {
                            PlayerCard(state.top)
                            Spacer(Modifier.height(8.dp))
                            board(Modifier.size(boardSize))
                            Spacer(Modifier.height(8.dp))
                            PlayerCard(state.bottom)
                            Spacer(Modifier.height(14.dp))
                            strip()
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp), contentAlignment = Alignment.Center) { bar() }
                }
            }
        }

        // Game-over card floats over the bottom of the screen.
        AnimatedVisibility(
            visible = state.showSummary,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.78f, stiffness = 300f)) { it / 2 } + fadeIn(tween(260)) + scaleIn(initialScale = 0.92f),
            exit = slideOutVertically(tween(240)) { it / 2 } + fadeOut(tween(200)),
        ) {
            state.summary?.let { summary ->
                SummaryCard(
                    summary = summary,
                    onRematch = actions::rematch,
                    onNewGame = { onNewGame(state.mode) },
                    onClose = actions::dismissSummary,
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .navigationBarsPadding()
                        .padding(14.dp),
                )
            }
        }

        // Transient confirmation pill.
        AnimatedVisibility(
            visible = toast != null,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp),
            enter = fadeIn(tween(180)) + slideInVertically { -it / 2 },
            exit = fadeOut(tween(200)) + slideOutVertically { -it / 2 },
        ) {
            Row(
                Modifier
                    .shadow(16.dp, RoundedCornerShape(50), ambientColor = colors.shadow, spotColor = colors.shadow)
                    .clip(RoundedCornerShape(50))
                    .background(colors.surfaceRaised)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(IvoryIcons.Check, null, tint = colors.success, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(toast.orEmpty(), style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
            }
        }

        IvorySheet(visible = showMore, onDismiss = { showMore = false }) {
            MoreSheetContent(
                state = state,
                onCopyPgn = {
                    clipboard.setText(AnnotatedString(actions.pgn()))
                    showMore = false
                    toast = "PGN copied to clipboard"
                    toastKey++
                },
                onShowSummary = {
                    showMore = false
                    actions.showSummary()
                },
                onResign = {
                    showMore = false
                    actions.resign()
                },
                onNewGame = {
                    showMore = false
                    onNewGame(state.mode)
                },
                onSettings = {
                    showMore = false
                    onSettings()
                },
            )
        }
    }
}

@Composable
private fun MoreSheetContent(
    state: GameUiState,
    onCopyPgn: () -> Unit,
    onShowSummary: () -> Unit,
    onResign: () -> Unit,
    onNewGame: () -> Unit,
    onSettings: () -> Unit,
) {
    val colors = Ivory.colors
    var confirmResign by remember { mutableStateOf(false) }
    AnimatedContent(
        targetState = confirmResign,
        transitionSpec = { (fadeIn(tween(200)) + slideInVertically { it / 6 }) togetherWith fadeOut(tween(120)) },
        label = "moreSheet",
    ) { confirming ->
        Column {
            if (confirming) {
                Text("Resign this game?", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (state.mode == GameMode.BOT) "It counts as a loss against the ${state.difficulty.label}." else "The player to move resigns.",
                    style = MaterialTheme.typography.bodySmall, color = colors.textSecondary,
                )
                Spacer(Modifier.height(14.dp))
                SheetAction("Resign", IvoryIcons.Flag, colors.danger, onResign)
                SheetAction("Keep playing", IvoryIcons.Back, colors.textPrimary) { confirmResign = false }
            } else {
                Text("Game", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(Modifier.height(12.dp))
                if (state.summary != null && !state.showSummary) {
                    SheetAction("Show result", IvoryIcons.Sparkle, colors.textPrimary, onShowSummary)
                }
                SheetAction("Copy PGN", IvoryIcons.Copy, colors.textPrimary, onCopyPgn)
                SheetAction("New game", IvoryIcons.Plus, colors.textPrimary, onNewGame)
                SheetAction("Board & sound settings", IvoryIcons.Gear, colors.textPrimary, onSettings)
                if (state.phase == Phase.PLAYING) {
                    SheetAction("Resign", IvoryIcons.Flag, colors.danger) { confirmResign = true }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SheetAction(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    val colors = Ivory.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceRaised)
            .pressable(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = tint)
    }
}
