package app.ivory.chess.ui.settings

import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import app.ivory.chess.data.PiecePace
import app.ivory.chess.ui.board.sculpt.PieceSet
import app.ivory.chess.ui.components.pressable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.ivory.chess.BuildConfig
import app.ivory.chess.data.Settings
import app.ivory.chess.data.ThemeMode
import app.ivory.chess.domain.bot.Difficulty
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.ui.board.PieceGlyph
import app.ivory.chess.ui.components.IvoryCard
import app.ivory.chess.ui.components.PageScaffold
import app.ivory.chess.ui.components.SectionLabel
import app.ivory.chess.ui.components.SegmentedControl
import app.ivory.chess.ui.components.ThemeSwatch
import app.ivory.chess.ui.components.ToggleRow
import app.ivory.chess.ui.components.entrance
import app.ivory.chess.ui.theme.BoardTheme
import app.ivory.chess.ui.theme.BoardThemes
import app.ivory.chess.ui.theme.Ivory

@Composable
fun SettingsScreen(settings: Settings, update: ((Settings) -> Settings) -> Unit, onBack: () -> Unit, onReplayTour: () -> Unit = {}) {
    val colors = Ivory.colors
    PageScaffold(title = "Settings", onBack = onBack) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                Spacer(Modifier.height(8.dp))
                SectionLabel("Appearance", Modifier.entrance(0))
                IvoryCard(Modifier.fillMaxWidth().entrance(1)) {
                    Text("Theme", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    SegmentedControl(
                        options = ThemeMode.entries.map { it.label },
                        selectedIndex = settings.themeMode.ordinal,
                        onSelect = { i -> update { it.copy(themeMode = ThemeMode.entries[i]) } },
                    )
                    Spacer(Modifier.height(18.dp))
                    Text("Board", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    BoardThemes.all.chunked(3).forEachIndexed { i, row ->
                        if (i > 0) Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { t ->
                                ThemeSwatch(t, selected = t.id == settings.boardThemeId, modifier = Modifier.weight(1f)) {
                                    update { it.copy(boardThemeId = t.id) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Pieces", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PieceSet.entries.forEach { set ->
                            PieceSetSwatch(set, BoardThemes.byId(settings.boardThemeId), selected = set.id == settings.pieceSetId, modifier = Modifier.weight(1f)) {
                                update { it.copy(pieceSetId = set.id) }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    ToggleRow("Coordinates", settings.showCoordinates, "Files and ranks in the board corners") {
                        update { it.copy(showCoordinates = !it.showCoordinates) }
                    }
                }
                Spacer(Modifier.height(22.dp))
                SectionLabel("Play", Modifier.entrance(2))
                IvoryCard(Modifier.fillMaxWidth().entrance(3)) {
                    ToggleRow("Show legal moves", settings.showLegalMoves, "Dots and corner marks where a piece can go") {
                        update { it.copy(showLegalMoves = !it.showLegalMoves) }
                    }
                    ToggleRow("Always promote to a queen", settings.autoQueen, "Skip the choice; turn off to underpromote") {
                        update { it.copy(autoQueen = !it.autoQueen) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Piece pace", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    Text("How quickly a moved piece glides to its square", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
                    Spacer(Modifier.height(10.dp))
                    SegmentedControl(
                        options = PiecePace.entries.map { it.label },
                        selectedIndex = settings.piecePace.ordinal,
                        onSelect = { i -> update { it.copy(piecePace = PiecePace.entries[i]) } },
                    )
                }
                Spacer(Modifier.height(22.dp))
                SectionLabel("Sound & touch", Modifier.entrance(4))
                IvoryCard(Modifier.fillMaxWidth().entrance(5)) {
                    ToggleRow("Sound effects", settings.soundOn, "Felt-soft wooden placements and gentle chimes") {
                        update { it.copy(soundOn = !it.soundOn) }
                    }
                    ToggleRow("Haptics", settings.hapticsOn, "Light touches for your moves; the opponent's are heard, not felt") {
                        update { it.copy(hapticsOn = !it.hapticsOn) }
                    }
                }
                Spacer(Modifier.height(22.dp))
                SectionLabel("Your record", Modifier.entrance(6))
                IvoryCard(Modifier.fillMaxWidth().entrance(7)) {
                    Difficulty.entries.forEachIndexed { i, d ->
                        if (i > 0) Spacer(Modifier.height(10.dp))
                        RecordRow(d, settings)
                    }
                }
                Spacer(Modifier.height(22.dp))
                SectionLabel("Help", Modifier.entrance(8))
                IvoryCard(Modifier.fillMaxWidth().entrance(8), onClick = onReplayTour) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Take the tour again", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            Text("A guided walk through everything Ivory can do", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
                        }
                        androidx.compose.material3.Icon(app.ivory.chess.ui.components.IvoryIcons.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(22.dp))
                SectionLabel("About", Modifier.entrance(8))
                IvoryCard(Modifier.fillMaxWidth().entrance(9)) {
                    app.ivory.chess.ui.brand.IvoryWordmark(scale = 1.15f)
                    Spacer(Modifier.height(14.dp))
                    Text("Version ${BuildConfig.VERSION_NAME} · Created by Ram Sharma", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "A self-contained engine: legal move generation verified by perft, alpha-beta search with a " +
                            "transposition table, quiescence and iterative deepening, an opening book, and a parallel " +
                            "game reviewer. The Staunton pieces are sculpted and lit on your phone. Nothing leaves it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Set in Cormorant Garamond and Inter (SIL Open Font License). Open source under the MIT License.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary,
                    )
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun RecordRow(d: Difficulty, settings: Settings) {
    val colors = Ivory.colors
    val r = settings.record(d)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(colors.surfaceSunken).padding(4.dp)) {
            PieceGlyph(Piece.of(Piece.WHITE, d.pieceType), Modifier.size(26.dp), fit = true)
        }
        Spacer(Modifier.width(12.dp))
        Text(d.label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Text(
            if (r.games == 0) "No games" else r.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = if (r.games == 0) colors.textTertiary else colors.textSecondary,
        )
    }
}

/** A piece set to choose: a white and a black knight in its materials. */
@Composable
private fun PieceSetSwatch(set: PieceSet, board: BoardTheme, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    val lift by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "set")
    Column(modifier.pressable(role = Role.RadioButton, onClick = onClick).semantics { this.selected = selected }, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.35f)
                .graphicsLayer {
                    scaleX = 0.94f + 0.06f * lift
                    scaleY = 0.94f + 0.06f * lift
                }
                .clip(RoundedCornerShape(14.dp))
                .border(2.dp, colors.accent.copy(alpha = lift), RoundedCornerShape(14.dp)),
        ) {
            // Each colour on the square that shows it best, in the chosen board's colours.
            Box(Modifier.weight(1f).fillMaxHeight().background(board.dark).padding(vertical = 6.dp)) {
                PieceGlyph(Piece.of(Piece.WHITE, Piece.KNIGHT), Modifier.fillMaxSize(), shadow = true, set = set, centred = true)
            }
            Box(Modifier.weight(1f).fillMaxHeight().background(board.light).padding(vertical = 6.dp)) {
                PieceGlyph(Piece.of(Piece.BLACK, Piece.KNIGHT), Modifier.fillMaxSize(), shadow = true, set = set, centred = true)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            set.label, style = MaterialTheme.typography.labelSmall,
            color = if (selected) colors.textPrimary else colors.textSecondary,
            textAlign = TextAlign.Center, maxLines = 2,
        )
    }
}
