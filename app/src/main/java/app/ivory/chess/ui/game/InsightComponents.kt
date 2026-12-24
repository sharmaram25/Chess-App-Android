package app.ivory.chess.ui.game

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ivory.chess.domain.insight.Execution
import app.ivory.chess.ui.components.IvoryIcons
import app.ivory.chess.ui.components.pressable
import app.ivory.chess.ui.theme.Ivory

private val Good = Color(0xFF4FB37F)
private val Near = Color(0xFFE3B341)
private val Bad = Color(0xFFE8853D)

/**
 * What the game said about the player, on the result card: rating, opening, highlights and
 * achievements, each tied to where it can be studied or replayed.
 */
@Composable
fun InsightSection(
    insight: InsightUi?,
    analysing: Boolean,
    onLesson: (String) -> Unit,
    onMoment: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Ivory.colors
    Column(modifier.fillMaxWidth()) {
        if (insight == null) {
            if (analysing) ReadingPlaceholder()
            return@Column
        }
        RatingRow(insight)
        if (insight.reading) {
            if (insight.ratingAfter != null) Spacer(Modifier.height(10.dp))
            ReadingPlaceholder()
        }
        insight.opening?.let { o ->
            Spacer(Modifier.height(10.dp))
            OpeningRow(o, onLesson)
        }
        if (insight.moments.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("HIGHLIGHTS", style = MaterialTheme.typography.labelSmall, color = colors.accent, modifier = Modifier.padding(start = 2.dp, bottom = 6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                insight.moments.forEach { MomentRow(it, onLesson, onMoment) }
            }
        }
        if (insight.unlocked.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Unlocked(insight.unlocked)
        }
    }
}

@Composable
private fun RatingRow(insight: InsightUi) {
    val colors = Ivory.colors
    val before = insight.ratingBefore
    val after = insight.ratingAfter ?: return
    val delta = after - (before ?: after)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceSunken.copy(alpha = 0.6f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("IVORY RATING", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$after", style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"), color = colors.textPrimary)
                Spacer(Modifier.width(8.dp))
                Text(
                    insight.title?.let { "plays like a $it" + if (insight.provisional) " · provisional" else "" }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall, color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 4.dp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (before != null) {
            val tint = when { delta > 0 -> Good; delta < 0 -> colors.danger; else -> colors.textTertiary }
            Text(
                (if (delta > 0) "+" else if (delta < 0) "−" else "±") + kotlin.math.abs(delta),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = tint,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(tint.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun OpeningRow(o: OpeningUi, onLesson: (String) -> Unit) {
    val colors = Ivory.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(IvoryIcons.Book, null, tint = colors.accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                o.name + (o.variation?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            o.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        o.lessonId?.let { id -> LessonChip(if (o.studied) "Studied" else "Learn it", o.studied) { onLesson(id) } }
    }
}

@Composable
private fun MomentRow(m: MomentUi, onLesson: (String) -> Unit, onMoment: (Int) -> Unit) {
    val colors = Ivory.colors
    val tint = when {
        m.execution == Execution.PLAYED && m.good -> Good
        m.execution == Execution.PLAYED -> colors.danger
        m.execution == Execution.MISSED && m.good -> Good
        m.execution == Execution.MISSED -> Bad
        else -> Near
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceSunken.copy(alpha = 0.45f))
            .pressable(pressedScale = 0.98f) { onMoment(m.ply) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(Modifier.padding(top = 5.dp).size(8.dp).clip(CircleShape).background(tint))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.headline, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary, modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(8.dp))
                Text(m.label, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = colors.textTertiary)
            }
            Text(m.detail, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
            m.line?.let {
                Text(
                    "Line: $it",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", letterSpacing = 0.sp),
                    color = Good.copy(alpha = 0.9f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (m.lessonId != null && m.lessonTitle != null) {
                Spacer(Modifier.height(6.dp))
                LessonChip(if (m.studied) "${m.lessonTitle} · studied" else "Learn: ${m.lessonTitle}", m.studied) { onLesson(m.lessonId) }
            }
        }
    }
}

/** A small chip that opens a lesson; it reads as earned when the lesson has been studied. */
@Composable
private fun LessonChip(text: String, studied: Boolean, onClick: () -> Unit) {
    val colors = Ivory.colors
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (studied) colors.accentSoft else Color.Transparent)
            .border(1.dp, if (studied) Color.Transparent else colors.hairline, RoundedCornerShape(50))
            .pressable(pressedScale = 0.95f, onClick = onClick)
            .padding(start = 9.dp, end = 7.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (studied) {
            Icon(IvoryIcons.Check, null, tint = colors.accent, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (studied) colors.accent else colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!studied) Icon(IvoryIcons.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(12.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Unlocked(titles: List<String>) {
    val colors = Ivory.colors
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        titles.forEach { t ->
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.accent.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(IvoryIcons.Sparkle, null, tint = colors.accent, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(5.dp))
                Text(t, style = MaterialTheme.typography.labelMedium, color = colors.accent)
            }
        }
    }
}

@Composable
private fun ReadingPlaceholder() {
    val colors = Ivory.colors
    val pulse = rememberInfiniteTransition(label = "reading")
    val a by pulse.animateFloat(0.35f, 0.75f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceSunken.copy(alpha = 0.45f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(IvoryIcons.Sparkle, null, tint = colors.accent, modifier = Modifier.size(16.dp).graphicsLayer { alpha = a })
        Spacer(Modifier.width(10.dp))
        Text("Reading the game: openings, tactics and the ideas you nearly played…", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
    }
}
