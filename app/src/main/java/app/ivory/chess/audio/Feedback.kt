package app.ivory.chess.audio

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Semantic feedback events emitted by view models; mapped here to sound and haptics. */
enum class Feedback(val sfx: Sfx?) {
    SELECT(Sfx.SELECT),
    MOVE(Sfx.MOVE),
    CAPTURE(Sfx.CAPTURE),
    CASTLE(Sfx.CASTLE),
    CHECK(Sfx.CHECK),
    PROMOTE(Sfx.PROMOTE),
    ILLEGAL(Sfx.ILLEGAL),
    GAME_END(Sfx.GAME_END),
    SUCCESS(Sfx.SUCCESS),
    START(Sfx.START),

    /** A light tick: UI changes and dragging over a legal square. */
    TICK(null),
}

/**
 * One feedback event. [haptic] is false for things the player watches rather than does: the
 * opponent's moves and scripted replies are heard, not felt. [delayMs] holds a move's sound
 * until the piece touches down on its square.
 */
data class Cue(val feedback: Feedback, val haptic: Boolean = true, val delayMs: Int = 0)

/**
 * Plays every cue from [cues], each at its own moment: a delayed cue never holds up the ones
 * behind it.
 */
suspend fun FeedbackPlayer.playAll(cues: Flow<Cue>, view: View) = coroutineScope {
    cues.collect { cue ->
        if (cue.delayMs <= 0) {
            play(cue, view)
        } else {
            launch {
                delay(cue.delayMs.toLong())
                play(cue, view)
            }
        }
    }
}

/**
 * Plays a page's [cues] for as long as the page is in view. In the background the game may go on
 * (the computer still finishes its move), but silently: what was missed is not played later.
 */
@Composable
fun PlayCues(player: FeedbackPlayer, cues: Flow<Cue>) {
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(player, cues, view, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { player.playAll(cues, view) }
    }
}

/**
 * Plays [Cue]s as sound and touch.
 *
 * Haptics follow two rules: a small object should feel small, and touch should agree with
 * sound. On devices with haptic primitives (Android 11+) every event is a soft composition timed
 * to its sound: low ticks for pieces, two for castling 115 ms apart, a gentle thud for check, a
 * slow swell at the end of a game. Elsewhere the lightest predefined effects are used; nothing
 * ever falls back to a long-press buzz.
 */
class FeedbackPlayer(private val sound: SoundEngine, context: Context) {
    @Volatile
    var hapticsEnabled: Boolean = true

    private val vibrator: Vibrator? = run {
        val app = context.applicationContext
        val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            app.getSystemService(Vibrator::class.java)
        }
        v?.takeIf { it.hasVibrator() }
    }

    private val composed: Map<Feedback, VibrationEffect> by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) compositions() else emptyMap()
    }

    fun play(cue: Cue, view: View) {
        cue.feedback.sfx?.let { sound.play(it) }
        if (cue.haptic && hapticsEnabled) touch(cue.feedback, view)
    }

    fun play(feedback: Feedback, view: View) = play(Cue(feedback), view)

    private fun touch(feedback: Feedback, view: View) {
        val v = vibrator
        val effect = composed[feedback] ?: predefined(feedback)
        if (effect != null && v != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                v.vibrate(effect)
            }
        } else {
            view.performHapticFeedback(lightConstant(feedback))
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun compositions(): Map<Feedback, VibrationEffect> {
        val v = vibrator ?: return emptyMap()
        val tick = VibrationEffect.Composition.PRIMITIVE_TICK
        val click = VibrationEffect.Composition.PRIMITIVE_CLICK
        if (!v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_CLICK)) return emptyMap()
        val api31 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        // The softest "landing" available: a low tick where supported, else a light tick.
        val land = if (api31 && v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)) {
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        } else {
            tick
        }
        val landScale = if (land == tick) 0.55f else 1f
        val thud = if (api31 && v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)) VibrationEffect.Composition.PRIMITIVE_THUD else null
        val rise = when {
            api31 && v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE) -> VibrationEffect.Composition.PRIMITIVE_SLOW_RISE
            v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE) -> VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
            else -> null
        }
        fun compose(build: VibrationEffect.Composition.() -> Unit): VibrationEffect =
            VibrationEffect.startComposition().apply(build).compose()

        return buildMap {
            put(Feedback.TICK, compose { addPrimitive(tick, 0.3f) })
            put(Feedback.SELECT, compose { addPrimitive(tick, 0.38f) })
            put(Feedback.MOVE, compose { addPrimitive(land, 0.62f * landScale) })
            put(Feedback.CASTLE, compose { addPrimitive(land, 0.55f * landScale); addPrimitive(land, 0.45f * landScale, 115) })
            put(Feedback.CAPTURE, compose { addPrimitive(land, 0.8f * landScale); addPrimitive(tick, 0.28f, 46) })
            put(
                Feedback.CHECK,
                if (thud != null) compose { addPrimitive(thud, 0.5f) } else compose { addPrimitive(land, 0.85f * landScale); addPrimitive(tick, 0.3f, 60) },
            )
            put(Feedback.ILLEGAL, compose { addPrimitive(land, 0.45f * landScale); addPrimitive(land, 0.35f * landScale, 80) })
            put(Feedback.START, compose { addPrimitive(tick, 0.32f); addPrimitive(tick, 0.24f, 110) })
            if (rise != null) {
                put(Feedback.PROMOTE, compose { addPrimitive(rise, 0.25f); addPrimitive(tick, 0.45f, 40) })
                put(Feedback.SUCCESS, compose { addPrimitive(rise, 0.25f); addPrimitive(tick, 0.42f, 30) })
                put(Feedback.GAME_END, compose { addPrimitive(rise, 0.32f); addPrimitive(click, 0.32f, 40) })
            } else {
                put(Feedback.PROMOTE, compose { addPrimitive(tick, 0.45f); addPrimitive(tick, 0.35f, 120) })
                put(Feedback.SUCCESS, compose { addPrimitive(tick, 0.42f); addPrimitive(tick, 0.32f, 120) })
                put(Feedback.GAME_END, compose { addPrimitive(click, 0.32f); addPrimitive(tick, 0.3f, 140) })
            }
        }
    }

    /** Android 10: the predefined light effects; checks and endings get a crisp click. */
    private fun predefined(feedback: Feedback): VibrationEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return when (feedback) {
            Feedback.CHECK, Feedback.GAME_END -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
            else -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        }
    }

    /** Android 8 and 9: the lightest view constants. */
    private fun lightConstant(feedback: Feedback): Int = when (feedback) {
        Feedback.CHECK, Feedback.GAME_END, Feedback.CAPTURE -> HapticFeedbackConstants.KEYBOARD_TAP
        else -> HapticFeedbackConstants.CLOCK_TICK
    }
}
