package app.ivory.chess.data

import android.content.Context
import androidx.compose.runtime.Immutable
import app.ivory.chess.domain.bot.Difficulty
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class GameMode { BOT, PASS_AND_PLAY }

enum class SideChoice(val label: String) { WHITE("White"), RANDOM("Random"), BLACK("Black") }

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/** Wins, losses and draws against one bot title. */
@Immutable
data class Record(val wins: Int = 0, val losses: Int = 0, val draws: Int = 0) {
    val games: Int get() = wins + losses + draws

    override fun toString(): String = "${wins}W ${losses}L ${draws}D"
}

@Immutable
data class Settings(
    val soundOn: Boolean = true,
    val hapticsOn: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val boardThemeId: String = "ivory",
    val showCoordinates: Boolean = true,
    val showLegalMoves: Boolean = true,
    val difficulty: Difficulty = Difficulty.TACTICAL,
    val side: SideChoice = SideChoice.WHITE,
    /** Pass & play across a table: the top side's pieces face the far player. */
    val tableMode: Boolean = false,
    val completedLessons: Set<String> = emptySet(),
    val records: Map<Difficulty, Record> = emptyMap(),
) {
    fun record(d: Difficulty): Record = records[d] ?: Record()

    val totalRecord: Record
        get() = records.values.fold(Record()) { a, r -> Record(a.wins + r.wins, a.losses + r.losses, a.draws + r.draws) }
}

/** Synchronous SharedPreferences wrapper exposing settings as a StateFlow. */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ivory_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun update(transform: (Settings) -> Settings) {
        _settings.update(transform)
        save(_settings.value)
    }

    /** Adds one finished bot game to the record for [difficulty]. */
    fun recordResult(difficulty: Difficulty, won: Boolean?) = update { s ->
        val r = s.record(difficulty)
        val next = when (won) {
            true -> r.copy(wins = r.wins + 1)
            false -> r.copy(losses = r.losses + 1)
            null -> r.copy(draws = r.draws + 1)
        }
        s.copy(records = s.records + (difficulty to next))
    }

    private fun load(): Settings = Settings(
        soundOn = prefs.getBoolean("sound", true),
        hapticsOn = prefs.getBoolean("haptics", true),
        themeMode = enumOr(prefs.getString("themeMode", null), ThemeMode.DARK),
        boardThemeId = prefs.getString("boardTheme", "ivory") ?: "ivory",
        showCoordinates = prefs.getBoolean("coords", true),
        showLegalMoves = prefs.getBoolean("legalMoves", true),
        difficulty = enumOr(prefs.getString("difficulty", null), Difficulty.TACTICAL),
        side = enumOr(prefs.getString("side", null), SideChoice.WHITE),
        tableMode = prefs.getBoolean("tableMode", false),
        completedLessons = prefs.getStringSet("lessonsDone", emptySet())?.toSet() ?: emptySet(),
        records = Difficulty.entries.mapNotNull { d ->
            val parts = prefs.getString("record_${d.name}", null)?.split(',')?.mapNotNull { it.toIntOrNull() }
            if (parts != null && parts.size == 3) d to Record(parts[0], parts[1], parts[2]) else null
        }.toMap(),
    )

    private fun save(s: Settings) {
        val edit = prefs.edit()
            .putBoolean("sound", s.soundOn)
            .putBoolean("haptics", s.hapticsOn)
            .putString("themeMode", s.themeMode.name)
            .putString("boardTheme", s.boardThemeId)
            .putBoolean("coords", s.showCoordinates)
            .putBoolean("legalMoves", s.showLegalMoves)
            .putString("difficulty", s.difficulty.name)
            .putString("side", s.side.name)
            .putBoolean("tableMode", s.tableMode)
            .putStringSet("lessonsDone", s.completedLessons)
        for ((d, r) in s.records) edit.putString("record_${d.name}", "${r.wins},${r.losses},${r.draws}")
        edit.apply()
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } } ?: default
}
