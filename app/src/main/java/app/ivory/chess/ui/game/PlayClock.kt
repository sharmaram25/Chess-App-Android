package app.ivory.chess.ui.game

/**
 * How long a game has actually been played: time counts only while the board is on screen and the
 * game is going on, so a game finished the next morning does not claim to have lasted all night.
 *
 * A game saved by a version that did not keep time has an unknown length, and stays that way.
 * Times are monotonic milliseconds, supplied by the caller.
 */
class PlayClock(playedMs: Long? = 0L) {
    private var banked: Long? = playedMs
    private var runningSince: Long? = null

    fun start(now: Long) {
        if (runningSince == null) runningSince = now
    }

    fun stop(now: Long) {
        banked = played(now)
        runningSince = null
    }

    /** Milliseconds played so far, or null if it is not known. */
    fun played(now: Long): Long? {
        val before = banked ?: return null
        return before + (runningSince?.let { (now - it).coerceAtLeast(0L) } ?: 0L)
    }
}
