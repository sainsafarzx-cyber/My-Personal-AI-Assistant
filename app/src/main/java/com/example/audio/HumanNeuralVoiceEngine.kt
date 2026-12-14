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
import com.example.core.VoiceGender
import com.example.data.AssistantLanguage
import com.example.media.LeonMusicEngine
import com.example.service.VoiceOrbState
import com.example.service.VoiceServiceBridge
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TAG = "HumanNeuralVoice"
private const val MODEL_TTS = "gemini-3.1-flash-tts-preview"
private const val DEFAULT_SAMPLE_RATE = 24_000
private const val SYNTHESIS_TIMEOUT_MS = 18_000L
private const val RETRY_TIMEOUT_MS = 16_000L
private const val MAX_CACHE_ENTRIES = 64
private const val MAX_NEURAL_TEXT_CHARS = 650

/**
 * Human-like neural voice engine backed by Firebase AI Logic Gemini TTS (`gemini-3.1-flash-tts-preview`).
 *
 * Supports 5 languages (Hindi, Hinglish, English, Urdu, Bengali) across 5 fresh studio voices
 * (Zephyr, Aoede, Leda, Kore, Puck) with pitch-preserving speed playback, exact frame-head drain
 * so words never clip, transient retry recovery, and clean fallback to offline Android TTS.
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

    private val prewarmStarted = AtomicBoolean(false)
    private val personaModels = ConcurrentHashMap<String, GenerativeModel>()

    private val audioCache = object : LinkedHashMap<String, DecodedAudio>(MAX_CACHE_ENTRIES + 2, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DecodedAudio>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _activeVoiceStatus = MutableStateFlow("Studio Neural Voice Ready")
    val activeVoiceStatus: StateFlow<String> = _activeVoiceStatus.asStateFlow()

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

    fun canSpeakImmediately(
        context: Context,
        cleanedText: String,
        language: AssistantLanguage,
        personaOverride: String? = null
    ): Boolean {
        val ctx = context.applicationContext
        val formattedText = formatForNaturalDelivery(cleanedText, language).take(MAX_NEURAL_TEXT_CHARS)
        if (formattedText.isEmpty()) return false
        val persona = personaOverride
            ?.takeIf { it in LeonRuntimePrefs.ALL_SUPPORTED_HUMAN_VOICE_PERSONAS }
            ?: LeonRuntimePrefs.getHumanVoicePersona(ctx)
        val cacheKey = buildCacheKey(persona, language.code, formattedText)
        val hasCached = synchronized(cacheLock) { audioCache.containsKey(cacheKey) }
        return hasCached || isNetworkConnected(ctx)
    }

    fun prewarmCommonPhrases(context: Context) {
        val ctx = context.applicationContext
        if (!LeonRuntimePrefs.isHumanNeuralVoiceEnabled(ctx) || !isNetworkConnected(ctx)) {
            return
        }
        if (!prewarmStarted.compareAndSet(false, true)) {
            return
        }
        prewarmCommonPhrasesForPersona(ctx, LeonRuntimePrefs.getHumanVoicePersona(ctx))
    }

    fun prewarmCommonPhrasesForPersona(context: Context, persona: String) {
        val ctx = context.applicationContext
        if (persona !in LeonRuntimePrefs.ALL_SUPPORTED_HUMAN_VOICE_PERSONAS) return
        if (!LeonRuntimePrefs.isHumanNeuralVoiceEnabled(ctx) || !isNetworkConnected(ctx)) {
            return
        }
        val commonCues = listOf(
            AssistantLanguage.HINDI to "जी, बताइए।",
            AssistantLanguage.ENGLISH to "How can I help you today?"
        )
        engineScope.launch {
            runCatching {
                com.example.core.ensureFirebaseAndAppCheckInitialized(ctx)
                for ((lang, cue) in commonCues) {
                    val formatted = formatForNaturalDelivery(cue, lang)
                    val cacheKey = buildCacheKey(persona, lang.code, formatted)
                    val alreadyCached = synchronized(cacheLock) { audioCache.containsKey(cacheKey) }
                    if (!alreadyCached && isNetworkConnected(ctx)) {
                        val decoded = runCatching {
                            synthesizeFromFirebaseAi(formatted, persona, SYNTHESIS_TIMEOUT_MS)
                        }.getOrNull()
                        if (decoded != null && decoded.pcmBytes.isNotEmpty()) {
                            synchronized(cacheLock) {
                                audioCache[cacheKey] = decoded
                            }
                        }
                    }
                }
            }
        }
    }

    fun speak(
        context: Context,
        cleanedText: String,
        language: AssistantLanguage,
        speed: Float,
        personaOverride: String? = null,
        onPlaybackStarted: () -> Unit = {},
        onFinished: () -> Unit,
        onFallbackToLocalTts: () -> Unit
    ): Boolean {
        val ctx = context.applicationContext
        appContext = ctx
        val formattedText = formatForNaturalDelivery(cleanedText, language).take(MAX_NEURAL_TEXT_CHARS)
        if (formattedText.isEmpty()) return false

        val persona = personaOverride
            ?.takeIf { it in LeonRuntimePrefs.ALL_SUPPORTED_HUMAN_VOICE_PERSONAS }
            ?: LeonRuntimePrefs.getHumanVoicePersona(ctx)
        val voiceGender: VoiceGender = LeonRuntimePrefs.voiceGenderForPersona(persona)
        val cacheKey = buildCacheKey(persona, language.code, formattedText)
        val cached = synchronized(cacheLock) { audioCache[cacheKey] }

        if (cached == null && !isNetworkConnected(ctx)) {
            _activeVoiceStatus.value = "Offline ${voiceGender.label} (${language.label})"
            return false
        }

        val sessionId = sessionCounter.incrementAndGet()
        cancelPlaybackOnly()

        _isSpeaking.value = true
        _activeVoiceStatus.value = "Preparing $persona (${voiceGender.label}) • ${language.label}..."
        mainHandler.post {
            LeonMusicEngine.setTtsSpeaking(true)
            VoiceServiceBridge.setOrbState(VoiceOrbState.SPEAKING)
        }

        activeJob = engineScope.launch {
            var completedNormally = false
            try {
                com.example.core.ensureFirebaseAndAppCheckInitialized(ctx)
                val audio = cached ?: synthesizeWithRetry(formattedText, persona)?.also { synthesized ->
                    synchronized(cacheLock) {
                        audioCache[cacheKey] = synthesized
                    }
                }

                if (audio == null || audio.pcmBytes.isEmpty()) {
                    if (sessionCounter.get() == sessionId) {
                        _isSpeaking.value = false
                        _activeVoiceStatus.value = "Fallback Offline ${voiceGender.label} (${language.label})"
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
                _activeVoiceStatus.value = "Neural HD • $persona (${voiceGender.label}) • ${language.label}"
                playPcmAudioTrack(
                    context = ctx,
                    audio = audio,
                    speed = speed,
                    sessionId = sessionId,
                    onPlaybackStarted = onPlaybackStarted
                )
                completedNormally = true
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Neural voice synthesis/playback failed (${e.message}) — falling back cleanly", e)
                if (sessionCounter.get() == sessionId) {
                    _isSpeaking.value = false
                    _activeVoiceStatus.value = "Fallback Voice (${language.label})"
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

    private suspend fun synthesizeWithRetry(
        spokenText: String,
        persona: String
    ): DecodedAudio? {
        return try {
            synthesizeFromFirebaseAi(spokenText, persona, SYNTHESIS_TIMEOUT_MS)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Neural TTS timed out, retrying once ($persona)")
            synthesizeFromFirebaseAi(spokenText, persona, RETRY_TIMEOUT_MS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientSynthesisError(e)) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Transient Neural TTS error (${e.message}), retrying once")
            synthesizeFromFirebaseAi(spokenText, persona, RETRY_TIMEOUT_MS)
        }
    }

    private fun isTransientSynthesisError(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) {
                return false
            }
            return "429" in msg || "503" in msg || "504" in msg ||
                "unavailable" in msg || "overloaded" in msg || "deadline" in msg
        }
        return false
    }

    @OptIn(PublicPreviewAPI::class)
    private fun getOrCreateTtsModel(persona: String): GenerativeModel =
        personaModels.getOrPut(persona) {
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = MODEL_TTS,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(voice = Voice(persona))
                }
            )
        }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeFromFirebaseAi(
        spokenText: String,
        persona: String,
        timeoutMs: Long
    ): DecodedAudio? = withTimeout(timeoutMs) {
        val model = getOrCreateTtsModel(persona)
        val response = model.generateContent(content { text(spokenText) })
        val audioParts = response.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.filterIsInstance<InlineDataPart>()
            ?.filter { it.inlineData.isNotEmpty() }
            .orEmpty()
        if (audioParts.isEmpty()) return@withTimeout null

        if (audioParts.size == 1) {
            return@withTimeout decodeAudioPayload(audioParts[0].inlineData, audioParts[0].mimeType)
        }

        val combinedPcm = ByteArrayOutputStream()
        var detectedRate = DEFAULT_SAMPLE_RATE
        for ((index, part) in audioParts.withIndex()) {
            val decoded = decodeAudioPayload(part.inlineData, part.mimeType)
            if (index == 0) {
                detectedRate = decoded.sampleRateHz
            }
            combinedPcm.write(decoded.pcmBytes)
        }
        DecodedAudio(pcmBytes = combinedPcm.toByteArray(), sampleRateHz = detectedRate)
    }

    private suspend fun playPcmAudioTrack(
        context: Context,
        audio: DecodedAudio,
        speed: Float,
        sessionId: Long,
        onPlaybackStarted: () -> Unit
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
            .setBufferSizeInBytes(minBuf * 4)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track.release() }
            throw IllegalStateException("AudioTrack failed to initialize (state=${track.state})")
        }

        activeTrack = track
        try {
            val effectiveRate = speed.coerceIn(0.75f, 1.45f)
            if (abs(effectiveRate - 1.0f) > 0.05f) {
                // Preserve natural vocal pitch instead of shifting sample frequency (which sounds robotic!)
                runCatching {
                    val params = track.playbackParams.apply {
                        setSpeed(effectiveRate)
                        setPitch(1.0f)
                    }
                    track.playbackParams = params
                }
            }
            track.play()
            mainHandler.post {
                if (sessionCounter.get() == sessionId) {
                    onPlaybackStarted()
                }
            }

            val data = applySmoothFadeEnvelope(audio.pcmBytes, sampleRate)
            val totalFrames = data.size / 2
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

            // Wait accurately until every frame finishes playing so the last word is never clipped
            if (sessionCounter.get() == sessionId && totalFrames > 0) {
                val expectedDurationMs = ((totalFrames * 1000L) / (sampleRate * effectiveRate)).toLong()
                val maxWaitDeadline = System.currentTimeMillis() + minOf(expectedDurationMs + 500L, 45_000L)
                var prevHead = -1
                var stagnantTicks = 0
                while (sessionCounter.get() == sessionId &&
                    System.currentTimeMillis() < maxWaitDeadline
                ) {
                    val head = runCatching { track.playbackHeadPosition }.getOrDefault(totalFrames)
                    if (head >= totalFrames - 64) break
                    if (head == prevHead) {
                        stagnantTicks++
                        if (stagnantTicks >= 8) break
                    } else {
                        stagnantTicks = 0
                    }
                    prevHead = head
                    delay(25L)
                }
                runCatching { track.stop() }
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

    internal fun formatForNaturalDelivery(text: String, language: AssistantLanguage): String {
        val urlPlaceholders = mutableListOf<String>()
        val withoutUrls = Regex("https?://\\S+").replace(text) { match ->
            val idx = urlPlaceholders.size
            urlPlaceholders.add(match.value)
            " URLTOKEN${idx}END "
        }
        var clean = withoutUrls
            .replace("—", ", ")
            .replace("•", ", ")
            .replace("۔", ". ")
            .replace("،", ", ")
            .replace(Regex("(?<=[\\p{L}\\p{M}])/(?=[\\p{L}\\p{M}])"), ", ")
            .replace(Regex("[*_`#~|]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        urlPlaceholders.forEachIndexed { idx, url ->
            clean = clean.replace("URLTOKEN${idx}END", url)
        }
        return if (language == AssistantLanguage.URDU || language == AssistantLanguage.BENGALI) {
            clean
        } else {
            clean
        }
    }

    internal fun buildCacheKey(persona: String, text: String): String =
        buildCacheKey(persona, "default", text)

    internal fun buildCacheKey(persona: String, languageCode: String, text: String): String =
        "${persona.lowercase(Locale.US)}|${languageCode.lowercase(Locale.US)}|${text.trim()}"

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
        val fadeSamples = minOf((sampleRate / 120).coerceAtLeast(24), totalSamples / 4)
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
