package app.ivory.chess.ui.tour

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ivory.chess.ui.components.PrimaryButton
import app.ivory.chess.ui.components.pressable
import app.ivory.chess.ui.theme.Ivory
import app.ivory.chess.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** One stop on a tour: what to point at ([target], or nothing for a general note) and what to say. */
data class TourStep(val target: String?, val title: String, val body: String)

/** A guided tour of one screen. [id] is remembered once it has been seen or skipped. */
data class Tour(val id: String, val steps: List<TourStep>)

/**
 * Runs guided tours. Screens mark what can be pointed at with [tourTarget] and [offer] their
 * tour; one plays at a time, each at most once, and every one can be skipped.
 */
@OptIn(ExperimentalFoundationApi::class)
@Stable
class TourController(
    private val isSeen: (String) -> Boolean,
    private val markSeen: (String) -> Unit,
) {
    internal val targets = mutableStateMapOf<String, Rect>()
    internal val requesters = HashMap<String, BringIntoViewRequester>()
    private val queue = ArrayDeque<Tour>()

    var active by mutableStateOf<Tour?>(null)
        private set
    var index by mutableIntStateOf(0)
        private set

    /** Plays [tour] if it has not been seen; waits its turn if another tour is playing. */
    fun offer(tour: Tour) {
        if (isSeen(tour.id) || active?.id == tour.id || queue.any { it.id == tour.id }) return
        if (active == null) start(tour) else queue.addLast(tour)
    }

    private fun start(tour: Tour) {
        // Only what is actually on screen can be pointed at.
        val steps = tour.steps.filter { it.target == null || targets.containsKey(it.target) }
        if (steps.isEmpty()) {
            markSeen(tour.id)
            return
        }
        index = 0
        active = tour.copy(steps = steps)
    }

    fun next() {
        val t = active ?: return
        if (index < t.steps.lastIndex) index++ else finish()
    }

    fun back() {
        if (index > 0) index--
    }

    fun skip() = finish()

    /** Shows [tour] at [step] as is, for previews and snapshots. */
    internal fun preview(tour: Tour, step: Int) {
        active = tour
        index = step
    }

    private fun finish() {
        active?.let { markSeen(it.id) }
        active = null
        index = 0
        queue.removeFirstOrNull()?.let { offer(it) }
    }
}

val LocalTour = staticCompositionLocalOf<TourController?> { null }

/** Lets the tour point at this element (and scroll it into view) as [id]. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tourTarget(id: String): Modifier = composed {
    val tour = LocalTour.current ?: return@composed this
    val requester = remember { BringIntoViewRequester() }
    DisposableEffect(tour, id) {
        tour.requesters[id] = requester
        onDispose {
            tour.requesters.remove(id)
            tour.targets.remove(id)
        }
    }
    this
        .bringIntoViewRequester(requester)
        .onGloballyPositioned { coordinates ->
            val r = coordinates.boundsInRoot()
            if (tour.targets[id] != r) tour.targets[id] = r
        }
}

/**
 * The tour's layer, above everything: the page dims, a spotlight opens on the element being
 * explained (gliding from one to the next), and a card says what it is and what it can do.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TourOverlay(controller: TourController) {
    val tour = controller.active ?: return
    val step = tour.steps.getOrNull(controller.index) ?: return
    val colors = Ivory.colors
    val motion = LocalMotionEnabled.current
    val density = LocalDensity.current
    BackHandler(onBack = controller::skip)

    // Scroll the element into view before pointing at it.
    LaunchedEffect(step) {
        step.target?.let { controller.requesters[it]?.bringIntoView() }
    }
    val target = step.target?.let { controller.targets[it] }
    val pad = with(density) { 8.dp.toPx() }
    val goal = target?.let { Rect(it.left - pad, it.top - pad, it.right + pad, it.bottom + pad) }

    // The spotlight glides between targets.
    val spot = remember { Animatable(if (goal != null && !motion) 1f else 0f) }
    val left = remember { Animatable(goal?.left ?: 0f) }
    val top = remember { Animatable(goal?.top ?: 0f) }
    val right = remember { Animatable(goal?.right ?: 0f) }
    val bottom = remember { Animatable(goal?.bottom ?: 0f) }
    LaunchedEffect(goal) {
        if (goal == null) {
            spot.animateTo(0f, tween(220))
            return@LaunchedEffect
        }
        val spec = spring<Float>(dampingRatio = 0.86f, stiffness = 260f)
        if (spot.value == 0f || !motion) {
            left.snapTo(goal.left); top.snapTo(goal.top); right.snapTo(goal.right); bottom.snapTo(goal.bottom)
        } else {
            launch { left.animateTo(goal.left, spec) }
            launch { top.animateTo(goal.top, spec) }
            launch { right.animateTo(goal.right, spec) }
            launch { bottom.animateTo(goal.bottom, spec) }
        }
        if (motion) spot.animateTo(1f, tween(260)) else spot.snapTo(1f)
    }
    val scrim by animateFloatAsState(1f, tween(320), label = "scrim")
    val pulse = rememberInfiniteTransition(label = "tourPulse")
    val glow by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "glow")

    Box(
        Modifier
            .fillMaxSize()
            // The page beneath is for looking at, not touching, while the tour speaks.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } },
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.68f * scrim))
            // Without motion the spotlight simply stands on its target.
            val shown = if (motion) spot.value else if (goal != null) 1f else 0f
            if (shown > 0f) {
                val hole = if (motion || goal == null) Rect(left.value, top.value, right.value, bottom.value) else goal
                val tl = hole.topLeft
                val sz = hole.size
                val r = CornerRadius(20.dp.toPx())
                drawRoundRect(Color.Black, tl, sz, r, alpha = shown, blendMode = BlendMode.Clear)
                val grow = if (motion) 3.dp.toPx() * glow else 0f
                drawRoundRect(
                    colors.accent.copy(alpha = (0.9f - 0.5f * glow) * shown),
                    Offset(tl.x - grow, tl.y - grow), Size(sz.width + grow * 2, sz.height + grow * 2), CornerRadius(r.x + grow),
                    style = Stroke(2.dp.toPx()),
                )
            }
        }

        // The card sits beside the spotlight: below it when it fits (and the target is high on
        // the page), else above, else pinned to the bottom edge over a target too tall to clear.
        val insetTop = WindowInsets.systemBars.getTop(density)
        val insetBottom = WindowInsets.systemBars.getBottom(density)
        Layout(
            content = { Box(Modifier.padding(horizontal = 16.dp)) { TourCard(tour, controller.index, step, controller) } },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val card = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val gap = 14.dp.roundToPx()
            val upper = insetTop + 12.dp.roundToPx()
            val lower = h - insetBottom - 12.dp.roundToPx()
            val y = if (goal == null) {
                (h - card.height) / 2
            } else {
                val belowY = goal.bottom.roundToInt() + gap
                val aboveY = goal.top.roundToInt() - gap - card.height
                val fitsBelow = belowY + card.height <= lower
                val fitsAbove = aboveY >= upper
                when {
                    fitsBelow && (!fitsAbove || goal.center.y < h * 0.52f) -> belowY
                    fitsAbove -> aboveY
                    else -> lower - card.height
                }
            }
            layout(w, h) { card.place((w - card.width) / 2, y) }
        }
    }
}

@Composable
private fun TourCard(tour: Tour, index: Int, step: TourStep, controller: TourController) {
    val colors = Ivory.colors
    Column(
        Modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .shadow(28.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceRaised)
            .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .padding(18.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        AnimatedContent(
            targetState = index to step,
            contentKey = { it.first },
            transitionSpec = { (fadeIn(tween(220, delayMillis = 60)) + slideInVertically { it / 8 }) togetherWith fadeOut(tween(120)) },
            label = "tourStep",
        ) { (i, s) ->
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1} OF ${tour.steps.size}", style = MaterialTheme.typography.labelSmall, color = colors.accent, modifier = Modifier.weight(1f))
                    // Progress pips.
                    Row {
                        repeat(tour.steps.size) { k ->
                            Box(
                                Modifier
                                    .padding(start = 3.dp)
                                    .width(if (k == i) 14.dp else 5.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (k <= i) colors.accent else colors.textTertiary.copy(alpha = 0.3f)),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(s.title, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                Spacer(Modifier.height(6.dp))
                Text(s.body, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Skip tour",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .pressable(onClick = controller::skip)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
            )
            Spacer(Modifier.weight(1f))
            if (index > 0) {
                Text(
                    "Back",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .pressable(onClick = controller::back)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            PrimaryButton(if (index == tour.steps.lastIndex) "Done" else "Next", Modifier.height(44.dp), onClick = controller::next)
        }
    }
}
