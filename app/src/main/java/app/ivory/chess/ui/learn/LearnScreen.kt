package app.ivory.chess.ui.learn

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ivory.chess.audio.FeedbackPlayer
import app.ivory.chess.domain.engine.Position
import app.ivory.chess.domain.engine.Square
import app.ivory.chess.domain.learn.Lesson
import app.ivory.chess.domain.learn.LessonCategory
import app.ivory.chess.domain.learn.LessonStep
import app.ivory.chess.domain.learn.Level
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.ivory.chess.ui.board.ChessBoard
import app.ivory.chess.ui.board.drawPiece
import app.ivory.chess.ui.components.IconAction
import app.ivory.chess.ui.components.IvoryBackground
import app.ivory.chess.ui.components.MiniBoard
import app.ivory.chess.ui.components.ProgressRing
import app.ivory.chess.ui.components.IvoryIcons
import app.ivory.chess.ui.components.PrimaryButton
import app.ivory.chess.ui.components.SecondaryButton
import app.ivory.chess.ui.components.pressable
import app.ivory.chess.ui.theme.BoardTheme
import app.ivory.chess.ui.theme.BoardThemes
import app.ivory.chess.ui.theme.Ivory
import kotlin.math.min

/** The Learn page: tabs of lessons. Opening one navigates to its own page. */
@Composable
fun LearnCatalogScreen(vm: LearnViewModel, boardThemeId: String, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(LessonCategory.BASICS) }
    IvoryBackground {
        LessonCatalog(vm.catalog, state.completed, BoardThemes.byId(boardThemeId), tab, { tab = it }, onOpen, onBack)
    }
}

/** One lesson on its own page. Closes itself when the learner finishes. */
@Composable
fun LessonScreen(
    vm: LearnViewModel,
    lessonId: String,
    feedback: FeedbackPlayer,
    boardThemeId: String,
    showCoordinates: Boolean,
    onBack: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    LaunchedEffect(vm) { vm.feedback.collect { feedback.play(it, view) } }
    LaunchedEffect(lessonId) { if (vm.state.value.lesson?.id != lessonId) vm.open(lessonId) }
    val finishedBaseline = remember { vm.state.value.finishedCount }
    LaunchedEffect(state.finishedCount) { if (state.finishedCount > finishedBaseline) onBack() }
    IvoryBackground {
        if (state.lesson?.id == lessonId) LessonPlayer(state, vm, BoardThemes.byId(boardThemeId), showCoordinates, onBack)
    }
}

// ------------------------------------------------------------------------------------------------
// Catalog
// ------------------------------------------------------------------------------------------------

@Composable
fun LessonCatalog(
    all: Map<LessonCategory, List<Lesson>>,
    completed: Set<String>,
    theme: BoardTheme,
    tab: LessonCategory,
    onTab: (LessonCategory) -> Unit,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
) {
    val colors = Ivory.colors
    val total = all.values.sumOf { it.size }
    val done = all.values.flatten().count { it.id in completed }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(IvoryIcons.Back, "Back", onClick = onBack)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Learn", style = MaterialTheme.typography.displaySmall, color = colors.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "From your first move to grandmaster ideas: openings, tactics, mates, strategy and endgames.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary,
                )
            }
            Spacer(Modifier.width(12.dp))
            ProgressRing(done, total)
        }
        Spacer(Modifier.height(14.dp))
        CategoryTabs(all, completed, tab, onTab)
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                (fadeIn(tween(260, delayMillis = 40)) + slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = 420f)) { if (forward) it / 5 else -it / 5 }) togetherWith
                    (fadeOut(tween(140)) + slideOutHorizontally(tween(200)) { if (forward) -it / 8 else it / 8 })
            },
            label = "tab",
            modifier = Modifier.weight(1f),
        ) { category ->
            val lessons = all[category].orEmpty()
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "blurb") {
                    Text(category.blurb, style = MaterialTheme.typography.bodySmall, color = colors.textTertiary, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
                }
                var order = 0
                lessons.groupBy { it.section }.forEach { (section, sectionLessons) ->
                    item(key = "s-$section") { SectionHeader(section, sectionLessons.size) }
                    items(sectionLessons, key = { it.id }) { lesson ->
                        LessonCard(lesson, lesson.id in completed, theme, order++) { onOpen(lesson.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTabs(
    all: Map<LessonCategory, List<Lesson>>,
    completed: Set<String>,
    selected: LessonCategory,
    onSelect: (LessonCategory) -> Unit,
) {
    val colors = Ivory.colors
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(selected) { listState.animateScrollToItem((all.keys.indexOf(selected) - 1).coerceAtLeast(0)) }
    androidx.compose.foundation.lazy.LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        items(all.keys.toList(), key = { it.name }) { category ->
            val active = category == selected
            val bg by androidx.compose.animation.animateColorAsState(if (active) colors.accent else colors.surfaceRaised, tween(220), label = "tabBg")
            val fg by androidx.compose.animation.animateColorAsState(if (active) colors.onAccent else colors.textPrimary, tween(220), label = "tabFg")
            val lessons = all[category].orEmpty()
            val finished = lessons.count { it.id in completed }
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .border(1.dp, if (active) Color.Transparent else colors.hairline, RoundedCornerShape(50))
                    .pressable(pressedScale = 0.95f) { onSelect(category) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(category.title, style = MaterialTheme.typography.labelLarge, color = fg)
                Spacer(Modifier.width(6.dp))
                Text("$finished/${lessons.size}", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun SectionHeader(section: String, count: Int) {
    val colors = Ivory.colors
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(section.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.3.sp), color = colors.accent, modifier = Modifier.weight(1f))
        Text("$count", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
    }
}

/** Colour-coded audience badge. */
@Composable
private fun LevelBadge(level: Level) {
    val tint = when (level) {
        Level.BEGINNER -> Color(0xFF5FB98A)
        Level.INTERMEDIATE -> Color(0xFF6E9FE0)
        Level.ADVANCED -> Color(0xFFD9A35A)
        Level.MASTER -> Color(0xFFD9667A)
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(tint))
        Spacer(Modifier.width(4.dp))
        Text(level.label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun LessonCard(lesson: Lesson, completed: Boolean, theme: BoardTheme, order: Int, onClick: () -> Unit) {
    val colors = Ivory.colors
    val motion = app.ivory.chess.ui.theme.LocalMotionEnabled.current
    val appear = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!motion) return@LaunchedEffect
        kotlinx.coroutines.delay((order.coerceAtMost(10) * 35).toLong())
        appear.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 300f))
    }
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 24.dp.toPx()
            }
            .shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surface)
            .border(1.dp, colors.hairline, RoundedCornerShape(20.dp))
            .pressable(pressedScale = 0.97f, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniBoard(lesson.previewFen, theme, Modifier.size(68.dp).clip(RoundedCornerShape(12.dp)))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(lesson.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(lesson.summary, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LevelBadge(lesson.level)
                Spacer(Modifier.width(8.dp))
                Text(
                    "${lesson.steps.size} ${if (lesson.steps.size == 1) "step" else "steps"}",
                    style = MaterialTheme.typography.labelSmall, color = colors.textTertiary,
                )
            }
        }
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (completed) colors.accent else colors.surfaceSunken),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (completed) IvoryIcons.Check else IvoryIcons.ChevronRight, null,
                tint = if (completed) colors.onAccent else colors.textSecondary, modifier = Modifier.size(16.dp),
            )
        }
    }
}

// ------------------------------------------------------------------------------------------------
// Lesson player
// ------------------------------------------------------------------------------------------------

@Composable
private fun LessonPlayer(state: LessonUiState, vm: LearnViewModel, theme: BoardTheme, showCoordinates: Boolean, onBack: () -> Unit) {
    val colors = Ivory.colors
    val lesson = state.lesson ?: return
    BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
        val screenW = maxWidth
        val screenH = maxHeight
        val landscape = screenW > screenH * 1.05f
        val header: @Composable () -> Unit = {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(IvoryIcons.Back, "Back", onClick = onBack)
                Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(lesson.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${lesson.section} · ${lesson.level.label}", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                StepDots(state.stepIndex, state.stepCount)
                Spacer(Modifier.width(10.dp))
            }
        }
        val board: @Composable (Modifier) -> Unit = { m ->
            ChessBoard(
                state = state.board,
                theme = theme,
                whiteAtBottom = state.whiteAtBottom,
                showCoordinates = showCoordinates,
                onSquareTap = vm::onSquareTap,
                onDragStart = vm::onDragStart,
                onDrop = vm::onDrop,
                onPromotionPick = vm::onPromotionPick,
                onPromotionDismiss = vm::onPromotionDismiss,
                modifier = m,
            )
        }
        if (landscape) {
            Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val size = min(screenH.value - 24f, screenW.value * 0.55f).dp
                Box(Modifier.size(size)) { board(Modifier.fillMaxSize()) }
                Column(Modifier.weight(1f)) {
                    header()
                    StepPanel(state, vm, Modifier.weight(1f))
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                header()
                val size = min(screenW.value - 20f, screenH.value * 0.52f).dp
                Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                    board(Modifier.size(size))
                }
                StepPanel(state, vm, Modifier.weight(1f).padding(top = 14.dp))
            }
        }
    }
}

@Composable
private fun StepDots(index: Int, count: Int) {
    val colors = Ivory.colors
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val width by animateFloatAsState(if (i == index) 18f else 6f, spring(dampingRatio = 0.7f, stiffness = 500f), label = "dot")
            Box(
                Modifier
                    .size(width = width.dp, height = 6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (i <= index) colors.accent else colors.textTertiary.copy(alpha = 0.35f)),
            )
        }
    }
}

@Composable
private fun StepPanel(state: LessonUiState, vm: LearnViewModel, modifier: Modifier) {
    val colors = Ivory.colors
    val step = state.step ?: return
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        AnimatedContent(
            targetState = state.stepIndex to step,
            contentKey = { it.first },
            transitionSpec = {
                (fadeIn(tween(280, delayMillis = 80)) + slideInVertically(spring(dampingRatio = 0.9f, stiffness = 400f)) { it / 6 }) togetherWith
                    fadeOut(tween(140))
            },
            label = "stepText",
            modifier = Modifier.weight(1f),
        ) { (_, shown) ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Text(kindLabel(shown).uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp), color = colors.accent)
                Spacer(Modifier.height(4.dp))
                Text(shown.title, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                Spacer(Modifier.height(8.dp))
                Text(shown.text, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                Spacer(Modifier.height(12.dp))
                StepExtras(state, vm, shown)
            }
        }
        StepNavigation(state, vm)
    }
}

private fun kindLabel(step: LessonStep) = when (step) {
    is LessonStep.Explain -> "Study"
    is LessonStep.Explore -> "Try it"
    is LessonStep.Demo -> "Watch"
    is LessonStep.Puzzle -> "Your move"
}

@Composable
private fun StepExtras(state: LessonUiState, vm: LearnViewModel, step: LessonStep) {
    val colors = Ivory.colors
    when (step) {
        is LessonStep.Demo -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconAction(IvoryIcons.Back, "Previous move", enabled = state.demoPly > 0, onClick = vm::demoBack)
                Box(
                    Modifier
                        .size(48.dp)
                        .shadow(10.dp, CircleShape, ambientColor = colors.accent, spotColor = colors.accent)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .pressable(onClick = vm::toggleAutoplay),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (state.autoplay) IvoryIcons.Pause else IvoryIcons.Play, "Autoplay", tint = colors.onAccent, modifier = Modifier.size(20.dp))
                }
                IconAction(IvoryIcons.ChevronRight, "Next move", enabled = state.demoPly < step.moves.size, onClick = vm::demoForward)
                Spacer(Modifier.width(10.dp))
                Text("${state.demoPly} / ${step.moves.size}", style = MaterialTheme.typography.labelMedium, color = colors.textTertiary)
            }
            Spacer(Modifier.height(10.dp))
            AnimatedContent(
                targetState = Triple(state.demoPly, step.moves.getOrNull(state.demoPly - 1)?.san, state.demoComment),
                contentKey = { it.first },
                transitionSpec = { (fadeIn(tween(220)) + slideInVertically { it / 3 }) togetherWith fadeOut(tween(120)) },
                label = "comment",
            ) { (ply, san, comment) ->
                if (san != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceRaised)
                            .padding(12.dp),
                    ) {
                        Text(moveLabel(ply, step.fen, san), style = MaterialTheme.typography.labelLarge, color = colors.accent)
                        comment?.let {
                            Spacer(Modifier.width(10.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                        }
                    }
                } else {
                    Spacer(Modifier.height(1.dp))
                }
            }
        }
        is LessonStep.Puzzle -> {
            AnimatedContent(
                targetState = state.message,
                transitionSpec = { (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f)) togetherWith (fadeOut(tween(120)) + scaleOut(targetScale = 0.98f)) },
                label = "puzzleMsg",
            ) { msg ->
                if (msg != null) {
                    val tint = when (state.puzzleStatus) {
                        PuzzleStatus.SOLVED, PuzzleStatus.CORRECT_SO_FAR -> colors.success
                        PuzzleStatus.WRONG -> colors.danger
                        PuzzleStatus.SOLVING -> colors.textSecondary
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(tint.copy(alpha = 0.12f))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.puzzleStatus == PuzzleStatus.SOLVED) {
                            Icon(IvoryIcons.Check, null, tint = tint, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(msg, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary)
                    }
                } else {
                    Spacer(Modifier.height(1.dp))
                }
            }
            AnimatedVisibility(state.showHint && state.puzzleStatus != PuzzleStatus.SOLVED) {
                Text("Hint: ${step.hint}", style = MaterialTheme.typography.bodySmall, color = colors.accent, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(10.dp))
            if (state.puzzleStatus != PuzzleStatus.SOLVED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallChip(if (state.showHint) "Hide hint" else "Hint", IvoryIcons.Bulb, vm::toggleHint)
                    SmallChip("Show me", IvoryIcons.Eye, vm::revealSolution)
                }
            } else {
                SmallChip("Try again", IvoryIcons.Reset, vm::retryPuzzle)
            }
        }
        is LessonStep.Explore -> {
            AnimatedVisibility(state.stepDone) {
                SmallChip("Reset position", IvoryIcons.Reset, vm::resetExplore)
            }
        }
        is LessonStep.Explain -> Unit
    }
}

private fun moveLabel(ply: Int, fen: String, san: String): String {
    val startsWhite = fen.split(" ").getOrNull(1) != "b"
    val index = ply - 1 + if (startsWhite) 0 else 1
    val number = index / 2 + 1
    return if (index % 2 == 0) "$number. $san" else "$number… $san"
}

@Composable
private fun SmallChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val colors = Ivory.colors
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceRaised)
            .border(1.dp, colors.hairline, RoundedCornerShape(50))
            .pressable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = colors.textSecondary, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
    }
}

@Composable
private fun StepNavigation(state: LessonUiState, vm: LearnViewModel) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 52.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.stepIndex > 0) {
            SecondaryButton("Back", Modifier.widthIn(min = 96.dp), icon = IvoryIcons.Back, onClick = vm::previousStep)
        }
        val label = when {
            state.isLastStep && state.stepDone -> "Finish lesson"
            state.isLastStep -> "Skip & finish"
            state.stepDone -> "Continue"
            else -> "Skip"
        }
        if (state.stepDone || state.isLastStep) {
            PrimaryButton(label, Modifier.weight(1f), icon = if (state.isLastStep) IvoryIcons.Check else IvoryIcons.ChevronRight, onClick = vm::nextStep)
        } else {
            SecondaryButton(label, Modifier.weight(1f), icon = IvoryIcons.ChevronRight, onClick = vm::nextStep)
        }
    }
}
