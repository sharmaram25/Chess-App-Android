package app.ivory.chess.ui.board

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ivory.chess.domain.analysis.MoveQuality
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The colour that stands for a move quality everywhere: board badge, move list, graph, coach line. */
val MoveQuality.tint: Color
    get() = when (this) {
        MoveQuality.BOOK -> Color(0xFFC29A6B)
        MoveQuality.FORCED -> Color(0xFF8E97A6)
        MoveQuality.BEST -> Color(0xFF4FB37F)
        MoveQuality.EXCELLENT -> Color(0xFF6CBF92)
        MoveQuality.GOOD -> Color(0xFF8FAE9C)
        MoveQuality.INACCURACY -> Color(0xFFE3B341)
        MoveQuality.MISTAKE -> Color(0xFFE8853D)
        MoveQuality.BLUNDER -> Color(0xFFE04B4B)
    }

/** Glyph colour on [tint]: dark on the light amber, white elsewhere. */
private val MoveQuality.onTint: Color
    get() = if (this == MoveQuality.INACCURACY) Color(0xFF2A1F05) else Color.White

/** Annotation symbol, as written after a move in a scoresheet (empty for the quiet qualities). */
val MoveQuality.symbol: String
    get() = when (this) {
        MoveQuality.EXCELLENT -> "!"
        MoveQuality.INACCURACY -> "?!"
        MoveQuality.MISTAKE -> "?"
        MoveQuality.BLUNDER -> "??"
        else -> ""
    }

private val BadgeGlyphStyle = TextStyle(fontFamily = app.ivory.chess.ui.theme.IvoryFonts.Text, fontWeight = FontWeight.Bold)

/**
 * A round badge: a disc in the quality's colour with a crisp glyph, a light ring that lifts it
 * off whatever it sits on, and a soft drop shadow.
 */
internal fun DrawScope.drawQualityBadge(
    quality: MoveQuality,
    center: Offset,
    radius: Float,
    measurer: TextMeasurer,
    alpha: Float = 1f,
    ring: Boolean = true,
) {
    if (alpha <= 0f) return
    if (ring) {
        drawCircle(Color.Black.copy(alpha = 0.28f * alpha), radius * 1.08f, center + Offset(0f, radius * 0.16f))
        drawCircle(Color.White.copy(alpha = 0.94f * alpha), radius * 1.12f, center)
    }
    drawCircle(quality.tint.copy(alpha = alpha), radius, center)
    // A faint top highlight gives the disc a little volume.
    drawCircle(
        androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.22f * alpha), Color.Transparent),
            startY = center.y - radius, endY = center.y + radius * 0.2f,
        ),
        radius, center,
    )
    val ink = quality.onTint.copy(alpha = alpha)
    val r = radius
    when (quality) {
        MoveQuality.BEST -> drawPath(starPath(center, r * 0.62f, r * 0.27f), ink)
        MoveQuality.GOOD -> drawPath(
            Path().apply {
                moveTo(center.x - r * 0.42f, center.y + r * 0.02f)
                lineTo(center.x - r * 0.12f, center.y + r * 0.32f)
                lineTo(center.x + r * 0.44f, center.y - r * 0.28f)
            },
            ink, style = Stroke(width = r * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        MoveQuality.BOOK -> {
            // An open book: two slightly tilted pages meeting at the spine.
            val page = Path().apply {
                moveTo(center.x - r * 0.06f, center.y - r * 0.26f)
                lineTo(center.x - r * 0.56f, center.y - r * 0.38f)
                lineTo(center.x - r * 0.56f, center.y + r * 0.30f)
                lineTo(center.x - r * 0.06f, center.y + r * 0.42f)
                close()
                moveTo(center.x + r * 0.06f, center.y - r * 0.26f)
                lineTo(center.x + r * 0.56f, center.y - r * 0.38f)
                lineTo(center.x + r * 0.56f, center.y + r * 0.30f)
                lineTo(center.x + r * 0.06f, center.y + r * 0.42f)
                close()
            }
            drawPath(page, ink)
        }
        MoveQuality.FORCED -> {
            val stroke = Stroke(width = r * 0.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawLine(ink, Offset(center.x - r * 0.45f, center.y), Offset(center.x + r * 0.38f, center.y), r * 0.2f, StrokeCap.Round)
            drawPath(
                Path().apply {
                    moveTo(center.x + r * 0.08f, center.y - r * 0.32f)
                    lineTo(center.x + r * 0.42f, center.y)
                    lineTo(center.x + r * 0.08f, center.y + r * 0.32f)
                },
                ink, style = stroke,
            )
        }
        else -> {
            val text = quality.symbol
            val size = if (text.length > 1) r * 1.02f else r * 1.22f
            val layout = measurer.measure(text, BadgeGlyphStyle.copy(color = ink, fontSize = size.toSp(), letterSpacing = (-0.04f * size).toSp()))
            drawText(
                layout,
                topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f),
            )
        }
    }
}

private fun starPath(c: Offset, outer: Float, inner: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outer else inner
        val a = -PI / 2 + i * PI / 5
        val p = Offset(c.x + (cos(a) * r).toFloat(), c.y + (sin(a) * r).toFloat() + outer * 0.06f)
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

/** A standalone quality badge for lists, the coach line and the result card. */
@Composable
fun QualityBadge(quality: MoveQuality, modifier: Modifier = Modifier, size: Dp = 22.dp, ring: Boolean = false) {
    val measurer = rememberTextMeasurer(cacheSize = 8)
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2f / if (ring) 1.14f else 1f
        drawQualityBadge(quality, center, r, measurer, ring = ring)
    }
}
