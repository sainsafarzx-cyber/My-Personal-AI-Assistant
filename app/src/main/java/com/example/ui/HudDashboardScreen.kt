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
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.TextButton
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LeonRuntimePrefs
import com.example.data.AssistantLanguage
import com.example.data.ConversationMessage
import com.example.data.DeviceTelemetry
import com.example.data.HumanReflectionBanner
import com.example.data.MemoryProposal
import com.example.data.PendingConfirmation
import com.example.data.UiState
import com.example.service.VoiceOrbState
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EmeraldTelemetry
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.NeuralViolet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

@Composable
fun HudDashboardScreen(
    viewModel: LeonViewModel,
    onOpenNews: () -> Unit = {},
    onOpenOfflineVision: () -> Unit = {},
    onOpenSocialPoster: () -> Unit = {},
    onOpenLifeCompass: () -> Unit = {},
    onOpenCallAssistant: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val alwaysReadyRunning by viewModel.alwaysReadyRunning.collectAsStateWithLifecycle()
    val continuousConversationActive by viewModel.continuousConversationActive.collectAsStateWithLifecycle()
    val musicPlaying by viewModel.musicPlaying.collectAsStateWithLifecycle()
    val voiceRepliesEnabled by viewModel.voiceRepliesEnabled.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val prefsState by viewModel.preferencesState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val pendingMemoryProposal by viewModel.pendingMemoryProposal.collectAsStateWithLifecycle()
    val latestHumanReflection by viewModel.latestHumanReflection.collectAsStateWithLifecycle()
    val callReceptionistState by viewModel.callReceptionistState.collectAsStateWithLifecycle()

    val prefs = (prefsState as? UiState.Success)?.data
    val lockScreenModeEnabled = prefs?.lockScreenModeEnabled ?: true
    val ownerName = prefs?.ownerName.orEmpty().trim()

    val listState = rememberLazyListState()
    var pendingPhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val preferredLocaleTag = prefs?.let { AssistantLanguage.fromCode(it.defaultLanguage).localeTag } ?: "hi-IN"
    val latestPreferredLocaleTag by rememberUpdatedState(preferredLocaleTag)
    val latestInternetConnected by rememberUpdatedState(telemetry.internetConnected)
    val latestContinuousActive by rememberUpdatedState(continuousConversationActive)
    val latestAlwaysReadyRunning by rememberUpdatedState(alwaysReadyRunning)
    val latestPendingConfirmation by rememberUpdatedState(pendingConfirmation)

    var fgRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var isFgListening by remember { mutableStateOf(false) }
    var consecutiveRecErrors by remember { mutableStateOf(0) }
    val latestIsFgListening by rememberUpdatedState(isFgListening)

    val destroyFgRecognizer: () -> Unit = {
        runCatching {
            fgRecognizer?.cancel()
            fgRecognizer?.destroy()
        }
        fgRecognizer = null
        isFgListening = false
    }

    DisposableEffect(Unit) {
        onDispose {
            destroyFgRecognizer()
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
        destroyFgRecognizer()
        viewModel.prepareForegroundMicCapture()
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, latestPreferredLocaleTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, latestPreferredLocaleTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            if (preferOffline || !latestInternetConnected) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            putExtra(RecognizerIntent.EXTRA_PROMPT, "बोलिए बॉस — अली (ALI AI) सुन रहा है...")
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

    fun startRecognizerSession(preferOffline: Boolean) {
        val canOnDevice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        val canStandard = SpeechRecognizer.isRecognitionAvailable(context)

        if (!canStandard && !canOnDevice) {
            launchSpeechIntentFallback(preferOffline || !latestInternetConnected)
            return
        }

        val effectiveOffline = preferOffline || !canStandard
        // Always destroy any previous SpeechRecognizer instance to prevent OEM ERROR_CLIENT/busy hangs
        destroyFgRecognizer()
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
                    viewModel.updateForegroundOrbListening(VoiceOrbState.ACTIVE_LISTENING, "")
                }

                override fun onBeginningOfSpeech() {
                    isFgListening = true
                }

                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isFgListening = false
                }

                override fun onError(error: Int) {
                    destroyFgRecognizer()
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
                                startRecognizerSession(preferOffline = true)
                            } else if (!latestContinuousActive) {
                                launchSpeechIntentFallback(true)
                            } else {
                                consecutiveRecErrors += 1
                                viewModel.finishForegroundMicCapture(capturedTranscript = false)
                                if (consecutiveRecErrors >= 2) {
                                    consecutiveRecErrors = 0
                                    viewModel.setContinuousConversationActive(false)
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
                    destroyFgRecognizer()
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
                if (effectiveOffline || !latestInternetConnected) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
            isFgListening = true
            created.startListening(listenIntent)
            true
        }.getOrDefault(false)

        if (!started) {
            destroyFgRecognizer()
            if (!effectiveOffline) {
                startRecognizerSession(preferOffline = true)
            } else {
                launchSpeechIntentFallback(true)
            }
        }
    }

    val startVoiceCapture: () -> Unit = {
        if (isFgListening) {
            isFgListening = false
            runCatching { fgRecognizer?.stopListening() }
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

        // Let speaker output settle so LEON never triggers itself from echo
        delay(550L)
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

        val vadResult = withContext(Dispatchers.IO) {
            val sampleRate = 16_000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            var recorder: AudioRecord? = null
            var initOk = false
            var speechDetected = false
            try {
                @Suppress("MissingPermission")
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
                if (recorder.state == AudioRecord.STATE_INITIALIZED) {
                    initOk = true
                    recorder.startRecording()
                    val frame = ShortArray(800)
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
                            var sumSq = 0.0
                            for (i in 0 until read) {
                                val s = frame[i].toDouble()
                                sumSq += s * s
                            }
                            val rms = sqrt(sumSq / read)
                            if (rms > 750.0) {
                                consecutiveHotFrames++
                                if (consecutiveHotFrames >= 2) {
                                    speechDetected = true
                                    break
                                }
                            } else {
                                consecutiveHotFrames = 0
                            }
                        } else {
                            delay(60L)
                        }
                    }
                }
            } catch (_: Exception) {
                // AudioRecord unavailable
            } finally {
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
            startRecognizerSession(preferOffline = !latestInternetConnected)
        } else if (isActive && !recorderInitOk && latestContinuousActive && !latestAlwaysReadyRunning) {
            viewModel.setContinuousConversationActive(false)
            viewModel.reportError("कंटीन्यूअस माइक शुरू नहीं हो सका — दुबारा Voice Orb दबाएं।")
        }
    }

    var pendingVoiceStartMode by remember { mutableStateOf("orb") }

    val oneTimeBatchPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        LeonRuntimePrefs.setOneTimePermissionsAsked(context, true)
        viewModel.refreshTelemetry()
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            if (pendingVoiceStartMode == "orb") {
                viewModel.startPersistentVoiceConversation()
                startVoiceCapture()
            } else {
                viewModel.toggleAlwaysReadyMode(true)
            }
        } else {
            viewModel.reportError("वॉइस चलाने के लिए कम से कम Microphone परमिशन देना ज़रूरी है।")
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val maxDim = maxOf(info.size.width, info.size.height)
                        if (maxDim > 1280) {
                            val scale = 1280f / maxDim.toFloat()
                            decoder.setTargetSize(
                                (info.size.width * scale).toInt().coerceAtLeast(1),
                                (info.size.height * scale).toInt().coerceAtLeast(1)
                            )
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val decoded = MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                    val maxDim = maxOf(decoded.width, decoded.height)
                    if (maxDim > 1280) {
                        val scale = 1280f / maxDim.toFloat()
                        Bitmap.createScaledBitmap(
                            decoded,
                            (decoded.width * scale).toInt().coerceAtLeast(1),
                            (decoded.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else {
                        decoded
                    }
                }
                pendingPhotoBitmap = rawBitmap
            } catch (e: Exception) {
                viewModel.reportError(e.localizedMessage ?: "Unable to open selected photo.")
            }
        }
    }

    val messages = (conversationsState as? UiState.Success)?.data ?: emptyList()
    val lastMessageId = messages.lastOrNull()?.id

    LaunchedEffect(lastMessageId, isThinking) {
        if (messages.isNotEmpty()) {
            val targetIdx = if (isThinking) messages.size else messages.lastIndex
            listState.animateScrollToItem(targetIdx)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .weight(1f)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            TelemetryRibbon(
                telemetry = telemetry,
                alwaysReadyRunning = alwaysReadyRunning,
                musicPlaying = musicPlaying,
                voiceRepliesEnabled = voiceRepliesEnabled,
                isSpeaking = isSpeaking,
                onVoiceToggle = {
                    if (isSpeaking) viewModel.stopSpeaking() else viewModel.toggleVoiceReplies()
                },
                onToggleInternet = {
                    viewModel.openDeviceShortcut(
                        com.example.data.ActionType.TOGGLE_INTERNET,
                        payload = if (telemetry.internetConnected) "off" else "on"
                    )
                },
                onOpenNews = onOpenNews,
                onOpenOfflineVision = onOpenOfflineVision,
                onOpenSocialPoster = onOpenSocialPoster,
                onOpenLifeCompass = onOpenLifeCompass,
                callReceptionistActive = callReceptionistState.config.enabled,
                onOpenCallAssistant = onOpenCallAssistant,
                onMusicToggle = { viewModel.toggleMusic() },
                onEmergencyStop = { viewModel.emergencyStop() }
            )

            Spacer(modifier = Modifier.height(10.dp))

            LeonOrbHeader(
                orbState = if (isSpeaking) VoiceOrbState.SPEAKING else orbState,
                isThinking = isThinking,
                compactMode = messages.isNotEmpty() || isThinking,
                partialTranscript = partialTranscript,
                alwaysReadyRunning = alwaysReadyRunning,
                continuousConversationActive = continuousConversationActive,
                lockScreenModeEnabled = lockScreenModeEnabled,
                ownerName = ownerName,
                onOrbClick = {
                    if (continuousConversationActive || isFgListening) {
                        destroyFgRecognizer()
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
                            pendingVoiceStartMode = "orb"
                            oneTimeBatchPermLauncher.launch(
                                if (missingPerms.isNotEmpty()) missingPerms else arrayOf(Manifest.permission.RECORD_AUDIO)
                            )
                        } else {
                            viewModel.startPersistentVoiceConversation()
                            startVoiceCapture()
                        }
                    }
                },
                onToggleAlwaysReady = { enable ->
                    if (enable) {
                        val micGranted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        val missingPerms = LeonRuntimePrefs.getMissingCorePermissions(context)
                        val shouldAskOnce = !micGranted ||
                            (!LeonRuntimePrefs.isOneTimePermissionsAsked(context) && missingPerms.isNotEmpty())
                        if (shouldAskOnce) {
                            LeonRuntimePrefs.setOneTimePermissionsAsked(context, true)
                            pendingVoiceStartMode = "always_ready"
                            oneTimeBatchPermLauncher.launch(
                                if (missingPerms.isNotEmpty()) missingPerms else arrayOf(Manifest.permission.RECORD_AUDIO)
                            )
                        } else {
                            viewModel.toggleAlwaysReadyMode(true)
                        }
                    } else {
                        viewModel.toggleAlwaysReadyMode(false)
                    }
                }
            )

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

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (conversationsState) {
                    is UiState.Loading -> {
                        Box(
                            contentAlignment = Alignment.BottomCenter,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        ) {
                            EmptyLeonWelcomeCard(
                                ownerName = ownerName,
                                onWakePhraseClick = { viewModel.submitPrompt("Hey Ali") }
                            )
                        }
                    }

                    is UiState.Error -> {
                        val err = (conversationsState as UiState.Error).message
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (messages.isEmpty() && !isThinking) {
                            Box(
                                contentAlignment = Alignment.BottomCenter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                EmptyLeonWelcomeCard(
                                    ownerName = ownerName,
                                    onWakePhraseClick = { viewModel.submitPrompt("Hey Ali") }
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = messages,
                                    key = { it.id },
                                    contentType = { "chat_msg" }
                                ) { msg ->
                                    ConversationBubble(
                                        message = msg,
                                        onSpeakClick = { viewModel.speakMessage(msg.text, msg.language) }
                                    )
                                }
                                if (isThinking) {
                                    item(
                                        key = "ali_thinking_indicator",
                                        contentType = "thinking"
                                    ) {
                                        AliThinkingBubble(
                                            onCancelClick = { viewModel.cancelActiveRequest() }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Smart suggestions strip
            SuggestionsStrip(
                suggestions = suggestions,
                onSuggestionClick = { viewModel.submitPrompt(it) }
            )

            // Isolated Command Input Dock so keystrokes never recompose the chat list or orb
            CommandInputDock(
                isThinking = isThinking,
                pendingPhotoBitmap = pendingPhotoBitmap,
                onPickPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onConsumePhoto = { pendingPhotoBitmap = null },
                onSubmitText = { text, bitmap ->
                    if (bitmap != null) {
                        viewModel.analyzePhoto(bitmap, text)
                    } else {
                        viewModel.submitPrompt(text)
                    }
                }
            )
        }
    }
}

@Composable
private fun SuggestionsStrip(
    suggestions: List<String>,
    onSuggestionClick: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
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
        focusedBorderColor = NeuralViolet,
        unfocusedBorderColor = NeuralViolet.copy(alpha = 0.45f),
        focusedContainerColor = HudSurface.copy(alpha = 0.76f),
        unfocusedContainerColor = HudSurface.copy(alpha = 0.70f)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = onPickPhoto,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(HudSurface.copy(alpha = 0.76f))
                .testTag("photo_analyze_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.ImageSearch,
                contentDescription = "Analyze photo with ALI Vision",
                tint = ArcCyan
            )
        }

        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            placeholder = {
                Text(
                    text = "बोलें या टाइप करें (Hindi / English / Hinglish)...",
                    style = MaterialTheme.typography.bodyMedium,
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
            shape = RoundedCornerShape(24.dp),
            colors = textFieldColors,
            modifier = Modifier
                .weight(1f)
                .testTag("command_input")
        )

        val canSend = inputText.isNotBlank()
        IconButton(
            onClick = {
                val trimmed = inputText.trim()
                if (trimmed.isNotEmpty()) {
                    inputText = ""
                    onSubmitText(trimmed, null)
                }
            },
            enabled = canSend,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (canSend) ArcCyan else HudSurfaceElevated)
                .testTag("send_command_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = "Send command to ALI AI",
                tint = if (canSend) DeepObsidian else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TelemetryRibbon(
    telemetry: DeviceTelemetry,
    alwaysReadyRunning: Boolean,
    musicPlaying: Boolean,
    voiceRepliesEnabled: Boolean,
    isSpeaking: Boolean,
    onVoiceToggle: () -> Unit,
    onToggleInternet: () -> Unit,
    onOpenNews: () -> Unit,
    onOpenOfflineVision: () -> Unit,
    onOpenSocialPoster: () -> Unit,
    onOpenLifeCompass: () -> Unit,
    callReceptionistActive: Boolean,
    onOpenCallAssistant: () -> Unit,
    onMusicToggle: () -> Unit,
    onEmergencyStop: () -> Unit
) {
    Surface(
        color = HudSurface.copy(alpha = 0.68f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.40f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
            ) {
                TelemetryChip(
                    icon = Icons.Rounded.BatteryFull,
                    label = "${telemetry.batteryPercent}%",
                    active = true
                )
                Surface(
                    onClick = onToggleInternet,
                    color = if (telemetry.internetConnected) ArcCyan.copy(alpha = 0.14f) else HudSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (telemetry.internetConnected) ArcCyan.copy(alpha = 0.6f) else HudBorder
                    ),
                    modifier = Modifier.testTag("hud_internet_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = "Toggle Internet ON or OFF",
                            tint = if (telemetry.internetConnected) ArcCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (telemetry.internetConnected) "Net ON" else "Net OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (telemetry.internetConnected) ArcCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    onClick = onOpenOfflineVision,
                    color = EmeraldTelemetry.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EmeraldTelemetry.copy(alpha = 0.65f)),
                    modifier = Modifier.testTag("hud_offline_vision_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RemoveRedEye,
                            contentDescription = "Open Offline Camera Object Vision",
                            tint = EmeraldTelemetry,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Eye AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldTelemetry,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    onClick = onOpenSocialPoster,
                    color = NeuralViolet.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.65f)),
                    modifier = Modifier.testTag("hud_social_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Open Social Story & Video Auto-Poster",
                            tint = ArcCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Social",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    onClick = onOpenLifeCompass,
                    color = EmeraldTelemetry.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EmeraldTelemetry.copy(alpha = 0.65f)),
                    modifier = Modifier.testTag("hud_compass_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = "Open Sahi Raah Life Compass",
                            tint = EmeraldTelemetry,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Sahi Raah",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldTelemetry,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    onClick = onOpenCallAssistant,
                    color = if (callReceptionistActive) EmeraldTelemetry.copy(alpha = 0.16f) else ArcCyan.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (callReceptionistActive) EmeraldTelemetry.copy(alpha = 0.75f) else ArcCyan.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.testTag("hud_call_assistant_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneInTalk,
                            contentDescription = "Open AI Call Receptionist",
                            tint = if (callReceptionistActive) EmeraldTelemetry else ArcCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (callReceptionistActive) "Call AI ON" else "Call AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (callReceptionistActive) EmeraldTelemetry else ArcCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                TelemetryChip(
                    icon = Icons.Rounded.Bluetooth,
                    label = if (telemetry.bluetoothEnabled) "BT" else "Off",
                    active = telemetry.bluetoothEnabled
                )
                if (telemetry.flashlightOn) {
                    TelemetryChip(
                        icon = Icons.Rounded.FlashlightOn,
                        label = "Torch",
                        active = true
                    )
                }
                Surface(
                    onClick = onVoiceToggle,
                    color = if (voiceRepliesEnabled) ArcCyan.copy(alpha = 0.16f) else HudSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (voiceRepliesEnabled) ArcCyan else HudBorder),
                    modifier = Modifier.testTag("hud_voice_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (voiceRepliesEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = if (voiceRepliesEnabled) "Voice replies ON" else "Voice replies muted",
                            tint = if (voiceRepliesEnabled) ArcCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isSpeaking) "Speaking" else if (voiceRepliesEnabled) "Voice" else "Muted",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (voiceRepliesEnabled) ArcCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    onClick = onOpenNews,
                    color = HudSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("hud_news_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Newspaper,
                            contentDescription = "Open Live News Hub",
                            tint = ArcCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "News",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan
                        )
                    }
                }
                if (musicPlaying) {
                    Surface(
                        onClick = onMusicToggle,
                        color = EmeraldTelemetry.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EmeraldTelemetry),
                        modifier = Modifier.testTag("hud_music_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = "Music playing — tap to pause",
                                tint = EmeraldTelemetry,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Music",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldTelemetry
                            )
                        }
                    }
                }
            }

            Surface(
                color = if (alwaysReadyRunning) MaterialTheme.colorScheme.error.copy(alpha = 0.2f) else HudSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (alwaysReadyRunning) MaterialTheme.colorScheme.error else HudBorder
                ),
                modifier = Modifier
                    .clickable(onClick = onEmergencyStop)
                    .testTag("emergency_stop_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.StopCircle,
                        contentDescription = "Emergency Stop",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "STOP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) ArcCyan else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LeonOrbHeader(
    orbState: VoiceOrbState,
    isThinking: Boolean,
    compactMode: Boolean,
    partialTranscript: String,
    alwaysReadyRunning: Boolean,
    continuousConversationActive: Boolean,
    lockScreenModeEnabled: Boolean,
    ownerName: String,
    onOrbClick: () -> Unit,
    onToggleAlwaysReady: (Boolean) -> Unit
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
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    val effectiveState = if (isThinking) VoiceOrbState.PROCESSING else orbState
    val statusText = when (effectiveState) {
        VoiceOrbState.IDLE -> when {
            continuousConversationActive -> "CONTINUOUS ON — बोलिए (TAP ORB TO STOP)"
            alwaysReadyRunning -> "HEY ALI READY"
            else -> "TAP ORB TO SPEAK"
        }
        VoiceOrbState.WAKE_LISTENING -> if (continuousConversationActive) {
            "CONTINUOUS ON — बोलिए (TAP ORB TO STOP)"
        } else {
            "LISTENING: \"HEY ALI\""
        }
        VoiceOrbState.ACTIVE_LISTENING -> if (continuousConversationActive) {
            "CONTINUOUS ON — बोलिए (TAP ORB TO STOP)"
        } else {
            "LISTENING BOSS..."
        }
        VoiceOrbState.PROCESSING -> "ALI AI THINKING..."
        VoiceOrbState.SPEAKING -> "ALI AI SPEAKING..."
    }

    if (!compactMode) {
        Surface(
            color = HudSurface.copy(alpha = 0.65f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.52f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_ali_top_hero_1795870496530),
                    contentDescription = "ALI AI Companion Portrait",
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    DeepObsidian.copy(alpha = 0.56f),
                                    Color.Transparent,
                                    DeepObsidian.copy(alpha = 0.90f)
                                )
                            )
                        )
                )

                // Top header bar: ALI AI branding + 24/7 toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "अली • ALI AI",
                            style = MaterialTheme.typography.titleLarge,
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
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            onClick = { onToggleAlwaysReady(!alwaysReadyRunning) },
                            color = if (alwaysReadyRunning) EmeraldTelemetry.copy(alpha = 0.24f) else HudSurfaceElevated.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (alwaysReadyRunning) EmeraldTelemetry else NeuralViolet.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("hud_always_ready_toggle")
                        ) {
                            Text(
                                text = if (alwaysReadyRunning) "24/7 ON" else "24/7 OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (alwaysReadyRunning) EmeraldTelemetry else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                        if (alwaysReadyRunning && lockScreenModeEnabled) {
                            Text(
                                text = "LOCK SAFE",
                                style = MaterialTheme.typography.labelSmall,
                                color = ArcCyan,
                                modifier = Modifier.testTag("hud_lock_ready_badge")
                            )
                        }
                    }
                }

                // Bottom-center glowing Voice Orb & status over hero portrait
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp, start = 12.dp, end = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    VoiceOrbButton(
                        orbSize = 64.dp,
                        rotationAngle = rotationState.value,
                        pulseScale = pulseState.value,
                        continuousConversationActive = continuousConversationActive,
                        onOrbClick = onOrbClick
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (effectiveState == VoiceOrbState.ACTIVE_LISTENING || continuousConversationActive) {
                            EmeraldTelemetry
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (partialTranscript.isNotBlank()) {
                        Text(
                            text = "\"$partialTranscript\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = ArcCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        return
    }

    Surface(
        color = HudSurface.copy(alpha = 0.64f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.48f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_ali_top_hero_1795870496530),
                contentDescription = "ALI AI Companion Portrait",
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, NeuralViolet.copy(alpha = 0.8f), CircleShape)
            )

            VoiceOrbButton(
                orbSize = 58.dp,
                rotationAngle = rotationState.value,
                pulseScale = pulseState.value,
                continuousConversationActive = continuousConversationActive,
                onOrbClick = onOrbClick
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "अली • ALI AI",
                    style = MaterialTheme.typography.titleMedium,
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
                    style = MaterialTheme.typography.labelMedium,
                    color = if (effectiveState == VoiceOrbState.ACTIVE_LISTENING || continuousConversationActive) {
                        EmeraldTelemetry
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (partialTranscript.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "\"$partialTranscript\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = { onToggleAlwaysReady(!alwaysReadyRunning) },
                    color = if (alwaysReadyRunning) EmeraldTelemetry.copy(alpha = 0.18f) else HudSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (alwaysReadyRunning) EmeraldTelemetry else HudBorder),
                    modifier = Modifier.testTag("hud_always_ready_toggle")
                ) {
                    Text(
                        text = if (alwaysReadyRunning) "24/7 ON" else "24/7 OFF",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (alwaysReadyRunning) EmeraldTelemetry else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
                if (alwaysReadyRunning && lockScreenModeEnabled) {
                    Text(
                        text = "LOCK SAFE",
                        style = MaterialTheme.typography.labelSmall,
                        color = ArcCyan,
                        modifier = Modifier.testTag("hud_lock_ready_badge")
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceOrbButton(
    orbSize: androidx.compose.ui.unit.Dp,
    rotationAngle: Float,
    pulseScale: Float,
    continuousConversationActive: Boolean,
    onOrbClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(orbSize)
            .clip(CircleShape)
            .clickable(onClick = onOrbClick)
            .drawWithCache {
                val radialBrush = Brush.radialGradient(
                    colors = listOf(
                        NeuralViolet.copy(alpha = 0.50f),
                        ArcCyan.copy(alpha = 0.22f),
                        Color.Transparent
                    )
                )
                val arcStroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                val innerStroke = Stroke(width = 1.5.dp.toPx())
                val centerOffset = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = (size.minDimension / 2f) * 0.88f

                onDrawBehind {
                    val r = baseRadius * pulseScale
                    drawCircle(brush = radialBrush, radius = r)
                    rotate(rotationAngle) {
                        drawArc(
                            color = ArcCyan,
                            startAngle = 0f,
                            sweepAngle = 110f,
                            useCenter = false,
                            style = arcStroke
                        )
                        drawArc(
                            color = NeuralViolet,
                            startAngle = 180f,
                            sweepAngle = 110f,
                            useCenter = false,
                            style = arcStroke
                        )
                    }
                    drawCircle(
                        color = ArcCyan.copy(alpha = 0.55f),
                        radius = r * 0.54f,
                        style = innerStroke,
                        center = centerOffset
                    )
                }
            }
            .testTag("voice_orb_button")
    ) {
        Icon(
            imageVector = Icons.Rounded.Mic,
            contentDescription = if (continuousConversationActive) {
                "Stop continuous voice conversation"
            } else {
                "Activate ALI AI Voice Command"
            },
            tint = if (continuousConversationActive) EmeraldTelemetry else ArcCyan,
            modifier = Modifier.size(26.dp)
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

@Composable
private fun EmptyLeonWelcomeCard(
    ownerName: String,
    onWakePhraseClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudSurface.copy(alpha = 0.68f)),
        border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.48f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (ownerName.isNotBlank()) {
                    "“जी $ownerName बॉस! बताइए, मैं आपकी क्या मदद कर सकता हूँ?”"
                } else {
                    "“जी बॉस! बताइए, मैं आपकी क्या मदद कर सकता हूँ?”"
                },
                style = MaterialTheme.typography.titleLarge,
                color = ArcCyan
            )
            if (ownerName.isNotBlank()) {
                Surface(
                    color = EmeraldTelemetry.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EmeraldTelemetry.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Built & Personalized Forever by $ownerName",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldTelemetry,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            Text(
                text = "Speak or type in Hindi, English, or Hinglish. Tell ALI something once (\"हमेशा याद रखो...\" or \"मेरा नाम ... है\") and it remembers forever!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onWakePhraseClick,
                colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = DeepObsidian)
            ) {
                Text("Test \"Hey Ali\"")
            }
        }
    }
}

private val UserBubbleShape = RoundedCornerShape(
    topStart = 18.dp,
    topEnd = 18.dp,
    bottomStart = 18.dp,
    bottomEnd = 4.dp
)

private val ModelBubbleShape = RoundedCornerShape(
    topStart = 18.dp,
    topEnd = 18.dp,
    bottomStart = 4.dp,
    bottomEnd = 18.dp
)

private val UserBubbleBg = NeuralViolet.copy(alpha = 0.25f)
private val UserBubbleBorder = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.55f))
private val ModelBubbleBorder = BorderStroke(1.dp, HudBorder)

@Composable
private fun ConversationBubble(
    message: ConversationMessage,
    onSpeakClick: () -> Unit
) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) UserBubbleBg else HudSurface.copy(alpha = 0.78f),
            shape = if (isUser) UserBubbleShape else ModelBubbleShape,
            border = if (isUser) UserBubbleBorder else BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.42f)),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 14.dp,
                    top = 10.dp,
                    bottom = 10.dp,
                    end = if (isUser) 14.dp else 4.dp
                ),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = if (isUser) "BOSS" else "ALI AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) MaterialTheme.colorScheme.onSecondaryContainer else ArcCyan
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (message.actionSummary.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "ACTION: ${message.actionSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldTelemetry
                        )
                    }
                }
                if (!isUser) {
                    IconButton(
                        onClick = onSpeakClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("bubble_speak_button_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Speak ALI AI reply aloud",
                            tint = ArcCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AliThinkingBubble(onCancelClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            color = HudSurface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp),
            border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    color = ArcCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "ALI AI सोच रही है...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ArcCyan
                )
                TextButton(
                    onClick = onCancelClick,
                    modifier = Modifier.testTag("cancel_thinking_button")
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
