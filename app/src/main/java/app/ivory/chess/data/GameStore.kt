package app.ivory.chess.data

import android.content.Context
import app.ivory.chess.domain.bot.Difficulty

/** Everything needed to rebuild a game after the app is closed. */
data class SavedGame(
    val mode: GameMode,
    val difficulty: Difficulty,
    /** Human colour in bot games, or -1. */
    val humanColor: Int,
    val tableMode: Boolean,
    val uciMoves: List<String>,
    /** Colour that resigned, or -1. */
    val resigned: Int,
    val startedAt: Long,
    /** Whether the result of this game was already added to the record. */
    val recorded: Boolean,
    val whiteAtBottom: Boolean,
    /** A practice game's starting position; null for the standard start. */
    val startFen: String? = null,
    /** Time spent at the board, or null for a game saved before it was kept. */
    val playedMs: Long? = null,
)

/** Persists the current game so "Continue" survives the app being closed or killed. */
class GameStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ivory_game", Context.MODE_PRIVATE)

    fun save(game: SavedGame) {
        prefs.edit()
            .putBoolean("present", true)
            .putString("mode", game.mode.name)
            .putString("difficulty", game.difficulty.name)
            .putInt("human", game.humanColor)
            .putBoolean("table", game.tableMode)
            .putString("moves", game.uciMoves.joinToString(" "))
            .putInt("resigned", game.resigned)
            .putLong("startedAt", game.startedAt)
            .putBoolean("recorded", game.recorded)
            .putBoolean("whiteAtBottom", game.whiteAtBottom)
            .putString("startFen", game.startFen)
            .putLong("playedMs", game.playedMs ?: UNKNOWN)
            .apply()
    }

    fun load(): SavedGame? {
        if (!prefs.getBoolean("present", false)) return null
        return runCatching {
            SavedGame(
                mode = GameMode.valueOf(prefs.getString("mode", null)!!),
                difficulty = Difficulty.valueOf(prefs.getString("difficulty", null)!!),
                humanColor = prefs.getInt("human", -1),
                tableMode = prefs.getBoolean("table", false),
                uciMoves = prefs.getString("moves", "")!!.split(' ').filter { it.isNotBlank() },
                resigned = prefs.getInt("resigned", -1),
                startedAt = prefs.getLong("startedAt", System.currentTimeMillis()),
                recorded = prefs.getBoolean("recorded", false),
                whiteAtBottom = prefs.getBoolean("whiteAtBottom", true),
                startFen = prefs.getString("startFen", null),
                playedMs = prefs.getLong("playedMs", UNKNOWN).takeIf { it >= 0 },
            )
        }.getOrNull()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val UNKNOWN = -1L
    }
}
