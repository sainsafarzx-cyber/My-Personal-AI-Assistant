package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.VoiceGender
import com.example.data.AssistantLanguage
import com.example.data.ChatSession
import com.example.data.UiState
import com.example.data.UserPreferences
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.EditorialSerifFont
import com.example.ui.theme.EmeraldTelemetry
import com.example.ui.theme.HudSurface
import com.example.ui.theme.NeuralViolet
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: LeonViewModel,
    onJumpToVoiceTalk: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val messages = (conversationsState as? UiState.Success)?.data ?: emptyList()
    val chatSessions by viewModel.chatSessionsState.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeChatSessionId.collectAsStateWithLifecycle()
    val voiceRepliesEnabled by viewModel.voiceRepliesEnabled.collectAsStateWithLifecycle()
    val selectedVoiceGender by viewModel.selectedVoiceGender.collectAsStateWithLifecycle()
    val selectedVoicePersona by viewModel.selectedVoicePersona.collectAsStateWithLifecycle()
    val prefsState by viewModel.preferencesState.collectAsStateWithLifecycle()
    val prefs = (prefsState as? UiState.Success)?.data ?: UserPreferences()
    val selectedLanguage = AssistantLanguage.fromCode(prefs.defaultLanguage)
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val streamingReplyText by viewModel.streamingReplyText.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    var inputText by rememberSaveable { mutableStateOf("") }
    var pendingPhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }

    val activeSession = remember(chatSessions, activeSessionId) {
        chatSessions.firstOrNull { it.id == activeSessionId }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            decodeSampledBitmapFromUri(context, uri)
                .onSuccess { bmp -> pendingPhotoBitmap = bmp }
                .onFailure { err ->
                    viewModel.reportError(err.localizedMessage ?: "गैलरी से फ़ोटो लोड नहीं हो सकी।")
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
                .onSuccess { bmp -> pendingPhotoBitmap = bmp }
                .onFailure { err ->
                    viewModel.reportError(err.localizedMessage ?: "कैमरे से फ़ोटो लोड नहीं हो सकी।")
                }
        }
    }

    val launchCameraCapture: () -> Unit = {
        createCameraCaptureUri(context)
            .onSuccess { uri ->
                pendingCameraUri = uri
                takePictureLauncher.launch(uri)
            }
            .onFailure { err ->
                viewModel.reportError(err.localizedMessage ?: "कैमरा शुरू नहीं हो सका।")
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

    val onCameraClick: () -> Unit = {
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

    val sendCurrentMessage: () -> Unit = {
        val trimmed = inputText.trim()
        val attachedPhoto = pendingPhotoBitmap
        if (attachedPhoto != null) {
            pendingPhotoBitmap = null
            inputText = ""
            viewModel.analyzePhoto(attachedPhoto, trimmed)
        } else if (trimmed.isNotEmpty()) {
            inputText = ""
            viewModel.submitPrompt(trimmed)
        }
    }

    LaunchedEffect(messages.size, isThinking, streamingReplyText.isNotEmpty()) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState,
            containerColor = Color(0xFF120D28),
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            ChatHistorySheetContent(
                sessions = chatSessions,
                activeSessionId = activeSessionId,
                onNewChat = {
                    showHistorySheet = false
                    viewModel.startNewChat()
                },
                onSelectSession = { id ->
                    showHistorySheet = false
                    viewModel.selectChatSession(id)
                },
                onDeleteSession = { id ->
                    viewModel.deleteChatSession(id)
                }
            )
        }
    }

    if (showVoiceSheet) {
        val voiceSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showVoiceSheet = false },
            sheetState = voiceSheetState,
            containerColor = Color(0xFF120D28),
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            VoiceSettingsContent(
                viewModel = viewModel,
                selectedLanguage = selectedLanguage,
                showAdvancedControls = true,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 28.dp)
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = Color(0xFF1B1638),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.45f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = null,
                                tint = ArcCyan,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ALI AI Chat",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sessionSubtitle = activeSession?.title
                            ?.takeIf { it.isNotBlank() && it != "Main Chat" && it != "New Chat" }
                            ?: "ChatGPT-style AI & Vision"
                        Text(
                            text = sessionSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.toggleVoiceReplies() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (voiceRepliesEnabled) Color(0xFF1C2747) else Color(0xFF211A3A))
                            .testTag("chat_tts_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (voiceRepliesEnabled) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = if (voiceRepliesEnabled) "Mute voice replies" else "Unmute voice replies",
                            tint = if (voiceRepliesEnabled) ArcCyan else Color(0xFF94A3B8)
                        )
                    }

                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1F1940))
                            .testTag("chat_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Chat History",
                            tint = Color(0xFFC4B5FD)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.startNewChat() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1F1940))
                            .testTag("chat_new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddComment,
                            contentDescription = "New Chat",
                            tint = ArcCyan
                        )
                    }

                    IconButton(
                        onClick = onJumpToVoiceTalk,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF231947))
                            .testTag("chat_voice_talk_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Switch to Voice Talk",
                            tint = Color(0xFFC4B5FD)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = { showVoiceSheet = true },
                    color = Color(0xFF171232),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        1.dp,
                        (if (selectedVoiceGender == VoiceGender.MALE) ArcCyan else NeuralViolet).copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.testTag("chat_voice_settings_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Voice Settings",
                            tint = if (selectedVoiceGender == VoiceGender.MALE) ArcCyan else NeuralViolet,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Voice Settings: ${selectedVoiceGender.label} ($selectedVoicePersona)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (messages.isEmpty() && !isThinking) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = HudSurface.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.38f)),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFA855F7),
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Ask me anything...",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = EditorialSerifFont,
                                    fontStyle = FontStyle.Italic
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "हिंदी, Hinglish या English में कुछ भी पूछें — टेक्स्ट लिखें, कैमरा/गैलरी से फ़ोटो भेजें या माइक से बात करें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ConversationBubble(
                            message = msg,
                            onSpeakClick = {
                                viewModel.speakMessage(msg.text, msg.language)
                            }
                        )
                    }
                    if (isThinking) {
                        item(key = "chat_thinking") {
                            AliThinkingBubble(
                                streamingText = streamingReplyText,
                                onCancelClick = { viewModel.cancelActiveRequest() }
                            )
                        }
                    }
                }
            }

            if (suggestions.isNotEmpty()) {
                SuggestionsStrip(
                    suggestions = suggestions,
                    onSuggestionClick = { viewModel.submitPrompt(it) }
                )
            }

            pendingPhotoBitmap?.let { bmp ->
                Surface(
                    color = Color(0xFF1A1438).copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .testTag("chat_pending_photo_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Attached photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "फ़ोटो तैयार है",
                                style = MaterialTheme.typography.labelMedium,
                                color = ArcCyan,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "फ़ोटो के बारे में सवाल लिखें या सीधे Send दबाएं",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { pendingPhotoBitmap = null },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_remove_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove attached photo",
                                tint = Color(0xFFE2E8F0)
                            )
                        }
                    }
                }
            }

            Surface(
                color = Color(0xFF131029).copy(alpha = 0.92f),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.42f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onCameraClick,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1B2148))
                            .testTag("chat_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "Capture photo with camera",
                            tint = ArcCyan
                        )
                    }

                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF251B48))
                            .testTag("chat_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = "Choose photo from gallery",
                            tint = Color(0xFFA855F7)
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = if (pendingPhotoBitmap != null) {
                                    "फ़ोटो के बारे में पूछें..."
                                } else {
                                    "Ask me anything..."
                                },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = EditorialSerifFont,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 15.sp
                                ),
                                color = Color(0xFF9E97BE),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        keyboardOptions = remember { KeyboardOptions(imeAction = ImeAction.Send) },
                        keyboardActions = KeyboardActions(
                            onSend = { sendCurrentMessage() }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field")
                    )

                    val canSend = inputText.isNotBlank() || pendingPhotoBitmap != null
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
                                        listOf(Color(0xFF4C3985), Color(0xFF392B68))
                                    }
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(
                            onClick = sendCurrentMessage,
                            enabled = canSend,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("chat_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send chat message",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun ChatHistorySheetContent(
    sessions: List<ChatSession>,
    activeSessionId: String,
    onNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit
) {
    val formatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Chat History",
                style = MaterialTheme.typography.titleLarge,
                color = ArcCyan,
                fontWeight = FontWeight.Bold
            )
            Button(
                onClick = onNewChat,
                colors = ButtonDefaults.buttonColors(containerColor = NeuralViolet),
                modifier = Modifier.testTag("sheet_new_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddComment,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text("New Chat")
            }
        }

        if (sessions.isEmpty()) {
            Surface(
                color = Color(0xFF191334),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "अभी कोई पुरानी चैट सेव नहीं है। नया सवाल पूछते ही चैट यहाँ दिखने लगेगी।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sessions, key = { it.id }) { session ->
                    val isActive = session.id == activeSessionId
                    Surface(
                        color = if (isActive) Color(0xFF211847) else Color(0xFF171230),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) ArcCyan else NeuralViolet.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSession(session.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isActive) EmeraldTelemetry else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatter.format(Date(session.updatedAtMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeleteSession(session.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete chat session",
                                    tint = Color(0xFF94A3B8)
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

internal fun createCameraCaptureUri(context: Context): Result<Uri> = runCatching {
    val captureDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
    val imageFile = File(captureDir, "ali_capture_${System.currentTimeMillis()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
}

internal fun decodeSampledBitmapFromUri(
    context: Context,
    uri: Uri,
    maxDim: Int = 1280
): Result<Bitmap> = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val largest = maxOf(info.size.width, info.size.height)
            if (largest > maxDim) {
                val scale = maxDim.toFloat() / largest.toFloat()
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1)
                )
            }
        }
    } else {
        @Suppress("DEPRECATION")
        val decoded = MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        val largest = maxOf(decoded.width, decoded.height)
        if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest.toFloat()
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
}
