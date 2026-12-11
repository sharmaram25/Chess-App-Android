package app.ivory.chess.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import app.ivory.chess.IvoryApplication
import app.ivory.chess.data.Settings
import kotlinx.coroutines.flow.StateFlow

/** Exposes persisted preferences to the settings, home and setup pages. */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val store = (application as IvoryApplication).settings

    val settings: StateFlow<Settings> = store.settings

    fun update(transform: (Settings) -> Settings) = store.update(transform)
}
