package app.ivory.chess.ui.nav

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.ExperimentalTransitionApi
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset

/** Every page of the app. */
sealed interface Route {
    val key: String

    data object Home : Route { override val key = "home" }
    data object BotSetup : Route { override val key = "bot-setup" }
    data object FriendSetup : Route { override val key = "friend-setup" }
    data object Game : Route { override val key = "game" }
    data object Learn : Route { override val key = "learn" }
    data object Settings : Route { override val key = "settings" }
    /** A lesson, opened at [step] (the puzzle of the day opens straight onto its puzzle). */
    data class Lesson(val id: String, val step: Int = 0) : Route { override val key = if (step == 0) "lesson:$id" else "lesson:$id@$step" }
    data object Profile : Route { override val key = "profile" }

    /** A finished game from the archive, reopened for review. */
    data class Archive(val id: Long) : Route { override val key = "archive:$id" }

    companion object {
        fun decode(key: String): Route = when {
            key.startsWith("lesson:") -> key.removePrefix("lesson:").split('@').let { Lesson(it[0], it.getOrNull(1)?.toIntOrNull() ?: 0) }
            key.startsWith("archive:") -> key.removePrefix("archive:").toLongOrNull()?.let { Archive(it) } ?: Home
            else -> listOf(Home, BotSetup, FriendSetup, Game, Learn, Settings, Profile).firstOrNull { it.key == key } ?: Home
        }
    }
}

/** A minimal back stack. Survives configuration changes and process death. */
@Stable
class Navigator(initial: List<Route>) {
    var stack by mutableStateOf(initial)
        private set

    /** True while the last change moved backwards (drives the transition direction). */
    var isPop by mutableStateOf(false)
        private set

    val current: Route get() = stack.last()
    val canPop: Boolean get() = stack.size > 1

    /** The page under the current one: where Back leads. */
    val previous: Route? get() = stack.getOrNull(stack.size - 2)

    /** Opens [route]. A page is only ever in the stack once: visited again, it moves to the top. */
    fun push(route: Route) {
        if (current == route) return
        isPop = false
        stack = stack - route + route
    }

    /** Replaces the current page, e.g. setup -> game, so Back skips the setup page. */
    fun replace(route: Route) {
        isPop = false
        stack = stack.dropLast(1) - route + route
    }

    /** Back to the first page, e.g. to replay the home tour. */
    fun popToRoot() {
        if (stack.size <= 1) return
        isPop = true
        stack = listOf(stack.first())
    }

    fun pop(): Boolean {
        if (!canPop) return false
        isPop = true
        stack = stack.dropLast(1)
        return true
    }

    companion object {
        val Saver: Saver<Navigator, List<String>> = Saver(
            save = { nav -> nav.stack.map { it.key } },
            restore = { keys -> Navigator(keys.map(Route::decode).ifEmpty { listOf(Route.Home) }) },
        )
    }
}

private fun Modifier.ignoreTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

@Composable
fun rememberNavigator(): Navigator = rememberSaveable(saver = Navigator.Saver) { Navigator(listOf(Route.Home)) }

private val pageSpring = spring<IntOffset>(dampingRatio = 0.92f, stiffness = 420f)

private fun forward(): ContentTransform =
    (slideInHorizontally(pageSpring) { it / 3 } + fadeIn(tween(260, delayMillis = 40))) togetherWith
        (slideOutHorizontally(pageSpring) { -it / 8 } + fadeOut(tween(180)) + scaleOut(tween(260), targetScale = 0.97f))

private fun backward(): ContentTransform =
    (slideInHorizontally(pageSpring) { -it / 8 } + fadeIn(tween(260, delayMillis = 40)) + scaleIn(tween(260), initialScale = 0.97f)) togetherWith
        (slideOutHorizontally(pageSpring) { it / 3 } + fadeOut(tween(180)))

/**
 * Renders the current page with direction-aware transitions. Each page keeps its saved UI state
 * (scroll positions, selected tabs) while it is in the back stack.
 *
 * Back is predictive: while the system back gesture is in progress, the page transition is
 * scrubbed in step with the finger, so the previous page is already in view. Letting go
 * completes the transition; cancelling springs it back. Button and key presses simply pop.
 */
@OptIn(ExperimentalTransitionApi::class)
@Composable
fun NavHost(navigator: Navigator, modifier: Modifier = Modifier, content: @Composable (Route) -> Unit) {
    val holder = rememberSaveableStateHolder()
    val seekable = remember { SeekableTransitionState(navigator.current) }
    val transition = rememberTransition(seekable, label = "nav")
    val scope = rememberCoroutineScope()
    var gestureBack by remember { mutableStateOf(false) }

    // Every change of page (push, replace, pop, or a committed back gesture) settles here.
    LaunchedEffect(navigator.current) {
        if (seekable.currentState != navigator.current || seekable.targetState != navigator.current) {
            seekable.animateTo(navigator.current)
        }
    }

    PredictiveBackHandler(enabled = navigator.canPop) { progress ->
        val leaving = navigator.current
        val previous = navigator.previous
        if (previous == null) {
            progress.collect { }
            return@PredictiveBackHandler
        }
        gestureBack = true
        try {
            progress.collect { event -> seekable.seekTo(event.progress, targetState = previous) }
            if (navigator.pop()) holder.removeState(leaving.key)
        } catch (cancelled: CancellationException) {
            // The gesture was abandoned: let the current page spring back into place.
            scope.launch { seekable.animateTo(leaving) }
            throw cancelled
        } finally {
            gestureBack = false
        }
    }

    transition.AnimatedContent(
        contentKey = { it.key },
        transitionSpec = { if (navigator.isPop || gestureBack) backward() else forward() },
        modifier = modifier,
    ) { route ->
        // A page sliding away is no longer for touching: a second tap must not act twice.
        val leaving = route != navigator.current
        Box(if (leaving) Modifier.ignoreTouches() else Modifier, propagateMinConstraints = true) {
            holder.SaveableStateProvider(route.key) { content(route) }
        }
    }
}
