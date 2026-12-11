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
 * Plays [Feedback] as sound and touch. On devices with haptic primitives (Android 11+), the
 * weightier events get composed effects shaped like their sounds: castling lands as two taps,
 * a capture knocks twice, check is a heavy thud, the end of a game swells and lands. Everything
 * else, and every other device, uses the system's own haptic constants.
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

    fun play(feedback: Feedback, view: View) {
        feedback.sfx?.let { sound.play(it) }
        if (!hapticsEnabled) return
        val effect = composed[feedback]
        val v = vibrator
        if (effect != null && v != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                v.vibrate(effect)
            }
        } else {
            view.performHapticFeedback(hapticFor(feedback))
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun compositions(): Map<Feedback, VibrationEffect> {
        val v = vibrator ?: return emptyMap()
        val click = VibrationEffect.Composition.PRIMITIVE_CLICK
        val tick = VibrationEffect.Composition.PRIMITIVE_TICK
        val rise = VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
        if (!v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK, VibrationEffect.Composition.PRIMITIVE_TICK)) return emptyMap()
        val thud = if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)
        ) {
            VibrationEffect.Composition.PRIMITIVE_THUD
        } else {
            null
        }
        val canRise = v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)
        fun compose(build: VibrationEffect.Composition.() -> Unit): VibrationEffect =
            VibrationEffect.startComposition().apply(build).compose()

        return buildMap {
            // Two pieces land, 95 ms apart, as in the castling sound.
            put(Feedback.CASTLE, compose { addPrimitive(click, 0.55f); addPrimitive(click, 0.5f, 95) })
            // The capturing piece lands, then the captured one is knocked away.
            put(Feedback.CAPTURE, compose { addPrimitive(click, 0.9f); addPrimitive(tick, 0.6f, 28) })
            put(
                Feedback.CHECK,
                if (thud != null) compose { addPrimitive(thud, 1f) } else compose { addPrimitive(click, 1f); addPrimitive(click, 0.45f, 70) },
            )
            if (canRise) {
                put(Feedback.PROMOTE, compose { addPrimitive(click, 0.8f); addPrimitive(rise, 0.5f, 40) })
                put(Feedback.GAME_END, compose { addPrimitive(rise, 0.7f); addPrimitive(click, 1f, 40) })
                put(Feedback.SUCCESS, compose { addPrimitive(rise, 0.45f); addPrimitive(click, 0.7f, 30) })
            }
        }
    }

    private fun hapticFor(feedback: Feedback): Int = when (feedback) {
        Feedback.SELECT, Feedback.TICK -> HapticFeedbackConstants.CLOCK_TICK
        Feedback.MOVE, Feedback.CASTLE -> HapticFeedbackConstants.KEYBOARD_TAP
        Feedback.CAPTURE, Feedback.PROMOTE -> HapticFeedbackConstants.CONTEXT_CLICK
        // A heavy, distinct thud for check.
        Feedback.CHECK -> HapticFeedbackConstants.LONG_PRESS
        Feedback.ILLEGAL ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT
            else HapticFeedbackConstants.LONG_PRESS
        Feedback.GAME_END, Feedback.SUCCESS, Feedback.START ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
            else HapticFeedbackConstants.CONTEXT_CLICK
    }
}
