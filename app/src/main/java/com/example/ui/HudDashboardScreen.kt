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
import com.example.audio.SilentSpeechAudioGate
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.TextButton
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val alwaysReadyRunning by viewModel.alwaysReadyRunning.collectAsStateWithLifecycle()
    val continuousConversationActive by viewModel.continuousConversationActive.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val prefsState by viewModel.preferencesState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val pendingMemoryProposal by viewModel.pendingMemoryProposal.collectAsStateWithLifecycle()
    val latestHumanReflection by viewModel.latestHumanReflection.collectAsStateWithLifecycle()

    val prefs = (prefsState as? UiState.Success)?.data
    val ownerName = prefs?.ownerName.orEmpty().trim()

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
        if (isFgListening || fgRecognizer != null) {
            SilentSpeechAudioGate.suppressMicStopBeep(context)
        }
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
            putExtra(RecognizerIntent.EXTRA_PROMPT, "बोलिए बॉस — ALI AI सुन रही है...")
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
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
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
            SilentSpeechAudioGate.suppressMicStopBeep(context)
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
                    var warmupFrames = 0
                    var noiseFloorRms = 550.0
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
                            // Ignore mic open pop/click frames
                            if (warmupFrames < 4) {
                                warmupFrames++
                                continue
                            }
                            var sumSq = 0.0
                            for (i in 0 until read) {
                                val s = frame[i].toDouble()
                                sumSq += s * s
                            }
                            val rms = sqrt(sumSq / read)
                            val threshold = maxOf(1450.0, noiseFloorRms * 2.3)
                            if (rms > threshold) {
                                consecutiveHotFrames++
                                if (consecutiveHotFrames >= 3) {
                                    speechDetected = true
                                    break
                                }
                            } else {
                                consecutiveHotFrames = 0
                                noiseFloorRms = (noiseFloorRms * 0.90) + (rms * 0.10)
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

    val oneTimeBatchPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        LeonRuntimePrefs.setOneTimePermissionsAsked(context, true)
        viewModel.refreshTelemetry()
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            viewModel.startPersistentVoiceConversation()
            startVoiceCapture()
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
    val latestModelMessage = messages.lastOrNull { it.role != "user" }
    var showActiveReply by rememberSaveable { mutableStateOf(false) }
    var dismissedReplyId by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(isThinking, latestModelMessage?.id) {
        if (isThinking) {
            showActiveReply = true
        } else if (latestModelMessage != null &&
            showActiveReply &&
            dismissedReplyId == latestModelMessage.id
        ) {
            showActiveReply = false
        }
    }

    val startOrToggleVoiceOrb: () -> Unit = {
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
                oneTimeBatchPermLauncher.launch(
                    if (missingPerms.isNotEmpty()) missingPerms else arrayOf(Manifest.permission.RECORD_AUDIO)
                )
            } else {
                showActiveReply = true
                viewModel.startPersistentVoiceConversation()
                startVoiceCapture()
            }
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
            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LeonOrbHeader(
                    orbState = if (isSpeaking) VoiceOrbState.SPEAKING else orbState,
                    isThinking = isThinking,
                    compactMode = false,
                    partialTranscript = partialTranscript,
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
                        .padding(horizontal = 8.dp, vertical = 6.dp)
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

            AnimatedVisibility(
                visible = showActiveReply && (isThinking || (latestModelMessage != null && latestModelMessage.id != dismissedReplyId))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    if (isThinking) {
                        AliThinkingBubble(onCancelClick = { viewModel.cancelActiveRequest() })
                    } else if (latestModelMessage != null) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            ConversationBubble(
                                message = latestModelMessage,
                                onSpeakClick = {
                                    viewModel.speakMessage(latestModelMessage.text, latestModelMessage.language)
                                }
                            )
                            IconButton(
                                onClick = {
                                    dismissedReplyId = latestModelMessage.id
                                    showActiveReply = false
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(48.dp)
                                    .testTag("hud_reply_dismiss_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss reply",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            SuggestionsStrip(
                suggestions = suggestions,
                onSuggestionClick = {
                    showActiveReply = true
                    dismissedReplyId = null
                    viewModel.submitPrompt(it)
                }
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
                    showActiveReply = true
                    dismissedReplyId = null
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
            .padding(bottom = 6.dp),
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
private fun LeonOrbHeader(
    orbState: VoiceOrbState,
    isThinking: Boolean,
    compactMode: Boolean,
    partialTranscript: String,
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
            continuousConversationActive -> "CONTINUOUS ON — बोलिए (TAP TO STOP)"
            alwaysReadyRunning -> "HEY ALI READY"
            else -> "TAP TO START"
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
            modifier = modifier.fillMaxWidth()
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize()
            ) {
                val tightHeight = maxHeight < 175.dp
                Image(
                    painter = painterResource(id = R.drawable.img_leon_home_profile_1796169266584),
                    contentDescription = "ALI AI Futuristic Profile Artwork",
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
                                    DeepObsidian.copy(alpha = 0.22f),
                                    Color.Transparent,
                                    Color.Transparent,
                                    DeepObsidian.copy(alpha = 0.88f)
                                )
                            )
                        )
                )

                // Top header bar: ALI AI branding with verified badge
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(horizontal = 14.dp, vertical = if (tightHeight) 6.dp else 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "ALI AI",
                            style = if (tightHeight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                            color = ArcCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Verified AI Profile",
                            tint = ArcCyan,
                            modifier = Modifier.size(if (tightHeight) 16.dp else 20.dp)
                        )
                    }
                    if (ownerName.isNotBlank() && !tightHeight) {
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

                // Bottom-center glowing Voice Orb, status & tagline over hero profile scene
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = if (tightHeight) 6.dp else 10.dp,
                            start = 12.dp,
                            end = 12.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (tightHeight) 2.dp else 4.dp)
                ) {
                    VoiceOrbButton(
                        orbSize = if (tightHeight) 68.dp else 104.dp,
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
                    if (!tightHeight) {
                        Text(
                            text = "DREAM BIG | THINK SMART  •  BE UNIQUE, BE YOURSELF",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (partialTranscript.isNotBlank() && !tightHeight) {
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
            Image(
                painter = painterResource(id = R.drawable.img_leon_home_profile_1796169266584),
                contentDescription = "ALI AI Companion Portrait",
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, NeuralViolet.copy(alpha = 0.8f), CircleShape)
            )

            VoiceOrbButton(
                orbSize = 48.dp,
                rotationAngle = rotationState.value,
                pulseScale = pulseState.value,
                continuousConversationActive = continuousConversationActive,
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
                if (partialTranscript.isNotBlank()) {
                    Text(
                        text = "\"$partialTranscript\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            trailingContent?.invoke()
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
    val ringGradient = remember(continuousConversationActive) {
        Brush.sweepGradient(
            colors = if (continuousConversationActive) {
                listOf(EmeraldTelemetry, ArcCyan, Color(0xFF64FFDA), EmeraldTelemetry)
            } else {
                listOf(ArcCyan, NeuralViolet, Color(0xFFE040FB), ArcCyan)
            }
        )
    }
    val accessibilityLabel = if (continuousConversationActive) {
        "Stop continuous voice conversation"
    } else {
        "Start ALI AI Voice Command"
    }

    Box(
        modifier = Modifier
            .size(orbSize)
            .clip(CircleShape)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (continuousConversationActive) Color(0xFF0E2C28) else Color(0xFF1D1344),
                        DeepObsidian.copy(alpha = 0.96f)
                    )
                ),
                shape = CircleShape
            )
            .border(
                width = 2.5.dp,
                brush = ringGradient,
                shape = CircleShape
            )
            .clickable(onClick = onOrbClick)
            .semantics { contentDescription = accessibilityLabel }
            .drawWithCache {
                val primaryColor = if (continuousConversationActive) EmeraldTelemetry else ArcCyan
                val secondaryColor = if (continuousConversationActive) ArcCyan else Color(0xFFE040FB)
                val tertiaryColor = if (continuousConversationActive) Color(0xFF64FFDA) else NeuralViolet

                val outerGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        tertiaryColor.copy(alpha = 0.48f),
                        primaryColor.copy(alpha = 0.22f),
                        Color.Transparent
                    )
                )
                val coreGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        primaryColor.copy(alpha = 0.85f),
                        secondaryColor.copy(alpha = 0.45f),
                        Color.Transparent
                    ),
                    radius = (size.minDimension / 2f) * 0.36f
                )

                val outerArcStroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                val midArcStroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                val innerArcStroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                val dashedStroke = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 12f), 0f)
                )

                val centerOffset = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = (size.minDimension / 2f) * 0.88f

                val outerArcOffset = Offset(centerOffset.x - baseRadius * 0.88f, centerOffset.y - baseRadius * 0.88f)
                val outerArcSize = Size(baseRadius * 1.76f, baseRadius * 1.76f)

                val midRadius = baseRadius * 0.68f
                val midArcOffset = Offset(centerOffset.x - midRadius, centerOffset.y - midRadius)
                val midArcSize = Size(midRadius * 2f, midRadius * 2f)

                val innerRadius = baseRadius * 0.46f
                val innerArcOffset = Offset(centerOffset.x - innerRadius, centerOffset.y - innerRadius)
                val innerArcSize = Size(innerRadius * 2f, innerRadius * 2f)

                val nodeRadius = 3.2.dp.toPx()

                onDrawBehind {
                    val r = baseRadius * pulseScale
                    drawCircle(brush = outerGlowBrush, radius = r)

                    // Subtle rotating dashed outer orbital ring
                    rotate(rotationAngle * 0.5f, pivot = centerOffset) {
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.42f),
                            radius = baseRadius * 0.94f,
                            style = dashedStroke,
                            center = centerOffset
                        )
                    }

                    // Layer 1: Three clockwise glowing energy arcs
                    rotate(rotationAngle, pivot = centerOffset) {
                        for (deg in listOf(0f, 120f, 240f)) {
                            drawArc(
                                color = primaryColor,
                                startAngle = deg,
                                sweepAngle = 72f,
                                useCenter = false,
                                topLeft = outerArcOffset,
                                size = outerArcSize,
                                style = outerArcStroke
                            )
                        }
                    }

                    // Layer 2: Counter-rotating neon violet/magenta gyroscope arcs
                    rotate(-rotationAngle * 1.5f, pivot = centerOffset) {
                        drawArc(
                            color = secondaryColor,
                            startAngle = 20f,
                            sweepAngle = 115f,
                            useCenter = false,
                            topLeft = midArcOffset,
                            size = midArcSize,
                            style = midArcStroke
                        )
                        drawArc(
                            color = tertiaryColor,
                            startAngle = 200f,
                            sweepAngle = 115f,
                            useCenter = false,
                            topLeft = midArcOffset,
                            size = midArcSize,
                            style = midArcStroke
                        )
                    }

                    // Layer 3: Fast-spinning inner core ring with 3 glowing orbital nodes
                    rotate(rotationAngle * 2f, pivot = centerOffset) {
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.35f),
                            radius = innerRadius,
                            style = innerArcStroke,
                            center = centerOffset
                        )
                        drawArc(
                            color = Color.White.copy(alpha = 0.85f),
                            startAngle = 0f,
                            sweepAngle = 60f,
                            useCenter = false,
                            topLeft = innerArcOffset,
                            size = innerArcSize,
                            style = innerArcStroke
                        )
                        drawArc(
                            color = primaryColor,
                            startAngle = 180f,
                            sweepAngle = 60f,
                            useCenter = false,
                            topLeft = innerArcOffset,
                            size = innerArcSize,
                            style = innerArcStroke
                        )
                        drawCircle(
                            color = Color.White,
                            radius = nodeRadius,
                            center = Offset(centerOffset.x + midRadius, centerOffset.y)
                        )
                        drawCircle(
                            color = primaryColor,
                            radius = nodeRadius,
                            center = Offset(centerOffset.x - midRadius, centerOffset.y)
                        )
                    }

                    // Pulsing holographic energy core at center
                    drawCircle(
                        brush = coreGlowBrush,
                        radius = baseRadius * 0.30f * pulseScale,
                        center = centerOffset
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.90f),
                        radius = baseRadius * 0.11f * pulseScale,
                        center = centerOffset
                    )
                }
            }
            .testTag("voice_orb_button")
    )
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
