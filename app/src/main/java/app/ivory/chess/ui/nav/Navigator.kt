package app.ivory.chess.ui.nav

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.Modifier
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
    data class Lesson(val id: String) : Route { override val key = "lesson:$id" }

    companion object {
        fun decode(key: String): Route = when {
            key.startsWith("lesson:") -> Lesson(key.removePrefix("lesson:"))
            else -> listOf(Home, BotSetup, FriendSetup, Game, Learn, Settings).firstOrNull { it.key == key } ?: Home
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

    fun push(route: Route) {
        if (current == route) return
        isPop = false
        stack = stack + route
    }

    /** Replaces the current page, e.g. setup -> game, so Back skips the setup page. */
    fun replace(route: Route) {
        isPop = false
        stack = stack.dropLast(1) + route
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
 */
@Composable
fun NavHost(navigator: Navigator, modifier: Modifier = Modifier, content: @Composable (Route) -> Unit) {
    val holder = rememberSaveableStateHolder()
    BackHandler(enabled = navigator.canPop) {
        val leaving = navigator.current
        if (navigator.pop()) holder.removeState(leaving.key)
    }
    AnimatedContent(
        targetState = navigator.current,
        contentKey = { it.key },
        transitionSpec = { if (navigator.isPop) backward() else forward() },
        label = "nav",
        modifier = modifier,
    ) { route ->
        holder.SaveableStateProvider(route.key) { content(route) }
    }
}
