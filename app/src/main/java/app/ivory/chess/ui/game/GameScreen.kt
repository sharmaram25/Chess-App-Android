package app.ivory.chess.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ivory.chess.audio.FeedbackPlayer
import app.ivory.chess.audio.PlayCues
import app.ivory.chess.data.GameMode
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.ui.board.ChessBoard
import app.ivory.chess.ui.components.IconAction
import app.ivory.chess.ui.components.IvoryBackground
import app.ivory.chess.ui.components.IvoryIcons
import app.ivory.chess.ui.components.IvorySheet
import app.ivory.chess.ui.components.PageHeader
import app.ivory.chess.ui.components.pressable
import app.ivory.chess.ui.theme.BoardThemes
import app.ivory.chess.ui.theme.Ivory
import app.ivory.chess.ui.tour.LocalTour
import app.ivory.chess.ui.tour.Tours
import app.ivory.chess.ui.tour.tourTarget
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
    onOpenLesson: (String) -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    PlayCues(feedback, vm.feedback)
    LifecycleStartEffect(vm) {
        vm.setOnScreen(true)
        onStopOrDispose { vm.setOnScreen(false) }
    }
    LaunchedEffect(vm) { vm.ensureReview() }
    val intro = remember { vm.consumeIntro() }
    GameContent(state, vm, intro, onBack, onNewGame, onSettings, onOpenLesson)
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
    onOpenLesson: (String) -> Unit = {},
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
            modifier = m.tourTarget("game.board"),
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
    val finished = state.phase == Phase.FINISHED
    // A finished game becomes its own review: coach line and timeline join the page.
    val reviewMode = finished && state.review != null
    val strip: @Composable () -> Unit = {
        MoveStrip(
            state.moves, state.viewPly, state.livePly, actions::reviewPly,
            modifier = Modifier.tourTarget("game.strip"),
            onLive = actions::exitReview,
            qualities = state.review?.qualities.orEmpty(),
            finished = finished,
            blackBegan = state.blackBegan,
        )
    }
    val panel: @Composable () -> Unit = { ReviewPanel(state, onScrub = actions::reviewPly) }
    val bar: @Composable () -> Unit = { Box(Modifier.tourTarget("game.bar")) { ActionBar(state, actions, onMore = { showMore = true }) } }

    // First game, first review: a few words on what is on the page. Each plays once.
    val tour = LocalTour.current
    val reviewReady = reviewMode && state.review?.ready == true && !state.showSummary
    LaunchedEffect(tour, state.phase == Phase.PLAYING, reviewReady) {
        if (tour == null) return@LaunchedEffect
        delay(1_200)
        if (state.phase == Phase.PLAYING && !state.archived) tour.offer(Tours.GAME)
        if (reviewReady) tour.offer(Tours.REVIEW)
    }

    IvoryBackground {
        OpponentMoveAnnouncer(state)
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
            val screenW = maxWidth
            val screenH = maxHeight
            if (screenW > screenH * 1.05f) {
                // Landscape: board on the left, everything else on the right (scrolling if it must).
                val boardSize = min(screenH.value - 24f, screenW.value * 0.56f).dp
                Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Box(Modifier.size(boardSize)) { board(Modifier.fillMaxSize()) }
                    Column(Modifier.weight(1f).fillMaxSize()) {
                        header()
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                            PlayerCard(state.top, Modifier.tourTarget("game.top"))
                            Spacer(Modifier.height(8.dp))
                            PlayerCard(state.bottom)
                            Spacer(Modifier.height(12.dp))
                            AnimatedVisibility(reviewMode, enter = fadeIn(tween(260)) + expandVertically(), exit = fadeOut(tween(160)) + shrinkVertically()) {
                                Column {
                                    panel()
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                            strip()
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { bar() }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    header()
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        // Board and everything attached to it; spare height splits evenly above and below.
                        val stripBlock = 14.dp + 44.dp
                        val reviewBlock = 14.dp + coachLineHeight() + 8.dp + ReviewGraphHeight
                        val widthLimit = maxWidth - 24.dp
                        val fullCard = playerCardHeight(compact = false)
                        val compactCard = playerCardHeight(compact = true)
                        fun cards(compact: Boolean) = (if (compact) compactCard else fullCard) * 2 + 8.dp * 2 + 24.dp
                        // In review the move list stays only where it costs the board nothing.
                        val showStrip = !reviewMode || maxHeight - (cards(false) + stripBlock + reviewBlock) >= widthLimit
                        val extras = (if (showStrip) stripBlock else 0.dp) + (if (reviewMode) reviewBlock else 0.dp)
                        // On a short screen the player cards slim down before the board does.
                        val compact = reviewMode && maxHeight - (cards(false) + extras) < widthLimit * 0.9f
                        val target = minOf(widthLimit, maxHeight - cards(compact) - extras).coerceAtLeast(200.dp)
                        val boardSize: Dp by animateDpAsState(target, spring(dampingRatio = 0.9f, stiffness = 260f), label = "boardSize")
                        // Text below the board may be wider than a narrow board, within reason.
                        val panelWidth = maxOf(boardSize, minOf(widthLimit, 460.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            PlayerCard(state.top, Modifier.width(boardSize).tourTarget("game.top"), compact = compact)
                            Spacer(Modifier.height(8.dp))
                            board(Modifier.size(boardSize))
                            Spacer(Modifier.height(8.dp))
                            PlayerCard(state.bottom, Modifier.width(boardSize), compact = compact)
                            AnimatedVisibility(showStrip, enter = fadeIn(tween(220)) + expandVertically(), exit = fadeOut(tween(140)) + shrinkVertically()) {
                                Column(Modifier.width(boardSize)) {
                                    Spacer(Modifier.height(14.dp))
                                    strip()
                                }
                            }
                            AnimatedVisibility(reviewMode, enter = fadeIn(tween(260, delayMillis = 80)) + expandVertically(), exit = fadeOut(tween(160)) + shrinkVertically()) {
                                Column(Modifier.width(panelWidth)) {
                                    Spacer(Modifier.height(14.dp))
                                    panel()
                                }
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp), contentAlignment = Alignment.Center) { bar() }
                }
            }
        }

        // A win (or a decisive pass & play game) earns a short fall of gold, once per game.
        val summary = state.summary
        val decisive = summary != null && (summary.outcome == Outcome.WIN || summary.outcome == Outcome.NEUTRAL)
        var celebratedFor by remember { mutableStateOf<GameSummary?>(null) }
        LaunchedEffect(state.showSummary, summary) {
            if (state.showSummary && decisive && celebratedFor != summary) celebratedFor = summary
        }
        // The result card is modal: the page dims behind it, and a tap outside or Back puts it away.
        BackHandler(enabled = state.showSummary, onBack = actions::dismissSummary)
        AnimatedVisibility(state.showSummary, enter = fadeIn(tween(320)), exit = fadeOut(tween(220))) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.26f))
                    .clickable(remember { MutableInteractionSource() }, indication = null, onClick = actions::dismissSummary),
            )
        }
        celebratedFor?.takeIf { it == summary }?.let { Celebration(key = it) }

        // Game-over card floats over the bottom of the screen.
        AnimatedVisibility(
            visible = state.showSummary,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.78f, stiffness = 300f)) { it / 2 } + fadeIn(tween(260)) + scaleIn(initialScale = 0.92f),
            exit = slideOutVertically(tween(240)) { it / 2 } + fadeOut(tween(200)),
        ) {
            state.summary?.let { s ->
                SummaryCard(
                    summary = s,
                    onRematch = actions::rematch,
                    onNewGame = { onNewGame(state.mode) },
                    onClose = actions::dismissSummary,
                    review = state.review,
                    onReview = actions::openReview,
                    insight = state.insight,
                    onLesson = onOpenLesson,
                    archived = state.archived,
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .statusBarsPadding()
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
                onTakeBack = {
                    showMore = false
                    actions.undo()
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

/**
 * Tells a screen reader what the computer just played, and how the game ended. Sighted players see
 * the piece travel; without this, its reply would pass in silence.
 */
@Composable
private fun OpponentMoveAnnouncer(state: GameUiState) {
    val mover = state.sideToMove xor 1
    val last = state.moves.lastOrNull()
    val message = when {
        state.archived || state.isReviewing || last == null -> ""
        state.phase == Phase.FINISHED -> state.summary?.let { "${it.title}. ${it.subtitle}" }.orEmpty()
        state.mode == GameMode.BOT && mover != state.humanColor -> "${state.difficulty.label}: ${SpokenMove.of(last)}"
        else -> ""
    }
    Box(
        Modifier.size(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = message
        },
    )
}

@Composable
private fun MoreSheetContent(
    state: GameUiState,
    onCopyPgn: () -> Unit,
    onShowSummary: () -> Unit,
    onTakeBack: () -> Unit,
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
                val resigning = Piece.colorName(state.sideToMove)
                Text(if (state.mode == GameMode.BOT) "Resign this game?" else "$resigning resigns?", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        state.practice -> "This is a practice game, so it does not count against you."
                        state.mode == GameMode.BOT -> "It counts as a loss against the ${state.difficulty.label}."
                        else -> "It is $resigning's move. ${Piece.colorName(state.sideToMove xor 1)} wins the game."
                    },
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
                if (state.phase == Phase.FINISHED && state.canUndo && !state.archived) {
                    SheetAction("Take back last move", IvoryIcons.Undo, colors.textPrimary, onTakeBack)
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
