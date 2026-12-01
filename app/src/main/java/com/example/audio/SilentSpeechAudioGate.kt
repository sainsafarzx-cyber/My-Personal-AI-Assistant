package com.example.audio

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.util.Log

private const val TAG = "SilentSpeechAudioGate"

/**
 * Keeps Android/Google SpeechRecognizer completely silent (zero start/tick/stop "tuk-tuk" earcons)
 * across the entire active recognition window, then cleanly restores device audio streams once
 * recognition completes or right before ALI AI speaks.
 *
 * Includes:
 * - Full-session muting from startListening() through 480ms past onEndOfSpeech()/onError()/stop().
 * - Dual-layer mute (ADJUST_MUTE with safe setStreamVolume fallback if OEM ignores ADJUST_MUTE).
 * - DND-permission check before touching STREAM_NOTIFICATION.
 * - Guaranteed max-duration safety watchdogs + immediate forceUnmuteBeforeSpeech().
 */
object SilentSpeechAudioGate {

    private const val STOP_BEEP_SUPPRESS_WINDOW_MS = 480L
    private const val LISTENING_WATCHDOG_TIMEOUT_MS = 15_000L
    private const val STOP_WATCHDOG_TIMEOUT_MS = 1_800L

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()

    private var appContext: Context? = null
    private var muteActive = false
    private var listeningSessionActive = false
    private var muteEpoch = 0L

    private var didMuteMusic = false
    private var didMuteSystem = false
    private var didMuteNotification = false

    private var savedMusicVolume: Int? = null
    private var savedSystemVolume: Int? = null
    private var savedNotificationVolume: Int? = null

    private val unmuteRunnable = Runnable {
        appContext?.let { restoreInternal(it) }
    }

    private val watchdogRunnable = Runnable {
        Log.w(TAG, "Safety watchdog restoring mic chime gate streams")
        appContext?.let { restoreInternal(it) }
    }

    /**
     * Call immediately BEFORE calling SpeechRecognizer.startListening(...) so opening chimes
     * and any in-session recognition ticks are silenced across the entire listening turn.
     */
    fun suppressMicStartBeep(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            muteEpoch += 1L
            listeningSessionActive = true
            mainHandler.removeCallbacks(unmuteRunnable)
            mainHandler.removeCallbacks(watchdogRunnable)
            muteStreamsIfNeeded(ctx)
            mainHandler.postDelayed(watchdogRunnable, LISTENING_WATCHDOG_TIMEOUT_MS)
        }
    }

    /**
     * Keep streams silently gated while SpeechRecognizer is ready and listening; refreshes
     * the listening watchdog without prematurely unmuting during the Google earcon window.
     */
    fun onRecognizerReady(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            if (!muteActive || !listeningSessionActive) return
            mainHandler.removeCallbacks(unmuteRunnable)
            mainHandler.removeCallbacks(watchdogRunnable)
            mainHandler.postDelayed(watchdogRunnable, LISTENING_WATCHDOG_TIMEOUT_MS)
        }
    }

    /**
     * Keep streams silently gated while the user is speaking so no tick/chime ever leaks
     * into the listening experience.
     */
    fun onRecognizerSpeechStarted(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            if (!muteActive || !listeningSessionActive) return
            mainHandler.removeCallbacks(unmuteRunnable)
            mainHandler.removeCallbacks(watchdogRunnable)
            mainHandler.postDelayed(watchdogRunnable, LISTENING_WATCHDOG_TIMEOUT_MS)
        }
    }

    /**
     * Call when SpeechRecognizer hits onEndOfSpeech(), onError(), onResults(), stopListening(),
     * or cancel() so closing "tuk" chimes are swallowed for 480ms before restoring audio cleanly.
     */
    fun suppressMicStopBeep(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            muteEpoch += 1L
            listeningSessionActive = false
            mainHandler.removeCallbacks(unmuteRunnable)
            mainHandler.removeCallbacks(watchdogRunnable)
            muteStreamsIfNeeded(ctx)
            mainHandler.postDelayed(unmuteRunnable, STOP_BEEP_SUPPRESS_WINDOW_MS)
            mainHandler.postDelayed(watchdogRunnable, STOP_WATCHDOG_TIMEOUT_MS)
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
            listeningSessionActive = false
            didMuteMusic = false
            didMuteSystem = false
            didMuteNotification = false
            savedMusicVolume = null
            savedSystemVolume = null
            savedNotificationVolume = null
            muteEpoch = 0L
        }
    }

    private fun muteStreamsIfNeeded(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        muteActive = true

        if (!didMuteMusic && !isStreamAlreadyMuted(am, AudioManager.STREAM_MUSIC)) {
            val prevVol = runCatching { am.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrNull()
            if (muteStreamSafely(am, AudioManager.STREAM_MUSIC)) {
                didMuteMusic = true
                if (prevVol != null && prevVol > 0 && !isStreamAlreadyMuted(am, AudioManager.STREAM_MUSIC)) {
                    if (setVolumeSafely(am, AudioManager.STREAM_MUSIC, 0)) {
                        savedMusicVolume = prevVol
                    }
                }
            }
        }
        if (!didMuteSystem && !isStreamAlreadyMuted(am, AudioManager.STREAM_SYSTEM)) {
            val prevVol = runCatching { am.getStreamVolume(AudioManager.STREAM_SYSTEM) }.getOrNull()
            if (muteStreamSafely(am, AudioManager.STREAM_SYSTEM)) {
                didMuteSystem = true
                if (prevVol != null && prevVol > 0 &&
                    canSafelyTouchNotificationStream(context) &&
                    !isStreamAlreadyMuted(am, AudioManager.STREAM_SYSTEM)
                ) {
                    if (setVolumeSafely(am, AudioManager.STREAM_SYSTEM, 0)) {
                        savedSystemVolume = prevVol
                    }
                }
            }
        }
        if (!didMuteNotification && canSafelyTouchNotificationStream(context) &&
            !isStreamAlreadyMuted(am, AudioManager.STREAM_NOTIFICATION)
        ) {
            val prevVol = runCatching { am.getStreamVolume(AudioManager.STREAM_NOTIFICATION) }.getOrNull()
            if (muteStreamSafely(am, AudioManager.STREAM_NOTIFICATION)) {
                didMuteNotification = true
                if (prevVol != null && prevVol > 0 && !isStreamAlreadyMuted(am, AudioManager.STREAM_NOTIFICATION)) {
                    if (setVolumeSafely(am, AudioManager.STREAM_NOTIFICATION, 0)) {
                        savedNotificationVolume = prevVol
                    }
                }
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
                    unmuteStreamSafely(am, AudioManager.STREAM_MUSIC)
                    savedMusicVolume?.let { setVolumeSafely(am, AudioManager.STREAM_MUSIC, it) }
                }
                if (didMuteSystem) {
                    unmuteStreamSafely(am, AudioManager.STREAM_SYSTEM)
                    if (canSafelyTouchNotificationStream(context)) {
                        savedSystemVolume?.let { setVolumeSafely(am, AudioManager.STREAM_SYSTEM, it) }
                    }
                }
                if (didMuteNotification && canSafelyTouchNotificationStream(context)) {
                    unmuteStreamSafely(am, AudioManager.STREAM_NOTIFICATION)
                    savedNotificationVolume?.let { setVolumeSafely(am, AudioManager.STREAM_NOTIFICATION, it) }
                }
            }
            didMuteMusic = false
            didMuteSystem = false
            didMuteNotification = false
            savedMusicVolume = null
            savedSystemVolume = null
            savedNotificationVolume = null
            listeningSessionActive = false
            muteActive = false
        }
    }

    private fun isStreamAlreadyMuted(am: AudioManager, stream: Int): Boolean =
        runCatching { am.isStreamMute(stream) || am.getStreamVolume(stream) == 0 }.getOrDefault(true)

    private fun muteStreamSafely(am: AudioManager, stream: Int): Boolean =
        runCatching {
            am.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, 0)
            true
        }.getOrDefault(false)

    private fun unmuteStreamSafely(am: AudioManager, stream: Int): Boolean =
        runCatching {
            am.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, 0)
            true
        }.getOrDefault(false)

    private fun setVolumeSafely(am: AudioManager, stream: Int, volume: Int): Boolean =
        runCatching {
            am.setStreamVolume(stream, volume, 0)
            true
        }.getOrDefault(false)

    private fun canSafelyTouchNotificationStream(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)
    }
}
