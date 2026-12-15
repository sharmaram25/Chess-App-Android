package app.ivory.chess.ui.brand

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.ui.board.PieceGlyph
import app.ivory.chess.ui.theme.Ivory
import app.ivory.chess.ui.theme.IvoryFonts

/** Brand gold: the hairline ring of the mark and the accent of the wordmark. */
val BrandGold = Color(0xFFD9B77E)
private val Obsidian = Color(0xFF0B0D11)
private val ObsidianLit = Color(0xFF262D39)

/**
 * The Ivory mark: the sculpted ivory knight on an obsidian disc, warmly lit from behind. It is
 * the launcher icon in miniature, and stays dark in the light theme, as an icon would.
 */
@Composable
fun IvoryMark(size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            drawCircle(
                Brush.radialGradient(listOf(ObsidianLit, Obsidian), center = Offset(center.x, center.y - r * 0.3f), radius = r * 1.4f),
                radius = r,
            )
            // The warm light behind the piece, as in the icon.
            drawCircle(
                Brush.radialGradient(listOf(BrandGold.copy(alpha = 0.38f), Color.Transparent), center = Offset(center.x, center.y - r * 0.05f), radius = r * 0.85f),
                radius = r,
            )
        }
        // The knight stands the way it does in the icon.
        PieceGlyph(Piece.of(Piece.WHITE, Piece.KNIGHT), Modifier.size(size * 0.62f).offset(y = -size * 0.01f), fit = true, set = app.ivory.chess.ui.board.sculpt.PieceSet.IVORY)
    }
}

/**
 * The wordmark lockup: the mark, IVORY in tracked Cormorant capitals and, beneath it, CHESS set
 * small in Inter. [scale] sizes the whole lockup.
 */
@Composable
fun IvoryWordmark(modifier: Modifier = Modifier, scale: Float = 1f) {
    val colors = Ivory.colors
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = "Ivory Chess" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        IvoryMark(30.dp * scale)
        Spacer(Modifier.width(11.dp * scale))
        Column {
            Text(
                "IVORY",
                style = TextStyle(
                    fontFamily = IvoryFonts.Display,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp * scale,
                    lineHeight = 22.sp * scale,
                    letterSpacing = 0.28.em,
                ),
                color = colors.textPrimary,
            )
            Text(
                "CHESS",
                style = TextStyle(
                    fontFamily = IvoryFonts.Text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 8.5.sp * scale,
                    lineHeight = 10.sp * scale,
                    letterSpacing = 0.52.em,
                ),
                color = colors.accent,
                modifier = Modifier.padding(start = 1.5.dp * scale),
            )
        }
    }
}
