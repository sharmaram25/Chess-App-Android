package app.ivory.chess.ui.game

import app.ivory.chess.ui.tour.tourTarget
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ivory.chess.domain.analysis.MoveQuality
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.ui.board.PieceGlyph
import app.ivory.chess.ui.board.QualityBadge
import app.ivory.chess.ui.board.symbol
import app.ivory.chess.ui.board.tint
import app.ivory.chess.ui.components.IvoryIcons
import app.ivory.chess.ui.components.pressable
import app.ivory.chess.ui.theme.Ivory
import app.ivory.chess.ui.theme.LocalMotionEnabled
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val GraphWhite = Color(0xFFEFE9DC)
private val GraphBlack = Color(0xFF262A32)

// ------------------------------------------------------------------------------------------------
// Evaluation graph
// ------------------------------------------------------------------------------------------------

/**
 * The game as a landscape: White's winning chances over time, ivory below the curve and slate
 * above it. Errors are marked in their colour; the shown move gets a cursor.
 *
 * While the review runs the curve draws itself in from the left, a soft scan line at its edge.
 * With [onScrub], touching or sliding across the graph picks a move.
 */
@Composable
fun EvalGraph(
    whiteWin: List<Float?>,
    qualities: List<MoveQuality>,
    modifier: Modifier = Modifier,
    selectedPly: Int? = null,
    onScrub: ((Int) -> Unit)? = null,
    /** Act only on a clean tap and let drags pass through, e.g. to a scrolling parent. */
    tapOnly: Boolean = false,
) {
    val colors = Ivory.colors
    val plies = (whiteWin.size - 1).coerceAtLeast(1)
    // Contiguous judged prefix: the curve only ever grows from the left.
    val known = whiteWin.indexOfFirst { it == null }.let { if (it < 0) whiteWin.size else it }
    val frontier by animateFloatAsState(
        targetValue = ((known - 1).coerceAtLeast(0)).toFloat() / plies,
        animationSpec = spring(dampingRatio = 1f, stiffness = 120f),
        label = "frontier",
    )
    val complete = known == whiteWin.size
    val scan = rememberInfiniteTransition(label = "scan")
    val shimmer by scan.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "shimmer")
    val cursor by animateFloatAsState(
        targetValue = (selectedPly ?: -1).toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 520f),
        label = "cursor",
    )
    val scrub by rememberUpdatedState(onScrub)

    var m = modifier
        .clip(RoundedCornerShape(12.dp))
        .semantics { contentDescription = "Evaluation graph" }
    if (onScrub != null && tapOnly) {
        m = m.pointerInput(plies) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val slop = viewConfiguration.touchSlop
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() > slop || change.isConsumed) break
                    if (!change.pressed) {
                        change.consume()
                        scrub?.invoke((change.position.x / size.width * plies).roundToInt().coerceIn(0, plies))
                        break
                    }
                }
            }
        }
    } else if (onScrub != null) {
        m = m.pointerInput(plies) {
            awaitEachGesture {
                // Every change is consumed, so a tappable parent never sees this touch as its own.
                val down = awaitFirstDown()
                down.consume()
                fun plyAt(x: Float) = (x / size.width * plies).roundToInt().coerceIn(0, plies)
                var last = plyAt(down.position.x)
                scrub?.invoke(last)
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    val ply = plyAt(change.position.x)
                    if (ply != last) {
                        last = ply
                        scrub?.invoke(ply)
                    }
                }
            }
        }
    }

    Canvas(m) {
        val w = size.width
        val h = size.height
        drawRect(GraphBlack)
        fun x(ply: Int) = ply.toFloat() / plies * w
        fun y(win: Float) = (1f - win.coerceIn(0.015f, 0.985f)) * h

        if (known > 0) {
            // Smooth curve: cubic segments with flat tangents never overshoot between points.
            val curve = Path()
            val area = Path()
            val y0 = y(whiteWin[0]!!)
            curve.moveTo(0f, y0)
            area.moveTo(0f, h)
            area.lineTo(0f, y0)
            for (i in 1 until known) {
                val px = x(i - 1)
                val py = y(whiteWin[i - 1]!!)
                val nx = x(i)
                val ny = y(whiteWin[i]!!)
                val mx = (px + nx) / 2f
                curve.cubicTo(mx, py, mx, ny, nx, ny)
                area.cubicTo(mx, py, mx, ny, nx, ny)
            }
            val lastX = x(known - 1)
            area.lineTo(lastX, h)
            area.close()

            val reveal = if (complete) w else frontier * w
            clipRect(right = reveal.coerceAtLeast(1f)) {
                drawPath(area, Brush.verticalGradient(listOf(GraphWhite, GraphWhite.copy(alpha = 0.9f))))
                drawPath(curve, Color.White.copy(alpha = 0.9f), style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round))
            }
            if (!complete) {
                // Scan line at the edge of what has been judged.
                val sx = reveal
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, colors.accent.copy(alpha = 0.35f + 0.25f * sin(shimmer * 2 * PI).toFloat().let { abs(it) }), Color.Transparent),
                        startX = sx - 18.dp.toPx(), endX = sx + 6.dp.toPx(),
                    ),
                    topLeft = Offset(sx - 18.dp.toPx(), 0f), size = Size(24.dp.toPx(), h),
                )
            }
        }

        // Equality line.
        drawLine(
            Color(0xFF8A919D).copy(alpha = 0.55f),
            Offset(0f, h / 2f), Offset(w, h / 2f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
        )

        // Error markers.
        if (complete) {
            for ((i, q) in qualities.withIndex()) {
                if (!q.isError) continue
                val ply = i + 1
                val win = whiteWin.getOrNull(ply) ?: continue
                val c = Offset(x(ply), y(win))
                val r = if (q == MoveQuality.BLUNDER) 3.6.dp.toPx() else 3.dp.toPx()
                drawCircle(GraphBlack, r + 1.5.dp.toPx(), c)
                drawCircle(q.tint, r, c)
            }
        }

        // Cursor on the shown move.
        if (cursor >= 0f && complete) {
            val cx = cursor / plies * w
            val i = cursor.roundToInt().coerceIn(0, whiteWin.lastIndex)
            val win = whiteWin[i] ?: 0.5f
            drawLine(colors.accent, Offset(cx, 0f), Offset(cx, h), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(colors.accent, 4.5.dp.toPx(), Offset(cx, y(win)))
            drawCircle(Color.White, 2.dp.toPx(), Offset(cx, y(win)))
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Coach line
// ------------------------------------------------------------------------------------------------

private fun MoveQuality.verdict(): String = when (this) {
    MoveQuality.BOOK -> "is a book move"
    MoveQuality.FORCED -> "was forced"
    MoveQuality.BEST -> "is the best move"
    MoveQuality.EXCELLENT -> "is excellent"
    MoveQuality.GOOD -> "is a good move"
    MoveQuality.INACCURACY -> "is an inaccuracy"
    MoveQuality.MISTAKE -> "is a mistake"
    MoveQuality.BLUNDER -> "is a blunder"
}

private fun MoveQuality.aside(): String = when (this) {
    MoveQuality.BOOK -> "Straight from opening theory"
    MoveQuality.FORCED -> "The only legal move"
    MoveQuality.BEST -> "The engine's first choice"
    else -> "Close to the engine's choice"
}

/**
 * What the review says about the move on the board: its badge, a one-line verdict, the better
 * move when there was one, and the evaluation.
 */
@Composable
fun CoachLine(review: ReviewUi?, moment: ReviewMoment?, modifier: Modifier = Modifier) {
    val colors = Ivory.colors
    Row(
        modifier
            .fillMaxWidth()
            .height(coachLineHeight())
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.hairline, RoundedCornerShape(16.dp))
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = moment to (review?.ready == true),
            contentKey = { (m, ready) -> (m?.ply ?: -1) to ready },
            transitionSpec = {
                val forward = (targetState.first?.ply ?: 0) >= (initialState.first?.ply ?: 0)
                (fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = 0.85f, stiffness = 600f)) { if (forward) it / 3 else -it / 3 }) togetherWith
                    fadeOut(tween(110))
            },
            label = "coach",
            modifier = Modifier.weight(1f),
        ) { (m, ready) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    !ready -> AnalysingLabel(review?.progress ?: 0f)
                    m == null -> Unit
                    m.quality == null -> {
                        Icon(IvoryIcons.Flag, null, tint = colors.textTertiary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Starting position", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text("Step forward to replay the game", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
                        }
                    }
                    else -> {
                        QualityBadge(m.quality, size = 26.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colors.textPrimary)) { append(m.moveLabel.orEmpty()) }
                                    append(" ")
                                    withStyle(SpanStyle(color = if (m.quality.isError) m.quality.tint else colors.textSecondary)) { append(m.quality.verdict()) }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                listOfNotNull(m.highlight, m.bestSan?.let { "Best was $it" }).joinToString(" · ").ifEmpty { m.quality.aside() },
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    m.highlight != null -> colors.accent
                                    m.bestSan != null -> MoveQuality.BEST.tint
                                    else -> colors.textTertiary
                                },
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        if (moment != null && review?.ready == true) {
            Spacer(Modifier.width(8.dp))
            EvalChip(moment.evalText, moment.whiteWin)
        }
    }
}

@Composable
private fun AnalysingLabel(progress: Float) {
    val colors = Ivory.colors
    val shown by animateFloatAsState(progress, tween(300), label = "progress")
    Column(Modifier.fillMaxWidth().padding(end = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Reviewing the game", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, modifier = Modifier.weight(1f))
            Text("${(progress * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = colors.textTertiary)
        }
        Spacer(Modifier.height(7.dp))
        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(colors.surfaceSunken)) {
            Box(Modifier.fillMaxWidth(shown.coerceIn(0.02f, 1f)).height(3.dp).clip(RoundedCornerShape(2.dp)).background(colors.accent))
        }
    }
}

/** "+1.3" on ivory when White is better, on slate when Black is. */
@Composable
fun EvalChip(text: String, whiteWin: Float, modifier: Modifier = Modifier) {
    val whiteBetter = whiteWin >= 0.5f
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (whiteBetter) GraphWhite else GraphBlack)
            .border(1.dp, Color.White.copy(alpha = if (whiteBetter) 0f else 0.12f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", fontSize = 13.sp),
            color = if (whiteBetter) GraphBlack else GraphWhite,
        )
    }
}

// ------------------------------------------------------------------------------------------------
// Review panel (finished game) and the result card's review block
// ------------------------------------------------------------------------------------------------

/** Below the board of a finished game: the coach line over a scrubbable graph of the game. */
@Composable
fun ReviewPanel(state: GameUiState, onScrub: (Int) -> Unit, modifier: Modifier = Modifier) {
    val review = state.review ?: return
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.tourTarget("review.coach")) { CoachLine(review, state.moment) }
        Spacer(Modifier.height(8.dp))
        EvalGraph(
            whiteWin = review.whiteWin,
            qualities = review.qualities,
            selectedPly = state.viewPly,
            onScrub = if (review.ready) onScrub else null,
            modifier = Modifier.fillMaxWidth().height(ReviewGraphHeight).tourTarget("review.graph"),
        )
    }
}

val ReviewGraphHeight = 40.dp

@Composable
fun coachLineHeight(): Dp = 52.dp + twoLineGrowth()

/** The result card's review: graph, then one report card per side. Tapping opens the review. */
@Composable
fun ReviewSummary(review: ReviewUi, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = Ivory.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceSunken.copy(alpha = 0.6f))
            .pressable(enabled = review.ready, pressedScale = 0.985f) { onOpen(1) }
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "GAME REVIEW",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                color = colors.accent,
                modifier = Modifier.weight(1f),
            )
            AnimatedContent(review.ready, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "reviewState") { ready ->
                if (ready) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.accentSoft)
                            .padding(start = 10.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Step through", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                        Icon(IvoryIcons.ChevronRight, null, tint = colors.accent, modifier = Modifier.size(14.dp))
                    }
                } else {
                    Text(
                        "Analysing ${(review.progress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.textTertiary,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        EvalGraph(
            whiteWin = review.whiteWin,
            qualities = review.qualities,
            onScrub = if (review.ready) onOpen else null,
            tapOnly = true,
            modifier = Modifier.fillMaxWidth().height(54.dp),
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (review.sides.isEmpty()) {
                SideReportPlaceholder(Modifier.weight(1f))
                SideReportPlaceholder(Modifier.weight(1f))
            } else {
                review.sides.forEach { SideReport(it, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SideReport(side: SideReview, modifier: Modifier) {
    val colors = Ivory.colors
    val motion = LocalMotionEnabled.current
    val count = remember { Animatable(if (motion) 0f else side.accuracy) }
    LaunchedEffect(side.accuracy) { count.animateTo(side.accuracy, tween(900, easing = FastOutSlowInEasing)) }
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (side.color == Piece.BLACK) Brush.verticalGradient(listOf(Color(0xFFF4EEE2), Color(0xFFD7CCB8)))
                        else Brush.verticalGradient(listOf(Color(0xFF3A404C), Color(0xFF1B1F27))),
                    )
                    .padding(2.dp),
            ) { PieceGlyph(Piece.of(side.color, side.avatarType), Modifier.fillMaxSize(), fit = true) }
            Spacer(Modifier.width(7.dp))
            Text(side.name, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                String.format(java.util.Locale.US, "%.1f", count.value),
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = colors.textPrimary,
            )
            Spacer(Modifier.width(4.dp))
            Text("accuracy", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary, modifier = Modifier.padding(bottom = 4.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tally(MoveQuality.INACCURACY, side.inaccuracies)
            Tally(MoveQuality.MISTAKE, side.mistakes)
            Tally(MoveQuality.BLUNDER, side.blunders)
        }
    }
}

@Composable
private fun Tally(quality: MoveQuality, count: Int) {
    val colors = Ivory.colors
    Row(
        Modifier.graphicsLayer { alpha = if (count == 0) 0.45f else 1f },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(quality.symbol, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black), color = quality.tint)
        Spacer(Modifier.width(3.dp))
        Text("$count", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = colors.textSecondary)
    }
}

@Composable
private fun SideReportPlaceholder(modifier: Modifier) {
    val colors = Ivory.colors
    val pulse = rememberInfiniteTransition(label = "placeholder")
    val a by pulse.animateFloat(0.35f, 0.7f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .padding(horizontal = 10.dp, vertical = 11.dp),
    ) {
        for ((w, h) in listOf(0.55f to 10.dp, 0.4f to 20.dp, 0.7f to 10.dp)) {
            Box(
                Modifier
                    .fillMaxWidth(w)
                    .height(h)
                    .graphicsLayer { alpha = a }
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.surfaceSunken),
            )
            Spacer(Modifier.height(7.dp))
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Celebration
// ------------------------------------------------------------------------------------------------

private class Flake(
    val x: Float, val delay: Float, val speed: Float, val sway: Float, val phase: Float,
    val size: Float, val spin: Float, val color: Int, val round: Boolean,
)

/**
 * A short fall of gold and ivory flakes over the whole page when a game is won. Plays once per
 * [key]; skipped entirely when motion is reduced.
 */
@Composable
fun Celebration(key: Any, modifier: Modifier = Modifier) {
    if (!LocalMotionEnabled.current) return
    val colors = Ivory.colors
    val palette = listOf(colors.accent, Color(0xFFF6E7C4), Color(0xFFFFFDF7), Color(0xFFC9A15C))
    val t = remember(key) { Animatable(0f) }
    val flakes = remember(key) {
        val rnd = Random(key.hashCode())
        List(90) {
            Flake(
                x = rnd.nextFloat(), delay = rnd.nextFloat() * 0.35f, speed = 0.75f + rnd.nextFloat() * 0.6f,
                sway = 6f + rnd.nextFloat() * 18f, phase = rnd.nextFloat() * 6.28f, size = 3f + rnd.nextFloat() * 4.5f,
                spin = rnd.nextFloat() * 720f - 360f, color = rnd.nextInt(4), round = rnd.nextFloat() < 0.35f,
            )
        }
    }
    LaunchedEffect(key) { t.animateTo(1f, tween(2600, easing = LinearEasing)) }
    Canvas(modifier.fillMaxSize()) {
        val time = t.value
        if (time <= 0f || time >= 1f) return@Canvas
        val d = density
        for (f in flakes) {
            val local = ((time - f.delay) / (1f - f.delay)).coerceIn(0f, 1f)
            if (local <= 0f) continue
            val fall = local * f.speed
            val py = -20f * d + fall * (size.height + 60f * d)
            val px = f.x * size.width + sin(f.phase + local * 9f) * f.sway * d
            val fade = if (local > 0.7f) 1f - (local - 0.7f) / 0.3f else 1f
            val color = palette[f.color].copy(alpha = 0.95f * fade)
            val s = f.size * d
            if (f.round) {
                drawCircle(color, s * 0.45f, Offset(px, py))
            } else {
                // Confetti turns in 3D: its width breathes as it spins.
                val turn = cos(f.phase + local * 14f)
                rotate(f.spin * local, Offset(px, py)) {
                    drawRoundRect(
                        color,
                        topLeft = Offset(px - s * abs(turn) / 2f, py - s * 0.35f),
                        size = Size(s * abs(turn).coerceAtLeast(0.15f), s * 0.7f),
                        cornerRadius = CornerRadius(s * 0.12f),
                    )
                }
            }
        }
    }
}
