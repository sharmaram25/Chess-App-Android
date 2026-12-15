package app.ivory.chess

import android.app.Application
import app.ivory.chess.data.GameStore
import app.ivory.chess.data.ProfileStore
import app.ivory.chess.data.SettingsStore
import app.ivory.chess.ui.board.PieceAtlas
import java.io.File

class IvoryApplication : Application() {
    val settings: SettingsStore by lazy { SettingsStore(this) }
    val games: GameStore by lazy { GameStore(this) }

    /** The player's rating, skills, achievements and game archive (alongside, never replacing, the above). */
    val profile: ProfileStore by lazy { ProfileStore(this, settings, games) }

    override fun onCreate() {
        super.onCreate()
        // The pieces are sculpted on first launch (in the background) and cached on disk after that.
        PieceAtlas.cacheDir = File(cacheDir, "pieces")
        PieceAtlas.async = true
        PieceAtlas.set = app.ivory.chess.ui.board.sculpt.PieceSet.byId(settings.settings.value.pieceSetId)
        PieceAtlas.prewarm()
    }
}
