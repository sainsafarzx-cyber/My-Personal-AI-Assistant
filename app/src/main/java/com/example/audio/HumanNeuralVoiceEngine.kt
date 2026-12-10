package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.core.LeonRuntimePrefs
import com.example.data.AssistantLanguage
import com.example.media.LeonMusicEngine
import com.example.service.VoiceOrbState
import com.example.service.VoiceServiceBridge
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

private const val TAG = "HumanNeuralVoice"
private const val MODEL_TTS = "gemini-3.1-flash-tts-preview"
private const val DEFAULT_SAMPLE_RATE = 24_000
private const val SYNTHESIS_TIMEOUT_MS = 11_000L
private const val MAX_CACHE_ENTRIES = 12
private const val MAX_NEURAL_TEXT_CHARS = 480

/**
 * Human-like neural voice engine backed by Firebase AI Logic Gemini TTS (`gemini-3.1-flash-tts-preview`).
 *
 * Delivers warm, lifelike conversational Hindi/Hinglish/English speech streamed straight to AudioTrack
 * using AudioAttributes.USAGE_MEDIA + CONTENT_TYPE_SPEECH, with an in-memory LRU cache for zero-delay
 * wake greetings and seamless fallback to offline female Android TTS whenever offline or timed out.
 */
object HumanNeuralVoiceEngine {

    internal data class DecodedAudio(
        val pcmBytes: ByteArray,
        val sampleRateHz: Int
    )

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionCounter = AtomicLong(0L)
    private val cacheLock = Any()

    private val audioCache = object : LinkedHashMap<String, DecodedAudio>(MAX_CACHE_ENTRIES + 2, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DecodedAudio>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    private var focusRequest: AudioFocusRequest? = null
    private var appContext: Context? = null

    fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun speak(
        context: Context,
        cleanedText: String,
        language: AssistantLanguage,
        speed: Float,
        onPlaybackStarted: () -> Unit = {},
        onFinished: () -> Unit,
        onFallbackToLocalTts: () -> Unit
    ): Boolean {
        val ctx = context.applicationContext
        appContext = ctx
        val trimmed = cleanedText.trim().take(MAX_NEURAL_TEXT_CHARS)
        if (trimmed.isEmpty()) return false

        val persona = LeonRuntimePrefs.getHumanVoicePersona(ctx)
        val cacheKey = buildCacheKey(persona, trimmed)
        val cached = synchronized(cacheLock) { audioCache[cacheKey] }

        if (cached == null && !isNetworkConnected(ctx)) {
            return false
        }

        val sessionId = sessionCounter.incrementAndGet()
        cancelPlaybackOnly()

        _isSpeaking.value = true
        mainHandler.post {
            LeonMusicEngine.setTtsSpeaking(true)
            VoiceServiceBridge.setOrbState(VoiceOrbState.SPEAKING)
        }

        activeJob = engineScope.launch {
            var completedNormally = false
            try {
                val audio = cached ?: synthesizeFromFirebaseAi(trimmed, persona)?.also { synthesized ->
                    synchronized(cacheLock) {
                        audioCache[cacheKey] = synthesized
                    }
                }

                if (audio == null || audio.pcmBytes.isEmpty()) {
                    if (sessionCounter.get() == sessionId) {
                        _isSpeaking.value = false
                        mainHandler.post {
                            if (sessionCounter.get() == sessionId) {
                                finishAudioSessionUiOnly(ctx)
                                onFallbackToLocalTts()
                            }
                        }
                    }
                    return@launch
                }

                if (sessionCounter.get() != sessionId) return@launch
                mainHandler.post {
                    if (sessionCounter.get() == sessionId) {
                        onPlaybackStarted()
                    }
                }
                playPcmAudioTrack(ctx, audio, speed, sessionId)
                completedNormally = true
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Neural voice synthesis/playback failed — falling back cleanly", e)
                if (sessionCounter.get() == sessionId) {
                    _isSpeaking.value = false
                    mainHandler.post {
                        if (sessionCounter.get() == sessionId) {
                            finishAudioSessionUiOnly(ctx)
                            onFallbackToLocalTts()
                        }
                    }
                }
            } finally {
                if (completedNormally && sessionCounter.get() == sessionId) {
                    _isSpeaking.value = false
                    mainHandler.post {
                        if (sessionCounter.get() == sessionId) {
                            finishAudioSessionUiOnly(ctx)
                            onFinished()
                        }
                    }
                }
            }
        }
        return true
    }

    fun stop() {
        sessionCounter.incrementAndGet()
        cancelPlaybackOnly()
        _isSpeaking.value = false
        appContext?.let { ctx ->
            mainHandler.post { finishAudioSessionUiOnly(ctx) }
        }
    }

    private fun cancelPlaybackOnly() {
        activeJob?.cancel()
        activeJob = null
        val track = activeTrack
        activeTrack = null
        if (track != null) {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
                track.flush()
                track.release()
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeFromFirebaseAi(
        spokenText: String,
        persona: String
    ): DecodedAudio? = withTimeout(SYNTHESIS_TIMEOUT_MS) {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL_TTS,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice(persona))
            }
        )
        val response = model.generateContent(content { text(spokenText) })
        val audioPart = response.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.filterIsInstance<InlineDataPart>()
            ?.firstOrNull { it.inlineData.isNotEmpty() }
            ?: return@withTimeout null

        decodeAudioPayload(audioPart.inlineData, audioPart.mimeType)
    }

    private suspend fun playPcmAudioTrack(
        context: Context,
        audio: DecodedAudio,
        speed: Float,
        sessionId: Long
    ) = withContext(Dispatchers.IO) {
        val sampleRate = audio.sampleRateHz.coerceIn(8_000, 48_000)
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        withContext(Dispatchers.Main) {
            SilentSpeechAudioGate.forceUnmuteBeforeSpeech(context)
            requestSpeechFocus(context)
        }

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 3)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        activeTrack = track
        try {
            val effectiveRate = speed.coerceIn(0.75f, 1.45f)
            if (kotlin.math.abs(effectiveRate - 1.0f) > 0.08f) {
                runCatching {
                    track.playbackRate = (sampleRate * effectiveRate).roundToInt()
                        .coerceIn(sampleRate / 2, sampleRate * 2)
                }
            }
            track.play()

            val data = applySmoothFadeEnvelope(audio.pcmBytes, sampleRate)
            var offset = 0
            val chunkSize = 4096
            while (offset < data.size && sessionCounter.get() == sessionId) {
                currentCoroutineContext().ensureActive()
                val toWrite = minOf(chunkSize, data.size - offset)
                val written = track.write(data, offset, toWrite)
                if (written < 0) {
                    throw IllegalStateException("AudioTrack write failed: $written")
                }
                offset += written
            }

            // Let trailing buffer finish draining smoothly without abrupt word cutoff
            if (sessionCounter.get() == sessionId) {
                runCatching {
                    track.stop()
                    val tailBytes = minOf(data.size, minBuf)
                    val drainMs = ((tailBytes * 1000L) / (sampleRate * 2L)).coerceIn(80L, 420L)
                    Thread.sleep(drainMs)
                }
            }
        } finally {
            if (activeTrack === track) {
                activeTrack = null
            }
            runCatching { track.release() }
        }
    }

    private fun finishAudioSessionUiOnly(context: Context) {
        LeonMusicEngine.setTtsSpeaking(false)
        if (VoiceServiceBridge.orbState.value == VoiceOrbState.SPEAKING) {
            VoiceServiceBridge.setOrbState(
                when {
                    VoiceServiceBridge.alwaysReadyRunning.value -> VoiceOrbState.WAKE_LISTENING
                    VoiceServiceBridge.continuousConversationActive.value -> VoiceOrbState.ACTIVE_LISTENING
                    else -> VoiceOrbState.IDLE
                }
            )
        }
        abandonSpeechFocus(context)
    }

    private fun requestSpeechFocus(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                focusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        }
    }

    private fun abandonSpeechFocus(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
                focusRequest = null
            }
        }
    }

    internal fun buildCacheKey(persona: String, text: String): String =
        "${persona.lowercase(Locale.US)}|${text.trim()}"

    internal fun parseSampleRateFromMimeType(mimeType: String?): Int {
        if (mimeType.isNullOrBlank()) return DEFAULT_SAMPLE_RATE
        val match = Regex("rate\\s*=\\s*(\\d+)", RegexOption.IGNORE_CASE).find(mimeType)
        val parsed = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: DEFAULT_SAMPLE_RATE
        return parsed.coerceIn(8_000, 48_000)
    }

    internal fun decodeAudioPayload(rawBytes: ByteArray, mimeType: String?): DecodedAudio {
        if (rawBytes.size > 44 &&
            rawBytes[0] == 'R'.code.toByte() &&
            rawBytes[1] == 'I'.code.toByte() &&
            rawBytes[2] == 'F'.code.toByte() &&
            rawBytes[3] == 'F'.code.toByte()
        ) {
            val wavSampleRate = readLittleEndianInt(rawBytes, 24)
                .takeIf { it in 8_000..48_000 }
                ?: parseSampleRateFromMimeType(mimeType)
            val dataStart = findWavDataOffset(rawBytes)
            val pcm = rawBytes.copyOfRange(dataStart, rawBytes.size)
            return DecodedAudio(pcmBytes = pcm, sampleRateHz = wavSampleRate)
        }
        return DecodedAudio(
            pcmBytes = rawBytes,
            sampleRateHz = parseSampleRateFromMimeType(mimeType)
        )
    }

    private fun findWavDataOffset(wav: ByteArray): Int {
        var pos = 12
        while (pos + 8 <= wav.size) {
            val id = String(wav, pos, 4, Charsets.US_ASCII)
            val chunkSize = readLittleEndianInt(wav, pos + 4).coerceAtLeast(0)
            if (id == "data") {
                return (pos + 8).coerceAtMost(wav.size)
            }
            pos += 8 + chunkSize + (chunkSize and 1)
        }
        return 44.coerceAtMost(wav.size)
    }

    private fun applySmoothFadeEnvelope(rawPcm: ByteArray, sampleRate: Int): ByteArray {
        if (rawPcm.size < 64) return rawPcm
        val out = rawPcm.copyOf()
        val totalSamples = out.size / 2
        val fadeSamples = minOf((sampleRate / 100).coerceAtLeast(32), totalSamples / 4)
        for (i in 0 until fadeSamples) {
            val gain = i.toFloat() / fadeSamples.toFloat()
            scaleSample(out, i * 2, gain)
            val tailIdx = (totalSamples - 1 - i) * 2
            scaleSample(out, tailIdx, gain)
        }
        return out
    }

    private fun scaleSample(pcm: ByteArray, byteOffset: Int, gain: Float) {
        if (byteOffset + 1 >= pcm.size) return
        val lo = pcm[byteOffset].toInt() and 0xFF
        val hi = pcm[byteOffset + 1].toInt()
        val sample = (hi shl 8) or lo
        val scaled = (sample * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
        pcm[byteOffset] = (scaled and 0xFF).toByte()
        pcm[byteOffset + 1] = ((scaled shr 8) and 0xFF).toByte()
    }

    private fun readLittleEndianInt(bytes: ByteArray, offset: Int): Int {
        if (offset + 3 >= bytes.size) return 0
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }
}
