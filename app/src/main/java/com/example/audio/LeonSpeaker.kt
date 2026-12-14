package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.core.LeonRuntimePrefs
import com.example.core.VoiceGender
import com.example.data.AssistantLanguage
import com.example.media.LeonMusicEngine
import com.example.service.VoiceOrbState
import com.example.service.VoiceServiceBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "LeonSpeaker"
private const val UTTERANCE_WATCHDOG_MIN_MS = 8_000L
private const val UTTERANCE_WATCHDOG_MAX_MS = 45_000L

/**
 * Eagerly initialized, non-blocking foreground Text-to-Speech engine for LEON AI.
 *
 * Guarantees audible speech on real Android devices and emulators by:
 * 1. Routing via USAGE_MEDIA + CONTENT_TYPE_SPEECH + STREAM_MUSIC + full utterance volume 1.0f
 *    (avoids silent USAGE_ASSISTANT routing bugs on emulators/OEMs).
 * 2. Preferring locally installed voices and cascading cleanly hi-IN -> hi -> en-IN -> en-US -> default.
 * 3. Retrying automatically in phonetic Hinglish via English TTS if Hindi synthesis fails on onError().
 * 4. Syncing VoiceServiceBridge orb state and invoking an idle callback ONLY after speech finishes
 *    so Always-Ready SpeechRecognizer never cuts off LEON mid-sentence.
 */
object LeonSpeaker : TextToSpeech.OnInitListener {

    private data class QueuedSpeech(
        val text: String,
        val language: AssistantLanguage,
        val speed: Float,
        val queueMode: Int,
        val voiceGender: VoiceGender = VoiceGender.FEMALE
    )

    internal data class VoiceDescriptor(
        val name: String,
        val locale: Locale,
        val isNetworkRequired: Boolean,
        val quality: Int = Voice.QUALITY_NORMAL,
        val latency: Int = Voice.LATENCY_NORMAL,
        val features: Set<String> = emptySet()
    )

    internal data class VoiceSelectionResult(
        val locale: Locale,
        val confirmedFemaleVoice: Boolean,
        val voiceName: String = "",
        val confirmedMaleVoice: Boolean = false
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _ttsReady = MutableStateFlow(false)
    val ttsReady: StateFlow<Boolean> = _ttsReady.asStateFlow()

    private val _activeLocaleTag = MutableStateFlow("initializing")
    val activeLocaleTag: StateFlow<String> = _activeLocaleTag.asStateFlow()

    private val _activeVoiceName = MutableStateFlow("")
    val activeVoiceName: StateFlow<String> = _activeVoiceName.asStateFlow()

    private var appContext: Context? = null
    private var tts: TextToSpeech? = null
    private var isInitializing = false
    private val pendingQueue = ArrayDeque<QueuedSpeech>()
    private var focusRequest: AudioFocusRequest? = null
    private var onSpeechIdleListener: (() -> Unit)? = null

    private var lastAttemptedRawText: String = ""
    private var lastAttemptedSpeed: Float = 1.0f
    private var lastAttemptedWasPhoneticFallback: Boolean = false

    private val watchdogRunnable = Runnable {
        Log.w(TAG, "LeonSpeaker utterance watchdog reset")
        finishSpeakingCleanup(notifyIdle = true)
    }

    fun setOnSpeechIdleListener(listener: (() -> Unit)?) {
        onSpeechIdleListener = listener
    }

    fun isMediaStreamMuted(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return runCatching { am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 }.getOrDefault(false)
    }

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (tts != null || isInitializing) return
        mainHandler.post {
            if (tts != null || isInitializing) return@post
            isInitializing = true
            runCatching {
                val engine = TextToSpeech(ctx, this)
                configureSpeechAudioAttributes(engine)
                tts = engine
            }.onFailure { err ->
                isInitializing = false
                Log.w(TAG, "TextToSpeech construction failed cleanly", err)
                finishSpeakingCleanup(notifyIdle = true)
            }
        }
    }

    fun speak(
        context: Context,
        text: String,
        language: AssistantLanguage = AssistantLanguage.HINDI,
        speed: Float = 1.0f,
        queueMode: Int = TextToSpeech.QUEUE_FLUSH,
        personaOverride: String? = null
    ) {
        val cleaned = cleanForSpeech(text)
        if (cleaned.isBlank()) return
        val ctx = context.applicationContext
        appContext = ctx
        _isSpeaking.value = true
        SilentSpeechAudioGate.forceUnmuteBeforeSpeech(ctx)
        init(ctx)

        if (queueMode == TextToSpeech.QUEUE_FLUSH) {
            pendingQueue.clear()
            HumanNeuralVoiceEngine.stop()
        }

        val chosenPersona = personaOverride
            ?.takeIf { it in LeonRuntimePrefs.ALL_SUPPORTED_HUMAN_VOICE_PERSONAS }
            ?: LeonRuntimePrefs.getHumanVoicePersona(ctx)
        val effectiveGender = if (personaOverride != null &&
            personaOverride in LeonRuntimePrefs.ALL_SUPPORTED_HUMAN_VOICE_PERSONAS
        ) {
            LeonRuntimePrefs.voiceGenderForPersona(chosenPersona)
        } else {
            LeonRuntimePrefs.getVoiceGender(ctx)
        }

        val neuralEnabled = LeonRuntimePrefs.isHumanNeuralVoiceEnabled(ctx)
        val canUseNeuralNow = neuralEnabled &&
            (queueMode == TextToSpeech.QUEUE_FLUSH || !HumanNeuralVoiceEngine.isSpeaking.value)
        if (canUseNeuralNow) {
            runCatching { tts?.stop() }
            val startedNeural = HumanNeuralVoiceEngine.speak(
                context = ctx,
                cleanedText = cleaned,
                language = language,
                speed = speed,
                personaOverride = chosenPersona,
                onPlaybackStarted = {
                    _activeLocaleTag.value = "${language.localeTag} (${effectiveGender.label})"
                    _activeVoiceName.value = "Gemini $chosenPersona"
                    _isSpeaking.value = true
                    mainHandler.removeCallbacks(watchdogRunnable)
                    mainHandler.postDelayed(watchdogRunnable, UTTERANCE_WATCHDOG_MAX_MS)
                },
                onFinished = {
                    finishSpeakingCleanup(notifyIdle = true)
                },
                onFallbackToLocalTts = {
                    speakViaLocalTts(ctx, cleaned, language, speed, queueMode, effectiveGender)
                }
            )
            if (startedNeural) {
                return
            }
        }

        speakViaLocalTts(ctx, cleaned, language, speed, queueMode, effectiveGender)
    }

    private fun speakViaLocalTts(
        context: Context,
        cleaned: String,
        language: AssistantLanguage,
        speed: Float,
        queueMode: Int,
        voiceGender: VoiceGender = LeonRuntimePrefs.getVoiceGender(context)
    ) {
        init(context)
        mainHandler.post {
            SilentSpeechAudioGate.forceUnmuteBeforeSpeech(context)
            val engine = tts
            if (!_ttsReady.value || engine == null) {
                if (queueMode == TextToSpeech.QUEUE_FLUSH) {
                    pendingQueue.clear()
                }
                pendingQueue.addLast(QueuedSpeech(cleaned, language, speed, queueMode, voiceGender))
                return@post
            }
            speakInternal(engine, cleaned, language, speed, queueMode, forceEnglishPhonetic = false, voiceGender = voiceGender)
        }
    }

    fun stop(notifyIdle: Boolean = true) {
        HumanNeuralVoiceEngine.stop()
        mainHandler.post {
            pendingQueue.clear()
            lastAttemptedWasPhoneticFallback = true
            runCatching { tts?.stop() }
            finishSpeakingCleanup(notifyIdle = notifyIdle)
        }
    }

    fun release() {
        HumanNeuralVoiceEngine.stop()
        mainHandler.post {
            pendingQueue.clear()
            mainHandler.removeCallbacks(watchdogRunnable)
            runCatching {
                tts?.stop()
                tts?.shutdown()
            }
            tts = null
            _ttsReady.value = false
            isInitializing = false
            finishSpeakingCleanup(notifyIdle = false)
        }
    }

    override fun onInit(status: Int) {
        isInitializing = false
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            configureSpeechAudioAttributes(engine)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    mainHandler.post {
                        _isSpeaking.value = true
                        LeonMusicEngine.setTtsSpeaking(true)
                        VoiceServiceBridge.setOrbState(VoiceOrbState.SPEAKING)
                    }
                }

                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        finishSpeakingCleanup(notifyIdle = true)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post { handleUtteranceFailure() }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    Log.w(TAG, "TTS utterance errorCode=$errorCode")
                    mainHandler.post { handleUtteranceFailure() }
                }
            })
            _ttsReady.value = true
            while (pendingQueue.isNotEmpty()) {
                val next = pendingQueue.removeFirst()
                speakInternal(
                    engine = engine,
                    cleanedText = next.text,
                    language = next.language,
                    speed = next.speed,
                    queueMode = next.queueMode,
                    forceEnglishPhonetic = false,
                    voiceGender = next.voiceGender
                )
            }
        } else {
            Log.w(TAG, "TextToSpeech onInit failed with status=$status")
            _ttsReady.value = false
            pendingQueue.clear()
            finishSpeakingCleanup(notifyIdle = true)
        }
    }

    private fun handleUtteranceFailure() {
        val engine = tts
        val shouldRetryPhonetic = !lastAttemptedWasPhoneticFallback &&
            lastAttemptedRawText.isNotBlank() &&
            containsDevanagari(lastAttemptedRawText)

        if (engine != null && shouldRetryPhonetic) {
            Log.w(TAG, "Hindi TTS utterance failed — retrying cleanly with phonetic Hinglish voice")
            speakInternal(
                engine = engine,
                cleanedText = lastAttemptedRawText,
                language = AssistantLanguage.ENGLISH,
                speed = lastAttemptedSpeed,
                queueMode = TextToSpeech.QUEUE_FLUSH,
                forceEnglishPhonetic = true
            )
        } else {
            finishSpeakingCleanup(notifyIdle = true)
        }
    }

    private fun speakInternal(
        engine: TextToSpeech,
        cleanedText: String,
        language: AssistantLanguage,
        speed: Float,
        queueMode: Int,
        forceEnglishPhonetic: Boolean,
        voiceGender: VoiceGender = appContext?.let { LeonRuntimePrefs.getVoiceGender(it) } ?: VoiceGender.FEMALE
    ) {
        configureSpeechAudioAttributes(engine)
        lastAttemptedRawText = cleanedText
        lastAttemptedSpeed = speed
        lastAttemptedWasPhoneticFallback = forceEnglishPhonetic

        val selection = if (forceEnglishPhonetic) {
            selectAvailableLocaleWithProfile(engine, AssistantLanguage.ENGLISH, voiceGender)
        } else {
            selectAvailableLocaleWithProfile(engine, language, voiceGender)
        }
        val chosenLocale = selection.locale
        _activeLocaleTag.value = chosenLocale.toLanguageTag()
        _activeVoiceName.value = selection.voiceName

        val spokenText = if ((forceEnglishPhonetic || !chosenLocale.language.equals("hi", ignoreCase = true)) &&
            containsDevanagari(cleanedText)
        ) {
            romanizeDevanagariForEnglishTts(cleanedText)
        } else {
            cleanedText
        }

        requestSpeechFocus()
        LeonMusicEngine.setTtsSpeaking(true)
        _isSpeaking.value = true
        VoiceServiceBridge.setOrbState(VoiceOrbState.SPEAKING)

        val boundedWatchdogMs = (spokenText.length * 95L)
            .coerceIn(UTTERANCE_WATCHDOG_MIN_MS, UTTERANCE_WATCHDOG_MAX_MS)
        mainHandler.removeCallbacks(watchdogRunnable)
        mainHandler.postDelayed(watchdogRunnable, boundedWatchdogMs)

        val basePitch = appContext?.let { LeonRuntimePrefs.getVoicePitch(it) }
            ?: LeonRuntimePrefs.DEFAULT_SWEET_VOICE_PITCH
        val confirmedMatch = if (voiceGender == VoiceGender.MALE) {
            selection.confirmedMaleVoice
        } else {
            selection.confirmedFemaleVoice
        }
        val effectivePitch = resolveEffectivePitchForGender(basePitch, voiceGender, confirmedMatch)
        val effectiveRate = resolveEffectiveSpeechRate(speed)
        runCatching { engine.setPitch(effectivePitch) }
        runCatching { engine.setSpeechRate(effectiveRate) }

        val params = buildSpeakParams()
        val utteranceId = "leon_fg_${System.currentTimeMillis()}"
        val res = runCatching {
            engine.speak(spokenText, queueMode, params, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)

        if (res != TextToSpeech.SUCCESS) {
            Log.w(TAG, "speak() returned error status=$res")
            handleUtteranceFailure()
        }
    }

    private fun finishSpeakingCleanup(notifyIdle: Boolean) {
        mainHandler.removeCallbacks(watchdogRunnable)
        _isSpeaking.value = false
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
        abandonSpeechFocus()
        if (notifyIdle) {
            onSpeechIdleListener?.invoke()
        }
    }

    private fun configureSpeechAudioAttributes(engine: TextToSpeech) {
        runCatching {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
        }
    }

    internal fun buildSpeakParams(): Bundle = Bundle().apply {
        putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
    }

    private fun requestSpeechFocus() {
        val ctx = appContext ?: return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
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

    private fun abandonSpeechFocus() {
        val ctx = appContext ?: return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
                focusRequest = null
            }
        }
    }

    internal fun selectAvailableLocale(engine: TextToSpeech, preferred: AssistantLanguage): Locale =
        selectAvailableLocaleWithProfile(engine, preferred).locale

    internal fun selectAvailableLocaleWithProfile(
        engine: TextToSpeech,
        preferred: AssistantLanguage
    ): VoiceSelectionResult = selectAvailableLocaleWithProfile(engine, preferred, VoiceGender.FEMALE)

    internal fun selectAvailableLocaleWithProfile(
        engine: TextToSpeech,
        preferred: AssistantLanguage,
        voiceGender: VoiceGender
    ): VoiceSelectionResult {
        val candidates = when (preferred) {
            AssistantLanguage.ENGLISH -> listOf(
                Locale.forLanguageTag("en-IN"),
                Locale.US,
                Locale.UK,
                Locale.ENGLISH,
                Locale.forLanguageTag("hi-IN")
            )
            AssistantLanguage.HINDI, AssistantLanguage.HINGLISH -> listOf(
                Locale.forLanguageTag("hi-IN"),
                Locale.forLanguageTag("hi"),
                Locale.forLanguageTag("en-IN"),
                Locale.US,
                Locale.ENGLISH
            )
            AssistantLanguage.URDU -> listOf(
                Locale.forLanguageTag("ur-IN"),
                Locale.forLanguageTag("ur-PK"),
                Locale.forLanguageTag("ur"),
                Locale.forLanguageTag("hi-IN"),
                Locale.forLanguageTag("en-IN")
            )
            AssistantLanguage.BENGALI -> listOf(
                Locale.forLanguageTag("bn-IN"),
                Locale.forLanguageTag("bn-BD"),
                Locale.forLanguageTag("bn"),
                Locale.forLanguageTag("hi-IN"),
                Locale.forLanguageTag("en-IN")
            )
        }
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        for (candidate in candidates) {
            val avail = runCatching { engine.isLanguageAvailable(candidate) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                val rankedVoices = voices
                    .filter { voice ->
                        voice.locale.language.equals(candidate.language, ignoreCase = true)
                    }
                    .sortedByDescending { voice ->
                        scoreVoiceForGender(
                            VoiceDescriptor(
                                name = voice.name.orEmpty(),
                                locale = voice.locale,
                                isNetworkRequired = voice.isNetworkConnectionRequired,
                                quality = voice.quality,
                                latency = voice.latency,
                                features = voice.features.orEmpty()
                            ),
                            candidate,
                            voiceGender
                        )
                    }

                for (voice in rankedVoices) {
                    val vRes = runCatching { engine.setVoice(voice) }.getOrDefault(TextToSpeech.ERROR)
                    if (vRes == TextToSpeech.SUCCESS) {
                        val vName = voice.name.orEmpty()
                        val vFeatures = voice.features.orEmpty()
                        val confirmedFemale = isConfirmedFemaleVoice(vName, vFeatures)
                        val confirmedMale = isMaleVoice(vName, vFeatures)
                        return VoiceSelectionResult(
                            locale = voice.locale,
                            confirmedFemaleVoice = confirmedFemale,
                            voiceName = vName,
                            confirmedMaleVoice = confirmedMale
                        )
                    }
                }
                val setRes = runCatching { engine.setLanguage(candidate) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                if (setRes >= TextToSpeech.LANG_AVAILABLE) {
                    return VoiceSelectionResult(locale = candidate, confirmedFemaleVoice = false)
                }
            }
        }
        val def = Locale.getDefault()
        runCatching { engine.setLanguage(def) }
        return VoiceSelectionResult(locale = def, confirmedFemaleVoice = false)
    }

    internal fun selectBestFemaleVoiceDescriptor(
        descriptors: List<VoiceDescriptor>,
        candidateLocale: Locale
    ): VoiceDescriptor? = selectBestVoiceDescriptor(descriptors, candidateLocale, VoiceGender.FEMALE)

    internal fun selectBestVoiceDescriptor(
        descriptors: List<VoiceDescriptor>,
        candidateLocale: Locale,
        voiceGender: VoiceGender
    ): VoiceDescriptor? = descriptors
        .filter { it.locale.language.equals(candidateLocale.language, ignoreCase = true) }
        .maxByOrNull { scoreVoiceForGender(it, candidateLocale, voiceGender) }

    internal fun isConfirmedFemaleVoice(name: String, features: Set<String>): Boolean {
        val lowerName = name.lowercase(Locale.US)
        val lowerFeatures = features.joinToString(" ").lowercase(Locale.US)
        if (isMaleVoice(name, features)) return false
        return KNOWN_FEMALE_VOICE_TOKENS.any { lowerName.contains(it) } ||
            lowerName.contains("female") ||
            lowerName.contains("woman") ||
            lowerName.contains("girl") ||
            lowerFeatures.contains("female")
    }

    internal fun isConfirmedMaleVoice(name: String, features: Set<String>): Boolean =
        isMaleVoice(name, features)

    internal fun isMaleVoice(name: String, features: Set<String>): Boolean {
        val lowerName = name.lowercase(Locale.US)
        val lowerFeatures = features.joinToString(" ").lowercase(Locale.US)
        return KNOWN_MALE_VOICE_TOKENS.any { lowerName.contains(it) } ||
            Regex("(^|[^a-z])(male|man|boy)([^a-z]|$)").containsMatchIn(lowerName) ||
            Regex("(^|[^a-z])(male|man|boy)([^a-z]|$)").containsMatchIn(lowerFeatures)
    }

    internal fun scoreVoiceForGender(
        descriptor: VoiceDescriptor,
        candidateLocale: Locale,
        gender: VoiceGender
    ): Int = if (gender == VoiceGender.MALE) {
        scoreMaleVoice(descriptor, candidateLocale)
    } else {
        scoreFemaleVoice(descriptor, candidateLocale)
    }

    internal fun scoreMaleVoice(descriptor: VoiceDescriptor, candidateLocale: Locale): Int {
        var score = 0
        val lowerName = descriptor.name.lowercase(Locale.US)
        when {
            isMaleVoice(descriptor.name, descriptor.features) -> score += 140
            isConfirmedFemaleVoice(descriptor.name, descriptor.features) -> score -= 250
            else -> score += 10
        }
        // Prefer deep, natural clear Male Google TTS voices for Hindi & English
        if (lowerName.contains("hi-in-x-hid") || lowerName.contains("hi-in-x-hie") ||
            lowerName.contains("en-in-x-end") || lowerName.contains("en-in-x-ene") ||
            lowerName.contains("en-us-x-iom") || lowerName.contains("en-gb-x-gbd") ||
            lowerName.contains("neural") || lowerName.contains("wavenet")
        ) {
            score += 35
        }
        if (descriptor.locale.country.equals(candidateLocale.country, ignoreCase = true) &&
            candidateLocale.country.isNotBlank()
        ) {
            score += 30
        }
        if (!descriptor.isNetworkRequired) {
            score += 18
        }
        score += when {
            descriptor.quality >= Voice.QUALITY_VERY_HIGH -> 80
            descriptor.quality >= Voice.QUALITY_HIGH -> 55
            descriptor.quality >= Voice.QUALITY_NORMAL -> 20
            else -> 0
        }
        if (descriptor.latency <= Voice.LATENCY_NORMAL) {
            score += 10
        }
        return score
    }

    internal fun scoreFemaleVoice(descriptor: VoiceDescriptor, candidateLocale: Locale): Int {
        var score = 0
        val lowerName = descriptor.name.lowercase(Locale.US)
        when {
            isMaleVoice(descriptor.name, descriptor.features) -> score -= 250
            isConfirmedFemaleVoice(descriptor.name, descriptor.features) -> score += 140
            // Neutral/unlabelled voice sits above explicitly male voices
            else -> score += 10
        }
        // Prefer sweeter, natural bright female Google TTS voices slightly higher for freshness
        if (lowerName.contains("hi-in-x-hia") || lowerName.contains("hi-in-x-hic") ||
            lowerName.contains("en-in-x-ena") || lowerName.contains("en-in-x-enc") ||
            lowerName.contains("bn-in-x-bna") || lowerName.contains("bn-in-x-bnf") ||
            lowerName.contains("ur-pk-x-") || lowerName.contains("ur-in-x-") ||
            lowerName.contains("neural") || lowerName.contains("wavenet")
        ) {
            score += 35
        }
        if (descriptor.locale.country.equals(candidateLocale.country, ignoreCase = true) &&
            candidateLocale.country.isNotBlank()
        ) {
            score += 30
        }
        if (!descriptor.isNetworkRequired) {
            score += 18
        }
        score += when {
            descriptor.quality >= Voice.QUALITY_VERY_HIGH -> 80
            descriptor.quality >= Voice.QUALITY_HIGH -> 55
            descriptor.quality >= Voice.QUALITY_NORMAL -> 20
            else -> 0
        }
        if (descriptor.latency <= Voice.LATENCY_NORMAL) {
            score += 10
        }
        return score
    }

    internal fun resolveEffectivePitch(basePitch: Float, confirmedFemaleVoice: Boolean): Float {
        // Keep genuine natural vocal timbre without robotic formant pitch-shifting
        return basePitch.coerceIn(0.90f, 1.15f)
    }

    internal fun resolveEffectivePitchForGender(
        basePitch: Float,
        gender: VoiceGender,
        confirmedGenderMatch: Boolean
    ): Float = if (gender == VoiceGender.MALE) {
        if (confirmedGenderMatch) {
            basePitch.coerceIn(0.86f, 1.04f)
        } else {
            // Subtle warm deepening when device falls back to a neutral voice
            (basePitch * 0.94f).coerceIn(0.84f, 1.00f)
        }
    } else {
        resolveEffectivePitch(basePitch, confirmedGenderMatch)
    }

    internal fun resolveEffectiveSpeechRate(userSpeed: Float): Float {
        // Natural conversational pacing (0.96x) avoids rushed, clipped robotic delivery
        return (userSpeed * 0.96f).coerceIn(0.65f, 1.75f)
    }

    private val KNOWN_FEMALE_VOICE_TOKENS = listOf(
        "hi-in-x-hia",
        "hi-in-x-hic",
        "hi-in-f",
        "en-in-x-ena",
        "en-in-x-enc",
        "en-us-x-sfg",
        "en-us-x-tpf",
        "en-us-x-iob",
        "en-us-x-iog",
        "en-gb-x-gba",
        "en-gb-x-gbc",
        "en-gb-x-gbg",
        "ur-pk-x-cfa",
        "ur-in-x-",
        "bn-in-x-bna",
        "bn-in-x-bnf",
        "bn-bd-x-bna",
        "#female",
        "lekha",
        "kalpana",
        "heera",
        "veena",
        "samantha",
        "karen",
        "swara",
        "neerja",
        "uzma",
        "asifa",
        "tanishaa",
        "nabanita"
    )

    private val KNOWN_MALE_VOICE_TOKENS = listOf(
        "hi-in-x-hid",
        "hi-in-x-hie",
        "en-in-x-end",
        "en-in-x-ene",
        "en-us-x-iom",
        "en-us-x-iol",
        "en-us-x-tpd",
        "en-gb-x-gbd",
        "en-gb-x-rjs",
        "#male",
        "rishi",
        "daniel",
        "arthur",
        "madhur",
        "prabhat",
        "asad",
        "salman",
        "bashkar"
    )

    internal fun cleanForSpeech(raw: String): String {
        val hasDevanagari = containsDevanagari(raw)
        val withoutLongCodeBlocks = Regex("```[\\s\\S]*?```").replace(raw) { match ->
            val inner = match.value.removePrefix("```").removeSuffix("```").trim()
            if (inner.length > 60 || inner.contains('\n')) {
                if (hasDevanagari) " कोड स्क्रीन पर दिया गया है। " else " Code is shown on screen. "
            } else {
                " $inner "
            }
        }
        return withoutLongCodeBlocks
            .replace(Regex("\\[([^\\]]+)]\\((https?://[^)]+)\\)"), "$1")
            .replace(Regex("https?://\\S+"), "")
            .replace("—", ", ")
            .replace("•", ", ")
            .replace("۔", ". ")
            .replace("،", ", ")
            .replace(Regex("[*_`#~|]"), " ")
            .replace("×", " ")
            .replace("।", ". ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(900)
    }

    internal fun containsDevanagari(text: String): Boolean =
        text.any { it in '\u0900'..'\u097F' }

    /**
     * Converts Devanagari text to phonetic Latin/Hinglish so English-only Android TTS engines
     * speak Hindi replies clearly instead of staying silent.
     */
    internal fun romanizeDevanagariForEnglishTts(input: String): String {
        if (!containsDevanagari(input)) return input

        var text = input
            .replace("अली", "Ali")
            .replace("बॉस", "Boss")
            .replace("न्यूज़", "News")
            .replace("फ्लैशलाइट", "Flashlight")
            .replace("ब्राइटनेस", "Brightness")
            .replace("वॉल्यूम", "Volume")
            .replace("म्यूजिक", "Music")
            .replace("म्यूज़िक", "Music")
            .replace("बैटरी", "Battery")
            .replace("वाई-फाई", "Wi-Fi")
            .replace("वाईफाई", "Wi-Fi")
            .replace("ब्लूटूथ", "Bluetooth")
            .replace("यूट्यूब", "YouTube")
            .replace("व्हाट्सएप", "WhatsApp")
            .replace("कैमरा", "Camera")
            .replace("टाइमर", "Timer")
            .replace("इंटरनेट", "Internet")
            .replace("ऑनलाइन", "Online")
            .replace("ऑफ़लाइन", "Offline")

        val out = StringBuilder(text.length * 2)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            val next = text.getOrNull(i + 1)
            val consonant = DEVANAGARI_CONSONANTS[c]
            if (consonant != null) {
                val base = if (next == '\u093C') {
                    i++
                    nuktaConsonant(c, consonant)
                } else {
                    consonant
                }
                val after = text.getOrNull(i + 1)
                when {
                    after == '\u094D' -> {
                        out.append(base)
                        i += 2
                    }
                    after != null && DEVANAGARI_MATRAS.containsKey(after) -> {
                        out.append(base).append(DEVANAGARI_MATRAS[after])
                        i += 2
                    }
                    else -> {
                        val wordEnd = after == null || after !in '\u0900'..'\u097F'
                        out.append(base)
                        if (!wordEnd) out.append('a')
                        i++
                    }
                }
                continue
            }

            val standalone = DEVANAGARI_VOWELS[c]
            if (standalone != null) {
                out.append(standalone)
                i++
                continue
            }

            val sign = DEVANAGARI_SIGNS[c]
            if (sign != null) {
                out.append(sign)
                i++
                continue
            }

            out.append(c)
            i++
        }
        return out.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun nuktaConsonant(c: Char, fallback: String): String = when (c) {
        'ज' -> "z"
        'फ' -> "f"
        'क' -> "q"
        'ख' -> "kh"
        'ग' -> "gh"
        'ड' -> "r"
        'ढ' -> "rh"
        else -> fallback
    }

    private val DEVANAGARI_CONSONANTS: Map<Char, String> = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "n",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "n",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v",
        'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
        '\u0958' to "q", '\u0959' to "kh", '\u095A' to "gh", '\u095B' to "z",
        '\u095C' to "r", '\u095D' to "rh", '\u095E' to "f", '\u095F' to "y"
    )

    private val DEVANAGARI_MATRAS = mapOf(
        'ा' to "aa", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "oo",
        'ृ' to "ri", 'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au",
        'ॉ' to "o", 'ॅ' to "e"
    )

    private val DEVANAGARI_VOWELS = mapOf(
        'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u", 'ऊ' to "oo",
        'ऋ' to "ri", 'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o",
        '०' to "0", '१' to "1", '२' to "2", '३' to "3", '४' to "4",
        '५' to "5", '६' to "6", '७' to "7", '८' to "8", '९' to "9"
    )

    private val DEVANAGARI_SIGNS = mapOf(
        'ं' to "n", 'ँ' to "n", 'ः' to "h", '।' to ". "
    )
}
