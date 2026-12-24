package app.ivory.chess.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ivory.chess.ui.theme.Ivory

/** Springy press-down scale shared by every touchable in the app. */
fun Modifier.pressable(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    role: Role = Role.Button,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
        label = "press",
    )
    val view = androidx.compose.ui.platform.LocalView.current
    val haptics = app.ivory.chess.ui.theme.LocalHapticsEnabled.current
    // The lightest tick the instant the finger lands: the control feels physical before it acts,
    // without the firm click a key press would give.
    androidx.compose.runtime.LaunchedEffect(pressed) {
        if (pressed && enabled && haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK)
    }
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = role, onClick = onClick)
}

@Composable
fun IconAction(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    size: Dp = 44.dp,
    onClick: () -> Unit,
) {
    val colors = Ivory.colors
    val tint by animateColorAsState(
        when {
            !enabled -> colors.textTertiary.copy(alpha = 0.5f)
            active -> colors.accent
            else -> colors.textPrimary
        },
        tween(200), label = "tint",
    )
    val bg by animateColorAsState(if (active) colors.accentSoft else Color.Transparent, tween(200), label = "bg")
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .pressable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(21.dp))
    }
}

/**
 * An icon button that acts the moment it is pressed and, held down, keeps acting with gentle
 * acceleration: holding "next" scrubs through a game. Accessibility services see a plain button.
 */
@Composable
fun RepeatIconAction(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 44.dp,
    onStep: () -> Unit,
) {
    val colors = Ivory.colors
    val step by rememberUpdatedState(onStep)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed && enabled) 0.9f else 1f, spring(dampingRatio = 0.55f, stiffness = 900f), label = "repeatPress")
    val tint by animateColorAsState(if (enabled) colors.textPrimary else colors.textTertiary.copy(alpha = 0.5f), tween(200), label = "repeatTint")
    val bg by animateColorAsState(if (pressed && enabled) colors.accentSoft else Color.Transparent, tween(120), label = "repeatBg")
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(bg)
            .semantics {
                role = Role.Button
                contentDescription = description
                if (!enabled) disabled()
                onClick { step(); true }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown().consume()
                    pressed = true
                    try {
                        step()
                        var interval = 380L
                        while (true) {
                            // Released (or cancelled) before the interval elapsed: stop. Otherwise step again, a little sooner.
                            val released = withTimeoutOrNull(interval) {
                                waitForUpOrCancellation()?.consume()
                                true
                            }
                            if (released == true) break
                            step()
                            interval = (interval * 0.78f).toLong().coerceAtLeast(70L)
                        }
                    } finally {
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
    }
}

/** A segmented control with a springy sliding thumb. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
) {
    val colors = Ivory.colors
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surfaceSunken)
            .padding(3.dp),
    ) {
        val segment = maxWidth / options.size
        val thumbX by animateDpAsState(
            targetValue = segment * selectedIndex,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
            label = "thumb",
        )
        Box(
            Modifier
                .offset { androidx.compose.ui.unit.IntOffset(thumbX.roundToPx(), 0) }
                .width(segment)
                .fillMaxHeight()
                .shadow(3.dp, RoundedCornerShape(10.dp), ambientColor = colors.shadow, spotColor = colors.shadow)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceRaised),
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { i, label ->
                val textColor by animateColorAsState(
                    if (i == selectedIndex) colors.textPrimary else colors.textSecondary, tween(220), label = "seg",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pressable(pressedScale = 0.96f, role = Role.Tab) { onSelect(i) }
                        .semantics { selected = i == selectedIndex },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = Ivory.colors
    Row(
        modifier
            .height(52.dp)
            .shadow(14.dp, RoundedCornerShape(18.dp), ambientColor = colors.accent, spotColor = colors.accent)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.92f).compositeOver(Color.White, 0.18f), colors.accent)))
            .pressable(enabled = enabled, pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = colors.onAccent, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = colors.onAccent)
    }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    val colors = Ivory.colors
    Row(
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceRaised)
            .border(1.dp, colors.hairline, RoundedCornerShape(18.dp))
            .pressable(pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = colors.textPrimary, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
    }
}

/** Three dots breathing in sequence: the bot is thinking. */
@Composable
fun ThinkingDots(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "thinking")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Restart),
        label = "phase",
    )
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            Box(
                Modifier
                    .size(5.dp)
                    .graphicsLayer {
                        val d = ((phase - i + 3f) % 3f)
                        val k = if (d < 1f) kotlin.math.sin(d * Math.PI).toFloat() else 0f
                        scaleX = 0.7f + 0.5f * k
                        scaleY = 0.7f + 0.5f * k
                        alpha = 0.35f + 0.65f * k
                    }
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

private fun Color.compositeOver(other: Color, amount: Float): Color = Color(
    red = red + (other.red - red) * amount,
    green = green + (other.green - green) * amount,
    blue = blue + (other.blue - blue) * amount,
    alpha = alpha,
)
