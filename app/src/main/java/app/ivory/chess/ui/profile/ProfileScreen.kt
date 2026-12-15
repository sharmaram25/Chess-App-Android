package app.ivory.chess.ui.profile

import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ivory.chess.domain.profile.Advice
import app.ivory.chess.ui.components.IvoryCard
import app.ivory.chess.ui.components.IvoryIcons
import app.ivory.chess.ui.components.PageScaffold
import app.ivory.chess.ui.components.SectionLabel
import app.ivory.chess.ui.components.entrance
import app.ivory.chess.ui.components.pressable
import app.ivory.chess.ui.theme.Ivory
import app.ivory.chess.ui.tour.LocalTour
import app.ivory.chess.ui.tour.Tours
import app.ivory.chess.ui.tour.tourTarget

private val Good = Color(0xFF4FB37F)

/** The player's page: rating, the coach's advice, skills, achievements and every game. */
@Composable
fun ProfileScreen(
    state: ProfileUi,
    onBack: () -> Unit,
    onAdvice: (Advice) -> Unit,
    onOpenGame: (Long) -> Unit,
) {
    val tour = LocalTour.current
    LaunchedEffect(tour) {
        if (tour == null) return@LaunchedEffect
        delay(800)
        tour.offer(Tours.PROFILE)
    }
    PageScaffold(title = "Your chess", onBack = onBack) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                Spacer(Modifier.height(4.dp))
                RatingCard(state, Modifier.entrance(0).tourTarget("profile.rating"))
                if (state.advice.isNotEmpty()) {
                    Spacer(Modifier.height(22.dp))
                    SectionLabel("Your coach suggests", Modifier.entrance(1))
                    Column(Modifier.entrance(1).tourTarget("profile.coach"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.advice.forEach { AdviceCard(it) { onAdvice(it) } }
                    }
                }
                Spacer(Modifier.height(22.dp))
                SectionLabel("Skills", Modifier.entrance(2))
                IvoryCard(Modifier.fillMaxWidth().entrance(2).tourTarget("profile.skills")) {
                    state.skills.forEachIndexed { i, (skill, value) ->
                        if (i > 0) Spacer(Modifier.height(12.dp))
                        SkillBar(skill.title, value)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Built from your recent games and the lessons you have finished.",
                        style = MaterialTheme.typography.bodySmall, color = Ivory.colors.textTertiary,
                    )
                }
                Spacer(Modifier.height(22.dp))
                SectionLabel("Achievements · ${state.earnedCount} of ${state.achievements.size}", Modifier.entrance(3))
                Achievements(state, Modifier.entrance(3).tourTarget("profile.achievements"))
                Spacer(Modifier.height(22.dp))
                SectionLabel("Games", Modifier.entrance(4))
                if (state.games.isEmpty()) {
                    Text(
                        "Finished games appear here, ready to review again.",
                        style = MaterialTheme.typography.bodyMedium, color = Ivory.colors.textSecondary,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                } else {
                    Column(Modifier.entrance(4).tourTarget("profile.games"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.games.take(30).forEach { GameRow(it) { onOpenGame(it.id) } }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun RatingCard(state: ProfileUi, modifier: Modifier) {
    val colors = Ivory.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                if (colors.isDark) Brush.linearGradient(listOf(Color(0xFF2A2419), Color(0xFF15171C)))
                else Brush.linearGradient(listOf(Color(0xFFFFF5E4), Color(0xFFEADCC4))),
            )
            .border(1.dp, Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.5f), colors.accent.copy(alpha = 0.05f))), RoundedCornerShape(26.dp))
            .padding(20.dp),
    ) {
        Text("IVORY RATING", style = MaterialTheme.typography.labelSmall, color = colors.accent)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${state.rating}", style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"), color = colors.textPrimary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.padding(bottom = 8.dp)) {
                Text("Plays like a ${state.title}", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Text(
                    if (state.provisional) "Provisional · settles after ${5 - state.ratedGames.coerceAtMost(5)} more rated games" else "Peak ${state.peak} · ${state.ratedGames} rated games",
                    style = MaterialTheme.typography.bodySmall, color = colors.textSecondary,
                )
            }
        }
        if (state.history.size >= 2) {
            Spacer(Modifier.height(12.dp))
            Sparkline(state.history, Modifier.fillMaxWidth().height(56.dp))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(if (state.streak > 0) "${state.streak}-day streak" else "No streak yet", state.streak > 0)
            if (state.bestStreak > 1) Chip("Best ${state.bestStreak} days", false)
        }
    }
}

@Composable
private fun Chip(text: String, lit: Boolean) {
    val colors = Ivory.colors
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = if (lit) colors.onAccent else colors.textSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (lit) colors.accent else colors.surfaceSunken.copy(alpha = 0.7f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** The rating over time: a gently filled line, the latest point marked. */
@Composable
fun Sparkline(values: List<Int>, modifier: Modifier = Modifier) {
    val colors = Ivory.colors
    val progress by animateFloatAsState(1f, tween(900, easing = FastOutSlowInEasing), label = "spark")
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val lo = values.min() - 20
        val hi = values.max() + 20
        fun x(i: Int) = i / (values.size - 1f) * size.width
        fun y(v: Int) = size.height - (v - lo) / (hi - lo).toFloat() * size.height
        val line = Path()
        val area = Path()
        values.forEachIndexed { i, v ->
            if (i == 0) { line.moveTo(x(i), y(v)); area.moveTo(x(i), size.height); area.lineTo(x(i), y(v)) } else { line.lineTo(x(i), y(v)); area.lineTo(x(i), y(v)) }
        }
        area.lineTo(x(values.lastIndex), size.height)
        area.close()
        drawPath(area, Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.28f * progress), Color.Transparent)))
        drawPath(line, colors.accent.copy(alpha = progress), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        val last = Offset(x(values.lastIndex), y(values.last()))
        drawCircle(colors.accent, 4.dp.toPx(), last)
        drawCircle(Color.White, 1.8.dp.toPx(), last)
    }
}

@Composable
private fun AdviceCard(advice: Advice, onClick: () -> Unit) {
    val colors = Ivory.colors
    val icon = when (advice) {
        is Advice.Play -> IvoryIcons.Play
        is Advice.Study -> IvoryIcons.Book
        is Advice.Review -> IvoryIcons.Eye
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.hairline, RoundedCornerShape(18.dp))
            .pressable(pressedScale = 0.98f, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(colors.accentSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = colors.accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(advice.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(advice.detail, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Icon(IvoryIcons.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun SkillBar(title: String, value: Int?) {
    val colors = Ivory.colors
    val shown by animateFloatAsState((value ?: 0) / 100f, tween(900, easing = FastOutSlowInEasing), label = "skill")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, modifier = Modifier.width(96.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Canvas(Modifier.weight(1f).height(6.dp)) {
            val r = size.height / 2
            drawLine(colors.surfaceSunken, Offset(r, r), Offset(size.width - r, r), size.height, StrokeCap.Round)
            if (value != null && shown > 0f) {
                drawLine(colors.accent, Offset(r, r), Offset(r + (size.width - 2 * r) * shown, r), size.height, StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(value?.toString() ?: "—", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = if (value == null) colors.textTertiary else colors.textPrimary, modifier = Modifier.width(30.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Achievements(state: ProfileUi, modifier: Modifier) {
    val colors = Ivory.colors
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
        state.achievements.forEach { a ->
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 104.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (a.earned) colors.surfaceRaised else colors.surface)
                    .border(1.dp, if (a.earned) colors.accent.copy(alpha = 0.5f) else colors.hairline, RoundedCornerShape(16.dp))
                    .padding(10.dp)
                    .graphicsLayer { alpha = if (a.earned) 1f else 0.55f },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(if (a.earned) colors.accent else colors.surfaceSunken),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (a.earned) IvoryIcons.Sparkle else IvoryIcons.Flag, null, tint = if (a.earned) colors.onAccent else colors.textTertiary, modifier = Modifier.size(15.dp))
                }
                Spacer(Modifier.height(6.dp))
                Text(a.title, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text(a.description, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.1.sp), color = colors.textTertiary, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
private fun GameRow(row: GameRowUi, onClick: () -> Unit) {
    val colors = Ivory.colors
    val tone = when (row.tone) { 1 -> Good; -1 -> colors.danger; else -> colors.textSecondary }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.hairline, RoundedCornerShape(16.dp))
            .pressable(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(row.result, style = MaterialTheme.typography.labelLarge, color = tone)
            Text(
                listOfNotNull(row.accuracy?.let { "$it%" }, row.ratingDelta?.let { (if (it >= 0) "+" else "−") + kotlin.math.abs(it) }).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = colors.textTertiary,
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(IvoryIcons.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
    }
}
