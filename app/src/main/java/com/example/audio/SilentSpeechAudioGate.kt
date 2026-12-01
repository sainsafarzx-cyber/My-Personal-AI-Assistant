package com.example.audio

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.util.Log

private const val TAG = "SilentSpeechAudioGate"

/**
 * Silences the annoying Android/Google SpeechRecognizer start & stop "tuk-tuk" earcons
 * by temporarily muting system/media chime streams strictly across the recognizer's
 * earcon emission windows, with strict epoch tracking, DND-permission checks, and a
 * guaranteed max-duration safety watchdog so device audio is never left muted.
 */
object SilentSpeechAudioGate {

    private const val READY_UNMUTE_DELAY_MS = 260L
    private const val SPEECH_STARTED_UNMUTE_DELAY_MS = 90L
    private const val STOP_BEEP_SUPPRESS_WINDOW_MS = 340L
    private const val HARD_WATCHDOG_TIMEOUT_MS = 1_500L

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()

    private var appContext: Context? = null
    private var muteActive = false
    private var muteEpoch = 0L

    private var didMuteMusic = false
    private var didMuteSystem = false
    private var didMuteNotification = false

    private val unmuteRunnable = Runnable {
        appContext?.let { restoreInternal(it) }
    }

    private val watchdogRunnable = Runnable {
        Log.w(TAG, "Safety watchdog restoring mic chime gate streams")
        appContext?.let { restoreInternal(it) }
    }

    /**
     * Call immediately BEFORE calling SpeechRecognizer.startListening(...) to swallow
     * the opening mic chime.
     */
    fun suppressMicStartBeep(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            muteEpoch += 1L
            mainHandler.removeCallbacks(unmuteRunnable)
            mainHandler.removeCallbacks(watchdogRunnable)
            muteStreamsIfNeeded(ctx)
            mainHandler.postDelayed(watchdogRunnable, HARD_WATCHDOG_TIMEOUT_MS)
        }
    }

    /**
     * Call from RecognitionListener.onReadyForSpeech(...) so the opening earcon finishes
     * muted and normal media/voice audio restores smoothly.
     */
    fun onRecognizerReady(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            if (!muteActive) return
            mainHandler.removeCallbacks(unmuteRunnable)
            mainHandler.postDelayed(unmuteRunnable, READY_UNMUTE_DELAY_MS)
        }
    }

    /**
     * Call from RecognitionListener.onBeginningOfSpeech(...) to ensure streams unmute promptly
     * once the user actually begins talking.
     */
    fun onRecognizerSpeechStarted(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            if (!muteActive) return
            mainHandler.removeCallbacks(unmuteRunnable)
            mainHandler.postDelayed(unmuteRunnable, SPEECH_STARTED_UNMUTE_DELAY_MS)
        }
    }

    /**
     * Call right when SpeechRecognizer hits onEndOfSpeech(), onError(), stopListening(), or cancel()
     * so the closing "tuk" chime is also silenced cleanly.
     */
    fun suppressMicStopBeep(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            muteEpoch += 1L
            mainHandler.removeCallbacks(unmuteRunnable)
            mainHandler.removeCallbacks(watchdogRunnable)
            muteStreamsIfNeeded(ctx)
            mainHandler.postDelayed(unmuteRunnable, STOP_BEEP_SUPPRESS_WINDOW_MS)
            mainHandler.postDelayed(watchdogRunnable, HARD_WATCHDOG_TIMEOUT_MS)
        }
    }

    /**
     * Must be called immediately before ALI AI speaks (neural or TTS) so any active
     * mic chime suppression never mutes ALI AI's own voice.
     */
    fun forceUnmuteBeforeSpeech(context: Context) {
        val ctx = context.applicationContext
        mainHandler.removeCallbacks(unmuteRunnable)
        mainHandler.removeCallbacks(watchdogRunnable)
        restoreInternal(ctx)
    }

    internal fun isCurrentlyMuting(): Boolean = synchronized(lock) { muteActive }

    internal fun currentEpoch(): Long = synchronized(lock) { muteEpoch }

    internal fun resetForTest() {
        mainHandler.removeCallbacks(unmuteRunnable)
        mainHandler.removeCallbacks(watchdogRunnable)
        synchronized(lock) {
            muteActive = false
            didMuteMusic = false
            didMuteSystem = false
            didMuteNotification = false
            muteEpoch = 0L
        }
    }

    private fun muteStreamsIfNeeded(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        muteActive = true

        if (!didMuteMusic && !isStreamAlreadyMuted(am, AudioManager.STREAM_MUSIC)) {
            if (adjustMute(am, AudioManager.STREAM_MUSIC, mute = true)) {
                didMuteMusic = true
            }
        }
        if (!didMuteSystem && !isStreamAlreadyMuted(am, AudioManager.STREAM_SYSTEM)) {
            if (adjustMute(am, AudioManager.STREAM_SYSTEM, mute = true)) {
                didMuteSystem = true
            }
        }
        if (!didMuteNotification && canSafelyTouchNotificationStream(context) &&
            !isStreamAlreadyMuted(am, AudioManager.STREAM_NOTIFICATION)
        ) {
            if (adjustMute(am, AudioManager.STREAM_NOTIFICATION, mute = true)) {
                didMuteNotification = true
            }
        }
    }

    private fun restoreInternal(context: Context) {
        synchronized(lock) {
            mainHandler.removeCallbacks(unmuteRunnable)
            mainHandler.removeCallbacks(watchdogRunnable)
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (am != null) {
                if (didMuteMusic) {
                    adjustMute(am, AudioManager.STREAM_MUSIC, mute = false)
                }
                if (didMuteSystem) {
                    adjustMute(am, AudioManager.STREAM_SYSTEM, mute = false)
                }
                if (didMuteNotification && canSafelyTouchNotificationStream(context)) {
                    adjustMute(am, AudioManager.STREAM_NOTIFICATION, mute = false)
                }
            }
            didMuteMusic = false
            didMuteSystem = false
            didMuteNotification = false
            muteActive = false
        }
    }

    private fun isStreamAlreadyMuted(am: AudioManager, stream: Int): Boolean =
        runCatching { am.isStreamMute(stream) || am.getStreamVolume(stream) == 0 }.getOrDefault(true)

    private fun adjustMute(am: AudioManager, stream: Int, mute: Boolean): Boolean =
        runCatching {
            val direction = if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
            am.adjustStreamVolume(stream, direction, 0)
            true
        }.getOrDefault(false)

    private fun canSafelyTouchNotificationStream(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)
    }
}
