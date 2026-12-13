package com.ghostgramlabs.speakalert.alarm

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.ghostgramlabs.speakalert.util.FileLogger

/**
 * The signals for people who may not hear a reminder: a strong vibration on repeat and a
 * blinking camera flashlight, each its own switch under "When a reminder rings".
 *
 * Runs alongside the reminder's sound and lives as long as [ToneAlertPlayer] does: started when an
 * alert is posted, stopped by Done, Snooze or Silence, and by a time limit so a phone left on a
 * table does not buzz and blink until its battery runs out.
 */
object AlertSignals {
    private val handler = Handler(Looper.getMainLooper())
    private var vibrator: Vibrator? = null
    private var cameraManager: CameraManager? = null
    private var torchCameraId: String? = null
    private var torchOn = false
    private var activeReminderId: Long? = null
    private var blinkRunnable: Runnable? = null
    private var timeoutRunnable: Runnable? = null

    /** Long, hard pulses with short gaps: unmistakable in a pocket, unlike a notification buzz. */
    private val VIBRATION_TIMINGS = longArrayOf(0, 900, 300, 900, 300, 900, 900)
    private const val BLINK_MS = 400L
    /** "Never stop" for the sound still ends the vibration and light after this long. */
    private const val MAX_MINUTES = 10
    private const val PREVIEW_ID = Long.MIN_VALUE
    private const val PREVIEW_MS = 3_000L

    @Synchronized
    fun isActive(): Boolean = activeReminderId != null

    @Synchronized
    fun start(
        context: Context,
        reminderId: Long,
        vibrate: Boolean,
        flash: Boolean,
        timeoutMinutes: Int
    ) {
        stop()
        if (!vibrate && !flash) return
        // A phone call is not the moment for either; the notification is still posted.
        if (com.ghostgramlabs.speakalert.util.PhoneCallState.isInCall(context)) {
            FileLogger.log("SIGNALS: Skipped - phone call in progress")
            return
        }
        val appContext = context.applicationContext
        activeReminderId = reminderId
        if (vibrate) startVibration(appContext)
        if (flash) startBlinking(appContext)

        val minutes = if (timeoutMinutes in 1..MAX_MINUTES) timeoutMinutes else MAX_MINUTES
        timeoutRunnable = Runnable {
            FileLogger.log("SIGNALS: Time limit reached")
            stop()
        }.also { handler.postDelayed(it, minutes * 60_000L) }
        FileLogger.log("SIGNALS: Started vibrate=$vibrate flash=$flash for $minutes min")
    }

    /** A few seconds of a signal, when its switch is turned on, so the user knows what to expect. */
    fun preview(context: Context, vibrate: Boolean, flash: Boolean) {
        start(context, PREVIEW_ID, vibrate, flash, timeoutMinutes = 1)
        handler.postDelayed({ stop(PREVIEW_ID) }, PREVIEW_MS)
    }

    /** Stops both signals; with [reminderId], only if they belong to that reminder. */
    @Synchronized
    fun stop(reminderId: Long? = null) {
        if (activeReminderId == null) return
        if (reminderId != null && reminderId != activeReminderId) return
        timeoutRunnable?.let { handler.removeCallbacks(it) }
        timeoutRunnable = null
        blinkRunnable?.let { handler.removeCallbacks(it) }
        blinkRunnable = null
        runCatching { vibrator?.cancel() }
        vibrator = null
        setTorch(false)
        cameraManager = null
        torchCameraId = null
        activeReminderId = null
    }

    private fun startVibration(context: Context) {
        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (device == null || !device.hasVibrator()) return
        val amplitudes = IntArray(VIBRATION_TIMINGS.size) { if (it % 2 == 1) 255 else 0 }
        val effect = if (device.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(VIBRATION_TIMINGS, amplitudes, 0)
        } else {
            VibrationEffect.createWaveform(VIBRATION_TIMINGS, 0)
        }
        try {
            // Alarm usage, so it still vibrates with the phone on silent, which is exactly when
            // someone relying on it needs it.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                device.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            } else {
                @Suppress("DEPRECATION")
                device.vibrate(
                    effect,
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
                )
            }
            vibrator = device
        } catch (e: Exception) {
            FileLogger.logError("SIGNALS", "Vibration failed", e)
        }
    }

    private fun startBlinking(context: Context) {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) return
        val manager = context.getSystemService(CameraManager::class.java) ?: return
        val id = runCatching {
            manager.cameraIdList.firstOrNull { cameraId ->
                manager.getCameraCharacteristics(cameraId)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull() ?: return
        cameraManager = manager
        torchCameraId = id
        blinkRunnable = object : Runnable {
            override fun run() {
                setTorch(!torchOn)
                handler.postDelayed(this, BLINK_MS)
            }
        }.also { handler.post(it) }
    }

    private fun setTorch(on: Boolean) {
        val manager = cameraManager ?: return
        val id = torchCameraId ?: return
        // Fails while another app holds the camera; the vibration and sound carry on.
        torchOn = runCatching { manager.setTorchMode(id, on) }.isSuccess && on
    }
}
