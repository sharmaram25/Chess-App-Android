package app.ivory.chess

import android.app.Application
import app.ivory.chess.data.GameStore
import app.ivory.chess.data.SettingsStore

class IvoryApplication : Application() {
    val settings: SettingsStore by lazy { SettingsStore(this) }
    val games: GameStore by lazy { GameStore(this) }
}
