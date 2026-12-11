package app.ivory.chess.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ivory.chess.domain.engine.Position
import app.ivory.chess.domain.engine.Square
import app.ivory.chess.ui.board.drawPiece
import app.ivory.chess.ui.theme.BoardTheme
import app.ivory.chess.ui.theme.Ivory

/** A static board thumbnail drawn with the real piece artwork. */
@Composable
fun MiniBoard(board: IntArray, theme: BoardTheme, modifier: Modifier = Modifier, whiteAtBottom: Boolean = true) {
    Canvas(modifier) {
        val sq = size.width / 8f
        fun origin(s: Int): Offset {
            val col = if (whiteAtBottom) Square.file(s) else 7 - Square.file(s)
            val row = if (whiteAtBottom) 7 - Square.rank(s) else Square.rank(s)
            return Offset(col * sq, row * sq)
        }
        for (s in 0 until 64) drawRect(if (Square.isLight(s)) theme.light else theme.dark, origin(s), Size(sq, sq))
        for (s in 0 until 64) {
            val p = board[s]
            if (p == 0) continue
            val o = origin(s)
            translate(o.x, o.y) { drawPiece(p, shadow = false, extent = Size(sq, sq)) }
        }
    }
}

/** Thumbnail straight from a FEN string. */
@Composable
fun MiniBoard(fen: String, theme: BoardTheme, modifier: Modifier = Modifier) {
    val board = remember(fen) { runCatching { Position.fromFen(fen).boardCopy() }.getOrElse { IntArray(64) } }
    MiniBoard(board, theme, modifier)
}

/** Circular progress with the count in the middle. */
@Composable
fun ProgressRing(done: Int, total: Int, size: Dp = 64.dp) {
    val colors = Ivory.colors
    val progress by animateFloatAsState(if (total == 0) 0f else done.toFloat() / total, tween(900, easing = FastOutSlowInEasing), label = "ring")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
            val inset = Offset(stroke / 2, stroke / 2)
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(colors.surfaceSunken, 0f, 360f, false, style = Stroke(stroke), topLeft = inset, size = arc)
            drawArc(colors.accent, -90f, 360f * progress, false, style = Stroke(stroke, cap = StrokeCap.Round), topLeft = inset, size = arc)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$done", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text("of $total", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
        }
    }
}
