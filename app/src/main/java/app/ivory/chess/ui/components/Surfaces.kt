package app.ivory.chess.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.composed
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.domain.engine.Square
import app.ivory.chess.ui.board.drawPiece
import app.ivory.chess.ui.theme.BoardTheme
import app.ivory.chess.ui.theme.Ivory
import app.ivory.chess.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.delay

/**
 * App background shared by every page: a soft vertical gradient, a faint glow of the accent
 * falling from the top, and a fine dither grain. Smooth dark gradients band visibly on 8-bit
 * panels; noise of a level or two either way dissolves the steps without reading as texture.
 */
@Composable
fun IvoryBackground(content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    val colors = Ivory.colors
    val grain = remember { ShaderBrush(ImageShader(DitherNoise.bitmap, TileMode.Repeated, TileMode.Repeated)) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.backgroundTop, colors.background)))
            .drawBehind {
                val radius = size.width * 1.15f
                val center = Offset(size.width * 0.5f, -size.width * 0.42f)
                drawCircle(
                    Brush.radialGradient(
                        listOf(colors.accent.copy(alpha = if (colors.isDark) 0.075f else 0.1f), Color.Transparent),
                        center = center, radius = radius,
                    ),
                    radius = radius, center = center,
                )
                drawRect(grain, alpha = if (colors.isDark) 0.06f else 0.045f)
            },
    ) { content() }
}

/** A small tile of monochrome noise: each pixel a touch lighter or darker than its neighbours. */
private object DitherNoise {
    val bitmap: ImageBitmap by lazy {
        val size = 128
        val rnd = kotlin.random.Random(7)
        val pixels = IntArray(size * size) {
            val a = rnd.nextInt(0, 48)
            val rgb = if (rnd.nextBoolean()) 0xFFFFFF else 0x000000
            (a shl 24) or rgb
        }
        android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

/** Page header: back button, title (+ optional subtitle) and trailing actions. */
@Composable
fun PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = Ivory.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconAction(IvoryIcons.Back, "Back", onClick = onBack)
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        actions()
    }
}

/** A full page: background, system bar insets and header. */
@Composable
fun PageScaffold(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    IvoryBackground {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            PageHeader(title, subtitle = subtitle, onBack = onBack, actions = actions)
            content()
        }
    }
}

/** Raised card surface with hairline border; tappable when [onClick] is given. */
@Composable
fun IvoryCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = Ivory.colors
    val border by animateColorAsState(if (highlighted) colors.accent else colors.hairline, tween(220), label = "cardBorder")
    var m = modifier
        .shadow(if (highlighted) 14.dp else 6.dp, RoundedCornerShape(22.dp), ambientColor = colors.shadow, spotColor = colors.shadow)
        .clip(RoundedCornerShape(22.dp))
        .background(colors.surface)
        .border(if (highlighted) 1.5.dp else 1.dp, border, RoundedCornerShape(22.dp))
    if (onClick != null) m = m.pressable(pressedScale = 0.975f, onClick = onClick)
    Column(m.padding(16.dp), content = content)
}

/** Gentle rise-and-fade entrance, staggered by [index]. Skipped when motion is reduced. */
fun Modifier.entrance(index: Int): Modifier = composed {
    val motion = LocalMotionEnabled.current
    val progress = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!motion) return@LaunchedEffect
        delay(60L + index * 55L)
        progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 260f))
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 26.dp.toPx()
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
        color = Ivory.colors.accent,
        modifier = modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
fun IvorySwitch(on: Boolean, modifier: Modifier = Modifier) {
    val colors = Ivory.colors
    val progress by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 600f), label = "switch")
    Canvas(modifier.size(width = 46.dp, height = 28.dp)) {
        drawRoundRect(lerp(colors.surfaceSunken, colors.accent, progress), cornerRadius = CornerRadius(size.height / 2))
        val r = size.height / 2 - 3.dp.toPx()
        val x = size.height / 2 + (size.width - size.height) * progress
        drawCircle(Color.Black.copy(alpha = 0.18f), r, Offset(x, size.height / 2 + 1.dp.toPx()))
        drawCircle(Color.White, r, Offset(x, size.height / 2))
    }
}

/** A settings row with a label, optional caption and a switch; the whole row toggles. */
@Composable
fun ToggleRow(label: String, on: Boolean, caption: String? = null, onToggle: () -> Unit) {
    val colors = Ivory.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .pressable(pressedScale = 0.985f, role = Role.Switch, onClick = onToggle)
            .semantics { toggleableState = ToggleableState(on) }
            .padding(vertical = 10.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
        }
        Spacer(Modifier.width(12.dp))
        IvorySwitch(on)
    }
}

/** A board-material swatch: a 4x4 corner of the board with a real knight on it. */
@Composable
fun ThemeSwatch(theme: BoardTheme, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = Ivory.colors
    val lift by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "swatch")
    Column(modifier.pressable(role = Role.RadioButton, onClick = onClick).semantics { this.selected = selected }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .graphicsLayer {
                    scaleX = 0.94f + 0.06f * lift
                    scaleY = 0.94f + 0.06f * lift
                }
                .shadow((2 + 8 * lift).dp, RoundedCornerShape(14.dp), ambientColor = colors.shadow, spotColor = colors.shadow)
                .clip(RoundedCornerShape(14.dp))
                .background(theme.frame)
                .border(2.dp, colors.accent.copy(alpha = lift), RoundedCornerShape(14.dp))
                .padding(4.dp)
                .clip(RoundedCornerShape(10.dp)),
        ) {
            // A corner of the real board: the same veneer, stone or marble as the squares in play.
            val lightMap = remember(theme.material) { app.ivory.chess.ui.board.BoardTextures.map(theme.material) }
            val darkMap = remember(theme.material) {
                app.ivory.chess.ui.board.BoardTextures.map(theme.material, across = theme.material == app.ivory.chess.ui.theme.SurfaceMaterial.WOOD)
            }
            Canvas(Modifier.fillMaxSize()) {
                val sq = size.width / 4f
                for (r in 0 until 4) for (f in 0 until 4) {
                    val light = Square.isLight(Square.of(f, r))
                    val x0 = (f * sq).toInt()
                    val y0 = ((3 - r) * sq).toInt()
                    drawImage(
                        if (light) lightMap else darkMap,
                        srcOffset = androidx.compose.ui.unit.IntOffset(f * 112 + 20, r * 112 + 20),
                        srcSize = androidx.compose.ui.unit.IntSize(96, 96),
                        dstOffset = androidx.compose.ui.unit.IntOffset(x0, y0),
                        dstSize = androidx.compose.ui.unit.IntSize(((f + 1) * sq).toInt() - x0, ((4 - r) * sq).toInt() - y0),
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(if (light) theme.light else theme.dark, androidx.compose.ui.graphics.BlendMode.Modulate),
                    )
                }
                drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)))
                translate(sq, sq * 0.9f) {
                    drawPiece(Piece.of(Piece.WHITE, Piece.KNIGHT), extent = Size(sq * 2f, sq * 2f))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(theme.name, style = MaterialTheme.typography.labelSmall, color = if (selected) colors.textPrimary else colors.textSecondary, maxLines = 1)
    }
}

/** Horizontal arrangement helper with equal gaps. */
val GapRow = Arrangement.spacedBy(10.dp)
