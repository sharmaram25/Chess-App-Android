package app.ivory.chess.ui.learn

import kotlinx.coroutines.delay
import app.ivory.chess.ui.tour.LocalTour
import app.ivory.chess.ui.tour.Tours
import app.ivory.chess.ui.tour.tourTarget
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.learn.Lesson
import app.ivory.chess.domain.learn.LessonCategory
import app.ivory.chess.domain.learn.Level
import app.ivory.chess.ui.board.PieceGlyph
import app.ivory.chess.ui.components.IconAction
import app.ivory.chess.ui.components.IvoryIcons
import app.ivory.chess.ui.components.MiniBoard
import app.ivory.chess.ui.components.entrance
import app.ivory.chess.ui.components.pressable
import app.ivory.chess.ui.theme.BoardTheme
import app.ivory.chess.ui.theme.Ivory

/** The piece that stands for each track. */
private fun LessonCategory.emblem(): Int = when (this) {
    LessonCategory.BASICS -> Piece.of(Piece.WHITE, Piece.PAWN)
    LessonCategory.OPENINGS -> Piece.of(Piece.WHITE, Piece.KNIGHT)
    LessonCategory.TACTICS -> Piece.of(Piece.WHITE, Piece.BISHOP)
    LessonCategory.CHECKMATES -> Piece.of(Piece.WHITE, Piece.QUEEN)
    LessonCategory.POSITIONAL -> Piece.of(Piece.WHITE, Piece.ROOK)
    LessonCategory.ENDGAMES -> Piece.of(Piece.WHITE, Piece.KING)
    LessonCategory.CLASSICS -> Piece.of(Piece.BLACK, Piece.KING)
}

/** Colour of each audience level. */
internal val Level.tint: Color
    get() = when (this) {
        Level.BEGINNER -> Color(0xFF5FB98A)
        Level.INTERMEDIATE -> Color(0xFF6E9FE0)
        Level.ADVANCED -> Color(0xFFD9A35A)
        Level.MASTER -> Color(0xFFD9667A)
    }

private enum class Stage { DONE, NEXT, TODO }

/**
 * The Learn page: overall progress, a carousel of tracks, then the chosen track as a path. The
 * next lesson is offered up front, levels can be filtered, and every lesson hangs on a timeline
 * that fills in as the learner moves along it.
 */
@Composable
fun LessonCatalog(
    all: Map<LessonCategory, List<Lesson>>,
    completed: Set<String>,
    theme: BoardTheme,
    tab: LessonCategory,
    onTab: (LessonCategory) -> Unit,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
    level: Level? = null,
    onLevel: (Level?) -> Unit = {},
) {
    val colors = Ivory.colors
    val total = all.values.sumOf { it.size }
    val done = all.values.sumOf { list -> list.count { it.id in completed } }
    val track = all[tab].orEmpty()
    val levels = Level.entries.filter { l -> track.any { it.level == l } }
    val shownLevel = level?.takeIf { it in levels }
    val shown = track.filter { shownLevel == null || it.level == shownLevel }
    val next = track.firstOrNull { it.id !in completed }
    val nextShown = shown.firstOrNull { it.id !in completed }
    val tour = LocalTour.current
    LaunchedEffect(tour) {
        if (tour == null) return@LaunchedEffect
        delay(900)
        tour.offer(Tours.LEARN)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(IvoryIcons.Back, "Back", onClick = onBack)
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 36.dp),
        ) {
            item(key = "hero") {
                Column(Modifier.padding(horizontal = 20.dp).entrance(0)) {
                    Text("Learn", style = MaterialTheme.typography.displaySmall, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "From your first move to grandmaster ideas, one lesson at a time.",
                        style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(18.dp))
                    OverallProgress(done, total)
                }
            }
            item(key = "tracks") {
                Tracks(all, completed, tab, onTab, Modifier.padding(top = 22.dp).entrance(1).tourTarget("learn.tracks"))
            }
            item(key = "track-${tab.name}") {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 26.dp).animateItem()) {
                    Text(tab.title, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${tab.blurb} · ${track.size} ${if (track.size == 1) "lesson" else "lessons"}",
                        style = MaterialTheme.typography.bodySmall, color = colors.textTertiary,
                    )
                }
            }
            item(key = "next-${tab.name}") {
                Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).animateItem().tourTarget("learn.next")) {
                    if (next != null) {
                        UpNext(next, tab, theme) { onOpen(next.id) }
                    } else {
                        TrackComplete(tab, track.size)
                    }
                }
            }
            if (levels.size > 1) {
                item(key = "levels-${tab.name}") {
                    LevelFilter(levels, shownLevel, onLevel, Modifier.padding(top = 18.dp).animateItem())
                }
            }
            var first = true
            val firstShown = shown.firstOrNull()?.id
            shown.groupBy { it.section }.forEach { (section, lessons) ->
                item(key = "s-${tab.name}-$section-${shownLevel?.name}") {
                    SectionTitle(section, lessons.count { it.id in completed }, lessons.size, first, Modifier.animateItem())
                }
                first = false
                lessons.forEachIndexed { i, lesson ->
                    item(key = "l-${lesson.id}-${shownLevel?.name}") {
                        val stage = when {
                            lesson.id in completed -> Stage.DONE
                            lesson.id == nextShown?.id -> Stage.NEXT
                            else -> Stage.TODO
                        }
                        PathRow(
                            lesson, stage, theme,
                            isFirst = i == 0, isLast = i == lessons.lastIndex,
                            modifier = Modifier.animateItem().then(if (lesson.id == firstShown) Modifier.tourTarget("learn.path") else Modifier),
                        ) { onOpen(lesson.id) }
                    }
                }
            }
            item(key = "end") { Spacer(Modifier.navigationBarsPadding()) }
        }
    }
}

@Composable
private fun OverallProgress(done: Int, total: Int) {
    val colors = Ivory.colors
    val fraction = if (total == 0) 0f else done / total.toFloat()
    val shown by animateFloatAsState(fraction, tween(900, easing = FastOutSlowInEasing), label = "overall")
    Row(verticalAlignment = Alignment.Bottom) {
        Text("$done", style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"), color = colors.textPrimary)
        Text(" of $total lessons", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, modifier = Modifier.padding(bottom = 3.dp))
        Spacer(Modifier.weight(1f))
        Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = colors.accent, modifier = Modifier.padding(bottom = 3.dp))
    }
    Spacer(Modifier.height(8.dp))
    Canvas(Modifier.fillMaxWidth().height(4.dp)) {
        val r = size.height / 2
        drawLine(colors.surfaceSunken, Offset(r, r), Offset(size.width - r, r), strokeWidth = size.height, cap = StrokeCap.Round)
        if (shown > 0f) {
            val end = r + (size.width - 2 * r) * shown
            drawLine(
                Brush.horizontalGradient(listOf(colors.accent.copy(alpha = 0.7f), colors.accent), startX = 0f, endX = end),
                Offset(r, r), Offset(end, r), strokeWidth = size.height, cap = StrokeCap.Round,
            )
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Tracks
// ------------------------------------------------------------------------------------------------

@Composable
private fun Tracks(
    all: Map<LessonCategory, List<Lesson>>,
    completed: Set<String>,
    selected: LessonCategory,
    onSelect: (LessonCategory) -> Unit,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selected) { listState.animateScrollToItem((all.keys.indexOf(selected) - 1).coerceAtLeast(0)) }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(all.keys.toList(), key = { it.name }) { category ->
            val lessons = all[category].orEmpty()
            TrackCard(category, lessons.count { it.id in completed }, lessons.size, category == selected) { onSelect(category) }
        }
    }
}

@Composable
private fun TrackCard(category: LessonCategory, done: Int, total: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = Ivory.colors
    val on by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 420f), label = "track")
    val border by animateColorAsState(if (selected) colors.accent else colors.hairline, tween(220), label = "trackBorder")
    val fraction = if (total == 0) 0f else done / total.toFloat()
    Column(
        Modifier
            .width(128.dp)
            .height(164.dp)
            .graphicsLayer {
                translationY = -3.dp.toPx() * on
            }
            .shadow((2 + 10 * on).dp, RoundedCornerShape(22.dp), ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) colors.surfaceRaised else colors.surface)
            .border(if (selected) 1.5.dp else 1.dp, border, RoundedCornerShape(22.dp))
            .pressable(pressedScale = 0.96f, role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(12.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(70.dp)
                .drawBehind {
                    // A pool of warm light under the emblem of the chosen track.
                    drawCircle(
                        Brush.radialGradient(
                            listOf(colors.accent.copy(alpha = 0.32f * on), Color.Transparent),
                            center = Offset(size.width / 2, size.height * 0.78f), radius = size.height * 0.75f,
                        ),
                        radius = size.height * 0.75f, center = Offset(size.width / 2, size.height * 0.78f),
                    )
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            PieceGlyph(category.emblem(), Modifier.size(78.dp), shadow = true)
        }
        Spacer(Modifier.weight(1f))
        Text(
            category.title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$done/$total", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum", letterSpacing = 0.2.sp), color = colors.textTertiary)
            Spacer(Modifier.width(8.dp))
            Canvas(Modifier.weight(1f).height(3.dp)) {
                val r = size.height / 2
                drawLine(colors.surfaceSunken, Offset(r, r), Offset(size.width - r, r), size.height, StrokeCap.Round)
                if (fraction > 0f) drawLine(colors.accent, Offset(r, r), Offset(r + (size.width - 2 * r) * fraction, r), size.height, StrokeCap.Round)
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Up next
// ------------------------------------------------------------------------------------------------

@Composable
private fun UpNext(lesson: Lesson, track: LessonCategory, theme: BoardTheme, onClick: () -> Unit) {
    val colors = Ivory.colors
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(24.dp), ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (colors.isDark) Brush.linearGradient(listOf(Color(0xFF29241B), Color(0xFF181B21)))
                else Brush.linearGradient(listOf(Color(0xFFFFF6E6), Color(0xFFF1E6D2))),
            )
            .border(1.dp, Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.5f), colors.accent.copy(alpha = 0.06f))), RoundedCornerShape(24.dp))
            .pressable(pressedScale = 0.98f, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniBoard(lesson.previewFen, theme, Modifier.size(100.dp).shadow(8.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("UP NEXT · ${track.title.uppercase()}", style = MaterialTheme.typography.labelSmall, color = colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(lesson.title, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 26.sp), color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(lesson.summary, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LevelBadge(lesson.level)
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.accent)
                        .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Start", style = MaterialTheme.typography.labelMedium, color = colors.onAccent)
                    Icon(IvoryIcons.ChevronRight, null, tint = colors.onAccent, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
private fun TrackComplete(track: LessonCategory, count: Int) {
    val colors = Ivory.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.accentSoft)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(colors.accent), contentAlignment = Alignment.Center) {
            Icon(IvoryIcons.Check, null, tint = colors.onAccent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text("${track.title} complete", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text("All $count lessons finished. Revisit any of them below.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Filters and path
// ------------------------------------------------------------------------------------------------

@Composable
private fun LevelFilter(levels: List<Level>, selected: Level?, onSelect: (Level?) -> Unit, modifier: Modifier) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        item(key = "all") { FilterChip("All levels", null, selected == null) { onSelect(null) } }
        items(levels, key = { it.name }) { l -> FilterChip(l.label, l.tint, selected == l) { onSelect(if (selected == l) null else l) } }
    }
}

@Composable
private fun FilterChip(label: String, dot: Color?, selected: Boolean, onClick: () -> Unit) {
    val colors = Ivory.colors
    val bg by animateColorAsState(if (selected) colors.textPrimary else Color.Transparent, tween(200), label = "chipBg")
    val fg by animateColorAsState(if (selected) colors.background else colors.textSecondary, tween(200), label = "chipFg")
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, if (selected) Color.Transparent else colors.hairline, RoundedCornerShape(50))
            .pressable(pressedScale = 0.95f, role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = fg)
    }
}

@Composable
private fun SectionTitle(section: String, done: Int, count: Int, first: Boolean, modifier: Modifier) {
    val colors = Ivory.colors
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = if (first) 20.dp else 26.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(section.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.accent, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("$done/$count", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum", letterSpacing = 0.2.sp), color = colors.textTertiary)
    }
}

/**
 * A lesson on the path: a node on the timeline (filled when done, glowing when it is next) and
 * the lesson's card beside it.
 */
@Composable
private fun PathRow(
    lesson: Lesson,
    stage: Stage,
    theme: BoardTheme,
    isFirst: Boolean,
    isLast: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = Ivory.colors
    val pulse = rememberInfiniteTransition(label = "next")
    val glow by pulse.animateFloat(0.35f, 1f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "glow")
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 16.dp)) {
        Box(Modifier.width(30.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val x = size.width / 2
                val w = 2.dp.toPx()
                val pathColor = if (stage == Stage.DONE) colors.accent.copy(alpha = 0.5f) else colors.hairline
                if (!isFirst) drawLine(pathColor, Offset(x, 0f), Offset(x, size.height / 2), w)
                if (!isLast) drawLine(if (stage == Stage.DONE) colors.accent.copy(alpha = 0.5f) else colors.hairline, Offset(x, size.height / 2), Offset(x, size.height), w)
                val c = Offset(x, size.height / 2)
                when (stage) {
                    Stage.DONE -> drawCircle(colors.accent, 8.dp.toPx(), c)
                    Stage.NEXT -> {
                        drawCircle(colors.accent.copy(alpha = 0.25f * glow), 13.dp.toPx(), c)
                        drawCircle(colors.background, 8.dp.toPx(), c)
                        drawCircle(colors.accent, 8.dp.toPx(), c, style = Stroke(2.dp.toPx()))
                        drawCircle(colors.accent, 3.5.dp.toPx(), c)
                    }
                    Stage.TODO -> {
                        drawCircle(colors.background, 6.dp.toPx(), c)
                        drawCircle(colors.textTertiary.copy(alpha = 0.6f), 6.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
                    }
                }
            }
            if (stage == Stage.DONE) Icon(IvoryIcons.Check, null, tint = colors.onAccent, modifier = Modifier.size(10.dp))
        }
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier
                .weight(1f)
                .padding(vertical = 5.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (stage == Stage.NEXT) colors.surfaceRaised else colors.surface)
                .border(1.dp, if (stage == Stage.NEXT) colors.accent.copy(alpha = 0.6f) else colors.hairline, RoundedCornerShape(18.dp))
                .pressable(pressedScale = 0.98f, onClick = onClick)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniBoard(
                lesson.previewFen, theme,
                Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .graphicsLayer { alpha = if (stage == Stage.DONE) 0.78f else 1f },
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).widthIn(min = 0.dp)) {
                Text(lesson.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(1.dp))
                Text(lesson.summary, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LevelBadge(lesson.level)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${lesson.steps.size} ${if (lesson.steps.size == 1) "step" else "steps"}",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = colors.textTertiary,
                    )
                }
            }
        }
    }
}

/** Colour-coded audience badge. */
@Composable
internal fun LevelBadge(level: Level) {
    val tint = level.tint
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(tint))
        Spacer(Modifier.width(5.dp))
        Text(level.label, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.3.sp), color = tint)
    }
}
