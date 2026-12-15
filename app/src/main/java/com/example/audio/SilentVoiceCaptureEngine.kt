package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sqrt

private const val TAG = "SilentVoiceCapture"
private const val SAMPLE_RATE_HZ = 16_000
private const val FRAME_SAMPLES = 160 // 10ms @ 16kHz for instant-onset voice trigger ("बोलते ही सुन ले")
private const val PRE_ROLL_FRAMES = 70 // 700ms pre-roll so the very first syllable is captured in full
private const val WARMUP_FRAMES = 1 // 10ms mic startup transient skip
private const val INITIAL_NO_SPEECH_TIMEOUT_MS = 7_500L
private const val SHORT_UTTERANCE_SILENCE_STOP_MS = 920L
private const val MEDIUM_UTTERANCE_SILENCE_STOP_MS = 820L
private const val LONG_UTTERANCE_SILENCE_STOP_MS = 720L
private const val TAIL_SILENCE_CUSHION_MS = 220L
private const val MAX_UTTERANCE_MS = 30_000L
private const val MIN_SPEECH_DURATION_MS = 120L
private const val PRIMARY_TRANSCRIBE_TIMEOUT_MS = 5_500L
private const val FALLBACK_TRANSCRIBE_TIMEOUT_MS = 10_000L

/**
 * 100% silent voice capture & transcription engine using raw AudioRecord + Firebase AI Logic
 * (`gemini-3.5-flash-lite` with `gemini-4-hydrogen` failover).
 *
 * Unlike Android/Google's `SpeechRecognizer`, opening and closing `AudioRecord` NEVER plays
 * Google's start/stop "tuk" earcon sounds on any OEM device and requires zero DND permissions.
 */
object SilentVoiceCaptureEngine {

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionCounter = AtomicLong(0L)

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var activeOwnerTag: String = ""

    @Volatile
    private var manualStopFlag: AtomicBoolean? = null

    private val primarySttModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 160
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val fallbackSttModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 160
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val prewarmTriggered = AtomicBoolean(false)

    fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Warms up Firebase AI Logic STT client lazily in background so first-turn voice recognition
     * connects with minimal cold-start latency.
     */
    fun prewarmEngine(context: Context) {
        val ctx = context.applicationContext
        if (!isNetworkConnected(ctx)) return
        if (!prewarmTriggered.compareAndSet(false, true)) return
        engineScope.launch {
            runCatching {
                com.example.core.ensureFirebaseAndAppCheckInitialized(ctx)
                primarySttModel
            }
        }
    }

    /**
     * Starts completely silent microphone capture and transcribes spoken speech cleanly via Gemini.
     * Returns `true` if silent capture session started, `false` if prerequisites aren't met
     * (offline or missing mic permission).
     */
    @SuppressLint("MissingPermission")
    fun startCapture(
        context: Context,
        preferredLocaleTag: String,
        prewarmedSpeechDetected: Boolean = false,
        continuousWait: Boolean = false,
        ownerTag: String = "foreground",
        onReady: () -> Unit,
        onSpeechStarted: () -> Unit = {},
        onSpeechEnded: () -> Unit = {},
        onResult: (String) -> Unit,
        onNoSpeech: () -> Unit,
        onFallbackToSystemRecognizer: () -> Unit
    ): Boolean {
        val ctx = context.applicationContext
        if (!hasMicPermission(ctx) || !isNetworkConnected(ctx)) {
            return false
        }
        com.example.core.ensureFirebaseAndAppCheckInitialized(ctx)

        val sessionId = sessionCounter.incrementAndGet()
        activeJob?.cancel()
        activeOwnerTag = ownerTag
        val stopRequested = AtomicBoolean(false)
        manualStopFlag = stopRequested
        _isCapturing.value = true

        activeJob = engineScope.launch {
            var recorder: AudioRecord? = null
            var noiseSuppressor: NoiseSuppressor? = null
            var echoCanceler: AcousticEchoCanceler? = null
            try {
                recorder = createAudioRecordSafely()
                if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                    runCatching { recorder?.release() }
                    if (sessionCounter.get() == sessionId) {
                        _isCapturing.value = false
                        mainHandler.post {
                            if (sessionCounter.get() == sessionId) {
                                onFallbackToSystemRecognizer()
                            }
                        }
                    }
                    return@launch
                }

                if (NoiseSuppressor.isAvailable()) {
                    noiseSuppressor = runCatching {
                        NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true }
                    }.getOrNull()
                }
                if (AcousticEchoCanceler.isAvailable()) {
                    echoCanceler = runCatching {
                        AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true }
                    }.getOrNull()
                }

                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    runCatching { recorder.release() }
                    if (sessionCounter.get() == sessionId) {
                        _isCapturing.value = false
                        mainHandler.post {
                            if (sessionCounter.get() == sessionId) {
                                onFallbackToSystemRecognizer()
                            }
                        }
                    }
                    return@launch
                }

                mainHandler.post {
                    if (sessionCounter.get() == sessionId) onReady()
                }

                val frame = ShortArray(FRAME_SAMPLES)
                val preRoll = ArrayDeque<ByteArray>(PRE_ROLL_FRAMES + 2)
                val speechOut = ByteArrayOutputStream(SAMPLE_RATE_HZ * 2 * 4)

                var warmupCount = 0
                var calibratedFloor = false
                var noiseFloorRms = 140.0
                var speechDetected = prewarmedSpeechDetected
                var speechStartedNotified = false
                var hotFrameCount = 0
                var silentTrailingMs = 0L
                var speechActiveMs = 0L
                var lastVoiceActiveByteEnd = 0
                val startMs = System.currentTimeMillis()
                var speechTriggerMs = if (prewarmedSpeechDetected) startMs else 0L

                if (prewarmedSpeechDetected) {
                    speechStartedNotified = true
                    mainHandler.post {
                        if (sessionCounter.get() == sessionId) onSpeechStarted()
                    }
                }

                while (isActive && sessionCounter.get() == sessionId) {
                    val read = recorder.read(frame, 0, frame.size)
                    if (read <= 0) {
                        if (stopRequested.get()) break
                        continue
                    }

                    val now = System.currentTimeMillis()
                    if (!prewarmedSpeechDetected && warmupCount < WARMUP_FRAMES) {
                        warmupCount++
                        continue
                    }

                    val frameBytes = shortsToLittleEndianBytes(frame, read)
                    val rms = computeRms(frame, read)
                    if (!calibratedFloor) {
                        calibratedFloor = true
                        noiseFloorRms = rms.coerceIn(60.0, 650.0)
                    }
                    val frameMs = (read * 1000L) / SAMPLE_RATE_HZ
                    val (triggerThreshold, sustainThreshold) = computeAdaptiveThresholds(noiseFloorRms)

                    if (!speechDetected) {
                        if (preRoll.size >= PRE_ROLL_FRAMES) {
                            preRoll.removeFirst()
                        }
                        preRoll.addLast(frameBytes)

                        if (rms > triggerThreshold) {
                            hotFrameCount++
                            if (rms > triggerThreshold * 1.05 || hotFrameCount >= 2) {
                                speechDetected = true
                                speechTriggerMs = now
                                silentTrailingMs = 0L
                                while (preRoll.isNotEmpty()) {
                                    val chunk = preRoll.removeFirst()
                                    speechOut.write(chunk)
                                    speechActiveMs += frameMs
                                }
                                lastVoiceActiveByteEnd = speechOut.size()
                                if (!speechStartedNotified) {
                                    speechStartedNotified = true
                                    mainHandler.post {
                                        if (sessionCounter.get() == sessionId) onSpeechStarted()
                                    }
                                }
                            }
                        } else {
                            hotFrameCount = 0
                            noiseFloorRms = ((noiseFloorRms * 0.88) + (rms * 0.12)).coerceIn(55.0, 750.0)
                            val timedOut = !continuousWait && (now - startMs >= INITIAL_NO_SPEECH_TIMEOUT_MS)
                            if (stopRequested.get() || timedOut) {
                                break
                            }
                        }
                    } else {
                        speechOut.write(frameBytes)
                        speechActiveMs += frameMs
                        if (rms > sustainThreshold) {
                            silentTrailingMs = 0L
                            lastVoiceActiveByteEnd = speechOut.size()
                        } else {
                            silentTrailingMs += frameMs
                        }

                        if (stopRequested.get()) break
                        val trailingLimitMs = computeTrailingSilenceLimitMs(
                            speechActiveMs = speechActiveMs,
                            continuousWait = continuousWait
                        )
                        if (silentTrailingMs >= trailingLimitMs &&
                            speechActiveMs >= MIN_SPEECH_DURATION_MS
                        ) {
                            break
                        }
                        if (now - speechTriggerMs >= MAX_UTTERANCE_MS) {
                            break
                        }
                    }
                }

                runCatching { noiseSuppressor?.enabled = false }
                runCatching { noiseSuppressor?.release() }
                noiseSuppressor = null
                runCatching { echoCanceler?.enabled = false }
                runCatching { echoCanceler?.release() }
                echoCanceler = null
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                recorder = null

                if (sessionCounter.get() != sessionId) return@launch

                val rawPcmBytes = speechOut.toByteArray()
                val tailCushionBytes = ((SAMPLE_RATE_HZ * 2L * TAIL_SILENCE_CUSHION_MS) / 1000L).toInt()
                val pcmBytes = if (stopRequested.get()) {
                    rawPcmBytes
                } else {
                    trimTrailingSilenceTail(rawPcmBytes, lastVoiceActiveByteEnd, tailCushionBytes)
                }
                val minBytes = ((SAMPLE_RATE_HZ * 2L * MIN_SPEECH_DURATION_MS) / 1000L).toInt()
                if (!speechDetected || pcmBytes.size < minBytes) {
                    _isCapturing.value = false
                    mainHandler.post {
                        if (sessionCounter.get() == sessionId) onNoSpeech()
                    }
                    return@launch
                }

                mainHandler.post {
                    if (sessionCounter.get() == sessionId) onSpeechEnded()
                }

                val wavBytes = encodePcm16MonoToWav(pcmBytes, SAMPLE_RATE_HZ)
                val transcriptResult = transcribeAudioWithGemini(wavBytes, preferredLocaleTag)

                if (sessionCounter.get() != sessionId) return@launch
                _isCapturing.value = false

                transcriptResult.onSuccess { rawTranscript ->
                    val cleaned = cleanTranscriptOutput(rawTranscript)
                    mainHandler.post {
                        if (sessionCounter.get() == sessionId) {
                            if (cleaned.isNotBlank()) {
                                onResult(cleaned)
                            } else {
                                onNoSpeech()
                            }
                        }
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Silent audio transcription failed — falling back to system recognizer", err)
                    mainHandler.post {
                        if (sessionCounter.get() == sessionId) {
                            onFallbackToSystemRecognizer()
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Silent AudioRecord capture failed — falling back cleanly", e)
                if (sessionCounter.get() == sessionId) {
                    _isCapturing.value = false
                    mainHandler.post {
                        if (sessionCounter.get() == sessionId) {
                            onFallbackToSystemRecognizer()
                        }
                    }
                }
            } finally {
                runCatching { noiseSuppressor?.enabled = false }
                runCatching { noiseSuppressor?.release() }
                runCatching { echoCanceler?.enabled = false }
                runCatching { echoCanceler?.release() }
                runCatching {
                    recorder?.stop()
                    recorder?.release()
                }
                if (sessionCounter.get() == sessionId) {
                    _isCapturing.value = false
                }
            }
        }
        return true
    }

    /** Stops active capture cleanly and proceeds immediately to transcribe what was spoken. */
    fun stopAndTranscribe() {
        manualStopFlag?.set(true)
    }

    /** Aborts any active silent capture session (or only a specific [ownerTag] session if provided). */
    fun cancel(ownerTag: String? = null) {
        if (ownerTag != null && activeOwnerTag != ownerTag) {
            return
        }
        sessionCounter.incrementAndGet()
        activeOwnerTag = ""
        manualStopFlag = null
        activeJob?.cancel()
        activeJob = null
        _isCapturing.value = false
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecordSafely(): AudioRecord? {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (src in sources) {
            val candidate = runCatching {
                AudioRecord(
                    src,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            runCatching { candidate?.release() }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private fun createBargeInAudioRecordSafely(): AudioRecord? {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (src in sources) {
            val candidate = runCatching {
                AudioRecord(
                    src,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            runCatching { candidate?.release() }
        }
        return null
    }

    /**
     * Monitors the mic while ALI AI is speaking aloud, using `VOICE_COMMUNICATION` +
     * hardware `AcousticEchoCanceler` (when available) so speaker echo is suppressed while
     * deliberate user barge-in speech returns `true` immediately.
     */
    @SuppressLint("MissingPermission")
    suspend fun waitForSpeechBargeIn(
        context: Context,
        shouldContinue: () -> Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        if (!hasMicPermission(ctx) || !shouldContinue()) {
            return@withContext false
        }

        var recorder: AudioRecord? = null
        var aec: AcousticEchoCanceler? = null
        try {
            recorder = createBargeInAudioRecordSafely() ?: return@withContext false
            if (AcousticEchoCanceler.isAvailable()) {
                aec = runCatching {
                    AcousticEchoCanceler.create(recorder.audioSessionId)?.apply {
                        enabled = true
                    }
                }.getOrNull()
            }

            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                return@withContext false
            }

            val frame = ShortArray(FRAME_SAMPLES)
            var warmupFrames = 0
            var calibrationSamples = 0
            var calibrationPeak = 0.0
            var noiseFloorRms = 320.0
            var consecutiveHotFrames = 0

            while (isActive && shouldContinue()) {
                val read = recorder.read(frame, 0, frame.size)
                if (read <= 0) {
                    delay(30L)
                    continue
                }
                if (warmupFrames < 2) {
                    warmupFrames++
                    continue
                }
                val rms = computeRms(frame, read)
                if (calibrationSamples < 3) {
                    calibrationSamples++
                    if (rms > calibrationPeak) {
                        calibrationPeak = rms
                    }
                    noiseFloorRms = calibrationPeak.coerceIn(120.0, 2600.0)
                    continue
                }

                val (triggerThreshold, requiredFrames) = computeBargeInThresholds(noiseFloorRms)
                if (rms > triggerThreshold) {
                    consecutiveHotFrames++
                    if (consecutiveHotFrames >= requiredFrames ||
                        (rms > triggerThreshold * 1.45 && consecutiveHotFrames >= (requiredFrames - 1).coerceAtLeast(2))
                    ) {
                        return@withContext true
                    }
                } else {
                    consecutiveHotFrames = 0
                    noiseFloorRms = ((noiseFloorRms * 0.85) + (rms * 0.15)).coerceIn(120.0, 2600.0)
                }
            }
            false
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Barge-in voice monitor ended safely", e)
            false
        } finally {
            runCatching { aec?.enabled = false }
            runCatching { aec?.release() }
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
        }
    }

    private suspend fun transcribeAudioWithGemini(
        wavBytes: ByteArray,
        preferredLocaleTag: String
    ): Result<String> {
        val prompt = buildTranscriptionPrompt(preferredLocaleTag)
        val inputContent = content {
            inlineData(wavBytes, "audio/wav")
            text(prompt)
        }
        return try {
            val text = withTimeout(PRIMARY_TRANSCRIBE_TIMEOUT_MS) {
                val sb = StringBuilder()
                primarySttModel.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) sb.append(delta)
                }
                sb.toString()
            }
            Result.success(text)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary flash-lite STT timed out, retrying with fallback model")
            runFallbackTranscription(inputContent, e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientSttFailure(e)) {
                return Result.failure(e)
            }
            runFallbackTranscription(inputContent, e)
        }
    }

    private suspend fun runFallbackTranscription(
        inputContent: com.google.firebase.ai.type.Content,
        priorError: Throwable
    ): Result<String> {
        return try {
            val text = withTimeout(FALLBACK_TRANSCRIBE_TIMEOUT_MS) {
                val sb = StringBuilder()
                fallbackSttModel.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) sb.append(delta)
                }
                sb.toString()
            }
            Result.success(text)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(priorError)
        }
    }

    private fun isTransientSttFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            return "429" in msg || "503" in msg || "504" in msg ||
                "unavailable" in msg || "overloaded" in msg || "deadline" in msg
        }
        return false
    }

    internal fun buildTranscriptionPrompt(preferredLocaleTag: String): String {
        val lower = preferredLocaleTag.lowercase()
        val langHint = when {
            lower.startsWith("en") -> "English or Hinglish"
            lower.startsWith("ur") -> "Urdu (اردو script), Hindi, or English matching exactly what was spoken"
            lower.startsWith("bn") -> "Bengali (বাংলা script), Hindi, or English matching exactly what was spoken"
            else -> "Hindi (Devanagari script), Hinglish, Urdu, Bengali, or English matching exactly what was spoken"
        }
        return "Prioritize the main close speaker's voice over any faint background noise, TV, or ambient chatter. " +
            "Transcribe the complete spoken instruction or question accurately on the first pass in $langHint. " +
            "Return ONLY the exact spoken words without quotes, labels, timestamps, or commentary. " +
            "If there is only silence, breathing, or background noise with no intelligible speech, return an empty string."
    }

    internal fun cleanTranscriptOutput(raw: String): String {
        val trimmed = raw.trim().trim('"', '\'', '`')
        val lower = trimmed.lowercase()
        if (lower.isBlank() ||
            lower == "empty" ||
            lower == "\"\"" ||
            lower == "[silence]" ||
            lower == "(silence)" ||
            lower == "silence" ||
            lower == "[inaudible]" ||
            lower == "(inaudible)" ||
            lower == "[no speech]" ||
            lower == "(no speech)" ||
            lower == "..."
        ) {
            return ""
        }
        return trimmed
    }

    internal fun encodePcm16MonoToWav(pcmBytes: ByteArray, sampleRateHz: Int): ByteArray {
        val totalAudioLen = pcmBytes.size
        val totalDataLen = totalAudioLen + 36
        val byteRate = sampleRateHz * 2 // 16-bit mono
        val wav = ByteArray(44 + totalAudioLen)

        // RIFF header
        wav[0] = 'R'.code.toByte(); wav[1] = 'I'.code.toByte()
        wav[2] = 'F'.code.toByte(); wav[3] = 'F'.code.toByte()
        writeIntLE(wav, 4, totalDataLen)
        wav[8] = 'W'.code.toByte(); wav[9] = 'A'.code.toByte()
        wav[10] = 'V'.code.toByte(); wav[11] = 'E'.code.toByte()

        // fmt subchunk
        wav[12] = 'f'.code.toByte(); wav[13] = 'm'.code.toByte()
        wav[14] = 't'.code.toByte(); wav[15] = ' '.code.toByte()
        writeIntLE(wav, 16, 16) // PCM subchunk size
        writeShortLE(wav, 20, 1) // AudioFormat = 1 (PCM)
        writeShortLE(wav, 22, 1) // NumChannels = 1 (Mono)
        writeIntLE(wav, 24, sampleRateHz)
        writeIntLE(wav, 28, byteRate)
        writeShortLE(wav, 32, 2) // BlockAlign
        writeShortLE(wav, 34, 16) // BitsPerSample

        // data subchunk
        wav[36] = 'd'.code.toByte(); wav[37] = 'a'.code.toByte()
        wav[38] = 't'.code.toByte(); wav[39] = 'a'.code.toByte()
        writeIntLE(wav, 40, totalAudioLen)

        System.arraycopy(pcmBytes, 0, wav, 44, totalAudioLen)
        return wav
    }

    private fun shortsToLittleEndianBytes(samples: ShortArray, count: Int): ByteArray {
        val out = ByteArray(count * 2)
        for (i in 0 until count) {
            val s = samples[i].toInt()
            out[i * 2] = (s and 0xFF).toByte()
            out[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        return out
    }

    internal fun computeAdaptiveThresholds(noiseFloorRms: Double): Pair<Double, Double> {
        val trigger = maxOf(175.0, noiseFloorRms * 1.85)
        val sustain = maxOf(135.0, noiseFloorRms * 1.45)
        return trigger to sustain
    }

    internal fun computeTrailingSilenceLimitMs(
        speechActiveMs: Long,
        continuousWait: Boolean
    ): Long {
        val base = when {
            speechActiveMs < 1_400L -> SHORT_UTTERANCE_SILENCE_STOP_MS
            speechActiveMs < 4_200L -> MEDIUM_UTTERANCE_SILENCE_STOP_MS
            else -> LONG_UTTERANCE_SILENCE_STOP_MS
        }
        return if (continuousWait) base + 80L else base
    }

    internal fun trimTrailingSilenceTail(
        pcmBytes: ByteArray,
        lastActiveByteEnd: Int,
        tailCushionBytes: Int
    ): ByteArray {
        if (pcmBytes.isEmpty() || lastActiveByteEnd <= 0) return pcmBytes
        val safeEnd = (lastActiveByteEnd + tailCushionBytes)
            .coerceIn(minOf(pcmBytes.size, lastActiveByteEnd), pcmBytes.size)
        val evenEnd = safeEnd and 1.inv()
        return if (evenEnd in 2 until pcmBytes.size) pcmBytes.copyOfRange(0, evenEnd) else pcmBytes
    }

    internal fun computeBargeInThresholds(noiseFloorRms: Double): Pair<Double, Int> {
        val clampedFloor = noiseFloorRms.coerceAtLeast(0.0)
        val trigger = maxOf(880.0, clampedFloor * 2.55)
        return trigger to 4
    }

    private fun computeRms(samples: ShortArray, count: Int): Double {
        if (count <= 0) return 0.0
        var sumSq = 0.0
        for (i in 0 until count) {
            val v = samples[i].toDouble()
            sumSq += v * v
        }
        return sqrt(sumSq / count)
    }

    private fun writeIntLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value shr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
    }
}
