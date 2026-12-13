package com.ghostgramlabs.speakalert.util

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.ghostgramlabs.speakalert.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The optional click on every tap ("Tap sounds" in Settings).
 *
 * Compose buttons, unlike classic Android views, never play the system click, so the app plays
 * it itself. It uses the system sound-effect stream: the phone's own click, at its system volume,
 * and silent when the phone is on silent or vibrate. The in-app switch decides, not the phone's
 * Touch sounds setting, so someone who wants the feedback here gets it without turning on clicks
 * for the whole phone.
 */
object TapSound {

    @Volatile
    var enabled: Boolean = false
        private set

    private var audioManager: AudioManager? = null

    fun initialize(context: Context, scope: CoroutineScope, repository: SettingsRepository) {
        audioManager = context.applicationContext.getSystemService(AudioManager::class.java)
        scope.launch { repository.tapSoundsEnabled.collect { enabled = it } }
    }

    /** Plays one click, whether or not the setting is on (the switch itself previews it). */
    fun play() {
        // The volume overload is the one that does not defer to the phone's Touch sounds
        // setting; -1 means the platform's default sound-effect volume.
        runCatching { audioManager?.playSoundEffect(AudioManager.FX_KEY_CLICK, -1f) }
    }
}

/**
 * Clicks when a tap anywhere inside lands on something that acted on it. Put it on the root of
 * each window: the activity's content, and each dialog or sheet, since those are separate windows
 * this cannot see into from outside.
 *
 * It only watches; it never consumes. A tap counts when a child consumed the lift of the finger,
 * which every clickable, toggle and text field does, and a scroll or drag does not.
 */
fun Modifier.tapSounds(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var dragged = false
        while (true) {
            // Final runs after every child has had its turn, so their consumption is visible.
            val event = awaitPointerEvent(PointerEventPass.Final)
            if (event.changes.any { it.pressed }) {
                // Buttons consume the press itself too; only a consumed movement is a drag.
                if (event.changes.any {
                        it.isConsumed && !it.changedToDownIgnoreConsumed() &&
                            it.positionChangeIgnoreConsumed() != Offset.Zero
                    }
                ) dragged = true
                continue
            }
            if (!dragged && TapSound.enabled && event.changes.any { it.isConsumed }) TapSound.play()
            break
        }
    }
}
