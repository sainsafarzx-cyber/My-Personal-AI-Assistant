package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.audio.SilentSpeechAudioGate
import com.example.audio.SilentVoiceCaptureEngine
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LeonRuntimePrefs
import com.example.data.AssistantLanguage
import com.example.data.DeviceTelemetry
import com.example.data.HumanReflectionBanner
import com.example.data.MemoryProposal
import com.example.data.PendingConfirmation
import com.example.data.UiState
import com.example.service.VoiceOrbState
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.CaveatScriptFont
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EditorialSerifFont
import com.example.ui.theme.EmeraldTelemetry
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.OrbitronDisplayFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HudDashboardScreen(
    viewModel: LeonViewModel,
    externalOrbTrigger: Int = 0,
    onOpenChat: () -> Unit = {},
    onOpenCreateImage: () -> Unit = {},
    onOpenWrite: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenControl: () -> Unit = {},
    onOpenRadar: () -> Unit = {},
    onOpenNews: () -> Unit = {},
    onOpenOfflineVision: () -> Unit = {},
    onOpenLifeCompass: () -> Unit = {},
    onOpenCallAssistant: () -> Unit = {},
    onOpenLogin: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val alwaysReadyRunning by viewModel.alwaysReadyRunning.collectAsStateWithLifecycle()
    val continuousConversationActive by viewModel.continuousConversationActive.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val prefsState by viewModel.preferencesState.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val pendingMemoryProposal by viewModel.pendingMemoryProposal.collectAsStateWithLifecycle()
    val latestHumanReflection by viewModel.latestHumanReflection.collectAsStateWithLifecycle()
    val selectedVoiceGender by viewModel.selectedVoiceGender.collectAsStateWithLifecycle()
    val latestVoiceGender by rememberUpdatedState(selectedVoiceGender)
    val isSignedIn = !cloudSyncState.signedInUid.isNullOrBlank()

    val prefs = (prefsState as? UiState.Success)?.data
    val ownerName = prefs?.ownerName.orEmpty().trim()

    var pendingPhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val preferredLocaleTag = prefs?.let { AssistantLanguage.fromCode(it.defaultLanguage).localeTag } ?: "hi-IN"
    val latestPreferredLocaleTag by rememberUpdatedState(preferredLocaleTag)
    val latestInternetConnected by rememberUpdatedState(telemetry.internetConnected)
    val latestContinuousActive by rememberUpdatedState(continuousConversationActive)
    val latestAlwaysReadyRunning by rememberUpdatedState(alwaysReadyRunning)
    val latestPendingConfirmation by rememberUpdatedState(pendingConfirmation)

    var fgRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var isFgListening by remember { mutableStateOf(false) }
    var isSilentCaptureActive by remember { mutableStateOf(false) }
    var consecutiveRecErrors by remember { mutableStateOf(0) }
    val latestIsFgListening by rememberUpdatedState(isFgListening)

    val destroyFgRecognizer: (Boolean) -> Unit = { cancelActive ->
        if (cancelActive && (isFgListening || fgRecognizer != null)) {
            SilentSpeechAudioGate.suppressMicStopBeep(context)
        }
        runCatching {
            if (cancelActive) {
                fgRecognizer?.cancel()
            }
            fgRecognizer?.destroy()
        }
        fgRecognizer = null
        isFgListening = false
    }

    val foregroundUiActive by com.example.service.VoiceServiceBridge.foregroundUiActive.collectAsStateWithLifecycle()

    LaunchedEffect(foregroundUiActive) {
        if (!foregroundUiActive) {
            SilentVoiceCaptureEngine.cancel("foreground")
            isSilentCaptureActive = false
            destroyFgRecognizer(false)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            SilentVoiceCaptureEngine.cancel("foreground")
            isSilentCaptureActive = false
            destroyFgRecognizer(false)
            viewModel.finishForegroundMicCapture(capturedTranscript = false)
        }
    }

    val speechIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = if (result.resultCode == Activity.RESULT_OK) {
            result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
        } else {
            null
        }
        if (!spoken.isNullOrBlank()) {
            viewModel.finishForegroundMicCapture(capturedTranscript = true)
            viewModel.submitPrompt(spoken, speakResponse = true)
        } else {
            viewModel.finishForegroundMicCapture(capturedTranscript = false)
        }
    }

    val speechFallbackTrigger by viewModel.speechFallbackTrigger.collectAsStateWithLifecycle()

    val launchSpeechIntentFallback: (Boolean) -> Unit = { preferOffline ->
        SilentVoiceCaptureEngine.cancel()
        isSilentCaptureActive = false
        destroyFgRecognizer(true)
        viewModel.prepareForegroundMicCapture()
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, latestPreferredLocaleTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, latestPreferredLocaleTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            if (preferOffline || !latestInternetConnected) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            val listenPrompt = if (latestVoiceGender == com.example.core.VoiceGender.MALE) {
                "बोलिए बॉस — ALI AI सुन रहा है..."
            } else {
                "बोलिए बॉस — ALI AI सुन रही है..."
            }
            putExtra(RecognizerIntent.EXTRA_PROMPT, listenPrompt)
        }
        if (speechIntent.resolveActivity(context.packageManager) != null) {
            speechIntentLauncher.launch(speechIntent)
        } else {
            viewModel.finishForegroundMicCapture(capturedTranscript = false)
            viewModel.reportError("इस फ़ोन पर वॉइस स्पीच सर्विस उपलब्ध नहीं है — कृपया नीचे टाइप करके कमांड दें।")
        }
    }

    LaunchedEffect(speechFallbackTrigger) {
        if (speechFallbackTrigger > 0) {
            launchSpeechIntentFallback(!latestInternetConnected)
        }
    }

    fun startSystemRecognizerFallback(preferOffline: Boolean) {
        val canOnDevice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        val canStandard = SpeechRecognizer.isRecognitionAvailable(context)

        if (!canStandard && !canOnDevice) {
            launchSpeechIntentFallback(preferOffline || !latestInternetConnected)
            return
        }

        val effectiveOffline = preferOffline || !canStandard
        // Always destroy any previous SpeechRecognizer instance to prevent OEM ERROR_CLIENT/busy hangs
        destroyFgRecognizer(false)
        viewModel.prepareForegroundMicCapture()

        val started = runCatching {
            val created = if (effectiveOffline && canOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
            created.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isFgListening = true
                    consecutiveRecErrors = 0
                    SilentSpeechAudioGate.onRecognizerReady(context)
                    viewModel.updateForegroundOrbListening(VoiceOrbState.ACTIVE_LISTENING, "")
                }

                override fun onBeginningOfSpeech() {
                    isFgListening = true
                    SilentSpeechAudioGate.onRecognizerSpeechStarted(context)
                }

                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isFgListening = false
                    SilentSpeechAudioGate.suppressMicStopBeep(context)
                }

                override fun onError(error: Int) {
                    destroyFgRecognizer(false)
                    when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            viewModel.setContinuousConversationActive(false)
                            viewModel.finishForegroundMicCapture(capturedTranscript = false)
                            viewModel.reportError("वॉइस कमांड के लिए माइक्रोफ़ोन परमिशन ज़रूरी है।")
                        }
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            viewModel.finishForegroundMicCapture(capturedTranscript = false)
                            if (!latestContinuousActive) {
                                viewModel.reportError("आवाज़ साफ़ नहीं सुनाई दी — दुबारा Voice Orb दबाएं या टाइप करें।")
                            }
                        }
                        else -> {
                            if (!effectiveOffline) {
                                // Retry once immediately using offline/on-device speech recognition
                                startSystemRecognizerFallback(preferOffline = true)
                            } else {
                                consecutiveRecErrors += 1
                                viewModel.finishForegroundMicCapture(capturedTranscript = false)
                                if (!latestContinuousActive || consecutiveRecErrors >= 2) {
                                    consecutiveRecErrors = 0
                                    if (latestContinuousActive) {
                                        viewModel.setContinuousConversationActive(false)
                                    }
                                    viewModel.reportError("वॉइस पहचान अभी उपलब्ध नहीं है — कृपया माइक या नेटवर्क जांचें।")
                                }
                            }
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    consecutiveRecErrors = 0
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    destroyFgRecognizer(false)
                    if (spoken.isNotBlank()) {
                        viewModel.finishForegroundMicCapture(capturedTranscript = true)
                        viewModel.submitPrompt(spoken, speakResponse = true)
                    } else {
                        viewModel.finishForegroundMicCapture(capturedTranscript = false)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        viewModel.updateForegroundOrbListening(VoiceOrbState.ACTIVE_LISTENING, partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            fgRecognizer = created

            val listenIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, latestPreferredLocaleTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, latestPreferredLocaleTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_300L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 950L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 650L)
                if (effectiveOffline || !latestInternetConnected) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
            isFgListening = true
            SilentSpeechAudioGate.suppressMicStartBeep(context)
            created.startListening(listenIntent)
            true
        }.getOrDefault(false)

        if (!started) {
            destroyFgRecognizer(false)
            if (!effectiveOffline) {
                startSystemRecognizerFallback(preferOffline = true)
            } else {
                viewModel.finishForegroundMicCapture(capturedTranscript = false)
                viewModel.reportError("वॉइस पहचान शुरू नहीं हो सकी — कृपया दुबारा कोशिश करें।")
            }
        }
    }

    fun startRecognizerSession(
        preferOffline: Boolean,
        prewarmedSpeechDetected: Boolean = false,
        continuousWait: Boolean = false
    ) {
        SilentVoiceCaptureEngine.cancel()
        isSilentCaptureActive = false
        destroyFgRecognizer(false)

        if (!preferOffline &&
            SilentVoiceCaptureEngine.isNetworkConnected(context) &&
            SilentVoiceCaptureEngine.hasMicPermission(context)
        ) {
            viewModel.prepareForegroundMicCapture()
            isFgListening = true
            isSilentCaptureActive = true
            val startedSilent = SilentVoiceCaptureEngine.startCapture(
                context = context,
                preferredLocaleTag = latestPreferredLocaleTag,
                prewarmedSpeechDetected = prewarmedSpeechDetected,
                continuousWait = continuousWait,
                onReady = {
                    isFgListening = true
                    consecutiveRecErrors = 0
                    viewModel.updateForegroundOrbListening(VoiceOrbState.ACTIVE_LISTENING, "")
                },
                onSpeechStarted = {
                    isFgListening = true
                },
                onSpeechEnded = {
                    isFgListening = false
                    val thinkingText = if (latestVoiceGender == com.example.core.VoiceGender.MALE) {
                        "समझ रहा हूँ..."
                    } else {
                        "समझ रही हूँ..."
                    }
                    viewModel.updateForegroundOrbListening(VoiceOrbState.ACTIVE_LISTENING, thinkingText)
                },
                onResult = { spoken ->
                    isSilentCaptureActive = false
                    isFgListening = false
                    consecutiveRecErrors = 0
                    viewModel.finishForegroundMicCapture(capturedTranscript = true)
                    viewModel.submitPrompt(spoken, speakResponse = true)
                },
                onNoSpeech = {
                    isSilentCaptureActive = false
                    isFgListening = false
                    viewModel.finishForegroundMicCapture(capturedTranscript = false)
                    if (!latestContinuousActive) {
                        viewModel.reportError("आवाज़ साफ़ नहीं सुनाई दी — दुबारा Voice Orb दबाएं या टाइप करें।")
                    }
                },
                onFallbackToSystemRecognizer = {
                    isSilentCaptureActive = false
                    isFgListening = false
                    startSystemRecognizerFallback(preferOffline = false)
                }
            )
            if (startedSilent) {
                return
            }
            isSilentCaptureActive = false
            isFgListening = false
        }

        startSystemRecognizerFallback(preferOffline = preferOffline)
    }

    val startVoiceCapture: () -> Unit = {
        if (isFgListening) {
            if (isSilentCaptureActive) {
                isFgListening = false
                SilentVoiceCaptureEngine.stopAndTranscribe()
            } else {
                isFgListening = false
                SilentSpeechAudioGate.suppressMicStopBeep(context)
                runCatching { fgRecognizer?.stopListening() }
            }
        } else {
            startRecognizerSession(preferOffline = !latestInternetConnected)
        }
    }

    LaunchedEffect(
        continuousConversationActive,
        alwaysReadyRunning,
        isSpeaking,
        isThinking,
        isFgListening,
        pendingConfirmation
    ) {
        if (!continuousConversationActive ||
            alwaysReadyRunning ||
            isSpeaking ||
            isThinking ||
            isFgListening ||
            pendingConfirmation != null
        ) {
            return@LaunchedEffect
        }

        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            viewModel.setContinuousConversationActive(false)
            return@LaunchedEffect
        }

        // Ultra-short echo settle, then directly capture via single seamless AudioRecord (no mic reopen gap!)
        delay(25L)
        if (!isActive ||
            !latestContinuousActive ||
            latestAlwaysReadyRunning ||
            viewModel.isSpeaking.value ||
            viewModel.isThinking.value ||
            latestIsFgListening ||
            latestPendingConfirmation != null
        ) {
            return@LaunchedEffect
        }

        viewModel.updateForegroundOrbListening(VoiceOrbState.ACTIVE_LISTENING, "")
        if (latestInternetConnected) {
            startRecognizerSession(preferOffline = false, continuousWait = true)
            return@LaunchedEffect
        }

        val vadResult = withContext(Dispatchers.IO) {
            val sampleRate = 16_000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            var recorder: AudioRecord? = null
            var noiseSuppressor: NoiseSuppressor? = null
            var echoCanceler: AcousticEchoCanceler? = null
            var initOk = false
            var speechDetected = false
            try {
                @Suppress("MissingPermission")
                recorder = runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.VOICE_RECOGNITION,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf
                    )
                }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                    ?: AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf
                    )
                if (recorder.state == AudioRecord.STATE_INITIALIZED) {
                    initOk = true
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
                    val frame = ShortArray(160)
                    var warmupFrames = 0
                    var calibratedFloor = false
                    var noiseFloorRms = 140.0
                    var consecutiveHotFrames = 0
                    while (isActive && latestContinuousActive) {
                        if (latestAlwaysReadyRunning ||
                            viewModel.isSpeaking.value ||
                            viewModel.isThinking.value ||
                            latestIsFgListening ||
                            latestPendingConfirmation != null
                        ) {
                            break
                        }
                        val read = recorder.read(frame, 0, frame.size)
                        if (read > 0) {
                            if (warmupFrames < 1) {
                                warmupFrames++
                                continue
                            }
                            var sumSq = 0.0
                            for (i in 0 until read) {
                                val s = frame[i].toDouble()
                                sumSq += s * s
                            }
                            val rms = sqrt(sumSq / read)
                            if (!calibratedFloor) {
                                calibratedFloor = true
                                noiseFloorRms = rms.coerceIn(60.0, 650.0)
                            }
                            val threshold = maxOf(175.0, noiseFloorRms * 1.85)
                            if (rms > threshold) {
                                consecutiveHotFrames++
                                if (rms > threshold * 1.05 || consecutiveHotFrames >= 2) {
                                    speechDetected = true
                                    break
                                }
                            } else {
                                consecutiveHotFrames = 0
                                noiseFloorRms = ((noiseFloorRms * 0.88) + (rms * 0.12)).coerceIn(55.0, 750.0)
                            }
                        } else {
                            delay(15L)
                        }
                    }
                }
            } catch (_: Exception) {
                // AudioRecord unavailable
            } finally {
                runCatching { noiseSuppressor?.release() }
                runCatching { echoCanceler?.release() }
                runCatching {
                    recorder?.stop()
                    recorder?.release()
                }
            }
            initOk to speechDetected
        }

        val (recorderInitOk, speechDetected) = vadResult
        if (isActive &&
            speechDetected &&
            latestContinuousActive &&
            !latestAlwaysReadyRunning &&
            !viewModel.isSpeaking.value &&
            !viewModel.isThinking.value &&
            !latestIsFgListening &&
            latestPendingConfirmation == null
        ) {
            startRecognizerSession(preferOffline = true, prewarmedSpeechDetected = true)
        } else if (isActive && !recorderInitOk && latestContinuousActive && !latestAlwaysReadyRunning) {
            viewModel.setContinuousConversationActive(false)
            viewModel.reportError("कंटीन्यूअस माइक शुरू नहीं हो सका — दुबारा Voice Orb दबाएं।")
        }
    }

    LaunchedEffect(
        continuousConversationActive,
        alwaysReadyRunning,
        isSpeaking,
        isThinking,
        isFgListening,
        pendingConfirmation,
        foregroundUiActive
    ) {
        if (!continuousConversationActive ||
            alwaysReadyRunning ||
            !isSpeaking ||
            isThinking ||
            isFgListening ||
            pendingConfirmation != null ||
            !foregroundUiActive
        ) {
            return@LaunchedEffect
        }

        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) return@LaunchedEffect

        delay(120L)
        if (!isActive ||
            !latestContinuousActive ||
            latestAlwaysReadyRunning ||
            !viewModel.isSpeaking.value ||
            viewModel.isThinking.value ||
            latestIsFgListening ||
            latestPendingConfirmation != null
        ) {
            return@LaunchedEffect
        }

        val interrupted = SilentVoiceCaptureEngine.waitForSpeechBargeIn(context) {
            isActive &&
                latestContinuousActive &&
                !latestAlwaysReadyRunning &&
                viewModel.isSpeaking.value &&
                !viewModel.isThinking.value &&
                !latestIsFgListening &&
                latestPendingConfirmation == null
        }

        if (interrupted &&
            isActive &&
            latestContinuousActive &&
            !latestAlwaysReadyRunning &&
            !latestIsFgListening &&
            latestPendingConfirmation == null
        ) {
            viewModel.interruptSpeechForBargeIn()
            startRecognizerSession(
                preferOffline = !latestInternetConnected,
                prewarmedSpeechDetected = true
            )
        }
    }

    val oneTimeBatchPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        LeonRuntimePrefs.setOneTimePermissionsAsked(context, true)
        viewModel.refreshTelemetry()
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            viewModel.prepareForegroundMicCapture()
            startVoiceCapture()
            viewModel.startPersistentVoiceConversation()
        } else {
            viewModel.reportError("वॉइस चलाने के लिए कम से कम Microphone परमिशन देना ज़रूरी है।")
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            decodeSampledBitmapFromUri(context, uri)
                .onSuccess { rawBitmap -> pendingPhotoBitmap = rawBitmap }
                .onFailure { e ->
                    viewModel.reportError(e.localizedMessage ?: "Unable to open selected photo.")
                }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            decodeSampledBitmapFromUri(context, uri)
                .onSuccess { rawBitmap -> pendingPhotoBitmap = rawBitmap }
                .onFailure { e ->
                    viewModel.reportError(e.localizedMessage ?: "Unable to capture camera photo.")
                }
        }
    }

    val launchCameraCapture: () -> Unit = {
        createCameraCaptureUri(context)
            .onSuccess { uri ->
                pendingCameraUri = uri
                takePictureLauncher.launch(uri)
            }
            .onFailure { e ->
                viewModel.reportError(e.localizedMessage ?: "Unable to start camera.")
            }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) {
            launchCameraCapture()
        } else {
            viewModel.reportError("कैमरे से फ़ोटो लेने के लिए Camera परमिशन ज़रूरी है।")
        }
    }

    val onCaptureCameraPhoto: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val startOrToggleVoiceOrb: () -> Unit = {
        if (continuousConversationActive || isFgListening) {
            SilentVoiceCaptureEngine.cancel()
            isSilentCaptureActive = false
            destroyFgRecognizer(true)
            viewModel.stopVoiceConversation()
        } else {
            if (isSpeaking) {
                viewModel.stopSpeaking()
            }
            val micGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val missingPerms = LeonRuntimePrefs.getMissingCorePermissions(context)
            val shouldAskOnce = !micGranted ||
                (!LeonRuntimePrefs.isOneTimePermissionsAsked(context) && missingPerms.isNotEmpty())
            if (shouldAskOnce) {
                LeonRuntimePrefs.setOneTimePermissionsAsked(context, true)
                oneTimeBatchPermLauncher.launch(
                    if (missingPerms.isNotEmpty()) missingPerms else arrayOf(Manifest.permission.RECORD_AUDIO)
                )
            } else {
                viewModel.prepareForegroundMicCapture()
                startVoiceCapture()
                viewModel.startPersistentVoiceConversation()
            }
        }
    }

    var showFeaturesSheet by remember { mutableStateOf(false) }

    LaunchedEffect(externalOrbTrigger) {
        if (externalOrbTrigger > 0) {
            startOrToggleVoiceOrb()
        }
    }

    if (showFeaturesSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFeaturesSheet = false },
            sheetState = sheetState,
            containerColor = Color(0xFF120D28),
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            FeaturesHubBottomSheetContent(
                alwaysReadyRunning = alwaysReadyRunning,
                isSignedIn = isSignedIn,
                signedInLabel = cloudSyncState.displayName.orEmpty()
                    .ifBlank { cloudSyncState.userEmail.orEmpty() }
                    .ifBlank { cloudSyncState.phoneNumber.orEmpty() },
                onToggleAlwaysReady = {
                    viewModel.toggleAlwaysReadyMode(!alwaysReadyRunning)
                },
                onOpenLogin = {
                    showFeaturesSheet = false
                    onOpenLogin()
                },
                onOpenControl = {
                    showFeaturesSheet = false
                    onOpenControl()
                },
                onOpenRadar = {
                    showFeaturesSheet = false
                    onOpenRadar()
                },
                onOpenCompass = {
                    showFeaturesSheet = false
                    onOpenLifeCompass()
                },
                onOpenOfflineVision = {
                    showFeaturesSheet = false
                    onOpenOfflineVision()
                },
                onOpenSocialPoster = {
                    showFeaturesSheet = false
                    onOpenCreateImage()
                },
                onOpenNews = {
                    showFeaturesSheet = false
                    onOpenNews()
                },
                onOpenCallAssistant = {
                    showFeaturesSheet = false
                    onOpenCallAssistant()
                },
                onOpenMemory = {
                    showFeaturesSheet = false
                    onOpenWrite()
                }
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .weight(1f)
        ) {
            // Top Bar: Menu Square + Centered ALI AI Title + Settings Square
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = { showFeaturesSheet = true },
                    color = Color(0xFF120C28).copy(alpha = 0.68f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFFA855F7).copy(alpha = 0.52f)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("hud_menu_button")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "Open Features Menu",
                            tint = Color(0xFFE2E8F0),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = Color(0xFFF8FAFC), fontWeight = FontWeight.Bold)) {
                                    append("ALI ")
                                }
                                withStyle(SpanStyle(color = Color(0xFF9F6EFF), fontWeight = FontWeight.Bold)) {
                                    append("AI")
                                }
                            },
                            fontFamily = OrbitronDisplayFont,
                            fontSize = 23.sp,
                            letterSpacing = 3.sp,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Verified AI Profile",
                            tint = ArcCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = if (ownerName.isNotBlank()) "YOUR AI • $ownerName" else "YOUR AI ASSISTANT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            letterSpacing = 2.6.sp
                        ),
                        color = Color(0xFFB6B0D6),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("hud_owner_badge")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onOpenLogin,
                        color = if (isSignedIn) EmeraldTelemetry.copy(alpha = 0.22f) else Color(0xFF120C28).copy(alpha = 0.68f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSignedIn) EmeraldTelemetry.copy(alpha = 0.85f) else ArcCyan.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hud_login_button")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = if (isSignedIn) Icons.Rounded.VerifiedUser else Icons.Rounded.Person,
                                contentDescription = if (isSignedIn) "ALI AI Account & Sync" else "Sign in with Google",
                                tint = if (isSignedIn) EmeraldTelemetry else ArcCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenSettings,
                        color = Color(0xFF120C28).copy(alpha = 0.68f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFFA855F7).copy(alpha = 0.52f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hud_settings_button")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Open Settings",
                                tint = Color(0xFFE2E8F0),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Hero Cosmic Profile + Overlapping Glowing Mic Orb + Tap to Talk + Dotted Waveform
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LeonOrbHeader(
                    orbState = if (isSpeaking) VoiceOrbState.SPEAKING else orbState,
                    isThinking = isThinking,
                    compactMode = false,
                    alwaysReadyRunning = alwaysReadyRunning,
                    continuousConversationActive = continuousConversationActive,
                    ownerName = ownerName,
                    onOrbClick = startOrToggleVoiceOrb,
                    modifier = Modifier.fillMaxSize()
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    AnimatedVisibility(visible = pendingConfirmation != null) {
                        pendingConfirmation?.let { pending ->
                            PendingConfirmationCard(
                                pending = pending,
                                onConfirm = { viewModel.confirmPendingAction() },
                                onCancel = { viewModel.cancelPendingAction() }
                            )
                        }
                    }

                    AnimatedVisibility(visible = pendingMemoryProposal != null) {
                        pendingMemoryProposal?.let { proposal ->
                            MemoryProposalCard(
                                proposal = proposal,
                                onApprove = { viewModel.approveMemoryProposal() },
                                onDismiss = { viewModel.dismissMemoryProposal() }
                            )
                        }
                    }

                    AnimatedVisibility(visible = latestHumanReflection != null) {
                        latestHumanReflection?.let { reflection ->
                            HumanReflectionInsightCard(
                                reflection = reflection,
                                onOpenCompass = {
                                    viewModel.openLifeCompassWithSeed(reflection.sourceQuery)
                                },
                                onDismiss = { viewModel.dismissHumanReflection() }
                            )
                        }
                    }
                }
            }

            // Pill Input Bar ("Ask me anything...")
            CommandInputDock(
                isThinking = isThinking,
                pendingPhotoBitmap = pendingPhotoBitmap,
                onPickPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onTakePhoto = onCaptureCameraPhoto,
                onConsumePhoto = { pendingPhotoBitmap = null },
                onSubmitText = { text, bitmap ->
                    if (bitmap != null) {
                        viewModel.analyzePhoto(bitmap, text)
                    } else {
                        viewModel.submitPrompt(text)
                    }
                }
            )

            // Three Quick Action Cards: Chat, Create Image, Write
            QuickFeatureCardsRow(
                onOpenChat = onOpenChat,
                onOpenCreateImage = onOpenCreateImage,
                onOpenWrite = onOpenWrite
            )

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun QuickFeatureCardsRow(
    onOpenChat: () -> Unit,
    onOpenCreateImage: () -> Unit,
    onOpenWrite: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QuickFeatureGlassCard(
            icon = Icons.Outlined.ChatBubbleOutline,
            iconBg = Color(0xFF0E2954).copy(alpha = 0.88f),
            iconTint = Color(0xFF38BDF8),
            glowColor = Color(0xFF3B82F6),
            borderColors = listOf(Color(0xFF60A5FA), Color(0xFF2563EB), Color(0xFF38BDF8)),
            cardBg = Color(0xFF0A142B).copy(alpha = 0.66f),
            title = "Chat",
            subtitle = "Get instant answers",
            testTag = "card_quick_chat",
            onClick = onOpenChat,
            modifier = Modifier.weight(1f)
        )
        QuickFeatureGlassCard(
            icon = Icons.Outlined.Image,
            iconBg = Color(0xFF261746).copy(alpha = 0.88f),
            iconTint = Color(0xFFF3E8FF),
            glowColor = Color(0xFFA855F7),
            borderColors = listOf(Color(0xFFE879F9), Color(0xFF9333EA), Color(0xFFC084FC)),
            cardBg = Color(0xFF140B29).copy(alpha = 0.66f),
            title = "Create Image",
            subtitle = "Photos & Vision AI",
            testTag = "card_quick_image",
            onClick = onOpenCreateImage,
            modifier = Modifier.weight(1f)
        )
        QuickFeatureGlassCard(
            icon = Icons.Outlined.Description,
            iconBg = Color(0xFF2C164D).copy(alpha = 0.88f),
            iconTint = Color(0xFFC084FC),
            glowColor = Color(0xFF9333EA),
            borderColors = listOf(Color(0xFFC084FC), Color(0xFF7C3AED), Color(0xFFA855F7)),
            cardBg = Color(0xFF130B29).copy(alpha = 0.66f),
            title = "Write",
            subtitle = "Notes, code, content",
            testTag = "card_quick_write",
            onClick = onOpenWrite,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuickFeatureGlassCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    glowColor: Color,
    borderColors: List<Color>,
    cardBg: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = cardBg,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.3.dp,
            brush = Brush.verticalGradient(colors = borderColors)
        ),
        modifier = modifier
            .drawWithCache {
                val auraBrush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = 0.24f),
                        Color.Transparent
                    )
                )
                onDrawBehind {
                    drawRoundRect(
                        brush = auraBrush,
                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                    )
                }
            }
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = 0.22f),
                            Color.Transparent
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(iconBg)
                        .border(1.dp, glowColor.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = EditorialSerifFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    ),
                    color = Color(0xFFF8FAFC),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = EditorialSerifFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = 10.sp
                    ),
                    color = Color(0xFFC4BFE0),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun FeaturesHubBottomSheetContent(
    alwaysReadyRunning: Boolean,
    isSignedIn: Boolean,
    signedInLabel: String,
    onToggleAlwaysReady: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenControl: () -> Unit,
    onOpenRadar: () -> Unit,
    onOpenCompass: () -> Unit,
    onOpenOfflineVision: () -> Unit,
    onOpenSocialPoster: () -> Unit,
    onOpenNews: () -> Unit,
    onOpenCallAssistant: () -> Unit,
    onOpenMemory: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "ALI AI Features",
            style = MaterialTheme.typography.titleLarge,
            color = ArcCyan,
            fontWeight = FontWeight.Bold
        )
        Surface(
            onClick = onOpenLogin,
            color = if (isSignedIn) EmeraldTelemetry.copy(alpha = 0.14f) else ArcCyan.copy(alpha = 0.12f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, if (isSignedIn) EmeraldTelemetry else ArcCyan.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("menu_login_item")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isSignedIn) Icons.Rounded.VerifiedUser else Icons.Rounded.Person,
                        contentDescription = null,
                        tint = if (isSignedIn) EmeraldTelemetry else ArcCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isSignedIn) {
                            "Signed in: ${signedInLabel.ifBlank { "Google Account" }}"
                        } else {
                            "Google Login & Cloud Account"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFFF1F5F9),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (isSignedIn) "Manage" else "Sign In",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSignedIn) EmeraldTelemetry else ArcCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Surface(
            onClick = onToggleAlwaysReady,
            color = if (alwaysReadyRunning) EmeraldTelemetry.copy(alpha = 0.16f) else Color(0xFF1C153A),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, if (alwaysReadyRunning) EmeraldTelemetry else NeuralViolet.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (alwaysReadyRunning) "Always-Ready \"Hey Ali\": ON" else "Always-Ready \"Hey Ali\": OFF",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (alwaysReadyRunning) EmeraldTelemetry else Color(0xFFF1F5F9),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (alwaysReadyRunning) "Tap to Pause" else "Tap to Enable",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArcCyan
                )
            }
        }

        val itemsList = listOf(
            Triple(Icons.Rounded.Bolt, "Control Deck & Routines", onOpenControl),
            Triple(Icons.Rounded.Radar, "Sixth Sense Radar", onOpenRadar),
            Triple(Icons.Rounded.Explore, "Sahi Raah Life Compass", onOpenCompass),
            Triple(Icons.Rounded.RemoveRedEye, "Offline Camera Vision AI", onOpenOfflineVision),
            Triple(Icons.Rounded.Share, "Social Poster & Image Studio", onOpenSocialPoster),
            Triple(Icons.Rounded.Newspaper, "Live Free News Hub", onOpenNews),
            Triple(Icons.Rounded.PhoneInTalk, "AI Call Receptionist", onOpenCallAssistant),
            Triple(Icons.Rounded.Psychology, "Memory & Notes Vault", onOpenMemory)
        )
        itemsList.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { (icon, title, action) ->
                    Surface(
                        onClick = action,
                        color = Color(0xFF191334),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.35f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = ArcCyan, modifier = Modifier.size(18.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF1F5F9),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
internal fun SuggestionsStrip(
    suggestions: List<String>,
    onSuggestionClick: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        suggestions.forEach { suggestion ->
            AssistChip(
                onClick = { onSuggestionClick(suggestion) },
                label = {
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = ArcCyan,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = HudSurface.copy(alpha = 0.72f),
                    labelColor = MaterialTheme.colorScheme.onSurface
                ),
                border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.45f))
            )
        }
    }
}

@Composable
private fun CommandInputDock(
    isThinking: Boolean,
    pendingPhotoBitmap: Bitmap?,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onConsumePhoto: () -> Unit,
    onSubmitText: (String, Bitmap?) -> Unit
) {
    var inputText by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(pendingPhotoBitmap) {
        if (pendingPhotoBitmap != null) {
            val caption = inputText.trim()
            inputText = ""
            onSubmitText(caption, pendingPhotoBitmap)
            onConsumePhoto()
        }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color.Transparent,
        unfocusedBorderColor = Color.Transparent,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent
    )

    Surface(
        color = Color(0xFF0E0820).copy(alpha = 0.72f),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFFC084FC),
                    Color(0xFF6366F1),
                    Color(0xFFA855F7),
                    Color(0xFFE879F9)
                )
            )
        ),
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .drawWithCache {
                val dockGlow = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF9333EA).copy(alpha = 0.24f),
                        Color(0xFF6366F1).copy(alpha = 0.16f),
                        Color(0xFFA855F7).copy(alpha = 0.24f)
                    )
                )
                onDrawBehind {
                    drawRoundRect(
                        brush = dockGlow,
                        cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx())
                    )
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onPickPhoto,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF251B48))
                    .testTag("photo_analyze_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Analyze gallery photo with ALI Vision",
                    tint = Color(0xFFA855F7)
                )
            }

            IconButton(
                onClick = onTakePhoto,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1A224B))
                    .testTag("hud_camera_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "Capture photo with camera for ALI Vision",
                    tint = ArcCyan
                )
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = "Ask me anything...",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = EditorialSerifFont,
                            fontStyle = FontStyle.Italic,
                            fontSize = 16.sp
                        ),
                        color = Color(0xFF9E97BE),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                keyboardOptions = remember { KeyboardOptions(imeAction = ImeAction.Send) },
                keyboardActions = remember {
                    KeyboardActions(
                        onSend = {
                            val trimmed = inputText.trim()
                            if (trimmed.isNotEmpty()) {
                                inputText = ""
                                onSubmitText(trimmed, null)
                            }
                        }
                    )
                },
                colors = textFieldColors,
                modifier = Modifier
                    .weight(1f)
                    .testTag("command_input")
            )

            val canSend = inputText.isNotBlank() && !isThinking
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .padding(2.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = if (canSend) {
                                listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9))
                            } else {
                                listOf(Color(0xFF6D48D8), Color(0xFF5333A6))
                            }
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty()) {
                            inputText = ""
                            onSubmitText(trimmed, null)
                        }
                    },
                    enabled = inputText.isNotBlank(),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("send_command_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send command to ALI AI",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LeonOrbHeader(
    orbState: VoiceOrbState,
    isThinking: Boolean,
    compactMode: Boolean,
    alwaysReadyRunning: Boolean,
    continuousConversationActive: Boolean,
    ownerName: String,
    onOrbClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "leon_orb")
    val rotationState: State<Float> = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isThinking) 2200 else 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_rotation"
    )
    val pulseState: State<Float> = infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    val effectiveState = if (isThinking) VoiceOrbState.PROCESSING else orbState
    val statusText = when (effectiveState) {
        VoiceOrbState.IDLE -> when {
            continuousConversationActive -> "Listening..."
            alwaysReadyRunning -> "Hey Ali Ready"
            else -> "Tap to Talk"
        }
        VoiceOrbState.WAKE_LISTENING -> if (continuousConversationActive) "Listening..." else "Hey Ali Ready"
        VoiceOrbState.ACTIVE_LISTENING -> "Listening..."
        VoiceOrbState.PROCESSING -> "Thinking..."
        VoiceOrbState.SPEAKING -> if (continuousConversationActive) {
            "Speaking • Speak to interrupt"
        } else {
            "Speaking..."
        }
    }

    if (!compactMode) {
        BoxWithConstraints(
            modifier = modifier.fillMaxSize()
        ) {
            val tightHeight = maxHeight < 290.dp
            val orbDiameter = if (tightHeight) 88.dp else 108.dp

            // Bottom-aligned Fiery Dragon Eye Talk Orb + "Tap to Talk" + Dotted Equalizer
            // Top area stays open so the full-bleed 9:16 blood moon, lightning & dragon eye shine through
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (tightHeight) 2.dp else 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (tightHeight) 3.dp else 6.dp)
            ) {
                VoiceOrbButton(
                    orbSize = orbDiameter,
                    rotationAngle = rotationState.value,
                    pulseScale = pulseState.value,
                    continuousConversationActive = continuousConversationActive ||
                        effectiveState == VoiceOrbState.ACTIVE_LISTENING,
                    isActiveWave = effectiveState != VoiceOrbState.IDLE || continuousConversationActive,
                    onOrbClick = onOrbClick
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = EditorialSerifFont,
                        fontStyle = FontStyle.Italic,
                        fontSize = if (tightHeight) 16.sp else 20.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = if (effectiveState == VoiceOrbState.ACTIVE_LISTENING || continuousConversationActive) {
                        EmeraldTelemetry
                    } else {
                        Color(0xFFF1F5F9)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Dotted equalizer waveform matching the screenshot
                DottedEqualizerLine(
                    pulseScale = pulseState.value,
                    isActive = effectiveState != VoiceOrbState.IDLE || continuousConversationActive
                )
            }
        }
        return
    }

    Surface(
        color = HudSurface.copy(alpha = 0.72f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VoiceOrbButton(
                orbSize = 48.dp,
                rotationAngle = rotationState.value,
                pulseScale = pulseState.value,
                continuousConversationActive = continuousConversationActive,
                isActiveWave = effectiveState != VoiceOrbState.IDLE || continuousConversationActive,
                onOrbClick = onOrbClick
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ALI AI",
                    style = MaterialTheme.typography.titleSmall,
                    color = ArcCyan,
                    fontWeight = FontWeight.Bold
                )
                if (ownerName.isNotBlank()) {
                    Text(
                        text = "CREATOR: $ownerName",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldTelemetry,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("hud_owner_badge")
                    )
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (effectiveState == VoiceOrbState.ACTIVE_LISTENING || continuousConversationActive) {
                        EmeraldTelemetry
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            trailingContent?.invoke()
        }
    }
}

@Composable
private fun DottedEqualizerLine(
    pulseScale: Float,
    isActive: Boolean
) {
    Box(
        modifier = Modifier
            .size(width = 188.dp, height = 14.dp)
            .drawWithCache {
                val dotColor = if (isActive) ArcCyan else Color(0xFF7B6AA8)
                val accentColor = if (isActive) EmeraldTelemetry else Color(0xFFA78BFA)
                onDrawBehind {
                    val count = 27
                    val step = size.width / (count - 1).coerceAtLeast(1)
                    val cy = size.height / 2f
                    val mult = if (isActive) (0.7f + (pulseScale - 0.90f) * 4f) else 1f
                    for (i in 0 until count) {
                        val x = i * step
                        val isBar = (i == 3 || i == 13 || i == 23)
                        if (isBar) {
                            val halfH = (5.dp.toPx() * mult).coerceAtMost(cy)
                            drawLine(
                                color = accentColor,
                                start = Offset(x, cy - halfH),
                                end = Offset(x, cy + halfH),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        } else {
                            drawCircle(
                                color = dotColor.copy(alpha = 0.72f),
                                radius = 1.4.dp.toPx(),
                                center = Offset(x, cy)
                            )
                        }
                    }
                }
            }
    )
}

@Composable
private fun VoiceOrbButton(
    orbSize: androidx.compose.ui.unit.Dp,
    @Suppress("UNUSED_PARAMETER") rotationAngle: Float,
    pulseScale: Float,
    continuousConversationActive: Boolean,
    isActiveWave: Boolean = false,
    onOrbClick: () -> Unit
) {
    val accessibilityLabel = if (continuousConversationActive) {
        "Stop continuous voice conversation"
    } else {
        "Start ALI AI Voice Command"
    }
    val activeScale = if (isActiveWave || continuousConversationActive) {
        0.98f + (pulseScale - 0.90f) * 0.45f
    } else {
        1f
    }

    Box(
        modifier = Modifier
            .size(orbSize)
            .clip(CircleShape)
            .clickable(onClick = onOrbClick)
            .semantics { contentDescription = accessibilityLabel }
            .drawWithCache {
                val glowPrimary = if (continuousConversationActive) EmeraldTelemetry else Color(0xFFFF6B00)
                val glowSecondary = if (continuousConversationActive) ArcCyan else Color(0xFFDC2626)
                val outerGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        glowPrimary.copy(alpha = if (isActiveWave || continuousConversationActive) 0.44f else 0.24f),
                        glowSecondary.copy(alpha = 0.16f),
                        Color.Transparent
                    )
                )
                onDrawBehind {
                    drawCircle(
                        brush = outerGlowBrush,
                        radius = (size.minDimension / 2f) * pulseScale
                    )
                }
            }
            .testTag("voice_orb_button"),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_ali_fiery_eye_orb),
            contentDescription = accessibilityLabel,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = activeScale
                    scaleY = activeScale
                }
        )
    }
}

@Composable
private fun PendingConfirmationCard(
    pending: PendingConfirmation,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AmberCaution.copy(alpha = 0.14f)),
        border = BorderStroke(1.dp, AmberCaution),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = AmberCaution)
                Text(
                    text = "Security Confirmation Required",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmberCaution
                )
            }
            Text(
                text = pending.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTelemetry, contentColor = DeepObsidian),
                    modifier = Modifier.weight(1f).testTag("confirm_sensitive_action")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Confirm")
                }
                OutlinedButton(
                    onClick = onCancel,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f).testTag("cancel_sensitive_action")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun MemoryProposalCard(
    proposal: MemoryProposal,
    onApprove: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NeuralViolet.copy(alpha = 0.16f)),
        border = BorderStroke(1.dp, NeuralViolet),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Psychology, contentDescription = null, tint = ArcCyan)
                Text(
                    text = "Save to ALI Long-Term Memory?",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "${proposal.key}: ${proposal.value}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onApprove,
                    colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = DeepObsidian),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Approve & Remember")
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Dismiss")
                }
            }
        }
    }
}

@Composable
private fun HumanReflectionInsightCard(
    reflection: HumanReflectionBanner,
    onOpenCompass: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = EmeraldTelemetry.copy(alpha = 0.10f)),
        border = BorderStroke(1.dp, EmeraldTelemetry.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag("hud_wisdom_insight_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = null,
                        tint = EmeraldTelemetry,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "सही राह • ${reflection.emotionalTone}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldTelemetry,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("hud_wisdom_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss Sahi Raah Insight",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (reflection.innerThought.isNotBlank()) {
                Text(
                    text = reflection.innerThought,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (reflection.rightPathAdvice.isNotBlank()) {
                Text(
                    text = reflection.rightPathAdvice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onOpenCompass,
                    modifier = Modifier.testTag("hud_wisdom_open_compass_button")
                ) {
                    Text("Open Sahi Raah Compass", color = ArcCyan, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
