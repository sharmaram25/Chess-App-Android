package app.ivory.chess.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigatorTest {
    private fun at(vararg routes: Route) = Navigator(routes.toList())

    /** New game, opened over a game in progress: Back returns to it, starting replaces it. */
    @Test
    fun theSetupPageLeadsBackToTheGameInProgress() {
        val back = at(Route.Home, Route.Game)
        back.push(Route.BotSetup)
        back.pop()
        assertEquals(Route.Game, back.current)

        val start = at(Route.Home, Route.Game)
        start.push(Route.BotSetup)
        start.replace(Route.Game)
        assertEquals(listOf(Route.Home, Route.Game), start.stack)
    }

    /** From a result to its lesson and into a practice game: the old game is not left underneath. */
    @Test
    fun aPageIsOnlyOnceInTheStack() {
        val nav = at(Route.Home, Route.Game, Route.Lesson("fork"))
        nav.push(Route.Game)
        assertEquals(listOf(Route.Home, Route.Lesson("fork"), Route.Game), nav.stack)
        nav.push(Route.Game)
        assertEquals(3, nav.stack.size)
    }
}
