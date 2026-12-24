package app.ivory.chess.ui.game

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import app.ivory.chess.data.SideChoice
import app.ivory.chess.domain.analysis.MoveQuality
import app.ivory.chess.domain.bot.Difficulty
import app.ivory.chess.ui.board.symbol
import app.ivory.chess.ui.board.tint
import app.ivory.chess.ui.components.RepeatIconAction
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.ui.board.PieceGlyph
import app.ivory.chess.ui.board.PieceSilhouette
import app.ivory.chess.ui.board.drawPiece
import app.ivory.chess.ui.components.IconAction
import app.ivory.chess.ui.components.IvoryIcons
import app.ivory.chess.ui.components.PrimaryButton
import app.ivory.chess.ui.components.SecondaryButton
import app.ivory.chess.ui.components.ThinkingDots
import app.ivory.chess.ui.components.pressable
import app.ivory.chess.ui.theme.BoardTheme
import app.ivory.chess.ui.theme.Ivory

// ------------------------------------------------------------------------------------------------
// Player card
// ------------------------------------------------------------------------------------------------

/**
 * One player. The card of the player to move rises: a raised surface, an accent edge and a
 * breathing dot. The waiting player's card recedes. Together with the light on the board frame,
 * this tells you whose move it is without ever moving the board.
 */
@Composable
fun PlayerCard(info: PlayerInfo?, modifier: Modifier = Modifier, compact: Boolean = false) {
    if (info == null) return
    val colors = Ivory.colors
    val active by animateFloatAsState(if (info.isTurn) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "active")
    val height by animateDpAsState(playerCardHeight(compact), spring(dampingRatio = 0.9f, stiffness = 300f), label = "cardHeight")
    Row(
        modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                val s = 0.985f + 0.015f * active
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                if (active > 0f) {
                    val radius = CornerRadius(18.dp.toPx())
                    drawRoundRect(colors.surface.copy(alpha = active), cornerRadius = radius)
                    drawRoundRect(
                        Brush.horizontalGradient(listOf(colors.accent.copy(alpha = 0.6f * active), colors.accent.copy(alpha = 0.06f * active))),
                        cornerRadius = radius,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
            }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(info, active, if (compact) 34.dp else 42.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).graphicsLayer { alpha = 0.85f + 0.15f * active }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    info.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                AnimatedVisibility(
                    visible = info.inCheck,
                    enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.7f),
                    exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.7f),
                ) {
                    Text(
                        "Check",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.danger,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colors.danger.copy(alpha = 0.14f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                AnimatedVisibility(
                    visible = info.isThinking,
                    enter = fadeIn(tween(200)) + expandHorizontally(),
                    exit = fadeOut(tween(160)) + shrinkHorizontally(),
                ) {
                    ThinkingDots(colors.accent, Modifier.padding(start = 10.dp))
                }
            }
            Spacer(Modifier.height(if (compact) 1.dp else 3.dp))
            if (info.captured.isEmpty()) {
                Text(info.detail, style = MaterialTheme.typography.bodySmall, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                CapturedRow(info.captured, info.advantage)
            }
        }
        TurnDot(active)
    }
}

/** Height of a player card; compact cards give height back to the board on short screens. */
@Composable
fun playerCardHeight(compact: Boolean): Dp = (if (compact) 48.dp else 62.dp) + twoLineGrowth()

/** What two lines of text need beyond their usual height at the system's font size. */
@Composable
internal fun twoLineGrowth(): Dp = 40.dp * (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1f)

@Composable
private fun Avatar(info: PlayerInfo, active: Float, diameter: Dp) {
    val colors = Ivory.colors
    Box(
        Modifier
            .size(diameter)
            .drawBehind {
                if (active > 0f) {
                    drawCircle(
                        Brush.radialGradient(listOf(colors.accent.copy(alpha = 0.38f * active), Color.Transparent)),
                        radius = size.minDimension * 0.82f,
                    )
                }
            }
            .clip(CircleShape)
            .background(
                // Contrast the disc with the piece it holds.
                if (info.color == Piece.BLACK) Brush.verticalGradient(listOf(Color(0xFFF4EEE2), Color(0xFFD7CCB8)))
                else Brush.verticalGradient(listOf(Color(0xFF3A404C), Color(0xFF1B1F27))),
            )
            .border(1.5.dp, lerp(colors.hairline, colors.accent, active), CircleShape)
            .padding(5.dp),
    ) {
        PieceGlyph(Piece.of(info.color, info.avatarType), Modifier.fillMaxSize(), fit = true)
    }
}

@Composable
private fun TurnDot(active: Float) {
    val colors = Ivory.colors
    val transition = rememberInfiniteTransition(label = "turnDot")
    val breathe by transition.animateFloat(0.55f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "breathe")
    Canvas(Modifier.size(16.dp)) {
        if (active <= 0.01f) return@Canvas
        drawCircle(colors.accent.copy(alpha = 0.25f * active * breathe), radius = size.minDimension / 2 * (0.75f + 0.25f * breathe))
        drawCircle(colors.accent.copy(alpha = active), radius = size.minDimension * 0.2f)
    }
}

@Composable
private fun CapturedRow(captured: List<Int>, advantage: Int) {
    val colors = Ivory.colors
    Row(Modifier.height(18.dp), verticalAlignment = Alignment.CenterVertically) {
        captured.groupBy { Piece.type(it) }.values.forEachIndexed { gi, group ->
            // Same-type pieces overlap like a fanned hand; groups are spaced apart.
            Box(Modifier.padding(start = if (gi == 0) 0.dp else 4.dp).width(16.dp + 7.dp * (group.size - 1)).height(16.dp)) {
                group.forEachIndexed { i, p ->
                    PieceSilhouette(
                        p,
                        if (Piece.color(p) == Piece.WHITE) colors.textSecondary else colors.textTertiary,
                        Modifier.padding(start = 7.dp * i).size(16.dp),
                    )
                }
            }
        }
        AnimatedContent(
            advantage,
            transitionSpec = { (fadeIn(tween(220)) + slideInVertically { it / 2 }) togetherWith fadeOut(tween(150)) },
            label = "advantage",
        ) { adv ->
            if (adv > 0) {
                Text("+$adv", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary, modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Move strip
// ------------------------------------------------------------------------------------------------

internal data class MoveItem(val label: String, val ply: Int) {
    companion object {
        const val NUMBER = -1
        const val BLANK = -2
    }
}

/** The scoresheet as a flat list: number, White's move, Black's move. A game Black began opens with "…". */
internal fun moveItems(moves: List<String>, blackBegan: Boolean): List<MoveItem> {
    val skipped = if (blackBegan) 1 else 0
    fun cell(i: Int): MoveItem = when {
        i < 0 -> MoveItem("…", MoveItem.BLANK)
        i < moves.size -> MoveItem(moves[i], i + 1)
        else -> MoveItem("", MoveItem.BLANK)
    }
    return buildList {
        for (i in -skipped until moves.size step 2) {
            add(MoveItem("${(i + skipped) / 2 + 1}.", MoveItem.NUMBER))
            add(cell(i))
            add(cell(i + 1))
        }
    }
}

/** Horizontal move list in a soft tray; edges fade out, the shown move is highlighted. */
@Composable
fun MoveStrip(
    moves: List<String>,
    viewPly: Int,
    livePly: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onLive: () -> Unit = {},
    /** Review verdicts (index = ply - 1); errors are coloured and annotated. */
    qualities: List<MoveQuality> = emptyList(),
    finished: Boolean = false,
    /** The game began from a position with Black to move. */
    blackBegan: Boolean = false,
) {
    val colors = Ivory.colors
    val listState = rememberLazyListState()
    val items = remember(moves, blackBegan) { moveItems(moves, blackBegan) }
    LaunchedEffect(viewPly, items) {
        if (items.isNotEmpty()) listState.animateScrollToItem((items.indexOfFirst { it.ply == viewPly } - 3).coerceAtLeast(0))
    }
    val reviewing = viewPly != livePly
    Row(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceSunken.copy(alpha = if (colors.isDark) 0.55f else 0.6f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                // Fade the edges by erasing content, so the tray colour shows through cleanly.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val w = 22.dp.toPx()
                    drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), endX = w), size = Size(w, size.height), blendMode = BlendMode.DstOut)
                    drawRect(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = size.width - w, endX = size.width),
                        topLeft = Offset(size.width - w, 0f), size = Size(w, size.height), blendMode = BlendMode.DstOut,
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            if (moves.isEmpty()) {
                Text(
                    "Moves will appear here",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                return@Box
            }
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(items, key = { index, _ -> index }) { _, item ->
                    when (item.ply) {
                        MoveItem.NUMBER -> Text(
                            item.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textTertiary,
                            modifier = Modifier.padding(start = 8.dp, end = 2.dp),
                        )
                        MoveItem.BLANK -> Text(item.label, style = MaterialTheme.typography.labelLarge, color = colors.textTertiary, modifier = Modifier.padding(horizontal = if (item.label.isEmpty()) 0.dp else 9.dp))
                        else -> MoveChip(
                            item,
                            active = item.ply == viewPly,
                            future = item.ply > viewPly,
                            isNewest = item.ply == livePly,
                            quality = qualities.getOrNull(item.ply - 1),
                            onSelect = onSelect,
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = reviewing,
            enter = fadeIn(tween(180)) + expandHorizontally(),
            exit = fadeOut(tween(140)) + shrinkHorizontally(),
        ) {
            Text(
                if (finished) "Final" else "Live",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onAccent,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.accent)
                    .pressable(onClick = onLive)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun MoveChip(item: MoveItem, active: Boolean, future: Boolean, isNewest: Boolean, quality: MoveQuality?, onSelect: (Int) -> Unit) {
    val colors = Ivory.colors
    // Errors wear their colour: a scoresheet you can read at a glance.
    val flagged = quality?.isError == true
    val bg by animateColorAsState(
        when {
            active && flagged -> quality!!.tint.copy(alpha = 0.2f)
            active -> colors.accentSoft
            else -> Color.Transparent
        },
        tween(200), label = "chip",
    )
    val fg by animateColorAsState(
        when {
            flagged -> quality!!.tint.copy(alpha = if (future) 0.6f else 1f)
            active -> colors.accent
            future -> colors.textTertiary
            else -> colors.textPrimary
        },
        tween(200), label = "chipText",
    )
    val motion = app.ivory.chess.ui.theme.LocalMotionEnabled.current
    val appear = remember { Animatable(if (isNewest && motion) 0f else 1f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 500f)) }
    Text(
        if (flagged) item.label + quality!!.symbol else item.label,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
        color = fg,
        modifier = Modifier
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 10.dp.toPx()
            }
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .pressable(pressedScale = 0.92f) { onSelect(item.ply) }
            .semantics { selected = active }
            .padding(horizontal = 9.dp, vertical = 6.dp),
    )
}

// ------------------------------------------------------------------------------------------------
// Action bar
// ------------------------------------------------------------------------------------------------

@Composable
fun ActionBar(
    state: GameUiState,
    actions: GameActions,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Ivory.colors
    Row(
        modifier
            .shadow(18.dp, RoundedCornerShape(50), ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceRaised)
            .border(1.dp, colors.hairline, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Playing: take-backs and hints. Finished: the bar turns into the review's transport.
        AnimatedContent(
            targetState = state.phase == Phase.FINISHED,
            transitionSpec = {
                (fadeIn(tween(220, delayMillis = 60)) + scaleIn(initialScale = 0.9f)) togetherWith
                    (fadeOut(tween(120)) + scaleOut(targetScale = 0.9f)) using SizeTransform(clip = false)
            },
            label = "actionBar",
        ) { finished ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (finished) {
                    val atStart = state.viewPly <= 0
                    val atEnd = state.viewPly >= state.livePly
                    IconAction(IvoryIcons.First, "First move", enabled = !atStart, size = 48.dp) { actions.reviewPly(0) }
                    RepeatIconAction(IvoryIcons.ChevronLeft, "Previous move", enabled = !atStart, size = 48.dp) { actions.stepReview(-1) }
                    RepeatIconAction(IvoryIcons.ChevronRight, "Next move", enabled = !atEnd, size = 48.dp) { actions.stepReview(1) }
                    IconAction(IvoryIcons.Last, "Final position", enabled = !atEnd, size = 48.dp) { actions.reviewPly(state.livePly) }
                } else {
                    IconAction(IvoryIcons.Undo, "Undo", enabled = state.canUndo, size = 48.dp, onClick = actions::undo)
                    IconAction(IvoryIcons.Redo, "Redo", enabled = state.canRedo, size = 48.dp, onClick = actions::redo)
                    IconAction(IvoryIcons.Bulb, "Hint", enabled = state.canHint, active = state.hintLoading, size = 48.dp, onClick = actions::requestHint)
                }
                IconAction(IvoryIcons.Flip, "Flip board", size = 48.dp, onClick = actions::flipBoard)
            }
        }
        Box(Modifier.width(1.dp).height(24.dp).background(colors.hairline))
        IconAction(IvoryIcons.More, "More", size = 48.dp, onClick = onMore)
    }
}

// ------------------------------------------------------------------------------------------------
// Game over card
// ------------------------------------------------------------------------------------------------

@Composable
fun SummaryCard(
    summary: GameSummary,
    onRematch: () -> Unit,
    onNewGame: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    review: ReviewUi? = null,
    onReview: (Int) -> Unit = {},
    insight: InsightUi? = null,
    onLesson: (String) -> Unit = {},
    archived: Boolean = false,
) {
    val colors = Ivory.colors
    val accent = when (summary.outcome) {
        Outcome.WIN -> colors.accent
        Outcome.LOSS -> colors.danger
        Outcome.DRAW, Outcome.NEUTRAL -> colors.textSecondary
    }
    val shine = rememberInfiniteTransition(label = "shine")
    val sweep by shine.animateFloat(-0.3f, 1.3f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "sweep")
    Column(
        modifier
            .fillMaxWidth()
            .shadow(36.dp, RoundedCornerShape(30.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(30.dp))
            .background(colors.surface.copy(alpha = 0.97f))
            // Swallow taps so they don't reach the scrim behind the card.
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .drawBehind {
                // Frosted glass: a soft bloom in the outcome colour and a slow specular sweep.
                val bloomCenter = Offset(size.width * 0.5f, 0f)
                val bloomRadius = size.width * 0.75f
                drawCircle(
                    Brush.radialGradient(listOf(accent.copy(alpha = 0.26f), Color.Transparent), center = bloomCenter, radius = bloomRadius),
                    radius = bloomRadius, center = bloomCenter,
                )
                val x = size.width * sweep
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.22f), Color.Transparent),
                        start = Offset(x - 120f, 0f), end = Offset(x + 120f, size.height),
                    ),
                )
            }
            .border(1.dp, Brush.verticalGradient(listOf(colors.glassBorder, Color.Transparent)), RoundedCornerShape(30.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // What the game showed scrolls; what to do next stays in reach below it.
        val scroll = rememberScrollState()
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(scroll).padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth()) {
                IconAction(IvoryIcons.Close, "Close", Modifier.align(Alignment.TopEnd), onClick = onClose)
                Column(Modifier.align(Alignment.Center).padding(top = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    OutcomeEmblem(accent)
                    Spacer(Modifier.height(8.dp))
                    Text(summary.title, style = MaterialTheme.typography.displaySmall, color = colors.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text(summary.subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary, textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.height(14.dp))
            InsightSection(insight, analysing = review != null && !review.ready, onLesson = onLesson, onMoment = onReview)
            if (insight != null || (review != null && !review.ready)) Spacer(Modifier.height(14.dp))
            if (review != null) {
                ReviewSummary(review, onOpen = onReview)
                Spacer(Modifier.height(10.dp))
                Text(
                    listOfNotNull(
                        "${summary.moves} moves", "${summary.captures} captures", "${summary.checks} checks",
                        summary.durationSeconds?.let(::formatDuration),
                    ).joinToString("  ·  "),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = colors.textTertiary,
                    textAlign = TextAlign.Center,
                )
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surfaceSunken.copy(alpha = 0.6f))
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Stat("${summary.moves}", "Moves")
                    Stat("${summary.captures}", "Captures")
                    Stat("${summary.checks}", "Checks")
                    summary.durationSeconds?.let { Stat(formatDuration(it), "Time") }
                }
            }
        }
        // A line appears between the two while there is more to read underneath.
        // (Until it is first measured, the scroll range reads as endless.)
        val hasMore = scroll.maxValue != Int.MAX_VALUE && scroll.canScrollForward
        val more by animateFloatAsState(if (hasMore) 1f else 0f, tween(180), label = "more")
        Box(Modifier.fillMaxWidth().height(1.dp).graphicsLayer { alpha = more }.background(colors.hairline))
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("New game", Modifier.weight(1f), onClick = onNewGame)
            if (archived) {
                PrimaryButton("Close", Modifier.weight(1f), onClick = onClose)
            } else {
                PrimaryButton("Rematch", Modifier.weight(1f), icon = IvoryIcons.Rematch, onClick = onRematch)
            }
        }
    }
}

/** A glowing disc in the outcome's colour with a four-point star, gently turning. */
@Composable
private fun OutcomeEmblem(accent: Color) {
    val motion = app.ivory.chess.ui.theme.LocalMotionEnabled.current
    val appear = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 260f)) }
    Box(
        Modifier
            .size(46.dp)
            .graphicsLayer {
                scaleX = 0.4f + 0.6f * appear.value
                scaleY = 0.4f + 0.6f * appear.value
                rotationZ = -40f * (1f - appear.value)
                alpha = appear.value.coerceIn(0f, 1f)
            }
            .drawBehind {
                drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.45f), Color.Transparent)), radius = size.minDimension * 0.75f)
                drawCircle(accent.copy(alpha = 0.16f), radius = size.minDimension * 0.42f)
                drawCircle(accent.copy(alpha = 0.55f), radius = size.minDimension * 0.42f, style = Stroke(1.dp.toPx()))
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(IvoryIcons.Sparkle, null, tint = accent, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Stat(value: String, label: String) {
    val colors = Ivory.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp), color = colors.textPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
    }
}

internal fun formatDuration(seconds: Long): String =
    if (seconds >= 3600) "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)
    else "%d:%02d".format(seconds / 60, seconds % 60)

// ------------------------------------------------------------------------------------------------
// Title ladder (difficulty)
// ------------------------------------------------------------------------------------------------

private val RankInset = 3.dp

/**
 * Difficulty as a ladder of chess titles: a rank of board squares holding Pawn to King.
 * Tap a square or scrub across it; the chosen piece rises off its square. Pieces live in their
 * own unclipped layer with headroom above the rank, and the highlight is inset inside its cell,
 * so nothing is ever cut off.
 */
@Composable
fun TitleLadder(selected: Difficulty, theme: BoardTheme, onSelect: (Difficulty) -> Unit, modifier: Modifier = Modifier) {
    val colors = Ivory.colors
    val tiers = Difficulty.entries
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val inner = maxWidth - RankInset * 2
        val cell = inner / tiers.size
        val cellHeight = min(cell, 76.dp)
        val headroom = 18.dp
        val density = LocalDensity.current
        val cellPx = with(density) { cell.toPx() }
        val insetPx = with(density) { RankInset.toPx() }
        val highlight by animateDpAsState(cell * selected.ordinal, spring(dampingRatio = 0.74f, stiffness = 480f), label = "ladderX")
        fun pick(x: Float) {
            val i = ((x - insetPx) / cellPx).toInt().coerceIn(0, tiers.lastIndex)
            if (tiers[i] != current) select(tiers[i])
        }
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(cellHeight + RankInset * 2 + headroom)
                    .pointerInput(cellPx) {
                        detectHorizontalDragGestures(onDragStart = { pick(it.x) }) { change, _ -> pick(change.position.x) }
                    },
            ) {
                // The rank: a framed strip of alternating squares.
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(cellHeight + RankInset * 2)
                        .shadow(8.dp, RoundedCornerShape(16.dp), ambientColor = colors.shadow, spotColor = colors.shadow)
                        .clip(RoundedCornerShape(16.dp))
                        .background(theme.frame)
                        .padding(RankInset)
                        .clip(RoundedCornerShape(13.dp)),
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val w = size.width / tiers.size
                        tiers.indices.forEach { i ->
                            drawRect(if (i % 2 == 0) theme.light else theme.dark, Offset(i * w, 0f), Size(w, size.height))
                        }
                        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.10f))))
                    }
                    // Glow under the chosen title, inset so it never meets the rounded ends.
                    Canvas(
                        Modifier
                            .offset { IntOffset(highlight.roundToPx(), 0) }
                            .width(cell)
                            .fillMaxHeight(),
                    ) {
                        val inset = 4.dp.toPx()
                        val box = Size(size.width - inset * 2, size.height - inset * 2)
                        val radius = CornerRadius(10.dp.toPx())
                        drawRoundRect(
                            Brush.radialGradient(listOf(colors.accent.copy(alpha = 0.5f), colors.accent.copy(alpha = 0.1f), Color.Transparent)),
                            topLeft = Offset(inset, inset), size = box, cornerRadius = radius,
                        )
                        drawRoundRect(colors.accent, topLeft = Offset(inset, inset), size = box, cornerRadius = radius, style = Stroke(width = 2.dp.toPx()))
                    }
                }
                // Pieces, unclipped, standing on the rank.
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(RankInset)
                        .height(cellHeight),
                ) {
                    tiers.forEachIndexed { i, tier ->
                        val lift by animateFloatAsState(if (tier == selected) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 420f), label = "lift")
                        Canvas(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .selectable(tier == selected, remember { MutableInteractionSource() }, indication = null, role = Role.RadioButton) { select(tier) }
                                .semantics {
                                    contentDescription = "${tier.label}, level ${i + 1} of ${tiers.size}"
                                }
                                .padding(8.dp)
                                .graphicsLayer {
                                    val scale = 0.9f + 0.16f * lift
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                    translationY = -headroom.toPx() * 0.75f * lift
                                    alpha = 0.55f + 0.45f * lift
                                },
                        ) { drawPiece(Piece.of(Piece.WHITE, tier.pieceType), lift = lift * 0.8f, centred = false) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            // Abbreviations for the eye; the squares above already say each title in full.
            Row(Modifier.fillMaxWidth().padding(horizontal = RankInset).clearAndSetSemantics {}) {
                tiers.forEach { tier ->
                    val tint by animateColorAsState(if (tier == selected) colors.accent else colors.textTertiary, tween(200), label = "abbr")
                    Text(
                        tier.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold),
                        color = tint,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun StrengthMeter(level: Int, modifier: Modifier = Modifier) {
    val colors = Ivory.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        for (i in 1..5) {
            val on by animateFloatAsState(if (i <= level) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "bar$i")
            Box(
                Modifier
                    .width(5.dp)
                    .height((6 + i * 3).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.textTertiary.copy(alpha = 0.3f)),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleY = on
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .background(colors.accent),
                )
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Side tiles
// ------------------------------------------------------------------------------------------------

@Composable
fun SideTiles(selected: SideChoice, onSelect: (SideChoice) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SideChoice.entries.forEach { side ->
            SideTile(side, side == selected, Modifier.weight(1f)) { onSelect(side) }
        }
    }
}

@Composable
private fun SideTile(side: SideChoice, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    val on by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.65f, stiffness = 450f), label = "side")
    Column(
        modifier
            .shadow((2 + 10 * on).dp, RoundedCornerShape(20.dp), ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(RoundedCornerShape(20.dp))
            .background(lerp(colors.surface, colors.surfaceRaised, on))
            .border(if (selected) 1.5.dp else 1.dp, lerp(colors.hairline, colors.accent, on), RoundedCornerShape(20.dp))
            .pressable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.35f)
                .graphicsLayer {
                    translationY = -4.dp.toPx() * on
                    val s = 0.92f + 0.08f * on
                    scaleX = s
                    scaleY = s
                },
            contentAlignment = Alignment.Center,
        ) {
            when (side) {
                SideChoice.WHITE -> PieceGlyph(Piece.of(Piece.WHITE, Piece.KING), Modifier.fillMaxSize(), shadow = true)
                SideChoice.BLACK -> PieceGlyph(Piece.of(Piece.BLACK, Piece.KING), Modifier.fillMaxSize(), shadow = true)
                SideChoice.RANDOM -> Box(Modifier.fillMaxSize()) {
                    PieceGlyph(
                        Piece.of(Piece.BLACK, Piece.KING),
                        Modifier.fillMaxSize().graphicsLayer { translationX = 12.dp.toPx(); scaleX = 0.86f; scaleY = 0.86f },
                        shadow = true,
                    )
                    PieceGlyph(
                        Piece.of(Piece.WHITE, Piece.KING),
                        Modifier.fillMaxSize().graphicsLayer { translationX = -12.dp.toPx(); scaleX = 0.86f; scaleY = 0.86f },
                        shadow = true,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(side.label, style = MaterialTheme.typography.labelLarge, color = lerp(colors.textSecondary, colors.textPrimary, on))
    }
}
