package app.ivory.chess.audio

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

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

class FeedbackPlayer(private val sound: SoundEngine) {
    @Volatile
    var hapticsEnabled: Boolean = true

    fun play(feedback: Feedback, view: View) {
        feedback.sfx?.let { sound.play(it) }
        if (hapticsEnabled) view.performHapticFeedback(hapticFor(feedback))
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
