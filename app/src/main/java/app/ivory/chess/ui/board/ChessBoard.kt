package app.ivory.chess.ui.board

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.ivory.chess.domain.analysis.MoveQuality
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Square
import app.ivory.chess.ui.theme.BoardTheme
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.lerp
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.animation.core.animate
import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Duration of a manual board flip. */
const val FLIP_DURATION_MS = 560

/** Which edge of the board belongs to the player whose turn it is. */
enum class TurnEdge { NONE, TOP, BOTTOM }

private val FrameWidth = 7.dp
private val BoardCorner = 16.dp

/**
 * The interactive, animated chessboard.
 *
 * Layout is always computed with White at the bottom; flipping is a 180° rotation of the whole
 * playing surface (animated), with pieces counter-rotated so they stay upright. Pointer input
 * lives inside the rotated layer, so Compose maps touches into board space for us.
 */
@Composable
fun ChessBoard(
    state: BoardState,
    theme: BoardTheme,
    whiteAtBottom: Boolean,
    modifier: Modifier = Modifier,
    faceToFace: Boolean = false,
    showCoordinates: Boolean = true,
    /** Cascade the pieces in when the board first appears (later set-ups always cascade). */
    entrance: Boolean = true,
    turnEdge: TurnEdge = TurnEdge.NONE,
    turnColor: Color = Color(0xFFD9B77E),
    showHints: Boolean = true,
    /** Expose every square to accessibility services (off for decorative boards). */
    describeSquares: Boolean = true,
    onSquareTap: (Int) -> Unit = {},
    /** Square under the finger while dragging (null when off the board). */
    onHover: (Int?) -> Unit = {},
    onDragStart: (Int) -> Unit = {},
    onDrop: (from: Int, to: Int?) -> Unit = { _, _ -> },
    onPromotionPick: (Int) -> Unit = {},
    onPromotionDismiss: () -> Unit = {},
) {
    val rotation = animateFloatAsState(
        targetValue = if (whiteAtBottom) 0f else 180f,
        animationSpec = tween(durationMillis = FLIP_DURATION_MS, easing = FastOutSlowInEasing),
        label = "boardRotation",
    )
    val shape = RoundedCornerShape(BoardCorner)
    val frameGrain = remember(theme.material) {
        if (theme.material == app.ivory.chess.ui.theme.SurfaceMaterial.WOOD) BoardTextures.map(theme.material, across = true) else null
    }
    val topLight by animateFloatAsState(if (turnEdge == TurnEdge.TOP) 1f else 0f, tween(520, easing = FastOutSlowInEasing), label = "topLight")
    val bottomLight by animateFloatAsState(if (turnEdge == TurnEdge.BOTTOM) 1f else 0f, tween(520, easing = FastOutSlowInEasing), label = "bottomLight")
    // Evaluation gauge in the left frame band: White's share fills from White's edge of the board.
    val gaugeShown by animateFloatAsState(if (state.evalGauge != null) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "gaugeShown")
    val lastGauge = remember { floatArrayOf(0.5f) }
    state.evalGauge?.let { lastGauge[0] = it }
    val gaugeFromBottom by animateFloatAsState(
        targetValue = if (whiteAtBottom) lastGauge[0] else 1f - lastGauge[0],
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 160f),
        label = "gauge",
    )

    BoxWithConstraints(
        modifier
            .aspectRatio(1f)
            // Soft light spilling past the edge of the player to move.
            .drawBehind {
                drawTurnBloom(topLight, top = true, turnColor)
                drawTurnBloom(bottomLight, top = false, turnColor)
            }
            .graphicsLayer {
                // A manual flip dips the board very slightly while it turns.
                val t = sin(rotation.value / 180f * PI.toFloat())
                val s = 1f - 0.035f * t
                scaleX = s
                scaleY = s
            }
            .shadow(elevation = 22.dp, shape = shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .drawBehind {
                drawFrame(theme, frameGrain)
                drawTurnLine(topLight, top = true, turnColor)
                drawTurnLine(bottomLight, top = false, turnColor)
                drawEvalGauge(gaugeShown, gaugeFromBottom)
            }
            .padding(FrameWidth),
    ) {
        val density = LocalDensity.current
        val boardPx = constraints.maxWidth.toFloat()
        val squarePx = boardPx / 8f
        val squareDp = with(density) { squarePx.toDp() }
        val drag = remember { DragController() }
        val currentState by rememberUpdatedState(state)
        val tapCallback by rememberUpdatedState(onSquareTap)
        val dragStartCallback by rememberUpdatedState(onDragStart)
        val dropCallback by rememberUpdatedState(onDrop)
        val hoverCallback by rememberUpdatedState(onHover)
        val screenUp = if (whiteAtBottom) -1f else 1f

        // ---------------------------------------------------------------- rotating playing surface
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(BoardCorner - FrameWidth / 2))
                .graphicsLayer { rotationZ = rotation.value }
                .pointerInput(squarePx, screenUp) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val st = currentState
                        val from = squareAt(down.position, squarePx)
                        val pieceHere = from?.let { sq -> st.pieces.firstOrNull { it.square == sq } }
                        val movable = pieceHere != null && st.movableColor != null &&
                            Piece.color(pieceHere.piece) == st.movableColor && st.promotion == null
                        var selectedOnDown = false
                        if (movable && st.selected != from) {
                            dragStartCallback(from!!)
                            selectedOnDown = true
                        }
                        var dragging = false
                        var hovered: Int? = from
                        val slop = viewConfiguration.touchSlop * 0.6f
                        // Turning or resizing the board mid-drag ends this gesture where it stands;
                        // whatever happens, a piece is never left hanging in the air.
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (change.isConsumed) {
                                        // Not let go but taken away, e.g. by the system's back gesture
                                        // at the edge of the board: that is no move. Put the piece back.
                                        if (dragging) {
                                            drag.release(squarePx, screenUp)
                                            dropCallback(from!!, null)
                                        }
                                        break
                                    }
                                    if (dragging) {
                                        drag.release(squarePx, screenUp)
                                        dropCallback(from!!, squareAt(change.position, squarePx))
                                    } else if (from != null && !selectedOnDown) {
                                        tapCallback(from)
                                    }
                                    change.consume()
                                    break
                                }
                                if (!dragging && movable && (change.position - down.position).getDistance() > slop) {
                                    dragging = true
                                    drag.start(pieceHere!!.id, from!!, change.position)
                                }
                                if (dragging) {
                                    drag.position = change.position
                                    val over = squareAt(change.position, squarePx)
                                    if (over != hovered) {
                                        hovered = over
                                        hoverCallback(over)
                                    }
                                    change.consume()
                                }
                            }
                        } finally {
                            if (dragging && drag.pieceId != null) drag.cancel()
                        }
                    }
                },
        ) {
            BoardSurface(state, theme, squarePx, rotation, drag)
            if (showHints) HintLayer(state, theme, squarePx, drag)
            val plan = rememberMotionPlan(state.pieces, drag, app.ivory.chess.ui.theme.LocalPiecePace.current)
            PiecesLayer(state, plan, squarePx, squareDp, rotation, drag, faceToFace, whiteAtBottom, screenUp, entrance && app.ivory.chess.ui.theme.LocalMotionEnabled.current)
            CaptureBurstLayer(state.captureFx, squarePx, plan.captureAtMs)
            ArrowLayer(state.arrows)
        }

        if (showCoordinates) CoordinatesOverlay(theme, whiteAtBottom, rotation)
        BadgeOverlay(state.badge, whiteAtBottom, rotation)
        if (describeSquares) SquareSemantics(state, whiteAtBottom, onSquareTap)

        PromotionOverlay(
            request = state.promotion,
            whiteAtBottom = whiteAtBottom,
            squareDp = squareDp,
            onPick = onPromotionPick,
            onDismiss = onPromotionDismiss,
        )
    }
}

// ------------------------------------------------------------------------------------------------
// Drag state
// ------------------------------------------------------------------------------------------------

@Stable
private class DragController {
    var pieceId by mutableStateOf<Long?>(null)
        private set
    var fromSquare by mutableIntStateOf(-1)
        private set
    var position by mutableStateOf(Offset.Zero)

    /** Where the dragged piece was drawn when released, so it can glide on from there. */
    private var releasedId: Long? = null
    private var releasedAt: Offset = Offset.Zero

    fun start(id: Long, square: Int, at: Offset) {
        pieceId = id
        fromSquare = square
        position = at
    }

    fun release(squarePx: Float, screenUp: Float) {
        releasedId = pieceId
        releasedAt = topLeftFor(position, squarePx, screenUp)
        pieceId = null
        fromSquare = -1
    }

    fun cancel() {
        pieceId = null
        fromSquare = -1
        releasedId = null
    }

    /** A piece was just let go and has not yet glided onto its square. */
    val hasRelease: Boolean get() = releasedId != null

    fun consumeRelease(id: Long): Offset? {
        if (releasedId != id) return null
        releasedId = null
        return releasedAt
    }

    /** Top-left of the dragged piece: centred on the finger, nudged up the screen so it stays visible. */
    fun topLeftFor(finger: Offset, squarePx: Float, screenUp: Float): Offset =
        Offset(finger.x - squarePx / 2f, finger.y - squarePx / 2f + screenUp * squarePx * 0.42f)
}

private fun squareAt(p: Offset, squarePx: Float): Int? {
    if (squarePx <= 0f) return null
    val file = (p.x / squarePx).toInt()
    val row = (p.y / squarePx).toInt()
    if (p.x < 0 || p.y < 0 || file !in 0..7 || row !in 0..7) return null
    return Square.of(file, 7 - row)
}

private fun squareTopLeft(square: Int, squarePx: Float) =
    Offset(Square.file(square) * squarePx, (7 - Square.rank(square)) * squarePx)

private fun squareCenter(square: Int, squarePx: Float) =
    squareTopLeft(square, squarePx) + Offset(squarePx / 2f, squarePx / 2f)

// ------------------------------------------------------------------------------------------------
// Frame & surface
// ------------------------------------------------------------------------------------------------

/** A thin bright line in the frame band along the edge of the player to move. */
private fun DrawScope.drawTurnLine(amount: Float, top: Boolean, color: Color) {
    if (amount <= 0.01f) return
    val band = FrameWidth.toPx()
    val y = if (top) band * 0.5f else size.height - band * 0.5f
    val half = size.width * (0.16f + 0.24f * amount)
    drawLine(
        Brush.horizontalGradient(
            listOf(Color.Transparent, color.copy(alpha = 0.95f * amount), Color.Transparent),
            startX = size.width / 2 - half, endX = size.width / 2 + half,
        ),
        start = Offset(size.width / 2 - half, y), end = Offset(size.width / 2 + half, y),
        strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round,
    )
}

/** A soft bloom of light just outside the edge of the player to move. */
private fun DrawScope.drawTurnBloom(amount: Float, top: Boolean, color: Color) {
    if (amount <= 0.01f) return
    val center = Offset(size.width / 2, if (top) 0f else size.height)
    val radius = size.width * 0.42f
    scale(scaleX = 1f, scaleY = 0.16f, pivot = center) {
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = 0.5f * amount), Color.Transparent), center = center, radius = radius),
            radius = radius, center = center,
        )
    }
}

private fun DrawScope.drawFrame(theme: BoardTheme, grain: ImageBitmap?) {
    val r = CornerRadius(BoardCorner.toPx())
    drawRoundRect(Brush.verticalGradient(listOf(theme.frameEdge, theme.frame)), cornerRadius = r)
    if (grain != null) {
        // The frame of a wooden board is wood too: its grain runs around the board.
        drawRoundRect(
            ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated)),
            cornerRadius = r,
            alpha = 0.55f,
            blendMode = androidx.compose.ui.graphics.BlendMode.Multiply,
        )
    }
    // A fine inlay line where the frame meets the squares.
    val inset = FrameWidth.toPx() - 1.1.dp.toPx()
    drawRoundRect(
        theme.light.copy(alpha = 0.32f),
        topLeft = Offset(inset, inset),
        size = Size(size.width - inset * 2, size.height - inset * 2),
        cornerRadius = CornerRadius((BoardCorner - FrameWidth / 2).toPx() + 1.dp.toPx()),
        style = Stroke(width = 0.8.dp.toPx()),
    )
    // Bevel: bright top edge, dark bottom edge.
    drawRoundRect(
        Brush.verticalGradient(0f to Color.White.copy(alpha = 0.16f), 0.08f to Color.Transparent, 0.92f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f)),
        cornerRadius = r,
        style = Stroke(width = 1.5.dp.toPx()),
    )
}

/**
 * An evaluation gauge sunk into the left frame band: a slim track whose ivory part is White's
 * share of the winning chances, rising from White's side of the board. A notch marks equality.
 */
private fun DrawScope.drawEvalGauge(shown: Float, fromBottom: Float) {
    if (shown <= 0.01f) return
    val band = FrameWidth.toPx()
    val x = band / 2f
    val width = band * 0.66f
    val top = BoardCorner.toPx() * 0.7f
    val bottom = size.height - top
    val length = bottom - top
    val split = bottom - length * fromBottom.coerceIn(0f, 1f)
    val cap = StrokeCap.Round
    // A recessed groove: Black's share is the dark of the groove, White's an ivory inlay.
    drawLine(Color(0xFF07080B).copy(alpha = 0.92f * shown), Offset(x, top), Offset(x, bottom), width + 1.dp.toPx(), cap)
    if (split < bottom - 1f) {
        drawLine(
            Brush.verticalGradient(listOf(Color(0xFFFFFDF8), Color(0xFFE4DCCB)), startY = split, endY = bottom),
            Offset(x, split.coerceAtMost(bottom)), Offset(x, bottom), width, cap, alpha = shown,
        )
    }
    // Equality notch, in the accent of the frame's bevel.
    val mid = top + length / 2f
    drawLine(Color(0xFF8A919D).copy(alpha = 0.85f * shown), Offset(x - width * 0.75f, mid), Offset(x + width * 0.75f, mid), 1.2.dp.toPx())
    // A soft glint where the two shares meet, so the eye finds the edge.
    drawCircle(
        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.5f * shown), Color.Transparent), center = Offset(x, split), radius = band * 1.3f),
        radius = band * 1.3f, center = Offset(x, split),
    )
}

@Composable
private fun BoardSurface(state: BoardState, theme: BoardTheme, squarePx: Float, rotation: State<Float>, drag: DragController) {
    // Present immediately on first show; fade in for each new move after that.
    val lastMoveAlpha = remember { Animatable(1f) }
    var shownLastMove by remember { mutableStateOf(state.lastMove) }
    LaunchedEffect(state.lastMove) {
        if (state.lastMove == shownLastMove) return@LaunchedEffect
        shownLastMove = state.lastMove
        lastMoveAlpha.snapTo(0f)
        if (state.lastMove != null) lastMoveAlpha.animateTo(1f, tween(260, delayMillis = 60))
    }
    val selectionAlpha by animateFloatAsState(if (state.selected != null) 1f else 0f, tween(140), label = "selection")
    val boardPx = (squarePx * 8).toInt().coerceAtLeast(8)
    val surface = remember(theme, boardPx) { BoardTextures.board(theme, boardPx) }

    Canvas(Modifier.fillMaxSize()) {
        val sq = squarePx
        drawImage(surface, dstSize = androidx.compose.ui.unit.IntSize(boardPx, boardPx), filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)

        state.lastMove?.let { (from, to) ->
            for (s in listOf(from, to)) {
                drawRect(theme.lastMove, squareTopLeft(s, sq), Size(sq, sq), alpha = lastMoveAlpha.value)
            }
        }
        state.highlights.forEach { s ->
            drawRect(theme.selection, squareTopLeft(s, sq), Size(sq, sq), alpha = 0.75f)
        }
        state.selected?.let { s ->
            drawRect(theme.selection, squareTopLeft(s, sq), Size(sq, sq), alpha = selectionAlpha)
        }
        state.goodSquare?.let { s -> drawRect(Color(0x8834C77B), squareTopLeft(s, sq), Size(sq, sq)) }
        state.badSquare?.let { s -> drawRect(Color(0x88E5484D), squareTopLeft(s, sq), Size(sq, sq)) }

        // Hover target while dragging.
        if (drag.pieceId != null) {
            squareAt(drag.position, sq)?.let { s ->
                if (s in state.quietTargets || s in state.captureTargets) {
                    val tl = squareTopLeft(s, sq)
                    drawRect(Color.White.copy(alpha = 0.22f), tl, Size(sq, sq))
                    drawRect(Color.White.copy(alpha = 0.65f), tl + Offset(1f, 1f), Size(sq - 2f, sq - 2f), style = Stroke(width = sq * 0.045f))
                }
            }
        }

        // Lighting stays fixed relative to the screen while the board rotates beneath it.
        rotate(-rotation.value) {
            drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), start = Offset.Zero, end = Offset(size.width * 0.7f, size.height * 0.7f)))
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.16f)), center = center, radius = size.maxDimension * 0.75f))
        }
    }

    state.checkSquare?.let { CheckPulse(it, squarePx) }
}

@Composable
private fun CheckPulse(square: Int, squarePx: Float) {
    val transition = rememberInfiniteTransition(label = "check")
    val pulse by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "checkPulse",
    )
    val appear = remember { Animatable(1f) }
    var shownFor by remember { mutableIntStateOf(square) }
    LaunchedEffect(square) {
        if (square == shownFor) return@LaunchedEffect
        shownFor = square
        appear.snapTo(0f)
        appear.animateTo(1f, tween(220))
    }
    Canvas(Modifier.fillMaxSize()) {
        val c = squareCenter(square, squarePx)
        val radius = squarePx * (0.78f + 0.16f * pulse)
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFFFF5A5C),
                0.38f to Color(0xFFE5484D).copy(alpha = 0.75f),
                0.7f to Color(0xFFE5484D).copy(alpha = 0.22f),
                1f to Color.Transparent,
                center = c, radius = radius,
            ),
            radius = radius, center = c, alpha = appear.value * (0.75f + 0.25f * pulse),
        )
    }
}

@Composable
private fun HintLayer(state: BoardState, theme: BoardTheme, squarePx: Float, drag: DragController) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(state.selected, state.quietTargets, state.captureTargets) {
        progress.snapTo(0f)
        if (state.selected != null) progress.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 520f))
    }
    if (state.selected == null) return
    Canvas(Modifier.fillMaxSize()) {
        val p = progress.value
        val dragging = drag.pieceId != null
        for (s in state.quietTargets) {
            drawCircle(theme.hint, radius = squarePx * 0.155f * p, center = squareCenter(s, squarePx), alpha = if (dragging) 0.8f else 1f)
        }
        for (s in state.captureTargets) drawCaptureCorners(squareTopLeft(s, squarePx), squarePx, theme.hint, p)
    }
}

/** Soft corner wedges framing a capturable piece. */
private fun DrawScope.drawCaptureCorners(tl: Offset, sq: Float, color: Color, p: Float) {
    val k = sq * 0.27f * p
    val corners = listOf(
        listOf(tl, tl + Offset(k, 0f), tl + Offset(0f, k)),
        listOf(tl + Offset(sq, 0f), tl + Offset(sq - k, 0f), tl + Offset(sq, k)),
        listOf(tl + Offset(0f, sq), tl + Offset(k, sq), tl + Offset(0f, sq - k)),
        listOf(tl + Offset(sq, sq), tl + Offset(sq - k, sq), tl + Offset(sq, sq - k)),
    )
    for (c in corners) {
        val path = Path().apply {
            moveTo(c[0].x, c[0].y); lineTo(c[1].x, c[1].y); lineTo(c[2].x, c[2].y); close()
        }
        drawPath(path, color.copy(alpha = min(1f, color.alpha * 1.6f)))
    }
}

// ------------------------------------------------------------------------------------------------
// Pieces
// ------------------------------------------------------------------------------------------------

/** Tracks pieces that just left the board so they can dissolve instead of vanishing. */
private class GhostRegistry {
    var lastIds: Map<Long, BoardPiece> = emptyMap()
    val ghosts = LinkedHashMap<Long, BoardPiece>()

    /** How long each ghost holds before it breaks: until the piece taking it arrives. */
    val holds = HashMap<Long, Int>()
    var lastInput: List<BoardPiece>? = null
    var newIds: Set<Long> = emptySet()
    var batchEntrance = false
}

/**
 * The choreography of one board change: which pieces set off late (the rook behind the king
 * when castling) and when a captured piece is reached (so it breaks as the taker lands, not
 * as it sets off).
 */
private class MotionPlan(val startDelays: Map<Long, Int> = emptyMap(), val captureAtMs: Int = 0)

private class MotionMemory {
    var input: List<BoardPiece>? = null
    var plan = MotionPlan()
}

@Composable
private fun rememberMotionPlan(pieces: List<BoardPiece>, drag: DragController, pace: Float): MotionPlan {
    val memory = remember { MotionMemory() }
    val previous = memory.input
    if (previous !== pieces) {
        memory.input = pieces
        memory.plan = if (previous == null) MotionPlan() else planMotion(previous, pieces, drag.hasRelease, pace)
    }
    return memory.plan
}

private fun planMotion(previous: List<BoardPiece>, pieces: List<BoardPiece>, dropped: Boolean, pace: Float): MotionPlan {
    val before = previous.associateBy { it.id }
    val moved = pieces.mapNotNull { p -> before[p.id]?.takeIf { it.square != p.square }?.let { p to it.square } }
    val delays = HashMap<Long, Int>()
    val castlingKing = moved.firstOrNull { (p, from) ->
        Piece.type(p.piece) == Piece.KING && kotlin.math.abs(Square.file(p.square) - Square.file(from)) == 2
    }
    if (castlingKing != null) {
        moved.filter { (p, _) -> Piece.type(p.piece) == Piece.ROOK && Piece.color(p.piece) == Piece.color(castlingKing.first.piece) }
            .forEach { (p, _) -> delays[p.id] = PieceMotion.castleRookDelayMs(pace) }
    }
    val longest = moved.filter { it.first.id !in delays }.maxOfOrNull { (p, from) -> PieceMotion.travelMs(from, p.square, pace) } ?: 0
    // A dropped piece is already on its square: the capture happens at once.
    val captureAt = if (dropped) 40 else (longest * 0.82f).toInt()
    return MotionPlan(delays, captureAt)
}

@Composable
private fun PiecesLayer(
    state: BoardState,
    plan: MotionPlan,
    squarePx: Float,
    squareDp: Dp,
    rotation: State<Float>,
    drag: DragController,
    faceToFace: Boolean,
    whiteAtBottom: Boolean,
    screenUp: Float,
    entrance: Boolean,
) {
    val registry = remember { GhostRegistry() }
    var ghostVersion by remember { mutableIntStateOf(0) }
    if (registry.lastInput !== state.pieces) {
        val current = state.pieces.associateBy { it.id }
        registry.lastIds.values.filter { it.id !in current }.forEach {
            registry.ghosts[it.id] = it
            registry.holds[it.id] = plan.captureAtMs
        }
        current.keys.forEach { registry.ghosts.remove(it) }
        val firstShow = registry.lastInput == null
        val newIds = if (firstShow && !entrance) emptySet() else current.keys - registry.lastIds.keys
        registry.batchEntrance = newIds.size > 4
        registry.newIds = newIds
        registry.lastIds = current
        registry.lastInput = state.pieces
    }
    val ghosts = remember(state.pieces, ghostVersion) { registry.ghosts.values.toList() }

    val topColor = if (whiteAtBottom) Piece.BLACK else Piece.WHITE

    Box(Modifier.fillMaxSize()) {
        for (p in state.pieces) {
            key(p.id) {
                val entranceDelay = when {
                    p.id !in registry.newIds -> -1
                    registry.batchEntrance -> entranceDelayFor(p.square)
                    else -> 0
                }
                PieceView(
                    piece = p,
                    squarePx = squarePx,
                    squareDp = squareDp,
                    rotation = rotation,
                    drag = drag,
                    selected = state.selected == p.square,
                    toppled = state.toppledKing == p.square,
                    upsideDown = faceToFace && Piece.color(p.piece) == topColor,
                    entranceDelayMs = entranceDelay,
                    startDelayMs = plan.startDelays[p.id] ?: 0,
                    shakeId = state.shake?.takeIf { it.square == p.square }?.id,
                    screenUp = screenUp,
                )
            }
        }
        for (g in ghosts) {
            key("ghost-${g.id}") {
                GhostPiece(g, squarePx, squareDp, rotation, upsideDown = faceToFace && Piece.color(g.piece) == topColor, holdMs = registry.holds[g.id] ?: 0) {
                    registry.ghosts.remove(g.id)
                    registry.holds.remove(g.id)
                    ghostVersion++
                }
            }
        }
    }
}

/** Cascading set-up: back ranks first, sweeping across the files. */
private fun entranceDelayFor(square: Int): Int {
    val rank = Square.rank(square)
    val depth = if (rank < 4) rank else 7 - rank
    return depth * 70 + Square.file(square) * 28
}

/**
 * One flight: where it started, where it lands, how high the piece is carried (0..1) and how far
 * along it is. Path and progress change together, in one step, so no frame can show a piece at
 * the old path's end.
 */
private class Flight(var from: Offset, var to: Offset, var arc: Float = 0f) {
    val t = mutableFloatStateOf(1f)
    val flying = mutableStateOf(false)

    fun at(): Offset = lerp(from, to, t.floatValue)
}

/** What a piece looked like before it changed (promotion), and how many times it has changed. */
private class Appearance(var current: Int) {
    var before = current
    var changes = 0
}

@Composable
private fun PieceView(
    piece: BoardPiece,
    squarePx: Float,
    squareDp: Dp,
    rotation: State<Float>,
    drag: DragController,
    selected: Boolean,
    toppled: Boolean,
    upsideDown: Boolean,
    entranceDelayMs: Int,
    startDelayMs: Int,
    shakeId: Long?,
    screenUp: Float,
) {
    val target = squareTopLeft(piece.square, squarePx)
    val isDragged = drag.pieceId == piece.id
    val pace = app.ivory.chess.ui.theme.LocalPiecePace.current
    val motion = app.ivory.chess.ui.theme.LocalMotionEnabled.current
    val currentStartDelay by rememberUpdatedState(startDelayMs)

    // ---- Travel: a carried arc from square to square.
    val flight = remember { Flight(target, target) }
    val landing = remember { Animatable(0f) }

    LaunchedEffect(squarePx) {
        flight.from = target
        flight.to = target
        flight.t.floatValue = 1f
    }
    LaunchedEffect(target, isDragged) {
        if (isDragged) return@LaunchedEffect
        val released = drag.consumeRelease(piece.id)
        val start = released ?: flight.at()
        val squares = (start - target).getDistance() / squarePx.coerceAtLeast(1f)
        if (squares < 0.01f || !motion) {
            flight.from = target
            flight.to = target
            flight.t.floatValue = 1f
            flight.flying.value = false
            return@LaunchedEffect
        }
        // Path and progress change in one step.
        flight.from = start
        flight.to = target
        flight.t.floatValue = 0f
        flight.flying.value = true
        try {
            if (released != null) {
                // Let go over (or near) the square: it simply settles in, already in the hand.
                flight.arc = 0f
                animate(0f, 1f, animationSpec = tween(PieceMotion.settleMs(squares, pace), easing = FastOutSlowInEasing)) { v, _ -> flight.t.floatValue = v }
            } else {
                flight.arc = 0f
                if (currentStartDelay > 0) delay(currentStartDelay.toLong())
                val knight = Piece.type(piece.piece) == Piece.KNIGHT && squares in 2.1f..2.4f
                // Carried a little higher the further it goes; a knight hops.
                flight.arc = if (knight) 1f else (0.3f + 0.07f * squares).coerceAtMost(0.62f)
                animate(0f, 1f, animationSpec = tween(PieceMotion.travelMs(squares, pace), easing = PieceMotion.Easing)) { v, _ -> flight.t.floatValue = v }
            }
        } finally {
            flight.flying.value = false
        }
        // Touch down: the felt meets the board.
        landing.snapTo(1f)
        landing.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 900f))
    }

    // ---- Appearing (set-up cascade).
    val appear = remember { Animatable(if (entranceDelayMs < 0) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (entranceDelayMs >= 0) {
            delay(entranceDelayMs.toLong())
            appear.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 380f))
        }
    }

    // ---- Becoming something else (promotion): once it lands, the pawn turns into its new piece.
    val look = remember { Appearance(piece.piece) }
    if (look.current != piece.piece) {
        look.before = look.current
        look.current = piece.piece
        look.changes++
    }
    val morph = remember(look.changes) { Animatable(if (look.changes == 0 || !motion) 1f else 0f) }
    LaunchedEffect(look.changes) {
        if (look.changes == 0 || !motion) return@LaunchedEffect
        snapshotFlow { flight.flying.value || flight.t.floatValue < 1f }.first { !it }
        morph.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
    }

    // ---- Refusing (illegal move): a quick shake of the head.
    val shake = remember { Animatable(1f) }
    LaunchedEffect(shakeId) {
        if (shakeId == null || !motion) return@LaunchedEffect
        shake.snapTo(0f)
        shake.animateTo(1f, tween(380, easing = LinearEasing))
    }

    val lift by animateFloatAsState(
        targetValue = if (isDragged) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "lift",
    )
    val pop by animateFloatAsState(
        targetValue = if (selected && !isDragged) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 650f),
        label = "pop",
    )
    val topple = remember { Animatable(0f) }
    LaunchedEffect(toppled) {
        if (toppled) {
            delay(420)
            topple.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 120f))
        } else {
            topple.snapTo(0f)
        }
    }
    val moving = flight.flying.value
    // The piece's own "up" on screen (pieces turned to face the far player rise the other way).
    val pieceUp = if (upsideDown) -screenUp else screenUp

    Box(
        Modifier
            .size(squareDp)
            .zIndex(if (isDragged) 10f else if (moving) 5f else 1f)
            .graphicsLayer {
                val t = flight.t.floatValue
                val air = flight.arc * sin(t * PI.toFloat())
                val tl = if (isDragged) drag.topLeftFor(drag.position, squarePx, screenUp) else lerp(flight.from, flight.to, t)
                val a = appear.value
                val sh = shake.value
                val wiggle = if (sh < 1f) sin(sh * 6f * PI.toFloat()) * (1f - sh) * squarePx * 0.075f else 0f
                translationX = tl.x + wiggle
                translationY = tl.y + screenUp * squarePx * 0.35f * (1f - a) + pieceUp * squarePx * 0.17f * air
                val s = pop * (1f + 0.15f * lift) * (1f + 0.07f * air) * (0.72f + 0.28f * a)
                scaleX = s
                scaleY = s
                alpha = a.coerceIn(0f, 1f)
                // Counter-rotate about the centre so the piece stays upright inside its own square.
                transformOrigin = TransformOrigin.Center
                rotationZ = -rotation.value + if (upsideDown) 180f else 0f
            },
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // A checkmated king topples over its base; a landing piece settles onto it.
                    transformOrigin = TransformOrigin(0.5f, 0.86f - PieceAtlas.centring(Piece.type(piece.piece)))
                    rotationZ = -82f * topple.value
                    val l = landing.value
                    scaleX = 1f + 0.012f * l
                    scaleY = 1f - 0.022f * l
                },
        ) {
            val air = flight.arc * sin(flight.t.floatValue * PI.toFloat())
            // The shadow stays on the board while the piece is carried above it.
            val ground = squarePx * 0.17f * air
            val carried = maxOf(lift, air * 0.75f)
            val m = morph.value
            if (m >= 1f) {
                drawPiece(piece.piece, lift = carried, groundOffset = ground)
            } else {
                val glow = sin(m * PI.toFloat())
                if (glow > 0f) {
                    drawCircle(
                        Brush.radialGradient(listOf(Color(0xFFFFF1CF).copy(alpha = 0.55f * glow), Color.Transparent)),
                        radius = size.minDimension * 0.62f,
                        center = Offset(size.width / 2f, size.height * 0.55f),
                    )
                }
                val swell = 1f + 0.1f * glow
                scale(swell, pivot = Offset(size.width / 2f, size.height * (0.86f - PieceAtlas.centring(Piece.type(piece.piece))))) {
                    drawPiece(look.before, lift = carried, groundOffset = ground, alpha = 1f - m)
                    drawPiece(piece.piece, lift = carried, groundOffset = ground, alpha = m, shadow = false)
                }
            }
        }
    }
}

@Composable
private fun GhostPiece(
    piece: BoardPiece,
    squarePx: Float,
    squareDp: Dp,
    rotation: State<Float>,
    upsideDown: Boolean,
    holdMs: Int,
    onFinished: () -> Unit,
) {
    val fade = remember { Animatable(1f) }
    val finished by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        // Stand until the capturing piece arrives, then give way.
        delay(holdMs.toLong().coerceAtLeast(0L))
        fade.animateTo(0f, tween(200, easing = FastOutSlowInEasing))
        finished()
    }
    val tl = squareTopLeft(piece.square, squarePx)
    Box(
        Modifier
            .size(squareDp)
            .zIndex(0.5f)
            .graphicsLayer {
                translationX = tl.x
                translationY = tl.y
                val s = 0.7f + 0.3f * fade.value
                scaleX = s
                scaleY = s
                alpha = fade.value
                rotationZ = -rotation.value + if (upsideDown) 180f else 0f
            },
    ) {
        Canvas(Modifier.fillMaxSize()) { drawPiece(piece.piece, shadow = fade.value >= 1f) }
    }
}

// ------------------------------------------------------------------------------------------------
// Effects, arrows, coordinates, promotion
// ------------------------------------------------------------------------------------------------

private class Shard(val angle: Float, val speed: Float, val size: Float, val spin: Float)

@Composable
private fun CaptureBurstLayer(fx: CaptureFx?, squarePx: Float, delayMs: Int) {
    if (fx == null) return
    val progress = remember(fx.id) { Animatable(0f) }
    val startAt = remember(fx.id) { delayMs }
    val shards = remember(fx.id) {
        val rnd = Random(fx.id)
        List(16) { Shard(rnd.nextFloat() * 6.283f, 0.55f + rnd.nextFloat() * 0.75f, 0.035f + rnd.nextFloat() * 0.05f, rnd.nextFloat() * 4f - 2f) }
    }
    // The burst comes as the capturing piece lands, not as it sets off.
    LaunchedEffect(fx.id) { progress.animateTo(1f, tween(620, delayMillis = startAt.coerceAtLeast(30), easing = LinearEasing)) }
    val tone = if (Piece.color(fx.capturedPiece) == Piece.WHITE) Color(0xFFFFF6E6) else Color(0xFF2A2E36)
    Canvas(Modifier.fillMaxSize()) {
        val t = progress.value
        if (t <= 0f || t >= 1f) return@Canvas
        val c = squareCenter(fx.square, squarePx)
        val ease = 1f - (1f - t) * (1f - t) * (1f - t)
        // Shockwave ring.
        drawCircle(
            Color(0xFFF3D9A4).copy(alpha = (1f - t) * 0.7f),
            radius = squarePx * (0.3f + 0.75f * ease), center = c,
            style = Stroke(width = squarePx * 0.06f * (1f - t)),
        )
        for (s in shards) {
            val d = squarePx * s.speed * ease
            val p = c + Offset(cos(s.angle) * d, sin(s.angle) * d + squarePx * 0.25f * t * t)
            val r = squarePx * s.size * (1f - t * 0.6f)
            rotate(s.spin * 180f * t, p) {
                drawRect(tone.copy(alpha = 1f - t), p - Offset(r, r), Size(r * 2f, r * 2f))
            }
        }
    }
}

@Composable
private fun ArrowLayer(arrows: List<BoardArrow>) {
    if (arrows.isEmpty()) return
    // Arrows draw themselves out from their origin, unless motion is reduced.
    val motion = app.ivory.chess.ui.theme.LocalMotionEnabled.current
    val progress = remember(arrows) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(arrows) { progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
    Canvas(Modifier.fillMaxSize()) {
        val sq = size.width / 8f
        for (a in arrows) {
            val color = when (a.kind) {
                ArrowKind.ACCENT -> Color(0xE6E0A84E)
                ArrowKind.BEST -> MoveQuality.BEST.tint.copy(alpha = 0.86f)
            }
            val start = squareCenter(a.from, sq)
            val fullEnd = squareCenter(a.to, sq)
            val dir = fullEnd - start
            val len = dir.getDistance()
            if (len < 1f) continue
            val unit = dir / len
            val end = start + unit * (len - sq * 0.12f) * progress.value
            val head = sq * 0.36f
            val shaftEnd = end - unit * head * 0.8f
            drawLine(color, start + unit * sq * 0.18f, shaftEnd, strokeWidth = sq * 0.17f, cap = StrokeCap.Round)
            val normal = Offset(-unit.y, unit.x)
            val path = Path().apply {
                moveTo(end.x, end.y)
                val b = end - unit * head
                lineTo(b.x + normal.x * head * 0.62f, b.y + normal.y * head * 0.62f)
                lineTo(b.x - normal.x * head * 0.62f, b.y - normal.y * head * 0.62f)
                close()
            }
            drawPath(path, color)
        }
    }
}

@Composable
private fun CoordinatesOverlay(theme: BoardTheme, whiteAtBottom: Boolean, rotation: State<Float>) {
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val style = TextStyle(fontFamily = app.ivory.chess.ui.theme.IvoryFonts.Text, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
    Canvas(Modifier.fillMaxSize()) {
        val target = if (whiteAtBottom) 0f else 180f
        val settle = (1f - abs(rotation.value - target) / 60f).coerceIn(0f, 1f)
        if (settle <= 0f) return@Canvas
        val sq = size.width / 8f
        val pad = sq * 0.08f
        // Keep labels clear of the rounded outer corners.
        val cornerInset = sq * 0.1f
        for (col in 0 until 8) {
            val file = if (whiteAtBottom) col else 7 - col
            val rank = if (whiteAtBottom) 0 else 7
            val s = Square.of(file, rank)
            val color = if (Square.isLight(s)) theme.coordinateOnLight else theme.coordinateOnDark
            val layout = measurer.measure("${'a' + file}", style.copy(color = color))
            val inset = if (col == 7) cornerInset else 0f
            drawText(layout, topLeft = Offset((col + 1) * sq - layout.size.width - pad - inset, size.height - layout.size.height - pad * 0.6f), alpha = settle)
        }
        for (row in 0 until 8) {
            val rank = if (whiteAtBottom) 7 - row else row
            val file = if (whiteAtBottom) 0 else 7
            val s = Square.of(file, rank)
            val color = if (Square.isLight(s)) theme.coordinateOnLight else theme.coordinateOnDark
            val layout = measurer.measure("${rank + 1}", style.copy(color = color))
            drawText(layout, topLeft = Offset(pad, row * sq + pad * 0.6f), alpha = settle)
        }
    }
}

/**
 * The review badge, drawn in screen space so it stays upright and in the square's top-right
 * corner whichever way the board faces. It pops in for every newly reviewed move.
 */
@Composable
private fun BadgeOverlay(badge: SquareBadge?, whiteAtBottom: Boolean, rotation: State<Float>) {
    val measurer = rememberTextMeasurer(cacheSize = 8)
    val pop = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(badge) }
    val motion = app.ivory.chess.ui.theme.LocalMotionEnabled.current
    LaunchedEffect(badge) {
        if (badge == null) {
            pop.animateTo(0f, tween(120))
            shown = null
            return@LaunchedEffect
        }
        shown = badge
        if (!motion) {
            pop.snapTo(1f)
            return@LaunchedEffect
        }
        pop.snapTo(0f)
        delay(140) // let the piece land first
        pop.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = 520f))
    }
    val b = shown ?: return
    Canvas(Modifier.fillMaxSize()) {
        val target = if (whiteAtBottom) 0f else 180f
        val settle = (1f - abs(rotation.value - target) / 40f).coerceIn(0f, 1f)
        val p = pop.value
        if (settle <= 0f || p <= 0f) return@Canvas
        val sq = size.width / 8f
        val col = if (whiteAtBottom) Square.file(b.square) else 7 - Square.file(b.square)
        val row = if (whiteAtBottom) 7 - Square.rank(b.square) else Square.rank(b.square)
        val center = Offset(col * sq + sq * 0.84f, row * sq + sq * 0.16f)
        scale(p, pivot = center) {
            drawQualityBadge(b.quality, center, sq * 0.19f, measurer, alpha = settle * p.coerceAtMost(1f))
        }
    }
}

/**
 * Invisible nodes for accessibility services: every square announces its name, its piece and
 * its state ("selected", "legal move", "last move"), and double-tapping it acts like a tap.
 */
@Composable
private fun SquareSemantics(state: BoardState, whiteAtBottom: Boolean, onSquareTap: (Int) -> Unit) {
    val tap by rememberUpdatedState(onSquareTap)
    val occupant = remember(state.pieces) { IntArray(64).also { b -> state.pieces.forEach { b[it.square] = it.piece } } }
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
        for (row in 0 until 8) {
            androidx.compose.foundation.layout.Row(Modifier.weight(1f).fillMaxSize()) {
                for (col in 0 until 8) {
                    val square = if (whiteAtBottom) Square.of(col, 7 - row) else Square.of(7 - col, row)
                    val piece = occupant[square]
                    val description = buildString {
                        append(Square.name(square))
                        append(", ")
                        append(if (piece == Piece.NONE) "empty" else "${Piece.colorName(Piece.color(piece)).lowercase()} ${pieceName(piece)}")
                    }
                    val status = listOfNotNull(
                        "selected".takeIf { state.selected == square },
                        "capture".takeIf { square in state.captureTargets },
                        "legal move".takeIf { square in state.quietTargets },
                        "in check".takeIf { state.checkSquare == square },
                        "last move".takeIf { state.lastMove?.let { (f, t) -> square == f || square == t } == true },
                        state.badge?.takeIf { it.square == square }?.quality?.label,
                    ).joinToString(", ")
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .semantics {
                                contentDescription = description
                                if (status.isNotEmpty()) stateDescription = status
                                role = Role.Button
                                onClick { tap(square); true }
                            },
                    )
                }
            }
        }
    }
}

private fun pieceName(piece: Int): String = when (Piece.type(piece)) {
    Piece.PAWN -> "pawn"
    Piece.KNIGHT -> "knight"
    Piece.BISHOP -> "bishop"
    Piece.ROOK -> "rook"
    Piece.QUEEN -> "queen"
    else -> "king"
}

@Composable
private fun PromotionOverlay(
    request: PromotionRequest?,
    whiteAtBottom: Boolean,
    squareDp: Dp,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    // Keep showing the last request while the overlay fades out.
    val lastRequest = remember { arrayOfNulls<PromotionRequest>(1) }
    if (request != null) lastRequest[0] = request
    AnimatedVisibility(visible = request != null, enter = fadeIn(tween(160)), exit = fadeOut(tween(140))) {
        val req = lastRequest[0] ?: return@AnimatedVisibility
        val col = if (whiteAtBottom) Square.file(req.to) else 7 - Square.file(req.to)
        val row = if (whiteAtBottom) 7 - Square.rank(req.to) else Square.rank(req.to)
        val downward = row == 0
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        ) {
            Piece.PROMOTION_TYPES.forEachIndexed { i, type ->
                val r = if (downward) row + i else row - i
                val appear = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    delay(i * 45L)
                    appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 600f))
                }
                Box(
                    Modifier
                        .offset { IntOffset((col * squareDp.toPx()).toInt(), (r * squareDp.toPx()).toInt()) }
                        .size(squareDp)
                        .graphicsLayer {
                            scaleX = 0.6f + 0.4f * appear.value
                            scaleY = 0.6f + 0.4f * appear.value
                            alpha = appear.value
                        }
                        .padding(2.dp)
                        .shadow(10.dp, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFDFBF6), Color(0xFFE7E0D2))))
                        .semantics { contentDescription = "Promote to ${pieceName(type)}" }
                        .clickable { onPick(type) }
                        .padding(3.dp),
                ) {
                    PieceGlyph(Piece.of(req.color, type), Modifier.fillMaxSize(), shadow = true, centred = true)
                }
            }
        }
    }
}
